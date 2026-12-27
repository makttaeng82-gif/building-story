import { showCompanyTab } from "./company-tabs.js?v=1";
import { waitForUnblocked } from "./effect-gate.js?v=1";
import { isFrontPage } from "./front-page.js?v=1";
import {
    parseJsonData,
    playCompanyStageSequence,
    setCompanyStagePending,
    waitForFrontScreen
} from "./company-settlement-fx.js";

const FX_PREF_KEY = "buildingStory.pref.settlementFx";

function playerId() {
    return document.body?.dataset?.shortcutPlayer || document.body?.dataset?.achievementPlayer || "default";
}

function seenKeyName() {
    return `buildingStory.companySettlementSeen.${playerId()}`;
}

function firstShownKeyName() {
    return `buildingStory.companySettlementFirst.${playerId()}`;
}

function fxPlayedKeyName() {
    return `buildingStory.companySettlementFx.${playerId()}`;
}

function navDotKeyName() {
    return `buildingStory.companySettlementDot.${playerId()}`;
}

function readLocal(key) {
    try {
        return window.localStorage.getItem(key);
    } catch {
        return null;
    }
}

function writeLocal(key, value) {
    try {
        if (value === null) {
            window.localStorage.removeItem(key);
        } else {
            window.localStorage.setItem(key, value);
        }
    } catch {}
}

function isSettlementFxEnabled() {
    return readLocal(FX_PREF_KEY) !== "off";
}

function prefersReducedMotion() {
    return typeof window.matchMedia === "function"
        && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

function syncCompanyNavDot() {
    const viewMode = document.body?.dataset?.viewMode || "";
    const companyTab = document.querySelector('a.info-tab[data-shortcut-id="company"]');
    if (viewMode === "company") {
        writeLocal(navDotKeyName(), null);
        companyTab?.querySelector(".cs-nav-dot")?.remove();
        return;
    }
    if (!companyTab) {
        return;
    }
    const shouldShow = readLocal(navDotKeyName()) === "1";
    const existing = companyTab.querySelector(".cs-nav-dot");
    if (shouldShow && !existing) {
        const dot = document.createElement("span");
        dot.className = "cs-nav-dot";
        dot.setAttribute("aria-label", "새 월 정산 결과");
        dot.title = "새 월 정산 결과";
        companyTab.appendChild(dot);
    } else if (!shouldShow && existing) {
        existing.remove();
    }
}

export function handleCompanySettlementTickNotice(notice) {
    if (!notice || !String(notice).includes("기업 월 정산 완료")) {
        return;
    }
    const viewMode = document.body?.dataset?.viewMode || "";
    if (viewMode === "company") {
        return;
    }
    writeLocal(navDotKeyName(), "1");
    syncCompanyNavDot();
}

function animatePaidUsers(from, to, playGainSound) {
    const target = document.querySelector("[data-cg-paid-users]");
    if (!target || !Number.isFinite(from) || !Number.isFinite(to) || to <= from) {
        return Promise.resolve();
    }
    const finalText = target.textContent;
    if (typeof playGainSound === "function") {
        playGainSound();
    }
    const duration = 900;
    const start = performance.now();
    return new Promise((resolve) => {
        const step = (now) => {
            const t = Math.min(1, (now - start) / duration);
            const eased = 1 - Math.pow(1 - t, 3);
            const current = Math.round(from + (to - from) * eased);
            if (t < 1) {
                target.textContent = `${current.toLocaleString("ko-KR")}명`;
                window.requestAnimationFrame(step);
            } else {
                target.textContent = finalText;
                resolve();
            }
        };
        window.requestAnimationFrame(step);
    });
}

function openFirstSettlementDialog(bar, { syncGamePauseState, onDismiss }) {
    const bodySource = bar.querySelector("[data-cs-body]");
    if (!bodySource) {
        return;
    }
    const dialog = document.createElement("dialog");
    dialog.className = "cs-dialog";
    dialog.setAttribute("data-company-settlement-dialog", "");
    dialog.setAttribute("aria-label", bar.dataset.period || "첫 월 정산 결과");

    const head = document.createElement("header");
    head.className = "cs-dialog-head";
    const titleWrap = document.createElement("div");
    const h2 = document.createElement("h2");
    h2.textContent = bar.dataset.period || "첫 월 정산";
    const sub = document.createElement("p");
    sub.textContent = bar.dataset.headline || "";
    if (bar.dataset.tone) {
        sub.classList.add(`is-${bar.dataset.tone}`);
    }
    titleWrap.append(h2, sub);
    head.appendChild(titleWrap);

    const content = document.createElement("div");
    content.className = "cs-dialog-content";
    content.appendChild(bodySource.cloneNode(true));

    const foot = document.createElement("footer");
    foot.className = "cs-dialog-foot";
    const closeBtn = document.createElement("button");
    closeBtn.type = "button";
    closeBtn.className = "cs-dialog-close";
    closeBtn.textContent = "확인";
    closeBtn.addEventListener("click", () => dialog.close());
    const hint = document.createElement("p");
    hint.textContent = "매달 1일에 정산합니다. 지난 결과는 '최근 정산'에서 다시 볼 수 있습니다.";
    foot.append(hint, closeBtn);

    dialog.append(head, content, foot);
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", () => {
        onDismiss();
        dialog.remove();
        if (typeof syncGamePauseState === "function") {
            syncGamePauseState();
        }
    });

    document.body.appendChild(dialog);
    dialog.showModal();
    if (typeof syncGamePauseState === "function") {
        syncGamePauseState();
    }
    closeBtn.focus();
}

export function setupCompanySettlement({ hasBlockingOverlay, syncGamePauseState, playGainSound, playSfx } = {}) {
    syncCompanyNavDot();
    const bar = document.querySelector("[data-company-settlement]");
    if (!bar) {
        return;
    }
    const key = bar.dataset.key || "";
    const isFirst = bar.dataset.first === "true";
    const decisionUsers = Number(bar.dataset.decisionUsers || 0);
    const usersFrom = Number(bar.dataset.usersFrom || 0);
    const usersTo = Number(bar.dataset.usersTo || 0);
    const flowRaw = bar.querySelector("script[data-cs-flow]")?.textContent || bar.dataset.flow || "";
    const recordRaw = bar.querySelector("script[data-cs-record]")?.textContent || bar.dataset.record || "";
    const crisisRaw = bar.querySelector("script[data-cs-crisis]")?.textContent || bar.dataset.crisis || "";
    const flow = parseJsonData(flowRaw);
    const record = parseJsonData(recordRaw);
    const crisisParsed = parseJsonData(crisisRaw);
    const crisisEvents = Array.isArray(crisisParsed) ? crisisParsed : [];
    const newBadges = [bar.querySelector("[data-cs-new]"), document.querySelector("[data-cs-tab-new]")].filter(Boolean);

    const isNew = key !== "" && readLocal(seenKeyName()) !== key;
    newBadges.forEach((badge) => { badge.hidden = !isNew; });

    // 첫 정산 안내는 결과를 한 번 보면 사라진다.
    const openButton = document.querySelector("[data-company-open-settlement]");
    const notice = openButton?.closest("[data-company-tutorial-notice]");
    if (notice) {
        notice.hidden = !isNew;
    }
    openButton?.addEventListener("click", () => {
        showCompanyTab("records");
        bar.open = true;
        bar.scrollIntoView({ behavior: prefersReducedMotion() ? "auto" : "smooth", block: "center" });
        bar.querySelector("summary")?.focus();
    });

    const markSeen = () => {
        if (notice) {
            notice.hidden = true;
        }
        if (key) {
            writeLocal(seenKeyName(), key);
        }
        newBadges.forEach((badge) => { badge.hidden = true; });
    };

    bar.addEventListener("toggle", () => {
        if (bar.open) {
            markSeen();
        }
    });

    const isAborted = () => !bar.isConnected || !isFrontPage();
    const isBlocked = () => typeof hasBlockingOverlay === "function" && hasBlockingOverlay();
    const settlementFxOn = isSettlementFxEnabled();

    const willRunStage = Boolean((flow && flow.key) || crisisEvents.length > 0);
    if (willRunStage) {
        setCompanyStagePending(true);
    }

    (async () => {
        try {
            await waitForFrontScreen();
            if (isAborted()) return;

            // 1) 첫 정산 안내 창이 필요하면 다른 차단 창이 닫힌 뒤 열고, 사용자가 닫을 때까지 기다린다.
            if (settlementFxOn && isFirst && isNew && readLocal(firstShownKeyName()) !== key) {
                const ok = await waitForUnblocked({ isBlocked, isAborted });
                if (!ok || isAborted()) return;
                await new Promise((resolve) => {
                    openFirstSettlementDialog(bar, {
                        syncGamePauseState,
                        onDismiss: () => {
                            writeLocal(firstShownKeyName(), key);
                            markSeen();
                            resolve();
                        }
                    });
                });
                if (isAborted()) return;
            }

            // 2) 다른 창이나 장면(시상식·승급·상장·분기 보고·패치노트 등)이 닫힌 뒤 무대를 재생한다.
            const ready = await waitForUnblocked({ isBlocked, isAborted });
            if (!ready || isAborted()) return;

            // 2-1) 기업 정산일 + 신기록 + 치명 장애/해결/운영중단/재가동 연속 무대
            await playCompanyStageSequence(flow, record, crisisEvents, {
                playerKey: playerId(),
                playSfx,
                isAborted
            });
            if (isAborted()) return;
        } finally {
            setCompanyStagePending(false);
            window.dispatchEvent(new Event("buildingStory:stageEnded"));
        }

        // 2-2) 기존 유료 이용자 숫자 상승 (무대와 겹치지 않게 이어서)
        if (settlementFxOn && decisionUsers > 0 && isNew && readLocal(fxPlayedKeyName()) !== key && !prefersReducedMotion()) {
            writeLocal(fxPlayedKeyName(), key);
            await animatePaidUsers(usersFrom, usersTo, playGainSound);
        }
    })();
}
