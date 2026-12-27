// This module lives in /play. The active game document changes every time a frame is swapped.
export function setupStockHost(current, navigate, swapping) {
    let popup;
    let deskPlayer;
    let keptFor;
    let notices = [];
    // 상대 창이 새로 열리는 중이라 전하지 못한 변경. 다 열리면 한 번 다시 받게 한다.
    let missedMain = false;
    let missedDesk = false;
    window.name ||= "buildingStoryMain";
    let lastView = "/main?view=city";
    const alive = () => popup && !popup.closed;
    const owner = () => current()?.contentWindow;
    const state = () => owner()?.document.body?.dataset;
    /** 보관한 알림과 변경은 한 계정의 것만 남긴다. */
    function keepFor(player) {
        if (keptFor === player) return;
        keptFor = player;
        notices = [];
        missedMain = missedDesk = false;
        window.stockHost.lastTick = undefined;
    }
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
            keepFor(player);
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
            keepFor(player);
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
        missDesk() { missedDesk = true; },
        /** 화면 전환과 주식창의 변경이 겹쳐 새 화면의 금액이 최신인지 알 수 없는지 */
        stale: false,
        shown() {
            this.hold = "";
            update();
            this.stale = !!missedMain;
            if (missedMain) {
                missedMain = false;
                owner().rereadStockAccount?.();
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
        tick(result, source, player) {
            // 주식창이 요청 도중에 연결됐을 수 있으므로 막는 이유는 연결 여부와 관계없이 먼저 정한다.
            if (source === owner()) {
                this.hold = result.auction ? "경매" : result.event ? "이벤트" : result.refresh !== false ? "화면 전환" : "";
            } else if (result.refresh !== false && player === state()?.shortcutPlayer
                    && Number(state().elapsedDays) < result.elapsedDays) {
                // 이미 물러난 화면의 응답이면 막지 않고, 지금 화면이 하루 뒤처졌을 때만 새로 받게 한다.
                owner().receiveStockChange?.();
            }
            if (!alive() || !result.stockWindow || player !== keptFor) return;
            const late = source !== owner() && Number(state()?.elapsedDays) > result.elapsedDays;
            if (!late) this.lastTick = result;
            const main = [], desk = [];
            for (const part of (result.notice || "").split(/ · (?![^(]*\))/)) {
                (/^예약\s*(일부|체결|취소|미체결)|^매도 예약 정리|배당/.test(part) ? desk : main).push(part);
            }
            if (desk.length) notices.push(desk.join(" · "));
            // 지난 날짜의 늦은 응답은 알림만 전하고, 날짜와 금액은 되돌리지 않는다.
            if (!late) popup.receiveStockDay?.(result);
            else if (desk.length) popup.receiveStockChange?.();
            return main.join(" · ");
        },
        company() { navigate("/main?view=company"); }
    };
}