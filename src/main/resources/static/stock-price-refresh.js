const tones = ["up", "down", "flat"];

function setPriceText(element, value, direction) {
    if (!element) return;
    element.textContent = value;
    if (direction !== undefined) {
        for (const tone of tones) element.classList.toggle(tone, tone === direction);
    }
}

function updateMarketOverview(status, quotes) {
    const overview = document.querySelector("[data-stock-market-overview]");
    if (!overview || !status) return;
    const text = (selector, value, direction) => setPriceText(overview.querySelector(selector), value, direction);
    text("[data-stock-index-label]", `종합지수 · ${status.indexConstituentCount}종목`);
    text("[data-stock-index-value]", `${status.indexValueText} · ${status.indexChangeText}`, status.indexDirection);
    text("[data-stock-indicator]", status.indicatorText);
    text("[data-stock-issue]", status.issueText);
    const mover = overview.querySelector("[data-stock-mover]");
    mover.hidden = !status.mover;
    if (status.mover) {
        mover.querySelector("a").href = `/main?view=stocks&stockKey=${encodeURIComponent(status.mover.stockKey)}`;
        text("[data-stock-mover] a", status.mover.name);
        text("[data-stock-mover] b", status.mover.changeText, status.mover.direction);
        text("[data-stock-mover] span", status.mover.reason);
    }
    for (const tone of tones) {
        text(".stock-market-breadth ." + tone, quotes.filter((quote) => quote.direction === tone).length);
    }
}

/** 뉴스를 다시 받지 않는 날에도 "3일 전" 표시를 지난 날만큼 넘긴다. */
export function advanceNewsAge(days) {
    if (!(days > 0)) return;
    for (const item of document.querySelectorAll("[data-news-age]")) {
        const [, old] = item.textContent.trim().match(/^(?:오늘|어제|(\d+)일 전)$/) || [null, null];
        if (old === null) continue;
        const age = (old ? Number(old) : item.textContent.trim() === "어제" ? 1 : 0) + days;
        item.textContent = age === 1 ? "어제" : `${age}일 전`;
    }
}

function updateNewsStatus(articles) {
    const news = new Map(articles.map((article) => [String(article.id), article]));
    for (const item of document.querySelectorAll("[data-stock-news-open], [data-stock-news-detail]")) {
        const article = news.get(item.dataset.stockNewsOpen ?? item.dataset.stockNewsDetail);
        if (!article) continue;
        if (article.pending) setPriceText(item.querySelector("[data-stock-news-pending]"), article.pending);
        setPriceText(item.querySelector("[data-stock-news-price-window]"), article.window);
    }
}

function replaceNews(panel, detail, pendingUnread) {
    const feed = document.querySelector("[data-stock-news-panel]");
    const nextFeed = panel.querySelector("[data-stock-news-panel]");
    const dialog = document.querySelector("[data-stock-news-dialog]");
    const nextDialog = panel.querySelector("[data-stock-news-dialog]");
    if (!nextFeed || !nextDialog) throw new Error("Incomplete stock news panel");

    // A read may have been saved in either window while the fragment was in flight.
    for (const item of pendingUnread) {
        if (item.classList.contains("unread")) continue;
        const next = nextFeed.querySelector(`[data-stock-news-open="${item.dataset.stockNewsOpen}"]`);
        next?.classList.remove("unread");
        next?.querySelector(".stock-news-new")?.remove();
    }
    const top = feed.querySelector(".stock-market-news-list").scrollTop;
    feed.replaceWith(nextFeed);
    nextFeed.querySelector(".stock-market-news-list").scrollTop = top;
    dialog.replaceWith(nextDialog);
    document.querySelector("[data-stock-digest-open]")?.remove();
    const digest = panel.querySelector("[data-stock-digest-open]");
    if (digest) document.querySelector(".stock-update-status")?.prepend(digest);
    detail.querySelector(".stock-active-news-strip")?.remove();
    const strip = panel.querySelector(".stock-active-news-strip");
    if (strip) detail.querySelector("[data-stock-chart-region]").before(strip);

    const ipo = document.querySelector("[data-stock-ipo-dialog]");
    const nextIpo = panel.querySelector("[data-stock-ipo-dialog]");
    if (nextIpo && ipo?.dataset.ipoStockKey === nextIpo.dataset.ipoStockKey) {
        const quantity = ipo.querySelector("[data-stock-ipo-quantity]");
        const nextQuantity = nextIpo.querySelector("[data-stock-ipo-quantity]");
        if (quantity && nextQuantity) nextQuantity.value = quantity.value;
    }
    ipo?.remove();
    if (nextIpo) nextDialog.after(nextIpo);
}

export async function refreshStockPrices(result, beforeChartReplace, isNavigating) {
    const detail = document.querySelector("[data-stock-detail]");
    const order = document.querySelector("[data-stock-order-context]");
    if (!detail || !order) throw new Error("Stock panel is unavailable");
    const key = detail.dataset.stockDetail;
    const params = new URLSearchParams({ stockKey: key });
    const pendingUnread = result.stockNewsRefresh
        ? document.querySelectorAll("[data-stock-news-category].unread") : [];
    if (result.stockNewsRefresh) params.set("news", "true");
    if (document.body.hasAttribute("data-stock-window")) {
        for (const form of order.querySelectorAll(".stock-order-form")) {
            const qty = form.querySelector("[data-stock-order-quantity]").valueAsNumber;
            if (Number.isSafeInteger(qty) && qty > 0 && (form.dataset.stockOrderForm === "buy" || order.dataset.ownedQuantity > 0)) {
                params.set(form.dataset.stockOrderForm === "buy" ? "deskBuy" : "deskSell", qty);
            }
        }
    }
    const response = await fetch("/stocks/price-panel?" + params);
    if (!response.ok) throw new Error(`Stock price panel HTTP ${response.status}`);
    const html = await response.text();
    // Do not detach a dialog opened between the tick and the response.
    const openDialog = document.querySelector("[data-stock-news-dialog][open], [data-stock-ipo-dialog][open]");
    if (openDialog) await new Promise((resolve) => openDialog.addEventListener("close", resolve, { once: true }));
    if (isNavigating()) return false;
    const page = new DOMParser().parseFromString(html, "text/html");
    const panel = page.querySelector("[data-stock-price-update]");
    const fields = panel?.querySelector("template")?.content;
    if (!fields || panel.dataset.stockKey !== key) throw new Error("Unexpected stock price panel");
    const previews = fields.querySelector("[data-desk-previews]");
    if (previews) document.querySelector("[data-desk-previews]")?.replaceWith(previews);
    const quotes = JSON.parse(fields.querySelector("[data-price-rows]").textContent);
    const byKey = new Map(quotes.map((quote) => [quote.key, quote]));
    const rows = [...document.querySelectorAll("[data-stock-row]")];
    const holdings = [...document.querySelectorAll("[data-stock-holding-key]")];
    const chartParts = [".stock-detail-head", "[data-stock-chart-region]"].map((selector) =>
        [detail.querySelector(selector), panel.querySelector(selector)]);
    // Listing and position changes need the full page, which also wires new rows and trade actions.
    if (chartParts.some(([current, next]) => !current || !next)
            || rows.length !== quotes.length
            || rows.some((row) => Number(row.dataset.ownedQuantity) !== byKey.get(row.dataset.stockRow)?.quantity)
            || holdings.some((row) => !byKey.has(row.dataset.stockHoldingKey))) {
        throw new Error("Stock panel layout changed");
    }

    const { scrollX, scrollY } = window;
    const preservedStage = detail.querySelector("[data-interview-stage]");
    const preservedZonePx = detail.querySelector(".stock-chart-shell")?.dataset.interviewZonePx || "";
    const preservedMarkers = detail.querySelector(".stock-chart-shell")?.dataset.interviewMarkers || "";
    if (preservedStage) preservedStage.remove();
    beforeChartReplace();
    for (const [current, next] of chartParts) current.replaceWith(next);
    const nextShell = detail.querySelector(".stock-chart-shell[data-stock-chart]");
    if (nextShell) {
        if (preservedZonePx) nextShell.dataset.interviewZonePx = preservedZonePx;
        if (preservedMarkers) nextShell.dataset.interviewMarkers = preservedMarkers;
        if (preservedStage) nextShell.append(preservedStage);
    }
    for (const selector of ["[data-stock-decisions]", "[data-stock-quarter-history]"]) {
        const [current, next] = [detail, panel].map((root) => root.querySelector(selector));
        if (current && next && current.innerHTML !== next.innerHTML) current.replaceWith(next);
    }
    for (const target of document.querySelectorAll("[data-price-field]")) {
        const source = fields.querySelector(`[data-price-field="${target.dataset.priceField}"]`);
        if (target.dataset.priceField === "buy-limit-guide" || target.dataset.priceField === "sell-limit-guide") {
            if (source) {
                target.innerHTML = source.innerHTML;
                if (target.dataset.priceField === "sell-limit-guide") {
                    target.classList.toggle("open", source.dataset.sellExpanded === "true");
                }
            }
        } else if (source) {
            setPriceText(target, source.textContent, source.className);
        }
    }
    for (const property of ["stockPrice", "marketBuyLimit", "marketBuyAvailable", "stockOneShareBuyPrice", "marketSellLimit", "buyOwnershipCapped"]) {
        order.dataset[property] = panel.dataset[property];
    }
    for (const input of order.querySelectorAll('input[name="expectedPrice"]')) input.value = panel.dataset.stockPrice;

    const listTags = (() => {
        const tagScript = fields.querySelector("script[data-interview-list-tags]");
        if (!tagScript) return {};
        try { return JSON.parse(tagScript.textContent || "{}"); } catch { return {}; }
    })();
    for (const row of rows) {
        const quote = byKey.get(row.dataset.stockRow);
        Object.assign(row.dataset, {
            stockPrice: quote.price, stockCap: quote.cap, stockChange: quote.change,
            stockVolatility: quote.volatility, stockSignalText: quote.signal
        });
        setPriceText(row.querySelector("[data-stock-signal]"), quote.signal);
        const ivTag = row.querySelector("[data-interview-list-tag]");
        if (ivTag) ivTag.textContent = listTags[row.dataset.stockRow] || "";
        if (quote.dividendYield == null) delete row.dataset.stockDividend;
        else row.dataset.stockDividend = quote.dividendYield;
        setPriceText(row.querySelector(".stock-company-button > b"), quote.capText);
        setPriceText(row.querySelector(".stock-company-button > em"), quote.changeText, quote.direction);
    }
    const nextIvScript = detail.querySelector("script[data-interview-state]");
    let nextIvState = null;
    if (nextIvScript) {
        try { nextIvState = JSON.parse(nextIvScript.textContent || "null"); } catch { nextIvState = null; }
    }
    window.dispatchEvent(new CustomEvent("stock:interview-updated", { detail: nextIvState }));
    for (const row of holdings) {
        const quote = byKey.get(row.dataset.stockHoldingKey);
        Object.assign(row.dataset, {
            holdingWeight: quote.weight, holdingProfit: quote.profit, holdingValuation: quote.price * quote.quantity
        });
        row.querySelector(".holding-weight-bar i").style.width = `${quote.weight}%`;
        setPriceText(row.querySelector(".holding-weight-wrap small"), `비중 ${quote.weight}%`);
        setPriceText(row.children[2], quote.profitText, quote.profit > 0 ? "up" : quote.profit < 0 ? "down" : "flat");
        setPriceText(row.children[3], quote.valuationText);
    }
    updateMarketOverview(result.stockStatus, quotes);
    if (result.stockNewsRefresh) replaceNews(panel, detail, pendingUnread);
    else updateNewsStatus(JSON.parse(fields.querySelector("[data-price-news]").textContent));
    window.scrollTo(scrollX, scrollY);
    return byKey;
}
