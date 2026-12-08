import { setupStockChart } from "./stock-chart.js?v=11";

const windowChanged = "stock-chart-window-changed";

function activeGameWindow(host) {
    return host.document.querySelector(".game-frame.is-active")?.contentWindow || host;
}

export function setupStockChartDetach() {
    const button = document.querySelector("[data-stock-chart-detach]");
    if (!button) return;
    const detail = button.closest("[data-stock-detail]");
    const plot = detail.querySelector("[data-stock-chart-region]");
    const status = detail.querySelector("[data-stock-chart-window-status]");
    const stockKey = detail.dataset.stockDetail;
    const host = window.top;
    let blocked = false;

    function isDetached() {
        const popup = host.detachedStockChart;
        if (!popup || popup.closed) return false;
        try {
            return popup.document.querySelector("[data-stock-detail]")?.dataset.stockDetail === stockKey;
        } catch {
            return false;
        }
    }

    function render() {
        const detached = isDetached();
        plot.hidden = detached;
        const label = detached ? "보조 창 보기" : "차트 분리";
        button.title = label;
        button.setAttribute("aria-label", label);
        status.textContent = detached ? "차트를 보조 창에서 보는 중" : (blocked ? "팝업 허용 후 다시 시도하세요." : "");
    }

    button.addEventListener("click", () => {
        if (isDetached()) {
            host.detachedStockChart.focus();
            return;
        }
        const url = new URL("/stocks/chart-window", window.location.origin);
        url.searchParams.set("stockKey", stockKey);
        const popup = window.open(url, `stockChart-${document.body.dataset.shortcutPlayer}`, "popup,width=940,height=670");
        blocked = !popup;
        if (popup) {
            host.detachedStockChart = popup;
            popup.focus();
        }
        render();
    });
    window.addEventListener(windowChanged, render);
    render();
}

function setupChartWindow() {
    const player = document.body.dataset.stockChartPlayer;
    const status = document.querySelector("[data-stock-chart-connection]");
    const returnButton = document.querySelector("[data-stock-chart-return]");
    const newsDialog = document.querySelector("[data-stock-news-dialog]");
    // The initiating iframe is cleared after a soft reload; its top window survives.
    const host = window.opener?.top;
    let ownerBody;
    let observedBody;
    let observedDay;
    let loading = false;
    let detail = document.querySelector("[data-stock-detail]");

    let disposeChart = setupStockChart({ detached: true });
    returnButton.addEventListener("click", () => {
        try {
            host?.focus();
            if (host) activeGameWindow(host).focus();
        } catch {}
        window.close();
    });

    function notifyOwner(owner) {
        owner.dispatchEvent(new owner.Event(windowChanged));
    }

    async function refresh(day, body) {
        loading = true;
        const url = new URL(window.location.href);
        url.searchParams.set("knownMarketDay", detail.dataset.marketDay);
        url.searchParams.set("knownRevision", detail.dataset.chartRevision || "");
        try {
            const response = await fetch(url, { cache: "no-store" });
            if (response.status !== 204) {
                if (newsDialog.open) return;
                if (!response.ok) throw new Error(`Chart refresh: ${response.status}`);
                const html = new DOMParser().parseFromString(await response.text(), "text/html");
                const incoming = html.querySelector("[data-stock-detail]");
                if (!incoming || html.body.dataset.stockChartPlayer !== player ||
                        incoming.dataset.stockDetail !== detail.dataset.stockDetail) {
                    throw new Error("Chart refresh returned another session or stock");
                }
                // Keep the popup and its chart preferences alive between price updates.
                disposeChart?.();
                detail.replaceWith(incoming);
                detail = incoming;
                disposeChart = setupStockChart({ detached: true });
            }
            observedDay = day;
            observedBody = body;
        } catch {
            status.textContent = "차트 갱신 대기 중";
        } finally {
            loading = false;
        }
    }

    async function sync() {
        if (host?.closed) {
            window.close();
            return;
        }
        let owner;
        let body;
        try {
            owner = activeGameWindow(host);
            body = owner.document.body;
        } catch {
            status.textContent = "본 창 연결 대기 중";
            return;
        }
        if (!body || body.dataset.shortcutPlayer !== player) {
            status.textContent = "본 창 연결 대기 중";
            return;
        }
        if (body !== ownerBody) {
            ownerBody = body;
            host.detachedStockChart = window;
            notifyOwner(owner);
        }
        document.documentElement.dataset.stockTheme = owner.document.documentElement.dataset.stockTheme || "dark";
        const paused = body.classList.contains("game-paused") || body.dataset.viewMode === "info";
        status.textContent = paused ? "본 창 일시정지" : "본 창과 연동 중";
        const day = body.dataset.elapsedDays;
        if (!loading && !newsDialog.open && day !== undefined && (day !== observedDay || body !== observedBody)) await refresh(day, body);
    }

    if (!host) {
        returnButton.hidden = true;
        status.textContent = "본 창 연결 없음";
        return;
    }
    window.addEventListener("pagehide", () => {
        try {
            if (host.detachedStockChart === window) {
                host.detachedStockChart = null;
                notifyOwner(activeGameWindow(host));
            }
        } catch {
            // The owner can navigate away just before the popup closes.
        }
    });
    window.setInterval(sync, 1000);
    sync();
}

if (document.body.matches(".stock-chart-window")) setupChartWindow();
