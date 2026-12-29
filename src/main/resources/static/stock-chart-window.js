import { setupStockChart } from "./stock-chart.js?v=25";
import { initStockInterviewStage } from "./stock-interview.js?v=3";

function activeGameWindow(host) {
    return host.document.querySelector(".game-frame.is-active")?.contentWindow || host;
}

function setupChartWindow() {
    const player = document.body.dataset.stockChartPlayer;
    const status = document.querySelector("[data-stock-chart-connection]");
    const returnButton = document.querySelector("[data-stock-chart-return]");
    const newsDialog = document.querySelector("[data-stock-news-dialog]");
    // The initiating iframe is cleared after a soft reload; its top window survives.
    const host = window.opener?.top;
    let observedBody;
    let observedDay;
    let observedInterviewRevision = "";
    let loading = false;
    let detail = document.querySelector("[data-stock-detail]");

    let disposeChart = setupStockChart({ detached: true });
    initStockInterviewStage();
    returnButton.addEventListener("click", () => {
        try {
            host?.focus();
            if (host) activeGameWindow(host).focus();
        } catch {}
        window.close();
    });

    async function refresh(day, body, stockKey, interviewRevision) {
        loading = true;
        const url = new URL(window.location.href);
        const switching = detail.dataset.stockDetail !== stockKey;
        const interviewChanged = interviewRevision !== observedInterviewRevision;
        url.searchParams.set("stockKey", stockKey);
        url.searchParams.delete("knownMarketDay");
        url.searchParams.delete("knownRevision");
        if (!switching && !interviewChanged) {
            url.searchParams.set("knownMarketDay", detail.dataset.marketDay);
            url.searchParams.set("knownRevision", detail.dataset.chartRevision || "");
        }
        try {
            const response = await fetch(url, { cache: "no-store" });
            if (response.status !== 204) {
                if (newsDialog.open) return;
                if (!response.ok) throw new Error(`Chart refresh: ${response.status}`);
                const html = new DOMParser().parseFromString(await response.text(), "text/html");
                const incoming = html.querySelector("[data-stock-detail]");
                if (!incoming || html.body.dataset.stockChartPlayer !== player ||
                        incoming.dataset.stockDetail !== stockKey) {
                    throw new Error("Chart refresh returned another session or stock");
                }
                // Keep the popup and its chart preferences alive between price updates.
                const preservedStage = detail.querySelector("[data-interview-stage]");
                const preservedZonePx = detail.querySelector(".stock-chart-shell")?.dataset.interviewZonePx || "";
                const preservedMarkers = detail.querySelector(".stock-chart-shell")?.dataset.interviewMarkers || "";
                if (preservedStage) preservedStage.remove();
                disposeChart?.();
                detail.replaceWith(incoming);
                detail = incoming;
                const nextShell = detail.querySelector(".stock-chart-shell[data-stock-chart]");
                if (nextShell) {
                    if (preservedZonePx) nextShell.dataset.interviewZonePx = preservedZonePx;
                    if (preservedMarkers) nextShell.dataset.interviewMarkers = preservedMarkers;
                    if (preservedStage) nextShell.append(preservedStage);
                }
                disposeChart = setupStockChart({ detached: true });
                const nextIvScript = detail.querySelector("script[data-interview-state]");
                let nextIvState = null;
                if (nextIvScript) {
                    try { nextIvState = JSON.parse(nextIvScript.textContent || "null"); } catch { nextIvState = null; }
                }
                window.dispatchEvent(new CustomEvent("stock:interview-updated", { detail: nextIvState }));
                if (switching) {
                    window.history.replaceState(null, "", url.pathname + url.search);
                    document.title = html.title;
                }
            }
            observedDay = day;
            observedBody = body;
            observedInterviewRevision = interviewRevision;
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
        document.documentElement.dataset.stockTheme = owner.document.documentElement.dataset.stockTheme || "dark";
        const paused = body.classList.contains("game-paused");
        status.textContent = paused ? "본 창 일시정지" : "본 창과 연동 중";
        const day = body.dataset.elapsedDays;
        const interviewRevision = body.dataset.interviewRevision || "";
        const selectedStock = body.querySelector("[data-selected-stock-key]")?.dataset.selectedStockKey
                || detail.dataset.stockDetail;
        if (!loading && !newsDialog.open && day !== undefined
                && (day !== observedDay || body !== observedBody || selectedStock !== detail.dataset.stockDetail
                    || interviewRevision !== observedInterviewRevision)) {
            await refresh(day, body, selectedStock, interviewRevision);
        }
    }

    if (!host) {
        returnButton.hidden = true;
        status.textContent = "본 창 연결 없음";
        return;
    }
    window.setInterval(sync, 1000);
    sync();
}

if (document.body.matches(".stock-chart-window")) setupChartWindow();
