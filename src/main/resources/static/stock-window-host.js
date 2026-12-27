// This module lives in /play. The active game document changes every time a frame is swapped.
export function setupStockHost(current, navigate, swapping) {
    let popup;
    let deskPlayer;
    let notices = [];
    // 상대 창이 새로 열리는 중이라 전하지 못한 변경. 다 열리면 한 번 다시 받게 한다.
    let missedMain = false;
    let missedDesk = false;
    window.name ||= "buildingStoryMain";
    let lastView = "/main?view=city";
    const alive = () => popup && !popup.closed;
    const owner = () => current()?.contentWindow;
    const state = () => owner()?.document.body?.dataset;
    function update() {
        const page = owner();
        const data = state();
        if (!data?.viewMode) return;
        if (data.viewMode !== "stocks") lastView = page.location.pathname + page.location.search;
        const button = page.document.querySelector("[data-stock-detach]");
        if (button) button.textContent = alive() ? "주식창 열림 ↗" : "주식창 분리 ↗";
    }
    function open(page, key) {
        if (page !== owner()) return false;
        const player = state().shortcutPlayer;
        if (alive() && deskPlayer && deskPlayer !== player) {
            popup.close();
            popup = null;
        }
        if (alive()) {
            window.open("", popup.name);
        } else {
            deskPlayer = undefined;
            const params = new URLSearchParams({ windowPlayer: player });
            if (key) params.set("stockKey", key);
            let rect = {};
            try { rect = JSON.parse(localStorage.getItem("buildingStory.stockWindowRect") || "{}"); } catch {}
            const width = Math.min(screen.availWidth, rect.width || 1320);
            const height = Math.min(screen.availHeight, rect.height || 900);
            const pos = Number.isFinite(rect.left) ? ",left=" + rect.left + ",top=" + rect.top : "";
            popup = window.open("/stocks/window?" + params, "stockDesk-" + player,
                "popup,width=" + width + ",height=" + height + pos);
        }
        if (!alive()) return false;
        update();
        if (state().viewMode === "stocks") navigate(lastView);
        return true;
    }
    window.stockHost = {
        open, update,
        attach(child, player) {
            if (player !== state()?.shortcutPlayer || child.opener !== window || child.name !== "stockDesk-" + player) return false;
            popup = child;
            deskPlayer = player;
            update();
            if (missedDesk) {
                missedDesk = false;
                child.receiveStockChange();
            }
            return true;
        },
        connected: player => !!alive() && deskPlayer === player && state()?.shortcutPlayer === player,
        current: owner,
        /** 하루 결과를 받은 뒤 새 화면이 나올 때까지 매매를 막는 이유 */
        hold: "",
        missMain() { missedMain = true; },
        shown() {
            this.hold = "";
            update();
            if (missedMain) {
                missedMain = false;
                owner().receiveStockChange?.();
            }
        },
        takeNotices: () => notices.splice(0),
        /** 주식창이 받지 못하고 닫혔을 때 남은 알림 */
        leftover: () => alive() ? "" : notices.splice(0).join(" · "),
        changed(source, balances) {
            if (!alive() || (deskPlayer && deskPlayer !== state()?.shortcutPlayer)) return;
            if (source === popup) {
                if (swapping() || !owner().receiveStockChange) missedMain = true;
                else owner().receiveStockChange(balances);
            } else if (popup.receiveStockChange) popup.receiveStockChange(balances);
            else missedDesk = true;
        },
        tick(result) {
            if (!alive() || !result.stockWindow) return;
            this.lastTick = result;
            if (result.event || result.auction) this.hold = result.auction ? "경매" : "이벤트";
            else if (result.refresh !== false) this.hold = "화면 전환";
            const main = [], desk = [];
            for (const part of (result.notice || "").split(/ · (?![^(]*\))/)) {
                (/^예약\s*(일부|체결|취소|미체결)|^매도 예약 정리|배당/.test(part) ? desk : main).push(part);
            }
            if (desk.length) notices.push(desk.join(" · "));
            popup.receiveStockDay?.(result);
            return main.join(" · ");
        },
        company() { navigate("/main?view=company"); }
    };
}