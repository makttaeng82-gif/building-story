export const detached = document.body.hasAttribute("data-stock-window");
const player = document.body.dataset.shortcutPlayer;
export function stockHost() {
    try { return (detached ? window.opener : window.top)?.stockHost; } catch { return null; }
}
export function setupStockButton(toasts) {
    const btn = document.querySelector("[data-stock-detach]");
    if (!btn) return;
    if (!stockHost()) { btn.hidden = true; return; }
    stockHost().update();
    window.addEventListener("buildingStory:shown", () => requestAnimationFrame(() => stockHost()?.update()));
    window.addEventListener("focus", () => stockHost()?.update());
    btn.onclick = () => {
        const key = document.querySelector("[data-selected-stock-key]")?.dataset.selectedStockKey;
        if (!stockHost().open(window, key)) {
            toasts.push("팝업을 허용하면 주식창을 분리할 수 있습니다");
            const link = document.createElement("a");
            link.href = "/main?view=stocks";
            link.textContent = "이 창에서 주식 보기";
            btn.replaceWith(link);
        } else if (!localStorage.getItem("buildingStory.stockWindowHint")) {
            localStorage.setItem("buildingStory.stockWindowHint", "1");
            toasts.push("주식창을 따로 띄웠습니다. 이 창은 계속 진행됩니다");
        }
    };
}
export function stockLink(url) {
    if (!detached || url.pathname !== "/main") return false;
    if (url.searchParams.get("view") === "stocks") {
        url.pathname = "/stocks/window";
        url.searchParams.set("windowPlayer", player);
        location.assign(url);
    } else stockHost()?.company();
    return true;
}

export function startStockWindow(apply, busy, notify) {
    const badge = document.querySelector("[data-stock-state]");
    const view = document.body.dataset;
    const selected = document.querySelector("[data-selected-stock-key]").dataset.selectedStockKey;
    const focusOwner = () => window.opener?.focus();
    badge.onclick = focusOwner;
    document.querySelector("[data-stock-owner]").onclick = focusOwner;
    let blocked = true;
    let ended = false;
    let disconnected = false;
    let attached;
    let lastDayAt = Date.now();
    let pending;
    let applying = false;
    function finish() {
        if (ended) return;
        ended = true;
        document.body.textContent = "게임이 끝났습니다";
        window.close();
    }
    function check() {
        if (window.opener?.closed) { finish(); return false; }
        const host = stockHost();
        const owner = host?.current();
        const body = owner?.document.body;
        let message = "본 창 연결 대기 중";
        blocked = true;
        if (host && body?.dataset.shortcutPlayer === player && !window.opener.document.querySelector("#duplicateTabOverlay:not([hidden])")) {
            if (attached !== host && host.attach(window, player)) attached = host;
            if (body.dataset.gameVersion && body.dataset.gameVersion !== view.gameVersion) { location.reload(); return false; }
            if (attached === host && owner.stockPauseReason) {
                document.documentElement.dataset.stockTheme = owner.document.documentElement.dataset.stockTheme || "dark";
                const reason = owner.stockPauseReason();
                blocked = !!reason || disconnected;
                if (reason || body.classList.contains("game-paused")) lastDayAt = Date.now();
                message = disconnected ? "게임 서버와 연결이 끊겼습니다" : reason ? "본 창 확인 필요 · " + reason
                    : body.classList.contains("game-paused") ? "일시정지"
                    : Date.now() - lastDayAt > 12000 ? "날짜 갱신 대기 · 본 창 보기" : "진행 중";
            }
        }
        if (badge.textContent !== message) badge.textContent = message;
        if (badge.dataset.blocked !== String(blocked)) {
            badge.dataset.blocked = String(blocked);
            document.body.classList.toggle("stock-writes-blocked", blocked);
        }
        return !blocked && !ended;
    }
    window.addEventListener("click", event => {
        const link = event.target.closest("a[href]");
        if (link && new URL(link.href).pathname === "/main") {
            event.preventDefault();
            event.stopImmediatePropagation();
            stockLink(new URL(link.href));
        } else if (event.target.closest("[data-price-ok],form button[type=submit]") && !check()) {
            event.preventDefault();
            event.stopImmediatePropagation();
            notify(badge.textContent);
        }
    }, true);
    window.addEventListener("submit", event => {
        if (!check()) {
            event.preventDefault();
            event.stopImmediatePropagation();
            notify(badge.textContent);
            return;
        }
        const url = new URL(event.target.action);
        url.searchParams.set("windowPlayer", player);
        url.searchParams.set("windowStock", selected);
        event.target.action = url;
    }, true);
    const request = window.fetch.bind(window);
    window.fetch = async (resource, init = {}) => {
        const url = new URL(resource.url || resource, location.href);
        if (url.origin !== location.origin || !url.pathname.startsWith("/stocks/")) return request(resource, init);
        const headers = new Headers(init.headers);
        headers.set("X-Stock-Window", player);
        let response;
        try {
            response = await request(resource, { ...init, headers });
        } catch (err) {
            if (err.name !== "AbortError") disconnected = true;
            throw err;
        }
        if (response.status === 401) finish();
        if (response.ok) disconnected = false;
        return response;
    };
    async function drain() {
        if (applying || !pending || busy() || document.querySelector("dialog[open]") ||
                document.activeElement?.matches("input,textarea,select")) return;
        const day = pending;
        pending = null;
        applying = true;
        try {
            if (day.full) { location.reload(); return; }
            await apply(day);
        } finally { applying = false; }
    }
    window.receiveStockDay = result => {
        if (!result.stockWindow || ended) return;
        const meta = result.stockWindow;
        lastDayAt = Date.now();
        pending = { ...result, ...meta,
            stockPriceRefresh: meta.stockPriceRefresh || pending?.stockPriceRefresh,
            stockNewsRefresh: meta.stockNewsRefresh || pending?.stockNewsRefresh,
            full: pending?.full || meta.quarterChanged || String(meta.month) !== view.gameMonth ||
                /예약.*(체결|취소)|배당|상장 완료|실적 발표/.test(result.notice || "") };
        void drain();
    };
    function sync() {
        check();
        if (!attached || attached !== stockHost() || applying || ended || !attached.connected(player)) return;
        const day = Number(attached.current().document.body?.dataset.elapsedDays);
        const known = Number(pending?.elapsedDays ?? view.elapsedDays);
        if (day > known) {
            if (day === known + 1 && attached.lastTick?.elapsedDays === day) window.receiveStockDay(attached.lastTick);
            else pending = { full: true, elapsedDays: day };
        }
        void drain();
    }
    function reconnect() {
        try { sync(); } catch { blocked = true; badge.textContent = "본 창 연결 대기 중"; }
    }
    reconnect();
    window.setInterval(reconnect, 500);
    window.addEventListener("pagehide", () => {
        if (outerWidth > 0) localStorage.setItem("buildingStory.stockWindowRect",
            JSON.stringify({ left: screenX, top: screenY, width: outerWidth, height: outerHeight }));
    });
}