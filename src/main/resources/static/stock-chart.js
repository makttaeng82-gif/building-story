const STOCK_CHART_PERIOD_KEY = "buildingStory.stockChartPeriod";
const STOCK_CHART_TOGGLES_KEY = "buildingStory.stockChartToggles";
const STOCK_CHART_LATEST_CANDLE_KEY = "buildingStory.stockChartLatestCandle";
const STOCK_CHART_PIN_KEY = "buildingStory.stockChartPin";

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
        earnings: element.dataset.earnings === "true",
        dividend: element.dataset.dividend === "true",
        x: 0,
        closeY: 0,
        highY: 0
    }));
    const periodButtons = detail.querySelectorAll("[data-chart-period]");
    const toggleButtons = detail.querySelectorAll("[data-chart-toggle]");
    const rangeLabel = detail.querySelector("[data-chart-range-label]");
    const inspector = shell.querySelector("[data-chart-inspector]");
    const latestButton = inspector.querySelector("[data-chart-latest]");
    const newsButton = inspector.querySelector("[data-chart-news-open]");
    const newsItems = new Map(Array.from(document.querySelectorAll("[data-stock-news-open]"),
        (item) => [item.dataset.stockNewsOpen, item]));
    const newsDialog = document.querySelector("[data-stock-news-dialog]");
    const linkedNewsList = newsDialog.querySelector("[data-stock-chart-news-list]");
    const newsBackButton = newsDialog.querySelector("[data-stock-news-back]");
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
    const legend = shell.querySelector("[data-chart-legend]");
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
    let currentScale = { min: 0, max: 1 };
    let visibleSpacing = 0;
    let selectedCandle = null;
    let pinnedKey = null;
    let inspectedPoint = null;

    try {
        const savedPeriod = settingsStorage.getItem(STOCK_CHART_PERIOD_KEY);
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
    } catch {
        // 저장소를 사용할 수 없는 환경에서는 기본 차트 설정을 사용한다.
    }

    periodButtons.forEach((button) => button.classList.toggle("active", button.dataset.chartPeriod === period));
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

    const chartY = (value, min, max) => 24 + (max - value) * 220 / Math.max(1, max - min);
    const clippedChartY = (value, min, max) => Math.max(24, Math.min(244, chartY(value, min, max)));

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
                earnings: group.points.some((point) => point.earnings),
                dividend: group.points.some((point) => point.dividend)
            };
        });
    }

    function selectedSeries() {
        if (period === "18" || period === "73") {
            const count = Number(period);
            return {
                calculationPoints: points,
                points: points.slice(Math.max(0, points.length - count)),
                interval: "5일봉"
            };
        }
        const monthlyPoints = aggregateMonthly(points);
        return {
            calculationPoints: monthlyPoints,
            points: period === "all" ? monthlyPoints : monthlyPoints.slice(Math.max(0, monthlyPoints.length - 36)),
            interval: "월봉"
        };
    }

    function priceScale(source) {
        const rawMin = Math.min(...source.map((point) => point.low));
        const rawMax = Math.max(...source.map((point) => point.high));
        const latest = source[source.length - 1];
        const paddingRatio = period === "18" ? 0.10 : period === "73" ? 0.08 : 0.05;
        const minimumSpanRatio = period === "18" ? 0.025 : period === "73" ? 0.06 : 0.12;
        const rawSpan = Math.max(1, rawMax - rawMin);
        const targetSpan = Math.max(rawSpan * (1 + paddingRatio * 2), latest.close * minimumSpanRatio, 1);
        const midpoint = (rawMin + rawMax) / 2;
        const preliminaryMin = Math.max(0, midpoint - targetSpan / 2);
        const preliminaryMax = midpoint + targetSpan / 2;
        const step = nicePriceStep((preliminaryMax - preliminaryMin) / 4);
        let max = Math.ceil(preliminaryMax / step) * step;
        let min = max - step * 4;
        if (min > preliminaryMin) {
            min = Math.floor(preliminaryMin / step) * step;
            max = min + step * 4;
        }
        if (min < 0) {
            min = 0;
            max = step * 4;
        }
        return { min, max, step };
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

    function averagePoints(source, windowSize, min, max) {
        return source.filter((point) => point[`average${windowSize}`] !== null)
                .map((point) => `${point.x},${clippedChartY(point[`average${windowSize}`], min, max).toFixed(1)}`)
                .join(" ");
    }

    function updateLegend(point) {
        if (!legend || !point) return;
        const baseIndex = Math.max(1, visiblePoints[0].index);
        const monthly = period === "219" || period === "all";
        const showShort = enabled.has("average") && point.average5 !== null;
        const showLong = enabled.has("average") && point.average20 !== null;
        fairLegend.toggleAttribute("hidden", !enabled.has("fair"));
        indexLegend.toggleAttribute("hidden", !enabled.has("index"));
        shortLegend.toggleAttribute("hidden", !showShort);
        longLegend.toggleAttribute("hidden", !showLong);
        fairLegend.textContent = `적정가 ${formatChartPrice(fairLow)} - ${formatChartPrice(fairHigh)}`;
        indexLegend.textContent = `시장 ${formatPercent((point.index - baseIndex) * 100 / baseIndex)}`;
        shortLegend.textContent = `MA5${monthly ? "월" : ""} ${formatChartPrice(point.average5 || 0)}`;
        longLegend.textContent = `MA20${monthly ? "월" : ""} ${formatChartPrice(point.average20 || 0)}`;
        legend.toggleAttribute("hidden", !enabled.has("fair") && !enabled.has("index") && !showShort && !showLong);
    }

    function updateInspector(point) {
        if (!inspector || !point) return;
        inspectedPoint = point;
        inspector.querySelector("[data-chart-date]").textContent = point.date;
        const change = inspector.querySelector("[data-chart-change]");
        change.textContent = point.changeText;
        change.className = point.changeDirection ?? (point.close > point.open ? "up" : point.close < point.open ? "down" : "flat");
        inspector.querySelector("[data-chart-open]").textContent = point.openText;
        inspector.querySelector("[data-chart-high]").textContent = point.highText;
        inspector.querySelector("[data-chart-low]").textContent = point.lowText;
        inspector.querySelector("[data-chart-close]").textContent = point.closeText;
        const factors = inspector.querySelector("[data-chart-factors]");
        factors.textContent = point.factorText;
        factors.hidden = !point.factorText;
        const title = point.news.length === 1 ? point.news[0].title : "";
        newsButton.hidden = point.news.length === 0;
        newsButton.textContent = title || `연결 뉴스 ${point.news.length}건`;
        newsButton.title = title;
        updateLegend(point);
    }

    function openLinkedNews(point) {
        if (!point?.news.length) return;
        const single = point.news.length === 1 && newsItems.get(point.news[0].id);
        if (single) {
            single.click();
            return;
        }
        newsDialog.querySelectorAll("[data-stock-news-detail]").forEach((article) => { article.hidden = true; });
        newsDialog.querySelector("[data-stock-news-heading]").textContent = `연결 뉴스 ${point.news.length}건`;
        linkedNewsList.replaceChildren(...point.news.map((article) => {
            const row = document.createElement("li");
            const badge = document.createElement("span");
            badge.className = `stock-news-kind ${article.kind}`;
            badge.textContent = article.category;
            const date = document.createElement("span");
            date.textContent = article.date;
            const feedItem = newsItems.get(article.id);
            const headline = document.createElement(feedItem ? "button" : "span");
            headline.textContent = article.title;
            if (feedItem) {
                headline.type = "button";
                headline.dataset.articleId = article.id;
                headline.addEventListener("click", () => feedItem.click());
            }
            row.append(badge, date, headline);
            return row;
        }));
        linkedNewsList.hidden = false;
        linkedNewsList.scrollTop = 0;
        newsBackButton.hidden = true;
        newsDialog.showModal();
        onNewsOpen();
        newsDialog.querySelector("[data-stock-news-close]")?.focus();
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
        latestButton.hidden = !point;
        hideCrosshair();
        selectCandle(point);
        updateInspector(point ?? visiblePoints.at(-1));
    }

    function drawEvents() {
        eventLayer.replaceChildren();
        if (!enabled.has("events")) return;
        const namespace = "http://www.w3.org/2000/svg";
        visiblePoints.forEach((point) => {
            const eventCodes = [];
            if (point.news.length > 0) eventCodes.push("N");
            if (point.earnings) eventCodes.push("E");
            if (point.dividend) eventCodes.push("D");
            if (eventCodes.length === 0) return;
            const primaryCode = eventCodes[0];
            const marker = document.createElementNS(namespace, "g");
            marker.classList.add("chart-event-marker", `chart-event-${primaryCode.toLowerCase()}`);
            if (eventCodes.length > 1) marker.classList.add("chart-event-multiple");
            marker.setAttribute("transform", `translate(${point.x},${Math.max(16, point.highY - 13)})`);
            const circle = document.createElementNS(namespace, "circle");
            circle.setAttribute("r", eventCodes.length > 1 ? "7" : "6");
            const text = document.createElementNS(namespace, "text");
            text.setAttribute("y", "3");
            text.textContent = eventCodes.length > 1 ? `${primaryCode}·${eventCodes.length}` : primaryCode;
            const title = document.createElementNS(namespace, "title");
            const descriptions = [];
            if (point.news.length > 0) descriptions.push(
                point.news.length === 1 ? point.news[0].title : `연결 뉴스 ${point.news.length}건`);
            if (point.earnings) descriptions.push("분기 실적 발표");
            if (point.dividend) descriptions.push("배당 지급");
            title.textContent = descriptions.join(" · ");
            marker.append(title, circle, text);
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
    }

    function drawAxes(min, max, occupiedLabelYs) {
        const namespace = "http://www.w3.org/2000/svg";
        gridLayer.replaceChildren();
        axisLayer.replaceChildren();
        for (let index = 0; index < 5; index += 1) {
            const ratio = index / 4;
            const y = 24 + ratio * 220;
            const value = max - (max - min) * ratio;
            const line = document.createElementNS(namespace, "line");
            line.classList.add("chart-grid-line");
            line.setAttribute("x1", "20");
            line.setAttribute("x2", "700");
            line.setAttribute("y1", y.toFixed(1));
            line.setAttribute("y2", y.toFixed(1));
            gridLayer.append(line);
            if (!occupiedLabelYs.some((occupiedY) => Math.abs(occupiedY - y) < 13)) {
                const label = document.createElementNS(namespace, "text");
                label.classList.add("chart-axis-label");
                label.setAttribute("x", "710");
                label.setAttribute("y", (y + 4).toFixed(1));
                label.textContent = formatChartPrice(value);
                axisLayer.append(label);
            }
        }
    }

    function drawDateAxis(source) {
        const namespace = "http://www.w3.org/2000/svg";
        const tickCount = period === "18" ? 4 : 5;
        const indices = new Set();
        for (let index = 0; index < tickCount; index += 1) {
            indices.add(Math.round(index * (source.length - 1) / Math.max(1, tickCount - 1)));
        }
        dateAxisLayer.replaceChildren();
        indices.forEach((index) => {
            const point = source[index];
            const label = document.createElementNS(namespace, "text");
            label.classList.add("chart-date-label");
            label.setAttribute("x", Math.max(46, point.x).toFixed(1));
            label.setAttribute("y", "282");
            label.setAttribute("text-anchor", "middle");
            if (period === "219" || period === "all") {
                const daysAgo = source[source.length - 1].elapsedDays - point.elapsedDays;
                const month = ((point.monthIndex % 12) + 12) % 12 + 1;
                label.textContent = daysAgo >= 330 ? `${Math.round(daysAgo / 365)}년 전` : `${month}월`;
            } else {
                label.textContent = point.date;
            }
            dateAxisLayer.append(label);
        });
    }

    function drawExtremes(source, currentY) {
        const highest = source.reduce((result, point) => point.high > result.high ? point : result, source[0]);
        const lowest = source.reduce((result, point) => point.low < result.low ? point : result, source[0]);
        const highY = clippedChartY(highest.high, currentScale.min, currentScale.max);
        const lowY = clippedChartY(lowest.low, currentScale.min, currentScale.max);
        highLine.setAttribute("y1", highY.toFixed(1));
        highLine.setAttribute("y2", highY.toFixed(1));
        lowLine.setAttribute("y1", lowY.toFixed(1));
        lowLine.setAttribute("y2", lowY.toFixed(1));

        const occupied = [currentY];
        const place = (group, valueY, value, prefix, collisionDirection) => {
            let labelY = Math.max(24, Math.min(244, valueY));
            while (occupied.some((occupiedY) => Math.abs(labelY - occupiedY) < 17)) {
                labelY = Math.max(24, Math.min(244, labelY + collisionDirection * 18));
                if (labelY === 24 || labelY === 244) break;
            }
            const background = group.querySelector("rect");
            const text = group.querySelector("text");
            background.setAttribute("y", (labelY - 8).toFixed(1));
            text.setAttribute("y", (labelY + 4).toFixed(1));
            text.textContent = `${prefix} ${formatChartPrice(value)}`;
            occupied.push(labelY);
            return labelY;
        };
        const highLabelY = place(highAxisLabel, highY, highest.high, "고", 1);
        const lowLabelY = place(lowAxisLabel, lowY, lowest.low, "저", -1);
        return { highLabelY, lowLabelY };
    }

    function render() {
        const selection = selectedSeries();
        visiblePoints = selection.points;
        currentScale = priceScale(visiblePoints);
        const { min, max } = currentScale;
        averageValues(selection.calculationPoints, 5);
        averageValues(selection.calculationPoints, 20);
        visibleSpacing = visiblePoints.length <= 1 ? 0 : 630 / (visiblePoints.length - 1);
        const candleWidth = Math.max(2, Math.min(8, visibleSpacing * 0.55));
        const visibleElements = new Set(visiblePoints.map((point) => point.element));
        points.forEach((point) => point.element.classList.toggle("chart-candle-hidden", !visibleElements.has(point.element)));
        visiblePoints.forEach((point, index) => {
            point.element.classList.toggle("candle-up", point.close >= point.open);
            point.element.classList.toggle("candle-down", point.close < point.open);
            point.x = 36 + visibleSpacing * index;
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
            body.setAttribute("height", Math.max(2, Math.abs(openY - point.closeY)).toFixed(1));
        });

        const latest = visiblePoints[visiblePoints.length - 1];
        const currentY = chartY(latest.close, min, max);
        currentPriceLine.setAttribute("y1", currentY.toFixed(1));
        currentPriceLine.setAttribute("y2", currentY.toFixed(1));
        currentPriceLabel.setAttribute("y", currentY.toFixed(1));
        currentPriceLabel.textContent = latest.closeText;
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
                const rectY = Math.max(24, Math.min(226, avgY - 19));
                tagRect.setAttribute("y", rectY.toFixed(1));
                tagText.setAttribute("y", (rectY + 12).toFixed(1));
                tagText.textContent = `내 평단 ${formatChartPrice(avgBuyPrice)}`;
            } else {
                const isAbove = avgBuyPrice > max;
                const rectY = isAbove ? 26 : 224;
                tagRect.setAttribute("y", String(rectY));
                tagText.setAttribute("y", String(rectY + 12));
                tagText.textContent = `${isAbove ? "↑" : "↓"} 내 평단 ${formatChartPrice(avgBuyPrice)}`;
            }
        } else {
            if (avgPriceLine) setSvgHidden(avgPriceLine, true);
            if (avgPriceTag) setSvgHidden(avgPriceTag, true);
        }
        drawLimitOrderLines(min, max);
        renderTechnicalSignals();
        rangeLabel.textContent = `최근 ${visiblePoints.length}개 · ${selection.interval}`;
        drawDateAxis(visiblePoints);
        const extremeLabels = drawExtremes(visiblePoints, currentY);
        drawAxes(min, max, [currentY, extremeLabels.highLabelY, extremeLabels.lowLabelY]);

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

        if (enabled.has("index") && visiblePoints.length > 1) {
            const baseClose = visiblePoints[0].close;
            const baseIndex = Math.max(1, visiblePoints[0].index);
            setSvgHidden(indexLine, false);
            indexLine.setAttribute("points", visiblePoints.map((point) => {
                const comparablePrice = baseClose * point.index / baseIndex;
                return `${point.x.toFixed(1)},${clippedChartY(comparablePrice, min, max).toFixed(1)}`;
            }).join(" "));
        } else {
            setSvgHidden(indexLine, true);
        }

        const averagesVisible = enabled.has("average");
        setSvgHidden(shortAverageLine, !averagesVisible);
        setSvgHidden(longAverageLine, !averagesVisible);
        if (averagesVisible) {
            shortAverageLine.setAttribute("points", averagePoints(visiblePoints, 5, min, max));
            longAverageLine.setAttribute("points", averagePoints(visiblePoints, 20, min, max));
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
        limitOrders.forEach((order, idx) => {
            const cls = order.type === "TAKE_PROFIT" ? "limit-profit"
                    : order.type === "STOP_LOSS" ? "limit-loss" : "limit-buy";
            const inRange = order.price >= min && order.price <= max;
            const g = document.createElementNS(svgNs, "g");
            g.setAttribute("class", `chart-limit-order ${cls}`);
            const textLabel = `${inRange ? "" : (order.price > max ? "↑ " : "↓ ")}${order.label} ${formatChartPrice(order.price)}`;
            if (inRange) {
                const y = chartY(order.price, min, max);
                const line = document.createElementNS(svgNs, "line");
                line.setAttribute("x1", "20");
                line.setAttribute("x2", "700");
                line.setAttribute("y1", y.toFixed(1));
                line.setAttribute("y2", y.toFixed(1));
                g.appendChild(line);

                const rectY = Math.max(24, Math.min(226, y - 18));
                const rect = document.createElementNS(svgNs, "rect");
                rect.setAttribute("x", "528");
                rect.setAttribute("y", rectY.toFixed(1));
                rect.setAttribute("width", "168");
                rect.setAttribute("height", "16");
                rect.setAttribute("rx", "4");
                const text = document.createElementNS(svgNs, "text");
                text.setAttribute("x", "690");
                text.setAttribute("y", (rectY + 11.5).toFixed(1));
                text.setAttribute("text-anchor", "end");
                text.textContent = textLabel;
                g.append(rect, text);
            } else {
                const isAbove = order.price > max;
                const rectY = isAbove ? (26 + idx * 19) : (226 - idx * 19);
                const rect = document.createElementNS(svgNs, "rect");
                rect.setAttribute("x", "528");
                rect.setAttribute("y", String(rectY));
                rect.setAttribute("width", "168");
                rect.setAttribute("height", "16");
                rect.setAttribute("rx", "4");
                const text = document.createElementNS(svgNs, "text");
                text.setAttribute("x", "690");
                text.setAttribute("y", String(rectY + 11.5));
                text.setAttribute("text-anchor", "end");
                text.textContent = textLabel;
                g.append(rect, text);
            }
            limitOrdersLayer.appendChild(g);
        });
    }

    function computeRsi(source, windowSize = 14) {
        if (source.length <= windowSize) return null;
        let gains = 0;
        let losses = 0;
        const start = source.length - windowSize;
        for (let i = start; i < source.length; i++) {
            const diff = source[i].close - source[i - 1].close;
            if (diff > 0) gains += diff;
            else losses -= diff;
        }
        if (gains === 0 && losses === 0) return 50;
        if (losses === 0) return 100;
        const rs = (gains / windowSize) / (losses / windowSize);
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
                    label: "✨ 골든크로스",
                    tone: "up",
                    title: "단기(5봉) 이평선이 장기(20봉) 이평선을 상향 돌파했습니다 · 상승 추세 전환 신호"
                });
            } else if (prev5 >= prev20 && cur5 < cur20) {
                signals.push({
                    label: "⚠ 데드크로스",
                    tone: "down",
                    title: "단기(5봉) 이평선이 장기(20봉) 이평선을 하향 이탈했습니다 · 하락 추세 전환 주의"
                });
            } else if (cur5 > cur20) {
                signals.push({
                    label: "📈 상승 추세",
                    tone: "up-soft",
                    title: "단기 이평선이 장기 이평선 위에 있는 정배열 상승 구간입니다"
                });
            } else if (cur5 < cur20) {
                signals.push({
                    label: "📉 하락 추세",
                    tone: "down-soft",
                    title: "단기 이평선이 장기 이평선 아래에 있는 역배열 하락 구간입니다"
                });
            }
        }

        // 2. RSI (14봉)
        const rsi = computeRsi(points, 14);
        if (rsi !== null) {
            if (rsi <= 30) {
                signals.push({
                    label: `💧 과매도 RSI ${rsi}`,
                    tone: "buy",
                    title: "최근 단기 낙폭이 과도한 구간입니다 · 적정가 대비 저평가라면 기술적 반등을 노려볼 수 있습니다"
                });
            } else if (rsi >= 70) {
                signals.push({
                    label: `🔥 과매수 RSI ${rsi}`,
                    tone: "hot",
                    title: "최근 단기 상승이 가파른 과열 구간입니다 · 분할 익절이나 추격 매수 주의가 필요합니다"
                });
            } else {
                signals.push({
                    label: `RSI ${rsi}`,
                    tone: "neutral",
                    title: "최근 14봉 상대강도지수입니다 (30 이하 과매도 · 70 이상 과매수)"
                });
            }
        }

        // 3. 적정가 밴드 대비 위치
        if (fairLow > 0 && lastClose < fairLow) {
            const pct = Math.round(((fairLow - lastClose) * 100) / fairLow);
            signals.push({
                label: `💎 적정가 하단 (-${Math.max(1, pct)}%)`,
                tone: "buy",
                title: "실적 기반 적정가보다 저평가 구간입니다 · 매 5일봉마다 적정가 회귀 상승 압력이 작용합니다"
            });
        } else if (fairHigh > 0 && lastClose > fairHigh) {
            const pct = Math.round(((lastClose - fairHigh) * 100) / fairHigh);
            signals.push({
                label: `🎈 적정가 상단 (+${Math.max(1, pct)}%)`,
                tone: "hot",
                title: "실적 기반 적정가보다 고평가 구간입니다 · 매 5일봉마다 적정가 회귀 하락 압력이 작용합니다"
            });
        }

        // 4. 최근 1년(73봉) 신고가 / 저점권
        const yearSlice = points.slice(-73);
        if (yearSlice.length >= 10) {
            const periodHigh = Math.max(...yearSlice.map((p) => p.high));
            const periodLow = Math.min(...yearSlice.map((p) => p.low));
            if (lastClose >= periodHigh * 0.995) {
                signals.push({
                    label: "🏆 1년 신고가",
                    tone: "up",
                    title: "최근 1년 구간 최고가 수준을 돌파·유지하고 있습니다"
                });
            } else if (periodHigh > periodLow * 1.08 && lastClose <= periodLow * 1.03) {
                signals.push({
                    label: "📍 1년 저점권",
                    tone: "buy",
                    title: "최근 1년 최저가 부근(하위 3% 이내)에 근접해 있습니다"
                });
            }
        }

        signalsContainer.replaceChildren(...signals.map((sig) => {
            const chip = document.createElement("span");
            chip.className = `chart-signal-chip tone-${sig.tone}`;
            chip.textContent = sig.label;
            chip.title = sig.title;
            return chip;
        }));
    }

    function saveChartSettings() {
        try {
            settingsStorage.setItem(STOCK_CHART_PERIOD_KEY, period);
            settingsStorage.setItem(STOCK_CHART_TOGGLES_KEY, JSON.stringify([...enabled]));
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
            if (period !== button.dataset.chartPeriod && pinnedKey !== null) setPinnedCandle(null);
            period = button.dataset.chartPeriod;
            periodButtons.forEach((item) => item.classList.toggle("active", item === button));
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
    newsButton.addEventListener("click", () => {
        setPinnedCandle(inspectedPoint);
        openLinkedNews(inspectedPoint);
    });
    latestButton.addEventListener("click", () => {
        setPinnedCandle(null);
        chart.focus();
    });
    function chartPointer(event) {
        const bounds = chart.getBoundingClientRect();
        return {
            x: (event.clientX - bounds.left) * 860 / Math.max(1, bounds.width),
            y: (event.clientY - bounds.top) * 300 / Math.max(1, bounds.height)
        };
    }
    function nearestCandle(x) {
        return visiblePoints.reduce((best, point) =>
            Math.abs(point.x - x) < Math.abs(best.x - x) ? point : best, visiblePoints[0]);
    }
    chart.addEventListener("click", (event) => {
        const { x, y } = chartPointer(event);
        if (x < 20 || x > 700 || y < 12 || y > 244) return;
        const point = nearestCandle(x);
        setPinnedCandle(candleKey(point) === pinnedKey ? null : point);
    });
    chart.addEventListener("keydown", (event) => {
        if (event.key === "Escape" && pinnedKey !== null) {
            setPinnedCandle(null);
        } else if (event.key === "ArrowLeft" || event.key === "ArrowRight") {
            event.preventDefault();
            const currentIndex = pinnedKey === null ? visiblePoints.length - 1 :
                visiblePoints.findIndex((point) => candleKey(point) === pinnedKey);
            const direction = event.key === "ArrowLeft" ? -1 : 1;
            const index = Math.max(0, Math.min(visiblePoints.length - 1, currentIndex + direction));
            setPinnedCandle(visiblePoints[index]);
        }
    });
    chart.addEventListener("mousemove", (event) => {
        if (pinnedKey !== null) return;
        const { x, y } = chartPointer(event);
        const pointerY = Math.max(24, Math.min(244, y));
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
        const pointerPrice = currentScale.max - (pointerY - 24) * (currentScale.max - currentScale.min) / 220;
        crosshairPriceBackground.setAttribute("y", (pointerY - 8).toFixed(1));
        crosshairPrice.setAttribute("y", (pointerY + 4).toFixed(1));
        crosshairPrice.textContent = formatChartPrice(pointerPrice);
        crosshairDate.setAttribute("x", Math.max(46, nearest.x).toFixed(1));
        crosshairDate.textContent = nearest.date;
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
    animateNewCandle();
}
