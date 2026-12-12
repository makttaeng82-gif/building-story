import { setupStockChart } from "./stock-chart.js?v=20";
import { markStockNewsRead, syncStockNewsRead } from "./stock-news-read.js";
import { setupStockEnhancements } from "./stock-enhancements.js?v=7";
import { refreshStockPrices } from "./stock-price-refresh.js?v=2";
import { setupUiInteractions, refreshGiftPurchases } from "./app-ui.js?v=gift-money-layout-v1";
import { setupAchievements } from "./achievements.js";
import { setupGameToasts } from "./game-toasts.js?v=typed";
import { setupNavigationShortcuts } from "./navigation-shortcuts.js?v=11";
import { setupHelpModal } from "./help-modal.js?v=stock-news-v2";
import { setupSpotlightTutorial } from "./spotlight-tutorial.js?v=v032";
import { setupSeasonAmbientCanvas, setupCashDeltaFeedback } from "./city-atmosphere.js?v=10";
import { setupScreenPet } from "./screen-pet.js?v=12";
import { setupSpecialLeaseSignature } from "./special-lease.js?v=negotiation-reply";
import { playAnnualFanfareSound, playAuctionSound, playUiClickSound, setupBackgroundMusic } from "./game-audio.js?v=8";
import { setupPatchNotesModal } from "./patch-notes-modal.js?v=0.4.7";

/*
 * app.js는 서버가 렌더링한 HTML 위에 상호작용을 붙이는 파일이다.
 *
 * 서버가 가격, 보유 수량, 이벤트 상태 같은 핵심 데이터를 계산하고,
 * 이 파일은 클릭 처리, 선택 상태 저장, 미리보기 계산, 자동 시간 진행을 담당한다.
 * 게임 날짜를 실제로 증가시키는 곳은 서버의 /tick API이며, 브라우저는 일정 시간마다
 * 그 API를 한 번 호출할 뿐이다.
 */

const buildingSlots = document.querySelectorAll(".building-slot[data-building]");
const buildingDetails = document.querySelectorAll(".building-detail[data-building-detail-id]");
const gameToasts = setupGameToasts(document.getElementById("toast"), hasBlockingOverlay);
const workspaceSettings = document.querySelector(".workspace-settings");
if (workspaceSettings) {
    document.addEventListener("click", (event) => {
        if (workspaceSettings.open && !workspaceSettings.contains(event.target)) workspaceSettings.open = false;
    });
    workspaceSettings.addEventListener("keydown", (event) => {
        if (event.key === "Escape" && workspaceSettings.open) {
            workspaceSettings.open = false;
            workspaceSettings.querySelector("summary").focus();
        }
    });
}
const cashValue = document.querySelector("#cashValue");
const securitiesCashValue = document.querySelector("#securitiesCashValue");
const totalMonthlyRentValue = document.querySelector("#totalMonthlyRentValue");
const dayProgress = document.querySelector("#dayProgress");
const dayProgressText = document.querySelector("#dayProgressText");
const auctionTimer = document.querySelector(".auction-timer[data-auction-seconds]");
const BASE_TICK_DURATION_MS = 5000;
const GAME_SPEED_KEY = "buildingStory.gameSpeed";
let gameSpeedMultiplier = readStorage(window.localStorage, GAME_SPEED_KEY) === "2" ? 2 : 1;
const tickDurationMs = () => BASE_TICK_DURATION_MS / gameSpeedMultiplier;
const STOCK_FEE_RATE = 0.003;
const SCROLL_RESTORE_KEY = "buildingStory.scrollY";
const SELECTED_BUILDING_KEY = "buildingStory.selectedBuildingId";
const STOCK_SEARCH_KEY = `buildingStory.stockSearch.${document.body.dataset.achievementPlayer}`;
const STOCK_SEARCH_FOCUS_KEY = `${STOCK_SEARCH_KEY}.focus`;
let stockSearchComposing = false;
const STOCK_LIST_SCROLL_KEY = "buildingStory.stockListScrollTop";
const STOCK_ORDER_PERCENT_KEY = "buildingStory.stockOrderPercents";
const STOCK_EXCHANGE_QUANTITY_KEY = "buildingStory.stockExchangeQuantities";
const WATCHED_STOCKS_KEY = "buildingStory.watchedStocks";
const STOCK_THEME_KEY = "buildingStory.stockTheme";
const COMPANY_THEME_KEY = "buildingStory.companyTheme";
const RECORD_PANEL_DOCKED_KEY = "buildingStory.recordPanelDocked";
const COLLAPSIBLE_PANEL_STATE_KEY = "buildingStory.collapsiblePanels";
const GAME_TICK_PROGRESS_KEY = "buildingStory.gameTickProgress";

function pulseFocusElement(el) {
    if (!el) return;
    el.classList.remove("is-focus-pulse");
    void el.offsetWidth;
    el.classList.add("is-focus-pulse");
    window.clearTimeout(el._focusPulseTimer);
    el._focusPulseTimer = window.setTimeout(() => {
        el.classList.remove("is-focus-pulse");
    }, 1900);
}

function readStorage(storage, key) {
    try {
        return storage.getItem(key);
    } catch {
        return null;
    }
}

function writeStorage(storage, key, value) {
    try {
        storage.setItem(key, value);
    } catch {
        // 저장소가 제한된 브라우저에서도 화면 상호작용이 중단되지 않도록 무시한다.
    }
}

function removeStorage(storage, key) {
    try {
        storage.removeItem(key);
    } catch {
        // 저장소가 제한된 브라우저에서도 화면 상호작용이 중단되지 않도록 무시한다.
    }
}

function restoredTickProgress() {
    try {
        const saved = JSON.parse(readStorage(window.sessionStorage, GAME_TICK_PROGRESS_KEY) || "null");
        const elapsedDays = Number(document.body.dataset.elapsedDays);
        if (saved?.elapsedDays === elapsedDays) {
            return Math.max(0, Math.min(tickDurationMs(), Number(saved.progressMs) || 0));
        }
    } catch {
        // 손상된 브라우저 임시값은 버리고 현재 날짜를 0%부터 시작한다.
    }
    return 0;
}

let accumulatedTickMs = restoredTickProgress();
let tickSegmentStartedAt = Date.now();
let tickWasPaused = document.body.classList.contains("game-paused");
let lastTickProgressSaveAt = 0;
// ticking은 /tick 중복 호출을 막는 플래그다. 이 값이 없으면 느린 네트워크에서 하루가 2번 지날 수 있다.
let ticking = false;
// navigating은 reload/redirect가 예정된 상태다. 화면 전환 중 새 tick이나 UI 갱신이 끼어드는 것을 막는다.
let navigating = false;
let softNavigating = false;
let deferredDayNavigation = null;

function setupStockTheme() {
    const buttons = document.querySelectorAll("[data-stock-theme-option]");
    if (buttons.length === 0) {
        return;
    }

    function applyTheme(theme, persist) {
        const selectedTheme = theme === "light" ? "light" : "dark";
        document.documentElement.dataset.stockTheme = selectedTheme;
        buttons.forEach((button) => {
            const selected = button.dataset.stockThemeOption === selectedTheme;
            button.classList.toggle("active", selected);
            button.setAttribute("aria-pressed", String(selected));
        });
        if (persist) {
            writeStorage(window.localStorage, STOCK_THEME_KEY, selectedTheme);
        }
    }

    applyTheme(document.documentElement.dataset.stockTheme, false);
    buttons.forEach((button) => {
        button.addEventListener("click", () => applyTheme(button.dataset.stockThemeOption, true));
    });
}

setupStockTheme();

function setupCompanyTheme() {
    const buttons = document.querySelectorAll("[data-company-theme-option]");
    if (buttons.length === 0) {
        return;
    }

    function applyTheme(theme, persist) {
        const selectedTheme = theme === "light" ? "light" : "dark";
        document.documentElement.dataset.companyTheme = selectedTheme;
        buttons.forEach((button) => {
            const selected = button.dataset.companyThemeOption === selectedTheme;
            button.classList.toggle("active", selected);
            button.setAttribute("aria-pressed", String(selected));
        });
        if (persist) {
            writeStorage(window.localStorage, COMPANY_THEME_KEY, selectedTheme);
        }
    }

    applyTheme(document.documentElement.dataset.companyTheme, false);
    buttons.forEach((button) => {
        button.addEventListener("click", () => applyTheme(button.dataset.companyThemeOption, true));
    });
}

setupCompanyTheme();

function setupCityTheme() {
    const buttons = document.querySelectorAll("[data-city-theme-option]");
    if (!buttons.length) return;
    const root = document.documentElement;
    function apply(theme) {
        root.dataset.cityTheme = theme;
        buttons.forEach((button) => button.setAttribute("aria-pressed", String(button.dataset.cityThemeOption === theme)));
    }
    apply(root.dataset.cityTheme === "dark" ? "dark" : "light");
    buttons.forEach((button) => button.addEventListener("click", () => {
        apply(button.dataset.cityThemeOption);
        writeStorage(window.localStorage, "buildingStory.cityTheme", button.dataset.cityThemeOption);
    }));
}

setupCityTheme();

function setupStockPortfolioDrawer() {
    const toggle = document.querySelector("[data-stock-portfolio-toggle]");
    const drawer = document.querySelector("[data-stock-portfolio-drawer]");
    if (!toggle || !drawer) {
        return;
    }
    const scopeButtons = drawer.querySelectorAll("[data-stock-portfolio-scope]");
    const panes = drawer.querySelectorAll("[data-stock-portfolio-pane]");
    const stockSelect = drawer.querySelector("[data-stock-portfolio-stock-select]");
    const stockDl = drawer.querySelector("[data-stock-portfolio-stock-dl]");
    const industrySelect = drawer.querySelector("[data-stock-portfolio-industry-select]");
    const industryDl = drawer.querySelector("[data-stock-portfolio-industry-dl]");
    const rows = Array.from(document.querySelectorAll(".stock-company-row[data-stock-row]")).map((row) => ({
        key: row.dataset.stockRow,
        name: row.dataset.stockName || row.dataset.stockRow,
        industry: row.dataset.stockIndustry || "기타",
        quantity: Number(row.dataset.ownedQuantity || 0),
        price: Number(row.dataset.stockPrice || 0),
        average: Number(row.dataset.ownedAvgPrice || 0),
        yieldPct: Number(row.dataset.stockDividend || 0),
        realized: Number(row.dataset.stockRealized || 0),
        dividend: Number(row.dataset.stockDividendIncome || 0),
        fees: Number(row.dataset.stockFees || 0)
    }));
    const selectedKey = document.querySelector("[data-stock-side-detail]")?.dataset.stockSideDetail || "";
    const compactMoney = (value) => {
        const rounded = Math.round(value);
        const sign = rounded > 0 ? "+" : rounded < 0 ? "-" : "";
        let rest = Math.abs(rounded);
        const jo = Math.floor(rest / 1_000_000_000_000);
        rest %= 1_000_000_000_000;
        const eok = Math.floor(rest / 100_000_000);
        rest %= 100_000_000;
        const man = Math.floor(rest / 10_000);
        const won = rest % 10_000;
        let text = "";
        if (jo) text += jo + "조";
        if (eok) text += eok + "억";
        if (man) text += man + "만";
        if (won || !text) text += won;
        return sign + text + "원";
    };
    const tone = (value) => (value > 0 ? "up" : value < 0 ? "down" : "flat");
    const statRow = (label, value, cls = "", title = "") => `<div${title ? ` title="${title}"` : ""}><dt>${label}</dt><dd class="${cls}">${value}</dd></div>`;
    const expectedDividend = (item) => (item.price * item.quantity * item.yieldPct) / 100;

    function renderStock() {
        if (!stockDl || !stockSelect) return;
        const item = rows.find((row) => row.key === stockSelect.value);
        if (!item) {
            stockDl.innerHTML = "";
            return;
        }
        const valuationProfit = item.quantity > 0 ? (item.price - item.average) * item.quantity : 0;
        stockDl.innerHTML = [
            statRow("현재 보유 평가손익", compactMoney(valuationProfit), tone(valuationProfit),
                    "남은 보유 수량의 평가손익입니다."),
            statRow("누적 실현손익", compactMoney(item.realized), tone(item.realized),
                    "이 종목의 모든 매도 손익 합계입니다. 현재 보유 평가손익과 별개입니다."),
            statRow("누적배당", compactMoney(item.dividend), "up"),
            statRow("예상 분기배당", compactMoney(expectedDividend(item)), "up"),
            statRow("누적수수료", compactMoney(item.fees), "",
                    "이 종목의 매수·매도 수수료 합계입니다.")
        ].join("");
    }

    function renderIndustry() {
        if (!industryDl || !industrySelect) return;
        const items = rows.filter((row) => row.industry === industrySelect.value);
        const total = (pick) => items.reduce((sum, row) => sum + pick(row), 0);
        const valuationProfit = total((row) => (row.quantity > 0 ? (row.price - row.average) * row.quantity : 0));
        const realized = total((row) => row.realized);
        const dividend = total((row) => row.dividend);
        const expected = total((row) => expectedDividend(row));
        const fees = total((row) => row.fees);
        industryDl.innerHTML = [
            statRow("업종 보유 평가손익", compactMoney(valuationProfit), tone(valuationProfit),
                    "업종 내 남은 보유 수량의 평가손익입니다."),
            statRow("업종 누적 실현손익", compactMoney(realized), tone(realized),
                    "업종 내 모든 매도 손익 합계입니다."),
            statRow("누적배당", compactMoney(dividend), "up"),
            statRow("예상 분기배당", compactMoney(expected), "up"),
            statRow("누적수수료", compactMoney(fees), "",
                    "업종 내 매수·매도 수수료 합계입니다.")
        ].join("");
    }

    if (stockSelect) {
        stockSelect.innerHTML = rows
                .slice()
                .sort((a, b) => (b.quantity > 0) - (a.quantity > 0) || a.name.localeCompare(b.name, "ko"))
                .map((row) => `<option value="${row.key}">${row.name}${row.quantity > 0 ? " · " + row.quantity + "주" : " (미보유)"}</option>`)
                .join("");
        if (rows.some((row) => row.key === selectedKey)) {
            stockSelect.value = selectedKey;
        }
        stockSelect.addEventListener("change", renderStock);
        renderStock();
    }
    if (industrySelect) {
        const industries = Array.from(new Set(rows.map((row) => row.industry))).sort((a, b) => a.localeCompare(b, "ko"));
        industrySelect.innerHTML = industries.map((industry) => `<option value="${industry}">${industry}</option>`).join("");
        const currentIndustry = rows.find((row) => row.key === selectedKey)?.industry;
        if (currentIndustry) {
            industrySelect.value = currentIndustry;
        }
        industrySelect.addEventListener("change", renderIndustry);
        renderIndustry();
    }
    document.addEventListener("stock-prices-updated", (event) => {
        const quotes = event.detail;
        for (const row of rows) {
            const quote = quotes.get(row.key);
            row.price = quote.price;
            row.yieldPct = quote.dividendYield ?? 0;
        }
        renderStock();
        renderIndustry();
    });

    const scopeKey = "buildingStory.stockPortfolioScope";
    const setScope = (scope) => {
        scopeButtons.forEach((button) => {
            const active = button.dataset.stockPortfolioScope === scope;
            button.classList.toggle("active", active);
            button.setAttribute("aria-selected", String(active));
        });
        panes.forEach((pane) => {
            pane.hidden = pane.dataset.stockPortfolioPane !== scope;
        });
        writeStorage(window.sessionStorage, scopeKey, scope);
    };
    const setOpen = (open) => {
        drawer.hidden = !open;
        toggle.setAttribute("aria-expanded", String(open));
        toggle.classList.toggle("active", open);
    };
    scopeButtons.forEach((button) => {
        button.addEventListener("click", () => setScope(button.dataset.stockPortfolioScope));
    });
    toggle.addEventListener("click", () => setOpen(drawer.hidden));
    document.addEventListener("click", (event) => {
        if (!drawer.hidden && !drawer.contains(event.target) && !toggle.contains(event.target)) {
            setOpen(false);
        }
    });
    document.addEventListener("keydown", (event) => {
        if (event.key === "Escape" && !drawer.hidden) {
            setOpen(false);
            toggle.focus();
        }
    });
    setScope(readStorage(window.sessionStorage, scopeKey) || "all");
}setupStockPortfolioDrawer();

const tickerTrack = document.querySelector(".news-ticker-track");
if (tickerTrack) {
    const phaseSec = (Date.now() / 1000) % 34;
    tickerTrack.style.animationDelay = `-${phaseSec.toFixed(3)}s`;
}

const pauseForm = document.querySelector(".tab-pause-form");
if (pauseForm) {
    pauseForm.addEventListener("submit", async (event) => {
        // 서버가 일시정지 상태를 저장하고 화면을 다시 그리는 동안 자동 날짜 진행 요청이 끼어들지 못하게 한다.
        navigating = true;
        document.body.classList.add("game-paused");
        const submitButton = pauseForm.querySelector("button[type='submit']");
        if (submitButton) {
            submitButton.disabled = true;
        }
        if (window.top !== window) {
            event.preventDefault();
            persistTickProgress(currentTickProgressMs(), true);
            saveScrollPosition();
            try {
                await fetch(pauseForm.action, {
                    method: "POST",
                    body: new FormData(pauseForm)
                });
            } catch (error) { console.debug("[ignored]", error); }
            window.top.postMessage({
                type: "buildingStory:softReload",
                url: window.location.pathname + window.location.search
            }, window.location.origin);
        }
    });
}

// 도시 전환 및 콘텐츠 탭(주식·기업) 이동도 /play 외곽 쉘 내부에서는 무깜빡임 더블 버퍼링으로 전환한다.
if (window.top !== window) {
    window.addEventListener("message", (event) => {
        if (event.source !== window.top || event.origin !== window.location.origin
                || event.data?.type !== "buildingStory:softReloadFailed") return;
        softNavigating = false;
        // Keep the clock paused on the last intact screen until a fresh page opens.
        const pauseButton = pauseForm?.querySelector("button[type='submit']");
        if (pauseButton) pauseButton.disabled = false;
    });
    document.querySelectorAll('.workspace-cities form[action="/city"]').forEach((cityForm) => {
        cityForm.addEventListener("submit", async (event) => {
            event.preventDefault();
            if (softNavigating) return;
            softNavigating = true;
            navigating = true;
            persistTickProgress(currentTickProgressMs(), true);
            try {
                const url = new URL(cityForm.action);
                url.searchParams.set("background", "1");
                const response = await fetch(url, {
                    method: "POST",
                    body: new FormData(cityForm)
                });
                if (response.status === 401) {
                    window.location.assign("/login");
                    return;
                }
                if (!response.ok) throw new Error(`City switch HTTP ${response.status}`);
                const result = await response.json();
                if (typeof result.notice !== "string") throw new Error("Invalid city switch response");
                if (result.notice) gameToasts.push(result.notice, { defer: true });
            } catch {
                softNavigating = false;
                navigating = false;
                gameToasts.push("지역을 변경하지 못했습니다. 다시 시도해 주세요.", { type: "warnings" });
                return;
            }
            window.top.postMessage({
                type: "buildingStory:softReload",
                url: "/main?view=city"
            }, window.location.origin);
        });
    });

    document.querySelectorAll('.workspace-sections a[href^="/main"]').forEach((tabLink) => {
        tabLink.addEventListener("click", (event) => {
            if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) {
                return;
            }
            event.preventDefault();
            if (softNavigating) return;
            softNavigating = true;
            navigating = true;
            persistTickProgress(currentTickProgressMs(), true);
            window.top.postMessage({
                type: "buildingStory:softReload",
                url: tabLink.getAttribute("href")
            }, window.location.origin);
        });
    });
}

document.addEventListener("submit", (event) => {
    if (event.defaultPrevented) {
        return;
    }
    const form = event.target;
    if (!(form instanceof HTMLFormElement)) {
        return;
    }
    if (form.method === "dialog" || form.hasAttribute("data-stock-exchange-form") || form.hasAttribute("data-shortcut-form")) {
        return;
    }
    // 일반 폼 제출 직전에 5초 자동 리로드(/tick)가 끼어들어 요청이 취소되는 경합을 막는다.
    navigating = true;
    // 두 번 클릭으로 같은 요청이 두 번 나가는 것을 막는다. 확인 모달 등이 취소할 수 있으므로
    // 다른 리스너가 모두 끝난 뒤(다음 tick)에 잠근다.
    window.setTimeout(() => {
        if (event.defaultPrevented) {
            return;
        }
        form.querySelectorAll("button[type='submit'], input[type='submit']").forEach((button) => {
            button.disabled = true;
        });
    }, 0);
});

window.addEventListener("pageshow", () => {
    navigating = false;
});

if ("scrollRestoration" in window.history) {
    window.history.scrollRestoration = "manual";
}

function saveScrollPosition() {
    writeStorage(window.sessionStorage, SCROLL_RESTORE_KEY, String(window.scrollY));
}

function notifyShellFrameReady() {
    if (window.top !== window) {
        try {
            window.top.postMessage({ type: "buildingStory:frameReady", frameName: window.name }, window.location.origin);
        } catch (error) { console.debug("[ignored]", error); }
    }
}

function restoreScrollPosition() {
    const savedY = readStorage(window.sessionStorage, SCROLL_RESTORE_KEY);
    if (savedY === null) {
        document.documentElement.classList.remove("restore-scroll-pending");
        window.requestAnimationFrame(notifyShellFrameReady);
        return;
    }
    removeStorage(window.sessionStorage, SCROLL_RESTORE_KEY);
    window.requestAnimationFrame(() => {
        window.scrollTo(0, Number(savedY) || 0);
        document.documentElement.classList.remove("restore-scroll-pending");
        notifyShellFrameReady();
    });
}

restoreScrollPosition();

const skyline = document.querySelector(".skyline");
const buildingInlineDrawer = document.querySelector("[data-building-inline-drawer]");
let activeBuildingId = null;

function updateSlotToggleHints(selectedId) {
    buildingSlots.forEach((item) => {
        const isSelected = selectedId !== null && item.dataset.buildingId === selectedId;
        item.classList.toggle("selected", isSelected);
        item.setAttribute("aria-expanded", String(isSelected));
        const hint = item.querySelector("[data-slot-toggle-hint]");
        if (hint) {
            hint.textContent = isSelected ? "접기 ∧" : "정보 펼치기 ∨";
        }
    });
}

function positionBuildingDrawer(targetSlot) {
    if (!skyline || !buildingInlineDrawer || !targetSlot) {
        return;
    }
    const drawerTop = targetSlot.offsetTop + targetSlot.offsetHeight + 12;
    buildingInlineDrawer.style.setProperty("--drawer-top", `${drawerTop}px`);
    buildingInlineDrawer.hidden = false;

    const slotRect = targetSlot.getBoundingClientRect();
    const drawerRect = buildingInlineDrawer.getBoundingClientRect();
    if (drawerRect.width > 0) {
        const centerOffset = (slotRect.left + slotRect.width / 2) - drawerRect.left;
        const clamped = Math.max(24, Math.min(drawerRect.width - 24, centerOffset));
        buildingInlineDrawer.style.setProperty("--caret-left", `${Math.round(clamped)}px`);
    } else {
        buildingInlineDrawer.style.setProperty("--caret-left", "50%");
    }
}

function closeBuildingDrawer() {
    activeBuildingId = null;
    removeStorage(window.sessionStorage, SELECTED_BUILDING_KEY);
    updateSlotToggleHints(null);
    buildingDetails.forEach((detail) => detail.classList.remove("active"));
    if (buildingInlineDrawer) {
        buildingInlineDrawer.hidden = true;
    }
}

function openBuildingDrawer(buildingId) {
    const targetSlot = Array.from(buildingSlots).find((slot) => slot.dataset.buildingId === buildingId);
    if (!targetSlot) {
        closeBuildingDrawer();
        return;
    }
    const selectedId = targetSlot.dataset.buildingId;
    activeBuildingId = selectedId;
    writeStorage(window.sessionStorage, SELECTED_BUILDING_KEY, selectedId);

    updateSlotToggleHints(selectedId);
    buildingDetails.forEach((detail) => {
        const active = detail.dataset.buildingDetailId === selectedId;
        detail.classList.toggle("active", active);
        if (active) {
            const list = detail.querySelector("[data-drawer-records-list]");
            const empty = detail.querySelector("[data-drawer-records-empty]");
            if (list && empty) {
                const hasItems = list.children.length > 0;
                list.hidden = !hasItems;
                empty.hidden = hasItems;
            }
        }
    });
    positionBuildingDrawer(targetSlot);
}

buildingSlots.forEach((slot) => {
    slot.addEventListener("click", (event) => {
        if (event.target.closest("form, button, a, input")) {
            return;
        }
        const id = slot.dataset.buildingId;
        if (activeBuildingId === id) {
            closeBuildingDrawer();
        } else {
            openBuildingDrawer(id);
            pulseFocusElement(buildingInlineDrawer);
        }
    });
    slot.addEventListener("keydown", (event) => {
        if (event.target !== slot) {
            return;
        }
        if (event.key === "Enter" || event.key === " ") {
            event.preventDefault();
            const id = slot.dataset.buildingId;
            if (activeBuildingId === id) {
                closeBuildingDrawer();
            } else {
                openBuildingDrawer(id);
            }
        }
    });
});

document.querySelectorAll("[data-building-drawer-close]").forEach((button) => {
    button.addEventListener("click", () => closeBuildingDrawer());
});

document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && activeBuildingId !== null && !hasBlockingOverlay()) {
        closeBuildingDrawer();
    }
});

document.addEventListener("click", (event) => {
    if (activeBuildingId === null || !buildingInlineDrawer) {
        return;
    }
    if (buildingInlineDrawer.contains(event.target) || event.target.closest(".building-slot.owned")) {
        return;
    }
    closeBuildingDrawer();
});

window.addEventListener("resize", () => {
    if (activeBuildingId !== null) {
        const targetSlot = Array.from(buildingSlots).find((slot) => slot.dataset.buildingId === activeBuildingId);
        if (targetSlot) {
            positionBuildingDrawer(targetSlot);
        }
    }
});

if (buildingSlots.length > 0 && buildingInlineDrawer) {
    const savedBuildingId = readStorage(window.sessionStorage, SELECTED_BUILDING_KEY);
    if (savedBuildingId) {
        window.requestAnimationFrame(() => openBuildingDrawer(savedBuildingId));
    }
}

function setupRecordPanel() {
    const panel = document.querySelector("[data-recent-record-panel]");
    const toggle = document.querySelector("[data-record-panel-toggle]");
    if (!panel || !toggle) {
        return;
    }
    const homeContainer = panel.parentElement;
    const appRoot = document.querySelector(".app");

    function applyRecordPanelMode(docked) {
        panel.classList.toggle("docked", docked);
        toggle.textContent = docked ? "따라오기" : "고정";
        toggle.setAttribute("aria-pressed", String(docked));
        if (homeContainer && appRoot) {
            if (docked) {
                if (panel.parentElement !== homeContainer) {
                    homeContainer.appendChild(panel);
                }
                homeContainer.classList.remove("single-col");
            } else {
                // 따라오기 모드에서는 하단 탭과 무관하게 항상 떠 있도록 .app 직하위로 이동한다.
                if (panel.parentElement !== appRoot) {
                    appRoot.appendChild(panel);
                }
                homeContainer.classList.add("single-col");
            }
        }
        writeStorage(window.localStorage, RECORD_PANEL_DOCKED_KEY, docked ? "true" : "false");
    }

    // 넓은 화면(1700px 초과)에서 우측 패널·버튼을 가리지 않도록 기본값은 고정(docked)으로 둔다.
    applyRecordPanelMode(readStorage(window.localStorage, RECORD_PANEL_DOCKED_KEY) !== "false");
    toggle.addEventListener("click", () => {
        applyRecordPanelMode(!panel.classList.contains("docked"));
    });
}

setupRecordPanel();

function setupCollapsiblePanels() {
    const panels = document.querySelectorAll(".collapsible-panel[data-collapsible-key]");
    if (panels.length === 0) {
        return;
    }

    let savedState = {};
    try {
        savedState = JSON.parse(window.localStorage.getItem(COLLAPSIBLE_PANEL_STATE_KEY) || "{}");
    } catch {
        savedState = {};
    }

    panels.forEach((panel) => {
        const key = panel.dataset.collapsibleKey;
        if (Object.prototype.hasOwnProperty.call(savedState, key)) {
            panel.open = savedState[key] === true;
        }
        panel.addEventListener("toggle", () => {
            savedState[key] = panel.open;
            writeStorage(window.localStorage, COLLAPSIBLE_PANEL_STATE_KEY, JSON.stringify(savedState));
        });
    });
}

setupCollapsiblePanels();

function setupStockPanel() {
    const dividendDialog = document.querySelector("[data-stock-dividend-dialog]");
    document.querySelector("[data-stock-dividend-open]")?.addEventListener("click", () => dividendDialog?.showModal());
    /*
     * 종목 목록은 모든 종목의 경량 시세만 가진다. 종목을 고르면 stockKey를 URL에 넣어
     * 서버가 선택 종목 하나의 차트와 주문 폼만 다시 렌더링한다.
     */
    const panel = document.querySelector(".stock-panel[data-selected-stock-key]");
    const buttons = document.querySelectorAll(".stock-company-button[data-stock-key]");
    const rows = document.querySelectorAll(".stock-company-row[data-stock-row]");
    const holdingButtons = document.querySelectorAll("[data-stock-holding-key]");
    const list = document.querySelector(".stock-company-list");
    const filterButtons = document.querySelectorAll("[data-stock-filter]");
    const searchInput = document.querySelector("[data-stock-search]");
    const sortSelect = document.querySelector("[data-stock-sort]");
    const industrySelect = document.querySelector("[data-stock-industry-filter]");
    const watchButtons = document.querySelectorAll("[data-stock-watch]");
    const emptyMessage = document.querySelector(".stock-empty-message");
    if (!panel || buttons.length === 0) {
        return;
    }

    let currentFilter = readStorage(window.sessionStorage, "buildingStory.stockFilter") || "all";
    let watchedStocks = new Set();
    try {
        watchedStocks = new Set(JSON.parse(window.localStorage.getItem(WATCHED_STOCKS_KEY) || "[]"));
    } catch {
        watchedStocks = new Set();
    }

    function selectStock(key) {
        const target = Array.from(buttons).find((button) => button.dataset.stockKey === key);
        if (!target) {
            return;
        }
        const selectedKey = target.dataset.stockKey;
        if (selectedKey !== panel.dataset.selectedStockKey) {
            saveScrollPosition();
            const url = new URL(window.location.href);
            url.searchParams.set("view", "stocks");
            url.searchParams.set("stockKey", selectedKey);
            if (window.top !== window) {
                navigating = true;
                persistTickProgress(currentTickProgressMs(), true);
                window.top.postMessage({
                    type: "buildingStory:softReload",
                    url: url.pathname + url.search
                }, window.location.origin);
            } else {
                window.location.assign(url);
            }
        }
    }

    function applyFilter(filter) {
        currentFilter = ["owned", "watched"].includes(filter) ? filter : "all";
        writeStorage(window.sessionStorage, "buildingStory.stockFilter", currentFilter);
        filterButtons.forEach((button) => {
            button.classList.toggle("active", button.dataset.stockFilter === currentFilter);
        });
        const keyword = (searchInput?.value || "").trim().toLocaleLowerCase("ko-KR");
        const selectedIndustry = industrySelect?.value || "all";
        rows.forEach((row) => {
            const owned = Number(row.dataset.ownedQuantity || 0) > 0;
            const watched = watchedStocks.has(row.dataset.stockRow);
            const filterMatches = currentFilter === "all" || (currentFilter === "owned" && owned) || (currentFilter === "watched" && watched);
            const searchMatches = !keyword || (row.dataset.stockName || "").toLocaleLowerCase("ko-KR").includes(keyword);
            const industryMatches = selectedIndustry === "all" || row.dataset.stockIndustry === selectedIndustry;
            row.hidden = !(filterMatches && searchMatches && industryMatches);
        });
        const hasVisibleStock = Array.from(rows).some((row) => !row.hidden);
        if (emptyMessage) {
            emptyMessage.hidden = hasVisibleStock;
        }
    }

    buttons.forEach((button) => {
        button.addEventListener("click", () => selectStock(button.dataset.stockKey));
    });
    const FOCUS_STOCK_CHART_KEY = "buildingStory.focusStockChart";
    function showStockDetail() {
        document.querySelector("[data-stock-detail]")?.scrollIntoView({ block: "start" });
    }
    if (readStorage(window.sessionStorage, FOCUS_STOCK_CHART_KEY) === panel.dataset.selectedStockKey) {
        removeStorage(window.sessionStorage, FOCUS_STOCK_CHART_KEY);
        window.requestAnimationFrame(showStockDetail);
    }

    holdingButtons.forEach((button) => {
        button.addEventListener("click", () => {
            const targetKey = button.dataset.stockHoldingKey;
            applyFilter("all");
            if (targetKey !== panel.dataset.selectedStockKey) {
                writeStorage(window.sessionStorage, FOCUS_STOCK_CHART_KEY, targetKey);
                selectStock(targetKey);
            } else {
                showStockDetail();
            }
        });
    });
    filterButtons.forEach((button) => {
        button.addEventListener("click", () => applyFilter(button.dataset.stockFilter));
    });
    if (searchInput) {
        searchInput.value = readStorage(window.sessionStorage, STOCK_SEARCH_KEY) || "";
        const restoreSearchFocus = readStorage(window.sessionStorage, STOCK_SEARCH_FOCUS_KEY) === "true";
        removeStorage(window.sessionStorage, STOCK_SEARCH_FOCUS_KEY);
        if (restoreSearchFocus) {
            const cursor = Number(readStorage(window.sessionStorage, `${STOCK_SEARCH_FOCUS_KEY}.cursor`));
            removeStorage(window.sessionStorage, `${STOCK_SEARCH_FOCUS_KEY}.cursor`);
            requestAnimationFrame(() => {
                searchInput.focus({ preventScroll: true });
                searchInput.setSelectionRange(cursor, cursor);
            });
        }
        searchInput.addEventListener("compositionstart", () => { stockSearchComposing = true; });
        searchInput.addEventListener("compositionend", () => { stockSearchComposing = false; });
        searchInput.addEventListener("blur", () => { stockSearchComposing = false; });
        searchInput.addEventListener("input", () => {
            writeStorage(window.sessionStorage, STOCK_SEARCH_KEY, searchInput.value);
            applyFilter(currentFilter);
        });
    }
    watchButtons.forEach((button) => {
        const key = button.dataset.stockWatchKey;
        const applyWatchState = () => {
            const watched = watchedStocks.has(key);
            button.classList.toggle("active", watched);
            button.textContent = watched ? "★" : "☆";
            button.setAttribute("aria-label", `${button.closest("[data-stock-row]")?.dataset.stockName || "종목"} 관심종목 ${watched ? "해제" : "추가"}`);
        };
        applyWatchState();
        button.addEventListener("click", () => {
            if (watchedStocks.has(key)) {
                watchedStocks.delete(key);
            } else {
                watchedStocks.add(key);
            }
            writeStorage(window.localStorage, WATCHED_STOCKS_KEY, JSON.stringify(Array.from(watchedStocks)));
            applyWatchState();
            applyFilter(currentFilter);
        });
    });
    if (industrySelect) {
        const industryKey = "buildingStory.stockIndustryFilter";
        const industries = Array.from(new Set(Array.from(rows).map((r) => r.dataset.stockIndustry).filter(Boolean)));
        industries.forEach((ind) => {
            const opt = document.createElement("option");
            opt.value = ind;
            opt.textContent = ind;
            industrySelect.append(opt);
        });
        const savedIndustry = readStorage(window.sessionStorage, industryKey) || "all";
        if ([...industrySelect.options].some((o) => o.value === savedIndustry)) {
            industrySelect.value = savedIndustry;
        }
        industrySelect.addEventListener("change", () => {
            writeStorage(window.sessionStorage, industryKey, industrySelect.value);
            applyFilter(currentFilter);
            if (list) list.scrollTop = 0;
        });
    }
    if (list && sortSelect) {
        const legacySortKey = "buildingStory.stockSort";
        const sortKey = legacySortKey + ":" + (document.body.dataset.shortcutPlayer || "default");
        const persistSort = () => {
            writeStorage(window.localStorage, sortKey, sortSelect.value);
            writeStorage(window.sessionStorage, sortKey, sortSelect.value);
        };
        const applySort = () => {
            const ordered = Array.from(rows);
            if (sortSelect.value === "changeDesc") {
                ordered.sort((a, b) => Number(b.dataset.stockChange || 0) - Number(a.dataset.stockChange || 0));
            } else if (sortSelect.value === "changeAsc") {
                ordered.sort((a, b) => Number(a.dataset.stockChange || 0) - Number(b.dataset.stockChange || 0));
            } else if (sortSelect.value === "capDesc") {
                ordered.sort((a, b) => Number(b.dataset.stockCap || 0) - Number(a.dataset.stockCap || 0));
            } else if (sortSelect.value === "volatility") {
                ordered.sort((a, b) => Number(a.dataset.stockVolatility) - Number(b.dataset.stockVolatility));
            } else if (sortSelect.value === "dividend") {
                ordered.sort((a, b) => Number(b.dataset.stockDividend ?? -1) - Number(a.dataset.stockDividend ?? -1));
            } else {
                return;
            }
            list.append(...ordered);
        };
        const savedSort = readStorage(window.localStorage, sortKey)
                ?? readStorage(window.sessionStorage, sortKey) ?? readStorage(window.sessionStorage, legacySortKey);
        sortSelect.value = Array.from(sortSelect.options).some(option => option.value === savedSort)
            ? savedSort : "default";
        persistSort();
        applySort();
        panel.addEventListener("stock-prices-updated", () => {
            const scrollTop = list.scrollTop;
            applySort();
            list.scrollTop = scrollTop;
        });
        sortSelect.addEventListener("change", () => {
            persistSort();
            if (sortSelect.value === "default") list.append(...rows);
            else applySort();
            list.scrollTop = 0;
        });
    }
    applyFilter(currentFilter);
    if (list) {
        list.scrollTop = Number(readStorage(window.sessionStorage, STOCK_LIST_SCROLL_KEY)) || 0;
        list.addEventListener("scroll", () => {
            writeStorage(window.sessionStorage, STOCK_LIST_SCROLL_KEY, String(list.scrollTop));
        }, { passive: true });
    }
}

setupStockPanel();

let disposeStockChart = setupStockChart({ onNewsOpen: syncGamePauseState });
document.querySelector("[data-stock-detail]")?.addEventListener("click", (event) => {
    if (!event.target.closest("[data-stock-chart-detach]")) return;
    const stockKey = event.currentTarget.dataset.stockDetail;
    const url = new URL("/stocks/chart-window", window.location.origin);
    url.searchParams.set("stockKey", stockKey);
    const popup = window.open(url, `stockChart-${document.body.dataset.shortcutPlayer}`, "popup,width=940,height=670");
    if (popup) popup.focus();
    else gameToasts.push("팝업을 허용하면 차트를 분리할 수 있습니다.");
});

function setupStockOrderTabs() {
    document.querySelectorAll("[data-stock-order-context]").forEach((context) => {
        const tabs = context.querySelectorAll("[data-stock-order-tab]");
        const forms = context.querySelectorAll("[data-stock-order-form]");
        function select(tab) {
            if (tab) {
                const selectedSide = tab.dataset.stockOrderTab;
                tabs.forEach((item) => {
                    item.classList.toggle("active", item === tab);
                    item.setAttribute("aria-selected", String(item === tab));
                });
                forms.forEach((form) => {
                    form.classList.toggle("active", form.dataset.stockOrderForm === selectedSide);
                });
            }
        }
        const failedSide = context.querySelector("[data-fresh-stock-error]")?.closest("form")?.dataset.stockOrderForm;
        const activeSideKey = `${STOCK_SEARCH_KEY}.orderSide`;
        if (failedSide) writeStorage(window.sessionStorage, activeSideKey, failedSide);
        const activeSide = failedSide || readStorage(window.sessionStorage, activeSideKey);
        select([...tabs].find((tab) => tab.dataset.stockOrderTab === activeSide) || tabs[0]);
        tabs.forEach((tab) => {
            tab.addEventListener("click", () => {
                select(tab);
                writeStorage(window.sessionStorage, activeSideKey, tab.dataset.stockOrderTab);
            });
        });
    });
}

setupStockOrderTabs();

function setupStockAccountDialog() {
    const dialog = document.querySelector("[data-stock-account-dialog]");
    const closeButton = dialog?.querySelector("[data-stock-account-close]");
    if (!dialog || !closeButton) {
        return;
    }

    document.querySelectorAll("[data-stock-account-open]").forEach((button) => {
        button.addEventListener("click", () => {
            dialog.showModal();
            if (button.dataset.depositAmount) {
                dialog.querySelector('[data-stock-exchange-tab="deposit"]')?.click();
                const input = dialog.querySelector('[data-exchange-type="deposit"] input[name="amount"]');
                input.value = button.dataset.depositAmount;
                input.dispatchEvent(new Event("input", { bubbles: true }));
                input.focus();
                input.select();
            }
            syncGamePauseState();
        });
    });
    closeButton.addEventListener("click", () => dialog.close());
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", () => {
        syncGamePauseState();
    });
}

setupStockAccountDialog();

function setupStockIpoDialog() {
    const dialog = document.querySelector("[data-stock-ipo-dialog]");
    const openButton = document.querySelector("[data-stock-ipo-open]");
    if (!dialog || !openButton) {
        return;
    }
    const closeButtons = dialog.querySelectorAll("[data-stock-ipo-close]");
    const quantityInput = dialog.querySelector("[data-stock-ipo-quantity]");
    const quickButtons = dialog.querySelectorAll("[data-stock-ipo-percent]");
    const submit = dialog.querySelector("[data-stock-ipo-submit]");
    const offerPrice = Number(dialog.dataset.offerPrice) || 0;
    const allocationPercent = Number(dialog.dataset.allocationPercent) || 0;
    const fee = Number(dialog.dataset.subscriptionFee) || 0;
    let maximum = Number(quantityInput?.max) || 0;

    const updatePreview = () => {
        if (!quantityInput) return;
        const quantity = maximum > 0 ? Math.max(1, Math.min(maximum, Math.trunc(Number(quantityInput.value)) || 1)) : 0;
        quantityInput.value = String(quantity);
        const allocated = quantity > 0 ? Math.max(1, Math.floor(quantity * allocationPercent / 100)) : 0;
        const reserved = quantity > 0 ? quantity * offerPrice + fee : 0;
        const refund = (quantity - allocated) * offerPrice;
        dialog.querySelector("[data-stock-ipo-reserved]").textContent = formatStockAmount(reserved, "원");
        dialog.querySelector("[data-stock-ipo-allocation]").textContent = `${allocated.toLocaleString("ko-KR")}주`;
        dialog.querySelector("[data-stock-ipo-refund]").textContent = formatStockAmount(refund, "원");
    };

    dialog.addEventListener("stock-ipo-limit-updated", (event) => {
        if (!quantityInput) return;
        maximum = Math.max(0, Number(event.detail) || 0);
        quantityInput.max = String(maximum);
        quantityInput.disabled = maximum === 0;
        quickButtons.forEach((button) => { button.disabled = maximum === 0; });
        submit.disabled = maximum === 0;
        dialog.querySelector("[data-stock-ipo-maximum]").textContent = formatStockAmount(maximum, "주");
        updatePreview();
    });
    openButton.addEventListener("click", () => {
        dialog.showModal();
        updatePreview();
        syncGamePauseState();
    });
    closeButtons.forEach((button) => button.addEventListener("click", () => dialog.close()));
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) dialog.close();
    });
    dialog.addEventListener("close", syncGamePauseState);
    quantityInput?.addEventListener("input", updatePreview);
    quickButtons.forEach((button) => {
        button.addEventListener("click", () => {
            quantityInput.value = String(Math.max(1, Math.floor(maximum * Number(button.dataset.stockIpoPercent) / 100)));
            updatePreview();
        });
    });
}

setupStockIpoDialog();
followScheduleLink((target) => {
    if (target !== "notice-ipo") return false;
    const button = document.querySelector("[data-stock-ipo-open]");
    if (!button) return false;
    if (!document.querySelector("[data-stock-ipo-dialog][open]")) button.click();
    return true;
});

function followScheduleLink(open) {
    const follow = () => {
        const target = window.location.hash.slice(1);
        if (!target.startsWith("notice-") || !open(target)) return;
        window.history.replaceState(window.history.state, "", window.location.pathname + window.location.search);
    };
    window.addEventListener("hashchange", follow);
    follow();
}

function setupStockIpoResultDialog() {
    const dialog = document.querySelector("[data-stock-ipo-result-dialog]");
    if (!dialog) {
        return;
    }
    let acknowledged = false;
    const closeResult = () => {
        if (!acknowledged && dialog.dataset.resultReadUrl) {
            acknowledged = true;
            fetch(dialog.dataset.resultReadUrl, { method: "POST" }).catch(() => {});
        }
        dialog.close();
    };
    dialog.querySelectorAll("[data-stock-ipo-result-close]").forEach((button) => {
        button.addEventListener("click", closeResult);
    });
    dialog.querySelectorAll("[data-stock-ipo-result-go]").forEach((link) => {
        link.addEventListener("click", async (event) => {
            event.preventDefault();
            const href = link.getAttribute("href");
            if (!href || navigating) return;
            navigating = true;
            persistTickProgress(currentTickProgressMs(), true);
            if (!acknowledged && dialog.dataset.resultReadUrl) {
                acknowledged = true;
                try {
                    await fetch(dialog.dataset.resultReadUrl, { method: "POST" });
                } catch (error) { console.debug("[ignored]", error); }
            }
            dialog.close();
            if (window.top !== window) {
                window.top.postMessage({ type: "buildingStory:softReload", url: href }, window.location.origin);
            } else {
                window.location.assign(href);
            }
        });
    });
    dialog.addEventListener("cancel", (event) => {
        event.preventDefault();
        closeResult();
    });
    dialog.showModal();
    syncGamePauseState();
}

setupStockIpoResultDialog();

function setupStockNewsPanel() {
    const panel = document.querySelector("[data-stock-news-panel]");
    const dialog = document.querySelector("[data-stock-news-dialog]");
    if (!panel || !dialog) {
        return;
    }
    syncStockNewsRead();

    const filterButtons = panel.querySelectorAll("[data-stock-news-filter]");
    const newsItems = panel.querySelectorAll("[data-stock-news-category]");
    const emptyMessage = panel.querySelector(".stock-news-empty");
    const newsCount = panel.querySelector("[data-stock-news-count]");
    const detailArticles = dialog.querySelectorAll("[data-stock-news-detail]");
    const closeButtons = dialog.querySelectorAll("[data-stock-news-close]");
    const heading = dialog.querySelector("[data-stock-news-heading]");
    const linkedNewsList = dialog.querySelector("[data-stock-chart-news-list]");
    const backButton = dialog.querySelector("[data-stock-news-back]");
    let returnToList = null;

    const NEWS_FILTER_KEY = "buildingStory.stockNewsFilter";

    function applyNewsFilter(filter) {
        const safeFilter = filter || "all";
        let visibleCount = 0;
        newsItems.forEach((item) => {
            const visible = safeFilter === "all" || item.dataset.stockNewsCategory === safeFilter;
            item.hidden = !visible;
            if (visible) {
                visibleCount++;
            }
        });
        filterButtons.forEach((button) => {
            const selected = button.dataset.stockNewsFilter === safeFilter;
            button.classList.toggle("active", selected);
            button.setAttribute("aria-selected", String(selected));
        });
        if (emptyMessage) {
            emptyMessage.hidden = visibleCount > 0;
            emptyMessage.textContent = newsItems.length === 0 ? "아직 발행된 뉴스가 없습니다."
                : "최근 뉴스 목록에 이 분류의 기사가 없습니다.";
        }
        if (newsCount) newsCount.textContent = safeFilter === "all" ? `최신 ${newsItems.length}건`
            : `${visibleCount}건 / 최신 ${newsItems.length}건`;
        try { window.sessionStorage.setItem(NEWS_FILTER_KEY, safeFilter); } catch (error) { console.debug("[ignored]", error); }
    }

    filterButtons.forEach((button) => {
        button.addEventListener("click", () => applyNewsFilter(button.dataset.stockNewsFilter));
    });
    const savedNewsFilter = readStorage(window.sessionStorage, NEWS_FILTER_KEY);

    document.querySelectorAll("[data-stock-news-open]").forEach((item) => {
        item.addEventListener("click", () => {
            const detailKey = item.dataset.stockNewsOpen;
            let selectedDetail = null;
            detailArticles.forEach((detail) => {
                const selected = detail.dataset.stockNewsDetail === detailKey;
                detail.hidden = !selected;
                if (selected) {
                    selectedDetail = detail;
                }
            });
            if (!selectedDetail) {
                return;
            }
            const matchingFeedItem = Array.from(newsItems).find((feedItem) => feedItem.dataset.stockNewsOpen === detailKey);
            if (matchingFeedItem?.classList.contains("unread") && item.dataset.stockNewsReadUrl) {
                markStockNewsRead(detailKey, item.dataset.stockNewsReadUrl);
            }
            returnToList = dialog.open && !linkedNewsList.hidden ? {
                scrollTop: linkedNewsList.scrollTop,
                heading: heading.textContent,
                headline: linkedNewsList.querySelector(`[data-article-id="${CSS.escape(detailKey)}"]`)
            } : null;
            backButton.hidden = !returnToList;
            linkedNewsList.hidden = true;
            heading.textContent = "뉴스 상세";
            if (!dialog.open) dialog.showModal();
            syncGamePauseState();
            (returnToList ? backButton : closeButtons[0])?.focus();
        });
    });

    backButton.addEventListener("click", () => {
        if (!returnToList) return;
        detailArticles.forEach((article) => { article.hidden = true; });
        heading.textContent = returnToList.heading;
        linkedNewsList.hidden = false;
        linkedNewsList.scrollTop = returnToList.scrollTop;
        (returnToList.headline || closeButtons[0])?.focus({ preventScroll: true });
        backButton.hidden = true;
        returnToList = null;
    });

    closeButtons.forEach((button) => button.addEventListener("click", () => dialog.close()));
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", () => {
        returnToList = null;
        syncGamePauseState();
    });
    applyNewsFilter(Array.from(filterButtons).some((button) => button.dataset.stockNewsFilter === savedNewsFilter)
        ? savedNewsFilter : "all");
}

setupStockNewsPanel();

function setupCompanyInformationDialog(kind) {
    const dialog = document.querySelector(`[data-company-${kind}-dialog]`);
    const openButtons = document.querySelectorAll(`[data-company-${kind}-open]`);
    if (!dialog || openButtons.length === 0) {
        return;
    }
    const detailArticles = dialog.querySelectorAll(`[data-company-${kind}-detail]`);
    const closeButtons = dialog.querySelectorAll("[data-company-dialog-close]");

    openButtons.forEach((button) => {
        button.addEventListener("click", () => {
            const detailKey = button.dataset[`company${kind[0].toUpperCase()}${kind.slice(1)}Open`];
            let selected = null;
            detailArticles.forEach((article) => {
                const articleKey = article.dataset[`company${kind[0].toUpperCase()}${kind.slice(1)}Detail`];
                article.hidden = articleKey !== detailKey;
                if (!article.hidden) {
                    selected = article;
                }
            });
            if (!selected) {
                return;
            }
            const completesCompanyTutorial = kind === "report"
                && detailKey === "1"
                && document.querySelector("[data-company-tutorial-notice]");
            if ((button.classList.contains("unread") || completesCompanyTutorial) && button.dataset.companyReadUrl) {
                fetch(button.dataset.companyReadUrl, { method: "POST" })
                    .then((response) => response.json())
                    .then((result) => {
                        if (result.read) {
                            button.classList.remove("unread");
                            button.querySelector(".company-new-mark")?.remove();
                            const unreadCount = document.querySelector(`[data-company-unread-count="${kind}"]`);
                            if (unreadCount) {
                                const currentCount = Number(unreadCount.textContent.replace(/[^0-9]/g, "")) || 0;
                                const nextCount = Math.max(0, currentCount - 1);
                                unreadCount.textContent = `미확인 ${nextCount}`;
                                unreadCount.hidden = nextCount === 0;
                            }
                            if (kind === "report" && detailKey === "1") {
                                document.querySelector("[data-company-tutorial-notice]")?.remove();
                            }
                        }
                    })
                    .catch(() => {});
            }
            dialog.showModal();
            syncGamePauseState();
            dialog.querySelector("[data-company-dialog-close]")?.focus();
        });
    });
    closeButtons.forEach((button) => button.addEventListener("click", () => dialog.close()));
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", syncGamePauseState);
}

setupCompanyInformationDialog("news");
setupCompanyInformationDialog("report");

function setupStockExchangeTabs() {
    const dialog = document.querySelector("[data-stock-account-dialog]");
    if (!dialog) {
        return;
    }
    const tabs = dialog.querySelectorAll("[data-stock-exchange-tab]");
    const forms = dialog.querySelectorAll("[data-stock-exchange-form]");
    tabs.forEach((tab) => {
        tab.addEventListener("click", () => {
            const type = tab.dataset.stockExchangeTab;
            tabs.forEach((item) => item.classList.toggle("active", item === tab));
            forms.forEach((form) => form.classList.toggle("active", form.dataset.exchangeType === type));
        });
    });
}

setupStockExchangeTabs();

function formatStockAmount(amount, unit) {
    const safeAmount = Math.max(0, Math.trunc(Number(amount) || 0));
    if (safeAmount === 0) {
        return `0${unit}`;
    }
    let remaining = safeAmount;
    const jo = Math.floor(remaining / 1000000000000);
    remaining %= 1000000000000;
    const eok = Math.floor(remaining / 100000000);
    remaining %= 100000000;
    const man = Math.floor(remaining / 10000);
    const won = remaining % 10000;
    let text = "";
    if (jo > 0) {
        text += `${jo}조`;
    }
    if (eok > 0) {
        text += `${eok}억`;
    }
    if (man > 0) {
        text += `${man}만`;
    }
    if (won > 0 || text === "") {
        text += `${won}`;
    }
    return `${text}${unit}`;
}

function formatCashAmount(amount) {
    return formatStockAmount(amount, "원");
}

function stockTradeFee(grossAmount) {
    return Math.ceil(Math.max(0, grossAmount) * STOCK_FEE_RATE);
}

function stockPanelRoot() {
    return document.querySelector(".stock-panel");
}

function playerSecuritiesCashBalance() {
    return Number(stockPanelRoot()?.dataset.securitiesCash || 0);
}

function playerCashBalance() {
    return Number(stockPanelRoot()?.dataset.playerCash || 0);
}

function readStockOrderChoices() {
    try {
        return JSON.parse(window.sessionStorage.getItem(STOCK_ORDER_PERCENT_KEY) || "{}");
    } catch {
        return {};
    }
}

function stockOrderQuantityKey(form) {
    const context = form?.closest("[data-stock-order-context]");
    if (!context || !form) {
        return "";
    }
    const side = form.hasAttribute("data-stock-buy-form") ? "buy" : "sell";
    return `${context.dataset.stockOrderContext}:${side}`;
}

function saveStockOrderChoice(form, value) {
    const key = stockOrderQuantityKey(form);
    if (!key) {
        return;
    }
    const saved = readStockOrderChoices();
    saved[key] = value;
    writeStorage(window.sessionStorage, STOCK_ORDER_PERCENT_KEY, JSON.stringify(saved));
}

function restoreStockOrderChoices() {
    const saved = readStockOrderChoices();
    document.querySelectorAll(".stock-order-form").forEach((form) => {
        const key = stockOrderQuantityKey(form);
        const choice = saved[key];
        if (typeof choice === "string") {
            form.dataset.orderMode = "percent";
            form.querySelector("[data-stock-order-percent]").value = choice;
        } else if (choice && typeof choice.quantity === "string") {
            form.querySelector("[data-stock-order-quantity]").value = choice.quantity;
        }
    });
}

function readStockExchangeQuantities() {
    try {
        return JSON.parse(window.sessionStorage.getItem(STOCK_EXCHANGE_QUANTITY_KEY) || "{}");
    } catch {
        return {};
    }
}

function saveStockExchangeQuantity(form, value) {
    if (!form?.dataset.exchangeType) {
        return;
    }
    const saved = readStockExchangeQuantities();
    saved[form.dataset.exchangeType] = String(Math.max(1, Math.trunc(Number(String(value).replace(/,/g, "")) || 1)));
    writeStorage(window.sessionStorage, STOCK_EXCHANGE_QUANTITY_KEY, JSON.stringify(saved));
}

function restoreStockExchangeQuantities() {
    const saved = readStockExchangeQuantities();
    document.querySelectorAll("[data-stock-exchange-form]").forEach((form) => {
        const input = form.querySelector("input[name='amount']");
        const value = saved[form.dataset.exchangeType];
        if (input && value) {
            const digits = String(value).replace(/[^0-9]/g, "");
            const maximum = form.dataset.exchangeType === "deposit" ? playerCashBalance() : playerSecuritiesCashBalance();
            const amount = Math.max(1, Math.min(Number(digits) || 1, Math.max(1, maximum)));
            input.value = amount.toLocaleString("ko-KR");
        }
    });
}

function updateStockTradeEstimates() {
    // 비율을 현재 주문 가능한 최대 수량으로 환산한다. 서버는 전달된 최종 수량을 다시 검증한다.
    document.querySelectorAll("[data-stock-order-context]").forEach((context) => {
        const price = Number(context.dataset.stockPrice || 0);
        const ownedQuantity = Number(context.dataset.ownedQuantity || 0);
        const marketBuyLimit = Number(context.dataset.marketBuyLimit || 0);
        const marketSellLimit = Number(context.dataset.marketSellLimit || 0);
        const availableBuy = Number(context.dataset.marketBuyAvailable || 0);
        const oneShareBuyPrice = Number(context.dataset.stockOneShareBuyPrice || 0);
        const oneShareCost = oneShareBuyPrice + stockTradeFee(oneShareBuyPrice);
        const cash = playerSecuritiesCashBalance();
        context.querySelectorAll(".stock-order-form").forEach((form) => {
            const isBuy = form.hasAttribute("data-stock-buy-form");
            const maximum = isBuy ? marketBuyLimit : Math.min(ownedQuantity, marketSellLimit);
            const range = form.querySelector("[data-stock-order-percent]");
            const quantityInput = form.querySelector("[data-stock-order-quantity]");
            if (!range || !quantityInput) {
                return;
            }
            const byPercent = form.dataset.orderMode === "percent";
            const percent = Number(range.value);
            if (byPercent) {
                quantityInput.value = maximum > 0 ? String(Math.max(1, Math.floor(maximum * percent / 100))) : "1";
            }
            const quantity = quantityInput.valueAsNumber;
            const validQuantity = Number.isSafeInteger(quantity) && quantity > 0;
            const orderable = validQuantity && quantity <= maximum;
            const singleBuy = isBuy && quantity === 1 && oneShareBuyPrice > 0;
            const grossAmount = orderable ? (singleBuy ? oneShareBuyPrice : price * quantity) : 0;
            const fee = stockTradeFee(grossAmount);
            const netAmount = isBuy ? grossAmount + fee : Math.max(0, grossAmount - fee);
            form.querySelector("[data-stock-order-percent-output]").textContent = byPercent ? `${percent}%` : "직접 입력";
            form.querySelector("[data-stock-order-gross-output]").textContent = orderable ? formatStockAmount(grossAmount, "원") : "—";
            form.querySelector("[data-stock-order-fee-output]").textContent = orderable ? formatStockAmount(fee, "원") : "—";
            form.querySelector("[data-stock-order-net-output]").textContent = orderable ? formatStockAmount(netAmount, "원") : "—";
            const needsDeposit = isBuy && maximum === 0 && availableBuy > 0 && cash < oneShareCost;
            const hint = form.querySelector("[data-stock-order-hint]");
            const deposit = form.querySelector("[data-stock-account-open]");
            let message = "";
            if (needsDeposit) {
                message = `1주 매수에 필요한 예수금: ${formatCashAmount(oneShareCost)} (수수료 포함)`;
            } else if (maximum === 0) {
                message = !isBuy && ownedQuantity === 0 ? "보유한 주식이 없습니다."
                    : isBuy && availableBuy > 0 ? "현재 예수금으로 주문할 수 있는 수량이 없습니다."
                    : "현재 시장에서 주문할 수 있는 수량이 없습니다.";
            } else if (!orderable) {
                message = `1~${maximum.toLocaleString("ko-KR")}주까지 주문할 수 있습니다.`;
            }
            hint.textContent = message;
            hint.hidden = !message;
            if (deposit) {
                deposit.hidden = !needsDeposit;
                deposit.dataset.depositAmount = needsDeposit ? String(oneShareCost - cash) : "";
            }
            const submit = form.querySelector("[data-stock-order-submit]");
            if (submit) {
                const side = isBuy ? "매수" : "매도";
                submit.textContent = orderable ? `${quantity.toLocaleString("ko-KR")}주 ${side}` : side;
                submit.disabled = !orderable;
            }
            form.querySelectorAll("[data-order-percent]").forEach((button) => {
                button.classList.toggle("active", byPercent && Number(button.dataset.orderPercent) === percent);
            });
        });
    });
}

let stockOrderSubmitting = false;
let pendingStockOrder = null;
const stockPriceConfirm = document.querySelector("[data-stock-price-confirm]");

function stockOrderSubmitButton(form) {
    return form.querySelector("[data-stock-order-submit]");
}

function showStockOrderError(form, message) {
    const error = form.querySelector("[data-stock-order-error]");
    if (!error) {
        return;
    }
    error.textContent = message || "주문하지 못했습니다.";
    error.hidden = false;
}

function resetStockOrderSubmission(form) {
    stockOrderSubmitting = false;
    const submit = stockOrderSubmitButton(form);
    if (submit) {
        submit.disabled = false;
    }
    updateStockTradeEstimates();
    if (deferredDayNavigation) {
        const result = deferredDayNavigation;
        deferredDayNavigation = null;
        finishDayNavigation(result);
    }
}

function formatStockOrderPrice(value) {
    return Number(value || 0).toLocaleString("ko-KR") + "원";
}

function openStockPriceConfirm(form, body, data) {
    if (!stockPriceConfirm) {
        showStockOrderError(form, "가격이 갱신되었습니다. 화면을 새로고침한 뒤 다시 주문하세요.");
        resetStockOrderSubmission(form);
        return;
    }
    pendingStockOrder = { form, body, data };
    stockPriceConfirm.querySelector("[data-price-old]").textContent = formatStockOrderPrice(data.expectedPrice);
    stockPriceConfirm.querySelector("[data-price-new]").textContent = formatStockOrderPrice(data.currentPrice);
    stockPriceConfirm.showModal();
    syncGamePauseState();
}

async function submitStockOrder(form, body) {
    const response = await fetch(form.dataset.stockOrderEndpoint, {
        method: "POST",
        body,
        headers: { Accept: "application/json" }
    });
    if (!response.ok) {
        throw new Error(`주문 HTTP ${response.status}`);
    }
    return response.json();
}

async function processStockOrder(form, body) {
    try {
        const data = await submitStockOrder(form, body);
        if (data.status === "PRICE_CHANGED") {
            openStockPriceConfirm(form, body, data);
            return;
        }
        if (data.status === "SUCCESS") {
            window.location.reload();
            return;
        }
        showStockOrderError(form, data.message);
    } catch (error) {
        showStockOrderError(form, "주문을 처리하지 못했습니다. 잠시 후 다시 시도하세요.");
        console.debug("[stock-order]", error);
    }
    resetStockOrderSubmission(form);
}

document.querySelectorAll(".stock-order-form[data-stock-order-endpoint]").forEach((form) => {
    form.addEventListener("submit", (event) => {
        event.preventDefault();
        if (stockOrderSubmitting) return;
        stockOrderSubmitting = true;
        saveScrollPosition();
        const submit = stockOrderSubmitButton(form);
        const error = form.querySelector("[data-stock-order-error]");
        const body = new FormData(form);
        body.set("side", form.dataset.stockOrderForm);
        if (error) error.hidden = true;
        if (submit) submit.disabled = true;
        void processStockOrder(form, body);
    });
});

if (stockPriceConfirm) {
    stockPriceConfirm.querySelector("[data-price-cancel]").addEventListener("click", () => {
        const pending = pendingStockOrder;
        pendingStockOrder = null;
        stockPriceConfirm.close();
        if (pending) {
            resetStockOrderSubmission(pending.form);
        }
    });
    stockPriceConfirm.querySelector("[data-price-ok]").addEventListener("click", () => {
        if (!pendingStockOrder) {
            return;
        }
        const pending = pendingStockOrder;
        const input = pending.form.querySelector("input[name='expectedPrice']");
        pending.body.set("expectedPrice", String(pending.data.currentPrice));
        if (input) {
            input.value = String(pending.data.currentPrice);
        }
        pendingStockOrder = null;
        stockPriceConfirm.close();
        void processStockOrder(pending.form, pending.body);
    });
    stockPriceConfirm.addEventListener("close", () => {
        if (stockPriceConfirm.open) return;
        if (pendingStockOrder) {
            const pending = pendingStockOrder;
            pendingStockOrder = null;
            resetStockOrderSubmission(pending.form);
        }
        syncGamePauseState();
    });
}

function stockExchangeMaximum(form) {
    return form.dataset.exchangeType === "deposit" ? playerCashBalance() : playerSecuritiesCashBalance();
}

function updateStockExchangeEstimates() {
    document.querySelectorAll("[data-stock-exchange-form]").forEach((form) => {
        const input = form.querySelector("input[name='amount']");
        const preview = form.querySelector("[data-exchange-preview]");
        if (!input || !preview) {
            return;
        }
        const amount = Math.max(0, Number(String(input.value || "").replace(/,/g, "")) || 0);
        const maximum = stockExchangeMaximum(form);
        const over = amount > maximum;
        const verb = form.dataset.exchangeType === "deposit" ? "입금" : "출금";
        const cash = playerCashBalance();
        const securities = playerSecuritiesCashBalance();
        const afterCash = form.dataset.exchangeType === "deposit" ? cash - amount : cash + amount;
        const afterSecurities = form.dataset.exchangeType === "deposit" ? securities + amount : securities - amount;
        preview.textContent = `${verb} 가능 ${formatCashAmount(maximum)} / ${verb} ${formatCashAmount(amount)}`
                + (over ? " · " + verb + " 가능 금액을 초과했습니다" : ` · 후 개인자금 ${formatCashAmount(afterCash)} · 예수금 ${formatCashAmount(afterSecurities)}`);
        preview.classList.toggle("is-over", over);
        input.setAttribute("aria-invalid", String(over));
        input.classList.toggle("is-over", over);
        const submit = form.querySelector("button[type='submit']");
        if (submit) {
            submit.disabled = over || amount <= 0;
        }
    });
}

function setupStockEstimateInputs() {
    restoreStockOrderChoices();
    restoreStockExchangeQuantities();
    document.querySelectorAll(".stock-order-form").forEach((form) => {
        const range = form.querySelector("[data-stock-order-percent]");
        const input = form.querySelector("[data-stock-order-quantity]");
        range.addEventListener("input", () => {
            form.dataset.orderMode = "percent";
            saveStockOrderChoice(form, range.value);
            updateStockTradeEstimates();
        });
        input.addEventListener("input", () => {
            form.dataset.orderMode = "quantity";
            saveStockOrderChoice(form, { quantity: input.value });
            updateStockTradeEstimates();
        });
        form.querySelector("[data-order-one]").addEventListener("click", () => {
            input.value = "1";
            input.dispatchEvent(new Event("input"));
        });
        form.querySelectorAll("[data-order-percent]").forEach((button) => {
            button.addEventListener("click", () => {
                range.value = button.dataset.orderPercent;
                range.dispatchEvent(new Event("input"));
            });
        });
    });
    document.querySelectorAll("[data-stock-exchange-form] input[name='amount']").forEach((input) => {
        input.addEventListener("input", () => {
            const digits = input.value.replace(/[^0-9]/g, "");
            input.value = digits ? Number(digits).toLocaleString("ko-KR") : "";
            saveStockExchangeQuantity(input.closest("[data-stock-exchange-form]"), digits || "1");
            updateStockExchangeEstimates();
        });
        input.addEventListener("blur", () => {
            const form = input.closest("[data-stock-exchange-form]");
            const maximum = stockExchangeMaximum(form);
            const digits = input.value.replace(/[^0-9]/g, "");
            const amount = Math.max(1, Math.min(Number(digits) || 1, Math.max(1, maximum)));
            input.value = amount.toLocaleString("ko-KR");
            saveStockExchangeQuantity(form, String(amount));
            updateStockExchangeEstimates();
        });
    });
    updateStockTradeEstimates();
    updateStockExchangeEstimates();
}

setupStockEstimateInputs();

document.addEventListener("click", (event) => {
    const button = event.target.closest("[data-exchange-action]");
    if (!button) {
        return;
    }
    const form = button.closest("[data-stock-exchange-form]");
    const input = form?.querySelector("input[name='amount']");
    if (!form || !input) {
        return;
    }
    event.preventDefault();
    event.stopPropagation();
    const maximum = form.dataset.exchangeType === "deposit"
        ? playerCashBalance()
        : playerSecuritiesCashBalance();
    let nextAmount = Number(input.value || 0);
    if (button.dataset.exchangeAction === "max") {
        nextAmount = maximum;
    } else if (button.dataset.exchangeAction === "set") {
        nextAmount = Number(button.dataset.exchangeValue || 0);
    }
    input.value = String(Math.max(1, Math.min(Math.max(1, maximum), Math.trunc(nextAmount) || 1)));
    form.querySelectorAll("[data-exchange-action]").forEach((item) => item.classList.toggle("active", item === button));
    saveStockExchangeQuantity(form, input.value);
    input.dispatchEvent(new Event("input", { bubbles: true }));
    updateStockExchangeEstimates();
}, true);

function setupStockTradeHistoryFilters() {
    const panel = document.querySelector("[data-stock-history-panel]");
    if (!panel) {
        return;
    }
    const typeButtons = panel.querySelectorAll("[data-trade-filter]");
    const stockSelect = panel.querySelector("[data-trade-stock-filter]");
    const rows = panel.querySelectorAll(".stock-trade-history li[data-trade-type]");
    const emptyMessage = panel.querySelector(".stock-trade-empty-message");
    const TRADE_TYPE_KEY = "buildingStory.stockTradeTypeFilter";
    const TRADE_STOCK_KEY = "buildingStory.stockTradeStockFilter";
    let currentType = "all";
    try {
        const savedType = window.sessionStorage.getItem(TRADE_TYPE_KEY);
        if (savedType) currentType = savedType;
        const savedStock = window.sessionStorage.getItem(TRADE_STOCK_KEY);
        if (savedStock && stockSelect && [...stockSelect.options].some((o) => o.value === savedStock)) {
            stockSelect.value = savedStock;
        }
    } catch (error) { console.debug("[ignored]", error); }
    typeButtons.forEach((item) => item.classList.toggle("active", (item.dataset.tradeFilter || "all") === currentType));

    function applyHistoryFilter() {
        const stockKey = stockSelect?.value || "all";
        let visibleCount = 0;
        rows.forEach((row) => {
            const typeMatches = currentType === "all" || row.dataset.tradeType === currentType;
            const stockMatches = stockKey === "all" || row.dataset.tradeStockKey === stockKey;
            const visible = typeMatches && stockMatches;
            row.hidden = !visible;
            if (visible) {
                visibleCount += 1;
            }
        });
        if (emptyMessage) {
            emptyMessage.hidden = visibleCount > 0 || rows.length === 0;
        }
        try {
            window.sessionStorage.setItem(TRADE_TYPE_KEY, currentType);
            window.sessionStorage.setItem(TRADE_STOCK_KEY, stockKey);
        } catch (error) { console.debug("[ignored]", error); }
    }

    typeButtons.forEach((button) => {
        button.addEventListener("click", () => {
            currentType = button.dataset.tradeFilter || "all";
            typeButtons.forEach((item) => item.classList.toggle("active", item === button));
            applyHistoryFilter();
        });
    });
    stockSelect?.addEventListener("change", applyHistoryFilter);
    applyHistoryFilter();
}

setupStockTradeHistoryFilters();

function setupStockExchangeForms() {
    // 증권계좌 입출금은 fetch로 처리해 페이지 전체를 새로고침하지 않고 잔액과 미리보기만 갱신한다.
    document.querySelectorAll("[data-stock-exchange-form]").forEach((form) => {
        form.addEventListener("submit", async (event) => {
            event.preventDefault();
            const button = form.querySelector("button[type='submit']");
            const type = form.dataset.exchangeType === "deposit" ? "cash-in" : "cash-out";
            if (button) {
                button.disabled = true;
            }
            try {
                const context = document.querySelector("[data-stock-order-context]");
                const ipoDialog = document.querySelector("[data-stock-ipo-dialog][data-ipo-stock-key]");
                const body = new FormData(form);
                const amountInput = form.querySelector("input[name='amount']");
                const amount = amountInput ? Number(amountInput.value.replace(/[^0-9]/g, "")) : 0;
                if (amount <= 0 || amount > stockExchangeMaximum(form)) {
                    if (button) {
                        button.disabled = false;
                    }
                    updateStockExchangeEstimates();
                    return;
                }
                if (amountInput) {
                    body.set("amount", String(amount));
                }
                if (context) body.set("stockKey", context.dataset.stockOrderContext);
                if (ipoDialog) body.set("ipoStockKey", ipoDialog.dataset.ipoStockKey);
                const response = await fetch(form.action, {
                    method: "POST",
                    body
                });
                const result = await response.json();
                if (result.redirect) {
                    navigating = true;
                    window.location.href = result.redirect;
                    return;
                }
                if (cashValue && result.cash) {
                    cashValue.textContent = result.cash;
                }
                if (securitiesCashValue && result.securitiesCash) {
                    securitiesCashValue.textContent = result.securitiesCash;
                }
                const railSecuritiesCash = document.querySelector("#stockRailSecuritiesCash");
                const dialogCash = document.querySelector("#stockDialogCash");
                const dialogSecuritiesCash = document.querySelector("#stockDialogSecuritiesCash");
                if (railSecuritiesCash && result.securitiesCash) {
                    railSecuritiesCash.textContent = result.securitiesCash;
                }
                if (dialogCash && result.cash) {
                    dialogCash.textContent = result.cash;
                }
                if (dialogSecuritiesCash && result.securitiesCash) {
                    dialogSecuritiesCash.textContent = result.securitiesCash;
                }
                if (result.cashRaw && stockPanelRoot()) {
                    stockPanelRoot().dataset.playerCash = result.cashRaw;
                }
                if (result.securitiesCashRaw && stockPanelRoot()) {
                    stockPanelRoot().dataset.securitiesCash = result.securitiesCashRaw;
                }
                if (context && result.buyLimit != null) {
                    context.dataset.marketBuyLimit = result.buyLimit;
                }
                if (ipoDialog && result.ipoLimit != null) {
                    ipoDialog.dispatchEvent(new CustomEvent("stock-ipo-limit-updated", { detail: result.ipoLimit }));
                }
                updateStockTradeEstimates();
                updateStockExchangeEstimates();
                gameToasts.push(result.notice, { type });
            } catch (error) {
                console.warn("stock exchange failed", error);
                gameToasts.push("교환 처리 실패", { type });
            } finally {
                if (button) {
                    button.disabled = false;
                }
            }
        });
    });
}

setupStockExchangeForms();

function hasBlockingOverlay() {
    return !!document.querySelector(".event-modal-backdrop:not([hidden])")
        || !!document.querySelector("#secretaryModal:not([hidden])")
        || !!document.querySelector("#confirmModal:not([hidden])")
        || !!document.querySelector(".ability-modal-backdrop:not([hidden])")
        || !!document.querySelector(".gift-select-popover:not([hidden])")
        || !!document.querySelector("[data-main-report][open]")
        || !!document.querySelector("[data-shortcut-dialog][open], #imageModal:not([hidden])")
        || !!document.querySelector("[data-stock-account-dialog][open]")
        || !!document.querySelector("[data-stock-news-dialog][open]")
        || !!document.querySelector("[data-stock-dividend-dialog][open]")
        || !!document.querySelector("[data-stock-ipo-dialog][open]")
        || !!document.querySelector("[data-stock-ipo-result-dialog][open]")
        || !!document.querySelector("[data-company-news-dialog][open]")
        || !!document.querySelector("[data-company-report-dialog][open]")
        || !!document.querySelector("[data-company-command-dialog][open]")
        || !!document.querySelector("[data-company-activity-dialog][open]")
        || !!document.querySelector("[data-stock-price-confirm][open]")
        || !!document.querySelector("[data-loan-help-dialog][open]")
        || !!document.querySelector("[data-beginner-guide-dialog][open]")
        || !!document.querySelector("[data-buildings-overview-dialog][open]")
        || !!document.querySelector("[data-local-update-dialog][open]")
        || !!document.querySelector("[data-help-modal-dialog][open]")
        || !!document.querySelector("[data-spotlight-tutorial]:not([hidden])")
        || !!document.querySelector("[data-annual-report-modal]");
}

function setupLocalUpdateNotifier() {
    const pill = document.querySelector("[data-local-update-open]");
    const menuCheckButton = document.querySelector("[data-local-update-check]");
    const dialog = document.querySelector("[data-local-update-dialog]");
    if (!pill || !dialog) {
        return;
    }
    const label = pill.querySelector("[data-local-update-label]");
    const title = dialog.querySelector("[data-update-title]");
    const versions = dialog.querySelector("[data-update-versions]");
    const notesBox = dialog.querySelector(".local-update-notes-box");
    const notes = dialog.querySelector("[data-update-notes]");
    const status = dialog.querySelector("[data-update-status]");
    const link = dialog.querySelector("[data-local-update-link]");
    const applyButton = dialog.querySelector("[data-local-update-apply]");
    const closeButton = dialog.querySelector("[data-local-update-close]");
    let latestUpdate = null;

    function formatPatchNotesHtml(raw) {
        const text = (raw || "").trim();
        if (!text) return "<p>이번 업데이트의 상세 패치노트가 등록되지 않았습니다.</p>";
        const esc = (s) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
        const inlineFmt = (s) => esc(s)
            .replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>")
            .replace(/`([^`]+)`/g, "<code>$1</code>");
        const html = [];
        let inList = false;
        text.split(/\r?\n/).forEach((line) => {
            const trimmed = line.trim();
            if (!trimmed) {
                if (inList) { html.push("</ul>"); inList = false; }
                return;
            }
            if (/^#{1,4}\s+/.test(trimmed)) {
                if (inList) { html.push("</ul>"); inList = false; }
                html.push(`<h4>${inlineFmt(trimmed.replace(/^#{1,4}\s+/, ""))}</h4>`);
            } else if (/^[-*•]\s+/.test(trimmed)) {
                if (!inList) { html.push("<ul>"); inList = true; }
                html.push(`<li>${inlineFmt(trimmed.replace(/^[-*•]\s+/, ""))}</li>`);
            } else {
                if (inList) { html.push("</ul>"); inList = false; }
                html.push(`<p>${inlineFmt(trimmed)}</p>`);
            }
        });
        if (inList) html.push("</ul>");
        return html.join("");
    }

    function renderUpdate(data) {
        latestUpdate = data;
        if (menuCheckButton && data?.currentVersion) {
            menuCheckButton.hidden = false;
            menuCheckButton.textContent = data.available
                ? `업데이트 (${data.latestTag})`
                : `버전 확인 (v${data.currentVersion})`;
        }
        if (!data) {
            if (title) title.textContent = "버전 확인 실패";
            if (versions) versions.textContent = "최신 버전을 확인하지 못했습니다.";
            if (notesBox) notesBox.hidden = true;
            if (applyButton) applyButton.hidden = true;
            return;
        }
        if (data.available) {
            if (label) label.textContent = `${data.latestTag} 업데이트`;
            if (title) title.textContent = data.title || `${data.latestTag} 업데이트`;
            if (versions) versions.textContent = `현재 v${data.currentVersion} → 최신 ${data.latestTag}`;
            if (notes) {
                notes.innerHTML = formatPatchNotesHtml(data.notes);
            }
            if (notesBox) notesBox.hidden = false;
            if (applyButton) {
                applyButton.hidden = !data.supportsAutoUpdate;
                applyButton.disabled = Boolean(data.updating);
                applyButton.textContent = data.updating ? "업데이트 진행 중…" : "지금 업데이트";
            }
            if (status) {
                status.textContent = "현재까지의 진행 상황은 자동 저장되며, 업데이트 후 게임이 자동으로 다시 열립니다.";
            }
            pill.hidden = false;
        } else {
            pill.hidden = true;
            if (title) title.textContent = "최신 버전 사용 중" + (data.latestTag ? ` (${data.latestTag})` : "");
            if (versions) versions.textContent = `현재 v${data.currentVersion} (최신 버전입니다)`;
            if (notes && notesBox) {
                if (data.notes && data.notes.trim()) {
                    notes.innerHTML = formatPatchNotesHtml(data.notes);
                    notesBox.hidden = false;
                } else {
                    notesBox.hidden = true;
                }
            }
            if (applyButton) applyButton.hidden = true;
            if (status) status.textContent = "이미 가장 최신 버전의 건물주이야기를 사용 중입니다.";
        }
    }

    function fetchStatus(force) {
        return fetch(`/local-updates/status${force ? "?force=true" : ""}`, { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((data) => {
                if (data) renderUpdate(data);
                return data;
            })
            .catch(() => null);
    }

    pill.addEventListener("click", () => {
        if (!latestUpdate) return;
        dialog.showModal();
        syncGamePauseState();
    });
    menuCheckButton?.addEventListener("click", () => {
        const parentDetails = menuCheckButton.closest("details");
        if (parentDetails) parentDetails.open = false;
        if (versions) versions.textContent = "최신 버전 확인 중…";
        dialog.showModal();
        syncGamePauseState();
        fetchStatus(true);
    });
    closeButton?.addEventListener("click", () => dialog.close());
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", syncGamePauseState);

    applyButton?.addEventListener("click", async () => {
        if (!latestUpdate || !latestUpdate.supportsAutoUpdate) {
            return;
        }
        applyButton.disabled = true;
        applyButton.textContent = "다운로드 중…";
        if (status) {
            status.textContent = "새 버전을 다운로드하고 있습니다. 잠시 후 게임이 자동으로 재실행됩니다.";
        }
        try {
            const response = await fetch("/local-updates/apply", { method: "POST" });
            const result = await response.json();
            if (result.started) {
                navigating = true;
                if (status) {
                    status.textContent = result.message;
                }
                const restartWatcher = window.setInterval(() => {
                    fetch("/local-updates/status", { cache: "no-store" })
                        .then((res) => { if (!res.ok) throw new Error("down"); })
                        .catch(() => {
                            window.clearInterval(restartWatcher);
                            if (status) {
                                status.textContent = "업데이트가 완료되어 새 창에서 게임이 실행되었습니다. 이 창은 닫으셔도 됩니다.";
                            }
                            if (applyButton) {
                                applyButton.disabled = false;
                                applyButton.textContent = "이 창 닫기";
                                applyButton.onclick = () => window.close();
                            }
                            window.close();
                        });
                }, 1500);
            } else {
                applyButton.disabled = false;
                applyButton.textContent = "지금 업데이트";
                if (status) {
                    status.textContent = result.message || "자동 업데이트를 시작하지 못했습니다.";
                }
            }
        } catch {
            applyButton.disabled = false;
            applyButton.textContent = "지금 업데이트";
            if (status) {
                status.textContent = "업데이트 요청에 실패했습니다. 릴리스 페이지에서 직접 확인해 주세요.";
            }
        }
    });

    fetchStatus(false);
}

function setupCityOpsDock() {
    const dock = document.querySelector("[data-city-ops-dock]");
    if (!dock) {
        return;
    }
    const tabs = dock.querySelectorAll("[data-ops-tab]");
    const panes = dock.querySelectorAll("[data-ops-pane]");
    const STORAGE_KEY = "buildingStory.cityOpsTab";

    function activate(tabName, persist) {
        const valid = Array.from(tabs).some((tab) => tab.dataset.opsTab === tabName) ? tabName : "market";
        tabs.forEach((tab) => {
            const active = tab.dataset.opsTab === valid;
            tab.classList.toggle("active", active);
            tab.setAttribute("aria-selected", String(active));
        });
        panes.forEach((pane) => {
            pane.hidden = pane.dataset.opsPane !== valid;
        });
        if (persist) {
            writeStorage(window.sessionStorage, STORAGE_KEY, valid);
        }
    }

    tabs.forEach((tab) => {
        tab.addEventListener("click", () => activate(tab.dataset.opsTab, true));
    });
    activate(readStorage(window.sessionStorage, STORAGE_KEY) || "market", false);
}

setupCityOpsDock();
setupSeasonAmbientCanvas();
setupCashDeltaFeedback();
setupBackgroundMusic();
if (document.querySelector("[data-annual-report-modal]")) {
    playAnnualFanfareSound();
}
if (document.querySelector(".auction-modal")) {
    playAuctionSound();
}
setupScreenPet();
setupStockEnhancements();
setupLocalUpdateNotifier();
const spotlightTutorial = setupSpotlightTutorial({ syncGamePauseState });
setupHelpModal({
    onStartTutorial: (startIndex) => spotlightTutorial.open(startIndex),
    syncGamePauseState
});

function setupBuildingsOverviewDialog() {
    const dialog = document.querySelector("[data-buildings-overview-dialog]");
    const openButton = document.querySelector("[data-buildings-overview-open]");
    if (!dialog || !openButton) {
        return;
    }
    const currentCity = dialog.dataset.currentCity || "";
    const scopeButtons = dialog.querySelectorAll("[data-overview-scope]");
    const list = dialog.querySelector("[data-overview-list]");
    let rows = [];
    let rowsLoaded = false;
    let rowsPromise = null;
    const emptyMsg = dialog.querySelector("[data-overview-empty]");
    const actionFilter = dialog.querySelector("[data-overview-action-filter]");
    let activeScope = "all";
    let needsActionOnly = false;
    const purchaseEl = dialog.querySelector("[data-summary-purchase]");
    const marketEl = dialog.querySelector("[data-summary-market]");
    const profitEl = dialog.querySelector("[data-summary-profit]");
    const rentEl = dialog.querySelector("[data-summary-rent]");

    function formatKoreanWon(amount) {
        const sign = amount < 0 ? "-" : "";
        const abs = Math.abs(Math.trunc(amount));
        const eok = Math.floor(abs / 100000000);
        const man = Math.floor((abs % 100000000) / 10000);
        if (eok > 0 && man > 0) return `${sign}${eok.toLocaleString("ko-KR")}억 ${man.toLocaleString("ko-KR")}만원`;
        if (eok > 0) return `${sign}${eok.toLocaleString("ko-KR")}억원`;
        if (man > 0) return `${sign}${man.toLocaleString("ko-KR")}만원`;
        return `${sign}${abs.toLocaleString("ko-KR")}원`;
    }

    function initCityTabCounts() {
        if (rows.length === 0) {
            return;
        }
        const counts = new Map();
        rows.forEach((row) => {
            const c = row.dataset.overviewCity || "";
            counts.set(c, (counts.get(c) || 0) + 1);
        });
        scopeButtons.forEach((btn) => {
            const cityName = btn.dataset.overviewCityTab;
            if (!cityName) return;
            const count = counts.get(cityName) || 0;
            btn.hidden = count === 0;
            btn.textContent = `${cityName} (${count})`;
        });
    }

    function applyScope(scope) {
        activeScope = scope;
        scopeButtons.forEach((btn) => {
            const active = btn.dataset.overviewScope === scope;
            btn.classList.toggle("active", active);
            btn.setAttribute("aria-selected", String(active));
        });
        let purchaseSum = 0;
        let marketSum = 0;
        let profitSum = 0;
        let rentSum = 0;
        let visibleCount = 0;
        rows.forEach((row) => {
            const visible = (scope === "all" || row.dataset.overviewCity === scope)
                    && (!needsActionOnly || row.dataset.overviewNeedsAction === "true");
            row.hidden = !visible;
            if (visible) {
                visibleCount += 1;
                purchaseSum += Number(row.dataset.purchase || 0);
                marketSum += Number(row.dataset.market || 0);
                profitSum += Number(row.dataset.profit || 0);
                rentSum += Number(row.dataset.rent || 0);
            }
        });
        if (emptyMsg) {
            emptyMsg.hidden = visibleCount > 0;
            emptyMsg.textContent = needsActionOnly ? "조치가 필요한 건물이 없습니다." : "이 도시에 보유 중인 건물이 없습니다.";
        }
        if (purchaseEl) purchaseEl.textContent = formatKoreanWon(purchaseSum);
        if (marketEl) marketEl.textContent = formatKoreanWon(marketSum);
        if (profitEl) {
            const pct = purchaseSum > 0 ? ((profitSum * 100) / purchaseSum) : 0;
            const prefix = profitSum > 0 ? "+" : "";
            const pctText = profitSum === 0 ? "0.0%" : `${pct > 0 ? "+" : ""}${pct.toFixed(1)}%`;
            profitEl.textContent = `${prefix}${formatKoreanWon(profitSum)} (${pctText})`;
            profitEl.classList.toggle("money-in", profitSum > 0);
            profitEl.classList.toggle("money-out", profitSum < 0);
        }
        if (rentEl) rentEl.textContent = formatKoreanWon(rentSum);
    }

    async function loadOverviewRows() {
        if (rowsLoaded) {
            return;
        }
        if (rowsPromise) {
            return rowsPromise;
        }
        if (list) {
            list.innerHTML = '<p class="buildings-overview-empty">불러오는 중…</p>';
        }
        rowsPromise = fetch("/buildings/overview", { headers: { Accept: "text/html" } })
                .then((response) => {
                    if (!response.ok) {
                        throw new Error(`overview HTTP ${response.status}`);
                    }
                    return response.text();
                })
                .then((html) => {
                    if (list) {
                        list.innerHTML = html;
                    }
                    rows = Array.from(dialog.querySelectorAll(".buildings-overview-row[data-overview-city]"));
                    rowsLoaded = true;
                    initCityTabCounts();
                })
                .catch((error) => {
                    if (list) {
                        list.innerHTML = '<p class="buildings-overview-empty">건물 목록을 불러오지 못했습니다.</p>';
                    }
                    throw error;
                })
                .finally(() => {
                    rowsPromise = null;
                });
        return rowsPromise;
    }

    scopeButtons.forEach((btn) => {
        btn.addEventListener("click", () => applyScope(btn.dataset.overviewScope));
    });
    actionFilter?.addEventListener("click", () => {
        needsActionOnly = !needsActionOnly;
        actionFilter.setAttribute("aria-pressed", String(needsActionOnly));
        applyScope(activeScope);
    });

    openButton.addEventListener("pointerenter", () => loadOverviewRows().catch(() => {}));
    openButton.addEventListener("focus", () => loadOverviewRows().catch(() => {}));
    openButton.addEventListener("click", async () => {
        openButton.disabled = true;
        try {
            await loadOverviewRows();
            const hasCurrentCity = rows.some((row) => row.dataset.overviewCity === currentCity);
            applyScope(hasCurrentCity ? currentCity : "all");
            dialog.showModal();
            syncGamePauseState();
        } catch (error) {
            console.debug("[buildings-overview]", error);
        } finally {
            openButton.disabled = false;
        }
    });
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", syncGamePauseState);
}

setupBuildingsOverviewDialog();

function setupLoanHelpDialog() {
    const dialog = document.querySelector("[data-loan-help-dialog]");
    const openButton = document.querySelector("[data-loan-help-open]");
    if (!dialog || !openButton) {
        return;
    }
    openButton.addEventListener("click", () => {
        dialog.showModal();
        syncGamePauseState();
    });
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", syncGamePauseState);
}

setupLoanHelpDialog();

function setupBeginnerGuide() {
    const dialog = document.querySelector("[data-beginner-guide-dialog]");
    const bar = document.querySelector("[data-beginner-guide-bar]");
    if (!dialog) {
        return;
    }

    const playerId = dialog.dataset.guidePlayer || "default";
    const seenKey = `buildingStory.beginnerGuideSeen.${playerId}`;
    const dismissedKey = `buildingStory.beginnerGuideBarDismissed.${playerId}`;
    const tabs = [...dialog.querySelectorAll("[data-guide-tab]")];
    const panes = [...dialog.querySelectorAll("[data-guide-pane]")];
    const prevButton = dialog.querySelector("[data-guide-prev]");
    const nextButton = dialog.querySelector("[data-guide-next]");
    const closeButton = dialog.querySelector("[data-guide-close]");
    const indicator = dialog.querySelector("[data-guide-indicator]");
    let currentIndex = 0;

    function selectTab(index) {
        currentIndex = Math.max(0, Math.min(tabs.length - 1, index));
        const activeKey = tabs[currentIndex]?.dataset.guideTab;
        tabs.forEach((tab, idx) => {
            tab.setAttribute("aria-selected", String(idx === currentIndex));
        });
        panes.forEach((pane) => {
            pane.hidden = pane.dataset.guidePane !== activeKey;
        });
        if (indicator) {
            indicator.textContent = `${currentIndex + 1} / ${tabs.length}`;
        }
        if (prevButton) {
            prevButton.disabled = currentIndex === 0;
        }
        if (nextButton) {
            nextButton.hidden = currentIndex >= tabs.length - 1;
        }
    }

    function openGuide(tabKey) {
        const requestedIndex = tabs.findIndex((tab) => tab.dataset.guideTab === tabKey);
        selectTab(requestedIndex >= 0 ? requestedIndex : 0);
        if (!dialog.open) {
            dialog.showModal();
            syncGamePauseState();
        }
    }

    tabs.forEach((tab, index) => {
        tab.addEventListener("click", () => selectTab(index));
    });
    prevButton?.addEventListener("click", () => selectTab(currentIndex - 1));
    nextButton?.addEventListener("click", () => selectTab(currentIndex + 1));
    closeButton?.addEventListener("click", () => dialog.close());
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", () => {
        writeStorage(window.localStorage, seenKey, "true");
        syncGamePauseState();
    });

    document.querySelectorAll("[data-beginner-guide-open]").forEach((button) => {
        button.addEventListener("click", () => {
            const parentDetails = button.closest("details");
            if (parentDetails) {
                parentDetails.open = false;
            }
            openGuide(button.dataset.beginnerGuideOpen || "basics");
        });
    });

    window.addEventListener("buildingStory:openBeginnerGuide", (event) => {
        openGuide(event.detail?.topic || "basics");
    });

    if (bar) {
        if (readStorage(window.localStorage, dismissedKey) === "true") {
            bar.hidden = true;
        }
        bar.querySelector("[data-beginner-guide-dismiss]")?.addEventListener("click", () => {
            bar.hidden = true;
            writeStorage(window.localStorage, dismissedKey, "true");
        });
        bar.querySelector("[data-beginner-step-action]")?.addEventListener("click", (event) => {
            const button = event.currentTarget;
            const actionType = button.dataset.actionType;
            const target = button.dataset.actionTarget;
            if (actionType === "guide") {
                openGuide(target || "basics");
                return;
            }
            if (actionType === "scroll" && target) {
                const element = document.querySelector(target);
                if (!element) {
                    return;
                }
                if (element instanceof HTMLDetailsElement) {
                    element.open = true;
                }
                element.scrollIntoView({ behavior: "smooth", block: "start" });
            }
        });
    }

    selectTab(0);
    if (dialog.dataset.autoOpen === "true"
            && readStorage(window.localStorage, seenKey) !== "true"
            && !hasBlockingOverlay()) {
        openGuide("basics");
    }
}

setupBeginnerGuide();

const companyActivityDialog = document.querySelector("[data-company-activity-dialog]");
if (companyActivityDialog) {
    companyActivityDialog.addEventListener("toggle", syncGamePauseState);
    companyActivityDialog.addEventListener("close", syncGamePauseState);
}
const stockPriceConfirmDialog = document.querySelector("[data-stock-price-confirm]");
if (stockPriceConfirmDialog) {
    stockPriceConfirmDialog.addEventListener("toggle", syncGamePauseState);
    stockPriceConfirmDialog.addEventListener("close", syncGamePauseState);
}

function syncGamePauseState() {
    if (document.body.dataset.playerPaused === "true" || hasBlockingOverlay()) {
        document.body.classList.add("game-paused");
    } else {
        document.body.classList.remove("game-paused");
    }
    gameToasts.refresh();
}

setupUiInteractions({ syncGamePauseState });
setupAchievements();
setupNavigationShortcuts({
    isBlocked: hasBlockingOverlay,
    syncGamePauseState,
    onNavigate: () => { navigating = true; }
});

followScheduleLink((target) => {
    if (target !== "notice-loan-interest") return false;
    const loanPanel = document.querySelector('[data-schedule-target="notice-loan-interest"]');
    if (!loanPanel) return false;
    requestAnimationFrame(() => {
        loanPanel.scrollIntoView({ block: "nearest" });
        loanPanel.focus({ preventScroll: true });
        pulseFocusElement(loanPanel);
    });
    return true;
});

const reportButtons = [...document.querySelectorAll("[data-report-url]")];
new Set(reportButtons.map((button) => button.getAttribute("aria-controls"))).forEach((id) => {
    const dialog = document.getElementById(id);
    const slot = dialog.querySelector("[data-report-slot]");
    const date = dialog.querySelector("[data-asset-flow-date]");
    let pending;
    const openReport = async (event) => {
        event.preventDefault();
        const button = event.currentTarget;
        pending?.abort();
        const controller = new AbortController();
        pending = controller;
        const status = document.createElement("p");
        status.className = "asset-flow-status";
        status.setAttribute("role", "status");
        status.textContent = "불러오는 중…";
        if (date) date.hidden = true;
        slot.replaceChildren(status);
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
        try {
            const response = await fetch(button.dataset.reportUrl, { cache: "no-store", signal: controller.signal });
            if (!response.ok) throw new Error();
            const html = new DOMParser().parseFromString(await response.text(), "text/html");
            const content = html.querySelector("[data-report-content]");
            if (!content) throw new Error();
            if (controller.signal.aborted) return;
            if (date) {
                date.textContent = content.dataset.assetFlowPeriod;
                date.hidden = false;
            }
            slot.replaceChildren(content);
            setupSpecialLeaseSignature(content);
            if (id === "building-sale-dialog") {
                const confirmBtn = content.querySelector("[data-sale-confirm-btn]:not(:disabled)");
                confirmBtn?.focus({ preventScroll: true });
            }
        } catch {
            if (!controller.signal.aborted) status.textContent = "불러오지 못했습니다. 닫고 다시 열어 주세요.";
        }
    };
    reportButtons.filter((button) => button.getAttribute("aria-controls") === id)
        .forEach((button) => button.addEventListener("click", openReport));
    if (id === "building-sale-dialog") {
        dialog.addEventListener("keydown", (event) => {
            if (event.key !== "Enter" || event.isComposing || event.repeat) return;
            if (event.target?.closest?.('form[method="dialog"]')) return;
            const confirmBtn = dialog.querySelector("[data-sale-confirm-btn]:not(:disabled)");
            if (!confirmBtn) return;
            event.preventDefault();
            confirmBtn.click();
        });
    }
    dialog.addEventListener("close", () => {
        if (dialog.open) return;
        pending?.abort();
        syncGamePauseState();
        if (document.querySelector("dialog[data-main-report][open]")) return;
        if (deferredDayNavigation !== null) {
            const result = deferredDayNavigation;
            deferredDayNavigation = null;
            if (!navigating) finishDayNavigation(result);
        } else if (window.top !== window) {
            window.top.postMessage({ type: "buildingStory:reportClosed" }, window.location.origin);
        }
    });
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) dialog.close();
    });
});

if (auctionTimer) {
    const timerValue = auctionTimer.querySelector("strong");
    const cancelUrl = auctionTimer.dataset.auctionCancelUrl;
    let remainingSeconds = Number(auctionTimer.dataset.auctionSeconds) || 0;
    let auctionClosing = false;
    const closeAuction = async () => {
        if (auctionClosing || !cancelUrl) {
            return;
        }
        auctionClosing = true;
        try {
            await fetch(cancelUrl, { method: "POST" });
        } finally {
            saveScrollPosition();
            window.location.reload();
        }
    };
    if (remainingSeconds <= 0) {
        closeAuction();
    } else {
        const auctionCountdown = window.setInterval(() => {
            remainingSeconds -= 1;
            if (timerValue) {
                timerValue.textContent = String(Math.max(0, remainingSeconds));
            }
            if (remainingSeconds <= 0) {
                window.clearInterval(auctionCountdown);
                closeAuction();
            }
        }, 1000);
    }
}

function setupCompanyDashboard() {
    /*
     * 가운데 운영 항목을 선택하면 같은 key를 가진 좌측 상세 정보와 우측 비서 정보를 함께 연다.
     * 서버가 렌더링한 데이터를 다시 계산하지 않고 표시 상태만 바꾸므로 페이지 이동이나 날짜 게이지 초기화가 없다.
     */
    const dashboard = document.querySelector("[data-company-dashboard]");
    if (!dashboard) {
        return;
    }

    const operationButtons = [...dashboard.querySelectorAll("[data-company-operation-key]")];
    const executiveCommandButtons = [...dashboard.querySelectorAll("[data-company-executive-command-target]")];
    const workQueueButtons = [...dashboard.querySelectorAll("[data-company-work-target]")];
    const detailViews = [...dashboard.querySelectorAll("[data-company-detail-key]")];
    const secretaryViews = [...dashboard.querySelectorAll("[data-company-secretary-key]")];
    const secretaryDepartment = dashboard.querySelector("[data-company-secretary-department]");
    const secretaryName = dashboard.querySelector("[data-company-secretary-name]");
    const selectedStatus = dashboard.querySelector("[data-company-selected-status]");
    const actionBar = dashboard.querySelector("[data-company-detail-actionbar]");
    const actionLabel = dashboard.querySelector("[data-company-detail-action-label]");
    const actionButton = dashboard.querySelector("[data-company-detail-action]");
    const actionSelect = dashboard.querySelector("[data-company-detail-action-select]");
    let selectedPrimaryActions = [];
    const selectionStorageKey = "company-dashboard-selected-item";
    const detailScrollStorageKey = "company-dashboard-detail-scroll";
    const secretaryScrollStorageKey = "company-dashboard-secretary-scroll";
    const detailSectionStorageKey = "company-dashboard-detail-section";
    const availableKeys = new Set(operationButtons.map((button) => button.dataset.companyOperationKey));
    const detailSectionControllers = new Map();

    function scrollKey(prefix, key) {
        return `${prefix}:${key}`;
    }

    function restorePanelScroll(view, prefix, key) {
        if (!view) {
            return;
        }
        const saved = Number(readStorage(window.sessionStorage, scrollKey(prefix, key))) || 0;
        window.requestAnimationFrame(() => {
            view.scrollTop = saved;
        });
    }

    function setupDetailSections(view) {
        const sections = [...view.querySelectorAll(":scope > [data-company-detail-section]")];
        if (sections.length < 2) {
            return;
        }
        const navigation = document.createElement("nav");
        navigation.className = "company-detail-section-tabs";
        navigation.setAttribute("aria-label", "선택 상세 구역");
        const buttons = sections.map((section, index) => {
            const button = document.createElement("button");
            button.type = "button";
            button.textContent = section.dataset.companyDetailSection;
            button.addEventListener("click", () => selectDetailSection(view, index, true));
            navigation.append(button);
            return button;
        });
        const highlight = view.querySelector(":scope > .company-detail-highlight");
        highlight?.insertAdjacentElement("afterend", navigation);
        detailSectionControllers.set(view, { sections, buttons });
        const savedIndex = Number(readStorage(window.sessionStorage, scrollKey(
            detailSectionStorageKey,
            view.dataset.companyDetailKey
        )));
        selectDetailSection(view, Number.isInteger(savedIndex) ? savedIndex : 0, false);
    }

    function selectDetailSection(view, requestedIndex, focusNavigation) {
        const controller = detailSectionControllers.get(view);
        if (!controller) {
            return;
        }
        const index = Math.min(Math.max(requestedIndex, 0), controller.sections.length - 1);
        controller.sections.forEach((section, sectionIndex) => {
            section.hidden = sectionIndex !== index;
        });
        controller.buttons.forEach((button, buttonIndex) => {
            const selected = buttonIndex === index;
            button.classList.toggle("active", selected);
            button.setAttribute("aria-pressed", String(selected));
        });
        writeStorage(window.sessionStorage, scrollKey(detailSectionStorageKey, view.dataset.companyDetailKey), String(index));
        if (focusNavigation) {
            controller.buttons[index].focus({ preventScroll: true });
        }
    }

    function revealActionSection(action) {
        const view = action.closest("[data-company-detail-key]");
        const section = action.closest("[data-company-detail-section]");
        const controller = detailSectionControllers.get(view);
        if (!section || !controller) {
            return;
        }
        selectDetailSection(view, controller.sections.indexOf(section), false);
    }

    detailViews.forEach(setupDetailSections);

    function selectCompanyItem(key) {
        if (!availableKeys.has(key)) {
            return;
        }
        operationButtons.forEach((button) => {
            const selected = button.dataset.companyOperationKey === key;
            button.classList.toggle("active", selected);
            button.setAttribute("aria-pressed", String(selected));
        });
        detailViews.forEach((view) => view.classList.toggle("active", view.dataset.companyDetailKey === key));
        secretaryViews.forEach((view) => view.classList.toggle("active", view.dataset.companySecretaryKey === key));
        const selectedSecretary = secretaryViews.find((view) => view.dataset.companySecretaryKey === key);
        const selectedDetail = detailViews.find((view) => view.dataset.companyDetailKey === key);
        const selectedOperation = operationButtons.find((button) => button.dataset.companyOperationKey === key);
        if (selectedStatus && selectedOperation) {
            selectedStatus.textContent = selectedOperation.dataset.companyOperationStatus || "상태 확인";
            selectedStatus.classList.remove("good", "warn", "danger", "muted");
            if (selectedOperation.dataset.companyOperationTone) {
                selectedStatus.classList.add(selectedOperation.dataset.companyOperationTone);
            }
        }
        if (selectedSecretary && secretaryDepartment && secretaryName) {
            secretaryDepartment.textContent = selectedSecretary.dataset.companySecretaryDepartment;
            secretaryName.textContent = selectedSecretary.dataset.companySecretaryName;
        }
        dashboard.dataset.selectedCompanyKey = key;
        writeStorage(window.sessionStorage, selectionStorageKey, key);
        restorePanelScroll(selectedDetail, detailScrollStorageKey, key);
        restorePanelScroll(selectedSecretary, secretaryScrollStorageKey, key);
        if (actionBar && actionLabel && actionButton) {
            selectedPrimaryActions = selectedDetail
                ? [...selectedDetail.querySelectorAll('form button[type="submit"]:not(:disabled)')]
                    .filter((button) => !button.classList.contains("secondary"))
                    .filter((button) => !["거절", "계약 종료"].includes(button.textContent.trim()))
                : [];
            actionBar.hidden = selectedPrimaryActions.length === 0;
            dashboard.querySelector(".company-detail-panel")
                ?.classList.toggle("has-actionbar", selectedPrimaryActions.length > 0);
            if (selectedPrimaryActions.length === 1) {
                const label = selectedPrimaryActions[0].textContent.trim();
                actionLabel.textContent = label;
                actionButton.textContent = label;
                if (actionSelect) {
                    actionSelect.hidden = true;
                    actionSelect.replaceChildren();
                }
            } else if (selectedPrimaryActions.length > 1) {
                actionLabel.textContent = `사용 가능한 명령 ${selectedPrimaryActions.length}개 중 선택`;
                actionButton.textContent = "명령으로 이동";
                if (actionSelect) {
                    actionSelect.replaceChildren();
                    selectedPrimaryActions.forEach((button, index) => {
                        const option = document.createElement("option");
                        const sectionLabel = button.closest("[data-company-detail-section]")
                            ?.dataset.companyDetailSection;
                        const itemLabel = button.closest("article")
                            ?.querySelector(":scope > div strong")
                            ?.textContent.trim();
                        option.value = String(index);
                        option.textContent = [sectionLabel, itemLabel, button.textContent.trim()]
                            .filter(Boolean)
                            .join(" · ");
                        actionSelect.append(option);
                    });
                    actionSelect.hidden = false;
                }
            }
        }
    }

    detailViews.forEach((view) => {
        view.addEventListener("scroll", () => {
            writeStorage(window.sessionStorage, scrollKey(detailScrollStorageKey, view.dataset.companyDetailKey), String(view.scrollTop));
        });
    });
    secretaryViews.forEach((view) => {
        view.addEventListener("scroll", () => {
            writeStorage(window.sessionStorage, scrollKey(secretaryScrollStorageKey, view.dataset.companySecretaryKey), String(view.scrollTop));
        });
    });
    operationButtons.forEach((button) => {
        button.addEventListener("click", () => selectCompanyItem(button.dataset.companyOperationKey));
    });
    workQueueButtons.forEach((button) => {
        button.addEventListener("click", () => {
            const targetKey = button.dataset.companyWorkTarget;
            const titleText = button.querySelector("strong")?.textContent || "";
            selectCompanyItem(targetKey);
            const opRow = dashboard.querySelector(`[data-company-operation-key="${targetKey}"]`);
            opRow?.scrollIntoView({ block: "nearest", behavior: "smooth" });
            pulseFocusElement(opRow);

            window.requestAnimationFrame(() => {
                const targetDetail = detailViews.find((view) => view.dataset.companyDetailKey === targetKey);
                if (!targetDetail) return;
                let focusTarget = null;
                if (titleText.includes("배당")) {
                    focusTarget = targetDetail.querySelector(".company-dividend-policy");
                } else if (targetKey === "contracts" || targetKey === "projects") {
                    focusTarget = targetDetail.querySelector(".company-product-project");
                } else if (titleText.includes("장애") || titleText.includes("인시던트")) {
                    focusTarget = targetDetail.querySelector(".company-incident-summary") || targetDetail.querySelector('[data-company-detail-section]');
                } else if (targetKey === "compute") {
                    focusTarget = targetDetail.querySelector('[data-company-detail-section]') || targetDetail;
                }
                if (!focusTarget) {
                    focusTarget = targetDetail.querySelector('form button[type="submit"]:not(:disabled)')?.closest("section, article") || targetDetail;
                }
                if (focusTarget) {
                    revealActionSection(focusTarget);
                    window.requestAnimationFrame(() => {
                        focusTarget.scrollIntoView({ block: "center", behavior: "smooth" });
                        pulseFocusElement(focusTarget);
                    });
                }
            });
        });
    });
    executiveCommandButtons.forEach((button) => {
        button.addEventListener("click", () => {
            const targetKey = button.dataset.companyExecutiveCommandTarget;
            selectCompanyItem(targetKey);
            window.requestAnimationFrame(() => {
                const targetDetail = detailViews.find((view) => view.dataset.companyDetailKey === targetKey);
                const firstCommand = targetDetail?.querySelector('form button[type="submit"]:not(:disabled)');
                if (firstCommand) {
                    revealActionSection(firstCommand);
                    const card = firstCommand.closest("section, article") || firstCommand;
                    window.requestAnimationFrame(() => {
                        card.scrollIntoView({ block: "center", behavior: "smooth" });
                        pulseFocusElement(card);
                        firstCommand.focus({ preventScroll: true });
                    });
                    return;
                }
                targetDetail?.scrollTo({ top: 0, behavior: "smooth" });
                pulseFocusElement(targetDetail);
                targetDetail?.focus({ preventScroll: true });
            });
        });
    });
    actionButton?.addEventListener("click", () => {
        if (selectedPrimaryActions.length === 1) {
            selectedPrimaryActions[0].click();
            return;
        }
        const selectedAction = selectedPrimaryActions[Number(actionSelect?.value) || 0];
        if (selectedAction) {
            revealActionSection(selectedAction);
            const card = selectedAction.closest("section, article") || selectedAction;
            window.requestAnimationFrame(() => {
                selectedAction.scrollIntoView({ block: "center", behavior: "smooth" });
                pulseFocusElement(card);
                selectedAction.focus({ preventScroll: true });
            });
        }
    });
    const tutorialReportButton = dashboard.querySelector("[data-company-open-first-report]");
    tutorialReportButton?.addEventListener("click", () => {
        dashboard.querySelector('[data-company-report-open="1"]')?.click();
    });

    const budgetPolicy = dashboard.querySelector("[data-company-budget-policy]");
    if (budgetPolicy) {
        const developmentSelect = budgetPolicy.querySelector('select[name="developmentPolicy"]');
        const marketingSelect = budgetPolicy.querySelector('select[name="marketingPolicy"]');
        const developmentOutput = budgetPolicy.querySelector("[data-company-development-cost-preview]");
        const marketingOutput = budgetPolicy.querySelector("[data-company-marketing-cost-preview]");
        const standardDevelopmentCost = Number(budgetPolicy.dataset.standardDevelopmentCost) || 0;
        const standardMarketingCost = Number(budgetPolicy.dataset.standardMarketingCost) || 0;

        function formatCompanyBudgetMoney(value) {
            let remaining = Math.max(0, Math.trunc(value));
            const jo = Math.floor(remaining / 1_000_000_000_000);
            remaining %= 1_000_000_000_000;
            const eok = Math.floor(remaining / 100_000_000);
            remaining %= 100_000_000;
            const man = Math.floor(remaining / 10_000);
            const parts = [];
            if (jo > 0) parts.push(`${jo}조`);
            if (eok > 0) parts.push(`${eok}억`);
            if (man > 0 && jo === 0) parts.push(`${man}만`);
            if (parts.length === 0) parts.push(String(remaining));
            return `${parts.join("")}원`;
        }

        function selectedSpendingPercent(select) {
            return Number(select?.selectedOptions[0]?.dataset.spendingPercent) || 0;
        }

        function updateBudgetPreview() {
            if (developmentOutput) {
                developmentOutput.textContent = formatCompanyBudgetMoney(
                    Math.trunc(standardDevelopmentCost * selectedSpendingPercent(developmentSelect) / 100)
                );
            }
            if (marketingOutput) {
                marketingOutput.textContent = formatCompanyBudgetMoney(
                    Math.trunc(standardMarketingCost * selectedSpendingPercent(marketingSelect) / 100)
                );
            }
        }

        developmentSelect?.addEventListener("change", updateBudgetPreview);
        marketingSelect?.addEventListener("change", updateBudgetPreview);
    }
    const storedSelection = readStorage(window.sessionStorage, selectionStorageKey);
    selectCompanyItem(availableKeys.has(storedSelection) ? storedSelection : dashboard.dataset.selectedCompanyKey);
    const hireError = dashboard.querySelector("[data-fresh-hire-error]");
    if (hireError) {
        selectCompanyItem(hireError.closest("[data-company-detail-key]").dataset.companyDetailKey);
        revealActionSection(hireError.closest("[data-company-detail-section]"));
        requestAnimationFrame(() => {
            hireError.scrollIntoView({ block: "nearest" });
            hireError.focus({ preventScroll: true });
        });
    }
    followScheduleLink((target) => {
        const section = dashboard.querySelector(`[data-schedule-target="${CSS.escape(target)}"]`);
        const detail = section?.closest("[data-company-detail-key]");
        if (!detail) return false;
        selectCompanyItem(detail.dataset.companyDetailKey);
        revealActionSection(section);
        window.requestAnimationFrame(() => {
            section.scrollIntoView({ block: "nearest" });
            section.focus({ preventScroll: true });
            if (target === "notice-company-cash") pulseFocusElement(section);
        });
        return true;
    });
}

function setupCompanyPreparation() {
    const preparation = document.querySelector("[data-company-preparation]");
    if (!preparation) {
        return;
    }

    const amountInput = preparation.querySelector("#companyInvestmentAmount");
    const presetButtons = [...preparation.querySelectorAll("[data-company-investment-preset]")];
    const allButton = preparation.querySelector("[data-company-investment-all]");
    const validation = preparation.querySelector("#companyInvestmentValidation");
    const corporateCash = preparation.querySelector("#companyCorporateCashPreview");
    const twelveMonthCash = preparation.querySelector("#companyTwelveMonthCashPreview");
    const runway = preparation.querySelector("#companyRunwayPreview");
    const runwayTone = preparation.querySelector("#companyRunwayTone");
    const personalCash = Number(preparation.dataset.personalCash);
    const minimumInvestment = Number(preparation.dataset.minimumInvestment);
    const trainingCost = Number(preparation.dataset.trainingCost);
    const monthlyFixedCost = Number(preparation.dataset.monthlyFixedCost);

    function formatCompanyMoney(value) {
        const sign = value < 0 ? "-" : "";
        let remaining = Math.abs(Math.trunc(value));
        const jo = Math.floor(remaining / 1_000_000_000_000);
        remaining %= 1_000_000_000_000;
        const eok = Math.floor(remaining / 100_000_000);
        remaining %= 100_000_000;
        const man = Math.floor(remaining / 10_000);
        const parts = [];
        if (jo > 0) parts.push(`${jo}조`);
        if (eok > 0) parts.push(`${eok}억`);
        if (man > 0 && jo === 0) parts.push(`${man}만`);
        if (parts.length === 0) parts.push(`${remaining}`);
        return `${sign}${parts.join("")}원`;
    }

    function renderPreview() {
        const investment = Math.max(0, Math.trunc(Number(amountInput.value) || 0));
        const afterTraining = investment - trainingCost;
        const afterTwelveMonths = afterTraining - monthlyFixedCost * 12;
        const runwayMonths = afterTraining > 0 ? afterTraining / monthlyFixedCost : 0;
        const valid = investment >= minimumInvestment && investment <= personalCash;

        corporateCash.textContent = formatCompanyMoney(afterTraining);
        twelveMonthCash.textContent = formatCompanyMoney(afterTwelveMonths);
        twelveMonthCash.classList.toggle("negative", afterTwelveMonths < 0);
        runway.textContent = `${runwayMonths.toFixed(1)}개월`;
        runwayTone.textContent = runwayMonths < 12 ? "자금 주의" : "12개월 이상";
        runwayTone.classList.toggle("warn", runwayMonths < 12);

        if (investment < minimumInvestment) {
            validation.textContent = "최소 출자금은 1,500억원입니다.";
        } else if (investment > personalCash) {
            validation.textContent = "보유한 개인 현금을 초과할 수 없습니다.";
        } else {
            validation.textContent = "출자 가능한 금액입니다.";
        }
        validation.classList.toggle("valid", valid);
        presetButtons.forEach((button) => button.classList.toggle("active", Number(button.dataset.amount) === investment));
        allButton.classList.toggle("active", investment === personalCash);
    }

    presetButtons.forEach((button) => {
        button.addEventListener("click", () => {
            amountInput.value = button.dataset.amount;
            renderPreview();
        });
    });
    allButton.addEventListener("click", () => {
        amountInput.value = String(personalCash);
        renderPreview();
    });
    amountInput.addEventListener("input", renderPreview);
    renderPreview();
}

function setupCompanyHiring() {
    const hiring = document.querySelector("[data-company-hiring]");
    if (!hiring) return;
    const checkboxes = [...hiring.querySelectorAll('input[name="candidateKeys"]')];
    const submit = hiring.querySelector("[data-company-hiring-submit]");
    const selectedCount = hiring.querySelector("[data-company-selected-count]");
    const signingTotal = hiring.querySelector("[data-company-signing-total]");

    function renderHiring() {
        const selected = checkboxes.filter((checkbox) => checkbox.checked);
        const counts = { AI_DEVELOPMENT: 0, SALES_MARKETING: 0, SERVICE_OPERATIONS: 0 };
        let total = 0;
        selected.forEach((checkbox) => {
            const row = checkbox.closest("[data-department]");
            counts[row.dataset.department] += 1;
            total += Number(row.dataset.signingBonus);
        });
        selectedCount.textContent = String(selected.length);
        Object.entries(counts).forEach(([department, count]) => {
            hiring.querySelector(`[data-company-count="${department}"]`).textContent = String(count);
        });
        signingTotal.textContent = new Intl.NumberFormat("ko-KR").format(total) + "원";
        checkboxes.forEach((checkbox) => {
            checkbox.disabled = !checkbox.checked && selected.length >= 6;
        });
        submit.disabled = !(selected.length === 6 && counts.AI_DEVELOPMENT >= 2
            && counts.SALES_MARKETING >= 1 && counts.SERVICE_OPERATIONS >= 1);
    }
    checkboxes.forEach((checkbox) => checkbox.addEventListener("change", renderHiring));
    renderHiring();
}

function setupCompanyCommandConfirmation() {
    const dialog = document.querySelector("[data-company-command-dialog]");
    if (!dialog) {
        return;
    }
    const importantActions = [
        "/companies/funding",
        "/companies/finance/",
        "/companies/workforce/hire",
        "/companies/workforce/core-hire",
        "/companies/workforce/training",
        "/companies/workforce/retention",
        "/companies/departments",
        "/companies/organization/upgrade",
        "/companies/infrastructure/",
        "/companies/projects/",
        "/companies/contracts/",
        "/companies/incidents/"
    ];
    const confirmedForms = new WeakSet();
    const title = dialog.querySelector("[data-company-command-title]");
    const messageText = dialog.querySelector("[data-company-command-message]");
    const commandName = dialog.querySelector("[data-company-command-name]");
    const periodText = dialog.querySelector("[data-company-command-period]");
    const costText = dialog.querySelector("[data-company-command-cost]");
    const monthlyCostText = dialog.querySelector("[data-company-command-monthly-cost]");
    const departmentsText = dialog.querySelector("[data-company-command-departments]");
    const riskText = dialog.querySelector("[data-company-command-risk]");
    const confirmButton = dialog.querySelector("[data-company-command-confirm]");
    const cancelButtons = dialog.querySelectorAll("[data-company-command-cancel]");
    let pendingForm = null;
    let pendingSubmitter = null;

    const normalizedText = (value) => (value || "").replace(/\s+/g, " ").trim();
    const matchingSummary = (source, pattern, fallback) => {
        const match = source.match(pattern);
        return match ? normalizedText(match[0]) : fallback;
    };
    const commandContext = (form) => {
        const container = form.closest("li, article, section") || form.parentElement;
        return normalizedText(container ? container.textContent : "");
    };
    const renderCommandSummary = (form, submitter, message) => {
        const context = commandContext(form);
        const departmentNames = ["AI개발팀", "영업마케팅팀", "서비스운영팀", "인사조직팀", "전략재무팀"]
            .filter((name) => context.includes(name));
        commandName.textContent = normalizedText(submitter?.textContent) || "기업 명령";
        periodText.textContent = form.dataset.companyPeriod
            || matchingSummary(context, /(?:기간|기한)[^·|]{0,20}\d+개월|\d+개월(?:간| 동안)?/, "별도 표기 없음");
        const budgetDevelopment = form.closest("[data-company-budget-policy]")
            ?.querySelector("[data-company-development-cost-preview]")?.textContent;
        const budgetMarketing = form.closest("[data-company-budget-policy]")
            ?.querySelector("[data-company-marketing-cost-preview]")?.textContent;
        const selectedCloudPlan = form.matches('[action="/companies/infrastructure/cloud-plan"]')
            ? form.querySelector('select[name="plan"] option:checked')?.textContent : "";
        costText.textContent = form.dataset.companyCost
            || matchingSummary(context, /(?:착공금|계약금|수행비용|교육비|보너스|원금|비용)[^·|]{0,30}[0-9,]+(?:(?:조|억|만)[0-9,]*)*원/, "별도 표기 없음");
        monthlyCostText.textContent = form.dataset.companyMonthlyCost
            || (budgetDevelopment && budgetMarketing
                ? `개발비 ${normalizedText(budgetDevelopment)} · 마케팅비 ${normalizedText(budgetMarketing)}`
                : normalizedText(selectedCloudPlan))
            || matchingSummary(context, /(?:월 비용|월 운영비|월 이자|월 이용료|월급|연봉)[^·|]{0,30}[0-9,]+(?:(?:조|억|만)[0-9,]*)*원/, "별도 표기 없음");
        departmentsText.textContent = form.dataset.companyDepartments
            || (departmentNames.length ? departmentNames.join(" · ") : "별도 표기 없음");
        riskText.textContent = form.dataset.companyRisk || message;
    };

    const closeDialog = () => {
        pendingForm = null;
        pendingSubmitter = null;
        dialog.close();
    };

    cancelButtons.forEach((button) => button.addEventListener("click", closeDialog));
    dialog.addEventListener("cancel", (event) => {
        event.preventDefault();
        closeDialog();
    });
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            closeDialog();
        }
    });
    dialog.addEventListener("close", syncGamePauseState);
    confirmButton.addEventListener("click", () => {
        if (!pendingForm) {
            return;
        }
        const form = pendingForm;
        const submitter = pendingSubmitter;
        pendingForm = null;
        pendingSubmitter = null;
        confirmedForms.add(form);
        dialog.close();
        if (typeof form.requestSubmit === "function") {
            if (submitter) {
                form.requestSubmit(submitter);
            } else {
                form.requestSubmit();
            }
        } else {
            form.submit();
        }
    });

    document.querySelectorAll('form[method="post"][action^="/companies"]').forEach((form) => {
        const action = form.getAttribute("action") || "";
        const customMessage = form.dataset.companyConfirm;
        if (!customMessage && !importantActions.some((prefix) => action.startsWith(prefix))) {
            return;
        }
        form.addEventListener("submit", (event) => {
            if (confirmedForms.has(form)) {
                confirmedForms.delete(form);
                const submitButton = event.submitter || form.querySelector('button[type="submit"]');
                if (submitButton) {
                    submitButton.disabled = true;
                }
                return;
            }
            event.preventDefault();
            const message = customMessage
                || "비용, 인력 또는 진행 상태가 즉시 변경됩니다. 이 명령을 실행합니까?";
            pendingForm = form;
            pendingSubmitter = event.submitter || form.querySelector('button[type="submit"]');
            title.textContent = action.startsWith("/companies/incidents/")
                ? "서비스 장애 대응을 확정합니까?"
                : "기업 명령을 실행합니까?";
            messageText.textContent = message;
            renderCommandSummary(form, pendingSubmitter, message);
            dialog.showModal();
            syncGamePauseState();
            confirmButton.focus();
        });
    });
}

setupCompanyDashboard();
setupCompanyPreparation();
setupCompanyHiring();
setupCompanyCommandConfirmation();

const DAY_ADVANCE_KEY = "buildingStory.dayAdvance";

function replaceMarketPanel() {
    const panel = document.querySelector(".market-panel");
    if (!panel) {
        return Promise.resolve();
    }
    return fetch("/market/current", { headers: { Accept: "text/html" } })
            .then((response) => {
                if (!response.ok) {
                    throw new Error(`market HTTP ${response.status}`);
                }
                return response.text();
            })
            .then((html) => {
                const holder = document.createElement("div");
                holder.innerHTML = html;
                const next = holder.querySelector(".market-panel");
                if (!next) {
                    throw new Error("market fragment missing");
                }
                const oldList = panel.querySelector(".market-list");
                const nextList = next.querySelector(".market-list");
                const scroll = oldList ? [oldList.scrollLeft, oldList.scrollTop] : null;
                const panelScroll = [panel.scrollLeft, panel.scrollTop];
                panel.replaceWith(next);
                [next.scrollLeft, next.scrollTop] = panelScroll;
                if (nextList && scroll) [nextList.scrollLeft, nextList.scrollTop] = scroll;
            })
            .catch(() => {
                navigating = true;
                window.location.reload();
            });
}

function updateMarketCountdown(countdown, elapsedDays) {
    if (!countdown) return false;
    document.querySelectorAll("[data-market-countdown]").forEach(node => {
        node.textContent = countdown.dueText;
    });
    const bar = document.querySelector("[data-market-progress-bar]");
    const text = document.querySelector("[data-market-progress-text]");
    if (bar) bar.style.width = `${countdown.progressPercent}%`;
    if (text) text.textContent = `${countdown.progressPercent}%`;
    let expired = false;
    document.querySelectorAll("[data-market-cooldown-until]").forEach(card => {
        const remaining = Number(card.dataset.marketCooldownUntil) - elapsedDays;
        if (remaining <= 0) {
            expired = true;
            return;
        }
        card.querySelectorAll("[data-market-cooldown-text]").forEach(node => {
            node.textContent = `${card.dataset.marketCooldownDate} · D-${remaining}`;
        });
    });
    return expired;
}

async function applySoftTick(result) {
    // 날짜와 시세를 갱신해도 주문 폼은 교체하지 않는다.
    if (result.elapsedDays != null) {
        document.body.dataset.elapsedDays = String(result.elapsedDays);
    }
    const dateText = document.querySelector(".date-card strong");
    if (dateText && result.dateText) {
        dateText.textContent = result.dateText;
    }
    let cashChanged = false;
    const cash = document.querySelector("#cashValue");
    if (cash && result.cash) {
        cash.textContent = result.cash;
        if (result.cashRaw && cash.dataset.cashRaw !== result.cashRaw) {
            cash.dataset.cashRaw = result.cashRaw;
            cashChanged = true;
            refreshGiftPurchases();
        }
    }
    const securitiesCash = document.querySelector("#securitiesCashValue");
    if (securitiesCash && result.securitiesCash) {
        securitiesCash.textContent = result.securitiesCash;
    }
    const stockPanel = stockPanelRoot();
    if (stockPanel && result.cashRaw != null && result.securitiesCashRaw != null) {
        const balancesChanged = stockPanel.dataset.playerCash !== result.cashRaw
            || stockPanel.dataset.securitiesCash !== result.securitiesCashRaw;
        stockPanel.dataset.playerCash = result.cashRaw;
        stockPanel.dataset.securitiesCash = result.securitiesCashRaw;
        const railCash = document.querySelector("#stockRailSecuritiesCash");
        if (railCash) railCash.textContent = result.securitiesCashCompact;
        if (balancesChanged) {
            updateStockTradeEstimates();
            updateStockExchangeEstimates();
        }
    }
    const reputation = document.querySelector("#reputationValue");
    if (reputation && result.reputation) {
        reputation.textContent = result.reputation;
    }
    const title = document.querySelector("[data-title-open]");
    if (title && result.title) {
        title.textContent = result.title;
    }
    const status = result.stockStatus;
    if (status) {
        const statusText = document.querySelector(".stock-update-status small");
        if (statusText) {
            statusText.textContent = `주가 갱신 ${status.nextUpdateDateText} · D-${status.daysUntilNextUpdate}`;
        }
        const statusBar = document.querySelector(".stock-update-status i b");
        if (statusBar) {
            statusBar.style.width = `${status.progressPercent}%`;
        }
    }
    if (result.stockPriceRefresh || result.stockNewsRefresh) {
        try {
            const quotes = await refreshStockPrices(result, () => disposeStockChart?.(), () => navigating);
            if (!quotes) return;
            if (result.stockNewsRefresh) {
                setupStockNewsPanel();
                setupStockIpoDialog();
            }
            disposeStockChart = setupStockChart({ onNewsOpen: syncGamePauseState });
            updateStockTradeEstimates();
            stockPanel.dispatchEvent(new CustomEvent("stock-prices-updated", { bubbles: true, detail: quotes }));
        } catch (error) {
            console.warn("Stock price refresh failed", error);
            if (!navigating) finishDayNavigation(result);
            return;
        }
    }
    const cooldownExpired = updateMarketCountdown(result.marketCountdown, result.elapsedDays);
    if (result.marketRefresh || cooldownExpired || cashChanged) {
        await replaceMarketPanel();
    }
    accumulatedTickMs = 0;
    tickSegmentStartedAt = Date.now();
    persistTickProgress(0);
    gameToasts.refresh();
}

function finishDayNavigation(result) {
    if (stockOrderSubmitting) {
        deferredDayNavigation = result;
        return;
    }
    navigating = true;
    if (result.redirect) {
        window.location.assign(result.redirect);
        return;
    }
    // 날짜 카드만 살짝 넘기는 연출을 위해 틱 리로드임을 표시한다.
    try {
        window.sessionStorage.setItem(DAY_ADVANCE_KEY, "1");
    } catch (error) { console.debug("[ignored]", error); }
    const active = document.activeElement;
    if (active?.matches("[data-stock-search]")) {
        writeStorage(window.sessionStorage, STOCK_SEARCH_FOCUS_KEY, "true");
        writeStorage(window.sessionStorage, `${STOCK_SEARCH_FOCUS_KEY}.cursor`, String(active.selectionStart ?? 0));
    }
    saveScrollPosition();
    if (window.top !== window) {
        window.top.postMessage({
            type: "buildingStory:softReload",
            url: window.location.pathname + window.location.search,
            fromTick: true
        }, window.location.origin);
    } else {
        window.location.reload();
    }
}

async function advanceDay() {
    /*
     * 공통 시간 진행 함수다.
     *
     * 도시 화면과 주식 화면이 같은 함수를 사용해야 날짜가 한 번만 흐른다.
     * 주식 화면이면 view=stocks를 보내 서버가 도시 이벤트 표시만 지연시키고,
     * 날짜/정산/주가 갱신은 그대로 진행한다.
     */
    if (navigating || ticking || stockOrderSubmitting || stockSearchComposing || document.body.classList.contains("game-paused")) {
        return;
    }
    ticking = true;
    try {
        const view = document.body.dataset.viewMode || "city";
        const expectedElapsedDays = Number(document.body.dataset.elapsedDays);
        const response = await fetch(`/tick?view=${view}&expectedElapsedDays=${expectedElapsedDays}`, { method: "POST" });
        if (!response.ok) {
            throw new Error(`tick HTTP ${response.status}`);
        }
        const result = await response.json();
        gameToasts.push(result.notice, { defer: true });
        gameToasts.push(result.secretaryPayrollNotice, { defer: true, type: "staff-salary", customOnly: true });
        if (navigating) return;
        if ((view === "stocks" || view === "city") && result.refresh === false && !result.event && !result.auction) {
            await applySoftTick(result);
            return;
        }
        if (document.querySelector("dialog[data-main-report][open]")) {
            deferredDayNavigation = result;
            return;
        }
        finishDayNavigation(result);
    } catch (error) {
        console.warn("tick failed", error);
        accumulatedTickMs = 0;
        tickSegmentStartedAt = Date.now();
        persistTickProgress(0);
    } finally {
        ticking = false;
    }
}

function setupGameSpeedControls() {
    const buttons = document.querySelectorAll("[data-game-speed]");
    if (buttons.length === 0) {
        return;
    }
    function applySpeed(multiplier, persist) {
        const next = multiplier === 2 ? 2 : 1;
        const prevDuration = tickDurationMs();
        const ratio = prevDuration > 0 ? Math.min(1, currentTickProgressMs() / prevDuration) : 0;
        gameSpeedMultiplier = next;
        accumulatedTickMs = ratio * tickDurationMs();
        tickSegmentStartedAt = Date.now();
        buttons.forEach((btn) => {
            const active = Number(btn.dataset.gameSpeed) === next;
            btn.classList.toggle("active", active);
            btn.setAttribute("aria-pressed", String(active));
        });
        if (persist) {
            writeStorage(window.localStorage, GAME_SPEED_KEY, String(next));
        }
    }
    applySpeed(gameSpeedMultiplier, false);
    buttons.forEach((btn) => {
        btn.addEventListener("click", () => applySpeed(Number(btn.dataset.gameSpeed), true));
    });
}

setupGameSpeedControls();

if (pauseForm) {
    document.addEventListener("keydown", (event) => {
        if (event.code !== "Space" || event.repeat || event.isComposing
                || event.ctrlKey || event.altKey || event.metaKey || event.shiftKey) {
            return;
        }
        if (hasBlockingOverlay() || event.target.closest?.("input, textarea, select, button, a, summary, [contenteditable]")) {
            return;
        }
        event.preventDefault();
        if (typeof pauseForm.requestSubmit === "function") {
            pauseForm.requestSubmit();
        } else {
            pauseForm.submit();
        }
    });
}

function currentTickProgressMs() {
    if (tickWasPaused) {
        return accumulatedTickMs;
    }
    return Math.min(tickDurationMs(), accumulatedTickMs + Date.now() - tickSegmentStartedAt);
}

function persistTickProgress(progressMs = currentTickProgressMs()) {
    writeStorage(window.sessionStorage, GAME_TICK_PROGRESS_KEY, JSON.stringify({
        elapsedDays: Number(document.body.dataset.elapsedDays),
        progressMs: Math.max(0, Math.min(tickDurationMs(), progressMs))
    }));
}

function syncTickPauseState() {
    const paused = document.body.classList.contains("game-paused");
    if (paused === tickWasPaused) {
        return paused;
    }
    if (paused) {
        accumulatedTickMs = currentTickProgressMs();
        persistTickProgress(accumulatedTickMs);
    } else {
        tickSegmentStartedAt = Date.now();
    }
    tickWasPaused = paused;
    return paused;
}

let lastProgressTextUpdateAt = 0;
function updateDayProgressFrame() {
    // requestAnimationFrame으로 막대는 매 프레임, 퍼센트 문구는 100ms마다 갱신한다.
    if (navigating) {
        return;
    }
    if (!dayProgress || !dayProgressText) {
        return;
    }
    if (syncTickPauseState()) {
        if (Date.now() - lastProgressTextUpdateAt >= 100) {
            dayProgressText.textContent = "일시정지";
            lastProgressTextUpdateAt = Date.now();
        }
        return;
    }
    const now = Date.now();
    const elapsed = currentTickProgressMs();
    const duration = tickDurationMs();
    const percent = Math.min(100, (elapsed / duration) * 100);
    dayProgress.style.width = `${percent}%`;
    if (now - lastProgressTextUpdateAt >= 100) {
        const rounded = Math.floor(percent);
        dayProgressText.textContent = `다음 날 ${rounded}%${gameSpeedMultiplier === 2 ? " (2x)" : ""}`;
        lastProgressTextUpdateAt = now;
    }
    if (now - lastTickProgressSaveAt >= 500) {
        persistTickProgress(elapsed);
        lastTickProgressSaveAt = now;
    }
    if (elapsed >= duration) {
        advanceDay();
    }
}

function startDayProgressLoop() {
    const frame = () => {
        updateDayProgressFrame();
        if (!navigating) {
            window.requestAnimationFrame(frame);
        }
    };
    window.requestAnimationFrame(frame);
}

if (document.querySelector(".city-panel") || document.querySelector(".stock-panel") || document.body.classList.contains("view-company")) {
    startDayProgressLoop();
    window.addEventListener("pagehide", () => persistTickProgress());
    setupPatchNotesModal();
}

// 경매 기록 다이얼로그
const auctionHistoryDialog = document.getElementById("auction-history-dialog");
if (auctionHistoryDialog) {
    document.querySelectorAll("[data-auction-history-open]").forEach((button) => {
        button.addEventListener("click", () => auctionHistoryDialog.showModal());
    });
    auctionHistoryDialog.addEventListener("click", (event) => {
        if (event.target === auctionHistoryDialog) {
            auctionHistoryDialog.close();
        }
    });
}
// 날짜 카드만 넘기는 연출. transform을 화면 전체(.app)에 걸면 fixed 패널이 밀리므로 카드 안 숫자만 움직인다.
try {
    if (window.sessionStorage.getItem(DAY_ADVANCE_KEY) === "1") {
        window.sessionStorage.removeItem(DAY_ADVANCE_KEY);
        const dateText = document.querySelector(".date-card strong");
        if (dateText && !window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) {
            dateText.classList.add("is-ticking");
            dateText.addEventListener("animationend", () => dateText.classList.remove("is-ticking"), { once: true });
        }
    }
} catch (error) { console.debug("[ignored]", error); }
// 모든 버튼과 내부 이동 링크에 UI 클릭음. 캡처 단계에서 재생해 다른 핸들러가 전파를 막아도 유지한다.
document.addEventListener("click", (event) => {
    const control = event.target instanceof Element ? event.target.closest("button, a[href]") : null;
    if (!control) {
        return;
    }
    if (control.dataset.noClickSound !== undefined || control.dataset.soundPreview !== undefined) {
        return;
    }
    if (control.tagName === "BUTTON") {
        if (control.disabled || control.classList.contains("locked")) {
            return;
        }
    } else {
        if (control.target === "_blank" || control.hasAttribute("download")) {
            return;
        }
        const url = new URL(control.href, window.location.href);
        const samePage = url.pathname === window.location.pathname && url.search === window.location.search;
        if (url.origin !== window.location.origin || samePage) {
            return;
        }
    }
    playUiClickSound();
}, true);
// 칭호 도감 다이얼로그와 승급 배너
const titleDialog = document.getElementById("title-dialog");
if (titleDialog) {
    document.querySelectorAll("[data-title-open]").forEach((button) => {
        button.addEventListener("click", () => titleDialog.showModal());
    });
    titleDialog.addEventListener("click", (event) => {
        if (event.target === titleDialog) {
            titleDialog.close();
        }
    });
}
const titlePromotion = document.querySelector("[data-title-promotion]");
if (titlePromotion) {
    titlePromotion.hidden = false;
    window.requestAnimationFrame(() => titlePromotion.classList.add("show"));
    window.setTimeout(() => titlePromotion.classList.remove("show"), 2600);
    window.setTimeout(() => { titlePromotion.hidden = true; }, 3100);
}
