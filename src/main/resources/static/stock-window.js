export const detached = document.body.hasAttribute("data-stock-window");
const player = document.body.dataset.shortcutPlayer;
export function stockHost() {
    try { return (detached ? window.opener : window.top)?.stockHost; } catch { return null; }
}
/** opener.focus()로는 가려진 본 창이 앞으로 나오지 않아, 창 이름으로 다시 부른다. */
function focusOwner() {
    if (window.opener && !window.opener.closed) window.open("", window.opener.name);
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
    } else {
        stockHost()?.company();
        focusOwner();
    }
    return true;
}

export function startStockWindow(apply, busy, notify) {
    const badge = document.querySelector("[data-stock-state]");
    const view = document.body.dataset;
    const selected = document.querySelector("[data-selected-stock-key]").dataset.selectedStockKey;
    badge.onclick = () => {
        if (!stalled()) { focusOwner(); return; }
        reloading = false;
        reload();
    };
    document.querySelector("[data-stock-owner]").onclick = focusOwner;
    let blocked = true;
    let ended = false;
    let disconnected = false;
    let attached;
    let lastDayAt = Date.now();
    let pending;
    let applying = false;
    let reloading = false;
    let reloadAt = 0;
    /** 새 문서 요청이 취소되거나 너무 오래 걸리면 직접 다시 열게 한다. 그때까지 매매는 막는다. */
    const stalled = () => reloading && Date.now() - reloadAt > 8000;
    let lastState;
    let lastOwnerBody;
    let lastInputAt = 0;
    let lastProbeAt = 0;
    document.addEventListener("input", () => { lastInputAt = Date.now(); });
    /** 새 문서가 올 때까지 이 문서도 계속 돌므로 한 번만 부르고, 그사이 변경은 새 문서에 넘긴다. */
    function reload() {
        if (reloading) return;
        reloading = true;
        reloadAt = Date.now();
        location.reload();
    }
    window.receiveStockChange = balances => {
        if (reloading) { attached?.missDesk(); return; }
        if (balances && !busy() && !applying && !pending) {
            void apply({ ...balances, balancesOnly: true, securitiesCashCompact: balances.securitiesCash });
        } else pending = { full: true, elapsedDays: pending?.elapsedDays ?? view.elapsedDays };
    };
    function deliverNotices() {
        for (const notice of attached?.takeNotices() || []) notify(notice, { defer: true });
    }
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
        if ([window.opener, owner].some(page => page?.location.pathname === "/login")) { finish(); return false; }
        const body = owner?.document.body;
        let message = "본 창 연결 대기 중";
        let state = "blocked";
        blocked = true;
        if (host && body?.dataset.shortcutPlayer === player && !window.opener.document.querySelector("#duplicateTabOverlay:not([hidden])")) {
            if (attached !== host && host.attach(window, player)) attached = host;
            if (body.dataset.gameVersion && body.dataset.gameVersion !== view.gameVersion) { reload(); return false; }
            if (attached === host && owner.stockPauseReason) {
                document.documentElement.dataset.stockTheme = owner.document.documentElement.dataset.stockTheme || "dark";
                const reason = owner.stockPauseReason() || host.hold || (reloading ? "주식창 새로 여는 중" : "");
                const swapping = reason === "화면 전환" || (reloading && !stalled());
                if (!host.stale && lastOwnerBody && body.dataset.stockOwnerSerial !== lastOwnerBody && view.elapsedDays === body.dataset.elapsedDays) {
                    const cash = body.querySelector("#cashValue");
                    const own = document.querySelector("#cashValue");
                    if (cash?.dataset.cashRaw && cash.dataset.cashRaw !== own.dataset.cashRaw) {
                        void apply({ cash: cash.textContent, cashRaw: cash.dataset.cashRaw, balancesOnly: true,
                            securitiesCash: document.querySelector("#securitiesCashValue").textContent,
                            securitiesCashRaw: document.querySelector("[data-player-cash]")?.dataset.securitiesCash,
                            securitiesCashCompact: document.querySelector("#stockRailSecuritiesCash")?.textContent });
                    }
                }
                lastOwnerBody = body.dataset.stockOwnerSerial ||= String(owner.performance.timeOrigin);
                blocked = !!reason || disconnected;
                // 사옥 화면에서는 원래 날짜가 흐르지 않는다.
                const atOffice = body.dataset.viewMode === "headquarters";
                const paused = atOffice || body.classList.contains("game-paused");
                if (reason || paused) lastDayAt = Date.now();
                const waiting = Date.now() - lastDayAt > 12000;
                state = blocked && !swapping ? "blocked" : swapping || paused || waiting ? "paused" : "running";
                message = disconnected ? "게임 서버와 연결이 끊겼습니다" : stalled() ? "주식창 다시 열기" : reloading ? "주식창 새로 여는 중" : swapping ? "본 창 화면 전환 중" : reason ? "본 창 확인 필요 · " + reason
                    : atOffice ? "일시정지 · 사옥 화면" : paused ? "일시정지"
                    : waiting ? "날짜 갱신 대기 · 본 창 보기" : "진행 중";
            }
        }
        if (badge.textContent !== message) badge.textContent = message;
        if (lastState !== state) {
            badge.dataset.stockState = lastState = state;
        }
        document.body.classList.toggle("stock-writes-blocked", blocked);
        // 주식창에서 띄운 차트 창이 이 표시를 보고 일시정지를 알린다.
        document.body.classList.toggle("game-paused", state !== "running");
        return !blocked && !ended;
    }
    function canTrade() {
        try { return check(); } catch { badge.textContent = "본 창 연결 대기 중"; return false; }
    }
    window.addEventListener("click", event => {
        const link = event.target.closest("a[href]");
        if (link && new URL(link.href).pathname === "/main") {
            event.preventDefault();
            event.stopImmediatePropagation();
            stockLink(new URL(link.href));
        } else if (event.target.closest("[data-price-ok],form button[type=submit]") && !canTrade()) {
            event.preventDefault();
            event.stopImmediatePropagation();
            notify(badge.textContent);
        }
    }, true);
    window.addEventListener("submit", event => {
        if (event.target.method === "dialog") return;
        if (!canTrade()) {
            event.preventDefault();
            event.stopImmediatePropagation();
            notify(badge.textContent);
            return;
        }
        const url = new URL(event.target.action);
        if (!url.pathname.startsWith("/stocks/")) return;
        url.searchParams.set("windowPlayer", player);
        url.searchParams.set("windowStock", selected);
        event.target.action = url;
    }, true);
    const request = window.fetch.bind(window);
    window.fetch = async (resource, init = {}) => {
        const url = new URL(resource.url || resource, location.href);
        if (url.origin !== location.origin || !url.pathname.startsWith("/stocks/")) return request(resource, init);
        if (init.method === "POST" && !url.pathname.includes("/news/") && !canTrade()) {
            throw new Error(badge.textContent);
        }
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
        if (applying || reloading || !pending || busy()) return;
        // 배당·청약 정산은 알림 없이 예수금만 바뀐다. 입출금과 겹친 옛 금액도 여기서 걸러 새로 받는다.
        const cash = document.querySelector("[data-player-cash]")?.dataset.securitiesCash;
        if (pending.securitiesCashRaw != null && pending.securitiesCashRaw !== cash) pending.full = true;
        const typing = Date.now() - lastInputAt < 5000 && document.activeElement?.matches("input,textarea,select");
        if (pending.full && (blocked || typing || document.querySelector("dialog[open]"))) return;
        const day = pending;
        pending = null;
        applying = true;
        try {
            if (day.full) { reload(); return; }
            await apply(day);
        } finally { applying = false; }
    }
    window.receiveStockDay = result => {
        if (!result.stockWindow || ended || reloading) return;
        const meta = result.stockWindow;
        check();
        deliverNotices();
        // 창을 읽거나 입력하는 동안 나머지 갱신은 미뤄도 날짜는 바로 맞춘다.
        if (result.dateText) document.querySelector(".date-card strong").textContent = result.dateText;
        lastDayAt = Date.now();
        pending = { ...result, ...meta,
            stockPriceRefresh: meta.stockPriceRefresh || pending?.stockPriceRefresh,
            stockNewsRefresh: meta.stockNewsRefresh || pending?.stockNewsRefresh,
            full: pending?.full || meta.quarterChanged || String(meta.month) !== view.gameMonth ||
                /예약.*(체결|취소)|상장 완료|실적 발표/.test(result.notice || "") };
        void drain();
    };
    function sync() {
        check();
        if (disconnected && Date.now() - lastProbeAt > 3000) {
            lastProbeAt = Date.now();
            window.fetch(`/stocks/${encodeURIComponent(selected)}/order-preview?side=buy&quantity=1`).catch(() => {});
        }
        if (!attached || attached !== stockHost() || applying || reloading || ended || !attached.connected(player)) return;
        deliverNotices();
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
        stockHost()?.current()?.stockDuck?.(false);
        if (outerWidth > 0) localStorage.setItem("buildingStory.stockWindowRect",
            JSON.stringify({ left: screenX, top: screenY, width: outerWidth, height: outerHeight }));
    });
}