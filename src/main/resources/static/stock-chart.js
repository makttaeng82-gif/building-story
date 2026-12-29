import { markStockNewsRead } from "./stock-news-read.js";

const STOCK_CHART_PERIOD_KEY = "buildingStory.stockChartPeriod";
const STOCK_CHART_TOGGLES_KEY = "buildingStory.stockChartToggles";
const STOCK_CHART_LATEST_CANDLE_KEY = "buildingStory.stockChartLatestCandle";
const STOCK_CHART_PIN_KEY = "buildingStory.stockChartPin";
const STOCK_CHART_VIEWPORT_KEY = "buildingStory.stockChartViewport";
const STOCK_CHART_FIT_OVERLAYS_KEY = "buildingStory.stockChartFitOverlays";
const MIN_ZOOM_BARS = 8;
const MAX_OVERLAY_SCALE_EXTENSION = 0.18;
const MAX_AUTO_FIT_OVERLAY_EXTENSION = 0.40;
let openSignalState = null;
let factorsNoteStock = null;

function includeOverlays(min, max, overlays, fitAll) {
    const values = overlays.flatMap(({ samples }) => samples.filter(Number.isFinite));
    const span = max - min;
    const padding = span * 0.025;
    const down = Math.min(min, Math.max(0, ...values.filter(value => value < min).map(value => min - value + padding)));
    const up = Math.max(0, ...values.filter(value => value > max).map(value => value - max + padding));
    const total = down + up;
    const fitsAutomatically = total <= span * MAX_AUTO_FIT_OVERLAY_EXTENSION;
    const factor = fitAll || fitsAutomatically ? 1 : span * MAX_OVERLAY_SCALE_EXTENSION / total;
    return { min: min - down * factor, max: max + up * factor };
}

function overlayBoundaryMarkers(points, prices, min, max, left, right, bottom) {
    const commands = [];
    const crosses = (bound, y, direction, isOutside) => {
        prices.forEach((price, index) => {
            const previous = prices[index - 1];
            if (!Number.isFinite(price) || !Number.isFinite(previous) || isOutside(previous) === isOutside(price)) return;
            const x = points[index - 1].x + (points[index].x - points[index - 1].x) * (bound - previous) / (price - previous);
            const cx = Math.max(left + 5, Math.min(right - 5, x)).toFixed(1);
            commands.push(`M${cx} ${y}l-4 ${direction * 4}m4 ${-direction * 4}l4 ${direction * 4}`);
        });
    };
    crosses(max, 26, 1, price => price > max);
    crosses(min, bottom - 2, -1, price => price < min);
    return commands.join(" ");
}

export function setupStockChart({ onNewsOpen = () => {}, detached = false } = {}) {
    const shell = document.querySelector("[data-stock-chart]");
    const chart = shell?.querySelector(".stock-candle-chart");
    const detail = shell?.closest(".stock-detail");
    const candleElements = chart ? Array.from(chart.querySelectorAll(".chart-candle")) : [];
    if (!shell || !chart || !detail || candleElements.length === 0) {
        return;
    }

    const points = candleElements.map((element) => ({
        element,
        elapsedDays: Number(element.dataset.elapsedDays),
        monthIndex: Number(element.dataset.monthIndex),
        date: element.dataset.date || "",
        open: Number(element.dataset.open),
        high: Number(element.dataset.high),
        low: Number(element.dataset.low),
        close: Number(element.dataset.close),
        openText: element.dataset.openText || "0원",
        highText: element.dataset.highText || "0원",
        lowText: element.dataset.lowText || "0원",
        closeText: element.dataset.closeText || "0원",
        changeText: element.dataset.changeText || "0%",
        factorText: element.dataset.factorText || "",
        index: Number(element.dataset.index),
        news: Array.from(element.querySelectorAll(".chart-linked-news"), (article) => ({
            ...article.dataset,
            title: article.textContent
        })),
        earnings: element.dataset.earnings,
        earningsDirection: element.dataset.earningsDirection,
        dividend: element.dataset.dividend,
        x: 0,
        closeY: 0,
        highY: 0
    }));
    const periodButtons = detail.querySelectorAll("[data-chart-period]");
    const toggleButtons = detail.querySelectorAll("[data-chart-toggle]");
    const rangeLabel = detail.querySelector("[data-chart-range-label]");
    const dateRangeLabel = detail.querySelector("[data-chart-date-range]");
    const currentMonth = Number(shell.dataset.currentMonth ?? points.at(-1).monthIndex);
    detail.querySelector(".stock-chart-gesture-hint").hidden = false;
    const inspector = shell.querySelector("[data-chart-inspector]");
    const latestButton = inspector.querySelector("[data-chart-latest]");
    const newsButton = inspector.querySelector("[data-chart-news-open]");
    const newsItems = new Map(Array.from(document.querySelectorAll("[data-stock-news-open]"),
        (item) => [item.dataset.stockNewsOpen, item]));
    const newsDialog = document.querySelector("[data-stock-news-dialog]");
    const linkedNewsList = newsDialog.querySelector("[data-stock-chart-news-list]");
    const newsBackButton = newsDialog.querySelector("[data-stock-news-back]");
    const loadedNewsDetail = newsDialog.querySelector("[data-stock-chart-loaded-detail]");
    const dialogListeners = new AbortController();
    let newsRequest;
    let newsListPosition;
    const eventLayer = chart.querySelector(".chart-event-layer");
    const fairBand = chart.querySelector(".chart-fair-value-band");
    const indexLine = chart.querySelector(".chart-index-line");
    const shortAverageLine = chart.querySelector(".chart-average-short");
    const longAverageLine = chart.querySelector(".chart-average-long");
    const hoverBand = chart.querySelector(".chart-hover-band");
    const gridLayer = chart.querySelector(".chart-grid-layer");
    const axisLayer = chart.querySelector(".chart-axis-layer");
    const dateAxisLayer = chart.querySelector(".chart-date-axis-layer");
    const currentPriceLine = chart.querySelector(".current-price-line");
    const currentAxisLabel = chart.querySelector(".chart-current-axis-label");
    const currentPriceLabel = chart.querySelector(".chart-price-label");
    const avgPriceLine = chart.querySelector(".chart-avg-price-line");
    const avgPriceTag = chart.querySelector(".chart-avg-price-tag");
    const limitOrdersLayer = chart.querySelector(".chart-limit-orders-layer");
    const signalsContainer = shell.parentElement?.querySelector("[data-chart-signals]");
    const limitOrders = Array.from(shell.querySelectorAll(".chart-limit-orders-data span"), (el) => ({
        price: Number(el.dataset.limitPrice || 0),
        type: el.dataset.limitType || "BUY_LIMIT",
        label: el.dataset.limitLabel || "예약",
        qty: Number(el.dataset.limitQty || 0)
    })).filter((o) => o.price > 0);
    const avgBuyPrice = Number(chart.dataset.avgBuyPrice || 0);
    const highLine = chart.querySelector(".chart-high-line");
    const lowLine = chart.querySelector(".chart-low-line");
    const highAxisLabel = chart.querySelector(".chart-high-axis-label");
    const lowAxisLabel = chart.querySelector(".chart-low-axis-label");
    const fairUpperIndicator = chart.querySelector(".chart-fair-upper");
    const fairLowerIndicator = chart.querySelector(".chart-fair-lower");
    const crosshairX = chart.querySelector(".chart-crosshair-x");
    const crosshairY = chart.querySelector(".chart-crosshair-y");
    const crosshairPriceBackground = chart.querySelector(".chart-crosshair-price-bg");
    const crosshairPrice = chart.querySelector(".chart-crosshair-price");
    const crosshairDate = chart.querySelector(".chart-crosshair-date");
    const plotClip = chart.querySelector(".chart-plot-clip");
    const legend = shell.querySelector("[data-chart-legend]");
    const overlayFitButton = detail.querySelector("[data-chart-overlay-fit]");
    const fairLegend = legend?.querySelector("[data-chart-legend-fair]");
    const indexLegend = legend?.querySelector("[data-chart-legend-index]");
    const shortLegend = legend?.querySelector("[data-chart-legend-short]");
    const longLegend = legend?.querySelector("[data-chart-legend-long]");
    const fairLow = Number(shell.dataset.fairLow || 0);
    const fairHigh = Number(shell.dataset.fairHigh || 0);
    const settingsStorage = detached ? window.sessionStorage : window.localStorage;
    const validPeriods = new Set(["18", "73", "219", "all"]);
    const validToggles = new Set(["events", "fair", "index", "average"]);
    let period = "73";
    const enabled = new Set(["events"]);
    let visiblePoints = [];
    let marketReference;
    const overlayOverflow = {};
    let fitOverlays = false;
    let currentScale = { min: 0, max: 1 };
    let priceLabelYs = [];
    let visibleSpacing = 0;
    let chartWidth = 860;
    let chartHeight = 300;
    const plotTop = 24;
    let plotBottom = 244;
    const plotLeft = 16;
    let plotRight = 700;
    let selectedCandle = null;
    let pinnedKey = null;
    let inspectedPoint = null;
    const viewportKey = detached ? STOCK_CHART_VIEWPORT_KEY + ".window" : STOCK_CHART_VIEWPORT_KEY;
    let monthlyPoints;
    let viewport = { count: null, end: null, reference: null };
    let visibleEnd;
    let drag;
    let suppressClick = false;
    let panFrame = 0;
    let pendingEnd;

    try {
        const savedPeriod = settingsStorage.getItem(STOCK_CHART_PERIOD_KEY);
        fitOverlays = settingsStorage.getItem(STOCK_CHART_FIT_OVERLAYS_KEY) === "true";
        if (validPeriods.has(savedPeriod)) {
            period = savedPeriod;
        }
        const savedToggles = JSON.parse(settingsStorage.getItem(STOCK_CHART_TOGGLES_KEY) || "null");
        if (Array.isArray(savedToggles)) {
            enabled.clear();
            savedToggles.filter((key) => validToggles.has(key)).forEach((key) => enabled.add(key));
        }
        const pin = JSON.parse(window.sessionStorage.getItem(STOCK_CHART_PIN_KEY) || "null");
        if (pin?.stock === detail.dataset.stockDetail && pin.period === period) {
            pinnedKey = pin.key;
        }
        const savedViewport = JSON.parse(window.sessionStorage.getItem(viewportKey) || "null");
        if (savedViewport?.stock === detail.dataset.stockDetail && savedViewport.period === period) {
            viewport = { count: savedViewport.count, end: savedViewport.end, reference: savedViewport.reference ?? null };
        }
    } catch {
        // 저장소를 사용할 수 없는 환경에서는 기본 차트 설정을 사용한다.
    }

    updatePeriodButtons();
    toggleButtons.forEach((button) => {
        const active = enabled.has(button.dataset.chartToggle);
        button.classList.toggle("active", active);
        button.setAttribute("aria-pressed", String(active));
    });

    function setSvgHidden(element, hidden) {
        element?.toggleAttribute("hidden", hidden);
    }

    function formatChartPrice(value) {
        const amount = Math.max(0, Math.round(value));
        const jo = Math.floor(amount / 1_000_000_000_000);
        const eok = Math.floor((amount % 1_000_000_000_000) / 100_000_000);
        const man = Math.floor((amount % 100_000_000) / 10_000);
        const won = amount % 10_000;
        if (jo > 0) return `${jo}조${eok > 0 ? ` ${eok}억` : ""}원`;
        if (eok > 0) return `${eok}억${man > 0 ? ` ${man}만` : ""}원`;
        if (man > 0) return `${man}만${won > 0 ? won : ""}원`;
        return `${won}원`;
    }

    function formatPercent(value) {
        const rounded = Math.round(value * 100) / 100;
        return `${rounded > 0 ? "+" : ""}${rounded.toFixed(2)}%`;
    }

    const chartY = (value, min, max) => plotTop + (max - value) * (plotBottom - plotTop) / Math.max(1, max - min);
    const clippedChartY = (value, min, max) => clamp(chartY(value, min, max), plotTop, plotBottom);

    function aggregateMonthly(source) {
        const grouped = [];
        source.forEach((point) => {
            let group = grouped[grouped.length - 1];
            if (!group || group.monthIndex !== point.monthIndex) {
                group = { monthIndex: point.monthIndex, points: [] };
                grouped.push(group);
            }
            group.points.push(point);
        });
        return grouped.map((group, index) => {
            const first = group.points[0];
            const last = group.points[group.points.length - 1];
            const previousClose = grouped[index - 1]?.points.at(-1).close;
            const change = previousClose > 0 ? (last.close - previousClose) * 100 / previousClose : null;
            const high = Math.max(...group.points.map((point) => point.high));
            const low = Math.min(...group.points.map((point) => point.low));
            return {
                ...last,
                pinKey: first.elapsedDays,
                open: first.open,
                high,
                low,
                openText: formatChartPrice(first.open),
                highText: formatChartPrice(high),
                lowText: formatChartPrice(low),
                closeText: formatChartPrice(last.close),
                changeText: change === null ? "전월 종가 없음" : `전월 대비 ${formatPercent(change)}`,
                changeDirection: change > 0 ? "up" : change < 0 ? "down" : "flat",
                factorText: "",
                news: [...group.points].reverse().flatMap((point) => point.news),
                earnings: group.points.find((point) => point.earnings)?.earnings,
                earningsDirection: group.points.find((point) => point.earnings)?.earningsDirection,
                dividend: group.points.find((point) => point.dividend)?.dividend
            };
        });
    }

    const isMonthly = () => period === "219" || period === "all";
    const activeSeries = () => isMonthly() ? (monthlyPoints ??= aggregateMonthly(points)) : points;
    const defaultCount = (series) => Math.min(series.length, period === "all" ? series.length : period === "219" ? 36 : Number(period));
    const minCount = (series) => Math.min(MIN_ZOOM_BARS, defaultCount(series));
    const candleSpacing = (count) => (plotRight - plotLeft) / Math.max(MIN_ZOOM_BARS, count);
    const clamp = (value, min, max) => Math.max(min, Math.min(max, value));

    function saveViewport(count, end, series) {
        viewport = {
            count: count === defaultCount(series) ? null : count,
            end: end === series.length ? null : candleKey(series[end - 1]),
            reference: end === series.length ? null : candleKey(marketReference)
        };
        try {
            window.sessionStorage.setItem(viewportKey, JSON.stringify({
                stock: detail.dataset.stockDetail, period, ...viewport
            }));
        } catch {
            // The viewport still works without session storage.
        }
    }

    function updatePeriodButtons() {
        periodButtons.forEach((button) => {
            const active = button.dataset.chartPeriod === period;
            button.classList.toggle("active", active);
            button.setAttribute("aria-pressed", String(active));
        });
    }

    function priceScale(source, overlays) {
        const rawMin = Math.min(...source.map((point) => point.low));
        const rawMax = Math.max(...source.map((point) => point.high));
        const latest = source[source.length - 1];
        const paddingRatio = period === "18" ? 0.10 : period === "73" ? 0.08 : 0.05;
        const minimumSpanRatio = period === "18" ? 0.025 : period === "73" ? 0.05 : 0.12;
        const rawSpan = Math.max(1, rawMax - rawMin);
        const targetSpan = Math.max(rawSpan * (1 + paddingRatio * 2), latest.close * minimumSpanRatio, 1);
        const midpoint = (rawMin + rawMax) / 2;
        const min = Math.max(0, midpoint - targetSpan / 2);
        const scale = includeOverlays(min, min + targetSpan, overlays, fitOverlays);
        return { ...scale, step: nicePriceStep((scale.max - scale.min) / 6) };
    }

    function nicePriceStep(rawStep) {
        const safeStep = Math.max(1, rawStep);
        const magnitude = 10 ** Math.floor(Math.log10(safeStep));
        const fraction = safeStep / magnitude;
        const niceFraction = fraction <= 1 ? 1
                : fraction <= 2 ? 2
                : fraction <= 2.5 ? 2.5
                : fraction <= 5 ? 5 : 10;
        return niceFraction * magnitude;
    }

    function averageValues(source, windowSize) {
        let sum = 0;
        source.forEach((point, index) => {
            sum += point.close;
            if (index >= windowSize) sum -= source[index - windowSize].close;
            point[`average${windowSize}`] = index >= windowSize - 1 ? sum / windowSize : null;
        });
    }

    function drawOverlay({ key, line, samples }, min, max) {
        const marker = line.nextElementSibling;
        setSvgHidden(line, samples.length === 0);
        overlayOverflow[key] = (samples.some(price => Number.isFinite(price) && price > max) ? "↑" : "")
            + (samples.some(price => Number.isFinite(price) && price < min) ? "↓" : "");
        const path = overlayOverflow[key] ? overlayBoundaryMarkers(visiblePoints, samples, min, max, plotLeft, plotRight, plotBottom) : "";
        marker.setAttribute("d", path);
        setSvgHidden(marker, !path);
        line.setAttribute("points", samples.map((price, index) => Number.isFinite(price)
            ? `${visiblePoints[index].x.toFixed(1)},${chartY(price, min, max).toFixed(1)}` : "").join(" "));
    }

    function marketRatio(point) {
        return point.index / Math.max(1, marketReference.index);
    }

    function updateLegend(point) {
        if (!legend || !point) return;
        const monthly = period === "219" || period === "all";
        const showShort = enabled.has("average") && point.average5 !== null;
        const showLong = enabled.has("average") && point.average20 !== null;
        fairLegend.toggleAttribute("hidden", !enabled.has("fair"));
        indexLegend.toggleAttribute("hidden", !enabled.has("index"));
        shortLegend.toggleAttribute("hidden", !showShort);
        longLegend.toggleAttribute("hidden", !showLong);
        fairLegend.textContent = `적정가 ${formatChartPrice(fairLow)} - ${formatChartPrice(fairHigh)}`;
        const overflowLabel = key => overlayOverflow[key] ? ` · 축 밖 ${overlayOverflow[key]}` : "";
        indexLegend.textContent = `시장 환산 ${formatPercent((marketRatio(point) - 1) * 100)} · ${marketReference.date} 기준${overflowLabel("index")}`;
        shortLegend.textContent = `${monthly ? "5개월" : "5봉"} 평균 ${formatChartPrice(point.average5 || 0)}${overflowLabel("short")}`;
        longLegend.textContent = `${monthly ? "20개월" : "20봉"} 평균 ${formatChartPrice(point.average20 || 0)}${overflowLabel("long")}`;
        legend.toggleAttribute("hidden", !enabled.has("fair") && !enabled.has("index") && !showShort && !showLong);
    }

    function updateInspector(point) {
        if (!inspector || !point) return;
        inspectedPoint = point;
        inspector.querySelector("[data-chart-date]").textContent = inspectorDate(point);
        const change = inspector.querySelector("[data-chart-change]");
        change.textContent = isMonthly() ? point.changeText : `시가 대비 ${point.changeText}`;
        change.className = point.changeDirection ?? (point.close > point.open ? "up" : point.close < point.open ? "down" : "flat");
        inspector.querySelector("[data-chart-open]").textContent = point.openText;
        inspector.querySelector("[data-chart-high]").textContent = point.highText;
        inspector.querySelector("[data-chart-low]").textContent = point.lowText;
        inspector.querySelector("[data-chart-close]").textContent = point.closeText;
        const factors = inspector.querySelector("[data-chart-factors]");
        const factorsNote = inspector.querySelector("[data-chart-factors-note]");
        const readableFactors = point.factorText
            ? point.factorText.replace("가치 ", "적정가 회귀 ").replace("기타 ", "고유 변동 ")
            : "";
        factors.textContent = readableFactors;
        factors.hidden = !readableFactors;
        if (factorsNote && !readableFactors) {
            factorsNote.hidden = true;
            factors.setAttribute("aria-expanded", "false");
        }
        const title = point.news.length === 1 ? point.news[0].title : "";
        const events = candleEventLabels(point);
        newsButton.hidden = point.news.length === 0 && !events.length;
        newsButton.textContent = events.length ? events.map((event) => event.kind).concat(point.news.length ? `뉴스 ${point.news.length}건` : []).join(" · ") + " 보기" : title || `연결 뉴스 ${point.news.length}건`;
        newsButton.title = title;
        updateLegend(point);
    }

    function candleEventLabels(point) {
        return [{ kind: "실적", text: point.earnings }, { kind: "배당", text: point.dividend }].filter((event) => event.text);
    }

    function newsText(tag, value) {
        const element = document.createElement(tag);
        element.textContent = value;
        return element;
    }

    async function openStoredNews(article, button) {
        newsRequest?.abort();
        const request = new AbortController();
        newsRequest = request;
        const heading = newsDialog.querySelector("[data-stock-news-heading]");
        newsListPosition = { top: linkedNewsList.scrollTop, button, heading: heading.textContent };
        heading.textContent = "뉴스 상세";
        linkedNewsList.hidden = true;
        loadedNewsDetail.replaceChildren(newsText("h3", article.title), newsText("p", "본문을 불러오는 중입니다."));
        loadedNewsDetail.hidden = false;
        newsBackButton.hidden = false;
        newsBackButton.focus();
        try {
            const response = await fetch(`/stocks/news/${encodeURIComponent(article.id)}`, { signal: request.signal });
            if (response.status === 404) {
                loadedNewsDetail.replaceChildren(newsText("h3", article.title), newsText("p", "보관된 본문이 없습니다."));
                return;
            }
            if (!response.ok) throw new Error("News detail request failed");
            const story = await response.json();
            if (request.signal.aborted) return;
            if (story.unread) {
                markStockNewsRead(article.id, `/stocks/news/${encodeURIComponent(article.id)}/read`);
            }
            const dates = story.dividendUpdateDateText
                ? `발표 ${story.publicationDateText} · 배당 확정 ${story.dividendUpdateDateText}` : story.dateText;
            const meta = newsText("div", [story.categoryText, story.scopeText, dates, story.source]
                .filter(Boolean).join(" · "));
            meta.className = "stock-news-detail-meta";
            const summary = document.createElement("dl");
            summary.className = "stock-news-impact";
            for (const fact of story.facts ?? []) {
                if (!fact.value) continue;
                const row = document.createElement("div");
                const dd = document.createElement("dd");
                if (fact.links && fact.links.length) {
                    fact.links.forEach((link) => {
                        if (link.stockKey) {
                            const btn = newsText("button", link.text);
                            btn.type = "button";
                            btn.className = "stock-news-stock-link";
                            btn.dataset.stockJump = link.stockKey;
                            dd.append(btn);
                        } else {
                            dd.append(newsText("span", link.text));
                        }
                    });
                } else {
                    dd.textContent = fact.value;
                }
                row.append(newsText("dt", fact.label), dd);
                summary.append(row);
            }
            [
                ["확인 상태", story.resultText],
                ["결론 예정", story.pendingText],
                ["주가 반영", story.priceWindowText],
                ["재무 반영", story.financialEffectText]
            ].filter(([, value]) => value).forEach(([label, value]) => {
                const row = document.createElement("div");
                row.append(newsText("dt", label), newsText("dd", value));
                summary.append(row);
            });
            loadedNewsDetail.replaceChildren(meta, newsText("h3", story.title), summary, newsText("p", story.firstParagraph));
            if (story.secondParagraph) loadedNewsDetail.append(newsText("p", story.secondParagraph));
        } catch {
            if (!request.signal.aborted) {
                loadedNewsDetail.replaceChildren(newsText("h3", article.title), newsText("p", "본문을 불러오지 못했습니다."));
            }
        }
    }

    newsBackButton.addEventListener("click", () => {
        if (!newsListPosition || loadedNewsDetail.hidden) return;
        newsRequest?.abort();
        newsDialog.querySelector("[data-stock-news-heading]").textContent = newsListPosition.heading;
        linkedNewsList.hidden = false;
        linkedNewsList.scrollTop = newsListPosition.top;
        newsListPosition.button.focus({ preventScroll: true });
        newsListPosition = null;
        loadedNewsDetail.hidden = true;
        newsBackButton.hidden = true;
    }, { signal: dialogListeners.signal });
    newsDialog.addEventListener("close", () => {
        newsRequest?.abort();
        newsListPosition = null;
        loadedNewsDetail.hidden = true;
    }, { signal: dialogListeners.signal });

    function openLinkedNews(point) {
        if (!point) return;
        const events = candleEventLabels(point);
        if (!point.news.length && !events.length) return;
        const single = !events.length && point.news.length === 1 && newsItems.get(point.news[0].id);
        if (single) {
            single.click();
            return;
        }
        loadedNewsDetail.hidden = true;
        newsDialog.querySelectorAll("[data-stock-news-detail]").forEach((article) => { article.hidden = true; });
        newsDialog.querySelector("[data-stock-news-heading]").textContent = events.length
            ? `${inspectorDate(point)} 발표와 소식` : `연결 뉴스 ${point.news.length}건`;
        const eventRows = events.map((event) => {
            const row = document.createElement("li");
            const category = document.createElement("span");
            category.className = "stock-news-kind";
            category.textContent = event.kind;
            const summary = document.createElement("span");
            summary.textContent = event.text;
            row.append(category, document.createElement("span"), summary);
            return row;
        });
        linkedNewsList.replaceChildren(...eventRows, ...point.news.map((article) => {
            const row = document.createElement("li");
            const badge = document.createElement("span");
            badge.className = `stock-news-kind ${article.kind}`;
            badge.textContent = article.category;
            const date = document.createElement("span");
            date.textContent = article.appliedDate || article.date;
            if (article.appliedDate) {
                date.title = `발행 ${article.date} · 첫 반영 ${article.appliedDate}`;
            }
            const feedItem = newsItems.get(article.id);
            const headline = document.createElement("button");
            headline.textContent = article.title;
            headline.type = "button";
            headline.dataset.articleId = article.id;
            headline.addEventListener("click", () => feedItem ? feedItem.click() : openStoredNews(article, headline));
            row.append(badge, date, headline);
            return row;
        }));
        linkedNewsList.hidden = false;
        linkedNewsList.scrollTop = 0;
        newsBackButton.hidden = true;
        newsDialog.showModal();
        onNewsOpen();
        newsDialog.querySelector("[data-stock-news-close]")?.focus();
        if (!events.length && point.news.length === 1) linkedNewsList.querySelector("button")?.click();
    }

    detail.querySelectorAll("[data-stock-quarter-news]").forEach((button) => {
        button.addEventListener("click", () => openLinkedNews({ news: [{
            id: button.dataset.stockQuarterNews, title: (button.querySelector("span") ?? button).textContent.trim(), date: "",
            ...(button.dataset.newsKind === "company" ? { kind: "company", category: "기업" } : { kind: "industry", category: "업종" })
        }] }), { signal: dialogListeners.signal });
    });

    detail.querySelectorAll("[data-stock-chart-day]").forEach((button) => {
        button.addEventListener("click", () => showCandleOfDay(Number(button.dataset.stockChartDay)), { signal: dialogListeners.signal });
    });

    /** 그 날의 봉을 화면 안으로 옮기고 고정한다. 월봉에서는 그 날이 든 달을 고른다. */
    function showCandleOfDay(day) {
        const series = activeSeries();
        const next = series.findIndex((point) => candleKey(point) > day);
        const index = next < 0 ? series.length - 1 : next - 1;
        if (index < 0) return;
        if (!visiblePoints.includes(series[index])) {
            setVisibleWindow(visiblePoints.length, index + 1 + Math.floor(visiblePoints.length / 2), series);
        }
        setPinnedCandle(series[index]);
        shell.scrollIntoView({ block: "nearest" });
    }

    function selectCandle(point) {
        selectedCandle?.element.classList.remove("chart-candle-selected");
        selectedCandle = point || null;
        selectedCandle?.element.classList.add("chart-candle-selected");
        if (!hoverBand || !point) {
            setSvgHidden(hoverBand, true);
            return;
        }
        const width = Math.max(10, Math.min(34, visibleSpacing * 0.86));
        hoverBand.setAttribute("x", (point.x - width / 2).toFixed(1));
        hoverBand.setAttribute("width", width.toFixed(1));
        setSvgHidden(hoverBand, false);
    }

    const candleKey = (point) => point.pinKey ?? point.elapsedDays;

    function setPinnedCandle(point) {
        pinnedKey = point ? candleKey(point) : null;
        try {
            if (point) {
                window.sessionStorage.setItem(STOCK_CHART_PIN_KEY, JSON.stringify({
                    stock: detail.dataset.stockDetail, period, key: pinnedKey
                }));
            } else {
                window.sessionStorage.removeItem(STOCK_CHART_PIN_KEY);
            }
        } catch {
            // 현재 화면의 선택은 유지한다.
        }
        showPinnedCandle(point);
    }

    function showPinnedCandle(point) {
        latestButton.hidden = !point && viewport.end === null;
        hideCrosshair();
        selectCandle(point);
        updateInspector(point ?? visiblePoints.at(-1));
    }

    function drawEvents() {
        eventLayer.replaceChildren();
        if (!enabled.has("events")) return;
        const namespace = "http://www.w3.org/2000/svg";
        let lastBadge;
        visiblePoints.forEach((point) => {
            if (!point.news.length && !point.earnings && !point.dividend) return;
            // 실적과 배당은 대개 같은 날 나온다. 실적을 앞세우고 배당은 눌러서 함께 본다.
            const primaryCode = point.earnings ? "E"
                : point.dividend || point.news.some(article => article.dividendUpdate === "true") ? "D" : "N";
            const eventCount = point.news.length + Number(Boolean(point.earnings || point.dividend));
            const markerY = Math.max(14, point.highY - 16);
            const compact = primaryCode === "N" && lastBadge && point.x - lastBadge.x < 25 && Math.abs(markerY - lastBadge.y) < 15;
            if (!compact) lastBadge = { x: point.x, y: markerY };
            const marker = document.createElementNS(namespace, "g");
            marker.classList.add("chart-event-marker", `chart-event-${primaryCode.toLowerCase()}`);
            if (point.earnings) marker.classList.add(point.earningsDirection);
            if (eventCount > 1 && !compact) marker.classList.add("chart-event-multiple");
            marker.setAttribute("transform", `translate(${point.x},${compact ? Math.max(plotTop, point.highY - 4) : markerY})`);
            const circle = document.createElementNS(namespace, "circle");
            circle.setAttribute("r", compact ? "3" : eventCount > 1 ? "11" : "8");
            const text = document.createElementNS(namespace, "text");
            text.setAttribute("y", "3.5");
            text.textContent = primaryCode !== "N" || eventCount === 1 ? primaryCode : `${primaryCode}·${Math.min(99, eventCount)}`;
            const title = document.createElementNS(namespace, "title");
            const descriptions = [];
            if (point.news.length > 0) descriptions.push(
                point.news.length === 1 ? point.news[0].title : `연결 뉴스 ${point.news.length}건`);
            descriptions.push(...candleEventLabels(point).map((event) => event.text));
            title.textContent = descriptions.join(" · ");
            marker.append(title, circle);
            if (!compact) marker.append(text);
            marker.addEventListener("mouseenter", () => {
                if (pinnedKey !== null) return;
                selectCandle(point);
                updateInspector(point);
            });
            marker.addEventListener("click", (event) => {
                event.stopPropagation();
                setPinnedCandle(point);
                openLinkedNews(point);
            });
            eventLayer.append(marker);
        });
        drawInterviewMarkers(namespace);
    }

    function drawInterviewMarkers(namespace) {
        const raw = shell.dataset.interviewMarkers;
        if (!raw) return;
        let markers;
        try {
            markers = JSON.parse(raw);
        } catch {
            return;
        }
        if (!Array.isArray(markers) || !markers.length || !visiblePoints.length) return;
        const placed = [];
        eventLayer.querySelectorAll(".chart-event-marker").forEach((el) => {
            const m = /translate\(([^,]+),([^)]+)\)/.exec(el.getAttribute("transform") || "");
            if (m) {
                placed.push({ x: Number(m[1]), y: Number(m[2]) });
            }
        });
        const collides = (cx, cy) => placed.some((p) => Math.abs(p.x - cx) < 22 && Math.abs(p.y - cy) < 22);
        markers.forEach((item) => {
            const targetDay = Number(item.elapsedDays);
            const label = String(item.label || "");
            if (!Number.isFinite(targetDay) || targetDay < 0 || !label) return;
            const point = visiblePoints.find((pt) => pt.elapsedDays >= targetDay)
                || (visiblePoints.at(-1).elapsedDays + 5 >= targetDay ? visiblePoints.at(-1) : null);
            if (!point) return;
            const minX = plotLeft + 12;
            const maxX = Math.max(minX, plotRight - 12);
            const baseX = Math.max(minX, Math.min(maxX, point.x));
            const baseY = Math.max(14, point.highY - 16);
            const candidates = [
                [baseX, baseY],
                [baseX, baseY - 22],
                [baseX, baseY - 44],
                [Math.max(minX, baseX - 23), baseY],
                [Math.min(maxX, baseX + 23), baseY],
                [Math.max(minX, baseX - 23), Math.max(14, baseY - 22)],
                [Math.min(maxX, baseX + 23), Math.max(14, baseY - 22)],
                [Math.max(minX, baseX - 46), baseY],
                [Math.min(maxX, baseX + 46), baseY]
            ];
            let chosenX = baseX;
            let chosenY = baseY;
            for (const [cx, cy] of candidates) {
                if (cy < 12) continue;
                if (!collides(cx, cy)) {
                    chosenX = cx;
                    chosenY = cy;
                    break;
                }
            }
            placed.push({ x: chosenX, y: chosenY });
            const g = document.createElementNS(namespace, "g");
            g.classList.add("chart-event-marker", "chart-interview-marker");
            g.setAttribute("transform", `translate(${chosenX},${chosenY})`);
            const circle = document.createElementNS(namespace, "circle");
            circle.setAttribute("r", "10");
            circle.setAttribute("fill", label === "말" ? "#e6bc69" : "#f3ead9");
            circle.setAttribute("stroke", label === "말" ? "#b4822a" : "#8b7355");
            circle.setAttribute("stroke-width", "1.5");
            const text = document.createElementNS(namespace, "text");
            text.setAttribute("y", "3.5");
            text.setAttribute("fill", "#241804");
            text.setAttribute("font-weight", "700");
            text.textContent = label;
            const title = document.createElementNS(namespace, "title");
            title.textContent = label === "말" ? "인터뷰 발언일" : "인터뷰 중 매도일";
            g.append(title, circle, text);
            eventLayer.append(g);
        });
    }

    function drawAxes({ min, max, step }, occupiedLabelYs) {
        const namespace = "http://www.w3.org/2000/svg";
        gridLayer.replaceChildren();
        axisLayer.replaceChildren();
        for (let value = Math.ceil(min / step) * step; value <= max; value += step) {
            const y = chartY(value, min, max);
            const line = document.createElementNS(namespace, "line");
            line.classList.add("chart-grid-line");
            line.setAttribute("x1", plotLeft);
            line.setAttribute("x2", plotRight);
            line.setAttribute("y1", y.toFixed(1));
            line.setAttribute("y2", y.toFixed(1));
            gridLayer.append(line);
            if (!occupiedLabelYs.some((occupiedY) => Math.abs(occupiedY - y) < 13)) {
                const label = document.createElementNS(namespace, "text");
                label.classList.add("chart-axis-label");
                label.setAttribute("x", plotRight + 10);
                label.setAttribute("y", (y + 4).toFixed(1));
                label.textContent = formatChartPrice(value);
                axisLayer.append(label);
            }
        }
    }

    function drawDateAxis(source) {
        const namespace = "http://www.w3.org/2000/svg";
        const tickCount = Math.max(2, Math.min(8, Math.floor((plotRight - plotLeft) / 110)));
        const indices = new Set();
        for (let index = 0; index < tickCount; index += 1) {
            indices.add(Math.round(index * (source.length - 1) / Math.max(1, tickCount - 1)));
        }
        dateAxisLayer.replaceChildren();
        indices.forEach((index) => {
            const point = source[index];
            const label = document.createElementNS(namespace, "text");
            label.classList.add("chart-date-label");
            label.setAttribute("x", dateLabelX(point.x));
            label.setAttribute("y", axisBottom + 24);
            label.setAttribute("text-anchor", "middle");
            label.textContent = axisDate(point);
            dateAxisLayer.append(label);
            const line = document.createElementNS(namespace, "line");
            line.classList.add("chart-grid-line", "chart-grid-date");
            line.setAttribute("x1", point.x);
            line.setAttribute("x2", point.x);
            line.setAttribute("y1", plotTop);
            line.setAttribute("y2", axisBottom);
            gridLayer.append(line);
        });
    }

    function axisDate(point) {
        if (!isMonthly()) return point.date;
        const month = ((point.monthIndex % 12) + 12) % 12 + 1;
        const year = Math.floor(point.monthIndex / 12) + 1;
        return year > 0 ? `${year}년 ${month}월` : `시작 전 ${-point.monthIndex}개월`;
    }

    function inspectorDate(point) {
        return axisDate(point) + (isMonthly() && point.monthIndex === currentMonth ? " · 진행 중" : "");
    }

    function dateLabelX(x) {
        return Math.max(plotLeft + 40, Math.min(plotRight - 40, x)).toFixed(1);
    }

    function drawPriceMarkers(source) {
        const highest = source.reduce((result, point) => point.high > result.high ? point : result, source[0]);
        const lowest = source.reduce((result, point) => point.low < result.low ? point : result, source[0]);
        const highY = clippedChartY(highest.high, currentScale.min, currentScale.max);
        const lowY = clippedChartY(lowest.low, currentScale.min, currentScale.max);
        highLine.setAttribute("y1", highY.toFixed(1));
        highLine.setAttribute("y2", highY.toFixed(1));
        lowLine.setAttribute("y1", lowY.toFixed(1));
        lowLine.setAttribute("y2", lowY.toFixed(1));

        const close = points.at(-1).close;
        const { min, max } = currentScale;
        const above = close > max;
        const below = close < min;
        const currentY = clippedChartY(close, min, max);
        currentPriceLine.setAttribute("y1", currentY.toFixed(1));
        currentPriceLine.setAttribute("y2", currentY.toFixed(1));
        setSvgHidden(currentPriceLine, above || below);
        const sameHigh = close === highest.high;
        const sameLow = close === lowest.low;
        const occupied = [];
        const place = (group, valueY, value, prefix, collisionDirection) => {
            let labelY = clamp(valueY, plotTop, plotBottom);
            while (occupied.some((occupiedY) => Math.abs(labelY - occupiedY) < 17)) {
                const nextY = labelY + collisionDirection * 18;
                if (nextY < plotTop || nextY > plotBottom) collisionDirection *= -1;
                labelY += collisionDirection * 18;
            }
            const background = group.querySelector("rect");
            const text = group.querySelector("text");
            const leader = group.querySelector("path");
            leader.setAttribute("d", `M${plotRight} ${valueY}h2L${plotRight + 6} ${labelY}`);
            background.setAttribute("y", (labelY - 8).toFixed(1));
            text.setAttribute("y", (labelY + 4).toFixed(1));
            text.textContent = `${prefix} ${formatChartPrice(value)}`;
            text.style.removeProperty("font-size");
            const available = chartWidth - plotRight - 24;
            const textWidth = text.getComputedTextLength();
            if (textWidth > available) {
                text.style.fontSize = `${parseFloat(getComputedStyle(text).fontSize) * available / textWidth}px`;
            }
            background.setAttribute("width", Math.min(available, Math.ceil(textWidth)) + 12);
            occupied.push(labelY);
            return labelY;
        };
        const currentPrefix = above ? "↑ 현재가" : below ? "↓ 현재가"
            : sameHigh && !sameLow ? "현재가·고가" : sameLow && !sameHigh ? "현재가·저가" : "현재가";
        place(currentAxisLabel, currentY, close, currentPrefix, 1);
        setSvgHidden(highAxisLabel, sameHigh);
        setSvgHidden(highLine, sameHigh);
        if (!sameHigh) place(highAxisLabel, highY, highest.high, "고가", 1);
        const showLow = !sameLow && highest.high !== lowest.low;
        setSvgHidden(lowAxisLabel, !showLow);
        setSvgHidden(lowLine, !showLow);
        if (showLow) place(lowAxisLabel, lowY, lowest.low, "저가", -1);
        return occupied;
    }

    let axisBottom = 244;

    function layoutPlot() {
        chartWidth = chart.clientWidth || chartWidth;
        plotRight = chartWidth - (chartWidth < 500 ? 98 : 118);
        chartHeight = chart.clientHeight || chartHeight;
        axisBottom = chartHeight - 56;
        const interviewZonePx = Math.max(0, Number(shell.dataset.interviewZonePx) || 0);
        plotBottom = Math.max(plotTop + 90, axisBottom - interviewZonePx);
        chart.setAttribute("viewBox", `0 0 ${chartWidth} ${chartHeight}`);
        [plotClip, hoverBand].forEach((rect) => rect?.setAttribute("height", plotBottom - plotTop));
        crosshairY.setAttribute("y2", plotBottom);
        crosshairDate.setAttribute("y", axisBottom + 24);
        fairLowerIndicator.setAttribute("y", plotBottom - 6);
        [plotClip, fairBand].forEach((rect) => {
            rect.setAttribute("x", plotLeft);
            rect.setAttribute("width", plotRight - plotLeft);
        });
        [currentPriceLine, avgPriceLine, highLine, lowLine, crosshairX].forEach((line) => {
            line.setAttribute("x1", plotLeft);
            line.setAttribute("x2", plotRight);
        });
        [highAxisLabel, lowAxisLabel, currentAxisLabel].forEach((group) => {
            group.querySelector("rect").setAttribute("x", plotRight + 6);
            group.querySelector("text").setAttribute("x", plotRight + 12);
        });
        crosshairPriceBackground.setAttribute("x", plotRight + 4);
        crosshairPriceBackground.setAttribute("width", chartWidth - plotRight - 8);
        crosshairPrice.setAttribute("x", plotRight + 10);
    }

    function render() {
        layoutPlot();
        hideCrosshair();
        const series = activeSeries();
        const count = clamp(viewport.count ?? defaultCount(series), minCount(series), defaultCount(series));
        const savedEnd = viewport.end === null ? 0 : series.findIndex((point) => candleKey(point) === viewport.end) + 1;
        visibleEnd = clamp(savedEnd || series.length, count, series.length);
        marketReference = (visibleEnd < series.length && viewport.reference !== null
            ? series.find((point) => candleKey(point) === viewport.reference) : null)
            ?? series[series.length - defaultCount(series)];
        if (viewport.end !== null && (visibleEnd === series.length || viewport.reference === null)) {
            saveViewport(count, visibleEnd, series);
        }
        visiblePoints = series.slice(visibleEnd - count, visibleEnd);
        if (series[0].average5 === undefined) {
            averageValues(series, 5);
            averageValues(series, 20);
        }
        const averagesVisible = enabled.has("average");
        const overlays = [
            { key: "index", line: indexLine, samples: enabled.has("index") && visiblePoints.length > 1
                ? visiblePoints.map(point => marketReference.close * marketRatio(point)) : [] },
            { key: "short", line: shortAverageLine, samples: averagesVisible ? visiblePoints.map(point => point.average5) : [] },
            { key: "long", line: longAverageLine, samples: averagesVisible ? visiblePoints.map(point => point.average20) : [] }
        ];
        currentScale = priceScale(visiblePoints, overlays);
        const { min, max } = currentScale;
        visibleSpacing = candleSpacing(visiblePoints.length);
        const candleWidth = Math.min(viewport.count !== null || period === "18" ? 30 : period === "73" ? 14 : 24, visibleSpacing * 0.62);
        const visibleElements = new Set(visiblePoints.map((point) => point.element));
        points.forEach((point) => point.element.classList.toggle("chart-candle-hidden", !visibleElements.has(point.element)));
        visiblePoints.forEach((point, index) => {
            point.element.classList.toggle("candle-up", point.close >= point.open);
            point.element.classList.toggle("candle-down", point.close < point.open);
            point.x = plotRight - visibleSpacing * (visiblePoints.length - index - 0.5);
            point.highY = chartY(point.high, min, max);
            const lowY = chartY(point.low, min, max);
            const openY = chartY(point.open, min, max);
            point.closeY = chartY(point.close, min, max);
            const wick = point.element.querySelector(".candle-wick");
            const body = point.element.querySelector(".candle-body");
            wick.setAttribute("x1", point.x.toFixed(1));
            wick.setAttribute("x2", point.x.toFixed(1));
            wick.setAttribute("y1", point.highY.toFixed(1));
            wick.setAttribute("y2", lowY.toFixed(1));
            body.setAttribute("x", (point.x - candleWidth / 2).toFixed(1));
            body.setAttribute("width", candleWidth.toFixed(1));
            body.setAttribute("y", Math.min(openY, point.closeY).toFixed(1));
            body.setAttribute("height", Math.max(1, Math.abs(openY - point.closeY)).toFixed(1));
        });

        const latest = visiblePoints[visiblePoints.length - 1];
        const atLatest = visibleEnd === series.length;
        if (avgPriceLine && avgPriceTag && avgBuyPrice > 0) {
            const inRange = avgBuyPrice >= min && avgBuyPrice <= max;
            setSvgHidden(avgPriceLine, !inRange);
            setSvgHidden(avgPriceTag, false);
            const tagRect = avgPriceTag.querySelector("rect");
            const tagText = avgPriceTag.querySelector("text");
            if (inRange) {
                const avgY = chartY(avgBuyPrice, min, max);
                avgPriceLine.setAttribute("y1", avgY.toFixed(1));
                avgPriceLine.setAttribute("y2", avgY.toFixed(1));
                const rectY = clamp(avgY - 19, plotTop, plotBottom - 18);
                tagRect.setAttribute("y", rectY.toFixed(1));
                tagText.setAttribute("y", (rectY + 12).toFixed(1));
                tagText.textContent = `내 평단 ${formatChartPrice(avgBuyPrice)}`;
            } else {
                const isAbove = avgBuyPrice > max;
                const rectY = isAbove ? plotTop + 2 : plotBottom - 20;
                tagRect.setAttribute("y", String(rectY));
                tagText.setAttribute("y", String(rectY + 12));
                tagText.textContent = `${isAbove ? "↑" : "↓"} 내 평단 ${formatChartPrice(avgBuyPrice)}`;
            }
        } else {
            if (avgPriceLine) setSvgHidden(avgPriceLine, true);
            if (avgPriceTag) setSvgHidden(avgPriceTag, true);
        }
        drawLimitOrderLines(min, max);
        const minBars = minCount(series);
        const maxBars = defaultCount(series);
        const zoomRange = minBars === maxBars ? "확대 범위 없음" : `확대 범위 ${minBars}~${maxBars}봉`;
        rangeLabel.textContent = `현재 ${count}봉 · ${isMonthly() ? "월봉" : "5일봉"} · ${zoomRange}${atLatest ? "" : " · 과거 구간"}`;
        dateRangeLabel.textContent = count > 1
            ? `${axisDate(visiblePoints[0])} ~ ${inspectorDate(latest)}` : inspectorDate(latest);
        priceLabelYs = drawPriceMarkers(visiblePoints);
        drawAxes(currentScale, priceLabelYs);
        drawDateAxis(visiblePoints);

        if (enabled.has("fair") && fairLow > 0 && fairHigh > 0) {
            const visibleFairLow = Math.max(min, fairLow);
            const visibleFairHigh = Math.min(max, fairHigh);
            const intersects = visibleFairLow <= visibleFairHigh;
            setSvgHidden(fairBand, !intersects);
            if (intersects) {
                const top = chartY(visibleFairHigh, min, max);
                const bottom = chartY(visibleFairLow, min, max);
                fairBand.setAttribute("y", top.toFixed(1));
                fairBand.setAttribute("height", Math.max(1, bottom - top).toFixed(1));
            }
            setSvgHidden(fairUpperIndicator, fairHigh <= max);
            setSvgHidden(fairLowerIndicator, fairLow >= min);
            fairUpperIndicator.textContent = `적정가 상단 ${formatChartPrice(fairHigh)} ↑`;
            fairLowerIndicator.textContent = `적정가 하단 ${formatChartPrice(fairLow)} ↓`;
        } else {
            setSvgHidden(fairBand, true);
            setSvgHidden(fairUpperIndicator, true);
            setSvgHidden(fairLowerIndicator, true);
        }

        overlays.forEach(overlay => drawOverlay(overlay, min, max));
        if (overlayFitButton) {
            const hasOverlay = enabled.has("index") || enabled.has("average");
            overlayFitButton.hidden = !hasOverlay;
            overlayFitButton.classList.toggle("active", fitOverlays);
            overlayFitButton.setAttribute("aria-pressed", String(fitOverlays));
            overlayFitButton.title = fitOverlays ? "캔들 중심 가격축으로 돌아가기" : "시장 비교선과 이동평균선 전체에 가격축 맞추기";
        }
        drawEvents();
        const pin = visiblePoints.find((point) => candleKey(point) === pinnedKey);
        if (!pin && pinnedKey !== null) setPinnedCandle(null);
        else showPinnedCandle(pin);
    }

    function drawLimitOrderLines(min, max) {
        if (!limitOrdersLayer) return;
        limitOrdersLayer.replaceChildren();
        if (!limitOrders.length) return;
        const svgNs = "http://www.w3.org/2000/svg";
        const orderText = (order) => `${order.label} ${formatChartPrice(order.price)}`;
        const above = [];
        const below = [];
        const byPrice = new Map();
        limitOrders.forEach((order) => {
            if (order.price > max) above.push(order);
            else if (order.price < min) below.push(order);
            else {
                if (!byPrice.has(order.price)) byPrice.set(order.price, []);
                byPrice.get(order.price).push(order);
            }
        });
        const orderClass = (orders) => orders.every(({ type }) => type === "TAKE_PROFIT") ? "limit-profit"
            : orders.every(({ type }) => type === "STOP_LOSS") ? "limit-loss" : "limit-buy";
        const group = (orders) => {
            const g = document.createElementNS(svgNs, "g");
            g.setAttribute("class", `chart-limit-order ${orderClass(orders)}`);
            limitOrdersLayer.appendChild(g);
            return g;
        };
        const labels = [...byPrice].sort(([left], [right]) => right - left).map(([price, orders]) => {
            const y = chartY(price, min, max);
            const line = document.createElementNS(svgNs, "line");
            line.setAttribute("x1", plotLeft);
            line.setAttribute("x2", plotRight);
            line.setAttribute("y1", y.toFixed(1));
            line.setAttribute("y2", y.toFixed(1));
            group(orders).append(line);
            return { y, orders, text: orders.length === 1 ? orderText(orders[0]) : `예약 ${orders.length}건 · ${formatChartPrice(price)}` };
        });
        if (above.length) labels.unshift({ y: plotTop, orders: above, text: `↑ 범위 밖 예약 ${above.length}건` });
        if (below.length) labels.push({ y: plotBottom - 18, orders: below, text: `↓ 범위 밖 예약 ${below.length}건` });
        const labelGap = 18;
        const maxLabels = Math.floor((plotBottom - 18 - plotTop) / labelGap) + 1;
        if (labels.length > maxLabels) {
            const end = below.length ? 1 : 0;
            const folded = labels.splice(maxLabels - 1 - end, labels.length - maxLabels + 1);
            const orders = folded.flatMap((label) => label.orders);
            labels.splice(maxLabels - 1 - end, 0, { y: folded[0].y, orders, text: `다른 예약 ${orders.length}건` });
        }
        let nextY = plotTop;
        labels.forEach((label, index) => {
            const y = clamp(label.y - 17, nextY, plotBottom - 18 - (labels.length - index - 1) * labelGap);
            nextY = y + labelGap;
            const g = group(label.orders);
            const title = document.createElementNS(svgNs, "title");
            title.textContent = label.orders.map(orderText).join(" · ");
            const rect = document.createElementNS(svgNs, "rect");
            rect.setAttribute("y", y);
            rect.setAttribute("height", "16");
            rect.setAttribute("rx", "4");
            const text = document.createElementNS(svgNs, "text");
            text.setAttribute("x", plotRight - 10);
            text.setAttribute("y", y + 11.5);
            text.setAttribute("text-anchor", "end");
            text.textContent = label.text;
            g.append(title, rect, text);
            const width = Math.min(plotRight - plotLeft, text.getComputedTextLength() + 16) - 4;
            rect.setAttribute("x", plotRight - 4 - width);
            rect.setAttribute("width", width);
        });
    }

    function computeRsi(source, windowSize = 14) {
        if (source.length <= windowSize) return null;
        let averageGain = 0;
        let averageLoss = 0;
        for (let i = 1; i <= windowSize; i++) {
            const diff = source[i].close - source[i - 1].close;
            averageGain += Math.max(diff, 0);
            averageLoss += Math.max(-diff, 0);
        }
        averageGain /= windowSize;
        averageLoss /= windowSize;
        // Seed Wilder's averages with the first window, then smooth each new change.
        for (let i = windowSize + 1; i < source.length; i++) {
            const diff = source[i].close - source[i - 1].close;
            averageGain += (Math.max(diff, 0) - averageGain) / windowSize;
            averageLoss += (Math.max(-diff, 0) - averageLoss) / windowSize;
        }
        if (averageGain === 0 && averageLoss === 0) return 50;
        if (averageLoss === 0) return 100;
        const rs = averageGain / averageLoss;
        return Math.round(100 - (100 / (1 + rs)));
    }

    function renderTechnicalSignals() {
        if (!signalsContainer || points.length < 2) return;
        const signals = [];
        const last = points[points.length - 1];
        const lastClose = last.close;

        // 1. 이동평균선 크로스 / 추세 (5봉 vs 20봉)
        if (points.length >= 21) {
            const ma = (endIdx, size) => {
                let s = 0;
                for (let i = endIdx - size + 1; i <= endIdx; i++) s += points[i].close;
                return s / size;
            };
            const cur5 = ma(points.length - 1, 5);
            const cur20 = ma(points.length - 1, 20);
            const prev5 = ma(points.length - 2, 5);
            const prev20 = ma(points.length - 2, 20);
            if (prev5 <= prev20 && cur5 > cur20) {
                signals.push({
                    key: "trend",
                    label: "골든크로스",
                    tone: "up",
                    title: "최근 5봉 평균이 20봉 평균을 넘어섰습니다. 오름세가 시작될 때 나오지만 곧 뒤집히기도 합니다."
                });
            } else if (prev5 >= prev20 && cur5 < cur20) {
                signals.push({
                    key: "trend",
                    label: "데드크로스",
                    tone: "down",
                    title: "최근 5봉 평균이 20봉 평균 아래로 내려왔습니다. 내림세가 시작될 때 나오지만 곧 뒤집히기도 합니다."
                });
            } else if (cur5 > cur20) {
                signals.push({
                    key: "trend",
                    label: "상승 추세",
                    tone: "up-soft",
                    title: "최근 5봉 평균이 20봉 평균보다 높습니다."
                });
            } else if (cur5 < cur20) {
                signals.push({
                    key: "trend",
                    label: "하락 추세",
                    tone: "down-soft",
                    title: "최근 5봉 평균이 20봉 평균보다 낮습니다."
                });
            }
        }

        // 2. RSI (14봉)
        const rsi = computeRsi(points, 14);
        if (rsi !== null) {
            const zone = rsi <= 30 ? "과매도" : rsi >= 70 ? "과매수" : "";
            signals.push({
                key: "rsi",
                label: `RSI(14) ${rsi}${zone ? ` · ${zone}` : ""}`,
                tone: zone ? "hot" : "neutral",
                title: "최근 14봉에서 오른 힘의 비중입니다. 70 이상은 많이 오른 상태, 30 이하는 많이 내린 상태이며 반전 신호는 아닙니다."
            });
        }

        // 3. 적정가 밴드 대비 위치
        if (fairLow > 0 && lastClose < fairLow) {
            const pct = Math.round(((fairLow - lastClose) * 100) / fairLow);
            signals.push({
                key: "fair",
                label: `적정가 하단 (-${Math.max(1, pct)}%)`,
                tone: "buy",
                title: "최근 4분기 실적으로 계산한 적정가 범위보다 낮습니다. 최근 소식은 아직 담기지 않았을 수 있습니다."
            });
        } else if (fairHigh > 0 && lastClose > fairHigh) {
            const pct = Math.round(((lastClose - fairHigh) * 100) / fairHigh);
            signals.push({
                key: "fair",
                label: `적정가 상단 (+${Math.max(1, pct)}%)`,
                tone: "hot",
                title: "최근 4분기 실적으로 계산한 적정가 범위보다 높습니다. 최근 소식은 아직 담기지 않았을 수 있습니다."
            });
        }

        // 4. 최근 1년(73봉) 신고가 / 저점권
        const yearSlice = points.slice(-73);
        if (yearSlice.length === 73) {
            const periodHigh = Math.max(...yearSlice.map((p) => p.high));
            const periodLow = Math.min(...yearSlice.map((p) => p.low));
            if (last.high > Math.max(...yearSlice.slice(0, -1).map((p) => p.high))) {
                signals.push({
                    key: "year",
                    label: "1년 신고가",
                    tone: "up",
                    title: "최신 5일봉 고가가 최근 1년의 이전 고가를 넘어섰습니다."
                });
            } else if (lastClose >= periodHigh * 0.995) {
                signals.push({
                    key: "year",
                    label: "1년 고점권",
                    tone: "up-soft",
                    title: "현재가가 최근 1년 최고가의 0.5% 이내에 있습니다."
                });
            } else if (periodHigh > periodLow * 1.08 && lastClose <= periodLow * 1.03) {
                signals.push({
                    key: "year",
                    label: "1년 저점권",
                    tone: "buy",
                    title: "최근 1년 최저가 부근(하위 3% 이내)에 있습니다."
                });
            }
        }

        const stockKey = detail.dataset.stockDetail || "";
        const heading = document.createElement("span");
        heading.className = "chart-signals-heading";
        heading.textContent = "최신 5일봉 신호";
        const note = document.createElement("p");
        note.className = "chart-signal-note";
        note.hidden = true;
        const chips = signals.map((sig) => {
            const chip = document.createElement("button");
            chip.type = "button";
            chip.className = `chart-signal-chip tone-${sig.tone}`;
            chip.textContent = sig.label;
            chip.title = `5일봉 기준 · ${sig.title}`;
            const isOpen = openSignalState?.stock === stockKey && openSignalState.key === sig.key;
            chip.setAttribute("aria-expanded", String(isOpen));
            if (isOpen) {
                note.textContent = `${sig.label}: ${sig.title}`;
                note.hidden = false;
            }
            chip.addEventListener("click", () => {
                const opening = chip.getAttribute("aria-expanded") !== "true";
                chips.forEach((other) => other.setAttribute("aria-expanded", "false"));
                chip.setAttribute("aria-expanded", String(opening));
                note.textContent = opening ? `${sig.label}: ${sig.title}` : "";
                note.hidden = !opening;
                openSignalState = opening ? { stock: stockKey, key: sig.key } : null;
            });
            return chip;
        });
        signalsContainer.replaceChildren(...(signals.length ? [heading, ...chips, note] : []));
    }

    function saveChartSettings() {
        try {
            settingsStorage.setItem(STOCK_CHART_PERIOD_KEY, period);
            settingsStorage.setItem(STOCK_CHART_TOGGLES_KEY, JSON.stringify([...enabled]));
            settingsStorage.setItem(STOCK_CHART_FIT_OVERLAYS_KEY, String(fitOverlays));
        } catch {
            // 저장 실패는 현재 화면의 차트 조작을 막지 않는다.
        }
    }

    function animateNewCandle() {
        const stockKey = detail.dataset.stockDetail;
        const latest = points[points.length - 1];
        if (!stockKey || !latest) return;
        try {
            const saved = JSON.parse(window.sessionStorage.getItem(STOCK_CHART_LATEST_CANDLE_KEY) || "{}");
            const previousDay = Number(saved[stockKey]);
            if (previousDay > 0 && latest.elapsedDays > previousDay) {
                chart.classList.add("chart-candles-shift");
                latest.element.classList.add("chart-candle-new");
                currentPriceLabel.classList.add("chart-price-updated");
                window.setTimeout(() => {
                    chart.classList.remove("chart-candles-shift");
                    latest.element.classList.remove("chart-candle-new");
                    currentPriceLabel.classList.remove("chart-price-updated");
                }, 440);
            }
            saved[stockKey] = latest.elapsedDays;
            window.sessionStorage.setItem(STOCK_CHART_LATEST_CANDLE_KEY, JSON.stringify(saved));
        } catch {
            // 저장소를 사용할 수 없으면 등장 효과만 생략한다.
        }
    }

    periodButtons.forEach((button) => {
        button.addEventListener("click", () => {
            if (pinnedKey !== null) setPinnedCandle(null);
            period = button.dataset.chartPeriod;
            const series = activeSeries();
            saveViewport(defaultCount(series), series.length, series);
            updatePeriodButtons();
            saveChartSettings();
            render();
        });
    });
    toggleButtons.forEach((button) => {
        button.addEventListener("click", () => {
            const key = button.dataset.chartToggle;
            if (enabled.has(key)) enabled.delete(key); else enabled.add(key);
            const active = enabled.has(key);
            button.classList.toggle("active", active);
            button.setAttribute("aria-pressed", String(active));
            saveChartSettings();
            render();
        });
    });
    const factorsToggle = inspector.querySelector("[data-chart-factors]");
    const factorsNote = inspector.querySelector("[data-chart-factors-note]");
    const currentStockKey = detail.dataset.stockDetail || "";
    if (factorsToggle && factorsNote && factorsNoteStock === currentStockKey) {
        factorsNote.hidden = false;
        factorsToggle.setAttribute("aria-expanded", "true");
    }
    factorsToggle?.addEventListener("click", () => {
        if (!factorsNote) return;
        const opening = factorsNote.hidden;
        factorsNote.hidden = !opening;
        factorsToggle.setAttribute("aria-expanded", String(opening));
        factorsNoteStock = opening ? currentStockKey : null;
    });
    overlayFitButton?.addEventListener("click", () => {
        fitOverlays = !fitOverlays;
        if (fitOverlays && !enabled.has("index") && !enabled.has("average")) {
            enabled.add("index");
            const marketButton = detail.querySelector('[data-chart-toggle="index"]');
            marketButton?.classList.add("active");
            marketButton?.setAttribute("aria-pressed", "true");
        }
        saveChartSettings();
        render();
    });
    newsButton.addEventListener("click", () => {
        setPinnedCandle(inspectedPoint);
        openLinkedNews(inspectedPoint);
    });
    latestButton.addEventListener("click", () => {
        setPinnedCandle(null);
        const series = activeSeries();
        if (visibleEnd !== series.length) setVisibleWindow(visiblePoints.length, series.length, series);
        chart.focus();
    });
    function chartPointer(event) {
        const bounds = chart.getBoundingClientRect();
        return {
            x: (event.clientX - bounds.left) * chartWidth / Math.max(1, bounds.width),
            y: (event.clientY - bounds.top) * chartHeight / Math.max(1, bounds.height)
        };
    }
    function nearestCandle(x) {
        return visiblePoints.reduce((best, point) =>
            Math.abs(point.x - x) < Math.abs(best.x - x) ? point : best, visiblePoints[0]);
    }

    function insidePlot({ x, y }) {
        return x >= plotLeft && x <= plotRight && y >= 12 && y <= plotBottom;
    }

    function setVisibleWindow(count, end, series) {
        const nextEnd = clamp(end, count, series.length);
        if (count === visiblePoints.length && nextEnd === visibleEnd) return false;
        saveViewport(count, nextEnd, series);
        render();
        return true;
    }

    function zoom(direction, x) {
        const series = activeSeries();
        const oldCount = visiblePoints.length;
        const step = Math.max(1, Math.round(oldCount * 0.18));
        const count = clamp(oldCount + step * direction, minCount(series), defaultCount(series));
        if (count === oldCount) return false;
        // Keep the candle under the pointer at the same horizontal position.
        const fromRight = (plotRight - x) / visibleSpacing;
        const newSpacing = candleSpacing(count);
        const end = visibleEnd + Math.round((plotRight - x) / newSpacing - fromRight);
        return setVisibleWindow(count, end, series);
    }

    chart.addEventListener("wheel", (event) => {
        if (event.ctrlKey || event.metaKey || Math.abs(event.deltaY) <= Math.abs(event.deltaX)) return;
        event.preventDefault();
        if (drag) return;
        const position = chartPointer(event);
        if (insidePlot(position)) zoom(Math.sign(event.deltaY), position.x);
    }, { passive: false });

    chart.addEventListener("pointerdown", (event) => {
        if (!event.isPrimary || event.button !== 0) return;
        suppressClick = false;
        if (!insidePlot(chartPointer(event)) || visiblePoints.length === activeSeries().length) return;
        drag = { id: event.pointerId, x: event.clientX, end: visibleEnd, spacing: visibleSpacing, moved: false };
    });
    chart.addEventListener("pointermove", (event) => {
        if (drag?.id !== event.pointerId) return;
        const distance = event.clientX - drag.x;
        if (!drag.moved) {
            if (Math.abs(distance) < 6) return;
            drag.moved = true;
            suppressClick = true;
            chart.setPointerCapture(event.pointerId);
            chart.classList.add("chart-panning");
            hideCrosshair();
        }
        pendingEnd = drag.end - Math.round(distance / drag.spacing);
        if (!panFrame) {
            panFrame = requestAnimationFrame(() => {
                panFrame = 0;
                setVisibleWindow(visiblePoints.length, pendingEnd, activeSeries());
            });
        }
    });
    function finishDrag(event) {
        if (drag?.id !== event.pointerId) return;
        if (panFrame) {
            cancelAnimationFrame(panFrame);
            panFrame = 0;
            if (event.type !== "pointercancel") setVisibleWindow(visiblePoints.length, pendingEnd, activeSeries());
        }
        drag = null;
        chart.classList.remove("chart-panning");
    }
    chart.addEventListener("pointerup", finishDrag);
    chart.addEventListener("pointercancel", finishDrag);
    chart.addEventListener("lostpointercapture", finishDrag);
    chart.addEventListener("pointerleave", (event) => {
        if (drag && !drag.moved) finishDrag(event);
    });
    chart.addEventListener("click", (event) => {
        if (!suppressClick) return;
        suppressClick = false;
        event.stopImmediatePropagation();
    }, true);
    chart.addEventListener("click", (event) => {
        const position = chartPointer(event);
        if (!insidePlot(position)) return;
        const point = nearestCandle(position.x);
        setPinnedCandle(candleKey(point) === pinnedKey ? null : point);
    });
    chart.addEventListener("keydown", (event) => {
        if (event.key === "+" || event.key === "=" || event.key === "-") {
            event.preventDefault();
            zoom(event.key === "-" ? 1 : -1, (plotLeft + plotRight) / 2);
        } else if (event.key === "Escape" && pinnedKey !== null) {
            setPinnedCandle(null);
        } else if (event.key === "ArrowLeft" || event.key === "ArrowRight") {
            event.preventDefault();
            const direction = event.key === "ArrowLeft" ? -1 : 1;
            if (event.shiftKey) {
                setVisibleWindow(visiblePoints.length, visibleEnd + direction * Math.max(1, Math.round(visiblePoints.length / 4)), activeSeries());
                return;
            }
            const currentIndex = pinnedKey === null ? visiblePoints.length - 1 :
                visiblePoints.findIndex((point) => candleKey(point) === pinnedKey);
            const index = Math.max(0, Math.min(visiblePoints.length - 1, currentIndex + direction));
            setPinnedCandle(visiblePoints[index]);
        }
    });
    chart.addEventListener("mousemove", (event) => {
        if (pinnedKey !== null || drag?.moved) return;
        const { x, y } = chartPointer(event);
        if (x < plotLeft || x > plotRight || y < 12 || y > plotBottom) {
            if (selectedCandle) showPinnedCandle(null);
            return;
        }
        const pointerY = clamp(y, plotTop, plotBottom);
        const nearest = nearestCandle(x);
        selectCandle(nearest);
        updateInspector(nearest);
        setSvgHidden(crosshairX, false);
        setSvgHidden(crosshairY, false);
        setSvgHidden(crosshairPriceBackground, false);
        setSvgHidden(crosshairPrice, false);
        setSvgHidden(crosshairDate, false);
        crosshairX.setAttribute("y1", pointerY.toFixed(1));
        crosshairX.setAttribute("y2", pointerY.toFixed(1));
        crosshairY.setAttribute("x1", nearest.x.toFixed(1));
        crosshairY.setAttribute("x2", nearest.x.toFixed(1));
        const pointerPrice = currentScale.max - (pointerY - plotTop) * (currentScale.max - currentScale.min) / (plotBottom - plotTop);
        const priceBadgeWidth = chartWidth - plotRight - 8;
        const priceBadgeX = priceLabelYs.some((labelY) => Math.abs(labelY - pointerY) < 17)
            ? plotRight - priceBadgeWidth - 6 : plotRight + 4;
        crosshairPriceBackground.setAttribute("x", priceBadgeX);
        crosshairPrice.setAttribute("x", priceBadgeX + 6);
        crosshairPriceBackground.setAttribute("y", (pointerY - 8).toFixed(1));
        crosshairPrice.setAttribute("y", (pointerY + 4).toFixed(1));
        crosshairPrice.textContent = formatChartPrice(pointerPrice);
        crosshairDate.setAttribute("x", dateLabelX(nearest.x));
        crosshairDate.textContent = inspectorDate(nearest);
    });
    function hideCrosshair() {
        setSvgHidden(crosshairX, true);
        setSvgHidden(crosshairY, true);
        setSvgHidden(crosshairPriceBackground, true);
        setSvgHidden(crosshairPrice, true);
        setSvgHidden(crosshairDate, true);
    }
    chart.addEventListener("mouseleave", () => {
        if (pinnedKey === null) showPinnedCandle(null);
    });
    render();
    renderTechnicalSignals();
    animateNewCandle();
    const onInterviewRelayout = () => render();
    shell.addEventListener("stock:chart-relayout", onInterviewRelayout);
    const resizeObserver = new ResizeObserver(() => {
        if (chart.clientWidth && (chart.clientWidth !== chartWidth || chart.clientHeight !== chartHeight)) render();
    });
    resizeObserver.observe(chart);
    return () => {
        shell.removeEventListener("stock:chart-relayout", onInterviewRelayout);
        resizeObserver.disconnect();
        dialogListeners.abort();
        newsRequest?.abort();
        if (panFrame) cancelAnimationFrame(panFrame);
    };
}
