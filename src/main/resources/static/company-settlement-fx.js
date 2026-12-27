import { isSceneEnabled, reducedMotion } from "./scene-kit.js?v=1";
import { isFrontPage } from "./front-page.js?v=1";
import { loadImage } from "./company-stage-core.js";
import { formatStageMoney, HQ_STAGE_LAYOUT, makeSettlementStage } from "./company-settlement-stage.js";
import { buildCrisisStageData, CRISIS_DURATIONS, makeCrisisStage } from "./company-crisis-stage.js";

/*
 * 기업 사옥 무대 띄우기(오케스트레이션): 정산일·신기록 + 장애·운영중단·재가동 공용.
 * - 기업 화면 본문 폭 그대로, 중요 일정 위쪽부터 탭 줄 아래까지 배치를 밀지 않고 덮는다.
 * - 무대를 누르면 즉시 끝나고, 가려진 버튼은 눌리지 않으며 무대 밖 버튼은 평소처럼 눌린다.
 * - 진행 중 날짜가 바뀌어 화면이 새로 고쳐져도 sessionStorage의 시작 시각으로 끊기지 않고 이어진다.
 * - "장면 연출" 설정(pref.dealFx)이 꺼져 있으면 재생하지 않고, 움직임 줄이기에서는 마지막 모습만 2초간 보여 준다.
 */

const DAY_SEEN_PREFIX = "buildingStory.companySettlementDaySeen.";
const STAGE_RUN_PREFIX = "buildingStory.companySettlementStageRun.";
const CRISIS_SEEN_PREFIX = "buildingStory.companyCrisisSeen.";
const CRISIS_RUN_PREFIX = "buildingStory.companyCrisisStageRun.";

let activeStageCount = 0;
let pendingStageFlag = false;

export function setCompanyStagePending(pending) {
    pendingStageFlag = Boolean(pending);
}

export function isCompanyStageActive() {
    return pendingStageFlag || activeStageCount > 0 || Boolean(document.querySelector(".cs-stage-wrap"));
}

function removeStageWrap(wrap) {
    if (wrap?.isConnected) wrap.remove();
    if (!document.querySelector(".cs-stage-wrap")) {
        document.querySelector(".app.has-cs-stage-host")?.classList.remove("has-cs-stage-host");
    }
}

export function hasSeenCrisisKey(storage, key, token) {
    if (!token) return true;
    try {
        const raw = storage?.getItem(key);
        if (!raw) return false;
        const arr = JSON.parse(raw);
        return Array.isArray(arr) && arr.includes(String(token));
    } catch {
        return false;
    }
}

export function markSeenCrisisKey(storage, key, token) {
    if (!token) return;
    try {
        const raw = storage?.getItem(key);
        let arr = [];
        if (raw) {
            const parsed = JSON.parse(raw);
            if (Array.isArray(parsed)) arr = parsed;
        }
        const tok = String(token);
        if (!arr.includes(tok)) {
            arr.push(tok);
            if (arr.length > 24) arr = arr.slice(arr.length - 24);
            storage?.setItem(key, JSON.stringify(arr));
        }
    } catch {}
}

export function parseJsonData(raw) {
    if (!raw || typeof raw !== "string") return null;
    try {
        const parsed = JSON.parse(raw);
        return parsed && typeof parsed === "object" ? parsed : null;
    } catch {
        return null;
    }
}

export function shouldPlayOnce(storage, key, token) {
    if (!token) return false;
    try {
        return storage?.getItem(key) !== String(token);
    } catch {
        return true;
    }
}

export function markPlayedOnce(storage, key, token) {
    if (!token) return;
    try {
        storage?.setItem(key, String(token));
    } catch {}
}

export function formatCompanyCash(amount) {
    if (!Number.isFinite(amount)) return "0원";
    const rounded = Math.round(amount);
    if (rounded === 0) return "0원";
    return `${rounded < 0 ? "-" : ""}${formatStageMoney(Math.abs(rounded))}`;
}

export function waitForFrontScreen() {
    return new Promise((resolve) => {
        const check = () => (isFrontPage() ? resolve() : window.requestAnimationFrame(check));
        window.requestAnimationFrame(check);
    });
}

function readRunState(playerKey) {
    try {
        const raw = window.sessionStorage.getItem(`${STAGE_RUN_PREFIX}${playerKey}`);
        return raw ? JSON.parse(raw) : null;
    } catch {
        return null;
    }
}

function writeRunState(playerKey, state) {
    try {
        const k = `${STAGE_RUN_PREFIX}${playerKey}`;
        if (state == null) window.sessionStorage.removeItem(k);
        else window.sessionStorage.setItem(k, JSON.stringify(state));
    } catch {}
}

export function buildStageData(flow, record) {
    const lv = Math.max(1, Math.min(5, Number(flow.hqLevel || 1)));
    const layout = HQ_STAGE_LAYOUT[lv] || HQ_STAGE_LAYOUT[1];
    const inRows = (flow.inflows || []).slice(0, 3).map((it) => ({
        n: it.label,
        v: Math.abs(Number(it.signedAmount || 0))
    }));
    const outRows = (flow.outflows || []).slice(0, 4).map((it) => ({
        n: it.label,
        v: Math.abs(Number(it.signedAmount || 0)),
        unpaid: false
    }));
    if (flow.unpaidAmount > 0) {
        // 못 낸 돈이 있는 달은 실제 지출이 4개 이상이면 3번째 이후를 "그 밖의 지출"로 합쳐 합계 오차를 막는다.
        const unpaidRow = { n: "못 낸 돈", v: Number(flow.unpaidAmount), unpaid: true };
        if (outRows.length >= 4) {
            const merged = outRows.slice(2).reduce((s, it) => s + it.v, 0);
            outRows.splice(2, outRows.length - 2, { n: "그 밖의 지출", v: merged, unpaid: false }, unpaidRow);
        } else {
            outRows.push(unpaidRow);
        }
    }
    const inSum = inRows.reduce((s, it) => s + it.v, 0);
    const outSum = outRows.reduce((s, it) => s + (it.unpaid ? 0 : it.v), 0);
    const rec = record && record.title
        ? { title: record.title, value: record.valueText || "", sub: record.subText || "" }
        : null;

    return {
        ...layout,
        name: flow.companyName || document.querySelector(".company-band-name h2")?.textContent?.trim() || "내 기업",
        period: flow.period || "",
        open: Number(flow.openingCash || 0),
        net: Number(flow.cashDelta || 0),
        unpaidAmount: Number(flow.unpaidAmount || 0),
        in: inRows,
        out: outRows,
        inSum,
        outSum,
        rec
    };
}

function computeStageBox() {
    const appEl = document.querySelector(".app");
    const dashEl = document.querySelector(".company-dashboard");
    if (!appEl || !dashEl) return null;
    const appRect = appEl.getBoundingClientRect();
    const dashRect = dashEl.getBoundingClientRect();
    if (dashRect.width < 120) return null;

    const scheduleEl = document.querySelector(".important-schedule, [data-important-schedule]");
    const bandEl = dashEl.querySelector(".company-band");
    const anchorTopRect = (scheduleEl && scheduleEl.getBoundingClientRect().height > 0)
        ? scheduleEl.getBoundingClientRect()
        : (bandEl ? bandEl.getBoundingClientRect() : dashRect);

    const width = Math.round(dashRect.width);
    const baseHeight = width < 1120 ? 330 : 289;
    let height = baseHeight;
    const viewportTop = anchorTopRect.top;

    // 무대 아래 끝이 "대표가 결정할 일" 줄 중간을 자르면 그 줄 아래 경계까지 최대 한 줄 높이만큼 늘린다.
    const rows = dashEl.querySelectorAll(".cd-row, .cd-head, .cd-calm");
    const baseBottom = viewportTop + baseHeight;
    for (const row of rows) {
        const rr = row.getBoundingClientRect();
        if (rr.height <= 0 || rr.height > 96) continue;
        if (rr.top < baseBottom - 2 && rr.bottom > baseBottom + 2) {
            const snapped = Math.ceil(rr.bottom - viewportTop) + 2;
            if (snapped > baseHeight && snapped <= baseHeight + Math.ceil(rr.height) + 4) {
                height = snapped;
            }
            break;
        }
    }

    const viewportBottom = viewportTop + height;

    // 아래로 내려 무대 자리가 보이지 않으면 재생하지 않고, 화면을 억지로 올리지 않는다.
    if (viewportBottom <= 0 || viewportTop >= window.innerHeight) {
        return null;
    }

    return {
        host: appEl,
        left: Math.round(dashRect.left - appRect.left),
        top: Math.round(anchorTopRect.top - appRect.top),
        width,
        height
    };
}

/**
 * 1번(기업 정산일) + 3번(신기록 순간) 통합 무대 재생.
 * @returns {Promise<boolean>} 재생되었으면 true
 */
export async function playCompanySettlementStage(
    flow,
    record,
    { playerKey = "default", playSfx, isAborted = () => false, joinOut = false } = {}
) {
    if (!flow || !flow.key || document.hidden || isAborted()) return { played: false, skipped: false, handoff: null };
    if (!isSceneEnabled()) return { played: false, skipped: false, handoff: null };

    const seenKey = `${DAY_SEEN_PREFIX}${playerKey}`;
    const flowToken = String(flow.key);
    const runState = readRunState(playerKey);
    const resuming = Boolean(runState && runState.key === flowToken && !runState.finished && Number.isFinite(runState.startedAt));

    if (!resuming && !shouldPlayOnce(window.localStorage, seenKey, flowToken)) {
        return { played: false, skipped: false, handoff: null };
    }

    await waitForFrontScreen();
    if (document.hidden || isAborted()) return { played: false, skipped: false, handoff: null };

    const box = computeStageBox();
    if (!box) return { played: false, skipped: false, handoff: null };

    const lv = Math.max(1, Math.min(5, Number(flow.hqLevel || 1)));
    let nightImg;
    let litImg;
    try {
        [nightImg, litImg] = await Promise.all([
            loadImage(`/assets/hq/night${lv}.webp`),
            loadImage(`/assets/hq/lit${lv}.webp`)
        ]);
    } catch {
        // 그림을 못 불러오면 조용히 넘어간다.
        return { played: false, skipped: false, handoff: null };
    }
    if (document.hidden || isAborted()) return { played: false, skipped: false, handoff: null };

    const liveBox = computeStageBox();
    if (!liveBox) return { played: false, skipped: false, handoff: null };

    const data = { ...buildStageData(flow, record), joinOut: Boolean(joinOut) };
    const ratio = Math.min(window.devicePixelRatio || 1, 2);

    const wrap = document.createElement("div");
    wrap.className = "cs-stage-wrap";
    wrap.setAttribute("role", "status");
    wrap.setAttribute("aria-label", `${data.period} 결과 무대 · 누르면 닫힙니다`);
    wrap.style.left = `${liveBox.left}px`;
    wrap.style.top = `${liveBox.top}px`;
    wrap.style.width = `${liveBox.width}px`;
    wrap.style.height = `${liveBox.height}px`;

    const canvas = document.createElement("canvas");
    canvas.className = "cs-stage-canvas";
    canvas._w = liveBox.width;
    canvas._h = liveBox.height;
    canvas.width = Math.round(liveBox.width * ratio);
    canvas.height = Math.round(liveBox.height * ratio);
    canvas.style.width = `${liveBox.width}px`;
    canvas.style.height = `${liveBox.height}px`;
    wrap.append(canvas);

    const stage = makeSettlementStage(canvas, { night: nightImg, lit: litImg }, data, ratio);
    const startedAt = resuming ? runState.startedAt : Date.now();
    const initialElapsed = (Date.now() - startedAt) / 1000;
    if (resuming && initialElapsed >= stage.T.close) {
        writeRunState(playerKey, null);
        markPlayedOnce(window.localStorage, seenKey, flowToken);
        return { played: false, skipped: false, handoff: null };
    }

    if (!resuming) {
        writeRunState(playerKey, { key: flowToken, startedAt, finished: false });
        markPlayedOnce(window.localStorage, seenKey, flowToken);
    }

    liveBox.host.classList.add("has-cs-stage-host");
    liveBox.host.append(wrap);
    activeStageCount++;
    window.dispatchEvent(new Event("buildingStory:stageStarted"));

    // 무대를 누르면 즉시 끝나고 가려진 아래 버튼이 눌리지 않게 한다.
    let closed = false;
    let rafId = 0;
    let reduceTimer = 0;
    let resolveDone;
    const donePromise = new Promise((res) => { resolveDone = res; });

    const finish = (markComplete, skipped = false, keepForJoin = false) => {
        if (closed) return;
        closed = true;
        activeStageCount = Math.max(0, activeStageCount - 1);
        if (rafId) window.cancelAnimationFrame(rafId);
        if (reduceTimer) window.clearTimeout(reduceTimer);
        wrap.removeEventListener("pointerdown", onStageClick);
        wrap.removeEventListener("click", onStageClick);
        if (markComplete) {
            writeRunState(playerKey, { key: flowToken, startedAt, finished: true });
        }
        if (keepForJoin && !skipped) {
            resolveDone({
                played: true,
                skipped: false,
                handoff: { wrap, canvas, nightImg, litImg, hqLevel: lv, ratio, endDim: Boolean(stage.endDim) }
            });
            return;
        }
        removeStageWrap(wrap);
        resolveDone({ played: true, skipped, handoff: null });
    };

    const onStageClick = (ev) => {
        ev.preventDefault();
        ev.stopPropagation();
        finish(true, true, false);
    };
    wrap.addEventListener("pointerdown", onStageClick);
    wrap.addEventListener("click", onStageClick);

    // 움직임 줄이기: 마지막 모습만 약 2초간 보여 준다.
    if (reducedMotion()) {
        stage.draw(Math.max(0, stage.T.end - 0.05));
        reduceTimer = window.setTimeout(() => finish(true, false, Boolean(joinOut)), 2000);
        return await donePromise;
    }

    let inSfx = initialElapsed > stage.T.in0;
    let outSfx = initialElapsed > stage.T.out0;
    let sumSfx = initialElapsed > stage.T.sum;
    let recSfx = initialElapsed > stage.T.rec;

    const frame = () => {
        if (closed) return;
        if (document.hidden || isAborted() || !wrap.isConnected) {
            // 다른 화면으로 넘어가거나 백그라운드로 물러나면 즉시 정리(진행 중 리로드면 startedAt 유지)
            const awayView = document.body?.dataset?.viewMode && document.body.dataset.viewMode !== "company";
            finish(Boolean(awayView), false, false);
            return;
        }
        const t = (Date.now() - startedAt) / 1000;
        if (typeof playSfx === "function") {
            if (!inSfx && t >= stage.T.in0) { inSfx = true; playSfx("cash-mid"); }
            if (!outSfx && t >= stage.T.out0) { outSfx = true; playSfx("cash-small"); }
            if (!sumSfx && t >= stage.T.sum) {
                sumSfx = true;
                playSfx(data.net >= 0 && !(data.unpaidAmount > 0) ? "deal-profit" : "deal-loss");
            }
            if (data.rec && !recSfx && t >= stage.T.rec) { recSfx = true; playSfx("achieve"); }
        }
        stage.draw(t);
        if (t >= stage.T.close) {
            finish(true, false, Boolean(joinOut));
            return;
        }
        rafId = window.requestAnimationFrame(frame);
    };
    rafId = window.requestAnimationFrame(frame);

    return await donePromise;
}

/**
 * 사옥 위기·복구·운영중단·재가동 무대 재생 (정산 무대와 같은 자리·넘기기·이어 재생 규칙).
 * handoff가 넘어오면 무대를 닫지 않고 같은 자리에서 곧장 이어서 그린다.
 * @returns {Promise<boolean>} 재생되었으면 true
 */
export async function playCompanyCrisisStage(
    crisis,
    { playerKey = "default", playSfx, isAborted = () => false, joinIn = false, joinOut = false, handoff = null } = {}
) {
    const releaseHandoff = () => {
        removeStageWrap(handoff?.wrap);
    };
    if (!crisis || !crisis.key || !crisis.mode || document.hidden || isAborted()) {
        releaseHandoff();
        return false;
    }
    if (!isSceneEnabled()) {
        releaseHandoff();
        return false;
    }

    const seenKey = `${CRISIS_SEEN_PREFIX}${playerKey}`;
    const runKey = `${CRISIS_RUN_PREFIX}${playerKey}`;
    const token = String(crisis.key);

    let runState = null;
    try {
        const raw = window.sessionStorage.getItem(runKey);
        if (raw) runState = JSON.parse(raw);
    } catch {}
    const writeCrisisRun = (state) => {
        try {
            if (!state) window.sessionStorage.removeItem(runKey);
            else window.sessionStorage.setItem(runKey, JSON.stringify(state));
        } catch {}
    };

    const resuming = Boolean(runState && runState.key === token && !runState.finished && Number.isFinite(runState.startedAt));
    if (!resuming && hasSeenCrisisKey(window.localStorage, seenKey, token)) {
        releaseHandoff();
        return false;
    }

    await waitForFrontScreen();
    if (document.hidden || isAborted()) {
        releaseHandoff();
        return false;
    }

    const lv = Math.max(1, Math.min(5, Number(crisis.hqLevel || 1)));
    let nightImg = (handoff && handoff.hqLevel === lv) ? handoff.nightImg : null;
    let litImg = (handoff && handoff.hqLevel === lv) ? handoff.litImg : null;
    let faceImg = null;
    try {
        const loaders = [];
        if (!nightImg) loaders.push(loadImage(`/assets/hq/night${lv}.webp`).then((i) => { nightImg = i; }));
        if (!litImg) loaders.push(loadImage(`/assets/hq/lit${lv}.webp`).then((i) => { litImg = i; }));
        if (crisis.face) loaders.push(loadImage(crisis.face).then((i) => { faceImg = i; }).catch(() => null));
        if (loaders.length) await Promise.all(loaders);
    } catch {
        releaseHandoff();
        return false;
    }
    if (document.hidden || isAborted()) {
        releaseHandoff();
        return false;
    }

    let wrap = handoff?.wrap?.isConnected ? handoff.wrap : null;
    let canvas = wrap ? handoff.canvas : null;
    let ratio = wrap ? handoff.ratio : Math.min(window.devicePixelRatio || 1, 2);

    if (!wrap || !canvas) {
        const liveBox = computeStageBox();
        if (!liveBox) return false;
        wrap = document.createElement("div");
        wrap.className = "cs-stage-wrap";
        wrap.style.left = `${liveBox.left}px`;
        wrap.style.top = `${liveBox.top}px`;
        wrap.style.width = `${liveBox.width}px`;
        wrap.style.height = `${liveBox.height}px`;

        canvas = document.createElement("canvas");
        canvas.className = "cs-stage-canvas";
        canvas._w = liveBox.width;
        canvas._h = liveBox.height;
        canvas.width = Math.round(liveBox.width * ratio);
        canvas.height = Math.round(liveBox.height * ratio);
        canvas.style.width = `${liveBox.width}px`;
        canvas.style.height = `${liveBox.height}px`;
        wrap.append(canvas);
        liveBox.host.classList.add("has-cs-stage-host");
        liveBox.host.append(wrap);
    }

    const seamlessJoin = Boolean(joinIn && handoff);
    const data = buildCrisisStageData(crisis, {
        joinIn: seamlessJoin,
        joinOut: Boolean(joinOut),
        endDim: seamlessJoin && Boolean(handoff.endDim)
    });
    wrap.setAttribute("role", "status");
    wrap.setAttribute("aria-label", `${data.title} · 누르면 닫힙니다`);

    const stage = makeCrisisStage(canvas, { night: nightImg, lit: litImg, face: faceImg }, data, ratio);
    const startedAt = resuming ? runState.startedAt : Date.now();
    const initialElapsed = (Date.now() - startedAt) / 1000;
    if (resuming && initialElapsed >= stage.T.close) {
        writeCrisisRun(null);
        markSeenCrisisKey(window.localStorage, seenKey, token);
        removeStageWrap(wrap);
        return false;
    }

    if (!resuming) {
        writeCrisisRun({ key: token, startedAt, finished: false });
        markSeenCrisisKey(window.localStorage, seenKey, token);
    }

    activeStageCount++;
    window.dispatchEvent(new Event("buildingStory:stageStarted"));
    let closed = false;
    let rafId = 0;
    let reduceTimer = 0;
    let resolveDone;
    const donePromise = new Promise((res) => { resolveDone = res; });

    const finish = (markComplete) => {
        if (closed) return;
        closed = true;
        activeStageCount = Math.max(0, activeStageCount - 1);
        if (rafId) window.cancelAnimationFrame(rafId);
        if (reduceTimer) window.clearTimeout(reduceTimer);
        wrap.removeEventListener("pointerdown", onStageClick);
        wrap.removeEventListener("click", onStageClick);
        if (markComplete) {
            writeCrisisRun({ key: token, startedAt, finished: true });
        }
        removeStageWrap(wrap);
        resolveDone(true);
    };

    const onStageClick = (ev) => {
        ev.preventDefault();
        ev.stopPropagation();
        finish(true);
    };
    wrap.addEventListener("pointerdown", onStageClick);
    wrap.addEventListener("click", onStageClick);

    const dur = CRISIS_DURATIONS[data.mode] || 5.0;
    if (reducedMotion()) {
        stage.draw(Math.max(0, dur - 0.15));
        reduceTimer = window.setTimeout(() => finish(true), 2000);
        return await donePromise;
    }

    const sfxAt = { incident: 0.72, fixed: 2.1, stop: 0.9, resume: 4.3 }[data.mode] ?? 1.0;
    const sfxName = { incident: "deal-loss", fixed: "deal-profit", stop: "deal-loss", resume: "achieve" }[data.mode];
    let sfxDone = initialElapsed > sfxAt;

    const frame = () => {
        if (closed) return;
        if (document.hidden || isAborted() || !wrap.isConnected) {
            const awayView = document.body?.dataset?.viewMode && document.body.dataset.viewMode !== "company";
            finish(Boolean(awayView));
            return;
        }
        const t = (Date.now() - startedAt) / 1000;
        if (typeof playSfx === "function" && sfxName && !sfxDone && t >= sfxAt) {
            sfxDone = true;
            playSfx(sfxName);
        }
        stage.draw(t);
        if (t >= stage.T.close) {
            finish(true);
            return;
        }
        rafId = window.requestAnimationFrame(frame);
    };
    rafId = window.requestAnimationFrame(frame);

    return await donePromise;
}

/** 정산 무대와 같은 자리에서 바로 이어 붙일 첫 위기 장면을 고른다(첫 미재생 항목이 이어짐 대상일 때만). */
export function selectJoinableCrisis(flow, unseen) {
    if (!flow || !flow.key || !Array.isArray(unseen) || unseen.length === 0) return null;
    const first = unseen[0];
    if (!first || (first.mode !== "stop" && first.mode !== "incident" && first.mode !== "fixed")) {
        return null;
    }
    return first;
}

/**
 * 정산 무대(신기록 포함)와 같은 달의 위기·중단·해결·재가동 무대를 끊김 없이 이어 재생한다.
 */
export async function playCompanyStageSequence(
    flow,
    record,
    crisisEvents,
    { playerKey = "default", playSfx, isAborted = () => false } = {}
) {
    const events = Array.isArray(crisisEvents) ? crisisEvents : [];
    const seenKey = `${CRISIS_SEEN_PREFIX}${playerKey}`;
    const unseen = events.filter((ev) => ev && ev.key && !hasSeenCrisisKey(window.localStorage, seenKey, ev.key));
    const firstJoinable = selectJoinableCrisis(flow, unseen);

    let handoff = null;
    if (flow && flow.key) {
        const res = await playCompanySettlementStage(flow, record, {
            playerKey,
            playSfx,
            isAborted,
            joinOut: Boolean(firstJoinable)
        });
        handoff = res.handoff;
        if (isAborted()) {
            removeStageWrap(handoff?.wrap);
            return;
        }
    }

    for (const crisis of unseen) {
        if (isAborted()) {
            removeStageWrap(handoff?.wrap);
            return;
        }
        const useHandoff = handoff && firstJoinable && crisis.key === firstJoinable.key ? handoff : null;
        if (useHandoff) handoff = null;
        await playCompanyCrisisStage(crisis, {
            playerKey,
            playSfx,
            isAborted,
            joinIn: Boolean(useHandoff),
            handoff: useHandoff
        });
    }
    removeStageWrap(handoff?.wrap);
}
