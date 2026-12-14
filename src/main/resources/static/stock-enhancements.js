/*
 * 주식 화면 UX 보완 모듈:
 * 1) 보유종목 추가 매수 시 실시간 예상 평단가 + 예상 평가손익/수익률 변화 계산기
 * 2) 지정가 자동 매수 · 익절 · 손절 예약 주문 빠른 프리셋 & 실시간 요약 문구
 */
export function setupStockEnhancements() {
    const sideDetail = document.querySelector("[data-stock-side-detail]");
    if (!sideDetail) {
        return;
    }

    const readPrice = () => Number(sideDetail.dataset.stockPrice || 0);
    const ownedQty = Number(sideDetail.dataset.ownedQuantity || 0);
    const ownedAvg = Number(sideDetail.dataset.ownedAvgPrice || 0);
    const buyForm = sideDetail.querySelector("[data-stock-buy-form]");
    const qtyInput = buyForm?.querySelector("[data-stock-order-quantity]");
    const avgPreview = buyForm?.querySelector("[data-stock-avg-preview]");

    function formatWon(value) {
        return `${Math.round(value).toLocaleString("ko-KR")}원`;
    }

    function formatSignedWon(value) {
        const rounded = Math.round(value);
        return `${rounded > 0 ? "+" : ""}${rounded.toLocaleString("ko-KR")}원`;
    }

    function updateAvgPreview() {
        if (!avgPreview || !qtyInput) return;
        const currentPrice = readPrice();
        const addQty = Math.max(0, Math.floor(Number(qtyInput.value || 0)));
        const hasPreview = Number(buyForm.dataset.previewQuantity) === addQty && Number(buyForm.dataset.previewGrossAmount) > 0;
        const addGross = hasPreview ? Number(buyForm.dataset.previewGrossAmount) : (addQty * currentPrice);
        const addFee = hasPreview ? Number(buyForm.dataset.previewFee) : ((currentPrice > 0 && addQty > 0) ? Math.ceil(addGross * 0.003) : 0);
        const dashRow = (label, value) =>
            `<div class="stock-avg-row"><span>${label}</span><strong><em class="flat">${value}</em></strong></div>`;
        avgPreview.hidden = false;
        if (ownedQty <= 0 || ownedAvg <= 0 || addQty <= 0 || currentPrice <= 0) {
            avgPreview.innerHTML =
                dashRow("예상 평단가", "—") +
                dashRow("예상 수익률 · 손익", "—") +
                dashRow("매수 수수료", addFee > 0 ? `-${formatWon(addFee)} (0.3%)` : "—");
            return;
        }
        const totalQty = ownedQty + addQty;
        const oldCost = ownedQty * ownedAvg;
        const newCost = oldCost + addGross + addFee;
        const newAvg = Math.round(newCost / totalQty);
        const avgDiffPct = ((newAvg - ownedAvg) * 100) / ownedAvg;

        const oldReturnPct = ((currentPrice - ownedAvg) * 100) / ownedAvg;
        const newValuation = totalQty * currentPrice;
        const newProfit = newValuation - newCost;
        const newReturnPct = (newProfit * 100) / newCost;

        const avgTone = avgDiffPct < -0.05 ? "down" : (avgDiffPct > 0.05 ? "up" : "flat");
        const profitTone = newProfit > 0 ? "up" : (newProfit < 0 ? "down" : "flat");

        avgPreview.hidden = false;
        avgPreview.innerHTML =
            `<div class="stock-avg-row"><span>예상 평단가</span><strong>${formatWon(ownedAvg)} → <em class="${avgTone}">${formatWon(newAvg)} (${avgDiffPct > 0 ? "+" : ""}${avgDiffPct.toFixed(1)}%)</em></strong></div>` +
            `<div class="stock-avg-row"><span>예상 수익률 · 손익</span><strong>${oldReturnPct > 0 ? "+" : ""}${oldReturnPct.toFixed(1)}% → <em class="${profitTone}">${newReturnPct > 0 ? "+" : ""}${newReturnPct.toFixed(1)}% (${formatSignedWon(newProfit)})</em></strong></div>` +
            `<div class="stock-avg-row"><span>매수 수수료</span><strong><em class="flat">-${formatWon(addFee)} (0.3%)</em></strong></div>`;
    }

    if (buyForm && qtyInput) {
        qtyInput.addEventListener("input", updateAvgPreview);
        buyForm.addEventListener("click", () => window.setTimeout(updateAvgPreview, 0));
        buyForm.querySelector("[data-stock-order-percent]")?.addEventListener("input", () => window.setTimeout(updateAvgPreview, 0));
        updateAvgPreview();
    }

    // 매도 탭도 매수와 같은 형태의 예상 정보를 보여 준다. 평단가는 매도로 바뀌지 않는다.
    const sellForm = sideDetail.querySelector("[data-stock-sell-form]");
    const sellQtyInput = sellForm?.querySelector("[data-stock-order-quantity]");
    const sellPreview = sellForm?.querySelector("[data-stock-sell-preview]");

    function updateSellPreview() {
        if (!sellPreview || !sellQtyInput) return;
        const currentPrice = readPrice();
        const qty = Math.max(0, Math.floor(Number(sellQtyInput.value || 0)));
        const hasPreview = Number(sellForm.dataset.previewQuantity) === qty && Number(sellForm.dataset.previewGrossAmount) > 0;
        const gross = hasPreview ? Number(sellForm.dataset.previewGrossAmount) : (currentPrice * qty);
        const fee = hasPreview ? Number(sellForm.dataset.previewFee) : ((currentPrice > 0 && qty > 0) ? Math.ceil(gross * 0.003) : 0);
        const dashRow = (label, value) =>
            `<div class="stock-avg-row"><span>${label}</span><strong><em class="flat">${value}</em></strong></div>`;
        sellPreview.hidden = false;
        if (ownedQty <= 0 || ownedAvg <= 0 || qty <= 0 || currentPrice <= 0 || qty > ownedQty) {
            sellPreview.innerHTML =
                dashRow("매도 후 보유", "—") +
                dashRow("예상 실현손익", "—") +
                dashRow("매도 수수료", "—");
            return;
        }
        const net = hasPreview ? Number(sellForm.dataset.previewNetAmount) : Math.max(0, gross - fee);
        const cost = ownedAvg * qty;
        const profit = net - cost;
        const pct = cost > 0 ? (profit * 100) / cost : 0;
        const remaining = Math.max(0, ownedQty - qty);
        sellPreview.hidden = false;
        sellPreview.innerHTML =
            `<div class="stock-avg-row"><span>매도 후 보유</span><strong>${remaining > 0 ? remaining.toLocaleString("ko-KR") + "주" : "전량 매도"} <em class="flat">(평단 ${formatWon(ownedAvg)} 유지)</em></strong></div>` +
            `<div class="stock-avg-row"><span>예상 실현손익</span><strong><em class="${profit > 0 ? "up" : profit < 0 ? "down" : "flat"}">${formatSignedWon(profit)} (${pct > 0 ? "+" : ""}${pct.toFixed(1)}%)</em></strong></div>` +
            `<div class="stock-avg-row"><span>매도 수수료</span><strong><em class="flat">-${formatWon(fee)} (0.3%)</em></strong></div>`;
    }

    if (sellForm && sellQtyInput) {
        sellQtyInput.addEventListener("input", updateSellPreview);
        sellForm.addEventListener("click", () => window.setTimeout(updateSellPreview, 0));
        sellForm.querySelector("[data-stock-order-percent]")?.addEventListener("input", () => window.setTimeout(updateSellPreview, 0));
        updateSellPreview();
    }
    document.addEventListener("stock-prices-updated", () => {
        updateAvgPreview();
        updateSellPreview();
    });
    sideDetail.addEventListener("stock-order-preview-updated", (event) => {
        if (event.detail?.side === "buy") updateAvgPreview();
        if (event.detail?.side === "sell") updateSellPreview();
    });

    const limitBox = sideDetail.querySelector("[data-stock-limit-box]");
    if (limitBox) {
        const limitForm = limitBox.querySelector(".stock-limit-form");
        const typeSelect = limitBox.querySelector("[data-limit-type]");
        const priceInput = limitBox.querySelector("[data-limit-price]");
        const limitQtyInput = limitBox.querySelector("[data-limit-qty]");
        const summaryEl = limitBox.querySelector("[data-limit-summary]");
        const playerKey = document.body.dataset.achievementPlayer || "default";
        const stockActionKey = limitForm?.getAttribute("action") || "default";
        const draftStorageKey = `buildingStory.stockLimitDraft.${playerKey}.${stockActionKey}`;
        let focusedField = null;

        function saveLimitDraft() {
            if (!typeSelect || !priceInput || !limitQtyInput) return;
            try {
                window.sessionStorage.setItem(draftStorageKey, JSON.stringify({
                    orderType: typeSelect.value,
                    targetPrice: priceInput.value,
                    quantity: limitQtyInput.value,
                    focusedField
                }));
            } catch {}
        }

        function clearLimitDraft() {
            try {
                window.sessionStorage.removeItem(draftStorageKey);
            } catch {}
        }

        function restoreLimitDraft() {
            if (!typeSelect || !priceInput || !limitQtyInput) return;
            try {
                const raw = window.sessionStorage.getItem(draftStorageKey);
                if (!raw) return;
                const draft = JSON.parse(raw);
                if (draft.orderType) {
                    const opt = [...typeSelect.options].find((o) => o.value === draft.orderType && !o.disabled);
                    if (opt) typeSelect.value = draft.orderType;
                }
                if (draft.targetPrice !== undefined && draft.targetPrice !== null && String(draft.targetPrice) !== "") {
                    priceInput.value = String(draft.targetPrice);
                }
                if (draft.quantity !== undefined && draft.quantity !== null && String(draft.quantity) !== "") {
                    limitQtyInput.value = String(draft.quantity);
                }
                if (draft.focusedField === "price") {
                    priceInput.focus({ preventScroll: true });
                } else if (draft.focusedField === "qty") {
                    limitQtyInput.focus({ preventScroll: true });
                }
            } catch {}
        }

        function updateLimitSummary() {
            if (!summaryEl || !typeSelect || !priceInput || !limitQtyInput) return;
            const currentPrice = readPrice();
            const type = typeSelect.value;
            const price = Math.max(0, Math.floor(Number(priceInput.value || 0)));
            const qty = Math.max(0, Math.floor(Number(limitQtyInput.value || 0)));
            const diffPct = currentPrice > 0 ? ((price - currentPrice) * 100) / currentPrice : 0;
            const diffText = `${diffPct > 0 ? "+" : ""}${diffPct.toFixed(1)}%`;
            const cond = type === "TAKE_PROFIT" ? "이상 익절" : (type === "STOP_LOSS" ? "이하 손절" : "이하 매수");
            summaryEl.innerHTML =
                `<span>현재가 ${formatWon(currentPrice)} → 목표가 <strong>${formatWon(price)}</strong> <em>(${diffText})</em></span>` +
                `<span>목표가 ${cond} · <strong>${qty.toLocaleString("ko-KR")}주</strong></span>`;
        }

        limitBox.querySelectorAll("[data-limit-preset]").forEach((btn) => {
            btn.addEventListener("click", () => {
                const [type, pctStr] = String(btn.dataset.limitPreset || "").split(":");
                const pct = Number(pctStr || 0);
                const currentPrice = readPrice();
                if (typeSelect && type) {
                    typeSelect.value = type;
                }
                if (priceInput && currentPrice > 0) {
                    const raw = currentPrice * (100 + pct) / 100;
                    priceInput.value = String(Math.max(1, Math.round(raw)));
                }
                if (limitQtyInput) {
                    limitQtyInput.value = type === "BUY_LIMIT" ? "1" : String(Math.max(1, ownedQty));
                }
                saveLimitDraft();
                updateLimitSummary();
            });
        });

        limitBox.querySelectorAll("[data-limit-qty-preset]").forEach((btn) => {
            btn.addEventListener("click", (event) => {
                event.preventDefault();
                if (!limitQtyInput || !typeSelect) return;
                const ratio = Number(btn.dataset.limitQtyPreset || 100) / 100;
                const isBuy = typeSelect.value === "BUY_LIMIT";
                const base = isBuy ? Number(sideDetail.dataset.marketBuyLimit || 0) : ownedQty;
                const nextQty = Math.max(1, Math.floor(base * ratio));
                limitQtyInput.value = String(nextQty);
                saveLimitDraft();
                updateLimitSummary();
            });
        });

        priceInput?.addEventListener("focus", () => { focusedField = "price"; saveLimitDraft(); });
        priceInput?.addEventListener("blur", () => { if (focusedField === "price") { focusedField = null; saveLimitDraft(); } });
        limitQtyInput?.addEventListener("focus", () => { focusedField = "qty"; saveLimitDraft(); });
        limitQtyInput?.addEventListener("blur", () => { if (focusedField === "qty") { focusedField = null; saveLimitDraft(); } });

        typeSelect?.addEventListener("change", () => { saveLimitDraft(); updateLimitSummary(); });
        priceInput?.addEventListener("input", () => { saveLimitDraft(); updateLimitSummary(); });
        limitQtyInput?.addEventListener("input", () => { saveLimitDraft(); updateLimitSummary(); });
        limitForm?.addEventListener("submit", clearLimitDraft);

        restoreLimitDraft();
        updateLimitSummary();
        document.addEventListener("stock-prices-updated", updateLimitSummary);
    }

    // 보유종목 상단 헤더 클릭 정렬 (종목·비중 / 수량 / 평가손익 / 평가금액 오름차·내림차순)
    const holdingsTable = document.querySelector("[data-stock-holdings-table]");
    if (holdingsTable) {
        const SORT_KEY = "buildingStory.holdingsSort";
        const sortBtns = [...holdingsTable.querySelectorAll("[data-holding-sort]")];
        let sortState = { field: null, dir: "desc" };
        try {
            const saved = JSON.parse(window.sessionStorage.getItem(SORT_KEY) || "null");
            if (saved && saved.field) sortState = saved;
        } catch {}

        function applyHoldingsSort() {
            const rows = [...holdingsTable.querySelectorAll(".stock-holdings-row[data-stock-holding-key]")];
            sortBtns.forEach((btn) => {
                const active = btn.dataset.holdingSort === sortState.field;
                btn.classList.toggle("is-sorted", active);
                btn.dataset.sortDir = active ? sortState.dir : "";
            });
            if (!sortState.field || rows.length <= 1) return;
            const attrMap = {
                weight: "holdingWeight",
                qty: "holdingQty",
                profit: "holdingProfit",
                valuation: "holdingValuation"
            };
            const dataKey = attrMap[sortState.field];
            if (!dataKey) return;
            const factor = sortState.dir === "asc" ? 1 : -1;
            rows.sort((a, b) => (Number(a.dataset[dataKey] || 0) - Number(b.dataset[dataKey] || 0)) * factor);
            rows.forEach((row) => holdingsTable.appendChild(row));
        }

        sortBtns.forEach((btn) => {
            btn.addEventListener("click", () => {
                const field = btn.dataset.holdingSort;
                if (sortState.field === field) {
                    sortState.dir = sortState.dir === "desc" ? "asc" : "desc";
                } else {
                    sortState = { field, dir: "desc" };
                }
                try { window.sessionStorage.setItem(SORT_KEY, JSON.stringify(sortState)); } catch {}
                applyHoldingsSort();
            });
        });
        applyHoldingsSort();
        document.addEventListener("stock-prices-updated", applyHoldingsSort);
    }

    // 보유 포트폴리오 요약: 업종별 분산 비중 + 다음 분기 예상 총 배당금 계산
    const divTotalEl = document.querySelector("[data-stock-expected-dividend-total]");
    const sectorMixEl = document.querySelector("[data-stock-sector-mix]");
    const stockRows = document.querySelectorAll(".stock-company-row[data-stock-row]");
    function refreshPortfolioTotals() {
        if ((!divTotalEl && !sectorMixEl) || !stockRows.length) return;
        let totalVal = 0;
        let totalExpectedDiv = 0;
        const byIndustry = new Map();

        stockRows.forEach((row) => {
            const qty = Number(row.dataset.ownedQuantity || 0);
            const price = Number(row.dataset.stockPrice || 0);
            if (qty <= 0 || price <= 0) return;
            const val = qty * price;
            totalVal += val;
            const ind = row.dataset.stockIndustry || "기타";
            byIndustry.set(ind, (byIndustry.get(ind) || 0) + val);
            const divYield = Number(row.dataset.stockDividend || 0);
            if (Number.isFinite(divYield) && divYield > 0) {
                totalExpectedDiv += val * (divYield / 100);
            }
        });

        if (divTotalEl) {
            divTotalEl.textContent = formatWon(totalExpectedDiv);
        }
        const industryRows = totalVal > 0
            ? Array.from(byIndustry.entries()).sort((a, b) => b[1] - a[1])
            : [];
        if (sectorMixEl && industryRows.length > 0) {
            const sorted = industryRows.slice(0, 4);
            const colors = ["#d8a64c", "#3b82f6", "#10b981", "#a855f7"];
            const segments = sorted.map(([name, val], i) => {
                const pct = Math.max(1, Math.round((val * 100) / totalVal));
                return { name, pct, color: colors[i % colors.length] };
            });
            sectorMixEl.hidden = false;
            sectorMixEl.innerHTML =
                `<div class="stock-sector-mix-head"><span>업종 분산</span></div>` +
                `<div class="stock-sector-bar">${segments.map((s) => `<span style="width:${s.pct}%;background:${s.color}" title="${s.name} ${s.pct}%"></span>`).join("")}</div>` +
                `<div class="stock-sector-legend">${segments.map((s) => `<span><i style="background:${s.color}"></i>${s.name} <b>${s.pct}%</b></span>`).join("")}</div>`;
        }

    }
    refreshPortfolioTotals();
    document.addEventListener("stock-prices-updated", refreshPortfolioTotals);
}

// 기업 활동·연혁 다이얼로그
const companyActivityDialog = document.querySelector("[data-company-activity-dialog]");
if (companyActivityDialog) {
    document.querySelectorAll("[data-company-activity-open]").forEach((button) => {
        button.addEventListener("click", () => companyActivityDialog.showModal());
    });
    companyActivityDialog.addEventListener("click", (event) => {
        if (event.target === companyActivityDialog) {
            companyActivityDialog.close();
        }
    });
}
