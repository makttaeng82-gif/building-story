// This module lives in /play. The active game document changes every time a frame is swapped.
export function setupStockHost(current, navigate) {
    let popup;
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
        if (!alive()) {
            const player = state().shortcutPlayer;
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
        popup.focus();
        update();
        if (state().viewMode === "stocks") navigate(lastView);
        return true;
    }
    window.stockHost = {
        open, update,
        attach(child, player) {
            if (player !== state()?.shortcutPlayer || child.opener !== window || child.name !== "stockDesk-" + player) return false;
            popup = child;
            update();
            return true;
        },
        connected: player => !!alive() && state()?.shortcutPlayer === player,
        current: owner,
        changed(source, balances) {
            if (!alive() || popup.document.body?.dataset.shortcutPlayer !== state()?.shortcutPlayer) return;
            const target = source === popup ? owner() : popup;
            target.receiveStockChange?.(balances);
        },
        tick(result) {
            if (!alive() || !result.stockWindow) return;
            this.lastTick = result;
            const main = [], desk = [];
            for (const part of (result.notice || "").split(" · ")) {
                (/^예약\s*(일부|체결|취소|미체결)|배당/.test(part) ? desk : main).push(part);
            }
            if (desk.length) this.notices = [...(this.notices || []), desk.join(" · ")];
            popup.receiveStockDay?.(result);
            return main.join(" · ");
        },
        company() { navigate("/main?view=company"); window.focus(); }
    };
}