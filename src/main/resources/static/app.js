import { detached, stockHost, setupStockButton, startStockWindow, stockLink } from "./stock-window.js?v=1";
import { setupStockChart } from "./stock-chart.js?v=25";
import { initStockInterviewStage } from "./stock-interview.js?v=5";
import { initPhoneRecords } from "./phone-records.js?v=1";
import { markStockNewsRead, syncStockNewsRead } from "./stock-news-read.js";
import { setupStockEnhancements } from "./stock-enhancements.js?v=9";
import { advanceNewsAge, refreshStockPrices } from "./stock-price-refresh.js?v=8";
import { setupUiInteractions } from "./app-ui.js?v=scenes-v4";
import { setupAchievements } from "./achievements.js?v=2";
import { setupGameToasts } from "./game-toasts.js?v=action-feedback-v4";
import { setupNavigationShortcuts } from "./navigation-shortcuts.js?v=premium-v7";
import { setupHelpModal } from "./help-modal.js?v=premium-v34";
import { setupSpotlightTutorial } from "./spotlight-tutorial.js?v=premium-v11";
import { rememberFirstCash, setupSeasonAmbientCanvas, setupCashDeltaFeedback } from "./city-atmosphere.js?v=17";
import { showRentDay } from "./rent-day.js?v=4";
import { showOccupancyChanges } from "./building-lights.js?v=2";
import { showCityLights } from "./city-lights.js?v=2";
import { takePendingTitlePromotion, waitForUnblocked } from "./effect-gate.js?v=1";
import { setupScreenPet } from "./screen-pet.js?v=23";
import { isFrontPage } from "./front-page.js?v=1";
import { captureSurface, isAtBottom, restoreSurface, setupPhoneKeep } from "./phone-keep.js?v=1";
import { setupSpecialLeaseSignature } from "./special-lease.js?v=premium-v5";
import { playAnnualFanfareSound, playAuctionSound, playCashGainSound, playCompanyStampSound, playSfx, playUiClickSound, setSceneAudioDuck, setupBackgroundMusic } from "./game-audio.js?v=14";
import { setupPatchNotesModal } from "./patch-notes-modal.js?v=premium-v19";
import { setupCompanySettlement, handleCompanySettlementTickNotice } from "./company-settlement.js?v=4";
import { setupDelegationReport } from "./company-delegation-fx.js";
import { setupCompanyHqPhoto } from "./company-hq-photo.js";
import { setupCompanyGlossary } from "./company-glossary.js";
import { formatStageMoney } from "./company-stage-core.js";
import { setupCompanyPromotion } from "./company-promotion.js?v=5";
import { setupCompanyTabs, showCompanyTab } from "./company-tabs.js?v=1";
import { setupCompanyOwnership } from "./company-ownership.js?v=1";
import { setupJobWork } from "./job-work.js?v=2";
import { keepFirstProductChoice, setupLaunchScene } from "./company-launch-scene.js?v=1";
import { PHONE_GROUP_STARTERS, PHONE_GROUP_EXTRA, PHONE_DM_EXCHANGES, PHONE_DM_PERSONAL, PHONE_DM_PRECOMPANY } from "./phone-chat-data.js?v=9";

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
// 휴대폰에서 도시 줄이 화면보다 길면 지금 보고 있는 도시까지 밀어 둔다
const activeCityTab = document.querySelector(".workspace-cities .active");
if (activeCityTab) {
    const cityRow = activeCityTab.closest(".workspace-cities");
    cityRow.scrollLeft += Math.max(0, activeCityTab.getBoundingClientRect().right - cityRow.getBoundingClientRect().right);
}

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
const STOCK_PLAYER_ID = document.body?.dataset?.shortcutPlayer || document.body?.dataset?.achievementPlayer || "default";
const WATCHED_STOCKS_KEY = `buildingStory.phoneWatchlist.${STOCK_PLAYER_ID}`;
const LEGACY_WATCHED_STOCKS_KEY = "buildingStory.watchedStocks";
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
        totalCost: Number(row.dataset.totalCostBasis || 0),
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
        const costBasis = item.totalCost || item.average * item.quantity;
        const valuationProfit = item.quantity > 0 ? item.price * item.quantity - costBasis : 0;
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
        const valuationProfit = total((row) => {
            if (row.quantity <= 0) return 0;
            const costBasis = row.totalCost || row.average * row.quantity;
            return row.price * row.quantity - costBasis;
        });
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

/** 게임 화면(/main)으로 옮긴다. /play 안에서는 다음 화면을 뒤에 다 그린 뒤 바꾼다. */
function moveToView(href) {
    const url = new URL(href, window.location.href);
    if (stockLink(url)) return;
    if (window.top === window || url.pathname !== "/main") {
        window.location.assign(url);
        return;
    }
    if (softNavigating) return;
    softNavigating = true;
    navigating = true;
    persistTickProgress(currentTickProgressMs(), true);
    window.top.postMessage({
        type: "buildingStory:softReload",
        url: url.pathname + url.search + url.hash
    }, window.location.origin);
}

// 도시 전환과 게임 화면으로 가는 링크는 어디에 있든 /play 외곽 쉘 내부에서는 무깜빡임 더블 버퍼링으로 전환한다.
if (window.top !== window) {
    window.addEventListener("message", (event) => {
        if (event.source !== window.top || event.origin !== window.location.origin
                || event.data?.type !== "buildingStory:softReloadFailed") return;
        softNavigating = false;
        // Keep the clock paused on the last intact screen until a fresh page opens.
        const pauseButton = pauseForm?.querySelector("button[type='submit']");
        if (pauseButton) pauseButton.disabled = false;
    });
    document.addEventListener("submit", async (event) => {
        const cityForm = event.target;
        if (event.defaultPrevented || cityForm.getAttribute("action") !== "/city") return;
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

    document.addEventListener("click", (event) => {
        const link = event.target.closest?.('a[href^="/main"]');
        if (!link || event.defaultPrevented || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) {
            return;
        }
        // 지금 보는 화면 안의 위치로 가는 링크는 브라우저가 옮긴다.
        if (link.hash && link.pathname === window.location.pathname && link.search === window.location.search) return;
        event.preventDefault();
        moveToView(link.href);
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
    if (form.method === "dialog" || form.hasAttribute("data-stock-exchange-form")
            || form.hasAttribute("data-shortcut-form") || isCompanySoftForm(form)) {
        return;
    }
    // 일반 폼 제출 직전에 5초 자동 리로드(/tick)가 끼어들어 요청이 취소되는 경합을 막는다.
    navigating = true;
    // 요청이 확정될 때까지 뒤에서 불러온 화면이 앞으로 나오지 않게 한다(bgm-host.js commitSwap).
    document.body.dataset.formSubmitting = "";
    // 두 번 클릭으로 같은 요청이 두 번 나가는 것을 막는다. 확인 모달 등이 취소할 수 있으므로
    // 다른 리스너가 모두 끝난 뒤(다음 tick)에 잠근다.
    window.setTimeout(() => {
        if (event.defaultPrevented) {
            delete document.body.dataset.formSubmitting;
            return;
        }
        if (window.top !== window) {
            window.top.postMessage({ type: "buildingStory:formSubmitted" }, window.location.origin);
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

// 기업 명령을 보내면 보던 자리로 돌아오게 한다.
// 확인 창이나 화면 안에서 처리하는 폼은 앞에서 막으므로 실제로 보내는 것만 여기까지 온다.
window.addEventListener("submit", (event) => {
    const path = event.target.getAttribute?.("action") || "";
    if (event.defaultPrevented || !path.startsWith("/companies") || !document.body.classList.contains("view-company")) return;
    saveScrollPosition();
});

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

// 보던 탭을 연 뒤 스크롤을 되돌린다.
setupCompanyTabs();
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

if (document.body.classList.contains("view-city")) setupRecordPanel();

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
    const performanceDialog = document.querySelector("[data-stock-performance-dialog]");
    if (performanceDialog) {
        document.querySelector("[data-stock-performance-open]")?.addEventListener("click", () => {
            performanceDialog.showModal();
            syncGamePauseState();
        });
        performanceDialog.addEventListener("click", (event) => {
            if (event.target === performanceDialog) {
                performanceDialog.close();
            }
        });
        performanceDialog.addEventListener("close", syncGamePauseState);
    }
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
    const watchImport = document.querySelector("[data-stock-watch-import]");
    const emptyMessage = document.querySelector(".stock-empty-message");
    if (!panel || buttons.length === 0) {
        return;
    }

    let currentFilter = readStorage(window.sessionStorage, "buildingStory.stockFilter") || "all";
    const readWatchSet = () => {
        try {
            const parsed = JSON.parse(window.localStorage.getItem(WATCHED_STOCKS_KEY) || "[]");
            return new Set(Array.isArray(parsed) ? parsed.filter((key) => typeof key === "string") : []);
        } catch {
            return new Set();
        }
    };
    const readLegacyWatchList = () => {
        try {
            const parsed = JSON.parse(window.localStorage.getItem(LEGACY_WATCHED_STOCKS_KEY) || "[]");
            return Array.isArray(parsed) ? parsed.filter((key) => typeof key === "string") : [];
        } catch {
            return [];
        }
    };
    let watchedStocks = readWatchSet();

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
        currentFilter = ["owned", "watched", "signal"].includes(filter) ? filter : "all";
        writeStorage(window.sessionStorage, "buildingStory.stockFilter", currentFilter);
        filterButtons.forEach((button) => {
            button.classList.toggle("active", button.dataset.stockFilter === currentFilter);
        });
        const keyword = (searchInput?.value || "").trim().toLocaleLowerCase("ko-KR");
        const selectedIndustry = industrySelect?.value || "all";
        rows.forEach((row) => {
            const owned = Number(row.dataset.ownedQuantity || 0) > 0;
            const watched = watchedStocks.has(row.dataset.stockRow);
            const filterMatches = currentFilter === "all" || (currentFilter === "owned" && owned) || (currentFilter === "watched" && watched)
                || (currentFilter === "signal" && Boolean(row.dataset.stockSignalText));
            const searchMatches = !keyword || (row.dataset.stockName || "").toLocaleLowerCase("ko-KR").includes(keyword);
            const industryMatches = selectedIndustry === "all" || row.dataset.stockIndustry === selectedIndustry;
            row.hidden = !(filterMatches && searchMatches && industryMatches);
        });
        const hasVisibleStock = Array.from(rows).some((row) => !row.hidden);
        if (emptyMessage) {
            emptyMessage.hidden = hasVisibleStock;
            if (!hasVisibleStock) {
                emptyMessage.textContent = currentFilter === "signal" && !keyword && selectedIndustry === "all"
                    ? "최근 10일 새 소식 · 최근 실적 급변 · 결과 대기 중인 종목이 없습니다."
                    : "조건에 맞는 종목 없음";
            }
        }
    }

    buttons.forEach((button) => {
        button.addEventListener("click", () => selectStock(button.dataset.stockKey));
    });
    const FOCUS_STOCK_CHART_KEY = "buildingStory.focusStockChart";
    function showStockDetail() {
        document.querySelector(".stock-detail-head")?.scrollIntoView({ block: "start" });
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
    const syncWatchButtons = () => {
        watchButtons.forEach((button) => {
            const key = button.dataset.stockWatchKey;
            const watched = watchedStocks.has(key);
            button.classList.toggle("active", watched);
            button.textContent = watched ? "★" : "☆";
            button.setAttribute("aria-label", `${button.closest("[data-stock-row]")?.dataset.stockName || "종목"} 관심종목 ${watched ? "해제" : "추가"}`);
        });
        if (watchImport) {
            watchImport.hidden = watchedStocks.size > 0 || readLegacyWatchList().length === 0;
        }
    };
    const refreshWatchedStocks = () => {
        watchedStocks = readWatchSet();
        syncWatchButtons();
        applyFilter(currentFilter);
    };
    watchButtons.forEach((button) => {
        const key = button.dataset.stockWatchKey;
        button.addEventListener("click", () => {
            watchedStocks = readWatchSet();
            if (watchedStocks.has(key)) {
                watchedStocks.delete(key);
            } else {
                watchedStocks.add(key);
            }
            writeStorage(window.localStorage, WATCHED_STOCKS_KEY, JSON.stringify(Array.from(watchedStocks)));
            syncWatchButtons();
            applyFilter(currentFilter);
            document.dispatchEvent(new CustomEvent("stock-watchlist-updated", { detail: { source: "stock" } }));
        });
    });
    watchImport?.addEventListener("click", () => {
        const validKeys = new Set(Array.from(rows).map((row) => row.dataset.stockRow));
        const legacy = readLegacyWatchList().filter((key) => validKeys.has(key));
        if (legacy.length === 0) {
            watchImport.hidden = true;
            return;
        }
        watchedStocks = readWatchSet();
        legacy.forEach((key) => watchedStocks.add(key));
        writeStorage(window.localStorage, WATCHED_STOCKS_KEY, JSON.stringify(Array.from(watchedStocks)));
        syncWatchButtons();
        applyFilter(currentFilter);
        document.dispatchEvent(new CustomEvent("stock-watchlist-updated", { detail: { source: "stock" } }));
    });
    syncWatchButtons();
    document.addEventListener("stock-watchlist-updated", (event) => {
        if (event.detail?.source === "stock") return;
        refreshWatchedStocks();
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
            if (currentFilter === "signal") applyFilter(currentFilter);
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

if (document.body.classList.contains("view-stocks")) setupStockPanel();

let disposeStockChart = setupStockChart({ onNewsOpen: syncGamePauseState });
if (document.body.classList.contains("view-stocks")) {
    initStockInterviewStage({
        onNotice: (message, ok) => {
            if (message) gameToasts.push(message, { type: ok ? "stock-orders" : "warnings" });
        },
        onStateChange: () => {
            if (detached) stockHost()?.changed(window);
        }
    });
}
document.querySelector("[data-stock-detail]")?.addEventListener("click", (event) => {
    if (!event.target.closest("[data-stock-chart-detach]")) return;
    const stockKey = event.currentTarget.dataset.stockDetail;
    const url = new URL("/stocks/chart-window", window.location.origin);
    url.searchParams.set("stockKey", stockKey);
    const popup = window.top.open(url, `stockChart-${detached ? "window-" : ""}${document.body.dataset.shortcutPlayer}`, "popup,width=940,height=670");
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

if (document.body.classList.contains("view-stocks")) setupStockOrderTabs();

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

if (document.body.classList.contains("view-stocks")) setupStockAccountDialog();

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

if (document.body.classList.contains("view-stocks")) setupStockIpoDialog();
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
    dialog.addEventListener("click", (event) => {
        const jump = event.target.closest("[data-stock-jump]");
        if (!jump) return;
        const stockKey = jump.dataset.stockJump;
        if (!stockKey) return;
        if (dialog.open) dialog.close();
        moveToView(`/main?view=stocks&stockKey=${encodeURIComponent(stockKey)}`);
    });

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
            if ((matchingFeedItem ?? item).classList.contains("unread") && item.dataset.stockNewsReadUrl) {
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

if (document.body.classList.contains("view-stocks")) setupStockNewsPanel();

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
                && document.querySelector("[data-company-tutorial-notice]");
            const wasUnread = button.classList.contains("unread");
            if ((wasUnread || completesCompanyTutorial) && button.dataset.companyReadUrl) {
                fetch(button.dataset.companyReadUrl, { method: "POST" })
                    .then((response) => response.json())
                    .then((result) => {
                        if (result.read) {
                            button.classList.remove("unread");
                            button.querySelector(".company-new-mark")?.remove();
                            const unreadCount = document.querySelector(`[data-company-unread-count="${kind}"]`);
                            if (unreadCount && wasUnread) {
                                const currentCount = Number(unreadCount.textContent.replace(/[^0-9]/g, "")) || 0;
                                const nextCount = Math.max(0, currentCount - 1);
                                unreadCount.textContent = `미확인 ${nextCount}`;
                                unreadCount.hidden = nextCount === 0;
                            }
                            if (kind === "report") {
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

if (document.body.classList.contains("view-company")) {
    setupCompanyInformationDialog("news");
    setupCompanyInformationDialog("report");
}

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

if (document.body.classList.contains("view-stocks")) setupStockExchangeTabs();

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

const stockPreviewTimers = new WeakMap();
const stockPreviewSeq = new WeakMap();

function clearStockOrderPreview(form) {
    if (!form) return;
    for (const key of Object.keys(form.dataset)) {
        if (key.startsWith("preview")) {
            delete form.dataset[key];
        }
    }
}

function scheduleStockOrderPreview(context, form, stockKey, side, quantity) {
    const prevTimer = stockPreviewTimers.get(form);
    if (prevTimer) window.clearTimeout(prevTimer);
    const seq = (stockPreviewSeq.get(form) || 0) + 1;
    stockPreviewSeq.set(form, seq);
    const notifyCleared = () => {
        clearStockOrderPreview(form);
        form.dataset.previewValid = "0";
        form.dispatchEvent(new CustomEvent("stock-order-preview-updated", {
            bubbles: true,
            detail: { side, quantity: 0, valid: false }
        }));
    };
    if (!stockKey || !Number.isSafeInteger(quantity) || quantity <= 0) {
        clearStockOrderPreview(form);
        form.dataset.previewValid = "0";
        form.dispatchEvent(new CustomEvent("stock-order-preview-updated", {
            bubbles: true,
            detail: { side, quantity: 0, valid: false }
        }));
        return;
    }
    const timer = window.setTimeout(async () => {
        try {
            const bundle = document.querySelector("[data-desk-previews]");
            const item = bundle && JSON.parse(bundle.textContent)[side];
            let preview;
            if (item?.quantity === quantity) {
                preview = item.preview;
            } else {
                const url = `/stocks/${encodeURIComponent(stockKey)}/order-preview?side=${encodeURIComponent(side)}&quantity=${quantity}`;
                const response = await fetch(url, { headers: { Accept: "application/json" } });
                if (!response.ok || stockPreviewSeq.get(form) !== seq) return;
                preview = await response.json();
            }
            if (stockPreviewSeq.get(form) !== seq) return;
            if (!preview?.valid) {
                notifyCleared();
                return;
            }
            form.dataset.previewQuantity = String(quantity);
            form.dataset.previewValid = "1";
            form.dataset.previewSide = side;
            form.dataset.previewStockKey = stockKey;
            form.dataset.previewAveragePrice = String(preview.averagePrice);
            form.dataset.previewFinalPrice = String(preview.finalPrice);
            form.dataset.previewGrossAmount = String(preview.grossAmount);
            form.dataset.previewFee = String(preview.fee);
            form.dataset.previewNetAmount = String(preview.netAmount);
            form.dataset.previewOwnedQuantity = String(preview.ownedQuantity);
            form.dataset.previewOwnedTotalCostBasis = String(preview.ownedTotalCostBasis);
            form.dataset.previewPostTradeQuantity = String(preview.postTradeQuantity);
            form.dataset.previewPostTradeAveragePrice = String(preview.postTradeAveragePrice);
            form.dataset.previewPostTradeTotalCostBasis = String(preview.postTradeTotalCostBasis);
            form.dataset.previewPostTradeValuationPrice = String(preview.postTradeValuationPrice);
            form.dataset.previewPostTradeValuationProfit = String(preview.postTradeValuationProfit);
            form.dataset.previewSoldCostBasis = String(preview.soldCostBasis);
            form.dataset.previewRealizedProfit = String(preview.realizedProfit);
            form.querySelector("[data-stock-order-gross-output]").textContent = formatStockAmount(preview.grossAmount, "원");
            form.querySelector("[data-stock-order-fee-output]").textContent = formatStockAmount(preview.fee, "원");
            form.querySelector("[data-stock-order-net-output]").textContent = formatStockAmount(preview.netAmount, "원");
            form.dispatchEvent(new CustomEvent("stock-order-preview-updated", { bubbles: true, detail: { side, quantity, ...preview } }));
        } catch (error) {
            if (stockPreviewSeq.get(form) === seq) notifyCleared();
            console.debug("[ignored]", error);
        }
    }, 60);
    stockPreviewTimers.set(form, timer);
}

function updateStockTradeEstimates() {
    // 비율을 현재 주문 가능한 최대 수량으로 환산한다. 서버는 전달된 최종 수량을 다시 검증한다.
    document.querySelectorAll("[data-stock-order-context]").forEach((context) => {
        const stockKey = context.dataset.stockOrderContext || "";
        const price = Number(context.dataset.stockPrice || 0);
        const ownedQuantity = Number(context.dataset.ownedQuantity || 0);
        const marketBuyLimit = Number(context.dataset.marketBuyLimit || 0);
        const marketSellLimit = Number(context.dataset.marketSellLimit || 0);
        const availableBuy = Number(context.dataset.marketBuyAvailable || 0);
        const cashBuyLimit = Number(context.dataset.cashBuyLimit || 0);
        const oneShareBuyPrice = Number(context.dataset.stockOneShareBuyPrice || 0);
        const oneShareCost = oneShareBuyPrice + stockTradeFee(oneShareBuyPrice);
        const cash = playerSecuritiesCashBalance();
        context.querySelectorAll(".stock-order-form").forEach((form) => {
            const isBuy = form.hasAttribute("data-stock-buy-form");
            const side = isBuy ? "buy" : "sell";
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
            const hasMatchingPreview = orderable
                && form.dataset.previewSide === side
                && form.dataset.previewStockKey === stockKey
                && Number(form.dataset.previewQuantity) === quantity;
            const singleBuy = isBuy && quantity === 1 && oneShareBuyPrice > 0;
            const grossAmount = !orderable ? 0
                : hasMatchingPreview ? Number(form.dataset.previewGrossAmount)
                : (singleBuy ? oneShareBuyPrice : price * quantity);
            const fee = !orderable ? 0
                : hasMatchingPreview ? Number(form.dataset.previewFee)
                : stockTradeFee(grossAmount);
            const netAmount = !orderable ? 0
                : hasMatchingPreview ? Number(form.dataset.previewNetAmount)
                : (isBuy ? grossAmount + fee : Math.max(0, grossAmount - fee));
            form.querySelector("[data-stock-order-percent-output]").textContent = byPercent ? `${percent}%` : "직접 입력";
            form.querySelector("[data-stock-order-gross-output]").textContent = orderable ? formatStockAmount(grossAmount, "원") : "—";
            form.querySelector("[data-stock-order-fee-output]").textContent = orderable ? formatStockAmount(fee, "원") : "—";
            form.querySelector("[data-stock-order-net-output]").textContent = orderable ? formatStockAmount(netAmount, "원") : "—";
            if (orderable && stockKey && stockKey !== "player-company") {
                scheduleStockOrderPreview(context, form, stockKey, side, quantity);
            } else {
                scheduleStockOrderPreview(context, form, "", side, 0);
            }
            const needsDeposit = isBuy && maximum === 0 && availableBuy > 0 && cash < oneShareCost;
            const hint = form.querySelector("[data-stock-order-hint]");
            const deposit = form.querySelector("[data-stock-account-open]");
            const ownershipCapped = context.dataset.buyOwnershipCapped === "true";
            let message = "";
            if (needsDeposit) {
                message = `1주 매수에 필요한 예수금: ${formatCashAmount(oneShareCost)} (수수료 포함)`;
            } else if (maximum === 0) {
                // 보유 0주, 20% 한도 도달, 5일 치 소진은 위 stock-limit-guide에 이미 표시되므로 아래 힌트를 중복 출력하지 않는다.
                if (isBuy && availableBuy > 0) {
                    message = "현재 예수금·가격 영향 기준으로 주문할 수 있는 수량이 없습니다.";
                }
            } else if (!orderable) {
                if (isBuy && quantity > availableBuy) {
                    message = ownershipCapped
                        ? `한 회사 주식 20% 한도(남은 ${availableBuy.toLocaleString("ko-KR")}주)를 초과했습니다.`
                        : `이번 5일 치 매수 한도(${availableBuy.toLocaleString("ko-KR")}주)를 초과했습니다.`;
                } else if (isBuy && quantity > cashBuyLimit) {
                    message = `예수금 한도(${cashBuyLimit.toLocaleString("ko-KR")}주, 현재가·수수료 기준)를 초과했습니다. 실제 최대 ${maximum.toLocaleString("ko-KR")}주.`;
                } else if (isBuy) {
                    message = `현재가·수수료 기준 예수금 한도(${cashBuyLimit.toLocaleString("ko-KR")}주) 내이지만 가격 영향으로 실제 최대 ${maximum.toLocaleString("ko-KR")}주입니다.`;
                } else {
                    message = `1~${maximum.toLocaleString("ko-KR")}주까지 주문할 수 있습니다.`;
                }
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
let exchangePending = false;
window.addEventListener("storage", event => {
    if (event.key === WATCHED_STOCKS_KEY) document.dispatchEvent(new CustomEvent("stock-watchlist-updated"));
});
window.addEventListener("submit", event => {
    if (!event.defaultPrevented && new URL(event.target.action).pathname.startsWith("/stocks/")) {
        sessionStorage.setItem("stockAction." + STOCK_PLAYER_ID, "1");
    }
});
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
            // 전표가 체결 내용을 보여 주므로 알림에는 예약 취소처럼 전표에 없는 내용만 남긴다.
            const { keepTradeSlip } = await import("./trade-slip.js?v=2");
            const { keepShareholderPromotion, promotionCaption } = await import("./shareholder-plaques.js?v=1");
            const messages = keepTradeSlip(data.trade) ? data.message.split(" · ").slice(1) : [data.message];
            if (data.promotion && !keepShareholderPromotion(data.promotion)) {
                messages.push(`${data.promotion.company} ${promotionCaption(data.promotion)}`);
            }
            const message = messages.join(" · ");
            gameToasts.push(message, { defer: true, type: "stock-orders", repeat: true });
            stockHost()?.changed(window);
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
        if (stockOrderSubmitting || exchangePending) return;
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

if (document.body.classList.contains("view-stocks")) setupStockEstimateInputs();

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
            const typeMatches = currentType === "all"
                || (currentType === "예약" ? row.dataset.tradeReserved === "true" : row.dataset.tradeType === currentType);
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

if (document.body.classList.contains("view-stocks")) setupStockTradeHistoryFilters();

function setupStockExchangeForms() {
    // 증권계좌 입출금은 fetch로 처리해 페이지 전체를 새로고침하지 않고 잔액과 미리보기만 갱신한다.
    document.querySelectorAll("[data-stock-exchange-form]").forEach((form) => {
        form.addEventListener("submit", async (event) => {
            event.preventDefault();
            const button = form.querySelector("button[type='submit']");
            if (exchangePending || stockOrderSubmitting) return;
            exchangePending = true;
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
                if (result.cashRaw != null) {
                    if (cashValue) cashValue.dataset.cashRaw = result.cashRaw;
                    stockHost()?.changed(window, result);
                }
            } catch (error) {
                console.warn("stock exchange failed", error);
                gameToasts.push("교환 처리 실패", { type });
            } finally {
                exchangePending = false;
                if (button) {
                    button.disabled = false;
                }
            }
        });
    });
}

if (document.body.classList.contains("view-stocks")) setupStockExchangeForms();

/** 다른 창이나 단축키가 끼어들면 안 되는 상태. 직장 업무는 시간이 흐르는 채로 하므로 여기에만 든다. */
function hasBlockingOverlay() {
    return hasPausingOverlay() || !!document.querySelector("[data-job-work-dialog][open]");
}

/** 배경 연출(도시·입주 불빛, 현금 증감, 칭호 배너, 전표)이 뒤에서 지나가면 안 되는 창이 열려 있거나 곧 열리는지 판정한다. */
function isEffectBlocked() {
    return hasBlockingOverlay()
        || document.body.dataset.patchNotesPending === "1"
        || !!document.querySelector("#patch-notes-dialog[open]")
        || !!document.querySelector('dialog[data-auto-open-modal="1"]:not(#specialized-conversion-dialog)');
}

function waitForClearStage() {
    return waitForUnblocked({
        isBlocked: isEffectBlocked,
        isAborted: () => navigating
    });
}

function hasPausingOverlay() {
    return !!document.querySelector(".event-modal-backdrop:not([hidden])")
        || !!document.querySelector("#secretaryModal:not([hidden])")
        || !!document.querySelector("#confirmModal:not([hidden])")
        || !!document.querySelector(".ability-modal-backdrop:not([hidden])")
        || !!document.querySelector("[data-phone-gift-drawer]:not([hidden])")
        || !!document.querySelector('[data-phone-dm-streaming="1"]')
        || !!document.querySelector("[data-city-opening]")
        || !!document.querySelector("[data-stock-opening]")
        || !!document.querySelector("[data-chief-residence-scene]")
        || !!document.querySelector("[data-redevelopment-scene]")
        || !!document.querySelector("[data-founding-story-scene]")
        || !!document.querySelector("[data-resign-scene]")
        || !!document.querySelector("[data-company-listing-scene]")
        || !!document.querySelector("[data-company-award-scene]")
        || !!document.querySelector("[data-main-report][open]")
        || !!document.querySelector("[data-shortcut-dialog][open]")
        || !!document.querySelector("[data-stock-account-dialog][open]")
        || !!document.querySelector("[data-stock-news-dialog][open]")
        || !!document.querySelector("[data-stock-dividend-dialog][open]")
        || !!document.querySelector("[data-stock-performance-dialog][open]")
        || !!document.querySelector("[data-stock-ipo-dialog][open]")
        || !!document.querySelector("#specialized-conversion-dialog[open]")
        || !!document.querySelector("[data-stock-ipo-result-dialog][open]")
        || !!document.querySelector("[data-company-news-dialog][open]")
        || !!document.querySelector("[data-company-report-dialog][open]")
        || !!document.querySelector("[data-company-command-dialog][open]")
        || !!document.querySelector("[data-company-dilemma-modal][open]")
        || !!document.querySelector("[data-company-rival-modal][open]")
        || !!document.querySelector("[data-company-rival-info-dialog][open]")
        || !!document.querySelector("[data-company-agm-modal][open]")
        || !!document.querySelector("[data-company-agm-result-modal][open]")
        || !!document.querySelector("[data-company-desk-modal][open]")
        || !!document.querySelector("[data-company-secretary-dialog][open]")
        || !!document.querySelector("[data-company-interview-modal][open]")
        || !!document.querySelector("[data-company-activity-dialog][open]")
        || !!document.querySelector("[data-company-settlement-dialog][open]")
        || !!document.querySelector("[data-company-promotion-dialog][open]")
        || !!document.querySelector("[data-stock-price-confirm][open]")
        || !!document.querySelector("[data-loan-help-dialog][open]")
        || !!document.querySelector("[data-beginner-guide-dialog][open]")
        || !!document.querySelector("[data-buildings-overview-dialog][open]")
        || !!document.querySelector("[data-local-update-dialog][open]")
        || !!document.querySelector("[data-help-modal-dialog][open]")
        || !!document.querySelector("[data-spotlight-tutorial]:not([hidden])")
        || !!document.querySelector("[data-annual-report-modal]:not([hidden])")
        || !!document.querySelector("[data-building-deal], [data-cp-opening], [data-company-launch-scene], [data-plaque-scene]");
}

/** 배경음악과 현장 소리를 낮추는 전체 화면 연출 장면이 열려 있는지 판정한다. 일반 대화창·직장 업무는 포함하지 않는다. */
function hasFullscreenScene() {
    return !!document.querySelector(
        "[data-building-deal], [data-cp-opening], [data-company-launch-scene], [data-plaque-scene], [data-city-opening], [data-stock-opening], [data-chief-residence-scene], [data-redevelopment-scene], [data-founding-story-scene], [data-resign-scene], [data-company-listing-scene], [data-company-award-scene], [data-company-promotion-dialog][open]"
    );
}

/** 방금 끝난 건물 매매나 사옥 착공, 아직 보지 않은 사옥 완공이 있으면 장면을 보여 준다. 장면이 실제로 나왔으면 true로 끝난다. */
async function playBuildingDeal() {
    const data = document.querySelector("[data-building-deal]");
    if (!data) return false;
    syncGamePauseState();
    if (data.dataset.code) {
        void fetch("/company/hq/openings/read", { method: "POST", body: new URLSearchParams({ code: data.dataset.code }), keepalive: true }).catch(() => {});
    }
    try {
        const { openBuildingDeal } = await import("./deal-scene.js?v=4");
        return await openBuildingDeal(data, { playSfx });
    } catch {
        return false;
    } finally {
        data.remove();
        syncGamePauseState();
    }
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
                const previousVersion = latestUpdate?.currentVersion || "";
                if (status) {
                    status.textContent = "업데이트 적용 중입니다. 재시작이 완료되면 이 창이 자동으로 새로고침됩니다...";
                }
                let sawDown = false;
                let attempts = 0;
                const restartWatcher = window.setInterval(async () => {
                    attempts += 1;
                    try {
                        const res = await fetch("/local-updates/status", { cache: "no-store" });
                        if (!res.ok) throw new Error("down");
                        const data = await res.json();
                        const versionChanged = previousVersion && data?.currentVersion && data.currentVersion !== previousVersion;
                        if (sawDown || versionChanged) {
                            window.clearInterval(restartWatcher);
                            if (status) {
                                status.textContent = "업데이트 완료! 새 버전으로 이동합니다...";
                            }
                            window.location.reload();
                            return;
                        }
                        if (!sawDown && attempts >= 2 && data && data.updating === false) {
                            window.clearInterval(restartWatcher);
                            navigating = false;
                            if (applyButton) {
                                applyButton.disabled = false;
                                applyButton.textContent = "다시 시도";
                            }
                            if (status) {
                                status.textContent = "자동 업데이트에 실패했습니다. 잠시 후 다시 시도하거나 릴리즈 페이지에서 직접 다운로드해 주세요.";
                            }
                            return;
                        }
                    } catch {
                        sawDown = true;
                    }
                    if (attempts >= 60) {
                        window.clearInterval(restartWatcher);
                        if (sawDown) {
                            if (status) {
                                status.textContent = "업데이트가 완료되어 새 창에서 게임이 실행되었습니다. 이 창은 닫으셔도 됩니다.";
                            }
                            if (applyButton) {
                                applyButton.disabled = false;
                                applyButton.textContent = "이 창 닫기";
                                applyButton.onclick = () => window.close();
                            }
                        } else {
                            navigating = false;
                            if (applyButton) {
                                applyButton.disabled = false;
                                applyButton.textContent = "다시 시도";
                            }
                            if (status) {
                                status.textContent = "업데이트 응답 시간이 초과되었습니다. 다시 시도해 주세요.";
                            }
                        }
                    }
                }, 700);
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

if (document.body.classList.contains("view-city")) setupCityOpsDock();
setupSeasonAmbientCanvas();
const buildingDealShown = playBuildingDeal();
void showOccupancyChanges({ ready: buildingDealShown, isBlocked: isEffectBlocked, waitReady: waitForClearStage });
void showCityLights(buildingDealShown, { isBlocked: isEffectBlocked, waitReady: waitForClearStage });
const remodeledSlot = document.querySelector("[data-remodel-look]");
if (remodeledSlot && !hasBlockingOverlay()) {
    void import("./remodel-shine.js?v=1").then(({ showRemodel }) => showRemodel(remodeledSlot, { playSfx })).catch(() => {});
}
if (document.querySelector("[data-luxury-scene]")) {
    const covered = hasBlockingOverlay();
    void import("./luxury-scene.js?v=2").then(({ setupLuxuryScene }) => setupLuxuryScene({ covered })).catch(() => {});
}
rememberFirstCash();
buildingDealShown.then(async (shown) => {
    const clear = await waitForClearStage();
    if (!clear) return;
    const counted = !shown && !isEffectBlocked() && await showRentDay().catch(() => false);
    void setupCashDeltaFeedback({
        quiet: shown,
        counted,
        borrowed: document.getElementById("toast")?.dataset.actionNoticeType === "loan-principal",
        isBlocked: isEffectBlocked,
        waitReady: waitForClearStage
    });
});
if (!detached) setupBackgroundMusic();
syncGamePauseState();
if (document.querySelector("[data-city-opening]")) {
    buildingDealShown.then(() => import("./city-opening.js?v=2")).then(({ showCityOpening }) => showCityOpening({ playSfx, syncGamePauseState })).catch(() => {
        // 연출을 불러오지 못해도 고를 수 있게 멈춘 모습 그대로 연다.
        const dialog = document.querySelector("[data-city-opening]");
        dialog.addEventListener("close", () => dialog.showModal());
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
    });
}
if (document.querySelector("[data-stock-opening]")) {
    buildingDealShown.then(() => import("./stock-opening.js?v=1")).then(({ showStockOpening }) => showStockOpening({ playSfx, syncGamePauseState })).catch(() => {
        const dialog = document.querySelector("[data-stock-opening]");
        dialog.addEventListener("close", () => dialog.showModal());
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
    });
}
if (document.querySelector("[data-chief-residence-scene]")) {
    buildingDealShown.then(() => import("./chief-residence-scene.js?v=1")).then(({ showChiefResidenceScene }) => showChiefResidenceScene({ playSfx, syncGamePauseState })).catch(() => {
        const dialog = document.querySelector("[data-chief-residence-scene]");
        dialog.addEventListener("close", () => dialog.showModal());
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
    });
}
if (document.querySelector("[data-redevelopment-scene]")) {
    buildingDealShown.then(() => import("./redevelopment-scene.js?v=1")).then(({ showRedevelopmentScene }) => showRedevelopmentScene({ playSfx, syncGamePauseState })).catch(() => {
        const dialog = document.querySelector("[data-redevelopment-scene]");
        dialog.addEventListener("close", () => dialog.showModal());
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
    });
}
if (document.querySelector("[data-founding-story-scene]")) {
    buildingDealShown.then(() => import("./founding-story-scene.js?v=3")).then(({ showFoundingStoryScene }) => showFoundingStoryScene({ playSfx, syncGamePauseState })).catch(() => {
        const dialog = document.querySelector("[data-founding-story-scene]");
        dialog.addEventListener("close", () => dialog.showModal());
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
    });
}
if (document.querySelector("[data-resign-scene]")) {
    buildingDealShown.then(() => import("./resign-scene.js?v=1")).then(({ showResignScene }) => showResignScene({ playSfx, syncGamePauseState })).catch(() => {
        const dialog = document.querySelector("[data-resign-scene]");
        dialog.addEventListener("cancel", (event) => event.preventDefault());
        dialog.addEventListener("close", () => dialog.showModal());
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
    });
}
const openAnnualReport = (report, extra = {}) => import("./annual-report-scene.js?v=2")
    .then(({ showAnnualReport }) => showAnnualReport(report, { playSfx, playFanfare: playAnnualFanfareSound, ...extra }))
    .catch(() => report.removeAttribute("data-annual-pending"));
// 승급이 있는 날 가려 둔 결산은 승급 쪽에서 연다. 그쪽이 먼저 열어도 두 번 시작하지 않게 지금 정해 둔다.
const annualReport = document.querySelector("[data-annual-report-modal]:not([hidden])");
buildingDealShown.then(() => {
    if (annualReport) void openAnnualReport(annualReport);
    if (document.querySelector(".auction-modal")) playAuctionSound();
});
if (!detached) setupScreenPet();
setupStockEnhancements();
if (document.body.classList.contains("view-stocks")) {
    // 주주 등급이 올랐으면 명패를 먼저 달고, 이어서 체결 전표와 분기 배당 전표를 순서대로 보여 준다.
    import("./shareholder-plaques.js?v=1")
        .then(({ setupShareholderPlaques, showShareholderPromotion }) => {
            setupShareholderPlaques();
            return showShareholderPromotion({ playSfx, syncGamePauseState });
        })
        .catch(() => {})
        .then(() => import("./trade-slip.js?v=2"))
        .then(({ showTradeSlip }) => showTradeSlip({
            playSfx,
            isBlocked: isEffectBlocked,
            waitReady: waitForClearStage
        }))
        .catch(() => {})
        .then(() => import("./dividend-slip.js?v=2"))
        .then(({ showDividendSlip }) => (detached || !stockHost()?.connected(STOCK_PLAYER_ID)) && showDividendSlip({
            playSfx,
            isBlocked: isEffectBlocked
        }))
        .catch(() => {});
}
if (!detached) setupLocalUpdateNotifier();
const spotlightTutorial = setupSpotlightTutorial({ syncGamePauseState });
const helpModal = setupHelpModal({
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

function scrollToCityPanel(selector) {
    const element = document.querySelector(selector);
    if (!element) {
        return;
    }
    // 다른 탭에 가려진 칸이면 그 탭부터 연다.
    const pane = element.closest("[data-ops-pane]");
    if (pane?.hidden) {
        document.querySelector(`[data-ops-tab="${pane.dataset.opsPane}"]`)?.click();
    }
    if (element instanceof HTMLDetailsElement) {
        element.open = true;
    }
    element.scrollIntoView({ behavior: "smooth", block: "start" });
}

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
                scrollToCityPanel(target);
            }
        });
    }
    document.querySelector("[data-city-scroll]")?.addEventListener("click", (event) => {
        scrollToCityPanel(event.currentTarget.dataset.cityScroll);
    });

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
    if (document.body.dataset.playerPaused === "true" || hasPausingOverlay()) {
        document.body.classList.add("game-paused");
    } else {
        document.body.classList.remove("game-paused");
    }
    if (detached) stockHost()?.current()?.stockDuck?.(hasFullscreenScene());
    else setSceneAudioDuck(hasFullscreenScene() || !!stockHost()?.ducked);
    gameToasts.refresh();
}

setupUiInteractions({ syncGamePauseState });
if (!detached) buildingDealShown.then(() => setupAchievements({ playSfx }));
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
        // 이미 넘어가던 하루가 끝난 뒤의 내용을 보여 준다. 기한이 막 끝난 제안을 열어 두지 않게 한다.
        while (ticking) await new Promise((resolve) => { window.setTimeout(resolve, 50); });
        if (controller.signal.aborted) return;
        try {
            const response = await fetch(button.dataset.reportUrl, { cache: "no-store", signal: controller.signal });
            if (response.status === 404) {
                status.textContent = "이미 끝나 더 볼 수 없는 내용입니다.";
                return;
            }
            if (!response.ok) throw new Error();
            const html = new DOMParser().parseFromString(await response.text(), "text/html");
            const content = html.querySelector("[data-report-content]");
            if (!content) throw new Error();
            if (controller.signal.aborted) return;
            if (date) {
                date.textContent = content.dataset.assetFlowPeriod || "";
                date.hidden = !content.dataset.assetFlowPeriod;
            }
            slot.replaceChildren(content);
            content.querySelectorAll("[data-report-url]").forEach((link) => link.addEventListener("click", openReport));
            content.querySelector("[data-report-focus]")?.focus({ preventScroll: true });
            setupSpecialLeaseSignature(content);
            if (id === "asset-flow-dialog" && content.hasAttribute("data-asset-flow-tabs")) {
                let replayLoading = false;
                const openCompanyFinance = () => {
                    writeStorage(window.sessionStorage, "company-dashboard-tab", "run");
                    writeStorage(window.sessionStorage, "company-dashboard-selected-item", "executive-office");
                    writeStorage(window.sessionStorage, "company-dashboard-detail-section:executive-office", "1");
                    dialog.close();
                    if (detached) {
                        stockHost()?.company();
                        return;
                    }
                    if (document.body.dataset.viewMode === "company") {
                        showCompanyTab("run");
                        document.querySelector('[data-company-operation-key="executive-office"]')?.click();
                        const execView = document.querySelector('[data-company-detail-key="executive-office"]');
                        const financeTab = [...(execView?.querySelectorAll(".company-detail-section-tabs button") || [])]
                            .find((btn) => btn.textContent?.trim() === "자금·손익");
                        financeTab?.click();
                        return;
                    }
                    moveToView("/main?view=company");
                };
                const openReplay = async (year, triggerButton) => {
                    if (replayLoading) return;
                    replayLoading = true;
                    const replayStatus = content.querySelector("[data-af-replay-status]");
                    if (replayStatus) {
                        replayStatus.textContent = "결산을 불러오는 중…";
                        replayStatus.hidden = false;
                    }
                    try {
                        const res = await fetch(`/annual-report/${encodeURIComponent(year)}`, { cache: "no-store" });
                        if (res.status === 404) {
                            if (replayStatus) {
                                replayStatus.textContent = "그해 결산 기록을 찾을 수 없어요.";
                                replayStatus.hidden = false;
                            }
                            return;
                        }
                        if (!res.ok) throw new Error();
                        const parsed = new DOMParser().parseFromString(await res.text(), "text/html");
                        const reviewWin = parsed.querySelector("[data-annual-win]");
                        if (!reviewWin) throw new Error();
                        if (replayStatus) replayStatus.hidden = true;
                        const replayDialog = document.createElement("dialog");
                        replayDialog.className = "annual-replay-dialog";
                        replayDialog.setAttribute("data-annual-report-modal", "");
                        replayDialog.setAttribute("data-annual-pending", "");
                        replayDialog.append(reviewWin);
                        document.body.append(replayDialog);
                        let closed = false;
                        const closeReplay = () => {
                            if (closed) return;
                            closed = true;
                            if (replayDialog.open) replayDialog.close();
                            replayDialog.remove();
                            tabsApi?.selectTab("past");
                            triggerButton?.focus?.({ preventScroll: true });
                        };
                        replayDialog.addEventListener("cancel", (ev) => {
                            ev.preventDefault();
                            closeReplay();
                        });
                        replayDialog.addEventListener("click", (ev) => {
                            if (ev.target === replayDialog) closeReplay();
                        });
                        replayDialog.showModal();
                        void openAnnualReport(replayDialog, { onClose: closeReplay });
                    } catch {
                        if (replayStatus) {
                            replayStatus.textContent = "결산을 불러오지 못했어요. 다시 시도해 주세요.";
                            replayStatus.hidden = false;
                        }
                    } finally {
                        replayLoading = false;
                    }
                };
                let tabsApi = null;
                import("./asset-flow-tabs.js?v=1")
                    .then(({ setupAssetFlowTabs }) => {
                        if (!content.isConnected) return;
                        tabsApi = setupAssetFlowTabs(content, {
                            onOpenCompanyFinance: openCompanyFinance,
                            onOpenReplay: openReplay
                        });
                    })
                    .catch(() => {});
            }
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

if (auctionTimer) buildingDealShown.then(() => {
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
});

function setupCompanyDashboard() {
    /*
     * 조직표에서 항목을 선택하면 같은 key를 가진 오른쪽 상세 정보와 담당 비서를 함께 바꾼다.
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
    const secretaryDialog = dashboard.querySelector("[data-company-secretary-dialog]");
    const secretaryMini = dashboard.querySelector("[data-company-secretary-open]");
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
    const detailMetricsStorageKey = "company-dashboard-detail-metrics";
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

    // 접힌 지표는 앞의 4개와 주의가 필요한 것의 이름과 값만 보인다. 무엇을 접을지는 company-detail-head.css가 정한다.
    function setupDetailMetrics(view) {
        const metrics = view.querySelector(":scope > .company-detail-metrics");
        if (!metrics || metrics.nextElementSibling?.matches(".company-metrics-toggle")) {
            return;
        }
        const toggle = document.createElement("button");
        toggle.type = "button";
        toggle.className = "company-metrics-toggle";
        const apply = (expanded) => {
            metrics.classList.toggle("is-expanded", expanded);
            toggle.setAttribute("aria-expanded", String(expanded));
            toggle.textContent = expanded ? "지표 접기" : "지표 자세히 보기";
        };
        toggle.addEventListener("click", () => {
            const expanded = !metrics.classList.contains("is-expanded");
            writeStorage(window.sessionStorage, scrollKey(detailMetricsStorageKey, view.dataset.companyDetailKey), expanded ? "1" : "0");
            apply(expanded);
        });
        apply(readStorage(window.sessionStorage, scrollKey(detailMetricsStorageKey, view.dataset.companyDetailKey)) === "1");
        metrics.after(toggle);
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
            if (section.dataset.companyDetailBadge === "danger") {
                button.classList.add("is-alert");
            }
            button.addEventListener("click", () => selectDetailSection(view, index, true));
            navigation.append(button);
            return button;
        });
        sections[0].before(navigation);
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
            const targetSection = controller.sections[index];
            if (targetSection) {
                const highlightTarget = targetSection.classList.contains("company-exec-tab-group")
                    ? (targetSection.querySelector(":scope > section") || targetSection)
                    : targetSection;
                window.requestAnimationFrame(() => {
                    if (view.scrollHeight > view.clientHeight) {
                        // 고른 구역이 구역 버튼 바로 아래에서 시작하게 한다.
                        const navigationHeight = controller.buttons[0].parentElement.offsetHeight;
                        view.scrollTo({
                            top: view.scrollTop + targetSection.getBoundingClientRect().top
                                - view.getBoundingClientRect().top - navigationHeight,
                            behavior: "smooth"
                        });
                    } else {
                        highlightTarget.scrollIntoView({ block: "nearest", behavior: "smooth" });
                    }
                    pulseFocusElement(highlightTarget);
                });
            }
        }
    }

    function revealActionSection(action) {
        const view = action.closest("[data-company-detail-key]");
        const section = action.closest("[data-company-detail-section]");
        if (view && !detailSectionControllers.has(view)) {
            setupDetailSections(view);
        }
        const controller = detailSectionControllers.get(view);
        if (!section || !controller) {
            return;
        }
        selectDetailSection(view, controller.sections.indexOf(section), false);
    }

    // 성능 최적화: 숨겨진 10개 상세 뷰의 탭 DOM을 초기 로드 시 전부 생성하지 않고, 선택 시점에 지연 초기화한다.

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
        if (selectedDetail) {
            setupDetailMetrics(selectedDetail);
        }
        if (selectedDetail && !detailSectionControllers.has(selectedDetail)) {
            setupDetailSections(selectedDetail);
        }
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
            const set = (name, text) => { secretaryMini.querySelector(`[data-company-secretary-mini-${name}]`).textContent = text; };
            secretaryMini.querySelector("img").src = selectedSecretary.querySelector("img").src;
            set("name", selectedSecretary.dataset.companySecretaryName);
            const work = dashboard.querySelector(`[data-company-operation-key="${key}"] .company-operation-lead small`);
            set("work", work ? `담당 비서 · 월간 업무 ${work.classList.contains("is-on") ? "맡김" : "직접"}` : "담당 비서");
            set("effect", selectedSecretary.querySelector(".company-secretary-effect strong")?.textContent || "");
            secretaryMini.querySelector("[data-company-secretary-mini-talk]").hidden = !selectedSecretary.querySelector(".company-secretary-talk-choices");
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
                        const itemLabel = button.closest("article, .company-dept-action-card")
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
    secretaryMini?.addEventListener("click", () => {
        secretaryDialog.showModal();
        syncGamePauseState();
    });
    secretaryDialog?.querySelector("[data-company-secretary-close]").addEventListener("click", () => secretaryDialog.close());
    secretaryDialog?.addEventListener("click", (event) => {
        if (event.target === secretaryDialog) secretaryDialog.close();
    });
    secretaryDialog?.addEventListener("close", syncGamePauseState);

    function openCompanyDeskModal(tabKey = "issues") {
        const deskModal = document.querySelector("[data-company-desk-modal]");
        if (!deskModal) return false;
        const resolved = (tabKey === "conflict" || tabKey === "actions") ? tabKey : "issues";
        deskModal.querySelectorAll("[data-company-desk-tab]").forEach((btn) => {
            const active = btn.dataset.companyDeskTab === resolved;
            btn.classList.toggle("active", active);
            btn.setAttribute("aria-selected", active ? "true" : "false");
        });
        deskModal.querySelectorAll("[data-company-desk-pane]").forEach((pane) => {
            pane.hidden = pane.dataset.companyDeskPane !== resolved;
        });
        if (!deskModal.open) {
            deskModal.showModal();
            syncGamePauseState();
        }
        return true;
    }

    const companyDeskModal = document.querySelector("[data-company-desk-modal]");
    if (companyDeskModal) {
        document.querySelectorAll("[data-company-desk-open]").forEach((btn) => {
            btn.addEventListener("click", () => openCompanyDeskModal(btn.dataset.companyDeskOpen || "issues"));
        });
        companyDeskModal.querySelectorAll("[data-company-desk-tab]").forEach((btn) => {
            btn.addEventListener("click", () => openCompanyDeskModal(btn.dataset.companyDeskTab || "issues"));
        });
        companyDeskModal.querySelectorAll("[data-company-desk-close]").forEach((btn) => {
            btn.addEventListener("click", () => companyDeskModal.close());
        });
        companyDeskModal.addEventListener("close", syncGamePauseState);
        companyDeskModal.addEventListener("click", (event) => {
            if (event.target === companyDeskModal) companyDeskModal.close();
        });
    }

    function navigateToCompanyTarget(rawTargetKey, titleText = "") {
        if (!rawTargetKey) return;
        if (rawTargetKey.startsWith("desk:")) {
            const deskTab = rawTargetKey.slice("desk:".length);
            if (openCompanyDeskModal(deskTab)) return;
        }
        if (rawTargetKey === "dilemma") {
            document.querySelector("[data-company-dilemma-open]")?.click();
            return;
        }
        // 구역을 먼저 열고, 그 안에서 부서와 항목을 찾아간다.
        if (rawTargetKey === "work-queue") {
            showCompanyTab("records");
            const queue = dashboard.querySelector(".company-records");
            queue?.scrollIntoView({ block: "nearest", behavior: "smooth" });
            pulseFocusElement(queue);
            return;
        }
        if (["delegate", "growth", "records"].includes(rawTargetKey)) {
            showCompanyTab(rawTargetKey);
            return;
        }
        showCompanyTab("run");
        if (rawTargetKey.startsWith("department:")) {
            const deptType = rawTargetKey.slice("department:".length);
            const launchRow = dashboard.querySelector(`[data-department-launch-key="${deptType}"]`);
            if (launchRow) {
                launchRow.scrollIntoView({ block: "center", behavior: "smooth" });
                pulseFocusElement(launchRow);
                return;
            }
        }
        const [targetKey, subSection, focusHint] = rawTargetKey.split(":");
        if (!availableKeys.has(targetKey)) {
            if (targetKey === "finance") {
                navigateToCompanyTarget("department:STRATEGY_FINANCE", titleText);
            } else if (targetKey === "hr") {
                navigateToCompanyTarget("department:HR_ORGANIZATION", titleText);
            }
            return;
        }
        selectCompanyItem(targetKey);
        const opRow = dashboard.querySelector(`[data-company-operation-key="${targetKey}"]`);
        opRow?.scrollIntoView({ block: "nearest", behavior: "smooth" });
        pulseFocusElement(opRow);

        window.requestAnimationFrame(() => {
            const targetDetail = detailViews.find((view) => view.dataset.companyDetailKey === targetKey);
            if (!targetDetail) return;
            let focusTarget = null;
            if (subSection === "work") {
                const workSection = targetDetail.querySelector(".company-dept-actions");
                if (workSection && focusHint) {
                    const cards = [...workSection.querySelectorAll(".company-dept-action-card")];
                    const matchCard = cards.find((card) => {
                        const k = (card.dataset.companyDeptActionKey || "").toLowerCase();
                        const t = (card.querySelector("strong")?.textContent || "");
                        if (focusHint === "incident-drill") return k.includes("drill") || k.includes("incident") || t.includes("장애 모의훈련");
                        if (focusHint === "tech-debt") return k.includes("debt") || t.includes("기술부채");
                        return k.includes(focusHint.toLowerCase());
                    });
                    focusTarget = matchCard || workSection;
                } else {
                    focusTarget = workSection;
                }
            } else if (subSection === "workforce") {
                focusTarget = targetDetail.querySelector(".company-workforce-control");
            } else if (subSection === "core") {
                focusTarget = targetDetail.querySelector(".company-core-talent");
            } else if (subSection === "org") {
                focusTarget = targetDetail.querySelector(".company-organization-control:not(.company-finance-control)");
            } else if (subSection === "finance") {
                focusTarget = targetDetail.querySelector(".company-finance-control");
            } else if (subSection === "cloud") {
                focusTarget = targetDetail.querySelector("[data-cloud-plan-form]") || targetDetail.querySelector(".company-infrastructure-control");
            } else if (subSection === "compare") {
                focusTarget = targetDetail.querySelector(".company-infra-compare");
                if (focusTarget) focusTarget.open = true;
                else {
                    focusTarget = targetDetail.querySelector(".company-infrastructure-control");
                    gameToasts.push("지금은 비교할 증설 대안이 없어 연산 인프라 현황을 열었습니다", { type: "company-nav" });
                }
            } else if (subSection === "ownership") {
                focusTarget = targetDetail.querySelector(".company-ownership");
            } else if (subSection === "reserve") {
                focusTarget = targetDetail.querySelector(".company-reserve-capacity") || targetDetail.querySelector(".company-infrastructure-control");
            } else if (subSection === "network") {
                focusTarget = targetDetail.querySelector(".company-compute-construction") || targetDetail.querySelector(".company-compute-next");
            } else if (subSection === "market") {
                focusTarget = targetDetail.querySelector(".company-market-detail");
            } else if (subSection === "product") {
                focusTarget = targetDetail.querySelector(".company-product-project:not(.company-budget-policy)");
            } else if (subSection === "incident" || titleText.includes("장애") || titleText.includes("인시던트")) {
                focusTarget = targetDetail.querySelector(".company-incident-summary") || targetDetail.querySelector(".company-incident-control");
            } else if (subSection === "agm" || titleText.includes("주주총회") || titleText.includes("주총")) {
                focusTarget = targetDetail.querySelector(".company-agm-panel");
            } else if (titleText.includes("배당")) {
                focusTarget = targetDetail.querySelector(".company-dividend-policy");
            } else if (targetKey === "contracts" || targetKey === "projects") {
                focusTarget = targetDetail.querySelector(".company-product-project");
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
    }

    workQueueButtons.forEach((button) => {
        button.addEventListener("click", () => {
            const targetKey = button.dataset.companyWorkTarget;
            const titleText = button.querySelector("strong")?.textContent || "";
            navigateToCompanyTarget(targetKey, titleText);
        });
    });

    document.querySelectorAll("[data-company-nav-target]").forEach((button) => {
        button.addEventListener("click", () => {
            if (button.hasAttribute("data-company-close-report")) {
                button.closest("dialog")?.close();
            }
            if (secretaryDialog?.contains(button)) secretaryDialog.close();
            navigateToCompanyTarget(button.dataset.companyNavTarget, button.textContent || "");
        });
    });
    // 휴대폰처럼 화면 밖에서 오는 이동 요청.
    document.addEventListener("company-navigate", (event) => navigateToCompanyTarget(event.detail));
    // 고객사 창의 내용은 나중에 불러오므로 창에서 한꺼번에 받는다.
    document.getElementById("company-client-dialog")?.addEventListener("click", (event) => {
        const button = event.target.closest("[data-company-nav-target]");
        if (!button) return;
        event.currentTarget.close();
        navigateToCompanyTarget(button.dataset.companyNavTarget, button.textContent || "");
    });

    try {
        const pendingNav = window.sessionStorage.getItem("buildingStory.pendingCompanyNavTarget");
        if (pendingNav) {
            window.sessionStorage.removeItem("buildingStory.pendingCompanyNavTarget");
            window.requestAnimationFrame(() => navigateToCompanyTarget(pendingNav, ""));
        }
    } catch {}

    const cloudForm = dashboard.querySelector("[data-cloud-plan-form]");
    const cloudSelect = cloudForm?.querySelector("[data-cloud-plan-select]");
    const cloudPreview = cloudForm?.querySelector("[data-cloud-plan-preview]");
    if (cloudSelect && cloudPreview) {
        const currentOption = [...cloudSelect.options].find((opt) => opt.dataset.planCurrent === "true") || cloudSelect.selectedOptions[0];
        const parseKoreanNum = (text) => {
            if (!text) return null;
            const clean = String(text).replace(/,/g, "").trim();
            let total = 0;
            let matched = false;
            const jo = clean.match(/(\d+)\s*조/);
            const eok = clean.match(/(\d+)\s*억/);
            const man = clean.match(/(\d+)\s*만/);
            if (jo) { total += Number(jo[1]) * 1_000_000_000_000; matched = true; }
            if (eok) { total += Number(eok[1]) * 100_000_000; matched = true; }
            if (man) { total += Number(man[1]) * 10_000; matched = true; }
            if (matched) return total;
            const plain = clean.match(/\d+/);
            return plain ? Number(plain[0]) : null;
        };
        const formatDeltaWon = (delta) => {
            const abs = Math.abs(delta);
            const sign = delta > 0 ? "+" : (delta < 0 ? "-" : "");
            if (abs >= 100_000_000) return `${sign}${(abs / 100_000_000).toLocaleString("ko-KR")}억원`;
            if (abs >= 10_000) return `${sign}${(abs / 10_000).toLocaleString("ko-KR")}만원`;
            return `${sign}${abs.toLocaleString("ko-KR")}원`;
        };
        const bottleneckBox = document.querySelector("[data-cloud-bottleneck-actions]");
        const cloudForm = cloudSelect.closest("form");
        let lastEffectiveDelta = 0;
        let lastIsUpgrade = false;
        const renderCloudPreview = () => {
            const selected = cloudSelect.selectedOptions[0];
            if (!selected) return;
            const same = selected === currentOption;
            const demandText = cloudPreview.dataset.currentDemand || "-";
            const currentCapText = cloudPreview.dataset.currentCloudCapacity || "-";
            const demandNum = parseKoreanNum(demandText);
            const curCloudNum = parseKoreanNum(currentCapText) ?? 0;
            const nextCloudNum = parseKoreanNum(selected.dataset.planCapacity);
            const opsCapNum = parseKoreanNum(cloudPreview.dataset.currentOpsCapacity);
            const ownCapNum = parseKoreanNum(cloudPreview.dataset.currentOwnCapacity) ?? 0;
            const reserveCapNum = parseKoreanNum(cloudPreview.dataset.currentReserveCapacity) ?? 0;
            const curUsableNum = parseKoreanNum(cloudPreview.dataset.currentUsable);

            const nextTotalNum = nextCloudNum != null ? (nextCloudNum + ownCapNum + reserveCapNum) : null;
            const nextUsableNum = (nextTotalNum != null && opsCapNum != null)
                ? Math.min(nextTotalNum, opsCapNum)
                : nextTotalNum;
            const effectiveDelta = (nextUsableNum != null && curUsableNum != null) ? (nextUsableNum - curUsableNum) : 0;
            const opsBottlenecked = nextTotalNum != null && opsCapNum != null && nextTotalNum > opsCapNum;
            lastEffectiveDelta = effectiveDelta;
            lastIsUpgrade = !same && nextCloudNum != null && nextCloudNum > curCloudNum;

            const spareText = (demandNum != null && nextUsableNum != null)
                ? ` · 현재 인력 기준 실효 여유 ${(nextUsableNum - demandNum).toLocaleString("ko-KR")}`
                : "";
            const bottleneckText = opsBottlenecked
                ? ` (운영팀 한도 ${opsCapNum.toLocaleString("ko-KR")} 병목 · 실효 증가 ${effectiveDelta >= 0 ? "+" : ""}${effectiveDelta.toLocaleString("ko-KR")})`
                : (lastIsUpgrade ? ` · 실효 증가 +${effectiveDelta.toLocaleString("ko-KR")}` : "");
            if (bottleneckBox) {
                bottleneckBox.hidden = !opsBottlenecked;
            }
            if (same) {
                cloudPreview.textContent = `현재 요금제 유지 · 명목 클라우드 ${selected.dataset.planCapacity} · 월 ${selected.dataset.planMonthlyCost}${spareText}${bottleneckText}`;
            } else {
                const curCost = parseKoreanNum(currentOption?.dataset.planMonthlyCost);
                const nextCost = parseKoreanNum(selected.dataset.planMonthlyCost);
                const profitDeltaText = (curCost != null && nextCost != null)
                    ? ` · 월 영업손익 영향 ${formatDeltaWon(curCost - nextCost)}`
                    : "";
                cloudPreview.textContent = `변경 후 예상: 명목 클라우드 ${currentCapText} → ${selected.dataset.planCapacity} · 월 비용 ${currentOption?.dataset.planMonthlyCost || "-"} → ${selected.dataset.planMonthlyCost}${profitDeltaText}${spareText}${bottleneckText}`;
            }
        };
        cloudSelect.addEventListener("change", renderCloudPreview);
        if (cloudForm) {
            cloudForm.addEventListener("submit", (event) => {
                if (cloudForm.dataset.companyExpansionConfirmed === "1") {
                    delete cloudForm.dataset.companyExpansionConfirmed;
                    return;
                }
                if (lastIsUpgrade && lastEffectiveDelta <= 0) {
                    const ok = window.confirm("현재 서비스운영팀 처리한도가 병목이라 이 클라우드 증설의 즉시 실효 증가량은 0입니다.\n운영팀 증원·자동화 없이 요금제 변경을 예약하시겠습니까?");
                    if (!ok) {
                        event.preventDefault();
                        event.stopImmediatePropagation();
                    }
                }
            });
        }
        document.querySelectorAll('form[action="/companies/infrastructure/reserve-capacity"][data-zero-effective="1"]').forEach((form) => {
            form.addEventListener("submit", (event) => {
                if (form.dataset.companyExpansionConfirmed === "1") {
                    delete form.dataset.companyExpansionConfirmed;
                    return;
                }
                const ok = window.confirm("현재 서비스운영팀 처리한도가 병목이라 예비용량 구매의 즉시 실효 증가량은 0입니다.\n그래도 구매하시겠습니까?");
                if (!ok) {
                    event.preventDefault();
                    event.stopImmediatePropagation();
                }
            });
        });
        renderCloudPreview();
    }
    executiveCommandButtons.forEach((button) => {
        button.addEventListener("click", () => {
            const targetKey = button.dataset.companyExecutiveCommandTarget;
            navigateToCompanyTarget(targetKey, button.textContent || "");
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
        dashboard.querySelector("[data-company-report-open]")?.click();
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
            hireError.scrollIntoView({ block: "center" });
            hireError.focus({ preventScroll: true });
        });
    }
    followScheduleLink((target) => {
        const section = dashboard.querySelector(`[data-schedule-target="${CSS.escape(target)}"]`);
        const detail = section?.closest("[data-company-detail-key]");
        if (!detail) return false;
        showCompanyTab("run");
        selectCompanyItem(detail.dataset.companyDetailKey);
        revealActionSection(section);
        window.requestAnimationFrame(() => {
            section.scrollIntoView({ block: "center" });
            section.focus({ preventScroll: true });
            pulseFocusElement(section);
        });
        return true;
    });
    dashboard.querySelectorAll(".cg-jump").forEach((link) => link.addEventListener("click", (event) => {
        event.preventDefault();
        const flow = document.getElementById("companyUserFlow");
        flow.scrollIntoView({ block: "center", behavior: "smooth" });
        pulseFocusElement(flow);
    }));
}

const COMPANY_PREP_DRAFT_KEY = "buildingStory.companyPrepDraft";
const COMPANY_HIRING_DRAFT_KEY = "buildingStory.companyHiringDraft";

function setupCompanyPreparation() {
    const preparation = document.querySelector("[data-company-preparation]");
    if (!preparation) {
        return;
    }

    const form = preparation.querySelector("form[action='/companies']");
    const companyNameInput = preparation.querySelector('input[name="companyName"]');
    const serviceNameInput = preparation.querySelector('input[name="serviceName"]');
    const amountInput = preparation.querySelector("#companyInvestmentAmount");
    const presetButtons = [...preparation.querySelectorAll("[data-company-investment-preset]")];
    const allButton = preparation.querySelector("[data-company-investment-all]");
    const validation = preparation.querySelector("#companyInvestmentValidation");
    const transferPreview = preparation.querySelector("#companyTransferPreview");
    const personalRemainingPreview = preparation.querySelector("#companyPersonalRemainingPreview");
    const corporateCash = preparation.querySelector("#companyCorporateCashPreview");
    const twelveMonthCash = preparation.querySelector("#companyTwelveMonthCashPreview");
    const runway = preparation.querySelector("#companyRunwayPreview");
    const runwayTone = preparation.querySelector("#companyRunwayTone");
    const readPersonalCash = () => Number(preparation.dataset.personalCash);
    const minimumInvestment = Number(preparation.dataset.minimumInvestment);
    const trainingCost = Number(preparation.dataset.trainingCost);
    const monthlyFixedCost = Number(preparation.dataset.monthlyFixedCost);
    const developmentMonthlyCost = Number(preparation.dataset.developmentMonthlyCost);
    const developmentMonths = Number(preparation.dataset.developmentMonths);

    function saveDraft() {
        try {
            window.sessionStorage.setItem(COMPANY_PREP_DRAFT_KEY, JSON.stringify({
                companyName: companyNameInput?.value ?? "",
                serviceName: serviceNameInput?.value ?? "",
                investment: amountInput?.value ?? ""
            }));
        } catch {}
    }

    try {
        const raw = window.sessionStorage.getItem(COMPANY_PREP_DRAFT_KEY);
        if (raw) {
            const draft = JSON.parse(raw);
            if (companyNameInput && typeof draft.companyName === "string") companyNameInput.value = draft.companyName;
            if (serviceNameInput && typeof draft.serviceName === "string") serviceNameInput.value = draft.serviceName;
            if (amountInput && typeof draft.investment === "string" && draft.investment !== "") amountInput.value = draft.investment;
        }
    } catch {}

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
        const personalCash = readPersonalCash();
        const maxSteppedCash = Math.floor(personalCash / 100_000_000) * 100_000_000;
        const investment = Math.max(0, Math.trunc(Number(amountInput.value) || 0));
        const remainingPersonal = Math.max(0, personalCash - investment);
        const afterTraining = investment - trainingCost;
        const afterDevelopment = afterTraining - developmentMonthlyCost * developmentMonths;
        const afterTwelveMonths = afterDevelopment - monthlyFixedCost * (12 - developmentMonths);
        const runwayMonths = afterDevelopment >= 0
            ? developmentMonths + afterDevelopment / monthlyFixedCost
            : Math.max(0, afterTraining / developmentMonthlyCost);
        const valid = investment >= minimumInvestment && investment <= personalCash && (investment % 100_000_000 === 0);

        if (transferPreview) transferPreview.textContent = formatCompanyMoney(investment);
        if (personalRemainingPreview) personalRemainingPreview.textContent = `${remainingPersonal.toLocaleString("ko-KR")}원`;
        corporateCash.textContent = formatCompanyMoney(afterTraining);
        twelveMonthCash.textContent = formatCompanyMoney(afterTwelveMonths);
        twelveMonthCash.classList.toggle("negative", afterTwelveMonths < 0);
        runway.textContent = `${runwayMonths.toFixed(1)}개월`;
        runwayTone.textContent = runwayMonths < 12 ? "자금 주의" : "12개월 이상";
        runwayTone.classList.toggle("warn", runwayMonths < 12);

        if (investment < minimumInvestment) {
            validation.textContent = `최소 출자금은 ${formatCompanyMoney(minimumInvestment)}입니다.`;
        } else if (investment > personalCash) {
            validation.textContent = "보유한 개인 현금을 초과할 수 없습니다.";
        } else if (investment % 100_000_000 !== 0) {
            validation.textContent = "출자금은 1억원 단위로 입력해 주세요.";
        } else {
            validation.textContent = `출자 가능한 금액입니다 · 출자 후 개인 잔액 ${formatCompanyMoney(remainingPersonal)}`;
        }
        validation.classList.toggle("valid", valid);
        presetButtons.forEach((button) => button.classList.toggle("active", Number(button.dataset.amount) === investment));
        allButton.classList.toggle("active", maxSteppedCash > 0 && investment === maxSteppedCash);
    }

    presetButtons.forEach((button) => {
        button.addEventListener("click", () => {
            amountInput.value = button.dataset.amount;
            saveDraft();
            renderPreview();
        });
    });
    allButton.addEventListener("click", () => {
        const personalCash = readPersonalCash();
        const maxSteppedCash = Math.floor(personalCash / 100_000_000) * 100_000_000;
        amountInput.value = String(maxSteppedCash >= minimumInvestment ? maxSteppedCash : personalCash);
        saveDraft();
        renderPreview();
    });
    companyNameInput?.addEventListener("input", saveDraft);
    serviceNameInput?.addEventListener("input", saveDraft);
    amountInput.addEventListener("input", () => {
        saveDraft();
        renderPreview();
    });
    form?.addEventListener("submit", () => {
        try { window.sessionStorage.removeItem(COMPANY_PREP_DRAFT_KEY); } catch {}
    });
    renderPreview();
}

function setupCompanyHiring() {
    const hiring = document.querySelector("[data-company-hiring]");
    if (!hiring) return;
    const form = hiring.querySelector("form[action='/companies/tutorial/team']");
    const checkboxes = [...hiring.querySelectorAll('input[name="candidateKeys"]')];
    const submit = hiring.querySelector("[data-company-hiring-submit]");
    const selectedCount = hiring.querySelector("[data-company-selected-count]");
    const signingTotal = hiring.querySelector("[data-company-signing-total]");
    const monthlySalaryTotal = hiring.querySelector("[data-company-monthly-salary-total]");
    const hiringGuidance = hiring.querySelector("[data-company-hiring-guidance]");

    function saveDraft() {
        try {
            const keys = checkboxes.filter((checkbox) => checkbox.checked).map((checkbox) => checkbox.value);
            window.sessionStorage.setItem(COMPANY_HIRING_DRAFT_KEY, JSON.stringify(keys));
        } catch {}
    }

    try {
        const raw = window.sessionStorage.getItem(COMPANY_HIRING_DRAFT_KEY);
        if (raw) {
            const savedKeys = new Set(JSON.parse(raw));
            checkboxes.forEach((checkbox) => {
                checkbox.checked = savedKeys.has(checkbox.value);
            });
        }
    } catch {}

    function renderHiring() {
        const selected = checkboxes.filter((checkbox) => checkbox.checked);
        const counts = { AI_DEVELOPMENT: 0, SALES_MARKETING: 0, SERVICE_OPERATIONS: 0 };
        let total = 0;
        let annualSalarySum = 0;
        selected.forEach((checkbox) => {
            const row = checkbox.closest("[data-department]");
            counts[row.dataset.department] += 1;
            total += Number(row.dataset.signingBonus || 0);
            annualSalarySum += Number(row.dataset.annualSalary || 0);
        });
        selectedCount.textContent = String(selected.length);
        Object.entries(counts).forEach(([department, count]) => {
            hiring.querySelector(`[data-company-count="${department}"]`).textContent = String(count);
        });
        signingTotal.textContent = new Intl.NumberFormat("ko-KR").format(total) + "원";
        if (monthlySalaryTotal) {
            monthlySalaryTotal.textContent = new Intl.NumberFormat("ko-KR").format(Math.round(annualSalarySum / 12)) + "원";
        }
        checkboxes.forEach((checkbox) => {
            checkbox.disabled = !checkbox.checked && selected.length >= 6;
        });
        const needDev = Math.max(0, 2 - counts.AI_DEVELOPMENT);
        const needSales = Math.max(0, 1 - counts.SALES_MARKETING);
        const needOps = Math.max(0, 1 - counts.SERVICE_OPERATIONS);
        const ready = selected.length === 6 && needDev === 0 && needSales === 0 && needOps === 0;
        submit.disabled = !ready;
        if (hiringGuidance) {
            hiringGuidance.classList.toggle("ready", ready);
            if (ready) {
                hiringGuidance.textContent = "창업팀 구성 조건을 충족했습니다. 확정할 수 있습니다.";
            } else {
                const missing = [];
                if (needDev > 0) missing.push(`개발 ${needDev}명`);
                if (needSales > 0) missing.push(`영업 ${needSales}명`);
                if (needOps > 0) missing.push(`운영 ${needOps}명`);
                const missingCount = needDev + needSales + needOps;
                const freeSlots = 6 - selected.length;
                if (missingCount > freeSlots) {
                    const releaseCount = missingCount - freeSlots;
                    const excess = [];
                    if (counts.AI_DEVELOPMENT > 2) excess.push(`개발`);
                    if (counts.SALES_MARKETING > 1) excess.push(`영업`);
                    if (counts.SERVICE_OPERATIONS > 1) excess.push(`운영`);
                    hiringGuidance.textContent = `${excess.join("·") || "초과 부서"} ${releaseCount}명 해제 후 ${missing.join(" · ")} 필요`;
                } else if (missing.length > 0) {
                    hiringGuidance.textContent = `추가 선택 필요: ${missing.join(" · ")} (총 6명 구성)`;
                } else {
                    hiringGuidance.textContent = `자유 포지션 ${freeSlots}명 추가 선택 가능 (총 6명 구성)`;
                }
            }
        }
    }
    checkboxes.forEach((checkbox) => checkbox.addEventListener("change", () => {
        saveDraft();
        renderHiring();
    }));
    form?.addEventListener("submit", () => {
        try { window.sessionStorage.removeItem(COMPANY_HIRING_DRAFT_KEY); } catch {}
    });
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
    const slotsText = dialog.querySelector("[data-company-command-slots]");
    const riskText = dialog.querySelector("[data-company-command-risk]");
    const confirmButton = dialog.querySelector("[data-company-command-confirm]");
    const cancelButtons = dialog.querySelectorAll("[data-company-command-cancel]");
    let pendingForm = null;
    let pendingSubmitter = null;

    const normalizedText = (value) => (value || "").replace(/\s+/g, " ").trim();
    const renderCommandSummary = (form, submitter, message) => {
        const pick = (key) => submitter?.dataset?.[key] || form.dataset?.[key] || "";
        commandName.textContent = normalizedText(submitter?.textContent) || "기업 명령";
        periodText.textContent = pick("companyPeriod") || "즉시 반영";
        const budgetDevelopment = form.closest("[data-company-budget-policy]")
            ?.querySelector("[data-company-development-cost-preview]")?.textContent;
        const budgetMarketing = form.closest("[data-company-budget-policy]")
            ?.querySelector("[data-company-marketing-cost-preview]")?.textContent;
        const selectedCloudPlan = form.matches('[action="/companies/infrastructure/cloud-plan"]')
            ? form.querySelector('select[name="plan"] option:checked')?.textContent : "";
        const applyMoneyTone = (el, txt) => {
            el.classList.remove("company-money-in", "company-money-out");
            if (!txt) return;
            if (txt.includes("지출 -") || txt.includes("차감") || txt.includes("개인 현금")) {
                el.classList.add("company-money-out");
            } else if (txt.includes("+") || txt.includes("입금") || txt.includes("수익")) {
                el.classList.add("company-money-in");
            }
        };
        let resolvedCost = "";
        if (form.matches('[action="/companies/funding"]')) {
            const rawAmount = Number(form.querySelector('input[name="amount"]')?.value || 0);
            if (Number.isFinite(rawAmount) && rawAmount > 0) {
                resolvedCost = `개인 현금 ${formatStageMoney(rawAmount)}`;
            }
        }
        resolvedCost = resolvedCost || pick("companyCost") || "별도 즉시 비용 없음";
        const resolvedMonthly = pick("companyMonthlyCost")
            || (budgetDevelopment && budgetMarketing
                ? `개발비 ${normalizedText(budgetDevelopment)} · 마케팅비 ${normalizedText(budgetMarketing)}`
                : normalizedText(selectedCloudPlan))
            || "변동 없음";
        costText.textContent = resolvedCost;
        monthlyCostText.textContent = resolvedMonthly;
        applyMoneyTone(costText, resolvedCost);
        applyMoneyTone(monthlyCostText, resolvedMonthly);
        departmentsText.textContent = pick("companyDepartments") || "해당 부서";
        if (slotsText) {
            const explicitSlot = pick("companySlots");
            if (explicitSlot) {
                slotsText.textContent = explicitSlot;
            } else {
                const act = form.getAttribute("action") || "";
                if (act === "/companies/projects/product") {
                    slotsText.textContent = "회사 전체 1개 · AI개발팀 1개";
                } else if (act === "/companies/projects/short-term") {
                    slotsText.textContent = "회사 전체 1개 · 영업마케팅팀 1개";
                } else if (act === "/companies/contracts/customer") {
                    slotsText.textContent = "회사 전체 2개 · AI개발팀·서비스운영팀 각 1개";
                } else if (act === "/companies/incidents/response") {
                    slotsText.textContent = "회사 전체 2개 · AI개발팀·서비스운영팀 각 1개";
                } else {
                    slotsText.textContent = "슬롯 미사용";
                }
            }
        }
        const outlookRow = dialog.querySelector("[data-company-command-outlook-row]");
        outlookRow.hidden = !pick("companyOutlook");
        outlookRow.querySelector("dd").textContent = pick("companyOutlook");
        riskText.textContent = pick("companyRisk") || message;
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
        form.dataset.companyExpansionConfirmed = "1";
        dialog.close();
        try {
            if (typeof form.requestSubmit === "function") {
                if (submitter) {
                    form.requestSubmit(submitter);
                } else {
                    form.requestSubmit();
                }
            } else {
                form.submit();
            }
        } finally {
            delete form.dataset.companyExpansionConfirmed;
        }
    });

    document.querySelectorAll('form[method="post"][action^="/companies"]').forEach((form) => {
        const action = form.getAttribute("action") || "";
        const customMessage = form.dataset.companyConfirm;
        // 비용이 없고 바로 되돌릴 수 있는 선택은 되묻지 않는다.
        if (action === "/companies/departments/autonomous"
            || action === "/companies/departments/delegation-priority") return;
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

const COMPANY_SOFT_FORM_PATHS = new Set([
    "/companies/pricing-strategy",
    "/companies/ipo/guidance",
    "/companies/strategic-positioning",
    "/companies/workforce/leader-directive",
    "/companies/budget-policy"
]);

function isCompanySoftForm(form) {
    if (!form || !document.body.classList.contains("view-company")) return false;
    if (form.hasAttribute("data-company-confirm")) return false;
    try {
        const path = new URL(form.action, window.location.origin).pathname;
        return COMPANY_SOFT_FORM_PATHS.has(path) || /^\/companies\/news\/\d+\/read$/.test(path);
    } catch {
        return false;
    }
}

function setupCompanySoftForms() {
    if (!document.body.classList.contains("view-company")) return;
    document.addEventListener("submit", async (event) => {
        const form = event.target;
        if (!(form instanceof HTMLFormElement) || !isCompanySoftForm(form)) return;
        event.preventDefault();
        const submitter = event.submitter instanceof HTMLButtonElement ? event.submitter : form.querySelector("button[type='submit']");
        const body = new FormData(form);
        if (submitter && submitter.name) {
            body.set(submitter.name, submitter.value);
        }
        const buttons = [...form.querySelectorAll("button[type='submit']")];
        buttons.forEach((b) => { b.disabled = true; });
        try {
            const res = await fetch(form.action, {
                method: "POST",
                body,
                headers: { "X-Requested-With": "fetch-company-soft" }
            });
            if (res.status === 401) {
                window.location.assign("/login");
                return;
            }
            if (!res.ok) {
                form.submit();
                return;
            }
            const data = await res.json();
            const path = new URL(form.action, window.location.origin).pathname;
            if (data.ok) {
                if (submitter && buttons.length > 1) {
                    buttons.forEach((b) => b.classList.toggle("active", b === submitter));
                    const chosen = form.closest(".company-leader-directive")?.querySelector("small");
                    if (chosen) chosen.textContent = data.message.split(" 변경 · ")[1];
                } else if (/^\/companies\/news\/\d+\/read$/.test(path)) {
                    const row = form.closest("article, li, .company-news-item, tr");
                    row?.classList.remove("is-unread", "unread");
                    form.remove();
                }
                if (typeof playCompanyStampSound === "function") playCompanyStampSound("tick");
            }
            gameToasts.push(data.message, { repeat: true });
        } catch {
            form.submit();
        } finally {
            buttons.forEach((b) => { b.disabled = false; });
        }
    });
}

if (document.body.classList.contains("view-company")) {
    setupCompanyDashboard();
    setupCompanyPreparation();
    setupCompanyHiring();
    setupCompanyOwnership();
    setupCompanyCommandConfirmation();
    setupCompanySoftForms();

    // 기업 화면 <select> 선택값 보존 (날짜 갱신 리로드 시 드롭다운 초기화 방지)
    try {
        const SELECT_DRAFT_KEY = "buildingStory.companySelectDrafts";
        const savedSelects = JSON.parse(window.sessionStorage.getItem(SELECT_DRAFT_KEY) || "{}");
        document.querySelectorAll(".company-workspace form select[name]").forEach((sel) => {
            const form = sel.closest("form");
            if (!form) return;
            const key = `${new URL(form.action, window.location.origin).pathname}:${sel.name}`;
            if (savedSelects[key] && [...sel.options].some((o) => o.value === savedSelects[key])) {
                sel.value = savedSelects[key];
                sel.dispatchEvent(new Event("change", { bubbles: true }));
            }
            sel.addEventListener("change", () => {
                try {
                    const cur = JSON.parse(window.sessionStorage.getItem(SELECT_DRAFT_KEY) || "{}");
                    cur[key] = sel.value;
                    window.sessionStorage.setItem(SELECT_DRAFT_KEY, JSON.stringify(cur));
                } catch {}
            });
            form.addEventListener("submit", () => {
                try {
                    const cur = JSON.parse(window.sessionStorage.getItem(SELECT_DRAFT_KEY) || "{}");
                    delete cur[key];
                    window.sessionStorage.setItem(SELECT_DRAFT_KEY, JSON.stringify(cur));
                } catch {}
            });
        });
    } catch {}

    // 기업 뉴스 분류별 탭 필터 (주식 시장 뉴스 스타일, 세부 시장 카테고리 포함)
    const newsTabBar = document.querySelector("[data-company-news-tabs]");
    const newsList = document.querySelector("[data-company-news-list]");
    if (newsTabBar && newsList) {
        const NEWS_TAB_KEY = "buildingStory.companyNewsCategoryTab";
        const MARKET_SUB_CATS = new Set(["시장", "AI시장", "AI 시장", "설비", "규제", "기업수요"]);
        const tabBtns = [...newsTabBar.querySelectorAll("[data-company-news-tab]")];
        const rows = [...newsList.querySelectorAll("[data-company-news-category]")];
        const filterEmpty = newsList.querySelector("[data-company-news-filter-empty]");
        const matchesNewsTab = (rowCat, tabCat) => {
            if (tabCat === "전체") return true;
            if (tabCat === "시장") return MARKET_SUB_CATS.has(rowCat);
            return rowCat === tabCat;
        };
        const applyNewsTab = (cat) => {
            tabBtns.forEach((b) => {
                const active = b.dataset.companyNewsTab === cat;
                b.classList.toggle("active", active);
                b.setAttribute("aria-selected", active ? "true" : "false");
            });
            let visibleCount = 0;
            rows.forEach((r) => {
                const hide = !matchesNewsTab(r.dataset.companyNewsCategory || "", cat);
                r.hidden = hide;
                if (!hide) visibleCount += 1;
            });
            if (filterEmpty) {
                filterEmpty.hidden = rows.length === 0 || visibleCount > 0;
            }
            try { window.sessionStorage.setItem(NEWS_TAB_KEY, cat); } catch {}
        };
        tabBtns.forEach((btn) => btn.addEventListener("click", () => applyNewsTab(btn.dataset.companyNewsTab)));
        try {
            const savedCat = window.sessionStorage.getItem(NEWS_TAB_KEY);
            if (savedCat && tabBtns.some((b) => b.dataset.companyNewsTab === savedCat)) {
                applyNewsTab(savedCat);
            }
        } catch {}
    }

    // 경영 보고 2탭 전환 ('분기 경영보고' / '손익 추이 · 전망') & 미확인 바로가기
    const reportTabBar = document.querySelector("[data-company-report-tabs]");
    const reportPanes = [...document.querySelectorAll("[data-company-report-pane]")];
    const applyReportTab = (tabKey) => {
        if (!reportTabBar || !reportPanes.length) return;
        reportTabBar.querySelectorAll("[data-company-report-tab]").forEach((b) => {
            const active = b.dataset.companyReportTab === tabKey;
            b.classList.toggle("active", active);
            b.setAttribute("aria-selected", active ? "true" : "false");
        });
        reportPanes.forEach((p) => {
            p.hidden = p.dataset.companyReportPane !== tabKey;
        });
        try { window.sessionStorage.setItem("buildingStory.companyReportTab", tabKey); } catch {}
    };
    if (reportTabBar && reportPanes.length) {
        reportTabBar.querySelectorAll("[data-company-report-tab]").forEach((btn) => {
            btn.addEventListener("click", () => applyReportTab(btn.dataset.companyReportTab));
        });
        try {
            const savedReportTab = window.sessionStorage.getItem("buildingStory.companyReportTab");
            if (savedReportTab === "reports" || savedReportTab === "analytics") {
                applyReportTab(savedReportTab);
            }
        } catch {}
    }

    document.querySelector("[data-company-report-unread-jump]")?.addEventListener("click", () => {
        applyReportTab("reports");
        const reportList = document.querySelector("[data-company-report-list]");
        const firstUnread = reportList?.querySelector(".unread") || document.querySelector("[data-company-report-list-anchor]");
        if (firstUnread) {
            window.requestAnimationFrame(() => {
                if (reportList && firstUnread.closest("[data-company-report-list]")) {
                    const topOffset = firstUnread.offsetTop - reportList.offsetTop;
                    reportList.scrollTo({ top: Math.max(0, topOffset - 8), behavior: "smooth" });
                }
                firstUnread.scrollIntoView({ block: "nearest", behavior: "smooth" });
                pulseFocusElement(firstUnread);
            });
        }
    });

    // 비서 전략 대화 완료 인라인 반응 배너 포커스 & 사운드
    const secReplyBanner = document.querySelector("[data-company-secretary-reply-banner]");
    if (secReplyBanner) {
        const dialog = secReplyBanner.closest("dialog");
        dialog.showModal();
        syncGamePauseState();
        window.requestAnimationFrame(() => {
            secReplyBanner.scrollIntoView({ block: "nearest", behavior: "smooth" });
            pulseFocusElement(secReplyBanner);
            playCompanyStampSound(secReplyBanner.classList.contains("is-warn") ? "warn" : "stamp");
        });
    }
}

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
    let cooldownExpired = false;
    let needsFullReload = false;
    if (countdown) {
        document.querySelectorAll("[data-market-countdown]").forEach(node => {
            node.textContent = countdown.dueText;
        });
        document.querySelectorAll('[data-ticker-countdown="market"]').forEach(node => {
            const prefix = node.dataset.tickerPrefix || "";
            node.textContent = `${prefix}${countdown.dueText}`;
        });
        const bar = document.querySelector("[data-market-progress-bar]");
        const text = document.querySelector("[data-market-progress-text]");
        if (bar) bar.style.width = `${countdown.progressPercent}%`;
        if (text) text.textContent = `${countdown.progressPercent}%`;
    }
    if (elapsedDays != null) {
        document.querySelectorAll("[data-market-cooldown-until]").forEach(card => {
            const remaining = Number(card.dataset.marketCooldownUntil) - elapsedDays;
            if (remaining <= 0) {
                cooldownExpired = true;
                return;
            }
            card.querySelectorAll("[data-market-cooldown-text]").forEach(node => {
                node.textContent = `${card.dataset.marketCooldownDate} · D-${remaining}`;
            });
        });
        document.querySelectorAll('[data-ticker-countdown="day"][data-ticker-target-day]').forEach(node => {
            const remaining = Number(node.dataset.tickerTargetDay) - elapsedDays;
            if (remaining <= 0) {
                needsFullReload = true;
                return;
            }
            const prefix = node.dataset.tickerPrefix || "";
            node.textContent = `${prefix}D-${remaining}`;
        });
        document.querySelectorAll("[data-resign-target-day]").forEach(node => {
            const remaining = Number(node.dataset.resignTargetDay) - elapsedDays;
            if (remaining <= 0) {
                needsFullReload = true;
                return;
            }
            const prefix = node.dataset.resignCountdownPrefix || "";
            node.textContent = `${prefix}D-${remaining}`;
        });
    }
    return { cooldownExpired, needsFullReload };
}

async function applySoftTick(result) {
    // 날짜와 시세를 갱신해도 주문 폼은 교체하지 않는다.
    let deltaDays = 0;
    if (result.elapsedDays != null) {
        deltaDays = Math.max(0, result.elapsedDays - Number(document.body.dataset.elapsedDays));
        advanceNewsAge(deltaDays);
        document.body.dataset.elapsedDays = String(result.elapsedDays);
        document.querySelectorAll("[data-due-day]").forEach((due) => {
            due.textContent = `D-${Math.max(0, Number(due.dataset.dueDay) - result.elapsedDays)}`;
        });
        window.dispatchEvent(new CustomEvent("buildingStory:dayAdvanced", { detail: { elapsedDays: result.elapsedDays } }));
    }
    const dateText = document.querySelector(".date-card strong");
    if (dateText && result.dateText) {
        dateText.textContent = result.dateText;
    }
    let cashChanged = false;
    const cash = document.querySelector("#cashValue");
    // 월세 받는 날에는 새 화면이 현금을 차례로 올려 보여 주므로 여기서 먼저 바꾸지 않는다.
    const rentDay = document.body.classList.contains("view-city") && / 1일$/.test(result.dateText || "");
    if (cash && result.cash && !rentDay) {
        cash.textContent = result.cash;
        if (result.cashRaw && cash.dataset.cashRaw !== result.cashRaw) {
            cash.dataset.cashRaw = result.cashRaw;
            cashChanged = true;
            const companyPrep = document.querySelector("[data-company-preparation]");
            if (companyPrep) {
                companyPrep.dataset.personalCash = result.cashRaw;
                const headingCash = companyPrep.querySelector(".company-field-heading strong");
                if (headingCash && result.cash) headingCash.textContent = `보유 현금 ${result.cash}`;
                companyPrep.querySelector("#companyInvestmentAmount")?.dispatchEvent(new Event("input"));
            }
            document.querySelector("[data-ownership-funding] [name=amount]")?.dispatchEvent(new Event("input"));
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
        if (railCash) railCash.textContent = result.securitiesCashCompact ?? result.securitiesCash;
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
            statusText.textContent = `주가 갱신 ${status.nextUpdateDateText} · D-${status.daysUntilNextUpdate} · 실적 발표 D-${status.daysUntilEarnings}`;
        }
        const refillText = status.daysUntilNextUpdate > 0
            ? `D-${status.daysUntilNextUpdate}에 다시 채워집니다`
            : "다음 주가 갱신 때 다시 채워집니다";
        document.querySelectorAll("[data-stock-refill-note]").forEach((node) => {
            node.textContent = refillText;
        });
        if (deltaDays > 0) {
            document.querySelectorAll("[data-interview-news-due], [data-interview-list-tag]").forEach((node) => {
                const text = node.textContent || "";
                const match = /^(.*D-)(\d+)$/.exec(text);
                if (match) {
                    const nextDays = Math.max(0, Number(match[2]) - deltaDays);
                    node.textContent = `${match[1]}${nextDays}`;
                }
            });
            window.dispatchEvent(new CustomEvent("stock:interview-day-tick", { detail: { deltaDays } }));
        }
        document.querySelectorAll("[data-stock-order-context]").forEach((ctx) => {
            ctx.dataset.daysUntilUpdate = String(status.daysUntilNextUpdate);
        });
        updateStockTradeEstimates();
        const earnings = document.querySelector(".stock-quarter-heading [data-price-field='earnings-date']");
        if (earnings) earnings.textContent = `실적 발표 D-${status.daysUntilEarnings}`;
        const issue = document.querySelector("[data-stock-issue]");
        if (issue) issue.textContent = status.issueText;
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
                if (document.body.classList.contains("view-stocks")) setupStockNewsPanel();
                if (document.body.classList.contains("view-stocks")) setupStockIpoDialog();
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
    let monthChanged = false;
    if (result.dateText) {
        const match = String(result.dateText).match(/^(\d+년\s*\d+월)\s*(\d+)일/);
        if (match) {
            const [, ymText, dayStr] = match;
            const homeDate = document.querySelector("[data-phone-home-date]");
            if (homeDate) {
                const suffix = homeDate.textContent.includes(" · ") ? homeDate.textContent.slice(homeDate.textContent.indexOf(" · ")) : "";
                homeDate.textContent = `${result.dateText}${suffix}`;
            }
            const widgetDate = document.querySelector("[data-phone-widget-date]");
            if (widgetDate) widgetDate.textContent = result.dateText;
            const tileDay = document.querySelector("[data-phone-cal-tile-day]");
            if (tileDay) tileDay.textContent = dayStr;
            const calMonth = document.querySelector("[data-phone-cal-month]");
            const calToday = document.querySelector("[data-phone-cal-today]");
            if (calToday) calToday.textContent = `오늘 ${dayStr}일`;
            if (calMonth) {
                if (calMonth.textContent.trim() === ymText.trim()) {
                    document.querySelectorAll("[data-phone-cal-day]").forEach((cell) => {
                        cell.classList.toggle("is-today", cell.dataset.phoneCalDay === dayStr);
                    });
                } else {
                    monthChanged = true;
                }
            }
        }
    }
    if (Number.isFinite(Number(result.elapsedDays))) {
        const curElapsed = Number(result.elapsedDays);
        const calList = document.querySelector("[data-phone-cal-events]");
        if (calList) {
            const cards = [...calList.querySelectorAll(".phone-cal-event")];
            cards.forEach((card) => {
                const targetRaw = card.dataset.calTargetElapsed;
                const fixedLabel = card.dataset.calFixedLabel;
                if (targetRaw == null || targetRaw === "" || fixedLabel) return;
                const targetElapsed = Number(targetRaw);
                if (!Number.isFinite(targetElapsed)) return;
                const rem = targetElapsed - curElapsed;
                const ddayEl = card.querySelector(".phone-cal-dday");
                if (ddayEl) {
                    const tmpl = ddayEl.dataset.calTemplate ?? ddayEl.textContent;
                    ddayEl.dataset.calTemplate = tmpl;
                    if (/(D-\d+일?|오늘)/.test(tmpl)) {
                        ddayEl.textContent = tmpl.replace(/(D-\d+(일?)|오늘)/, (_, __, unit) => {
                            if (rem === 0) return "오늘";
                            if (rem > 0) return `D-${rem}${unit || ""}`;
                            return "완료";
                        });
                    } else {
                        ddayEl.textContent = rem === 0 ? "오늘" : (rem > 0 ? `D-${rem}` : "완료");
                    }
                    ddayEl.classList.remove("is-danger", "is-warn", "is-good", "is-info");
                    ddayEl.classList.add(rem === 0 ? "is-danger" : (rem > 0 && rem <= 3 ? "is-warn" : "is-info"));
                }
                card.dataset.calSort = String(rem < 0 ? 900 : rem);
            });
            cards.sort((a, b) => (Number(a.dataset.calSort || 500) - Number(b.dataset.calSort || 500)));
            cards.forEach((card) => calList.appendChild(card));
        }
    }
    if (monthChanged) {
        finishDayNavigation(result);
        return;
    }
    if (result.companyLive) {
        const patchMetric = (el, nextText) => {
            if (el && nextText && el.textContent !== nextText) {
                el.textContent = nextText;
                el.classList.add("company-metric-flash");
                window.setTimeout(() => el.classList.remove("company-metric-flash"), 1200);
            }
        };
        patchMetric(document.querySelector("[data-company-live-cash]"), result.companyLive.corporateCash);
        patchMetric(document.querySelector("[data-company-metric-label='법인현금'], [data-company-metric-label='법인 현금']"), result.companyLive.corporateCash);
        patchMetric(document.querySelector("[data-company-metric-label='유료 이용자']"), result.companyLive.paidUsers);
        patchMetric(document.querySelector("[data-company-metric-label='최근 월매출']"), result.companyLive.mrr);
    }
    if (result.balancesOnly) {
        if (cashChanged && !detached) await replaceMarketPanel();
        return;
    }
    const { cooldownExpired, needsFullReload } = updateMarketCountdown(result.marketCountdown, result.elapsedDays);
    if (needsFullReload) {
        finishDayNavigation(result);
        return;
    }
    if (result.marketRefresh || cooldownExpired || cashChanged) {
        await replaceMarketPanel();
    }
    accumulatedTickMs = 0;
    tickSegmentStartedAt = Date.now();
    persistTickProgress(0);
    gameToasts.refresh();
}

/** 체결 전표나 결재서가 나와 있거나 업무 서류에 도장을 찍는 동안에는 화면을 새로 그리지 않아 도중에 끊기지 않게 한다. */
function isPaperShowing() {
    return !!document.querySelector(".trade-slip, .luxury-dark, .decision-scene, .plaque-scene, [data-job-work-dialog][open][data-busy]")
        || !!document.querySelector('[data-phone-dm-streaming="1"], [data-phone-gift-drawer]:not([hidden]), [data-company-phone-shell].is-dragging');
}

function finishDayNavigation(result) {
    if (isPaperShowing()) {
        window.setTimeout(() => { if (!navigating) finishDayNavigation(result); }, 150);
        return;
    }
    if (stockOrderSubmitting || document.querySelector("dialog[data-main-report][open]")) {
        deferredDayNavigation = result;
        return;
    }
    // 날짜를 넘기는 사이 연 기업 명령 확인 창은 답할 때까지 지우지 않는다.
    const command = document.querySelector("[data-company-command-dialog][open]");
    if (command) {
        command.addEventListener("close", () => window.setTimeout(() => {
            if (!navigating) finishDayNavigation(result);
        }), { once: true });
        return;
    }
    const activeEl = document.activeElement;
    if (activeEl && activeEl.tagName === "SELECT" && activeEl.closest(".company-workspace")) {
        activeEl.addEventListener("blur", () => {
            if (!navigating) finishDayNavigation(result);
        }, { once: true });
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
    if (navigating || ticking || isPaperShowing() || stockOrderSubmitting || stockSearchComposing || document.body.classList.contains("game-paused")) {
        return;
    }
    ticking = true;
    try {
        const view = document.body.dataset.viewMode || "city";
        const expectedElapsedDays = Number(document.body.dataset.elapsedDays);
        const hasDesk = stockHost()?.connected(STOCK_PLAYER_ID);
        const response = await fetch(`/tick?view=${view}&expectedElapsedDays=${expectedElapsedDays}${hasDesk ? "&stockWindow=true" : ""}`, { method: "POST" });
        if (!response.ok) {
            throw new Error(`tick HTTP ${response.status}`);
        }
        const result = await response.json();
        const mainNotice = stockHost()?.tick(result, window, STOCK_PLAYER_ID);
        handleCompanySettlementTickNotice(result.notice);
        gameToasts.push(mainNotice ?? result.notice, { defer: true });
        gameToasts.push(stockHost()?.leftover(), { defer: true });
        gameToasts.push(result.secretaryPayrollNotice, { defer: true, type: "staff-salary", customOnly: true });
        if (navigating) return;
        if ((view === "stocks" || view === "city" || view === "company") && result.refresh === false && !result.event && !result.auction) {
            await applySoftTick(result);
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
    // 앞 화면에서 창을 열어 화면 교체가 미뤄진 동안, 뒤에서 기다리는 화면이 혼자 날짜를 넘기지 않게 한다.
    const paused = document.body.classList.contains("game-paused") || !isFrontPage();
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
let lastProgressTextValue = "";
function updateDayProgressFrame() {
    // requestAnimationFrame으로 막대는 매 프레임(GPU transform), 퍼센트 문구는 100ms마다 갱신한다.
    if (navigating) {
        return;
    }
    if (!dayProgress || !dayProgressText) {
        return;
    }
    if (syncTickPauseState()) {
        if (Date.now() - lastProgressTextUpdateAt >= 100) {
            if (lastProgressTextValue !== "일시정지") {
                dayProgressText.textContent = "일시정지";
                lastProgressTextValue = "일시정지";
            }
            lastProgressTextUpdateAt = Date.now();
        }
        return;
    }
    const now = Date.now();
    const elapsed = currentTickProgressMs();
    const duration = tickDurationMs();
    const percent = Math.min(100, (elapsed / duration) * 100);
    dayProgress.style.transform = `scaleX(${(percent / 100).toFixed(4)})`;
    if (now - lastProgressTextUpdateAt >= 100) {
        const rounded = Math.floor(percent);
        const nextText = `다음 날 ${rounded}%${gameSpeedMultiplier === 2 ? " (2x)" : ""}`;
        if (lastProgressTextValue !== nextText) {
            dayProgressText.textContent = nextText;
            lastProgressTextValue = nextText;
        }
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
    if (!detached) startDayProgressLoop();
    if (!detached) window.addEventListener("pagehide", () => persistTickProgress());
    if (!detached) setupPatchNotesModal();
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
    if (!detached) playUiClickSound();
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
// CEO 경영 안건과 경쟁사 대응 결재 모달 (열려 있는 동안 자동 일시정지 동기화)
["dilemma", "rival"].forEach((kind) => {
    const modal = document.querySelector(`[data-company-${kind}-modal]`);
    if (!modal) {
        return;
    }
    document.querySelectorAll(`[data-company-${kind}-open]`).forEach((button) => {
        button.addEventListener("click", () => {
            if (!modal.open) {
                modal.showModal();
                syncGamePauseState();
            }
        });
    });
    modal.querySelectorAll(`[data-company-${kind}-close]`).forEach((button) => {
        button.addEventListener("click", () => modal.close());
    });
    modal.addEventListener("close", syncGamePauseState);
    modal.addEventListener("click", (event) => {
        if (event.target === modal) {
            modal.close();
        }
    });
});
// 업계 판도의 경쟁사 줄을 누르면 그 회사 정보를 연다
document.querySelectorAll("[data-company-rival-info]").forEach((row) => {
    const dialog = document.querySelector(`[data-company-rival-info-dialog="${row.dataset.companyRivalInfo}"]`);
    row.addEventListener("click", () => {
        dialog.showModal();
        syncGamePauseState();
    });
    dialog.addEventListener("close", syncGamePauseState);
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog || event.target.closest("[data-company-rival-info-close]")) dialog.close();
    });
});
// 일반인력 원클릭 채용 프리셋 & 예상 비용 실시간 프리뷰
document.querySelectorAll("[data-company-workforce-card]").forEach((card) => {
    const feeRaw = Number(card.dataset.feeRaw || 0);
    const monthlyRaw = Number(card.dataset.monthlyRaw || 0);
    const quickMax = Number(card.dataset.quickMax || 0);
    const input = card.querySelector("[data-company-hire-input]");
    const preview = card.querySelector("[data-company-hire-preview]");
    const fmt = (won) => {
        const abs = Math.abs(Math.round(won));
        if (abs >= 100_000_000) {
            const eok = Math.floor(abs / 100_000_000);
            const man = Math.floor((abs % 100_000_000) / 10_000);
            return man > 0 ? `${eok.toLocaleString("ko-KR")}억 ${man.toLocaleString("ko-KR")}만원` : `${eok.toLocaleString("ko-KR")}억원`;
        }
        if (abs >= 10_000) {
            return `${Math.round(abs / 10_000).toLocaleString("ko-KR")}만원`;
        }
        return `${abs.toLocaleString("ko-KR")}원`;
    };
    const updatePreview = () => {
        if (!input || !preview) return;
        const n = Math.max(0, Math.min(quickMax, Number(input.value || 0)));
        if (n <= 0) {
            preview.textContent = "채용할 인원을 입력하거나 프리셋 버튼을 선택하세요.";
            return;
        }
        preview.textContent = `${n}명 채용 시 즉시 채용비 ${fmt(feeRaw * n)} · 입사 후 월 인건비 +${fmt(monthlyRaw * n)}`;
    };
    if (input) {
        input.addEventListener("input", updatePreview);
        updatePreview();
    }
    card.querySelectorAll("[data-company-hire-preset]").forEach((btn) => {
        btn.addEventListener("click", () => {
            if (!input) return;
            const preset = Math.min(quickMax, Number(btn.dataset.companyHirePreset || 1));
            input.value = String(Math.max(1, preset));
            updatePreview();
        });
    });
});
// 대화형 정기 주주총회 (임대차 제안 스타일 말풍선 대화 + 실시간 찬성률 게이지)
const companyAgmModal = document.querySelector("[data-company-agm-modal]");
if (companyAgmModal) {
    const initialApproval = Number(companyAgmModal.dataset.agmInitialApproval || 50);
    const corporateCash = Number(companyAgmModal.dataset.agmCash || 0);
    const approvalText = companyAgmModal.querySelector("[data-agm-approval-text]");
    const approvalBar = companyAgmModal.querySelector("[data-agm-approval-bar]");
    const moodPill = companyAgmModal.querySelector("[data-agm-mood-pill]");
    const costText = companyAgmModal.querySelector("[data-agm-cost-text]");
    const logEl = companyAgmModal.querySelector("[data-agm-log]");
    const finalForm = companyAgmModal.querySelector("[data-agm-final]");
    const finalSummary = companyAgmModal.querySelector("[data-agm-final-summary]");
    const submitBtn = companyAgmModal.querySelector("[data-agm-submit]");
    const rounds = [...companyAgmModal.querySelectorAll("[data-agm-round]")];
    let picks = {};

    const fmtWon = (won) => {
        if (won <= 0) return "0원";
        if (won >= 100_000_000) {
            const eok = Math.floor(won / 100_000_000);
            const man = Math.floor((won % 100_000_000) / 10_000);
            return man > 0 ? `${eok.toLocaleString("ko-KR")}억 ${man.toLocaleString("ko-KR")}만원` : `${eok.toLocaleString("ko-KR")}억원`;
        }
        return `${won.toLocaleString("ko-KR")}원`;
    };

    const appendAgmBubble = (cls, sender, text, meta) => {
        if (!logEl) return;
        const wrap = document.createElement("div");
        wrap.className = `agm-bubble ${cls}`;
        if (sender) {
            const s = document.createElement("span");
            s.className = "agm-bubble-sender";
            s.textContent = sender;
            wrap.append(s);
        }
        const p = document.createElement("p");
        p.textContent = text;
        wrap.append(p);
        if (meta) {
            const m = document.createElement("span");
            m.className = "agm-bubble-meta";
            m.textContent = meta;
            wrap.append(m);
        }
        logEl.append(wrap);
    };

    const renderAgmState = () => {
        let approval = initialApproval;
        let totalCost = 0;
        for (let r = 1; r <= 3; r++) {
            const p = picks[r];
            if (!p) continue;
            approval += p.delta;
            totalCost += p.cost;
        }
        approval = Math.max(5, Math.min(99, approval));
        const verdictClass = approval >= 75 ? "is-landslide" : (approval >= 50 ? "is-pass" : "is-fail");
        if (approvalText) approvalText.textContent = `${approval}%`;
        if (approvalBar) {
            approvalBar.style.width = `${approval}%`;
            approvalBar.className = verdictClass;
        }
        if (moodPill) {
            moodPill.className = `company-agm-mood-pill ${verdictClass}`;
            moodPill.textContent = approval >= 75 ? "압도적 우호" : (approval >= 50 ? "가결권" : "부결 위기");
        }
        if (costText) {
            costText.textContent = approval >= 50
                ? `누적 예상 집행비: ${fmtWon(totalCost)}`
                : `부결 시 안건 집행비 미차감 · 회의 진행비 최대 1억원`;
        }

        const nextRound = !picks[1] ? 1 : (!picks[2] ? 2 : (!picks[3] ? 3 : 4));
        if (logEl) {
            logEl.replaceChildren();
            appendAgmBubble("is-system", "", `정기 주주총회가 개회되었습니다. (초기 우호 찬성률 ${initialApproval}%)`);
            for (let r = 1; r <= Math.min(3, nextRound); r++) {
                const roundEl = rounds.find((el) => Number(el.dataset.agmRound) === r);
                if (roundEl) {
                    const speaker = roundEl.dataset.agmRoundSpeaker || "주주 대표";
                    const question = roundEl.dataset.agmRoundQuestion || "";
                    appendAgmBubble("is-shareholder", `ROUND ${r} / 3 · ${speaker}`, `“${question}”`);
                }
                const p = picks[r];
                if (p) {
                    appendAgmBubble("is-ceo", "대표이사 (나)", `“${p.speech}”`, `찬성률 ${p.delta >= 0 ? "+" : ""}${p.delta}% · ${p.costText}`);
                    const reactTone = p.delta >= 10 ? "is-good" : (p.delta > 0 ? "is-warn" : "is-danger");
                    const reactText = p.delta >= 10
                        ? "👏 장내 주주석에서 박수와 환호가 터져 나옵니다!"
                        : (p.delta > 0 ? "👍 주주들이 고개를 끄덕이며 긍정적으로 반응합니다."
                        : "💬 주주석 일부에서 웅성거림과 우려의 목소리가 나옵니다...");
                    appendAgmBubble(`is-system ${reactTone}`, "", reactText);
                }
            }
            if (nextRound === 4) {
                const finalTone = approval >= 75 ? "is-good" : (approval >= 50 ? "is-warn" : "is-danger");
                appendAgmBubble(`is-system ${finalTone}`, "", `질의응답 종료 — 최종 찬성률 ${approval}% (${approval >= 75 ? "압도적 가결권" : (approval >= 50 ? "가결권" : "부결 위험")}). 아래 운영 방향성 안건을 선택해 표결을 확정하세요.`);
            }
            logEl.scrollTop = logEl.scrollHeight;
        }

        rounds.forEach((el) => {
            el.hidden = Number(el.dataset.agmRound) !== nextRound;
        });
        if (finalForm) {
            finalForm.hidden = nextRound !== 4;
            if (nextRound === 4) {
                for (let r = 1; r <= 3; r++) {
                    const inp = finalForm.querySelector(`[data-agm-input="${r}"]`);
                    if (inp) inp.value = picks[r].key;
                }
                const shortCash = approval >= 50 && totalCost > corporateCash;
                if (submitBtn) submitBtn.disabled = shortCash;
                if (finalSummary) {
                    if (shortCash) {
                        finalSummary.textContent = `최종 찬성률 ${approval}% (가결)이나 법인 현금이 부족합니다. (필요 ${fmtWon(totalCost)}) 다시 답변해 주세요.`;
                    } else if (approval >= 75) {
                        finalSummary.textContent = `예상 최종 찬성률 ${approval}% — 압도적 가결! 추가 브랜드 +2.5 · 주가 호재 보너스가 적용됩니다.`;
                    } else if (approval >= 50) {
                        finalSummary.textContent = `예상 최종 찬성률 ${approval}% — 안건 가결! 선택한 3개 결의안이 즉시 집행됩니다.`;
                    } else {
                        finalSummary.textContent = `예상 최종 찬성률 ${approval}% — 50% 미달로 부결 예상! 안건 집행비는 차감되지 않지만 회의 진행비 최대 1억원(법인 현금 한도 내) · 브랜드 -3.0 · 주가 약세가 발생합니다.`;
                    }
                }
            }
        }
    };

    const resetAgm = () => {
        picks = {};
        renderAgmState();
    };

    document.querySelectorAll("[data-company-agm-open]").forEach((btn) => {
        btn.addEventListener("click", () => {
            resetAgm();
            if (!companyAgmModal.open) {
                companyAgmModal.showModal();
                syncGamePauseState();
            }
        });
    });
    companyAgmModal.querySelectorAll("[data-company-agm-close]").forEach((btn) => {
        btn.addEventListener("click", () => companyAgmModal.close());
    });
    companyAgmModal.querySelector("[data-agm-reset]")?.addEventListener("click", resetAgm);
    companyAgmModal.querySelectorAll("[data-agm-pick-round]").forEach((btn) => {
        btn.addEventListener("click", () => {
            const r = Number(btn.dataset.agmPickRound);
            const delta = Number(btn.dataset.agmDelta || 0);
            picks[r] = {
                key: btn.dataset.agmKey,
                label: btn.dataset.agmLabel,
                speech: btn.dataset.agmSpeech,
                delta,
                cost: Number(btn.dataset.agmCost || 0),
                costText: btn.dataset.agmCostText || "0원",
                speaker: btn.dataset.agmSpeaker || ""
            };
            playCompanyStampSound(delta >= 0 ? "tick" : "warn");
            renderAgmState();
        });
    });
    companyAgmModal.addEventListener("close", syncGamePauseState);
    companyAgmModal.addEventListener("click", (event) => {
        if (event.target === companyAgmModal) companyAgmModal.close();
    });
}

// 주주총회 완료 중앙 결과 모달 자동 표시 (임대차 제안 체결 결과 스타일)
const companyAgmResultModal = document.querySelector("[data-company-agm-result-modal]");
if (companyAgmResultModal) {
    companyAgmResultModal.querySelectorAll("[data-company-agm-result-close]").forEach((btn) => {
        btn.addEventListener("click", () => companyAgmResultModal.close());
    });
    companyAgmResultModal.addEventListener("close", syncGamePauseState);
    companyAgmResultModal.addEventListener("click", (event) => {
        if (event.target === companyAgmResultModal) companyAgmResultModal.close();
    });
    window.requestAnimationFrame(() => {
        if (!companyAgmResultModal.open) {
            companyAgmResultModal.showModal();
            syncGamePauseState();
            const tone = companyAgmResultModal.dataset.agmResultTone || "pass";
            playCompanyStampSound(tone === "fail" ? "warn" : "stamp");
        }
    });
}
// 핵심인재 1:1 2라운드 대화형 면담 모달 (열람 중 자동 일시정지, textContent 전용)
const companyInterviewModal = document.querySelector("[data-company-interview-modal]");
if (companyInterviewModal) {
    const roleEl = companyInterviewModal.querySelector("[data-interview-role]");
    const nameEl = companyInterviewModal.querySelector("[data-interview-name]");
    const riskEl = companyInterviewModal.querySelector("[data-interview-risk-label]");
    const promptEl = companyInterviewModal.querySelector("[data-interview-prompt]");
    const bonusEl = companyInterviewModal.querySelector("[data-interview-bonus-text]");
    const step1El = companyInterviewModal.querySelector('[data-interview-step="1"]');
    const step2El = companyInterviewModal.querySelector('[data-interview-step="2"]');
    const replySpeakerEl = companyInterviewModal.querySelector("[data-interview-reply-speaker]");
    const replyTextEl = companyInterviewModal.querySelector("[data-interview-reply-text]");
    const replyBoxEl = companyInterviewModal.querySelector("[data-interview-reply-box]");
    const empInputs = [...companyInterviewModal.querySelectorAll("[data-interview-emp-id]")];
    const toneInputs = [...companyInterviewModal.querySelectorAll("[data-interview-tone-input]")];

    let activeEmp = { name: "", persona: "", risk: 0, trust: 50 };

    function showInterviewStep(step) {
        if (step1El) step1El.hidden = step !== 1;
        if (step2El) step2El.hidden = step !== 2;
    }

    function buildEmployeeReply(tone) {
        const highRisk = activeEmp.risk >= 55;
        const highTrust = activeEmp.trust >= 70;
        if (tone === "EMPATHY") {
            if (highRisk) {
                return "“…사실 최근엔 여기서 더 버틸 수 있을지 고민이 많았습니다. 그래도 대표님이 직접 제 얘기를 들어주시니 마음이 조금 풀리네요. 구체적인 방향을 말씀해 주시겠습니까?”";
            }
            if (highTrust) {
                return "“대표님께서 늘 현장을 챙겨주셔서 팀원들도 믿고 따르고 있습니다. 앞으로 더 큰 역할을 맡겨주셔도 자신 있습니다.”";
            }
            return "“바쁘실 텐데 먼저 공감해 주셔서 감사합니다. 현장의 병목만 조금 풀리면 지금보다 훨씬 좋은 결과를 낼 수 있습니다.”";
        }
        if (tone === "TOUGH") {
            if (highRisk) {
                return "“(표정이 굳어지며) 결과로 증명하라는 말씀은 알겠습니다만, 지금 여건에서 더 압박하시면 저도 선택을 고민할 수밖에 없습니다.”";
            }
            return "“냉정하지만 맞는 말씀입니다. 기대치가 높다는 뜻으로 받아들이고, 이번 분기 안에 확실한 성과로 답하겠습니다.”";
        }
        // CANDID
        if (highTrust) {
            return "“지표를 투명하게 공유해 주시니 우선순위가 명확해집니다. 회사가 나아갈 방향에 맞춰 팀을 바로 정렬하겠습니다.”";
        }
        return "“현황을 솔직하게 말씀해 주셔서 납득이 됩니다. 그렇다면 이번 면담에서 어떤 지원이나 합의를 기대할 수 있을까요?”";
    }

    document.querySelectorAll("[data-company-interview-open]").forEach((btn) => {
        btn.addEventListener("click", () => {
            activeEmp = {
                name: btn.dataset.empName || "핵심인재",
                persona: btn.dataset.empPersona || "핵심인재",
                risk: Number(btn.dataset.empRisk || 0),
                trust: Number(btn.dataset.empTrust || 50)
            };
            if (roleEl) roleEl.textContent = `${btn.dataset.empRole || "핵심인재"} · ${activeEmp.persona}`;
            if (nameEl) nameEl.textContent = `${activeEmp.name} 님과의 1:1 면담`;
            if (riskEl) riskEl.textContent = `퇴사 위험 ${activeEmp.risk} / 100 · 대표 신뢰도 ${activeEmp.trust} / 100`;
            if (promptEl) promptEl.textContent = `“${btn.dataset.empPrompt || ""}”`;
            if (bonusEl) bonusEl.textContent = btn.dataset.empBonus || "";
            empInputs.forEach((inp) => { inp.value = btn.dataset.empId || ""; });
            toneInputs.forEach((inp) => { inp.value = "CANDID"; });
            showInterviewStep(1);
            if (!companyInterviewModal.open) {
                companyInterviewModal.showModal();
                syncGamePauseState();
            }
        });
    });

    companyInterviewModal.querySelectorAll("[data-interview-tone]").forEach((btn) => {
        btn.addEventListener("click", () => {
            const tone = btn.dataset.interviewTone || "CANDID";
            toneInputs.forEach((inp) => { inp.value = tone; });
            if (replySpeakerEl) {
                replySpeakerEl.textContent = `${activeEmp.name} (${activeEmp.persona})의 반응`;
            }
            if (replyTextEl) {
                replyTextEl.textContent = buildEmployeeReply(tone);
            }
            if (replyBoxEl) {
                replyBoxEl.classList.toggle("is-warn", tone === "TOUGH");
                replyBoxEl.classList.toggle("is-good", tone === "EMPATHY");
            }
            playCompanyStampSound(tone === "TOUGH" ? "warn" : "tick");
            showInterviewStep(2);
        });
    });

    companyInterviewModal.querySelector("[data-interview-back]")?.addEventListener("click", () => {
        playCompanyStampSound("tick");
        showInterviewStep(1);
    });

    companyInterviewModal.querySelectorAll("[data-company-interview-close]").forEach((btn) => {
        btn.addEventListener("click", () => companyInterviewModal.close());
    });
    companyInterviewModal.addEventListener("close", syncGamePauseState);
    companyInterviewModal.addEventListener("click", (event) => {
        if (event.target === companyInterviewModal) companyInterviewModal.close();
    });
}
// 비서 말풍선 제안 카드 넘기기 ("다른 이야기 →")
document.querySelectorAll("[data-secretary-bubble-deck]").forEach((deck) => {
    const slides = [...deck.querySelectorAll("[data-secretary-bubble-slide]")];
    if (slides.length <= 1) return;
    let currentIndex = 0;
    deck.querySelectorAll("[data-secretary-bubble-next]").forEach((btn) => {
        btn.addEventListener("click", () => {
            slides[currentIndex].hidden = true;
            currentIndex = (currentIndex + 1) % slides.length;
            slides[currentIndex].hidden = false;
            playCompanyStampSound("tick");
        });
    });
});
// 기업 결정이 처리되면 결재서에 인장이 찍힌다. 주주총회는 결과 창이 따로 있으므로 뺀다.
if (document.body.classList.contains("view-company")) {
    const decided = document.getElementById("toast")?.dataset.actionNotice || "";
    if (decided && !document.querySelector("[data-company-agm-result-modal], [data-company-listing-scene]")) {
        import("./decision-sheet.js?v=3").then(({ showDecision }) => showDecision(decided, { playSfx, isBlocked: hasBlockingOverlay })).catch(() => {});
    }

    // 상단 핵심 지표 변화 플래시 (sessionStorage 스냅샷 비교, 0 SQL)
    try {
        const SNAP_KEY = "buildingStory.companyTopMetricsSnap";
        const prev = JSON.parse(window.sessionStorage.getItem(SNAP_KEY) || "{}");
        const next = {};
        document.querySelectorAll(".status-bar .status-item, .company-top-metrics .status-item").forEach((el, idx) => {
            const label = el.querySelector("span, dt")?.textContent?.trim() || String(idx);
            const valEl = el.querySelector("strong, dd");
            if (!valEl) return;
            const val = valEl.textContent.trim();
            next[label] = val;
            if (prev[label] && prev[label] !== val) {
                valEl.classList.add("company-metric-flash");
                window.setTimeout(() => valEl.classList.remove("company-metric-flash"), 1400);
            }
        });
        window.sessionStorage.setItem(SNAP_KEY, JSON.stringify(next));
    } catch {}
}

// ═══ 전 화면 공통 드래그 가능 스마트폰 (홈 · 단체방 · 알림함 3탭 · 인터뷰 · 쇼케이스 · 지갑 · 설정/스킨 · 푸시) ═══
(() => {
    const phoneShell = document.querySelector("[data-company-phone-shell]");
    const phoneOpenBtn = document.querySelector("[data-company-phone-open]");
    if (!phoneShell || !phoneOpenBtn) return;

    const phonePlayerId = document.body?.dataset?.shortcutPlayer || "default";
    const STORAGE_POS = `buildingStory.phonePos.${phonePlayerId}`;
    const STORAGE_TAB = `buildingStory.phoneAlertTab.${phonePlayerId}`;
    const STORAGE_SKIN = `buildingStory.phoneSkin.${phonePlayerId}`;
    const STORAGE_WALLPAPER = `buildingStory.phoneWallpaper.${phonePlayerId}`;
    const STORAGE_DND = `buildingStory.phoneDnd.${phonePlayerId}`;
    const STORAGE_WELCOME_SEEN = `buildingStory.phoneWelcomeSeen.${phonePlayerId}`;
    const STORAGE_CELEBRATION_SEEN = `buildingStory.phoneCelebrationSeen.${phonePlayerId}`;
    const STORAGE_LAST_PUSH = `buildingStory.phoneLastPush.${phonePlayerId}`;
    const STORAGE_NOTIFY_READ = `buildingStory.phoneNotifyRead.${phonePlayerId}`;
    const STORAGE_NOTIFY_DELETED = `buildingStory.phoneNotifyDeleted.${phonePlayerId}`;
    const STORAGE_WATCHLIST = `buildingStory.phoneWatchlist.${phonePlayerId}`;
    const STORAGE_PRICE_ALERTS = `buildingStory.phonePriceAlerts.${phonePlayerId}`;
    const STORAGE_STOCK_HIT_LOG = `buildingStory.phoneStockHitLog.${phonePlayerId}`;
    const STORAGE_PROACTIVE_SENT = `buildingStory.phoneProactiveSent.${phonePlayerId}`;
    const STORAGE_CONTACT_SEEN = `buildingStory.phoneContactSeen.${phonePlayerId}`;
    const STORAGE_DM_UNREAD = `buildingStory.phoneDmUnread.${phonePlayerId}`;
    const STORAGE_GROUP_SEEN = `buildingStory.phoneGroupSeen.${phonePlayerId}`;
    const SESSION_PHONE_VIEW = `buildingStory.phoneView.${phonePlayerId}`;
    const SESSION_PENDING_BUILDING_JUMP = `buildingStory.phoneBuildingJump.${phonePlayerId}`;

    const appbar = phoneShell.querySelector("[data-phone-appbar]");
    const headerTitle = phoneShell.querySelector("[data-phone-header-title]");
    const topicLabel = phoneShell.querySelector("[data-phone-topic-label]");
    const chatScroll = phoneShell.querySelector("[data-phone-chat-scroll]");
    const welcomeArea = phoneShell.querySelector("[data-phone-welcome-area]");
    const liveReplies = phoneShell.querySelector("[data-phone-live-replies]");
    const threads = [...phoneShell.querySelectorAll("[data-phone-thread-index]")];
    const apps = [...phoneShell.querySelectorAll("[data-phone-app]")];
    const dockBtns = [...phoneShell.querySelectorAll("[data-phone-dock-btn]")];
    const alertTabs = [...phoneShell.querySelectorAll("[data-phone-alert-tab]")];
    const alertPanes = [...phoneShell.querySelectorAll("[data-phone-alert-pane]")];
    const dndBtn = phoneShell.querySelector("[data-phone-dnd-toggle]");
    const skinBtns = [...phoneShell.querySelectorAll("[data-phone-skin-pick]")];
    const wallpaperGrid = phoneShell.querySelector("[data-phone-wallpaper-grid]");
    const WALLPAPER_CATALOG = [
        { key: "default", name: "저녁 하늘", cond: "기본 제공" },
        { key: "cheongju-sunset", name: "청주 노을", cond: "건물 1채 보유" },
        { key: "yeouido-neon", name: "여의도 증권가", cond: "주식 계좌 해금" },
        { key: "seoul-skyline", name: "서울 야경", cond: "총자산 50억 달성" },
        { key: "ai-datacenter", name: "AI 데이터센터", cond: "기업 운영 개시" },
        { key: "aurora-ceo", name: "CEO 오로라", cond: "총자산 500억 또는 상장" }
    ];
    const wallpaperUnlocked = new Map(
        (phoneShell.dataset.phoneWallpapers || "default:1").split(",").map((pair) => {
            const [k, v] = pair.split(":");
            return [k, v === "1"];
        })
    );
    const wallpaperBtns = [];
    if (wallpaperGrid) {
        wallpaperGrid.replaceChildren();
        WALLPAPER_CATALOG.forEach((wp) => {
            const unlocked = wp.key === "default" || wallpaperUnlocked.get(wp.key) === true;
            const btn = document.createElement("button");
            btn.type = "button";
            btn.className = "phone-skin-card";
            btn.disabled = !unlocked;
            btn.dataset.phoneWallpaperPick = wp.key;
            const swatch = document.createElement("i");
            swatch.className = `phone-wall-swatch is-${wp.key}`;
            const strong = document.createElement("strong");
            strong.textContent = wp.name;
            const small = document.createElement("small");
            small.textContent = unlocked ? "적용 가능" : wp.cond;
            btn.append(swatch, strong, small);
            wallpaperGrid.append(btn);
            wallpaperBtns.push(btn);
        });
    }
    const folderPopover = phoneShell.querySelector("[data-phone-folder]");
    const pushToast = document.querySelector("[data-phone-push-preview]");
    let securitiesQuotes = null;
    let securitiesLoaded = false;
    let securitiesLoading = false;
    let chatUiReady = false;
    let activePhoneApp = "home";
    const phoneRecords = initPhoneRecords(phoneShell, {
        playerKey: document.body.dataset.shortcutPlayer || document.body.dataset.achievementPlayer || "default"
    });

    const isDnd = () => {
        try { return window.localStorage.getItem(STORAGE_DND) === "1"; } catch { return false; }
    };
    const safeTick = () => {
        if (!isDnd() && typeof playCompanyStampSound === "function") playCompanyStampSound("tick");
    };

    const companyOp = phoneShell.dataset.phoneCompanyOp === "true";
    const playerEmployed = phoneShell.dataset.phoneEmployed !== "false";
    const matchesEmployment = (item) => !(item?.employedOnly && !playerEmployed) && !(item?.retiredOnly && playerEmployed);
    const groupChatTitle = headerTitle?.textContent?.trim() || (companyOp ? "비서실 단체방" : "부동산·투자 단체방");
    const appTitles = {
        home: "홈",
        chat: "문자",
        approvals: "알림함",
        company: "오늘의 회사",
        securities: "증권 감시",
        realestate: "내 건물 관리",
        interview: companyOp ? "기자 긴급 인터뷰" : "스페셜 인터뷰",
        showcase: "성과 쇼케이스",
        calendar: "캘린더",
        wallet: "내 지갑",
        settings: "설정"
    };
    let currentThreadIdx = 0;

    // 1) 저장된 위치 · 스킨 · 방해금지 · 마지막 알림 탭 복원
    const clampPosition = (left, top) => {
        const vw = document.documentElement?.clientWidth || window.innerWidth;
        const vh = document.documentElement?.clientHeight || window.innerHeight;
        const w = phoneShell.offsetWidth || 372;
        const h = phoneShell.offsetHeight || 684;
        return {
            left: Math.max(10, Math.min(Math.max(10, vw - w - 10), left)),
            top: Math.max(10, Math.min(Math.max(10, vh - h - 10), top))
        };
    };
    const applySavedPos = () => {
        try {
            const raw = window.localStorage.getItem(STORAGE_POS);
            if (!raw) return;
            const pos = JSON.parse(raw);
            if (typeof pos.left === "number" && typeof pos.top === "number") {
                const c = clampPosition(pos.left, pos.top);
                phoneShell.style.left = `${c.left}px`;
                phoneShell.style.top = `${c.top}px`;
                phoneShell.style.right = "auto";
                phoneShell.style.bottom = "auto";
            }
        } catch {}
    };
    const applySkin = (skinKey, persist = true) => {
        const btn = skinBtns.find((b) => b.dataset.phoneSkinPick === skinKey && !b.disabled);
        const resolved = btn ? skinKey : "midnight";
        phoneShell.dataset.phoneSkin = resolved;
        skinBtns.forEach((b) => b.classList.toggle("is-selected", b.dataset.phoneSkinPick === resolved));
        if (persist && btn) {
            try { window.localStorage.setItem(STORAGE_SKIN, resolved); } catch {}
        }
    };
    try { applySkin(window.localStorage.getItem(STORAGE_SKIN) || "midnight", false); } catch { applySkin("midnight", false); }
    const applyWallpaper = (wallKey, persist = true) => {
        const btn = wallpaperBtns.find((b) => b.dataset.phoneWallpaperPick === wallKey && !b.disabled);
        const resolved = btn ? wallKey : "default";
        phoneShell.dataset.phoneWallpaper = resolved;
        wallpaperBtns.forEach((b) => b.classList.toggle("is-selected", b.dataset.phoneWallpaperPick === resolved));
        if (persist && btn) {
            try { window.localStorage.setItem(STORAGE_WALLPAPER, resolved); } catch {}
        }
    };
    try { applyWallpaper(window.localStorage.getItem(STORAGE_WALLPAPER) || "default", false); } catch { applyWallpaper("default", false); }

    const syncDndUi = () => {
        const on = isDnd();
        if (dndBtn) {
            dndBtn.textContent = on ? "ON" : "OFF";
            dndBtn.classList.toggle("is-on", on);
        }
    };
    syncDndUi();

    const switchAlertTab = (tabKey, persist = true) => {
        const valid = ["realestate", "stock", "company"].includes(tabKey) ? tabKey : (companyOp ? "company" : "realestate");
        alertTabs.forEach((t) => t.classList.toggle("is-active", t.dataset.phoneAlertTab === valid));
        alertPanes.forEach((p) => { p.hidden = p.dataset.phoneAlertPane !== valid; });
        if (persist) {
            try { window.localStorage.setItem(STORAGE_TAB, valid); } catch {}
        }
    };
    try {
        switchAlertTab(window.localStorage.getItem(STORAGE_TAB) || (companyOp ? "company" : "realestate"), false);
    } catch {
        switchAlertTab(companyOp ? "company" : "realestate", false);
    }

    // 2) 화면 전환 (홈 ↔ 앱)
    const switchPhoneApp = (appKey, optAlertTab, silent = false) => {
        const target = apps.some((a) => a.dataset.phoneApp === appKey) ? appKey : "home";
        activePhoneApp = target;
        phoneShell.dataset.phoneScreen = target;
        if (target !== "chat") {
            const headerAvatar = phoneShell.querySelector(".company-phone-header-avatar");
            const headerEmoji = phoneShell.querySelector(".company-phone-header-emoji");
            if (headerAvatar) headerAvatar.hidden = true;
            if (headerEmoji) headerEmoji.hidden = true;
            if (chatUiReady) {
                clearReplyTimers();
                closeGiftDrawerFn();
                chatStreaming = false;
                setDmStreamingFn(false);
                hideDmTyping();
                setDmQuickDisabled(false);
                if (continueBtn) {
                    continueBtn.disabled = false;
                    continueBtn.textContent = chatContinueDefault;
                }
            }
        }
        if (folderPopover) folderPopover.hidden = true;
        apps.forEach((sec) => { sec.hidden = sec.dataset.phoneApp !== target; });
        if (appbar) appbar.hidden = target === "home";
        dockBtns.forEach((btn) => btn.classList.toggle("is-active", btn.dataset.phoneDockBtn === target));
        if (headerTitle && appTitles[target]) headerTitle.textContent = appTitles[target];
        if (target === "approvals") {
            if (optAlertTab) switchAlertTab(optAlertTab, true);
            else {
                try { switchAlertTab(window.localStorage.getItem(STORAGE_TAB) || (companyOp ? "company" : "realestate"), false); } catch {}
            }
        }
        if (target !== "showcase") {
            phoneRecords.onLeaveShowcase();
        }
        if (target === "securities") {
            loadPhoneSecurities(true);
        }
        if (target === "showcase") {
            phoneRecords.onOpenShowcase(silent);
        }
        if (target === "chat" && chatUiReady) {
            showChatInbox();
        }
        if (!silent) safeTick();
    };

    const openPhone = (appKey = "home", optAlertTab = "", silent = false) => {
        phoneShell.hidden = false;
        applySavedPos();
        switchPhoneApp(appKey, optAlertTab, silent);
        window.requestAnimationFrame(() => phoneShell.classList.add("is-open"));
        if (pushToast) {
            pushToast.classList.remove("is-show");
            pushToast.hidden = true;
        }
    };
    const closePhone = () => {
        phoneRecords.onClosePhone();
        if (chatUiReady) {
            clearReplyTimers();
            closeGiftDrawerFn();
            chatStreaming = false;
            setDmStreamingFn(false);
            hideDmTyping();
            setDmQuickDisabled(false);
            if (continueBtn) {
                continueBtn.disabled = false;
                continueBtn.textContent = chatContinueDefault;
            }
        }
        phoneShell.classList.remove("is-open");
        window.setTimeout(() => { phoneShell.hidden = true; }, 180);
    };

    phoneOpenBtn.addEventListener("click", () => {
        if (phoneShell.hidden) openPhone("home");
        else closePhone();
    });
    phoneShell.querySelectorAll("[data-company-phone-close], [data-company-phone-close-on-click]").forEach((btn) => {
        btn.addEventListener("click", closePhone);
    });
    phoneShell.querySelectorAll("[data-phone-go-home]").forEach((btn) => {
        btn.addEventListener("click", () => {
            if (btn.classList.contains("company-phone-back") && chatUiReady && activePhoneApp === "chat"
                    && chatConversation && !chatConversation.hidden) {
                showChatInbox();
                return;
            }
            switchPhoneApp("home");
        });
    });
    phoneShell.querySelectorAll("[data-phone-open-app]").forEach((btn) => {
        btn.addEventListener("click", () => switchPhoneApp(btn.dataset.phoneOpenApp, btn.dataset.phoneOpenTab || ""));
    });
    phoneShell.querySelectorAll("[data-phone-jump-app]").forEach((btn) => {
        btn.addEventListener("click", () => switchPhoneApp(btn.dataset.phoneJumpApp, btn.dataset.phoneJumpTab || ""));
    });
    dockBtns.forEach((btn) => {
        btn.addEventListener("click", () => switchPhoneApp(btn.dataset.phoneDockBtn));
    });
    phoneShell.querySelectorAll("[data-phone-open-folder]").forEach((btn) => {
        btn.addEventListener("click", () => {
            if (folderPopover) folderPopover.hidden = !folderPopover.hidden;
        });
    });
    folderPopover?.querySelector("[data-phone-folder-close]")?.addEventListener("click", () => {
        folderPopover.hidden = true;
    });
    alertTabs.forEach((btn) => {
        btn.addEventListener("click", () => {
            switchAlertTab(btn.dataset.phoneAlertTab, true);
            safeTick();
        });
    });
    dndBtn?.addEventListener("click", () => {
        try { window.localStorage.setItem(STORAGE_DND, isDnd() ? "0" : "1"); } catch {}
        syncDndUi();
    });
    phoneShell.querySelector("[data-phone-reset-pos]")?.addEventListener("click", () => {
        try { window.localStorage.removeItem(STORAGE_POS); } catch {}
        phoneShell.style.left = "";
        phoneShell.style.top = "";
        phoneShell.style.right = "";
        phoneShell.style.bottom = "";
        safeTick();
    });
    skinBtns.forEach((btn) => {
        btn.addEventListener("click", () => {
            if (btn.disabled) return;
            applySkin(btn.dataset.phoneSkinPick);
            safeTick();
        });
    });
    wallpaperBtns.forEach((btn) => {
        btn.addEventListener("click", () => {
            if (btn.disabled) return;
            applyWallpaper(btn.dataset.phoneWallpaperPick);
            safeTick();
        });
    });
    document.addEventListener("keydown", (event) => {
        if (event.key !== "Escape" || phoneShell.hidden || event.defaultPrevented) return;
        // 이벤트 창이 휴대폰 위에 떠 있을 때 누른 Esc로 뒤의 휴대폰이 닫히지 않게 한다.
        if (document.querySelector(".event-modal-backdrop:not([hidden])")) return;
        const openDrawer = phoneShell.querySelector("[data-phone-gift-drawer]:not([hidden])");
        if (openDrawer) {
            closeGiftDrawerFn();
            return;
        }
        closePhone();
    });

    // 3) 자유 드래그 이동 (상태바/앱바 핸들)
    let dragState = null;
    phoneShell.querySelectorAll("[data-phone-drag-handle]").forEach((handle) => {
        handle.addEventListener("pointerdown", (e) => {
            if (e.target.closest("button")) return;
            const rect = phoneShell.getBoundingClientRect();
            dragState = { dx: e.clientX - rect.left, dy: e.clientY - rect.top };
            phoneShell.classList.add("is-dragging");
            handle.setPointerCapture?.(e.pointerId);
        });
    });
    window.addEventListener("pointermove", (e) => {
        if (!dragState) return;
        const c = clampPosition(e.clientX - dragState.dx, e.clientY - dragState.dy);
        phoneShell.style.left = `${c.left}px`;
        phoneShell.style.top = `${c.top}px`;
        phoneShell.style.right = "auto";
        phoneShell.style.bottom = "auto";
    });
    const finishDrag = () => {
        if (!dragState) return;
        dragState = null;
        phoneShell.classList.remove("is-dragging");
        const rect = phoneShell.getBoundingClientRect();
        const c = clampPosition(rect.left, rect.top);
        phoneShell.style.left = `${c.left}px`;
        phoneShell.style.top = `${c.top}px`;
        try { window.localStorage.setItem(STORAGE_POS, JSON.stringify({ left: Math.round(c.left), top: Math.round(c.top) })); } catch {}
    };
    window.addEventListener("pointerup", finishDrag);
    window.addEventListener("pointercancel", finishDrag);
    phoneShell.querySelectorAll("[data-phone-drag-handle]").forEach((handle) => {
        handle.addEventListener("lostpointercapture", finishDrag);
    });
    window.addEventListener("resize", () => {
        if (!phoneShell.hidden && phoneShell.style.left) {
            const rect = phoneShell.getBoundingClientRect();
            const c = clampPosition(rect.left, rect.top);
            phoneShell.style.left = `${c.left}px`;
            phoneShell.style.top = `${c.top}px`;
        }
    });

    let closeGiftDrawerFn = () => {};
    let setDmStreamingFn = () => {};
    // 4) 비서 로스터 + 합류 전 연락처 + 신규 비서 입장 환영 연출
    const secRoster = {};
    phoneShell.querySelectorAll("[data-phone-sec-roster] [data-sec-key]").forEach((el) => {
        secRoster[el.dataset.secKey] = {
            name: el.dataset.secName || "",
            avatar: el.dataset.secAvatar || `/images/secretaries/${el.dataset.secKey}.png`,
            role: el.dataset.secRole || ""
        };
    });
    const currentMembers = (phoneShell.dataset.phoneMembers || "").split(",").filter(Boolean);
    const currentMemberSet = new Set(currentMembers);
    const isContactSeen = (key) => {
        try { return (window.localStorage.getItem(STORAGE_CONTACT_SEEN) || "").split(",").includes(key); } catch { return false; }
    };
    const markContactSeen = (key) => {
        try {
            const seen = (window.localStorage.getItem(STORAGE_CONTACT_SEEN) || "").split(",").filter((k) => k && k !== key);
            window.localStorage.setItem(STORAGE_CONTACT_SEEN, [...seen, key].join(","));
        } catch {}
    };
    const phoneContactsList = [];
    const phoneContactMap = {};
    phoneShell.querySelectorAll("[data-phone-contacts] [data-contact-key]").forEach((el) => {
        const key = el.dataset.contactKey || "";
        if (!key || currentMemberSet.has(key)) return;
        const contact = {
            key,
            name: el.dataset.contactName || key,
            avatar: el.dataset.contactAvatar || `/images/secretaries/${key}.png`,
            status: el.dataset.contactStatus || "아직 합류 전",
            preview: el.dataset.contactPreview || "아직 나눈 문자가 없습니다",
            unread: el.dataset.contactUnread === "true" && !isContactSeen(key)
        };
        phoneContactsList.push(contact);
        phoneContactMap[key] = contact;
    });
    const getChatPerson = (key) => {
        if (secRoster[key]) {
            return { key, ...secRoster[key], joined: true };
        }
        if (phoneContactMap[key]) {
            const c = phoneContactMap[key];
            return { key, name: c.name, avatar: c.avatar, role: c.status, joined: false, contact: c };
        }
        return { key, name: "비서", avatar: `/images/secretaries/${key}.png`, role: "", joined: false };
    };
    const phonePreviewMap = {};
    phoneShell.querySelectorAll("[data-phone-previews] [data-preview-key]").forEach((el) => {
        const key = el.dataset.previewKey || "";
        const text = el.dataset.previewText || "";
        if (key && text) {
            phonePreviewMap[key] = { text, day: Number(el.dataset.previewDay) || 0 };
        }
    });
    const phoneCelebrationMap = {};
    phoneShell.querySelectorAll("[data-phone-celebrations] [data-c-key]").forEach((el) => {
        const key = el.dataset.cKey || "";
        const id = el.dataset.cId || "";
        const title = el.dataset.cTitle || "";
        const daysLeft = Number(el.dataset.cDays) || 0;
        if (key && id && title) {
            phoneCelebrationMap[key] = { id, title, daysLeft };
        }
    });
    const readSeenCelebrations = () => {
        try {
            const raw = JSON.parse(window.localStorage.getItem(STORAGE_CELEBRATION_SEEN) || "[]");
            return new Set(Array.isArray(raw) ? raw.filter((v) => typeof v === "string") : []);
        } catch { return new Set(); }
    };
    const isCelebrationUnread = (key) => {
        const c = phoneCelebrationMap[key];
        return !!c && !readSeenCelebrations().has(`${key}:${c.id}`);
    };
    const markCelebrationSeen = (key) => {
        const c = phoneCelebrationMap[key];
        if (!c) return false;
        const token = `${key}:${c.id}`;
        const seen = readSeenCelebrations();
        if (seen.has(token)) return false;
        seen.add(token);
        try { window.localStorage.setItem(STORAGE_CELEBRATION_SEEN, JSON.stringify([...seen].slice(-48))); } catch {}
        return true;
    };
    const unreadCelebrationCount = () => Object.keys(phoneCelebrationMap)
        .reduce((sum, key) => sum + (isCelebrationUnread(key) ? 1 : 0), 0);
    const formatCelebrationTag = (c) => (c.daysLeft <= 1 ? `${c.title} · 오늘까지` : `${c.title} · ${c.daysLeft}일 남음`);

    const phoneWelcomesList = [...phoneShell.querySelectorAll("[data-phone-welcomes] > [data-welcome-key]")]
        .map((el) => ({
            key: el.dataset.welcomeKey || "",
            name: el.dataset.welcomeName || "",
            day: Number(el.dataset.welcomeDay) || 0,
            id: `${el.dataset.welcomeKey || ""}:${el.dataset.welcomeDay || "0"}`,
            lines: [...el.querySelectorAll("[data-line-key]")].map((lineEl) => ({
                key: lineEl.dataset.lineKey || "",
                text: lineEl.dataset.lineText || ""
            })).filter((line) => line.text)
        }))
        .filter((w) => w.key && w.lines.length > 0);
    const readSeenWelcomes = () => {
        try {
            const raw = JSON.parse(window.localStorage.getItem(STORAGE_WELCOME_SEEN) || "[]");
            return new Set(Array.isArray(raw) ? raw.filter((v) => typeof v === "string") : []);
        } catch { return new Set(); }
    };
    const unreadWelcomes = () => {
        if (phoneWelcomesList.length === 0) return [];
        const seen = readSeenWelcomes();
        return phoneWelcomesList.filter((w) => !seen.has(w.id));
    };
    const hasUnreadGroupWelcome = () => unreadWelcomes().length > 0;
    const markGroupWelcomesSeen = () => {
        if (phoneWelcomesList.length === 0) return;
        const seen = readSeenWelcomes();
        let changed = false;
        phoneWelcomesList.forEach((w) => {
            if (!seen.has(w.id)) {
                seen.add(w.id);
                changed = true;
            }
        });
        if (changed) {
            try { window.localStorage.setItem(STORAGE_WELCOME_SEEN, JSON.stringify([...seen].slice(-24))); } catch {}
            syncPhoneBadgesFn();
        }
    };
    const createWelcomeBubble = (secKey, text) => {
        const info = getChatPerson(secKey);
        const art = document.createElement("article");
        art.className = "company-phone-msg";
        const img = document.createElement("img");
        img.className = "company-phone-msg-avatar";
        img.src = info.avatar || `/images/secretaries/${secKey}.png`;
        img.alt = info.name || "비서";
        const body = document.createElement("div");
        body.className = "company-phone-msg-body";
        const meta = document.createElement("div");
        meta.className = "company-phone-msg-meta";
        const strong = document.createElement("strong");
        strong.textContent = info.name || "비서";
        const span = document.createElement("span");
        span.textContent = info.role || "";
        meta.append(strong, span);
        const row = document.createElement("div");
        row.className = "company-phone-bubble-row";
        const p = document.createElement("p");
        p.className = "company-phone-bubble";
        p.textContent = text;
        row.append(p);
        body.append(meta, row);
        art.append(img, body);
        return art;
    };
    const appendWelcomeBlockImmediate = (welcome) => {
        if (!welcomeArea) return;
        const notice = document.createElement("div");
        notice.className = "phone-system-notice";
        notice.textContent = `${welcome.name} 님이 들어왔습니다`;
        welcomeArea.append(notice);
        welcome.lines.forEach((line) => {
            welcomeArea.append(createWelcomeBubble(line.key, line.text));
        });
    };
    const renderWelcomeAreaOnOpen = () => {
        if (!welcomeArea) return false;
        welcomeArea.replaceChildren();
        if (phoneWelcomesList.length === 0) return false;
        const seen = readSeenWelcomes();
        const seenList = phoneWelcomesList.filter((w) => seen.has(w.id));
        const unseenList = phoneWelcomesList.filter((w) => !seen.has(w.id));
        seenList.forEach(appendWelcomeBlockImmediate);
        if (unseenList.length === 0) return false;
        markGroupWelcomesSeen();
        const queue = [];
        unseenList.forEach((welcome) => {
            queue.push({ type: "notice", text: `${welcome.name} 님이 들어왔습니다` });
            welcome.lines.forEach((line) => {
                queue.push({ type: "line", key: line.key, text: line.text });
            });
        });
        const scrollWelcomeIntoView = () => {
            if (!chatScroll) return;
            chatScroll.scrollTop = Math.max(0, welcomeArea.offsetTop + welcomeArea.scrollHeight - chatScroll.clientHeight + 24);
        };
        const showWelcomeTyping = (speakerName) => {
            welcomeArea.querySelector("[data-phone-welcome-typing]")?.remove();
            const el = document.createElement("div");
            el.className = "phone-typing-indicator";
            el.dataset.phoneWelcomeTyping = "1";
            const label = document.createElement("span");
            label.textContent = `${speakerName || "비서"} 님이 입력 중`;
            const dots = document.createElement("i");
            dots.className = "phone-typing-dots";
            dots.append(document.createElement("b"), document.createElement("b"), document.createElement("b"));
            el.append(label, dots);
            welcomeArea.append(el);
            scrollWelcomeIntoView();
        };
        let stepIdx = 0;
        const step = () => {
            if (stepIdx >= queue.length) {
                welcomeArea.querySelector("[data-phone-welcome-typing]")?.remove();
                return;
            }
            const item = queue[stepIdx++];
            if (item.type === "notice") {
                const notice = document.createElement("div");
                notice.className = "phone-system-notice";
                notice.textContent = item.text;
                welcomeArea.append(notice);
                scrollWelcomeIntoView();
                scheduleReply(step, 280);
                return;
            }
            const speaker = getChatPerson(item.key);
            showWelcomeTyping(speaker.name);
            scheduleReply(() => {
                welcomeArea.querySelector("[data-phone-welcome-typing]")?.remove();
                welcomeArea.append(createWelcomeBubble(item.key, item.text));
                scrollWelcomeIntoView();
                safeTick();
                scheduleReply(step, 340);
            }, 680);
        };
        step();
        return true;
    };

    // 4-2) 사용자 PC 실시간 시계 동기화 (상태바 · 홈 화면 시계)
    const syncPhonePcClock = () => {
        const now = new Date();
        const h24 = now.getHours();
        const ampm = h24 < 12 ? "오전" : "오후";
        const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
        const mm = String(now.getMinutes()).padStart(2, "0");
        const formatted = `${ampm} ${h12}:${mm}`;
        phoneShell.querySelectorAll("[data-phone-clock]").forEach((el) => {
            el.textContent = formatted;
        });
    };
    syncPhonePcClock();
    window.setInterval(syncPhonePcClock, 15000);

    // 5) 단체방 스레드 넘기기 + 실용 퀵 질문 · 감성 빠른 답장 (100% textContent · 읽음/입력중/리액션 손맛)
    let activeReplyTimers = [];
    // 아직 오지 않은 단체방 답장. 화면을 새로 그려도 남은 답장을 마저 받는다.
    let groupQueue = [];
    const takeFromGroupQueue = (item) => { groupQueue = groupQueue.filter((queued) => queued !== item); };
    const clearReplyTimers = () => {
        activeReplyTimers.forEach((id) => window.clearTimeout(id));
        activeReplyTimers = [];
        groupQueue = [];
        liveReplies?.querySelector("[data-phone-typing]")?.remove();
        welcomeArea?.querySelector("[data-phone-welcome-typing]")?.remove();
    };
    const scheduleReply = (fn, delay) => {
        const id = window.setTimeout(fn, delay);
        activeReplyTimers.push(id);
        return id;
    };
    /** 맨 아래를 보고 있을 때만 새 말풍선을 따라 내려간다. 위쪽을 읽는 중이면 읽던 자리를 지킨다. */
    const appendToChat = (parent, node, follow = false) => {
        const toBottom = chatScroll && (follow || isAtBottom(chatScroll));
        parent.append(node);
        if (toBottom) chatScroll.scrollTop = chatScroll.scrollHeight;
    };
    const showTypingIndicator = (speakerName) => {
        if (!liveReplies) return;
        let el = liveReplies.querySelector("[data-phone-typing]");
        if (!el) {
            el = document.createElement("div");
            el.className = "phone-typing-indicator";
            el.dataset.phoneTyping = "1";
            const label = document.createElement("span");
            const dots = document.createElement("i");
            dots.className = "phone-typing-dots";
            dots.append(document.createElement("b"), document.createElement("b"), document.createElement("b"));
            el.append(label, dots);
        }
        const labelEl = el.querySelector("span");
        if (labelEl) labelEl.textContent = `${speakerName || "비서"} 님이 입력 중`;
        appendToChat(liveReplies, el);
    };
    const hideTypingIndicator = () => {
        liveReplies?.querySelector("[data-phone-typing]")?.remove();
    };
    const appendReactions = (bubbleBody, replyKey, memberCount) => {
        if (!bubbleBody || memberCount <= 0) return;
        const presets = {
            COFFEE: [["☕", Math.min(memberCount, 3)], ["🔥", Math.min(memberCount, 2)]],
            DINNER: [["🍖", Math.min(memberCount, 3)], ["😍", Math.min(memberCount, 2)]],
            URGENT: [["🫡", Math.min(memberCount, 2)]],
            ASSETS: [["📊", Math.min(memberCount, 2)]]
        };
        const items = presets[replyKey];
        if (!items || items.length === 0) return;
        const bar = document.createElement("div");
        bar.className = "phone-msg-reactions";
        items.forEach(([emoji, baseCount]) => {
            const chip = document.createElement("button");
            chip.type = "button";
            chip.className = "phone-react-chip";
            chip.dataset.baseCount = String(baseCount);
            chip.dataset.emoji = emoji;
            chip.textContent = `${emoji} ${baseCount}`;
            bar.append(chip);
        });
        appendToChat(bubbleBody, bar);
    };

    const appendChatDivider = (label) => {
        if (!liveReplies) return;
        const div = document.createElement("div");
        div.className = "phone-chat-divider";
        const span = document.createElement("span");
        span.textContent = label || "새 화제";
        div.append(span);
        appendToChat(liveReplies, div);
    };

    const continueBtn = phoneShell.querySelector("[data-phone-chat-continue]");
    const chatStarterLines = PHONE_GROUP_STARTERS;
    let starterSeq = 0;
    let chatStreaming = false;
    const chatContinueDefault = continueBtn?.textContent || "요즘 다들 어때?";

    // 5-b) 문자 앱: 단체방 + 비서별 1:1 대화 목록
    const chatApp = phoneShell.querySelector('[data-phone-app="chat"]');
    const chatInbox = document.createElement("div");
    chatInbox.className = "phone-chat-inbox";
    chatInbox.dataset.phoneChatInbox = "1";
    const chatConversation = document.createElement("div");
    chatConversation.className = "phone-chat-conversation";
    chatConversation.dataset.phoneChatConversation = "1";
    chatConversation.hidden = true;
    const groupPane = document.createElement("div");
    groupPane.className = "phone-chat-group-pane";
    const dmPane = document.createElement("div");
    dmPane.className = "phone-chat-dm-pane";
    dmPane.hidden = true;
    [...chatApp.children].forEach((child) => groupPane.append(child));
    chatConversation.append(groupPane, dmPane);
    chatApp.append(chatInbox, chatConversation);

    const dmHead = document.createElement("div");
    dmHead.className = "phone-chat-dm-head";
    const dmRole = document.createElement("span");
    dmRole.className = "phone-chat-dm-role";
    const dmHeadRight = document.createElement("div");
    dmHeadRight.className = "phone-chat-dm-head-right";
    const dmAffinity = document.createElement("span");
    dmAffinity.className = "phone-dm-affinity";
    dmAffinity.hidden = true;
    const dmAffinityText = document.createElement("span");
    const dmAffinityBar = document.createElement("span");
    dmAffinityBar.className = "phone-dm-affinity-bar";
    const dmAffinityFill = document.createElement("i");
    dmAffinityBar.append(dmAffinityFill);
    dmAffinity.append(dmAffinityText, dmAffinityBar);
    const dmStatusPill = document.createElement("em");
    dmStatusPill.className = "phone-chat-dm-status";
    dmHeadRight.append(dmAffinity, dmStatusPill);
    dmHead.append(dmRole, dmHeadRight);
    const dmNotice = document.createElement("div");
    dmNotice.className = "phone-dm-notice";
    dmNotice.hidden = true;
    const dmScroll = document.createElement("div");
    dmScroll.className = "phone-chat-dm-scroll";
    const dmQuick = document.createElement("div");
    dmQuick.className = "company-phone-quick-replies phone-chat-dm-quick";
    const giftDrawer = document.createElement("div");
    giftDrawer.className = "phone-gift-drawer";
    giftDrawer.dataset.phoneGiftDrawer = "1";
    giftDrawer.hidden = true;
    const giftDrawerHead = document.createElement("div");
    giftDrawerHead.className = "phone-gift-drawer-head";
    const giftDrawerTitle = document.createElement("strong");
    giftDrawerTitle.textContent = "선물 고르기";
    const giftDrawerClose = document.createElement("button");
    giftDrawerClose.type = "button";
    giftDrawerClose.className = "phone-gift-drawer-close";
    giftDrawerClose.setAttribute("aria-label", "선물 서랍 닫기");
    giftDrawerClose.textContent = "×";
    giftDrawerHead.append(giftDrawerTitle, giftDrawerClose);
    const giftOptionsEl = document.createElement("div");
    giftOptionsEl.className = "phone-gift-options";
    const giftSendBtn = document.createElement("button");
    giftSendBtn.type = "button";
    giftSendBtn.className = "phone-gift-send-btn";
    giftSendBtn.disabled = true;
    giftSendBtn.textContent = "선물을 골라 주세요";
    giftDrawer.append(giftDrawerHead, giftOptionsEl, giftSendBtn);
    dmPane.append(dmHead, dmNotice, dmScroll, dmQuick, giftDrawer);

    const chatTokenContext = (key) => {
        const info = secRoster[key] || {};
        const role = info.role || "";
        const city = role.endsWith(" 담당") ? role.replace(/ 담당$/, "").trim() : "";
        return {
            honorific: companyOp ? "대표님" : "사장님",
            org: companyOp ? "회사" : "현장",
            cityPhrase: city ? city + " 쪽" : "우리 쪽",
            name: info.name || "비서"
        };
    };
    const fillChatTokens = (text, key) => {
        const ctx = chatTokenContext(key);
        return String(text || "").replace(/\{(\w+)\}/g, (match, token) => (token in ctx ? ctx[token] : match));
    };
    const phoneContextFlags = new Set(
        (phoneShell.dataset.phoneContextFlags || "").split(",").map((s) => s.trim()).filter(Boolean)
    );
    const matchesContext = (entry) => {
        if (!entry) return true;
        if (entry.requires) {
            const reqs = Array.isArray(entry.requires) ? entry.requires : [entry.requires];
            if (!reqs.every((f) => phoneContextFlags.has(f))) return false;
        }
        if (entry.forbids) {
            const forbs = Array.isArray(entry.forbids) ? entry.forbids : [entry.forbids];
            if (forbs.some((f) => phoneContextFlags.has(f))) return false;
        }
        return true;
    };
    const dmStorageBase = (key) => `buildingStory.phoneDm.${phonePlayerId}.${key}`;
    const currentDmStage = () => (companyOp ? "co" : "pre");
    const getDmList = (key, category, stage = currentDmStage()) => {
        if (category === "personal") return PHONE_DM_PERSONAL[key] || [];
        if (stage === "co") return PHONE_DM_EXCHANGES[key] || [];
        return PHONE_DM_PRECOMPANY[key] || PHONE_DM_EXCHANGES[key] || [];
    };
    const DM_ACTION_KINDS = new Set(["app", "city", "companyNav", "href"]);
    const isSafeDmHref = (value) => typeof value === "string"
            && value.startsWith("/") && !value.startsWith("//") && !value.includes("\\");
    const sanitizeDmActions = (actions) => (Array.isArray(actions) ? actions : [])
            .filter((act) => act && typeof act.label === "string" && typeof act.kind === "string"
                    && DM_ACTION_KINDS.has(act.kind) && typeof act.value === "string"
                    && (act.kind !== "href" || isSafeDmHref(act.value)))
            .map((act) => ({
                label: act.label,
                kind: act.kind,
                value: act.value,
                ...(typeof act.tab === "string" ? { tab: act.tab } : {})
            }));
    const readDmHistory = (key) => {
        try {
            const raw = window.localStorage.getItem(`${dmStorageBase(key)}.history`);
            if (raw) {
                const parsed = JSON.parse(raw);
                if (Array.isArray(parsed)) {
                    return parsed
                            .filter((entry) => entry && (
                                    (entry.c === "proactive" && typeof entry.her === "string")
                                    || (entry.c === "briefing" && typeof entry.me === "string" && typeof entry.her === "string")
                                    || ((entry.c === "work" || entry.c === "personal")
                                            && Number.isInteger(entry.i) && entry.i >= 0)
                            ))
                            .map((entry) => {
                                const stage = entry.s === "co" || entry.s === "pre" ? entry.s : currentDmStage();
                                const day = Number.isFinite(Number(entry.d)) ? Number(entry.d) : 0;
                                if (entry.c === "proactive") {
                                    return {
                                        c: "proactive",
                                        her: entry.her,
                                        actions: sanitizeDmActions(entry.actions),
                                        t: typeof entry.t === "string" ? entry.t : "보고",
                                        s: stage,
                                        d: day
                                    };
                                }
                                if (entry.c === "briefing") {
                                    return {
                                        c: "briefing",
                                        me: entry.me,
                                        her: entry.her,
                                        actions: sanitizeDmActions(entry.actions),
                                        s: stage,
                                        d: day
                                    };
                                }
                                return { c: entry.c, i: entry.i, s: stage, d: day };
                            });
                }
            }
            // 이전 버전의 카테고리별 진행 수를 순서 기록으로 옮긴다.
            const migrated = [];
            const stage = currentDmStage();
            ["work", "personal"].forEach((category) => {
                const count = Number(window.localStorage.getItem(`${dmStorageBase(key)}.${category}.progress`) || "0");
                if (Number.isFinite(count)) {
                    for (let i = 0; i < Math.min(200, Math.max(0, Math.floor(count))); i += 1) {
                        migrated.push({ c: category, i, s: stage });
                    }
                }
            });
            if (migrated.length > 0) {
                window.localStorage.setItem(`${dmStorageBase(key)}.history`, JSON.stringify(migrated));
            }
            return migrated;
        } catch { return []; }
    };
    const writeDmHistory = (key, history) => {
        try {
            window.localStorage.setItem(`${dmStorageBase(key)}.history`, JSON.stringify(history.slice(-200)));
        } catch {}
    };
    const submitPhoneCityJump = (city) => {
        if (!city) return;
        const form = document.createElement("form");
        form.method = "post";
        form.action = "/city";
        const input = document.createElement("input");
        input.type = "hidden";
        input.name = "city";
        input.value = city;
        form.append(input);
        document.body.append(form);
        form.requestSubmit();
    };
    const triggerCompanyNav = (target) => {
        if (!target) {
            moveToView("/main?view=company");
            return;
        }
        if (document.querySelector(".company-workspace")) {
            closePhone();
            document.dispatchEvent(new CustomEvent("company-navigate", { detail: target }));
            return;
        }
        try { window.sessionStorage.setItem("buildingStory.pendingCompanyNavTarget", target); } catch {}
        moveToView("/main?view=company");
    };
    const isSecretaryTalkReady = (key) => {
        if (!companyOp || !key) return false;
        return !!phoneShell.querySelector(`.phone-sec-profile[data-sec-key="${key}"] .phone-sec-talk.is-ready`);
    };
    const deptNavForSecretary = (key) => ({
        "secretary-1": "operations",
        "secretary-2": "development",
        "secretary-3": "sales",
        "secretary-4": "hr",
        "secretary-5": "finance",
        "secretary-6": "executive-office"
    }[key] || "executive-office");

    const readLivePhoneSnapshot = () => {
        const statMap = (appSelector) => {
            const map = {};
            phoneShell.querySelectorAll(`${appSelector} .phone-stat-grid > div`).forEach((el) => {
                const k = el.querySelector("span")?.textContent?.trim() || "";
                const v = el.querySelector("strong")?.textContent?.trim() || "";
                if (k) map[k] = v;
            });
            return map;
        };
        const reStats = statMap('[data-phone-app="realestate"]');
        const buildings = [...phoneShell.querySelectorAll('[data-phone-app="realestate"] .company-phone-card[data-phone-city-jump]')].map((el) => ({
            city: el.dataset.phoneCityJump || "",
            name: el.querySelector("strong")?.textContent?.trim() || "",
            status: el.querySelector("p")?.textContent?.trim() || "",
            detail: el.querySelector("small")?.textContent?.trim() || ""
        }));
        const coStats = statMap('[data-phone-app="company"]');
        const suspended = !!phoneShell.querySelector('[data-phone-app="company"] .company-phone-empty strong')?.textContent?.includes("운영중단");
        const interviewTitle = phoneShell.querySelector('[data-phone-app="company"] .phone-company-interview-card strong')?.textContent?.trim() || "";
        const interviewAvailable = interviewTitle.includes("도착");
        const approvals = [...phoneShell.querySelectorAll('[data-phone-alert-pane="company"] .company-phone-card')].map((el) => ({
            badge: el.querySelector(".company-phone-pill")?.textContent?.trim() || "",
            title: el.querySelector("strong")?.textContent?.trim() || "",
            detail: el.querySelector("p")?.textContent?.trim() || "",
            urgent: el.dataset.notifyUrgent === "1"
        }));
        const urgentApprovalsCount = approvals.filter((a) => a.urgent).length;
        const firstEventEl = phoneShell.querySelector('[data-phone-app="calendar"] .phone-cal-event');
        const nextEvent = firstEventEl ? {
            title: firstEventEl.querySelector("strong")?.textContent?.trim() || "",
            dday: firstEventEl.querySelector(".phone-cal-dday")?.textContent?.trim() || "",
            detail: firstEventEl.querySelector("p")?.textContent?.trim() || ""
        } : null;
        return {
            re: {
                owned: parseInt(reStats["보유"] || "0", 10) || 0,
                occupied: parseInt(reStats["임대 중"] || "0", 10) || 0,
                vacant: parseInt(reStats["공실"] || "0", 10) || 0,
                repair: parseInt(reStats["수리 요청"] || "0", 10) || 0,
                specialLease: parseInt(reStats["특별임대 제안"] || "0", 10) || 0,
                monthlyRent: reStats["월세"] || "0원",
                buildings
            },
            co: {
                cash: coStats["법인 현금"] || "0원",
                mrr: coStats["매달 구독 매출"] || "0원",
                stage: coStats["성장 단계"] || "-",
                ownership: coStats["내 지분"] || "0%",
                unpaid: coStats["미지급 정산"] || "0원",
                approvalsCount: approvals.length,
                urgentApprovalsCount,
                hqSummary: (phoneShell.dataset.phoneHqSummary || "").trim(),
                suspended,
                interviewAvailable,
                approvals
            },
            nextEvent,
            urgentText: phoneShell.dataset.phoneUrgent || "",
            assetText: phoneShell.dataset.phoneAsset || ""
        };
    };

    const dmBriefingSeqByKey = {};
    const dmLastBriefPreviewByKey = {};
    const buildLiveDmBriefing = (key) => {
        const snap = readLivePhoneSnapshot();
        const info = secRoster[key] || {};
        const role = info.role || "비서";
        const honorific = companyOp ? "대표님" : "사장님";
        const assignedCity = role.endsWith(" 담당") ? role.replace(/ 담당$/, "").trim() : "";
        const seq = (dmBriefingSeqByKey[key] || 0);
        dmBriefingSeqByKey[key] = seq + 1;

        if (!companyOp) {
            const { owned, vacant, repair, specialLease, monthlyRent, buildings } = snap.re;
            const cityBuildings = assignedCity ? buildings.filter((b) => b.city === assignedCity) : buildings;
            const urgentBld = cityBuildings.find((b) => b.status === "수리 요청" || b.status === "공실")
                || buildings.find((b) => b.status === "수리 요청" || b.status === "공실")
                || cityBuildings[0] || buildings[0];

            // 짝수 회차: 부동산 실현황 브리핑, 홀수 회차: 자산·다음 일정 브리핑
            if (seq % 2 === 1 && snap.nextEvent) {
                return {
                    me: "다가오는 일정이랑 자산 현황 알려 줘.",
                    her: `${honorific}, 가장 가까운 일정은 '${snap.nextEvent.title}'(${snap.nextEvent.dday})입니다. ${snap.assetText || `현재 월세 수입은 ${monthlyRent}입니다.`}`,
                    actions: [
                        { label: "캘린더 보기", kind: "app", value: "calendar" },
                        { label: "내 지갑 열기", kind: "app", value: "wallet" }
                    ]
                };
            }
            if (owned === 0) {
                return {
                    me: "지금 내 건물 현황 어때?",
                    her: `${honorific}, 아직 보유 중인 건물이 없습니다. 첫 건물을 매입하시면 공실·수리·월세 현황을 제가 바로 챙겨드릴게요!`,
                    actions: [{ label: "부동산 화면 이동 →", kind: "href", value: "/main?view=city" }]
                };
            }
            const prefix = !assignedCity
                ? `아직 담당 도시 배정 전이라 전체 건물 기준으로 정리해 드릴게요. `
                : (cityBuildings.length > 0 ? `${assignedCity} 보유 ${cityBuildings.length}채 포함 ` : `${assignedCity}엔 아직 보유 건물이 없어 전체 기준으로 보고드릴게요. `);
            const alertParts = [];
            if (repair > 0) alertParts.push(`수리 요청 ${repair}건`);
            if (vacant > 0) alertParts.push(`공실 ${vacant}채`);
            if (specialLease > 0) alertParts.push(`특별임대 제안 ${specialLease}건`);
            const statusMsg = alertParts.length > 0
                ? `지금 챙기실 건 ${alertParts.join(" · ")}입니다.`
                : `현재 공실·수리 요청 없이 전 채 깔끔하게 임대 중입니다!`;
            const focusMsg = urgentBld && (urgentBld.status === "수리 요청" || urgentBld.status === "공실")
                ? ` 가장 급한 곳은 [${urgentBld.city}] ${urgentBld.name}(${urgentBld.status})예요.`
                : "";
            const actions = [];
            if (urgentBld?.city) actions.push({ label: `${urgentBld.city} 바로가기 →`, kind: "city", value: urgentBld.city });
            actions.push({ label: "내 건물 관리", kind: "app", value: "realestate" });
            const creditInfo = (phoneShell.dataset.phoneCreditSummary || "").trim();
            const specInfo = (phoneShell.dataset.phoneSpecializedSummary || "").trim();
            const extraNotes = [];
            if (creditInfo) extraNotes.push(creditInfo);
            if (specInfo) extraNotes.push(`특화 인허가 ${specInfo}`);
            const extraText = extraNotes.length > 0 ? ` [${extraNotes.join(" · ")}]` : "";
            return {
                me: assignedCity ? `${assignedCity} 건물 현황 정리해 줄래?` : "현재 보유 건물·공실 현황 정리해 줄래?",
                her: `${honorific}, ${prefix}전체 ${owned}채(월세 ${monthlyRent}) 중 ${statusMsg}${focusMsg}${extraText}`,
                actions
            };
        }

        // 기업 운영 개시 후: 운영중단 최우선 안내
        if (snap.co.suspended) {
            return {
                me: "지금 회사 급한 상황 정리해 줘.",
                her: `${honorific}, 현재 법인이 운영중단 상태입니다! 미지급 정산 ${snap.co.unpaid}을 해결해야 정상 운영이 재개됩니다. 바로 재무 탭에서 유상증자를 진행해 주세요.`,
                actions: [
                    { label: "전략재무 이동 →", kind: "companyNav", value: "finance" },
                    { label: "회사 요약 보기", kind: "app", value: "company" }
                ]
            };
        }

        const talkReady = isSecretaryTalkReady(key);
        const deptNav = deptNavForSecretary(key);
        const diagSummary = (phoneShell.dataset.phoneDiagnosisSummary || "").trim();
        const diagTarget = (phoneShell.dataset.phoneDiagnosisTarget || "").trim();
        const diagOwnerKey = (() => {
            if (!diagSummary) return "";
            if (diagTarget === "operations" || diagTarget === "compute" || diagSummary.includes("운영팀") || diagSummary.includes("가동률") || diagSummary.includes("클라우드")) return "secretary-1";
            if (diagTarget === "development" || diagSummary.includes("기술부채") || diagSummary.includes("개발")) return "secretary-2";
            if (diagTarget === "sales" || diagSummary.includes("마케팅") || diagSummary.includes("영업")) return "secretary-3";
            if (diagTarget === "hr" || diagSummary.includes("인사") || diagSummary.includes("이탈")) return "secretary-4";
            if (diagTarget === "finance" || diagSummary.includes("현금") || diagSummary.includes("런웨이") || diagSummary.includes("재무")) return "secretary-5";
            return "secretary-6";
        })();
        const diagAppliesHere = !!diagSummary && (key === "secretary-6" || key === diagOwnerKey);
        const diagAction = (diagAppliesHere && diagTarget)
            ? [{ label: "진단 해결 화면 →", kind: "companyNav", value: diagTarget }]
            : [];
        const diagNote = diagAppliesHere ? ` [경영 진단: ${diagSummary}]` : "";
        const overloadList = snap.co.approvals.filter((a) => a.badge === "과부하");
        const talentAlert = snap.co.approvals.find((a) => a.badge === "인재");
        const refiAlert = snap.co.approvals.find((a) => a.badge === "차환");
        const dilemmaAlert = snap.co.approvals.find((a) => a.badge === "결재");
        const urgentCnt = snap.co.urgentApprovalsCount;
        const autoNote = (phoneShell.dataset.phoneAutoDepts || "").split(",").includes(deptNav)
            ? " 맡겨 주신 월간 업무는 남겨 둘 현금이 지켜지면 다음 1일에 급한 부서부터 회사 전체 2건까지 합니다." : "";
        const extraTalkAction = talkReady ? [{ label: "공식 전략 대화 →", kind: "companyNav", value: deptNav }] : [];
        const talkNote = autoNote + (talkReady ? " 이번 달 공식 전략 대화도 열려 있어요!" : "") + diagNote;

        // 홀수 회차: 사옥·글로벌 거점 + 다가오는 일정 브리핑 (매번 같은 1문장 반복 방지)
        if (seq % 2 === 1 && (snap.co.hqSummary || snap.nextEvent)) {
            const hqPart = snap.co.hqSummary ? `현재 사옥 현황은 [${snap.co.hqSummary}]입니다.` : "";
            const evPart = snap.nextEvent ? ` 다가오는 주요 일정은 '${snap.nextEvent.title}'(${snap.nextEvent.dday})이에요.` : "";
            const urgentPart = urgentCnt > 0 ? ` 긴급 결재 ${urgentCnt}건도 잊지 말고 챙겨주세요.` : " 현재 긴급 결재 건은 없어 여유롭게 전략을 세우실 수 있어요.";
            return {
                me: "사옥·글로벌 현황이랑 다가오는 일정 정리해 줘.",
                her: `${honorific}, ${hqPart}${evPart}${urgentPart}${talkNote}`,
                actions: [
                    ...diagAction,
                    { label: "사옥·거점 탭 →", kind: "href", value: "/main?view=headquarters" },
                    { label: "캘린더 보기", kind: "app", value: "calendar" },
                    ...extraTalkAction
                ]
            };
        }

        if (key === "secretary-1") {
            const opsOver = overloadList.find((a) => a.title.includes("서비스운영"));
            const opsTeamBottleneck = diagAppliesHere && diagSummary.includes("운영팀 병목");
            const cloudBottleneck = diagAppliesHere && !opsTeamBottleneck && (diagSummary.includes("클라우드") || diagSummary.includes("가동률"));
            const opsStatusText = opsOver
                ? `${opsOver.title}이 올라와 있어 증원 검토가 필요해요.`
                : (opsTeamBottleneck
                    ? "서비스운영팀 업무량 과부하는 없지만, 운영팀 처리한도가 막혀 증원이나 조직 자동화 승급이 먼저 필요해요."
                    : (cloudBottleneck
                        ? "서비스운영팀 업무량 과부하는 없지만, 클라우드 수용 한도가 포화 직전이라 상위 플랜이나 자체망 증설이 필요해요."
                        : "서비스운영팀 과부하·인프라 병목 경보 없이 안정적입니다."));
            const urgentText = urgentCnt > 0 ? `긴급 대기 결재는 ${urgentCnt}건입니다.` : "긴급 대기 결재는 없습니다.";
            return {
                me: "서비스운영 현황이랑 급한 이슈 보고해 줘.",
                her: `${honorific}, 현재 법인은 정상 가동 중이며 ${urgentText} ${opsStatusText}${talkNote}`,
                actions: [
                    ...diagAction,
                    { label: "결재 데스크 →", kind: "companyNav", value: "desk:issues" },
                    { label: "서비스운영팀 →", kind: "companyNav", value: "operations" },
                    ...extraTalkAction
                ]
            };
        }
        if (key === "secretary-2") {
            const devOver = overloadList.find((a) => a.title.includes("AI개발"));
            const devIssue = diagAppliesHere && (diagSummary.includes("기술부채") || diagSummary.includes("개발"));
            const devStatusText = devOver
                ? `${devOver.title}이 대기 중이라 인력 보강이 시급합니다.`
                : (devIssue
                    ? "AI개발팀 인력 가동률은 여유가 있지만 기술부채 관리가 필요한 시점입니다."
                    : "AI개발팀 가동률과 기술부채 모두 안정권입니다.");
            return {
                me: "AI개발팀 현황이랑 필요한 지원 알려 줘.",
                her: `${honorific}, 현재 기업 단계는 '${snap.co.stage}'입니다. ${devStatusText}${talkNote}`,
                actions: [
                    ...diagAction,
                    { label: "AI개발팀 →", kind: "companyNav", value: "development" },
                    { label: "결재 데스크 →", kind: "companyNav", value: "desk:issues" },
                    ...extraTalkAction
                ]
            };
        }
        if (key === "secretary-3") {
            const actions = [...diagAction];
            if (snap.co.interviewAvailable) actions.push({ label: "기자 인터뷰 응답 →", kind: "app", value: "interview" });
            actions.push({ label: "영업마케팅팀 →", kind: "companyNav", value: "sales" });
            if (talkReady) actions.push(...extraTalkAction);
            return {
                me: "매출 흐름이랑 언론·영업 현황 어때?",
                her: `${honorific}, 현재 매달 구독 매출은 ${snap.co.mrr}입니다! ${snap.co.interviewAvailable ? "긴급 기자 인터뷰 질의가 도착해 있어 응답하시면 브랜드·마케팅 효과를 바로 얻으실 수 있어요." : "이번 분기 기자 인터뷰는 완료된 상태입니다."}${talkNote}`,
                actions
            };
        }
        if (key === "secretary-4") {
            const msgParts = [];
            if (overloadList.length > 0) msgParts.push(`부서 과부하 증원 기안 ${overloadList.length}건`);
            if (talentAlert) msgParts.push(talentAlert.title);
            return {
                me: "인력 과부하나 핵심인재 이탈 위험 체크해 줘.",
                her: `${honorific}, ${msgParts.length > 0 ? msgParts.join(", ") + "이 확인되어 빠른 조치가 필요합니다." : "현재 과부하 증원 기안이나 핵심인재 이탈 경보 없이 조직이 안정적입니다."}${talkNote}`,
                actions: [
                    ...diagAction,
                    { label: "인사조직팀 →", kind: "companyNav", value: "hr" },
                    { label: "기업 알림함", kind: "app", value: "approvals", tab: "company" },
                    ...extraTalkAction
                ]
            };
        }
        if (key === "secretary-5") {
            const hqInline = snap.co.hqSummary ? ` (${snap.co.hqSummary})` : "";
            return {
                me: "법인 현금이랑 재무 현황 브리핑해 줘.",
                her: `${honorific}, 현재 법인 현금 ${snap.co.cash}, 매달 구독 매출 ${snap.co.mrr}, 내 지분 ${snap.co.ownership}, 미지급 정산 ${snap.co.unpaid}입니다${hqInline}. ${refiAlert ? refiAlert.title + "으로 월 이자를 절감할 수 있습니다." : "현재 차환 대기 채권은 없습니다."}${talkNote}`,
                actions: [
                    ...diagAction,
                    { label: "전략재무팀 →", kind: "companyNav", value: "finance" },
                    { label: "사옥 탭 →", kind: "href", value: "/main?view=headquarters" },
                    ...extraTalkAction
                ]
            };
        }
        // secretary-6 (총괄)
        const eventNote = snap.nextEvent ? ` 다음 주요 일정은 '${snap.nextEvent.title}'(${snap.nextEvent.dday})입니다.` : "";
        const cleanUrgent = snap.urgentText.replace(/^(대표님|사장님)[,!]?\s*/, "").trim();
        const urgentLead = urgentCnt > 0
            ? `긴급 결재 ${urgentCnt}건${dilemmaAlert ? "(경영 딜레마 포함)" : ""}이 대기 중입니다.`
            : "현재 긴급 대기 결재는 없습니다.";
        return {
            me: "오늘 대표로서 제일 먼저 챙길 일 요약해 줘.",
            her: `${honorific}, ${urgentLead}${cleanUrgent ? " " + cleanUrgent : ""}${eventNote}${talkNote}`,
            actions: [
                ...diagAction,
                { label: "기업 알림함", kind: "app", value: "approvals", tab: "company" },
                { label: "사옥 탭 →", kind: "href", value: "/main?view=headquarters" },
                ...extraTalkAction
            ]
        };
    };

    const appendDmBubble = (key, isMe, text, opts = {}) => {
        const art = document.createElement("article");
        art.className = isMe ? "company-phone-msg is-ceo" : "company-phone-msg";
        const info = getChatPerson(key);
        if (!isMe) {
            const img = document.createElement("img");
            img.className = "company-phone-msg-avatar";
            img.src = info.avatar || `/images/secretaries/${key}.png`;
            img.alt = info.name || "비서";
            art.append(img);
        }
        const body = document.createElement("div");
        body.className = "company-phone-msg-body";
        if (!isMe) {
            const meta = document.createElement("div");
            meta.className = "company-phone-msg-meta";
            const strong = document.createElement("strong");
            strong.textContent = info.name || "비서";
            const span = document.createElement("span");
            span.textContent = info.role || "";
            meta.append(strong, span);
            body.append(meta);
        }
        const row = document.createElement("div");
        row.className = "company-phone-bubble-row";
        if (opts.gift) {
            const card = document.createElement("div");
            card.className = "company-phone-bubble is-gift-bubble";
            if (opts.gift.image) {
                const img = document.createElement("img");
                img.className = "phone-gift-thumb";
                img.src = opts.gift.image;
                img.alt = opts.gift.name || "선물";
                img.addEventListener("error", () => { img.hidden = true; });
                card.append(img);
            }
            const nameEl = document.createElement("strong");
            nameEl.className = "phone-gift-bubble-name";
            nameEl.textContent = opts.gift.name || "선물";
            const subEl = document.createElement("span");
            subEl.className = "phone-gift-bubble-sub";
            subEl.textContent = "선물을 보냈습니다";
            card.append(nameEl, subEl);
            row.append(card);
        } else {
            const p = document.createElement("p");
            p.className = "company-phone-bubble";
            p.textContent = text || "";
            row.append(p);
        }
        let unreadEl = null;
        if (opts.unread || opts.timeText) {
            const metaStack = document.createElement("span");
            metaStack.className = "phone-bubble-meta-stack";
            if (isMe && opts.unread) {
                unreadEl = document.createElement("em");
                unreadEl.className = "phone-msg-unread";
                unreadEl.textContent = "1";
                metaStack.append(unreadEl);
            }
            if (opts.timeText) {
                const t = document.createElement("time");
                t.textContent = opts.timeText;
                metaStack.append(t);
            }
            row.append(metaStack);
        }
        body.append(row);
        if (!isMe && Array.isArray(opts.actions) && opts.actions.length > 0) {
            const actionBar = document.createElement("div");
            actionBar.className = "phone-dm-actions";
            opts.actions.forEach((act) => {
                const chip = document.createElement("button");
                chip.type = "button";
                chip.className = "phone-dm-action-chip";
                chip.textContent = act.label;
                chip.addEventListener("click", () => {
                    if (act.kind === "app") switchPhoneApp(act.value, act.tab || "");
                    else if (act.kind === "city") submitPhoneCityJump(act.value);
                    else if (act.kind === "companyNav") triggerCompanyNav(act.value);
                    else if (act.kind === "href" && isSafeDmHref(act.value)) moveToView(act.value);
                });
                actionBar.append(chip);
            });
            body.append(actionBar);
        }
        art.append(body);
        dmScroll.append(art);
        return { art, body, unreadEl };
    };
    let dmState = { key: "" };
    let dmStreaming = false;
    let dmLoadSeq = 0;
    let selectedGiftKey = null;
    let giftDrawerMode = "gift";
    const dmChatCache = {};
    const setDmQuickDisabled = (disabled) => {
        dmQuick.querySelectorAll("button").forEach((btn) => {
            if (disabled) {
                btn.disabled = true;
            } else {
                btn.disabled = btn.dataset.dmLocked === "1";
            }
        });
    };
    const setDmStreaming = (flag) => {
        dmStreaming = !!flag;
        phoneShell.dataset.phoneDmStreaming = dmStreaming ? "1" : "0";
        setDmQuickDisabled(dmStreaming);
        syncGamePauseState();
    };
    setDmStreamingFn = setDmStreaming;
    const closeGiftDrawer = () => {
        if (giftDrawer.hidden) return;
        giftDrawer.hidden = true;
        selectedGiftKey = null;
        giftDrawerMode = "gift";
        giftOptionsEl.classList.remove("is-birthday-grid");
        syncGamePauseState();
    };
    closeGiftDrawerFn = closeGiftDrawer;
    giftDrawerClose.addEventListener("click", closeGiftDrawer);
    const hideDmNotice = () => {
        dmNotice.hidden = true;
        dmNotice.textContent = "";
    };
    const showDmNotice = (text) => {
        if (!text) return;
        dmNotice.textContent = text;
        dmNotice.hidden = false;
    };
    const hideDmTyping = () => {
        dmScroll.querySelector("[data-phone-typing]")?.remove();
    };
    const showDmTyping = (speakerName) => {
        hideDmTyping();
        const el = document.createElement("div");
        el.className = "phone-typing-indicator";
        el.dataset.phoneTyping = "1";
        const label = document.createElement("span");
        label.textContent = `${speakerName || "비서"} 님이 입력 중`;
        const dots = document.createElement("i");
        dots.className = "phone-typing-dots";
        dots.append(document.createElement("b"), document.createElement("b"), document.createElement("b"));
        el.append(label, dots);
        dmScroll.append(el);
        dmScroll.scrollTop = dmScroll.scrollHeight;
    };
    const readDmUnread = () => {
        try {
            const v = JSON.parse(window.localStorage.getItem(STORAGE_DM_UNREAD) || "{}");
            return v && typeof v === "object" && !Array.isArray(v) ? v : {};
        } catch { return {}; }
    };
    const writeDmUnread = (map) => {
        try { window.localStorage.setItem(STORAGE_DM_UNREAD, JSON.stringify(map)); } catch {}
    };
    const totalDmUnreadCount = () => {
        const localUnread = Object.values(readDmUnread()).reduce((sum, n) => sum + (Number(n) > 0 ? Number(n) : 0), 0);
        const contactUnread = phoneContactsList.reduce((sum, c) => sum + (c.unread ? 1 : 0), 0);
        return localUnread + contactUnread + unreadCelebrationCount();
    };
    const totalChatUnreadCount = () => totalDmUnreadCount() + (hasUnreadGroupUrgent() ? 1 : 0) + (hasUnreadGroupWelcome() ? 1 : 0);
    let syncPhoneBadgesFn = () => {};
    const incrementDmUnread = (secKey) => {
        if (!secKey) return;
        const map = readDmUnread();
        map[secKey] = (Number(map[secKey]) || 0) + 1;
        writeDmUnread(map);
        syncPhoneBadgesFn();
    };
    const clearDmUnread = (secKey) => {
        if (!secKey) return;
        let changed = false;
        const map = readDmUnread();
        if (map[secKey]) {
            delete map[secKey];
            writeDmUnread(map);
            changed = true;
        }
        if (phoneContactMap[secKey]?.unread) {
            phoneContactMap[secKey].unread = false;
            markContactSeen(secKey);
            changed = true;
        }
        if (markCelebrationSeen(secKey)) {
            changed = true;
        }
        if (changed) syncPhoneBadgesFn();
    };
    const formatWaitDays = (days) => (days === 1 ? "내일" : `${days}일 뒤`);
    const currentElapsedDay = (key) => {
        const cached = dmChatCache[key];
        if (cached && Number.isFinite(Number(cached.today))) return Number(cached.today);
        const fromBody = Number(document.body?.dataset?.elapsedDays || "0");
        return Number.isFinite(fromBody) ? fromBody : 0;
    };
    const renderDmHead = (key, chat) => {
        const person = getChatPerson(key);
        const joined = chat ? !!chat.joined : person.joined;
        dmRole.textContent = joined ? (secRoster[key]?.role || "비서") : (person.role || "아직 합류 전");
        if (!chat) {
            dmAffinity.hidden = true;
            const talkReady = joined && isSecretaryTalkReady(key);
            dmStatusPill.textContent = joined ? (talkReady ? "공식 전략 대화 가능" : "실시간 현황 연동") : "";
            dmStatusPill.classList.toggle("is-ready", talkReady);
            return;
        }
        if (chat.joined && chat.affinity >= 30) {
            // 숙련도가 남은 동안에는 호감도가 다 찼다는 것도 함께 보여 준다.
            dmAffinity.hidden = chat.proficiency >= 30;
            dmAffinityText.textContent = "호감도 30/30";
            dmAffinityFill.style.width = "100%";
            if (chat.proficiency < 30) {
                dmStatusPill.textContent = `숙련도 ${chat.proficiency}/30`;
                dmStatusPill.classList.remove("is-ready");
            } else {
                const talkReady = isSecretaryTalkReady(key);
                dmStatusPill.textContent = talkReady ? "전략 대화 가능" : "설립 멤버";
                dmStatusPill.classList.add("is-ready");
            }
            return;
        }
        const target = chat.joined ? 30 : 5;
        const pct = chat.affinity >= target || chat.required <= 0
            ? 100
            : Math.min(100, Math.round((chat.experience * 100) / chat.required));
        dmAffinity.hidden = false;
        dmAffinityText.textContent = `호감도 ${chat.affinity}/${target}`;
        dmAffinityFill.style.width = `${pct}%`;
        if (chat.onLeave) {
            dmStatusPill.textContent = "휴직 중";
            dmStatusPill.classList.remove("is-ready");
        } else if (chat.joined && isSecretaryTalkReady(key)) {
            dmStatusPill.textContent = "전략 대화";
            dmStatusPill.classList.add("is-ready");
        } else {
            dmStatusPill.textContent = "";
            dmStatusPill.classList.remove("is-ready");
        }
    };
    const buildGiftButton = (gift) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "is-gift-btn";
        btn.dataset.dmAction = "gift";
        const locked = !gift.available;
        if (locked) {
            btn.dataset.dmLocked = "1";
            btn.disabled = true;
            if (gift.waitDays > 0) btn.textContent = `선물 · ${formatWaitDays(gift.waitDays)}`;
            else if (gift.reason) btn.textContent = `선물 · ${gift.reason}`;
            else btn.textContent = "선물";
        } else {
            btn.disabled = dmStreaming;
            btn.textContent = "선물";
        }
        return btn;
    };
    const renderDmQuick = (key, chat) => {
        dmQuick.replaceChildren();
        dmQuick.classList.remove("is-3col", "is-1col");
        const person = getChatPerson(key);
        const joined = chat ? !!chat.joined : person.joined;
        if (!joined) {
            const buttons = [];
            if (chat?.talk?.visible) {
                const btn = document.createElement("button");
                btn.type = "button";
                btn.dataset.dmAction = "talk";
                const baseLabel = chat.talk.label || "대화하기";
                const locked = !chat.talk.available;
                if (chat.talk.last || baseLabel === "답장하기") btn.classList.add("is-primary-talk");
                else btn.classList.add("is-practical");
                if (locked) {
                    btn.dataset.dmLocked = "1";
                    btn.disabled = true;
                    btn.textContent = chat.talk.waitDays > 0
                        ? `${baseLabel} · ${formatWaitDays(chat.talk.waitDays)}`
                        : baseLabel;
                } else {
                    btn.disabled = dmStreaming;
                    btn.textContent = baseLabel;
                }
                buttons.push(btn);
            }
            if (chat?.gift?.visible) {
                buttons.push(buildGiftButton(chat.gift));
            }
            if (buttons.length === 1) dmQuick.classList.add("is-1col");
            buttons.forEach((b) => dmQuick.append(b));
            return;
        }
        const briefBtn = document.createElement("button");
        briefBtn.type = "button";
        briefBtn.dataset.dmCategory = "briefing";
        briefBtn.className = "is-practical is-dm-briefing";
        briefBtn.textContent = chat?.onLeave ? "실시간 현황 브리핑 · 휴직 중" : "실시간 현황 브리핑";
        briefBtn.disabled = dmStreaming || !!chat?.onLeave;
        const workBtn = document.createElement("button");
        workBtn.type = "button";
        workBtn.dataset.dmCategory = "work";
        workBtn.textContent = "업무 수다";
        workBtn.disabled = dmStreaming || !!chat?.onLeave;
        if (chat?.onLeave) briefBtn.dataset.dmLocked = workBtn.dataset.dmLocked = "1";
        const personalBtn = document.createElement("button");
        personalBtn.type = "button";
        personalBtn.dataset.dmCategory = "personal";
        personalBtn.textContent = "개인 이야기";
        personalBtn.disabled = dmStreaming;
        dmQuick.append(briefBtn, workBtn, personalBtn);
        if (chat?.gift?.visible) {
            dmQuick.classList.add("is-3col");
            dmQuick.append(buildGiftButton(chat.gift));
        } else if (chat?.celebration) {
            const celBtn = document.createElement("button");
            celBtn.type = "button";
            celBtn.className = "is-gift-btn";
            const hasGifts = Array.isArray(chat.celebration.gifts) && chat.celebration.gifts.length > 0;
            celBtn.dataset.dmAction = hasGifts ? "celebrate-gift" : "celebrate-send";
            celBtn.textContent = hasGifts ? "생일 선물" : "축하 전하기";
            celBtn.disabled = dmStreaming;
            dmQuick.classList.add("is-3col");
            dmQuick.append(celBtn);
        }
    };
    const updateGiftSendButton = (options) => {
        if (giftDrawerMode === "birthday") {
            const picked = (options || []).find((o) => o.key === selectedGiftKey);
            if (!picked) {
                giftSendBtn.disabled = true;
                giftSendBtn.textContent = "선물을 골라 주세요";
                return;
            }
            giftSendBtn.disabled = dmStreaming;
            giftSendBtn.textContent = `${picked.name} 보내기`;
            return;
        }
        const picked = (options || []).find((o) => o.key === selectedGiftKey && o.affordable);
        if (!picked) {
            giftSendBtn.disabled = true;
            giftSendBtn.textContent = (options || []).some((o) => o.affordable)
                ? "선물을 골라 주세요"
                : "현금이 부족합니다";
            return;
        }
        giftSendBtn.disabled = dmStreaming;
        giftSendBtn.textContent = `${picked.name} 보내기 · ${picked.priceText}`;
    };
    const openGiftDrawer = () => {
        const key = dmState.key;
        const chat = dmChatCache[key];
        if (!key || !chat?.gift?.visible || !chat.gift.available || dmStreaming) return;
        hideDmNotice();
        giftDrawerMode = "gift";
        giftDrawerTitle.textContent = "선물 고르기";
        giftOptionsEl.classList.remove("is-birthday-grid");
        const options = Array.isArray(chat.gift.options) ? chat.gift.options : [];
        selectedGiftKey = options.find((o) => o.affordable)?.key || null;
        giftOptionsEl.replaceChildren();
        options.forEach((opt) => {
            const btn = document.createElement("button");
            btn.type = "button";
            btn.className = "phone-gift-option";
            btn.dataset.giftOptionKey = opt.key;
            btn.disabled = !opt.affordable;
            if (opt.key === selectedGiftKey) btn.classList.add("is-selected");
            if (opt.image) {
                const img = document.createElement("img");
                img.src = opt.image;
                img.alt = opt.name;
                img.addEventListener("error", () => { img.hidden = true; });
                btn.append(img);
            }
            const body = document.createElement("span");
            body.className = "phone-gift-option-body";
            const top = document.createElement("span");
            top.className = "phone-gift-option-top";
            const nameEl = document.createElement("strong");
            nameEl.textContent = opt.name;
            const priceEl = document.createElement("span");
            priceEl.textContent = opt.priceText;
            top.append(nameEl, priceEl);
            const meta = document.createElement("span");
            meta.className = "phone-gift-option-meta";
            const expEl = document.createElement("span");
            expEl.textContent = `호감도 경험치 +${opt.experience}`;
            meta.append(expEl);
            if (!opt.affordable) {
                const shortEl = document.createElement("span");
                shortEl.className = "phone-gift-option-short";
                shortEl.textContent = "현금 부족";
                meta.append(shortEl);
            }
            body.append(top, meta);
            btn.append(body);
            btn.addEventListener("click", () => {
                if (!opt.affordable) return;
                selectedGiftKey = opt.key;
                giftOptionsEl.querySelectorAll(".phone-gift-option").forEach((el) => {
                    el.classList.toggle("is-selected", el.dataset.giftOptionKey === selectedGiftKey);
                });
                updateGiftSendButton(options);
                safeTick();
            });
            giftOptionsEl.append(btn);
        });
        updateGiftSendButton(options);
        giftDrawer.hidden = false;
        syncGamePauseState();
        safeTick();
    };
    const openBirthdayGiftDrawer = () => {
        const key = dmState.key;
        const chat = dmChatCache[key];
        const gifts = Array.isArray(chat?.celebration?.gifts) ? chat.celebration.gifts : [];
        if (!key || gifts.length === 0 || dmStreaming) return;
        hideDmNotice();
        giftDrawerMode = "birthday";
        giftDrawerTitle.textContent = "생일 선물 고르기";
        giftOptionsEl.classList.add("is-birthday-grid");
        selectedGiftKey = null;
        giftOptionsEl.replaceChildren();
        gifts.forEach((opt) => {
            const btn = document.createElement("button");
            btn.type = "button";
            btn.className = "phone-gift-option is-birthday-option";
            btn.dataset.giftOptionKey = opt.key;
            if (opt.image) {
                const img = document.createElement("img");
                img.src = opt.image;
                img.alt = opt.name;
                img.addEventListener("error", () => { img.hidden = true; });
                btn.append(img);
            }
            const nameEl = document.createElement("strong");
            nameEl.textContent = opt.name;
            btn.append(nameEl);
            btn.addEventListener("click", () => {
                selectedGiftKey = opt.key;
                giftOptionsEl.querySelectorAll(".phone-gift-option").forEach((el) => {
                    el.classList.toggle("is-selected", el.dataset.giftOptionKey === selectedGiftKey);
                });
                updateGiftSendButton(gifts);
                safeTick();
            });
            giftOptionsEl.append(btn);
        });
        updateGiftSendButton(gifts);
        giftDrawer.hidden = false;
        syncGamePauseState();
        safeTick();
    };
    const updateContactPreviewFromChat = (key, chat) => {
        if (!chat) return;
        const msgs = Array.isArray(chat.messages) ? chat.messages : [];
        if (msgs.length > 0) {
            const last = msgs[msgs.length - 1];
            const text = last.gift ? `${last.gift.name} 선물` : (last.text || "");
            if (chat.joined && text) {
                phonePreviewMap[key] = { text, day: Number(last.day) || Number(chat.today) || 0 };
            }
            const contact = phoneContactMap[key];
            if (contact && text) {
                contact.preview = text;
            }
        }
        const contact = phoneContactMap[key];
        if (contact && chat.met && chat.affinity >= 5 && !chat.joined) {
            contact.status = "합류를 제안할 수 있음";
        }
        if (chat.celebration) {
            phoneCelebrationMap[key] = {
                id: chat.celebration.id,
                title: chat.celebration.title,
                daysLeft: Number(chat.celebration.daysLeft) || 1
            };
            if (dmState.key === key && !dmPane.hidden) {
                markCelebrationSeen(key);
            }
        } else if (phoneCelebrationMap[key]) {
            delete phoneCelebrationMap[key];
        }
        syncPhoneBadgesFn();
    };
    const renderDmHistory = (key, chat = dmChatCache[key] || null) => {
        clearDmUnread(key);
        const person = getChatPerson(key);
        renderDmHead(key, chat);
        renderDmQuick(key, chat);
        hideDmTyping();
        dmScroll.replaceChildren();

        const serverMsgs = Array.isArray(chat?.messages) ? chat.messages : [];
        const localHistory = readDmHistory(key);
        const latestActionIdx = new Map();
        localHistory.forEach((entry, idx) => {
            if (entry.c === "proactive" && Array.isArray(entry.actions)) {
                entry.actions.forEach((act) => {
                    if (act && act.kind && act.value != null) {
                        latestActionIdx.set(`${act.kind}|${act.value}`, idx);
                    }
                });
            }
        });
        const timeline = [];
        serverMsgs.forEach((m, idx) => {
            timeline.push({ kind: "server", day: Number(m.day) || 0, order: idx, msg: m });
        });
        localHistory.forEach((entry, idx) => {
            timeline.push({ kind: "local", day: Number(entry.d) || 0, order: idx, entry, localIdx: idx });
        });
        timeline.sort((a, b) => {
            if (a.day !== b.day) return a.day - b.day;
            if (a.kind !== b.kind) return a.kind === "server" ? -1 : 1;
            return a.order - b.order;
        });

        if (timeline.length === 0) {
            const empty = document.createElement("p");
            empty.className = "phone-chat-dm-empty";
            empty.textContent = (chat && !chat.joined) || !person.joined
                ? `${person.name || "비서"}님과의 1:1 대화방입니다. 아래 버튼으로 대화를 나누거나 선물을 전할 수 있습니다.`
                : `${person.name || "비서"} 비서와의 1:1 대화방입니다. '실시간 현황 브리핑'으로 실제 수치를 보고받거나 가벼운 대화를 시작해 보세요.`;
            dmScroll.append(empty);
        } else {
            timeline.forEach((item) => {
                if (item.kind === "server") {
                    const m = item.msg;
                    appendDmBubble(key, !!m.me, m.text, { gift: m.gift || null });
                    return;
                }
                const entry = item.entry;
                if (entry.c === "proactive") {
                    const dedupActions = Array.isArray(entry.actions)
                        ? entry.actions.filter((act) => !act || !act.kind || latestActionIdx.get(`${act.kind}|${act.value}`) === item.localIdx)
                        : entry.actions;
                    appendDmBubble(key, false, fillChatTokens(entry.her, key), { actions: dedupActions, timeText: entry.t || "보고" });
                    return;
                }
                if (entry.c === "briefing") {
                    appendDmBubble(key, true, fillChatTokens(entry.me, key));
                    appendDmBubble(key, false, fillChatTokens(entry.her, key), { actions: entry.actions });
                    return;
                }
                const list = getDmList(key, entry.c, entry.s);
                if (list.length === 0) return;
                const exchange = list[entry.i % list.length];
                if (!exchange) return;
                appendDmBubble(key, true, fillChatTokens(exchange.me, key));
                appendDmBubble(key, false, fillChatTokens(exchange.her, key));
            });
        }
        dmState = { key };
        dmScroll.scrollTop = dmScroll.scrollHeight;
    };
    const fetchDmChat = async (key, { silent = false } = {}) => {
        const seq = ++dmLoadSeq;
        try {
            const res = await fetch(`/secretaries/${encodeURIComponent(key)}/chat`, {
                cache: "no-store",
                credentials: "same-origin"
            });
            if (!res.ok) return null;
            const chat = await res.json();
            if (seq !== dmLoadSeq || dmState.key !== key) return chat;
            dmChatCache[key] = chat;
            updateContactPreviewFromChat(key, chat);
            if (!dmStreaming) {
                const readingTop = silent && !isAtBottom(dmScroll) ? dmScroll.scrollTop : null;
                renderDmHistory(key, chat);
                if (readingTop !== null) dmScroll.scrollTop = readingTop;
            } else {
                renderDmHead(key, chat);
                renderDmQuick(key, chat);
            }
            if (!silent) renderChatInbox();
            return chat;
        } catch {
            return null;
        }
    };
    const sendServerDmAction = async (kind, giftKey = "") => {
        const key = dmState.key;
        if (!key || dmStreaming) return;
        const celebrationId = kind === "celebrate" ? (dmChatCache[key]?.celebration?.id || "") : "";
        if (kind === "celebrate" && !celebrationId) return;
        hideDmNotice();
        closeGiftDrawer();
        setDmStreaming(true);
        const person = getChatPerson(key);
        const url = kind === "gift"
            ? `/secretaries/${encodeURIComponent(key)}/chat/gift`
            : (kind === "celebrate"
                ? `/secretaries/${encodeURIComponent(key)}/chat/celebrate`
                : `/secretaries/${encodeURIComponent(key)}/chat/talk`);
        const init = {
            method: "POST",
            credentials: "same-origin"
        };
        if (kind === "gift") {
            init.headers = { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" };
            init.body = new URLSearchParams({ giftKey }).toString();
        } else if (kind === "celebrate") {
            const params = new URLSearchParams({ occasion: celebrationId });
            if (giftKey) params.set("giftKey", giftKey);
            init.headers = { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8" };
            init.body = params.toString();
        }
        try {
            const res = await fetch(url, init);
            if (!res.ok) {
                showDmNotice("요청을 처리하지 못했습니다.");
                setDmStreaming(false);
                return;
            }
            const result = await res.json();
            // 답장을 기다리다 다른 화면으로 넘어가도 합류 창은 떠야 하므로, 말풍선 타이머와 따로 예약한다.
            // 합류 창은 도시 화면에서만 뜬다.
            if (result.scene) {
                window.setTimeout(() => moveToView("/main?view=city"), 2000);
            }
            if (result.chat) {
                dmChatCache[key] = result.chat;
                updateContactPreviewFromChat(key, result.chat);
            }
            if (!result.ok) {
                showDmNotice(result.notice || "지금은 보낼 수 없습니다.");
                renderDmHead(key, result.chat || dmChatCache[key]);
                renderDmQuick(key, result.chat || dmChatCache[key]);
                setDmStreaming(false);
                return;
            }
            // 보내는 사이 대화방을 나갔거나 다른 사람을 열었으면, 말풍선은 다음에 열 때 그려진다.
            if (dmState.key !== key || !dmStreaming) {
                renderChatInbox();
                return;
            }
            const added = Array.isArray(result.added) ? result.added : [];
            const myMsgs = [];
            const herMsgs = [];
            added.forEach((m) => {
                if (m.me && herMsgs.length === 0) myMsgs.push(m);
                else herMsgs.push(m);
            });
            dmScroll.querySelector(".phone-chat-dm-empty")?.remove();
            const myBubbles = myMsgs.map((m) => appendDmBubble(key, true, m.text, {
                gift: m.gift || null,
                unread: herMsgs.length > 0,
                timeText: "방금"
            }));
            dmScroll.scrollTop = dmScroll.scrollHeight;
            safeTick();
            const finishAction = () => {
                hideDmTyping();
                renderDmHead(key, result.chat || dmChatCache[key]);
                renderDmQuick(key, result.chat || dmChatCache[key]);
                renderChatInbox();
                setDmStreaming(false);
                safeTick();
            };
            if (herMsgs.length === 0) {
                finishAction();
                return;
            }
            scheduleReply(() => myBubbles.forEach((b) => b?.unreadEl?.remove()), 420);
            scheduleReply(() => showDmTyping(person.name || "비서"), 560);
            scheduleReply(() => {
                hideDmTyping();
                herMsgs.forEach((m) => {
                    appendDmBubble(key, !!m.me, m.text, { gift: m.gift || null, timeText: "방금" });
                });
                dmScroll.scrollTop = dmScroll.scrollHeight;
                finishAction();
            }, 1500);
        } catch {
            showDmNotice("네트워크 오류가 발생했습니다.");
            setDmStreaming(false);
        }
    };
    giftSendBtn.addEventListener("click", () => {
        if (!selectedGiftKey || dmStreaming) return;
        sendServerDmAction(giftDrawerMode === "birthday" ? "celebrate" : "gift", selectedGiftKey);
    });
    const sendDmExchange = (category) => {
        if (!dmState.key || dmStreaming) return;
        const key = dmState.key;
        const info = getChatPerson(key);
        const today = currentElapsedDay(key);
        hideDmNotice();

        if (category === "briefing") {
            const brief = buildLiveDmBriefing(key);
            setDmStreaming(true);
            dmScroll.querySelector(".phone-chat-dm-empty")?.remove();
            const myBubble = appendDmBubble(key, true, brief.me, { unread: true, timeText: "방금" });
            writeDmHistory(key, [...readDmHistory(key), {
                c: "briefing",
                me: brief.me,
                her: brief.her,
                actions: sanitizeDmActions(brief.actions),
                s: currentDmStage(),
                d: today
            }]);
            dmLastBriefPreviewByKey[key] = brief.her;
            dmScroll.scrollTop = dmScroll.scrollHeight;
            safeTick();
            scheduleReply(() => myBubble?.unreadEl?.remove(), 420);
            scheduleReply(() => showDmTyping(info.name || "비서"), 560);
            scheduleReply(() => {
                hideDmTyping();
                appendDmBubble(key, false, brief.her, { timeText: "방금", actions: brief.actions });
                dmScroll.scrollTop = dmScroll.scrollHeight;
                setDmStreaming(false);
                renderChatInbox();
                safeTick();
            }, 1850);
            return;
        }

        const safeCategory = category === "personal" ? "personal" : "work";
        const list = getDmList(key, safeCategory);
        if (list.length === 0) return;
        const stage = currentDmStage();
        const history = readDmHistory(key);
        const lastSame = [...history].reverse().find((entry) => entry.c === safeCategory
                && (safeCategory === "personal" || entry.s === stage));
        const startIdx = lastSame ? (lastSame.i + 1) % list.length : 0;
        let index = -1;
        for (let step = 0; step < list.length; step += 1) {
            const candidate = (startIdx + step) % list.length;
            if (matchesEmployment(list[candidate]) && matchesContext(list[candidate])) {
                index = candidate;
                break;
            }
        }
        if (index < 0) return;
        const exchange = list[index];
        const entry = { c: safeCategory, i: index, s: stage, d: today };
        setDmStreaming(true);
        dmScroll.querySelector(".phone-chat-dm-empty")?.remove();
        const myBubble = appendDmBubble(key, true, fillChatTokens(exchange.me, key), { unread: true, timeText: "방금" });
        dmScroll.scrollTop = dmScroll.scrollHeight;
        safeTick();
        scheduleReply(() => myBubble?.unreadEl?.remove(), 420);
        scheduleReply(() => showDmTyping(info.name || "비서"), 560);
        scheduleReply(() => {
            hideDmTyping();
            appendDmBubble(key, false, fillChatTokens(exchange.her, key), { timeText: "방금" });
            dmScroll.scrollTop = dmScroll.scrollHeight;
            delete dmLastBriefPreviewByKey[key];
            writeDmHistory(key, [...readDmHistory(key), entry]);
            setDmStreaming(false);
            renderChatInbox();
            safeTick();
        }, 1850);
    };
    const PHONE_CHAT_ICON = '<svg viewBox="0 0 60 60"><use href="#phone-i-chat"></use></svg>';
    const inboxRow = (key, title, subtitle, preview, avatarPath, isGroup) => {
        const row = document.createElement("button");
        row.type = "button";
        row.className = "phone-chat-inbox-row";
        row.dataset.phoneChatOpen = isGroup ? "group" : "dm";
        if (key) row.dataset.phoneChatDm = key;
        const icon = document.createElement("span");
        icon.className = "phone-chat-inbox-avatar";
        if (avatarPath) {
            const img = document.createElement("img");
            img.src = avatarPath;
            img.alt = title;
            icon.append(img);
        } else {
            icon.innerHTML = PHONE_CHAT_ICON;
        }
        const body = document.createElement("span");
        body.className = "phone-chat-inbox-body";
        const top = document.createElement("span");
        top.className = "phone-chat-inbox-top";
        const strong = document.createElement("strong");
        strong.textContent = title;
        const role = document.createElement("small");
        role.textContent = subtitle;
        top.append(strong, role);
        const previewEl = document.createElement("span");
        previewEl.className = "phone-chat-inbox-preview";
        previewEl.textContent = preview;
        body.append(top, previewEl);
        row.append(icon, body);
        return row;
    };
    const renderChatInbox = () => {
        chatInbox.replaceChildren();
        const header = document.createElement("div");
        header.className = "phone-chat-inbox-head";
        const title = document.createElement("strong");
        title.textContent = "문자";
        const count = document.createElement("small");
        count.textContent = `${currentMembers.length + phoneContactsList.length + 1}개 대화`;
        header.append(title, count);
        if (totalChatUnreadCount() > 0) {
            const markAll = document.createElement("button");
            markAll.type = "button";
            markAll.dataset.phoneChatMarkAll = "";
            markAll.textContent = "모두 읽음";
            header.append(markAll);
        }
        chatInbox.append(header);
        const firstThread = threads[0];
        const unseenW = unreadWelcomes();
        const welcomePreview = unseenW.length > 0
            ? unseenW[unseenW.length - 1].lines[unseenW[unseenW.length - 1].lines.length - 1]?.text || ""
            : "";
        const groupPreview = welcomePreview
            || firstThread?.querySelector(".company-phone-bubble")?.textContent
            || (currentMembers.length > 0 ? "새 대화를 시작해 보세요." : "아직 합류한 비서가 없습니다.");
        const groupRowEl = inboxRow("", groupChatTitle, "단체방", groupPreview, "", true);
        const groupUnreadCount = (hasUnreadGroupUrgent() ? 1 : 0) + (unseenW.length > 0 ? 1 : 0);
        if (groupUnreadCount > 0) {
            const gBadge = document.createElement("em");
            gBadge.className = "phone-chat-unread-badge";
            gBadge.textContent = String(groupUnreadCount);
            groupRowEl.append(gBadge);
        }
        chatInbox.append(groupRowEl);
        currentMembers.forEach((key) => {
            const info = secRoster[key] || { name: key, role: "비서", avatar: `/images/secretaries/${key}.png` };
            const history = readDmHistory(key);
            const serverPreview = phonePreviewMap[key] || null;
            let localPreview = "";
            let localDay = -1;
            if (history.length > 0) {
                const last = history[history.length - 1];
                localDay = Number(last.d) || 0;
                if (last.c === "briefing" || last.c === "proactive") {
                    localPreview = last.her;
                } else {
                    const list = getDmList(key, last.c, last.s);
                    if (list.length > 0) {
                        const exchange = list[last.i % list.length];
                        if (exchange) localPreview = fillChatTokens(exchange.her, key);
                    }
                }
            }
            let preview = "대화를 시작해 보세요.";
            if (dmLastBriefPreviewByKey[key]) {
                preview = dmLastBriefPreviewByKey[key];
            } else if (localPreview && (!serverPreview || localDay > serverPreview.day)) {
                preview = localPreview;
            } else if (serverPreview?.text) {
                preview = serverPreview.text;
            } else if (localPreview) {
                preview = localPreview;
            }
            const rowEl = inboxRow(key, info.name || key, info.role || "비서", preview, info.avatar, false);
            const cel = phoneCelebrationMap[key];
            if (cel) {
                const tag = document.createElement("span");
                tag.className = "phone-chat-celebration-tag";
                tag.textContent = formatCelebrationTag(cel);
                rowEl.querySelector(".phone-chat-inbox-top")?.append(tag);
            }
            const unreadCnt = (Number(readDmUnread()[key]) || 0) + (isCelebrationUnread(key) ? 1 : 0);
            if (unreadCnt > 0) {
                const badge = document.createElement("em");
                badge.className = "phone-chat-unread-badge";
                badge.textContent = String(unreadCnt);
                rowEl.append(badge);
            }
            chatInbox.append(rowEl);
        });
        phoneContactsList.forEach((contact) => {
            const rowEl = inboxRow(
                contact.key,
                contact.name,
                contact.status || "아직 합류 전",
                contact.preview || "아직 나눈 문자가 없습니다",
                contact.avatar,
                false
            );
            rowEl.classList.add("is-prejoin");
            if (contact.status && contact.status.includes("제안")) {
                rowEl.classList.add("is-ready-join");
            }
            if (contact.unread) {
                const badge = document.createElement("em");
                badge.className = "phone-chat-unread-badge";
                badge.textContent = "1";
                rowEl.append(badge);
            }
            chatInbox.append(rowEl);
        });
        if (currentMembers.length === 0 && phoneContactsList.length === 0) {
            const empty = document.createElement("p");
            empty.className = "phone-chat-inbox-empty";
            empty.textContent = "각 도시 2호 건물에서 비서를 만나면 1:1 문자가 열립니다.";
            chatInbox.append(empty);
        }
    };
    renderChatInbox();
    const headerAvatarImg = phoneShell.querySelector(".company-phone-header-avatar");
    let headerEmojiEl = phoneShell.querySelector(".company-phone-header-emoji");
    const setChatHeaderAvatar = (key) => {
        if (headerAvatarImg) {
            if (key) {
                const info = getChatPerson(key);
                headerAvatarImg.src = info.avatar || `/images/secretaries/${key}.png`;
                headerAvatarImg.alt = info.name || "비서";
                headerAvatarImg.hidden = false;
            } else {
                headerAvatarImg.hidden = true;
            }
        }
        if (key) {
            if (headerEmojiEl) headerEmojiEl.hidden = true;
            return;
        }
        if (!headerEmojiEl) {
            headerEmojiEl = document.createElement("span");
            headerEmojiEl.className = "company-phone-header-emoji";
            headerEmojiEl.setAttribute("aria-hidden", "true");
            const titleBox = headerAvatarImg?.parentElement || headerTitle?.parentElement;
            if (titleBox && headerTitle) titleBox.insertBefore(headerEmojiEl, headerTitle);
        }
        if (headerEmojiEl) {
            headerEmojiEl.innerHTML = PHONE_CHAT_ICON;
            headerEmojiEl.hidden = false;
        }
    };
    function showChatInbox() {
        if (!chatInbox || !chatConversation) return;
        clearReplyTimers();
        closeGiftDrawer();
        hideDmNotice();
        hideDmTyping();
        setDmStreaming(false);
        chatStreaming = false;
        if (continueBtn) {
            continueBtn.disabled = false;
            continueBtn.textContent = chatContinueDefault;
        }
        setDmQuickDisabled(false);
        renderChatInbox();
        chatInbox.hidden = false;
        chatConversation.hidden = true;
        groupPane.hidden = false;
        dmPane.hidden = true;
        setChatHeaderAvatar(null);
        if (headerTitle) headerTitle.textContent = "문자";
    }
    function currentGroupUrgentKey() {
        if (!chatUiReady || currentMembers.length === 0 || !threads[0]) return "";
        const topic = threads[0].dataset?.phoneThreadTopic
            || phoneShell.querySelector("[data-phone-topic-label]")?.textContent?.trim()
            || threads[0].querySelector(".company-phone-topic-pill")?.textContent?.trim()
            || "";
        const firstMsg = threads[0].querySelector(".company-phone-bubble")?.textContent?.trim() || "";
        if (!/🚨|🔥|긴급|비상|장애|포화|병목|위기/.test(topic + " " + firstMsg)) return "";
        return `${topic}|${firstMsg.slice(0, 48)}`;
    }
    function hasUnreadGroupUrgent() {
        const key = currentGroupUrgentKey();
        if (!key) return false;
        try { return window.localStorage.getItem(STORAGE_GROUP_SEEN) !== key; } catch { return false; }
    }
    function markGroupUrgentSeen() {
        const key = currentGroupUrgentKey();
        if (!key) return;
        try { window.localStorage.setItem(STORAGE_GROUP_SEEN, key); } catch {}
        syncPhoneBadgesFn();
    }
    const openGroupChat = () => {
        clearReplyTimers();
        closeGiftDrawer();
        markGroupUrgentSeen();
        chatInbox.hidden = true;
        chatConversation.hidden = false;
        groupPane.hidden = false;
        dmPane.hidden = true;
        setChatHeaderAvatar(null);
        if (headerTitle) headerTitle.textContent = groupChatTitle;
        const streamingWelcome = renderWelcomeAreaOnOpen();
        if (!streamingWelcome && chatScroll) {
            chatScroll.scrollTop = chatScroll.scrollHeight;
        }
    };
    const openDmChat = (key, { silent = false } = {}) => {
        if (!key || (!secRoster[key] && !phoneContactMap[key]
                && !PHONE_DM_EXCHANGES[key] && !PHONE_DM_PERSONAL[key] && !PHONE_DM_PRECOMPANY[key])) return;
        clearReplyTimers();
        closeGiftDrawer();
        hideDmNotice();
        chatStreaming = false;
        setDmStreaming(false);
        hideDmTyping();
        if (continueBtn) {
            continueBtn.disabled = false;
            continueBtn.textContent = chatContinueDefault;
        }
        chatInbox.hidden = true;
        chatConversation.hidden = false;
        groupPane.hidden = true;
        dmPane.hidden = false;
        const info = getChatPerson(key);
        setChatHeaderAvatar(key);
        if (headerTitle) headerTitle.textContent = info.name || "비서";
        renderDmHistory(key, dmChatCache[key] || null);
        fetchDmChat(key, { silent });
        if (!silent) safeTick();
    };
    const markAllChatsRead = () => {
        writeDmUnread({});
        phoneContactsList.filter((c) => c.unread).forEach((c) => {
            c.unread = false;
            markContactSeen(c.key);
        });
        Object.keys(phoneCelebrationMap).forEach(markCelebrationSeen);
        markGroupWelcomesSeen();
        markGroupUrgentSeen();
        syncPhoneBadgesFn();
        renderChatInbox();
    };
    chatInbox.addEventListener("click", (event) => {
        if (event.target.closest("[data-phone-chat-mark-all]")) {
            markAllChatsRead();
            return;
        }
        const row = event.target.closest("[data-phone-chat-open]");
        if (!row) return;
        if (row.dataset.phoneChatOpen === "group") openGroupChat();
        else if (row.dataset.phoneChatOpen === "dm") openDmChat(row.dataset.phoneChatDm);
    });
    dmQuick.addEventListener("click", (event) => {
        const actionBtn = event.target.closest("[data-dm-action]");
        if (actionBtn) {
            if (actionBtn.disabled) return;
            if (actionBtn.dataset.dmAction === "talk") sendServerDmAction("talk");
            else if (actionBtn.dataset.dmAction === "gift") openGiftDrawer();
            else if (actionBtn.dataset.dmAction === "celebrate-gift") openBirthdayGiftDrawer();
            else if (actionBtn.dataset.dmAction === "celebrate-send") sendServerDmAction("celebrate");
            return;
        }
        const btn = event.target.closest("[data-dm-category]");
        if (!btn || btn.disabled) return;
        sendDmExchange(btn.dataset.dmCategory);
    });
    window.addEventListener("buildingStory:dayAdvanced", () => {
        if (phoneShell.hidden || activePhoneApp !== "chat" || dmPane.hidden || !dmState.key) return;
        if (dmStreaming || !giftDrawer.hidden) return;
        fetchDmChat(dmState.key, { silent: true });
    });
    document.addEventListener("click", (event) => {
        const trigger = event.target.closest("[data-open-secretary-dm]");
        if (!trigger) return;
        const key = trigger.dataset.openSecretaryDm;
        if (!key) return;
        const secModal = document.querySelector("#secretaryModal");
        if (secModal && !secModal.hidden) {
            secModal.hidden = true;
            syncGamePauseState();
        }
        openPhone("chat", "", true);
        openDmChat(key);
    });
    chatUiReady = true;
    const readServerThreadData = (el) => ({
        topic: el?.dataset?.phoneThreadTopic || "단체방",
        msgs: [...(el?.querySelectorAll(".company-phone-msg") || [])].map((msgEl) => ({
            secKey: msgEl.dataset.msgSecKey || "",
            name: msgEl.dataset.msgName || "비서",
            role: msgEl.dataset.msgRole || "비서",
            avatar: msgEl.dataset.msgAvatar || "",
            text: msgEl.dataset.msgText || "",
            actions: [...msgEl.querySelectorAll("[data-company-nav-target]")].map((btn) => ({
                kind: "companyNav", value: btn.dataset.companyNavTarget, label: btn.textContent
            }))
        })).filter((m) => m.text)
    });
    const buildGroupExtraThreads = () => {
        const active = currentMembers.filter(Boolean);
        if (active.length === 0) return [];
        const result = [];
        PHONE_GROUP_EXTRA.forEach((entry) => {
            if (entry.companyOnly && !companyOp) return;
            if (entry.preCompanyOnly && companyOp) return;
            if (!matchesEmployment(entry) || !matchesContext(entry)) return;
            if ((entry.minMembers || 1) > active.length) return;
            const msgs = [];
            entry.lines.forEach((line, idx) => {
                let key = null;
                if (line.key) {
                    if (!active.includes(line.key)) return;
                    key = line.key;
                } else {
                    key = active[idx % active.length];
                }
                const info = secRoster[key] || {};
                msgs.push({
                    secKey: key,
                    name: info.name || "비서",
                    role: info.role || "",
                    avatar: info.avatar || "",
                    text: fillChatTokens(line.text, key)
                });
            });
            if (msgs.length > 0) {
                result.push({ topic: fillChatTokens(entry.topic, active[0]), msgs });
            }
        });
        return result;
    };
    const groupThreadsAll = [...threads.map(readServerThreadData), ...buildGroupExtraThreads()];
    if (continueBtn) {
        continueBtn.hidden = groupThreadsAll.length <= 1;
        continueBtn.textContent = chatContinueDefault;
    }
    continueBtn?.addEventListener("click", () => {
        if (groupThreadsAll.length <= 1 || chatStreaming) return;
        if (!companyOp && currentMembers.length === 0) return;
        chatStreaming = true;
        continueBtn.disabled = true;
        const origLabel = chatContinueDefault;
        continueBtn.textContent = "대화 이어지는 중...";

        currentThreadIdx = (currentThreadIdx + 1) % groupThreadsAll.length;
        const next = groupThreadsAll[currentThreadIdx];
        const nextTopic = next.topic || "단체방";
        const rawMsgs = next.msgs || [];

        const activeCount = companyOp ? 6 : currentMembers.length;
        const starterText = chatStarterLines[starterSeq % chatStarterLines.length];
        starterSeq += 1;
        const ceoBubble = appendLiveBubble(true, null, companyOp ? "CEO" : "사장님", starterText, activeCount);
        safeTick();

        if (ceoBubble?.unreadEl) {
            if (activeCount > 2) {
                scheduleReply(() => {
                    if (ceoBubble.unreadEl) ceoBubble.unreadEl.textContent = String(Math.max(1, Math.floor(activeCount / 2)));
                }, 400);
            }
            scheduleReply(() => ceoBubble.unreadEl?.remove(), 820);
        }

        if (rawMsgs.length === 0) {
            chatStreaming = false;
            continueBtn.disabled = false;
            continueBtn.textContent = origLabel;
            return;
        }

        const divider = { topic: nextTopic, thread: true };
        const queued = rawMsgs.map((m) => ({ secKey: m.secKey, role: m.role, text: m.text, name: m.name, avatar: m.avatar, actions: m.actions, thread: true }));
        groupQueue.push(divider, ...queued);
        scheduleReply(() => {
            takeFromGroupQueue(divider);
            if (topicLabel) topicLabel.textContent = nextTopic;
            appendChatDivider(nextTopic);
            showTypingIndicator(rawMsgs[0].name);
        }, 620);

        rawMsgs.forEach((m, idx) => {
            const arriveAt = 2100 + idx * 1750;
            scheduleReply(() => {
                takeFromGroupQueue(queued[idx]);
                hideTypingIndicator();
                appendLiveReply(m);
                if (idx === 0) safeTick();
                if (idx + 1 < rawMsgs.length) {
                    scheduleReply(() => showTypingIndicator(rawMsgs[idx + 1].name), 360);
                } else {
                    chatStreaming = false;
                    continueBtn.disabled = false;
                    continueBtn.textContent = origLabel;
                }
            }, arriveAt);
        });
    });

    const pickActiveSec = (preferred, fallbackIdx = 0) => {
        if (companyOp) return preferred;
        if (currentMembers.length === 0) return null;
        if (currentMembers.includes(preferred)) return preferred;
        return currentMembers[fallbackIdx % currentMembers.length];
    };

    const appendLiveBubble = (isCeo, secKey, role, text, unreadCount = 0, explicitName = "", explicitAvatar = "") => {
        if (!liveReplies) return null;
        const art = document.createElement("article");
        art.className = isCeo ? "company-phone-msg is-ceo" : "company-phone-msg";
        if (!isCeo && (secKey || explicitAvatar)) {
            const info = (secKey && secRoster[secKey]) || {};
            const img = document.createElement("img");
            img.className = "company-phone-msg-avatar";
            img.src = explicitAvatar || info.avatar || `/images/secretaries/${secKey}.png`;
            img.alt = explicitName || info.name || role;
            art.append(img);
        }
        const body = document.createElement("div");
        body.className = "company-phone-msg-body";
        if (!isCeo) {
            const info = (secKey && secRoster[secKey]) || {};
            const meta = document.createElement("div");
            meta.className = "company-phone-msg-meta";
            const strong = document.createElement("strong");
            strong.textContent = explicitName || info.name || role;
            const span = document.createElement("span");
            span.textContent = role;
            meta.append(strong, span);
            body.append(meta);
        }
        const row = document.createElement("div");
        row.className = "company-phone-bubble-row";
        const p = document.createElement("p");
        p.className = "company-phone-bubble";
        p.textContent = text;
        const metaStack = document.createElement("span");
        metaStack.className = "phone-bubble-meta-stack";
        let unreadEl = null;
        if (isCeo && unreadCount > 0) {
            unreadEl = document.createElement("em");
            unreadEl.className = "phone-msg-unread";
            unreadEl.textContent = String(unreadCount);
            metaStack.append(unreadEl);
        }
        const t = document.createElement("time");
        t.textContent = "방금";
        metaStack.append(t);
        row.append(p, metaStack);
        body.append(row);
        art.append(body);
        appendToChat(liveReplies, art, isCeo);
        return { art, body, unreadEl };
    };

    const appendLiveReply = (item) => {
        const liveBubble = appendLiveBubble(false, item.secKey, item.role, item.text, 0, item.name, item.avatar);
        const actions = item.actions || (item.action ? [item.action] : []);
        if (actions.length === 0 || !liveBubble?.body) return;
        const actWrap = document.createElement("div");
        actWrap.className = "phone-dm-actions";
        actions.forEach((action) => {
            const chip = document.createElement("button");
            chip.type = "button";
            chip.className = "phone-dm-action-chip";
            chip.textContent = action.label;
            chip.dataset.liveAction = JSON.stringify(action);
            actWrap.append(chip);
        });
        liveBubble.body.append(actWrap);
    };
    // 화면을 새로 그린 뒤 되살린 말풍선에서도 눌리도록 한곳에서 받는다.
    liveReplies?.addEventListener("click", (event) => {
        const reaction = event.target.closest(".phone-react-chip");
        if (reaction) {
            const mine = reaction.classList.toggle("is-mine");
            reaction.textContent = `${reaction.dataset.emoji} ${Number(reaction.dataset.baseCount || "1") + (mine ? 1 : 0)}`;
            safeTick();
            return;
        }
        const chip = event.target.closest("[data-live-action]");
        if (!chip) return;
        const act = JSON.parse(chip.dataset.liveAction);
        if (act.kind === "app") switchPhoneApp(act.value, act.tab || "");
        else if (act.kind === "city") submitPhoneCityJump(act.value);
        else if (act.kind === "companyNav") triggerCompanyNav(act.value);
        else if (act.kind === "href" && isSafeDmHref(act.value)) moveToView(act.value);
    });
    /** 화면을 새로 그리는 바람에 못 받은 단체방 답장을 마저 받는다. */
    const resumeGroupReplies = (items) => {
        if (items.length === 0) return;
        groupQueue = [...items];
        const endThread = () => {
            chatStreaming = false;
            if (!continueBtn) return;
            continueBtn.disabled = false;
            continueBtn.textContent = chatContinueDefault;
        };
        if (items.some((item) => item.thread)) {
            chatStreaming = true;
            if (continueBtn) {
                continueBtn.disabled = true;
                continueBtn.textContent = "대화 이어지는 중...";
            }
        }
        const step = () => {
            const item = groupQueue[0];
            if (!item) {
                if (chatStreaming) endThread();
                return;
            }
            if (item.topic) {
                takeFromGroupQueue(item);
                if (topicLabel) topicLabel.textContent = item.topic;
                appendChatDivider(item.topic);
                step();
                return;
            }
            showTypingIndicator(item.name || secRoster[item.secKey]?.name || item.role);
            scheduleReply(() => {
                takeFromGroupQueue(item);
                hideTypingIndicator();
                if (item.reactions) {
                    // 연달아 보낸 말이 있으면 아직 반응을 기다리는 수만큼 앞의 말풍선이 이 반응의 자리다.
                    const waiting = groupQueue.filter((next) => next.reactions).length;
                    const mine = [...liveReplies.querySelectorAll(".is-ceo .company-phone-msg-body")].at(-1 - waiting);
                    appendReactions(mine, item.reactions.replyKey, item.reactions.activeCount);
                    safeTick();
                }
                appendLiveReply(item);
                scheduleReply(step, 360);
            }, 1400);
        };
        step();
    };

    const preCompanyQuickReactions = {
        COFFEE: [
            [
                (city) => city ? `우와 사장님 최고예요!! ${city} 현장 돌고 나서 아아 벤티 사이즈 바로 시키겠습니다 ☕🔥` : "우와 사장님 최고예요!! 아아 벤티 사이즈 바로 시키겠습니다 ☕🔥",
                (city) => city ? `카페인 수혈 감사합니다 사장님! ${city} 임장·시세 점검도 꼼꼼히 챙길게요 🙌` : "카페인 수혈 감사합니다 사장님! 오늘 임장·시세 점검도 꼼꼼히 챙길게요 🙌"
            ],
            [
                (city) => city ? `사장님 덕분에 힘이 확 나네요! ${city} 임대 관리랑 매물 체크 바로 이어가겠습니다 ☕` : "사장님 덕분에 힘이 확 나네요! 임대 관리랑 매물 체크 바로 이어가겠습니다 ☕",
                (city) => city ? `감사합니다 사장님! ${city} 쪽 좋은 매물 뜨면 제일 먼저 알려드릴게요 ✨` : "감사합니다 사장님! 오늘도 좋은 매물 뜨면 제일 먼저 알려드릴게요 ✨"
            ],
            [
                (city) => city ? `${city} 현장 뛰다가 당 떨어지던 참이었는데 센스 최고세요 사장님!! ☕💛` : "당 떨어지던 참이었는데 센스 최고세요 사장님!! ☕💛",
                (city) => city ? `잘 마시겠습니다! ${city} 건물주님 체면 서게 공실 0%로 지켜볼게요 💪` : "잘 마시겠습니다! 오늘도 수익률 꽉 잡아두겠습니다 💪"
            ],
            [
                (city) => city ? `오후 졸음 확 달아나네요! ${city} 카페에서 라떼 한 잔 들고 바로 현장 복귀할게요 🧋` : "오후 졸음 확 달아나네요! 라떼 한 잔 들고 바로 업무 복귀할게요 🧋",
                (city) => city ? `사장님 커피는 역시 맛이 달라요! ${city} 수리 요청·임차인 민원도 깔끔히 챙겨둘게요 ✨` : "사장님 커피는 역시 맛이 달라요! 일정·알림 깔끔히 챙겨둘게요 ✨"
            ],
            [
                (city) => city ? `방금 ${city} 매물 시세표 정리 끝냈는데 타이밍이 딱이네요! 잘 마시겠습니다 ☕` : "방금 시세표 정리 끝냈는데 타이밍이 딱이네요! 잘 마시겠습니다 ☕",
                (city) => city ? `저는 디카페인 바닐라라떼로 갈게요 ㅎㅎ ${city} 급매 알림 눈 크게 뜨고 볼게요 👀` : "저는 디카페인 바닐라라떼로 갈게요 ㅎㅎ 급매 알림 눈 크게 뜨고 볼게요 👀"
            ],
            [
                (city) => city ? `사장님, 커피 한 잔에 사기가 200% 충전됐습니다! ${city} 상권 발품 제대로 뛰고 올게요 🏃‍♀️` : "사장님, 커피 한 잔에 사기가 200% 충전됐습니다! 오늘도 발품 제대로 뛰고 올게요 🏃‍♀️",
                (city) => city ? `감사합니다! ${city} 쪽 임대 수익이 쑥쑥 오르게 더 부지런히 움직일게요 📈` : "감사합니다! 수익률이 쑥쑥 오르게 더 부지런히 움직일게요 📈"
            ],
            [
                (city) => city ? `와 마침 ${city} 임장 중이라 목 말랐는데 감사합니다 사장님!! 🧊☕` : "와 마침 목 말랐는데 감사합니다 사장님!! 🧊☕",
                (city) => city ? `달달한 디저트까지 곁들여도 될까요? ㅎㅎ ${city} 관리 확실히 해둘게요 🧁` : "달달한 디저트까지 곁들여도 될까요? ㅎㅎ 오늘도 확실히 챙겨둘게요 🧁"
            ],
            [
                (city) => city ? `역시 우리 사장님이 제일 통 크세요! ${city} 건물들 오늘 한 번 더 순찰 돌고 보고드릴게요 🫡` : "역시 우리 사장님이 제일 통 크세요! 전체 현황 한 번 더 점검하고 보고드릴게요 🫡",
                (city) => city ? `따뜻한 커피 감사해요 사장님, ${city} 현장 분위기도 아주 훈훈합니다 😊` : "따뜻한 커피 감사해요 사장님, 오늘 분위기도 아주 훈훈합니다 😊"
            ]
        ],
        DINNER: [
            [
                (city) => city ? `와아!! 사장님 회식 쏘시는 건가요?! ${city} 맛집 예약 바로 알아보겠습니다 😍` : "와아!! 사장님 회식 쏘시는 건가요?! 맛집 예약 바로 알아보겠습니다 😍",
                (city) => city ? `${city} 월세 수익도 쏠쏠하니 오늘은 든든하게 한우 가시죠 사장님 🥩` : "월세 수익도 쏠쏠하니 오늘은 든든하게 한우 가시죠 사장님 🥩"
            ],
            [
                (city) => city ? `사장님 최고예요!! ${city} 현장 정리 끝내고 바로 달려가겠습니다 🎉` : "사장님 최고예요!! 일정 맞춰서 분위기 좋은 곳으로 잡아둘게요 🎉",
                (city) => city ? `감사합니다 사장님! 회식 자리에서 ${city} 다음 투자처 이야기도 나눠요 🍻` : "감사합니다 사장님! 회식 자리에서 다음 투자처 이야기도 나눠요 🍻"
            ],
            [
                (city) => city ? `우와 회식!! ${city} 임차 계약 따낸 기념으로 제대로 즐기겠습니다 🍖🔥` : "우와 회식!! 오늘 제대로 재충전하겠습니다 🍖🔥",
                (city) => city ? `사장님 덕분에 일할 맛 납니다! ${city} 쪽도 더 열심히 챙길게요 🥂` : "사장님 덕분에 일할 맛 납니다! 내일도 열심히 챙길게요 🥂"
            ],
            [
                (city) => city ? `오예!! ${city}에서 제일 유명한 고깃집 리스트 벌써 뽑아뒀습니다 🥩✨` : "오예!! 제일 유명한 고깃집 리스트 벌써 뽑아뒀습니다 🥩✨",
                (city) => city ? `사장님 지갑 열리시는 날이 제일 행복해요 ㅎㅎ ${city} 공실 방어 더 열심히 할게요!` : "사장님 지갑 열리시는 날이 제일 행복해요 ㅎㅎ 내일도 더 열심히 뛸게요!"
            ],
            [
                (city) => city ? `이번 달 월세 정산 기념 회식인가요?! ${city} 현장 팀 분위기 최고조예요 🎊` : "이번 달 정산 기념 회식인가요?! 분위기 최고조예요 🎊",
                (city) => city ? `저는 회랑 해산물 쪽도 너무 좋아요! ${city} 쪽 깔끔한 식당 알아볼까요? 🍣` : "저는 회랑 해산물 쪽도 너무 좋아요! 깔끔한 식당 알아볼까요? 🍣"
            ],
            [
                (city) => city ? `감사합니다 사장님! ${city} 발품 뛰느라 쌓인 피로가 한 방에 풀리네요 🍻` : "감사합니다 사장님! 쌓인 피로가 한 방에 풀리네요 🍻",
                (city) => city ? `회식 끝나고 내일 아침엔 더 맑은 정신으로 ${city} 급매 잡아오겠습니다 💪` : "회식 끝나고 내일 아침엔 더 맑은 정신으로 급매 잡아오겠습니다 💪"
            ],
            [
                (city) => city ? `와 진짜요?! ${city} 야경 보이는 루프탑 레스토랑 어떨까요 사장님 🌃🥂` : "와 진짜요?! 야경 보이는 루프탑 레스토랑 어떨까요 사장님 🌃🥂",
                (city) => city ? `건물주 라이프 제대로 느끼네요! 사장님 모시고 일해서 정말 뿌듯합니다 ✨` : "건물주 라이프 제대로 느끼네요! 사장님 모시고 일해서 정말 뿌듯합니다 ✨"
            ],
            [
                (city) => city ? `사장님 센스 만점!! ${city} 쪽 업무 깔끔하게 마무리하고 합류할게요 🍽️` : "사장님 센스 만점!! 업무 깔끔하게 마무리하고 바로 합류할게요 🍽️",
                (city) => city ? `오늘 저녁은 숫자 계산 잠시 접어두고 맛있게 즐기시죠 사장님 😊` : "오늘 저녁은 숫자 계산 잠시 접어두고 맛있게 즐기시죠 사장님 😊"
            ]
        ]
    };

    const roleForSec = (secKey, fallbackRole) => {
        const info = secRoster[secKey];
        return (info && info.role) ? info.role : fallbackRole;
    };

    const cityFromRole = (role) => {
        if (!role || !role.endsWith(" 담당")) return "";
        return role.replace(/ 담당$/, "").trim();
    };

    const buildNextActionReply = () => {
        const bank = window.PHONE_NEXT_ACTION_DIALOGUES;
        const code = (phoneShell.dataset.phoneNextCode || (companyOp ? "COMPANY_STEADY" : "RE_STEADY")).trim();
        const detail = (phoneShell.dataset.phoneNextDetail || "현재 자금과 성장 지표를 점검해 보세요.").trim();
        const targetRaw = (phoneShell.dataset.phoneNextTarget || "").trim();
        const scenario = bank?.scenarios?.[code] || bank?.scenarios?.[companyOp ? "COMPANY_STEADY" : "RE_STEADY"];
        const honorific = companyOp ? "대표님" : "사장님";
        const members = companyOp
            ? ["secretary-6", "secretary-5", "secretary-3", "secretary-2", "secretary-1", "secretary-4"]
            : (currentMembers.length > 0 ? currentMembers : ["secretary-1"]);
        const count = members.length;
        const tier = count <= 1 ? "solo" : (count <= 3 ? "duo" : "team");
        const pool = (scenario && scenario[tier]) || [["{honorific}, 지금 추천 행동은 {detail} 입니다."]];
        const script = pool[replySeq % pool.length];

        let action = null;
        if (targetRaw) {
            const label = scenario?.actionLabel || "바로 이동하기 →";
            if (targetRaw.startsWith("href:")) {
                const href = targetRaw.slice(5);
                if (href.startsWith("/") && !href.startsWith("//")) action = { label, kind: "href", value: href };
            } else if (targetRaw.startsWith("city:")) {
                action = { label, kind: "city", value: targetRaw.slice(5) };
            } else if (targetRaw.startsWith("app:")) {
                action = { label, kind: "app", value: targetRaw.slice(4) };
            } else if (targetRaw.startsWith("companyNav:")) {
                action = { label, kind: "companyNav", value: targetRaw.slice(11) };
            }
        }

        const out = [];
        for (let i = 0; i < script.length; i += 1) {
            const secKey = members[(replySeq + i) % members.length];
            const secRole = companyOp
                ? ({ "secretary-1": "서비스운영", "secretary-2": "AI개발", "secretary-3": "영업마케팅", "secretary-4": "인사조직", "secretary-5": "전략재무", "secretary-6": "총괄" }[secKey] || "비서실")
                : roleForSec(secKey, "전담비서");
            const text = script[i]
                .replace(/\{detail\}/g, detail)
                .replace(/\{honorific\}/g, honorific);
            out.push({
                secKey,
                role: secRole,
                text,
                action: (i === script.length - 1) ? action : null
            });
        }
        return out;
    };

    const ceoReplyPresets = {
        URGENT: {
            ceo: "지금 제일 급하게 챙겨야 할 일 보고해줘 📋",
            dynamic: () => {
                const secKey = pickActiveSec("secretary-6", 0);
                if (!secKey) return [];
                return [{ secKey, role: companyOp ? "총괄" : roleForSec(secKey, "전담비서"), text: phoneShell.dataset.phoneUrgent || "현재 급한 안건이 없어요!" }];
            }
        },
        ASSETS: {
            ceo: "오늘 기준 내 자산·시세 요약해줘 📊",
            dynamic: () => {
                const secKey = pickActiveSec("secretary-5", 1);
                if (!secKey) return [];
                return [{ secKey, role: companyOp ? "전략재무" : roleForSec(secKey, "전담비서"), text: phoneShell.dataset.phoneAsset || "지갑 앱에서 상세 자산을 확인하실 수 있습니다!" }];
            }
        },
        NEXT_ACTION: {
            ceoDynamic: () => {
                const prompts = window.PHONE_NEXT_ACTION_DIALOGUES?.prompts?.[companyOp ? "company" : "realestate"]
                    || ["지금 제일 먼저 뭘 하면 좋을까? 🧭"];
                return prompts[replySeq % prompts.length];
            },
            dynamic: () => buildNextActionReply()
        },
        COFFEE: {
            ceo: "다들 고생 많았어! 오늘 오후 커피는 내가 쏜다 ☕",
            reactions: [
                [
                    { secKey: "secretary-3", role: "영업마케팅", text: "오예!! 대표님 최고예요!! 아아 벤티 사이즈 바로 시키겠습니다 🔥" },
                    { secKey: "secretary-2", role: "AI개발", text: "카페인 수혈 감사합니다 대표님… 업무 속도가 두 배 빨라질 듯요 ☕" }
                ],
                [
                    { secKey: "secretary-1", role: "서비스운영", text: "야간조 몫까지 넉넉히 챙겨두겠습니다! 감사해요 대표님 🙌" },
                    { secKey: "secretary-5", role: "전략재무", text: "복리후생비 한도 내에서 깔끔하게 처리했습니다. 맛있게 드세요!" }
                ],
                [
                    { secKey: "secretary-4", role: "인사조직", text: "전 부서 슬랙에 대표님 커피 공지 올렸더니 환호성이 터졌어요!! 🎉" },
                    { secKey: "secretary-6", role: "총괄", text: "이런 소소한 복지가 조직 사기에 정말 큰 힘이 돼요. 감사해요 대표님 ☕" }
                ],
                [
                    { secKey: "secretary-2", role: "AI개발", text: "방금 모델 학습 돌리다 졸릴 뻔했는데… 에스프레소 투샷으로 살았습니다 🫡" },
                    { secKey: "secretary-1", role: "서비스운영", text: "개발 비서님, 커피 마시고 오늘은 제발 야근 말고 일찍 들어가세요 ㅎㅎ" }
                ],
                [
                    { secKey: "secretary-3", role: "영업마케팅", text: "달달한 카라멜 마끼아또로 당 충전 완료! 오후 B2B 미팅 찢고 올게요 ✨" },
                    { secKey: "secretary-4", role: "인사조직", text: "논커피 메뉴도 같이 주문해 둘게요! 전 직원 만족도 100%입니다 🧋" }
                ],
                [
                    { secKey: "secretary-5", role: "전략재무", text: "커피값 대비 생산성 상승분을 계산해 보니 ROI가 압도적이네요. 훌륭한 투자입니다 📊" },
                    { secKey: "secretary-6", role: "총괄", text: "재무 비서님, 오늘은 계산기 잠시 내려놓고 아메리카노 한 잔 즐기시죠 😅" }
                ],
                [
                    { secKey: "secretary-1", role: "서비스운영", text: "관제실 서버실 온도보다 대표님 마음이 훨씬 따뜻하네요 ☕💛" },
                    { secKey: "secretary-3", role: "영업마케팅", text: "사내 카페 바리스타님한테 디저트도 몇 개 부탁드려도 될까요 대표님? 🥐" }
                ],
                [
                    { secKey: "secretary-6", role: "총괄", text: "잠시 숨 돌리고 오후 일정 깔끔하게 달려볼게요. 감사해요 대표님!" },
                    { secKey: "secretary-2", role: "AI개발", text: "카페인 힘으로 다음 벤치마크 점수 쭉 끌어올려 놓겠습니다 💻🔥" }
                ]
            ]
        },
        DINNER: {
            ceo: "이번 주 고생 많았는데 다 같이 회식 한 번 쏠게! 메뉴 골라봐 🍖",
            reactions: [
                [
                    { secKey: "secretary-3", role: "영업마케팅", text: "와아!! 한우 오마카세 예약 바로 알아볼까요?! 😍" },
                    { secKey: "secretary-5", role: "전략재무", text: "진정하세요… 그래도 실적이 좋으니 한우까지 승인하겠습니다 🥩" }
                ],
                [
                    { secKey: "secretary-4", role: "인사조직", text: "전원 자율 참여로 공지 올리겠습니다! 벌써 단톡방이 들썩이네요 🎉" },
                    { secKey: "secretary-6", role: "총괄", text: "대표님 덕분에 분위기가 정말 좋아요. 일정 조율해서 올릴게요!" }
                ],
                [
                    { secKey: "secretary-2", role: "AI개발", text: "와… 며칠 동안 코드만 보다가 고기 냄새 맡을 생각하니 눈물이 다 나네요 🥹🍖" },
                    { secKey: "secretary-1", role: "서비스운영", text: "운영팀 장애 모니터링 교대조 편성해 뒀으니 다 같이 편하게 즐기시죠! 🍻" }
                ],
                [
                    { secKey: "secretary-3", role: "영업마케팅", text: "이번 달 신규 가입자 목표 달성 축하 파티 겸 제대로 가시죠!! 🥂✨" },
                    { secKey: "secretary-4", role: "인사조직", text: "핵심인재 분들 리텐션 점수 오늘 저녁에 확 올라가겠는데요? ㅎㅎ" }
                ],
                [
                    { secKey: "secretary-5", role: "전략재무", text: "법인카드 한도 넉넉히 열어뒀습니다. 오늘은 예산 걱정 말고 편히 드세요 💳" },
                    { secKey: "secretary-2", role: "AI개발", text: "재무 비서님이 저렇게 말씀하시는 날은 진짜 축제의 날입니다 🎊" }
                ],
                [
                    { secKey: "secretary-1", role: "서비스운영", text: "속 든든한 한우 구이에 냉면 조합 강력 추천합니다! 🥩🍜" },
                    { secKey: "secretary-6", role: "총괄", text: "사옥 근처 프라이빗 룸으로 깔끔하게 예약 잡아둘게요 대표님!" }
                ],
                [
                    { secKey: "secretary-4", role: "인사조직", text: "신입 팀원들도 대표님이랑 편하게 인사할 수 있어서 너무 좋아할 거예요 😊" },
                    { secKey: "secretary-3", role: "영업마케팅", text: "건배사는 대표님께서 멋지게 한 마디 부탁드립니다! 글로벌 1위 가즈아!! 🚀" }
                ],
                [
                    { secKey: "secretary-6", role: "총괄", text: "오늘 저녁은 업무 이야기 금지령 내릴까요? 다들 푹 쉬고 재충전하시죠 🍽️" },
                    { secKey: "secretary-5", role: "전략재무", text: "찬성입니다! 내일 아침부터 다시 치열하게 달려보겠습니다 대표님 🙌" }
                ]
            ]
        }
    };

    let replySeq = 0;
    phoneShell.querySelectorAll("[data-phone-ceo-reply]").forEach((btn) => {
        btn.addEventListener("click", () => {
            if (!companyOp && currentMembers.length === 0) return;
            const replyKey = btn.dataset.phoneCeoReply;
            const preset = ceoReplyPresets[replyKey];
            if (!preset) return;
            const activeCount = companyOp ? 6 : currentMembers.length;
            const ceoText = typeof preset.ceoDynamic === "function" ? preset.ceoDynamic() : preset.ceo;
            const ceoBubble = appendLiveBubble(true, null, companyOp ? "CEO" : "사장님", ceoText, activeCount);
            safeTick();
            let list;
            if (preset.dynamic) {
                list = preset.dynamic();
            } else if (!companyOp && preCompanyQuickReactions[replyKey]) {
                const prePool = preCompanyQuickReactions[replyKey];
                const template = prePool[replySeq % prePool.length];
                const maxResponders = Math.min(template.length, currentMembers.length);
                list = [];
                for (let i = 0; i < maxResponders; i += 1) {
                    const secKey = currentMembers[(replySeq + i) % currentMembers.length];
                    const secRole = roleForSec(secKey, "전담비서");
                    const secCity = cityFromRole(secRole);
                    list.push({ secKey, role: secRole, text: template[i](secCity) });
                }
            } else {
                list = preset.reactions[replySeq % preset.reactions.length].map((item, idx) => ({
                    ...item,
                    secKey: pickActiveSec(item.secKey, idx)
                })).filter((item) => item.secKey);
            }
            replySeq += 1;
            const speakerNameOf = (item) => (item?.secKey && secRoster[item.secKey]?.name) || item?.role || "비서";
            // ① 안 읽음 숫자 순차 감소 → 읽음 완료 (여유로운 리듬)
            if (ceoBubble?.unreadEl) {
                if (activeCount > 2) {
                    scheduleReply(() => {
                        if (ceoBubble.unreadEl) ceoBubble.unreadEl.textContent = String(Math.max(1, Math.floor(activeCount / 2)));
                    }, 420);
                }
                scheduleReply(() => {
                    ceoBubble.unreadEl?.remove();
                }, 860);
            }
            // ② "OOO 님이 입력 중..." 충분히 노출 → 순차 답장 + ③ 말풍선 이모지 리액션
            if (list.length > 0) {
                scheduleReply(() => showTypingIndicator(speakerNameOf(list[0])), 620);
            }
            if (list.length > 0) list[0].reactions = { replyKey, activeCount };
            groupQueue.push(...list);
            list.forEach((item, idx) => {
                const arriveAt = 2150 + idx * 1850;
                scheduleReply(() => {
                    takeFromGroupQueue(item);
                    hideTypingIndicator();
                    appendLiveReply(item);
                    if (idx === 0) {
                        safeTick();
                        appendReactions(ceoBubble?.body, replyKey, activeCount);
                    }
                    if (idx + 1 < list.length) {
                        scheduleReply(() => showTypingIndicator(speakerNameOf(list[idx + 1])), 360);
                    }
                }, arriveAt);
            });
        });
    });

    // 6) 닫힌 상태 3.5초 미니 푸시 프리뷰 (고유 키 기반 중복 방지 + 방해금지 준수)
    let pushHideTimer = null;
    const showPhonePushToast = (pushKey, title, sub, app = "approvals", tab = "realestate") => {
        if (!pushToast || isDnd() || !pushKey || !title) return;
        if (!phoneShell.hidden && phoneShell.classList.contains("is-open")) return;
        let lastPush = "";
        try { lastPush = window.sessionStorage.getItem(STORAGE_LAST_PUSH) || ""; } catch {}
        if (pushKey === lastPush) return;
        try { window.sessionStorage.setItem(STORAGE_LAST_PUSH, pushKey); } catch {}
        const titleEl = pushToast.querySelector("[data-phone-push-title]") || pushToast.querySelector("strong");
        const subEl = pushToast.querySelector("[data-phone-push-sub]") || pushToast.querySelector("small");
        if (titleEl) titleEl.textContent = title;
        if (subEl) subEl.textContent = sub || "";
        pushToast.dataset.pushApp = app;
        pushToast.dataset.pushTab = tab;
        pushToast.dataset.pushKey = pushKey;
        pushToast.hidden = false;
        window.requestAnimationFrame(() => pushToast.classList.add("is-show"));
        if (pushHideTimer) window.clearTimeout(pushHideTimer);
        pushHideTimer = window.setTimeout(() => {
            pushToast.classList.remove("is-show");
            window.setTimeout(() => { pushToast.hidden = true; }, 240);
        }, 3800);
    };
    if (pushToast) {
        pushToast.addEventListener("click", () => {
            if (pushHideTimer) window.clearTimeout(pushHideTimer);
            openPhone(pushToast.dataset.pushApp || "approvals", pushToast.dataset.pushTab || "");
        });
        const initPushKey = pushToast.dataset.pushKey || "";
        const initTitle = pushToast.querySelector("[data-phone-push-title]")?.textContent?.trim() || "";
        const initSub = pushToast.querySelector("[data-phone-push-sub]")?.textContent?.trim() || "";
        if (initPushKey && initTitle) {
            showPhonePushToast(initPushKey, initTitle, initSub, pushToast.dataset.pushApp || "approvals", pushToast.dataset.pushTab || "");
        }
    }

    // 7) 알림 센터: 클릭 읽음/삭제 · 긴급 필터 · 모두 읽음 · 탭 카운트/홈 위젯 동기화 (로컬 저장)
    const readJsonArray = (key, fallback = []) => {
        try {
            const value = JSON.parse(window.localStorage.getItem(key) || "null");
            return Array.isArray(value) ? value : fallback;
        } catch { return fallback; }
    };
    const saveJson = (key, value) => {
        try { window.localStorage.setItem(key, JSON.stringify(value)); } catch {}
    };

    // 7-0) 서버 비서 능동 보고 + 신용/특화 톡 -> 해당 비서 1:1 DM 1회 자동 기록 (중복 방지)
    const ingestProactiveReports = () => {
        const nodes = [...phoneShell.querySelectorAll("[data-phone-proactive-reports] i")];
        if (nodes.length === 0 || !chatUiReady) return;
        const sent = new Set(readJsonArray(STORAGE_PROACTIVE_SENT));
        let added = false;
        nodes.forEach((node) => {
            const repKey = node.dataset.repKey || "";
            const secKey = node.dataset.repSecKey || "";
            const msg = node.dataset.repMsg || "";
            if (!repKey || !secKey || !msg || sent.has(repKey)) return;
            sent.add(repKey);
            const actLabel = node.dataset.repActLabel || "";
            const actKind = node.dataset.repActKind || "";
            const actTarget = node.dataset.repActTarget || "";
            const actions = (actLabel && actKind && actTarget)
                ? sanitizeDmActions([{ label: actLabel, kind: actKind, value: actTarget }])
                : [];
            const prev = readDmHistory(secKey);
            writeDmHistory(secKey, [...prev, {
                c: "proactive",
                her: msg,
                actions,
                t: "보고",
                s: currentDmStage()
            }]);
            incrementDmUnread(secKey);
            added = true;
        });
        if (added) {
            saveJson(STORAGE_PROACTIVE_SENT, [...sent].slice(-120));
            renderChatInbox();
        }
    };
    ingestProactiveReports();

    const notifyRoot = phoneShell.querySelector('[data-phone-app="approvals"]');
    const getAllNotifyCards = () => (notifyRoot ? [...notifyRoot.querySelectorAll(".company-phone-card")] : []);
    const notifyKeyFor = (card) => {
        if (card.dataset.notifyKey) return card.dataset.notifyKey;
        const pill = card.querySelector(".company-phone-pill")?.textContent?.trim() || "";
        const title = card.querySelector("strong")?.textContent?.trim()
            || card.querySelector("p")?.textContent?.trim() || "";
        const link = card.querySelector("a")?.getAttribute("href") || "";
        const action = card.querySelector("form")?.getAttribute("action") || "";
        return `${pill}|${title}|${link}|${action}`;
    };
    const bindNotifyCard = (card, idx = 0) => {
        if (card.dataset.notifyBound === "1") return;
        card.dataset.notifyBound = "1";
        card.dataset.notifyKey = notifyKeyFor(card) || `card-${idx}`;
        if (card.dataset.notifyUrgent !== "1" && card.dataset.notifyUrgent !== "0") {
            const pill = card.querySelector(".company-phone-pill")?.textContent?.trim() || "";
            const title = card.querySelector("strong")?.textContent?.trim() || "";
            card.dataset.notifyUrgent = /긴급|과부하|주총|중재|수리|운영.?중단|연체|만기|딜레마|목표가/.test(`${pill} ${title}`) ? "1" : "0";
        }
        const actions = document.createElement("div");
        actions.className = "phone-notify-actions";
        const readBtn = document.createElement("button");
        readBtn.type = "button";
        readBtn.dataset.phoneNotifyRead = "1";
        readBtn.textContent = "읽음";
        const deleteBtn = document.createElement("button");
        deleteBtn.type = "button";
        deleteBtn.dataset.phoneNotifyDelete = "1";
        deleteBtn.textContent = "삭제";
        actions.append(readBtn);
        if (!card.closest('[data-phone-alert-pane="company"]')) actions.append(deleteBtn);
        card.append(actions);
        readBtn.addEventListener("click", (event) => {
            event.stopPropagation();
            const key = card.dataset.notifyKey;
            const read = new Set(readJsonArray(STORAGE_NOTIFY_READ));
            read.add(key);
            saveJson(STORAGE_NOTIFY_READ, [...read].slice(-120));
            applyNotifyState();
        });
        deleteBtn.addEventListener("click", (event) => {
            event.stopPropagation();
            const key = card.dataset.notifyKey;
            const deleted = new Set(readJsonArray(STORAGE_NOTIFY_DELETED));
            deleted.add(key);
            saveJson(STORAGE_NOTIFY_DELETED, [...deleted].slice(-120));
            applyNotifyState();
        });
        card.addEventListener("click", () => {
            const key = card.dataset.notifyKey;
            const read = new Set(readJsonArray(STORAGE_NOTIFY_READ));
            if (!read.has(key)) {
                read.add(key);
                saveJson(STORAGE_NOTIFY_READ, [...read].slice(-120));
                applyNotifyState();
            }
        });
    };
    getAllNotifyCards().forEach((card, idx) => bindNotifyCard(card, idx));

    const renderDynamicStockAlerts = () => {
        const container = phoneShell.querySelector("[data-phone-stock-dynamic-alerts]");
        if (!container) return;
        const hits = readJsonArray(STORAGE_STOCK_HIT_LOG);
        container.replaceChildren();
        hits.forEach((hit, idx) => {
            if (!hit || !hit.key || !hit.message) return;
            const card = document.createElement("article");
            card.className = "company-phone-card";
            card.dataset.notifyKey = `stock-hit|${hit.key}`;
            card.dataset.notifyUrgent = "1";
            const top = document.createElement("div");
            top.className = "company-phone-card-top";
            const pill = document.createElement("span");
            pill.className = "company-phone-pill";
            pill.textContent = "목표가 도달";
            top.append(pill);
            const p = document.createElement("p");
            p.textContent = hit.message;
            const link = document.createElement("a");
            link.className = "company-phone-action-btn secondary";
            link.href = `/main?view=stocks&stockKey=${encodeURIComponent(hit.stockKey || "")}`;
            link.textContent = "주식현황보기 →";
            card.append(top, p, link);
            container.append(card);
            bindNotifyCard(card, 1000 + idx);
        });
        container.hidden = container.children.length === 0;
        const emptyDefault = phoneShell.querySelector("[data-phone-stock-empty]");
        if (emptyDefault && container.children.length > 0) emptyDefault.hidden = true;
    };
    renderDynamicStockAlerts();

    const updateNotifyBadges = () => {
        const read = new Set(readJsonArray(STORAGE_NOTIFY_READ));
        const deleted = new Set(readJsonArray(STORAGE_NOTIFY_DELETED));
        const allCards = getAllNotifyCards();
        const unread = allCards.filter((card) => {
            const key = card.dataset.notifyKey;
            return !read.has(key) && !deleted.has(key);
        }).length;
        const setBadge = (host, count) => {
            if (!host) return;
            let badge = host.querySelector(".company-phone-fab-badge, em");
            if (count > 0) {
                if (!badge) {
                    badge = document.createElement("em");
                    if (host === phoneOpenBtn) badge.className = "company-phone-fab-badge";
                    host.append(badge);
                }
                badge.textContent = String(count);
                badge.hidden = false;
            } else if (badge) {
                badge.remove();
            }
        };
        const dmUnreadTotal = totalChatUnreadCount();
        setBadge(phoneOpenBtn, unread + dmUnreadTotal);
        setBadge(phoneShell.querySelector('[data-phone-dock-btn="approvals"]'), unread);
        setBadge(phoneShell.querySelector('[data-phone-dock-btn="chat"]'), dmUnreadTotal);
        // 탭별 카운트(부동산/주식/기업)도 독/FAB 배지와 동일하게 미읽음(읽음·삭제 제외) 기준으로 통일한다.
        if (notifyRoot) {
            ["realestate", "stock", "company"].forEach((tabKey) => {
                const pane = notifyRoot.querySelector(`[data-phone-alert-pane="${tabKey}"]`);
                const tabBtn = notifyRoot.querySelector(`[data-phone-alert-tab="${tabKey}"]`);
                if (!pane || !tabBtn) return;
                const remaining = [...pane.querySelectorAll(".company-phone-card")]
                    .filter((card) => {
                        const k = card.dataset.notifyKey;
                        return !read.has(k) && !deleted.has(k);
                    }).length;
                setBadge(tabBtn, remaining);
            });
        }
        // 홈 화면 "오늘의 브리핑" 위젯: 삭제된 알림 숨김 + 안 읽은 비서 문자 요약("설하은 새 메시지" / "설하은 외 N명 새 메시지")
        const unreadMap = readDmUnread();
        const unreadSecNames = Object.entries(unreadMap)
            .filter(([, cnt]) => Number(cnt) > 0)
            .map(([k]) => secRoster[k]?.name || k);
        phoneShell.querySelectorAll("[data-brief-notify-key]").forEach((row) => {
            const k = row.dataset.briefNotifyKey || "";
            if (k === "chat-unread-brief") {
                const textSpan = row.querySelector("span");
                if (unreadSecNames.length === 1) {
                    if (textSpan) textSpan.textContent = `${unreadSecNames[0]} 새 메시지`;
                    row.hidden = false;
                } else if (unreadSecNames.length > 1) {
                    if (textSpan) textSpan.textContent = `${unreadSecNames[0]} 외 ${unreadSecNames.length - 1}명 새 메시지`;
                    row.hidden = false;
                } else {
                    row.hidden = true;
                }
                return;
            }
            if (k) row.hidden = deleted.has(k);
        });
    };
    syncPhoneBadgesFn = () => {
        updateNotifyBadges();
        if (chatUiReady) renderChatInbox();
    };
    const applyNotifyState = () => {
        const read = new Set(readJsonArray(STORAGE_NOTIFY_READ));
        const deleted = new Set(readJsonArray(STORAGE_NOTIFY_DELETED));
        const urgentOnly = notifyRoot?.querySelector('[data-phone-notify-filter="urgent"].is-active');
        getAllNotifyCards().forEach((card) => {
            const key = card.dataset.notifyKey;
            card.classList.toggle("is-notify-read", read.has(key));
            card.hidden = deleted.has(key) || (!!urgentOnly && card.dataset.notifyUrgent !== "1");
        });
        if (notifyRoot) {
            notifyRoot.querySelectorAll("[data-phone-alert-pane]").forEach((pane) => {
                const cards = [...pane.querySelectorAll(".company-phone-card")];
                const defaultEmpty = pane.querySelector(".company-phone-empty");
                if (cards.length === 0) return;
                const anyVisible = cards.some((card) => !card.hidden);
                if (defaultEmpty) defaultEmpty.hidden = anyVisible;
                let empty = pane.querySelector("[data-phone-notify-empty]");
                if (!empty) {
                    empty = document.createElement("p");
                    empty.className = "phone-notify-filter-empty";
                    empty.dataset.phoneNotifyEmpty = "1";
                    empty.textContent = "표시할 알림이 없습니다.";
                    pane.append(empty);
                }
                empty.hidden = anyVisible || (defaultEmpty && !defaultEmpty.hidden);
            });
        }
        updateNotifyBadges();
    };
    notifyRoot?.querySelectorAll("[data-phone-notify-filter]").forEach((btn) => {
        btn.addEventListener("click", () => {
            notifyRoot.querySelectorAll("[data-phone-notify-filter]").forEach((b) => b.classList.toggle("is-active", b === btn));
            applyNotifyState();
        });
    });
    notifyRoot?.querySelector("[data-phone-notify-mark-all]")?.addEventListener("click", () => {
        const read = new Set(readJsonArray(STORAGE_NOTIFY_READ));
        getAllNotifyCards().forEach((card) => read.add(card.dataset.notifyKey));
        saveJson(STORAGE_NOTIFY_READ, [...read].slice(-120));
        applyNotifyState();
    });
    applyNotifyState();

    // 8) 증권 감시 앱 (실시간 시세 조회 · 닫힌 상태 백그라운드 목표가 감시 · 주식 알림함 연동)
    const loadWatchlist = () => readJsonArray(STORAGE_WATCHLIST).filter((key) => typeof key === "string");
    const loadPriceAlerts = () => {
        try {
            const value = JSON.parse(window.localStorage.getItem(STORAGE_PRICE_ALERTS) || "{}");
            return value && typeof value === "object" && !Array.isArray(value) ? value : {};
        } catch { return {}; }
    };
    const evaluateWatchlistHits = (quotes, { silent = false } = {}) => {
        const watchlist = loadWatchlist();
        const alerts = loadPriceAlerts();
        const quoteByKey = new Map((quotes || []).map((q) => [q.key, q]));
        const hitMessages = [];
        let alertsChanged = false;
        let hitLogChanged = false;
        const hitLog = readJsonArray(STORAGE_STOCK_HIT_LOG);
        watchlist.forEach((key) => {
            const q = quoteByKey.get(key);
            const saved = alerts[key];
            if (!q || !saved) return;
            const savedTarget = Number(saved.target);
            if (!Number.isFinite(savedTarget) || savedTarget <= 0) {
                delete alerts[key];
                alertsChanged = true;
                return;
            }
            const currentPrice = Number(q.currentPrice);
            const dirLabel = saved.direction === "below" ? "이하" : "이상";
            const hit = saved.direction === "below" ? currentPrice <= savedTarget : currentPrice >= savedTarget;
            if (hit && !saved.triggered) {
                const msg = `${q.name} 목표가 ${savedTarget.toLocaleString("ko-KR")}원(${dirLabel}) 도달 (현재 ${q.priceText})`;
                const hitSeq = (Number(saved.hitSeq) || 0) + 1;
                hitMessages.push(msg);
                alerts[key] = { ...saved, triggered: true, hitSeq };
                alertsChanged = true;
                const hitKey = `${key}:${saved.direction}:${savedTarget}:${hitSeq}`;
                const condKey = `${key}:${saved.direction}:${savedTarget}`;
                hitLog.unshift({ key: hitKey, stockKey: key, message: msg, ts: Date.now() });
                hitLogChanged = true;
                if (!silent) {
                    showPhonePushToast(`stock-hit|${hitKey}`, `[주식 목표가] ${q.name}`, msg, "approvals", "stock");
                }
                // 주식 담당 비서 1:1 DM에도 조건별 1회 능동 보고 기록 (재도달 시 DM 도배 방지)
                if (chatUiReady && currentMembers.length > 0) {
                    const sent = new Set(readJsonArray(STORAGE_PROACTIVE_SENT));
                    const dmKey = `stock-hit-dm|${condKey}`;
                    if (!sent.has(dmKey)) {
                        sent.add(dmKey);
                        const secKey = currentMembers.includes("secretary-3") ? "secretary-3" : currentMembers[0];
                        const honorific = companyOp ? "대표님" : "사장님";
                        const prev = readDmHistory(secKey);
                        writeDmHistory(secKey, [...prev, {
                            c: "proactive",
                            her: `${honorific}, 관심종목 ${msg}! 주식 화면에서 공시와 차트를 확인해 보세요.`,
                            actions: sanitizeDmActions([
                                { label: "종목 확인 →", kind: "href", value: `/main?view=stocks&stockKey=${encodeURIComponent(key)}` }
                            ]),
                            t: "보고",
                            s: currentDmStage()
                        }]);
                        saveJson(STORAGE_PROACTIVE_SENT, [...sent].slice(-120));
                        incrementDmUnread(secKey);
                        renderChatInbox();
                    }
                }
            } else if (!hit && saved.triggered) {
                alerts[key] = { ...saved, triggered: false };
                alertsChanged = true;
            }
        });
        if (alertsChanged) saveJson(STORAGE_PRICE_ALERTS, alerts);
        if (hitLogChanged) {
            saveJson(STORAGE_STOCK_HIT_LOG, hitLog.slice(0, 20));
            renderDynamicStockAlerts();
            applyNotifyState();
        }
        return hitMessages;
    };
    async function loadPhoneSecurities(force = false) {
        if (securitiesLoading) return;
        if (securitiesLoaded && !force) {
            renderPhoneSecurities();
            return;
        }
        const status = phoneShell.querySelector("[data-phone-securities-status]");
        const empty = phoneShell.querySelector("[data-phone-securities-empty]");
        const list = phoneShell.querySelector("[data-phone-securities-list]");
        const select = phoneShell.querySelector("[data-phone-stock-select]");
        if (!list) return;
        securitiesLoading = true;
        if (status && !list.querySelector("[data-watch-card]")) status.textContent = "최신 시세를 불러오는 중입니다...";
        try {
            const response = await fetch("/api/phone/stocks", { cache: "no-store" });
            if (response.status === 401) {
                window.location.href = "/login";
                return;
            }
            if (!response.ok) throw new Error("http");
            const data = await response.json();
            if (data?.locked) {
                securitiesLoaded = true;
                list.replaceChildren();
                const watchAdd = phoneShell.querySelector(".phone-security-watch-add");
                if (watchAdd) watchAdd.hidden = true;
                if (empty) { empty.hidden = false; empty.querySelector("strong").textContent = "주식 콘텐츠가 잠겨 있습니다."; empty.querySelector("small").textContent = "주식 계좌 개설 후 시세와 관심종목을 확인할 수 있습니다."; }
                if (status) status.textContent = "";
                return;
            }
            securitiesQuotes = Array.isArray(data?.quotes) ? data.quotes : [];
            securitiesLoaded = true;
            const watchAdd = phoneShell.querySelector(".phone-security-watch-add");
            if (watchAdd) watchAdd.hidden = false;
            if (status) status.textContent = "";
            fillStockSelect(select);
            // 이미 보고 있던 목록은 시세만 바꿔 입력하던 목표가를 지우지 않는다.
            evaluateWatchlistHits(securitiesQuotes);
            if (!updatePhoneSecuritiesPricesInPlace()) renderPhoneSecurities();
        } catch {
            if (status) status.textContent = "시세를 불러오지 못했습니다. 잠시 후 다시 시도해주세요.";
        } finally {
            securitiesLoading = false;
        }
    }
    function fillStockSelect(select) {
        if (!select) return;
        const picked = select.value;
        select.replaceChildren();
        const placeholder = document.createElement("option");
        placeholder.value = "";
        placeholder.textContent = "관심종목 선택";
        select.append(placeholder);
        securitiesQuotes.forEach((q) => {
            const option = document.createElement("option");
            option.value = q.key;
            option.textContent = `${q.name} · ${q.priceText} (${q.changePercentText})`;
            select.append(option);
        });
        select.value = picked;
    }
    /** 화면을 이어받을 때 쓰는 지난 시세에는 새 종목이 없을 수 있어, 그때는 관심 목록을 정리하지 않는다. */
    function renderPhoneSecurities({ latest = true } = {}) {
        const status = phoneShell.querySelector("[data-phone-securities-status]");
        const empty = phoneShell.querySelector("[data-phone-securities-empty]");
        const list = phoneShell.querySelector("[data-phone-securities-list]");
        const alertsEl = phoneShell.querySelector("[data-phone-securities-alerts]");
        if (!list) return;
        const watchlist = loadWatchlist();
        const alerts = loadPriceAlerts();
        const quoteByKey = new Map((securitiesQuotes || []).map((q) => [q.key, q]));
        const validKeys = watchlist.filter((key) => quoteByKey.has(key));
        if (latest && validKeys.length !== watchlist.length) saveJson(STORAGE_WATCHLIST, validKeys);
        list.replaceChildren();
        if (empty) empty.hidden = validKeys.length > 0;
        const hitMessages = [];
        validKeys.forEach((key) => {
            const q = quoteByKey.get(key);
            if (!q) return;
            const card = document.createElement("article");
            card.className = "company-phone-card";
            card.dataset.watchCard = key;
            const top = document.createElement("div");
            top.className = "company-phone-card-top";
            const pill = document.createElement("span");
            pill.className = "company-phone-pill";
            pill.textContent = "관심";
            const name = document.createElement("strong");
            name.textContent = q.name || key;
            const change = document.createElement("em");
            change.dataset.watchChange = "1";
            change.className = q.changeDirection === "up" ? "is-up" : q.changeDirection === "down" ? "is-down" : "";
            change.textContent = q.changePercentText || "";
            top.append(pill, name, change);
            const price = document.createElement("p");
            price.dataset.watchPrice = "1";
            price.textContent = `${q.priceText || "-"} · 보유 ${Number(q.quantity || 0).toLocaleString("ko-KR")}주${Number(q.quantity || 0) > 0 ? ` · 평가 ${q.valuationProfitText || "-"}` : ""}`;
            const alertRow = document.createElement("div");
            alertRow.className = "phone-security-alert-row";
            const dir = document.createElement("select");
            dir.dataset.watchDir = "1";
            [["above", "이상"], ["below", "이하"]].forEach(([value, label]) => {
                const opt = document.createElement("option");
                opt.value = value;
                opt.textContent = label;
                dir.append(opt);
            });
            const target = document.createElement("input");
            target.type = "number";
            target.min = "0";
            target.step = "1";
            target.placeholder = "목표가";
            target.dataset.watchTarget = key;
            const saved = alerts[key];
            const savedTarget = Number(saved?.target);
            const validSaved = saved && Number.isFinite(savedTarget) && savedTarget > 0;
            if (validSaved) {
                target.value = savedTarget;
                dir.value = saved.direction === "below" ? "below" : "above";
            } else if (saved) {
                delete alerts[key];
            }
            const saveBtn = document.createElement("button");
            saveBtn.type = "button";
            saveBtn.className = "company-phone-action-btn secondary";
            saveBtn.dataset.watchSave = key;
            saveBtn.textContent = "목표 저장";
            const removeBtn = document.createElement("button");
            removeBtn.type = "button";
            removeBtn.className = "company-phone-action-btn secondary";
            removeBtn.dataset.watchRemove = key;
            removeBtn.textContent = "삭제";
            alertRow.append(dir, target, saveBtn, removeBtn);
            const detailLink = document.createElement("a");
            detailLink.className = "company-phone-action-btn secondary phone-security-detail-link";
            detailLink.href = `/main?view=stocks&stockKey=${encodeURIComponent(key)}`;
            detailLink.textContent = "주식현황보기 →";
            card.append(top, price, detailLink, alertRow);
            list.append(card);
        });
        const newHits = evaluateWatchlistHits(securitiesQuotes || []);
        if (alertsEl) {
            alertsEl.replaceChildren();
            const recentHits = readJsonArray(STORAGE_STOCK_HIT_LOG).slice(0, 5);
            const msgs = newHits.length > 0 ? newHits : recentHits.map((h) => h.message).filter(Boolean);
            msgs.forEach((message) => {
                const item = document.createElement("p");
                item.className = "phone-security-hit";
                item.textContent = message;
                alertsEl.append(item);
            });
        }
        if (status) status.textContent = validKeys.length === 0 ? "관심종목을 추가하면 시세를 여기서 확인합니다." : "";
    }

    // 백그라운드 실시간 목표가 감시 (폰이 닫혀 있어도 목표가 설정 종목이 있으면 15초마다 체크)
    const hasActivePriceAlert = () => {
        const watchlist = loadWatchlist();
        const alerts = loadPriceAlerts();
        return watchlist.some((key) => {
            const target = Number(alerts[key]?.target);
            return Number.isFinite(target) && target > 0;
        });
    };
    const updatePhoneSecuritiesPricesInPlace = () => {
        const list = phoneShell.querySelector("[data-phone-securities-list]");
        const alertsEl = phoneShell.querySelector("[data-phone-securities-alerts]");
        if (!list) return false;
        const quoteByKey = new Map((securitiesQuotes || []).map((q) => [q.key, q]));
        const cards = [...list.querySelectorAll("[data-watch-card]")];
        // 관심 목록이 바뀌었으면 시세만 고치지 않고 새로 그린다.
        if (cards.length === 0 || cards.map((card) => card.dataset.watchCard).join() !== loadWatchlist().join()) return false;
        cards.forEach((card) => {
            const q = quoteByKey.get(card.dataset.watchCard);
            if (!q) return;
            const change = card.querySelector("[data-watch-change]");
            if (change) {
                change.className = q.changeDirection === "up" ? "is-up" : q.changeDirection === "down" ? "is-down" : "";
                change.textContent = q.changePercentText || "";
            }
            const price = card.querySelector("[data-watch-price]");
            if (price) {
                price.textContent = `${q.priceText || "-"} · 보유 ${Number(q.quantity || 0).toLocaleString("ko-KR")}주${Number(q.quantity || 0) > 0 ? ` · 평가 ${q.valuationProfitText || "-"}` : ""}`;
            }
        });
        if (alertsEl) {
            alertsEl.replaceChildren();
            readJsonArray(STORAGE_STOCK_HIT_LOG).slice(0, 5).forEach((h) => {
                if (!h?.message) return;
                const item = document.createElement("p");
                item.className = "phone-security-hit";
                item.textContent = h.message;
                alertsEl.append(item);
            });
        }
        return true;
    };
    let bgStockChecking = false;
    const checkWatchlistTargetsBackground = async () => {
        if (bgStockChecking || !hasActivePriceAlert()) return;
        bgStockChecking = true;
        try {
            const response = await fetch("/api/phone/stocks", { cache: "no-store" });
            if (!response.ok) return;
            const data = await response.json();
            if (data?.locked || !Array.isArray(data?.quotes)) return;
            securitiesQuotes = data.quotes;
            securitiesLoaded = true;
            evaluateWatchlistHits(securitiesQuotes);
            if (!phoneShell.hidden && activePhoneApp === "securities") {
                if (!updatePhoneSecuritiesPricesInPlace()) {
                    renderPhoneSecurities();
                }
            }
        } catch {
            // 백그라운드 체크 실패는 조용히 무시
        } finally {
            bgStockChecking = false;
        }
    };
    window.setTimeout(() => { checkWatchlistTargetsBackground(); }, 1800);
    window.setInterval(() => { checkWatchlistTargetsBackground(); }, 15000);

    phoneShell.querySelector("[data-phone-stock-add]")?.addEventListener("click", () => {
        const select = phoneShell.querySelector("[data-phone-stock-select]");
        const key = select?.value;
        if (!key) return;
        const watchlist = loadWatchlist();
        if (!watchlist.includes(key)) {
            watchlist.push(key);
            saveJson(STORAGE_WATCHLIST, watchlist);
            document.dispatchEvent(new CustomEvent("stock-watchlist-updated", { detail: { source: "phone" } }));
        }
        select.value = "";
        renderPhoneSecurities();
    });
    phoneShell.querySelector("[data-phone-securities-refresh]")?.addEventListener("click", () => {
        loadPhoneSecurities(true);
    });
    phoneShell.querySelectorAll("[data-phone-city-jump]").forEach((link) => {
        link.addEventListener("click", (event) => {
            const city = link.dataset.phoneCityJump || "";
            if (!city) return;
            event.preventDefault();
            const buildingId = link.dataset.phoneBuildingId || "";
            const deepLinkKind = link.dataset.phoneDeepLink || "DETAIL";
            if (buildingId || deepLinkKind) {
                try {
                    window.sessionStorage.setItem(SESSION_PENDING_BUILDING_JUMP, JSON.stringify({ buildingId, deepLinkKind }));
                } catch {}
            }
            const form = document.createElement("form");
            form.method = "post";
            form.action = "/city";
            const input = document.createElement("input");
            input.type = "hidden";
            input.name = "city";
            input.value = city;
            form.append(input);
            document.body.append(form);
            form.requestSubmit();
        });
    });

    // 건물 관리 앱 딥링크 및 #loan-panel 해시 복원 (은행 탭 자동 활성화 또는 건물 상세 드로어 자동 오픈)
    const focusBankLoanPanel = () => {
        const bankTab = document.querySelector('[data-ops-tab="bank"]');
        if (bankTab && bankTab.getAttribute("aria-selected") !== "true") {
            bankTab.click();
        }
        const loanPanel = document.getElementById("loan-panel") || document.querySelector('[data-schedule-target="notice-loan-interest"]');
        if (loanPanel) {
            window.requestAnimationFrame(() => {
                loanPanel.scrollIntoView({ behavior: "smooth", block: "center" });
                loanPanel.focus({ preventScroll: true });
            });
        }
    };
    (() => {
        let pending = null;
        try {
            const raw = window.sessionStorage.getItem(SESSION_PENDING_BUILDING_JUMP);
            if (raw) {
                pending = JSON.parse(raw);
                window.sessionStorage.removeItem(SESSION_PENDING_BUILDING_JUMP);
            }
        } catch {}
        if (!pending && window.location.hash === "#loan-panel") {
            window.requestAnimationFrame(focusBankLoanPanel);
            return;
        }
        if (!pending) return;
        window.requestAnimationFrame(() => {
            if (pending.deepLinkKind === "MORTGAGE") {
                focusBankLoanPanel();
                return;
            }
            if (pending.buildingId) {
                const slot = document.querySelector(`.building-slot.owned[data-building-id="${CSS.escape(String(pending.buildingId))}"]`);
                if (slot) {
                    // 이미 펼쳐 둔 건물을 다시 누르면 접히므로 그대로 둔다.
                    if (!slot.classList.contains("selected")) slot.click();
                    slot.scrollIntoView({ behavior: "smooth", block: "center" });
                }
            }
        });
    })();
    window.addEventListener("hashchange", () => {
        if (window.location.hash === "#loan-panel") {
            focusBankLoanPanel();
        }
    });
    phoneShell.querySelector("[data-phone-securities-list]")?.addEventListener("click", (event) => {
        const save = event.target.closest("[data-watch-save]");
        if (save) {
            const key = save.dataset.watchSave;
            const card = save.closest(".company-phone-card");
            const target = Number(card?.querySelector("[data-watch-target]")?.value || 0);
            const direction = card?.querySelector("[data-watch-dir]")?.value || "above";
            const alerts = loadPriceAlerts();
            if (Number.isFinite(target) && target > 0) {
                alerts[key] = { target, direction, triggered: false };
            } else {
                // 목표가를 비우고 저장하면 해당 알림을 해제한다.
                delete alerts[key];
            }
            saveJson(STORAGE_PRICE_ALERTS, alerts);
            renderPhoneSecurities();
        }
        const remove = event.target.closest("[data-watch-remove]");
        if (remove) {
            saveJson(STORAGE_WATCHLIST, loadWatchlist().filter((key) => key !== remove.dataset.watchRemove));
            const alerts = loadPriceAlerts();
            delete alerts[remove.dataset.watchRemove];
            saveJson(STORAGE_PRICE_ALERTS, alerts);
            renderPhoneSecurities();
            document.dispatchEvent(new CustomEvent("stock-watchlist-updated", { detail: { source: "phone" } }));
        }
    });
    document.addEventListener("stock-watchlist-updated", (event) => {
        if (event.detail?.source === "phone") return;
        if (securitiesLoaded) renderPhoneSecurities();
    });

    // 날짜가 바뀌어 화면을 새로 그려도 보던 앱, 대화, 스크롤, 입력을 그대로 이어 준다. 이벤트 창은 휴대폰 위에 뜬다.
    const captureGroupChat = () => {
        const bubbles = liveReplies.cloneNode(true);
        bubbles.querySelectorAll("[data-phone-typing], .phone-msg-unread").forEach((el) => el.remove());
        // 위쪽을 읽는 중이면 읽던 말이 밀려나지 않게 줄이지 않는다.
        while (isAtBottom(chatScroll) && bubbles.childElementCount > 60) bubbles.firstElementChild.remove();
        return { html: bubbles.innerHTML, queue: groupQueue, topic: topicLabel?.textContent || "", threadIdx: currentThreadIdx, starterSeq, replySeq };
    };
    setupPhoneKeep({
        storageKey: SESSION_PHONE_VIEW,
        capture: () => {
            if (phoneShell.hidden || !phoneShell.classList.contains("is-open")) return null;
            const inChat = activePhoneApp === "chat" && !chatConversation.hidden;
            return {
                app: activePhoneApp,
                folder: !!folderPopover && !folderPopover.hidden,
                urgentOnly: !!notifyRoot?.querySelector('[data-phone-notify-filter="urgent"].is-active'),
                group: inChat && dmPane.hidden,
                dm: inChat && !dmPane.hidden ? dmState.key : "",
                dmChat: inChat && !dmPane.hidden ? dmChatCache[dmState.key] || null : null,
                live: liveReplies ? captureGroupChat() : null,
                quotes: activePhoneApp === "securities" && securitiesLoaded ? securitiesQuotes : [],
                showcase: activePhoneApp === "showcase" ? phoneRecords.captureState() : null,
                surface: captureSurface(phoneShell)
            };
        },
        restore: (view) => {
            if (view.quotes.length > 0) {
                securitiesQuotes = view.quotes;
                securitiesLoaded = true;
                fillStockSelect(phoneShell.querySelector("[data-phone-stock-select]"));
                renderPhoneSecurities({ latest: false });
            }
            if (view.app === "showcase" && view.showcase) {
                phoneRecords.primeRestore(view.showcase);
            }
            openPhone(view.app, "", true);
            // 닫혔다 열린 것처럼 보이지 않게 여는 움직임 없이 바로 보여 준다.
            phoneShell.classList.add("is-open");
            if (folderPopover) folderPopover.hidden = !view.folder;
            if (view.urgentOnly) notifyRoot?.querySelector('[data-phone-notify-filter="urgent"]')?.click();
            if (view.live) {
                liveReplies.innerHTML = view.live.html;
                currentThreadIdx = view.live.threadIdx % Math.max(1, groupThreadsAll.length);
                starterSeq = view.live.starterSeq;
                replySeq = view.live.replySeq;
                if (topicLabel && view.live.topic) topicLabel.textContent = view.live.topic;
            }
            if (view.group) {
                openGroupChat();
            } else if (view.dm) {
                if (view.dmChat) dmChatCache[view.dm] = view.dmChat;
                openDmChat(view.dm, { silent: true });
            }
            restoreSurface(phoneShell, view.surface);
            if (view.group && view.live) resumeGroupReplies(view.live.queue);
        }
    });
})();
const titlePromotion = document.querySelector("[data-title-promotion]");
const titlePromotionPlayer = document.body.dataset.achievementPlayer || "default";
const titlePromotionText = titlePromotion ? titlePromotion.textContent.trim() : "";
if (!detached) void buildingDealShown.then(async () => {
    if (isEffectBlocked()) {
        // 리로드로 창이 닫혀 서버 flash 문구가 사라져도 다음 화면에서 이어서 보여 준다.
        takePendingTitlePromotion(window.sessionStorage, titlePromotionPlayer, titlePromotionText, true);
        const clear = await waitForClearStage();
        if (!clear) return;
    }
    const text = takePendingTitlePromotion(window.sessionStorage, titlePromotionPlayer, titlePromotionText, false);
    if (!text) return;
    let banner = titlePromotion;
    if (!banner) {
        banner = document.createElement("div");
        banner.className = "title-promotion";
        banner.setAttribute("data-title-promotion", "");
        banner.hidden = true;
        document.body.append(banner);
    }
    banner.textContent = text;
    banner.hidden = false;
    window.requestAnimationFrame(() => banner.classList.add("show"));
    window.setTimeout(() => banner.classList.remove("show"), 2600);
    window.setTimeout(() => { banner.hidden = true; }, 3100);
});
document.querySelectorAll('dialog[data-auto-open-modal="1"]').forEach(async (dlg) => {
    // 개업 장면이 같은 내용을 보여 주므로, 장면이 꺼져 있거나 나오지 못했을 때만 표로 알린다.
    if (dlg.id === "specialized-conversion-dialog" && await buildingDealShown) return dlg.remove();
    if (!dlg.open && typeof dlg.showModal === "function") {
        try { dlg.showModal(); } catch { dlg.setAttribute("open", ""); }
    }
    dlg.addEventListener("close", () => {
        dlg.removeAttribute("data-auto-open-modal");
        syncGamePauseState();
    });
    syncGamePauseState();
});
(() => {
    const formatKoreanExact = (rawValue) => {
        const cleaned = String(rawValue ?? "").replace(/[^\d]/g, "");
        if (!cleaned) return "";
        const num = Number(cleaned);
        if (!Number.isFinite(num) || num <= 0) return "";
        const jo = Math.floor(num / 1e12);
        const eok = Math.floor((num % 1e12) / 1e8);
        const man = Math.floor((num % 1e8) / 1e4);
        const won = Math.floor(num % 1e4);
        const parts = [];
        if (jo > 0) parts.push(`${jo.toLocaleString("ko-KR")}조`);
        if (eok > 0) parts.push(`${eok.toLocaleString("ko-KR")}억`);
        if (man > 0) parts.push(`${man.toLocaleString("ko-KR")}만`);
        if (won > 0) parts.push(won.toLocaleString("ko-KR"));
        return parts.length > 0 ? `${parts.join(" ")}원` : "0원";
    };
    document.querySelectorAll("input[data-krw-preview-input]").forEach((input) => {
        const form = input.closest("form");
        if (!form) return;
        let preview = form.nextElementSibling;
        if (!preview || !preview.classList.contains("krw-input-preview")) {
            preview = document.createElement("small");
            preview.className = "krw-input-preview";
            preview.hidden = true;
            form.insertAdjacentElement("afterend", preview);
        }
        const update = () => {
            const text = formatKoreanExact(input.value);
            if (text) {
                preview.textContent = `입력 금액: ${text}`;
                preview.hidden = false;
            } else {
                preview.textContent = "";
                preview.hidden = true;
            }
        };
        input.addEventListener("input", update);
        update();
    });
})();
if (!document.querySelector(".company-workspace")) {
    document.querySelectorAll("[data-company-nav-target]").forEach((btn) => {
        btn.addEventListener("click", () => {
            const target = btn.dataset.companyNavTarget || "";
            if (!target) return;
            try { window.sessionStorage.setItem("buildingStory.pendingCompanyNavTarget", target); } catch {}
            moveToView("/main?view=company");
        });
    });
}
const openCompanyPromotion = () => setupCompanyPromotion({ hasBlockingOverlay, syncGamePauseState, playFanfareSound: playAnnualFanfareSound, playSfx, onAnnualReport: openAnnualReport });
// 사옥 완공 장면이 있으면 그 장면이 끝난 뒤 승급을 보여 준다.
if (document.querySelector("[data-building-deal]")) buildingDealShown.then(openCompanyPromotion);
else openCompanyPromotion();
keepFirstProductChoice();
void setupLaunchScene({ playSfx, syncGamePauseState });
if (document.querySelector("[data-company-listing-scene]")) {
    buildingDealShown.then(() => import("./company-listing-scene.js?v=1")).then(({ setupListingScene }) => setupListingScene({ playSfx, syncGamePauseState })).catch(() => {
        document.querySelector("[data-company-listing-scene]")?.remove();
        syncGamePauseState();
    });
}
if (document.querySelector("[data-company-award-scene]")) {
    buildingDealShown.then(() => import("./company-award-scene.js?v=1")).then(({ setupAwardScene }) => setupAwardScene({ playSfx, syncGamePauseState })).catch(() => {
        document.querySelector("[data-company-award-scene]")?.remove();
        syncGamePauseState();
    });
}
setupCompanySettlement({ hasBlockingOverlay: isEffectBlocked, syncGamePauseState, playGainSound: playCashGainSound, playSfx });
setupDelegationReport({ hasBlockingOverlay: isEffectBlocked, playSfx });
setupCompanyHqPhoto();
setupCompanyGlossary({ openHelpTopic: (topicId) => helpModal.openTopic(topicId) });
setupJobWork({ syncGamePauseState, playSfx, isBlocked: hasPausingOverlay });

if (detached) {
    startStockWindow(applySoftTick, () => stockOrderSubmitting || exchangePending || navigating || isPaperShowing(),
        (text, options) => gameToasts.push(text, options));
} else {
    window.stockPauseReason = () => {
        if (document.querySelector(".auction-modal:not([hidden])")) return "경매";
        if (document.querySelector("[data-annual-report-modal]:not([hidden]),[data-main-report][open]")) return "결산";
        if (document.querySelector("#confirmModal:not([hidden]),[data-company-command-dialog][open]")) return "계약";
        if (document.querySelector("[data-company-dilemma-modal][open],[data-company-agm-modal][open]")) return "결재";
        if (document.querySelector(".event-modal-backdrop:not([hidden])")) return "이벤트";
        return hasPausingOverlay() ? "열린 창" : "";
    };
    window.stockDuck = flag => {
        if (stockHost()) stockHost().ducked = flag;
        setSceneAudioDuck(flag || hasFullscreenScene());
    };
    let accountRead = 0;
    window.rereadStockAccount = async () => {
        if (stockPanelRoot()) window.receiveStockChange();
        const read = ++accountRead;
        const day = document.body.dataset.elapsedDays;
        try {
            const response = await fetch("/stocks/account");
            if (!response.ok) return;
            const balances = await response.json();
            // 읽는 사이 거래나 날짜가 더 진행됐으면 그 결과가 더 새것이다.
            const outdated = () => read !== accountRead || day !== document.body.dataset.elapsedDays || stockHost()?.current() !== window;
            if (outdated()) return;
            await applySoftTick({ ...balances, balancesOnly: true });
            if (outdated()) return;
            stockHost()?.changed(window, balances);
        } catch (error) { console.debug("[stock-account]", error); }
    };
    window.receiveStockChange = balances => {
        if (balances) accountRead += 1;
        if (balances) void applySoftTick({ ...balances, balancesOnly: true });
        if (balances && !stockPanelRoot()) return;
        const refresh = () => {
            if (navigating) stockHost()?.missMain();
            if (navigating || stockHost()?.current() !== window) return;
            if (ticking || exchangePending || stockOrderSubmitting || hasPausingOverlay() || document.querySelector("dialog[open]") ||
                document.activeElement?.matches("input,textarea,select")) {
                setTimeout(refresh, 500);
            } else finishDayNavigation({});
        };
        refresh();
    };
    setupStockButton(gameToasts);
}
const actionKey = "stockAction." + STOCK_PLAYER_ID;
if (sessionStorage.getItem(actionKey)) {
    sessionStorage.removeItem(actionKey);
    stockHost()?.changed(window);
}
