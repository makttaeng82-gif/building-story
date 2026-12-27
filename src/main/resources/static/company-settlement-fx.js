import { clamp, easeIn, easeInOut, easeOut, mix, reducedMotion, sceneMoney, span } from "./scene-kit.js?v=1";
import { isFrontPage } from "./front-page.js?v=1";

/*
 * 기업 정산일(1번)과 신기록 순간(3번) 연출.
 * - 월세 받는 날(rent-day.js)과 같은 캔버스 빛줄기 + scene-kit.js 곡선을 사용한다.
 * - 시간을 멈추지 않고, 조작을 막지 않으며, 화면을 누르면 즉시 마무리된다.
 * - 움직임 줄이기에서는 빛 비행·입자 폭발 없이 결과 카드만 짧게 보여 준다.
 */

const DAY_SEEN_PREFIX = "buildingStory.companySettlementDaySeen.";
const RECORD_SEEN_PREFIX = "buildingStory.companyRecordSeen.";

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
    return `${rounded < 0 ? "-" : ""}${sceneMoney(Math.abs(rounded))}`;
}

export function waitForFrontScreen() {
    return new Promise((resolve) => {
        const check = () => (isFrontPage() ? resolve() : window.requestAnimationFrame(check));
        window.requestAnimationFrame(check);
    });
}

function isLightTheme() {
    return document.documentElement?.dataset?.companyTheme === "light";
}

function glowSprite(core, edge) {
    const sprite = document.createElement("canvas");
    sprite.width = sprite.height = 64;
    const ctx = sprite.getContext("2d");
    const fill = ctx.createRadialGradient(32, 32, 0, 32, 32, 32);
    fill.addColorStop(0, core);
    fill.addColorStop(0.22, core);
    fill.addColorStop(0.5, `${edge}66`);
    fill.addColorStop(1, `${edge}00`);
    ctx.fillStyle = fill;
    ctx.fillRect(0, 0, 64, 64);
    return sprite;
}

function findMetricElement(label) {
    if (!label) return null;
    const exact = document.querySelector(`[data-company-metric-label="${label}"]`);
    if (exact) return exact;
    if (label === "최근 월매출") {
        return document.querySelector('[data-company-metric-label="월 반복매출"]');
    }
    return null;
}

function createOverlayCanvas() {
    const canvas = document.createElement("canvas");
    canvas.className = "cs-fx-canvas";
    canvas.setAttribute("aria-hidden", "true");
    const ratio = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.max(1, Math.round(window.innerWidth * ratio));
    canvas.height = Math.max(1, Math.round(window.innerHeight * ratio));
    document.body.append(canvas);
    return { canvas, ctx: canvas.getContext("2d"), ratio };
}

function buildSummaryCard(flow) {
    const card = document.createElement("aside");
    const isSurplus = flow.cashDelta > 0 && flow.unpaidAmount === 0;
    const isDeficit = flow.cashDelta < 0 || flow.unpaidAmount > 0;
    card.className = `cs-fx-summary ${isSurplus ? "is-good" : isDeficit ? "is-down" : "is-flat"}`;
    card.setAttribute("role", "status");
    card.setAttribute("aria-live", "polite");

    const kicker = document.createElement("span");
    kicker.className = "cs-fx-kicker";
    kicker.textContent = flow.unpaidAmount > 0 ? `${flow.period} · 미지급 발생` : `${flow.period} · 이번 달 남은 돈`;

    const amount = document.createElement("strong");
    amount.className = "cs-fx-amount";
    amount.textContent = flow.cashDeltaText || "0원";

    const detail = document.createElement("div");
    detail.className = "cs-fx-breakdown";
    const parts = [];
    const totalIn = (flow.inflows || []).reduce((s, it) => s + (it.signedAmount || 0), 0);
    const totalOut = (flow.outflows || []).reduce((s, it) => s + Math.abs(it.signedAmount || 0), 0);
    if (totalIn > 0) {
        const spanIn = document.createElement("span");
        spanIn.className = "is-in";
        spanIn.textContent = `받는 돈 +${sceneMoney(totalIn)}`;
        parts.push(spanIn);
    }
    if (totalOut > 0) {
        const spanOut = document.createElement("span");
        spanOut.className = "is-out";
        spanOut.textContent = `내는 돈 -${sceneMoney(totalOut)}`;
        parts.push(spanOut);
    }
    if (flow.unpaidAmount > 0) {
        const spanUnpaid = document.createElement("span");
        spanUnpaid.className = "is-unpaid";
        spanUnpaid.textContent = `미지급 ${sceneMoney(flow.unpaidAmount)}`;
        parts.push(spanUnpaid);
    }
    detail.append(...parts);

    const hint = document.createElement("small");
    hint.className = "cs-fx-hint";
    hint.textContent = "누르면 바로 넘어갑니다";

    card.append(kicker, amount, detail, hint);
    return card;
}

/**
 * 1번: 기업 정산일 연출.
 * @returns {Promise<boolean>} 재생되었으면 true
 */
export async function playCompanySettlementDay(flow, { playerKey = "default", playSfx, isAborted = () => false } = {}) {
    if (!flow || !flow.key || document.hidden || isAborted()) return false;
    const storageKey = `${DAY_SEEN_PREFIX}${playerKey}`;
    if (!shouldPlayOnce(window.localStorage, storageKey, flow.key)) return false;

    await waitForFrontScreen();
    if (document.hidden || isAborted()) return false;
    markPlayedOnce(window.localStorage, storageKey, flow.key);

    // 움직임 줄이기: 결과 카드만 바로 보여 주고 클릭 또는 2.2초 뒤 닫는다.
    if (reducedMotion()) {
        return await showCardOnly(buildSummaryCard(flow), 2200, isAborted);
    }

    const cashEl = findMetricElement("법인현금");
    const finalCashText = cashEl ? cashEl.textContent : null;
    const goalRect = cashEl?.getBoundingClientRect();
    const hasGoal = Boolean(goalRect && goalRect.width > 0);
    const goalX = hasGoal ? goalRect.left + goalRect.width * 0.5 : window.innerWidth * 0.5;
    const goalY = hasGoal ? Math.max(24, Math.min(window.innerHeight - 24, goalRect.top + goalRect.height * 0.5)) : 120;

    const inflows = Array.isArray(flow.inflows) ? flow.inflows : [];
    const outflows = Array.isArray(flow.outflows) ? flow.outflows : [];
    const unpaidItem = flow.unpaidItem || null;
    const totalIn = inflows.reduce((s, it) => s + (it.signedAmount || 0), 0);
    const midCash = flow.openingCash + totalIn;

    const hasIn = inflows.length > 0;
    const hasOut = outflows.length > 0 || Boolean(unpaidItem);

    const IN_START = 0.05;
    const IN_END = hasIn ? 1.45 : 0.1;
    const OUT_START = hasIn ? 1.48 : 0.12;
    const OUT_END = hasOut ? OUT_START + 1.15 : OUT_START + 0.05;
    const SUMMARY_AT = OUT_END + 0.06;
    const TOTAL_DURATION = Math.min(3.9, SUMMARY_AT + 1.15);

    const light = isLightTheme();
    const greenSprite = light ? glowSprite("#1a7349", "#289b63") : glowSprite("#c9f7de", "#52c78a");
    const orangeSprite = light ? glowSprite("#a4460f", "#d46a28") : glowSprite("#ffe0c2", "#f39a5b");
    const sinkSprite = light ? glowSprite("#8c3b2b", "#b84a39") : glowSprite("#ffb3a7", "#e06d5b");

    const stageW = Math.min(window.innerWidth - 32, 760);
    const stageLeft = (window.innerWidth - stageW) / 2;
    const laneY = Math.min(window.innerHeight * 0.44, Math.max(goalY + 120, 220));

    const inSources = inflows.map((item, idx) => {
        const count = inflows.length;
        const x = stageLeft + stageW * ((idx + 1) / (count + 1));
        const y = laneY + (idx % 2 === 0 ? 0 : 20);
        const at = IN_START + idx * Math.min(0.16, 0.42 / Math.max(1, count));
        return {
            item, x, y, at,
            motes: Array.from({ length: 8 }, () => ({
                x: x + (Math.random() * 2 - 1) * 44,
                y: y + (Math.random() * 2 - 1) * 10,
                bend: (Math.random() - 0.5) * 0.28,
                late: Math.random() * 0.16,
                size: mix(8, 17, Math.random() ** 2)
            }))
        };
    });

    const outItems = unpaidItem ? [...outflows, unpaidItem] : outflows;
    const outTargets = outItems.map((item, idx) => {
        const count = outItems.length;
        const x = stageLeft + stageW * ((idx + 1) / (count + 1));
        const y = laneY + 24 + (idx % 2 === 0 ? 0 : 18);
        const at = OUT_START + idx * Math.min(0.14, 0.36 / Math.max(1, count));
        return {
            item, x, y, at,
            motes: Array.from({ length: 7 }, () => ({
                x: goalX + (Math.random() * 2 - 1) * 24,
                y: goalY + (Math.random() * 2 - 1) * 8,
                bend: (Math.random() - 0.5) * 0.25,
                late: Math.random() * 0.14,
                size: mix(8, 15, Math.random() ** 2)
            }))
        };
    });

    const { canvas, ctx, ratio } = createOverlayCanvas();
    const card = buildSummaryCard(flow);
    let cardShown = false;
    let inSoundPlayed = false;
    let outSoundPlayed = false;
    let endSoundPlayed = false;
    let skipped = false;

    const onSkip = () => { skipped = true; };
    window.addEventListener("pointerdown", onSkip, { passive: true });
    window.addEventListener("keydown", onSkip, { passive: true });

    if (cashEl) {
        cashEl.textContent = formatCompanyCash(flow.openingCash);
    }

    const fontFamily = getComputedStyle(document.body).fontFamily;
    const isNarrow = window.innerWidth < 520;
    const labelFont = `600 ${isNarrow ? 12 : 14}px ${fontFamily}`;
    const amountFont = `800 ${isNarrow ? 15 : 19}px ${fontFamily}`;

    const drawCurve = (sx, sy, tx, ty, bend, p) => {
        const k = easeInOut(p) * 0.6 + easeIn(p) * 0.4;
        const dx = tx - sx;
        const dy = ty - sy;
        const cx = sx + dx * 0.4 - dy * bend;
        const cy = sy + dy * 0.4 + dx * bend;
        return [
            (1 - k) ** 2 * sx + 2 * k * (1 - k) * cx + k * k * tx,
            (1 - k) ** 2 * sy + 2 * k * (1 - k) * cy + k * k * ty
        ];
    };

    const drawFloatingPill = (x, y, label, amountText, color, alpha) => {
        if (alpha <= 0.01) return;
        ctx.save();
        ctx.globalAlpha = alpha;
        ctx.textAlign = "center";
        ctx.textBaseline = "middle";
        const padX = isNarrow ? 10 : 14;
        ctx.font = amountFont;
        const amtW = ctx.measureText(amountText).width;
        ctx.font = labelFont;
        const lblW = ctx.measureText(label).width;
        const boxW = Math.max(amtW, lblW) + padX * 2;
        const boxH = isNarrow ? 44 : 52;
        const bx = clamp(x - boxW / 2, 10, window.innerWidth - boxW - 10);
        const by = clamp(y - boxH / 2, 10, window.innerHeight - boxH - 10);

        ctx.fillStyle = light ? "rgba(255, 253, 249, 0.94)" : "rgba(16, 24, 40, 0.92)";
        ctx.strokeStyle = color;
        ctx.lineWidth = 1.4;
        ctx.beginPath();
        ctx.roundRect(bx, by, boxW, boxH, 8);
        ctx.fill();
        ctx.stroke();

        ctx.fillStyle = light ? "#565c69" : "#aeb4c0";
        ctx.font = labelFont;
        ctx.fillText(label, bx + boxW / 2, by + (isNarrow ? 14 : 17));

        ctx.fillStyle = color;
        ctx.font = amountFont;
        ctx.fillText(amountText, bx + boxW / 2, by + (isNarrow ? 31 : 36));
        ctx.restore();
    };

    const drawMoteStream = (motes, tx, ty, t, flight, sprite, strokeColor) => {
        ctx.save();
        ctx.globalCompositeOperation = light ? "source-over" : "lighter";
        for (const m of motes) {
            const p = span(t, m.late, m.late + flight);
            if (p <= 0 || p >= 1) continue;
            const size = m.size * mix(1, 0.65, p);
            const shown = Math.min(1, p * 6);
            ctx.strokeStyle = strokeColor;
            let from = drawCurve(m.x, m.y, tx, ty, m.bend, Math.max(0, p - 0.16));
            for (let i = 1; i <= 8; i++) {
                const to = drawCurve(m.x, m.y, tx, ty, m.bend, Math.max(0, p - 0.16 * (1 - i / 8)));
                ctx.globalAlpha = shown * 0.55 * (i / 8) ** 2;
                ctx.lineWidth = size * 0.16 * (i / 8);
                ctx.beginPath();
                ctx.moveTo(from[0], from[1]);
                ctx.lineTo(to[0], to[1]);
                ctx.stroke();
                from = to;
            }
            ctx.globalAlpha = shown;
            ctx.drawImage(sprite, from[0] - size / 2, from[1] - size / 2, size, size);
        }
        ctx.restore();
    };

    const greenInk = light ? "#1a7349" : "#7fd1a5";
    const orangeInk = light ? "#a4460f" : "#f39a5b";
    const unpaidInk = light ? "#c23b34" : "#ff8a80";

    try {
        await new Promise((resolve) => {
            let start = null;
            const frame = (now) => {
                if (skipped || isAborted() || document.hidden) {
                    resolve();
                    return;
                }
                start ??= now;
                const t = (now - start) / 1000;
                ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
                ctx.clearRect(0, 0, window.innerWidth, window.innerHeight);

                // 1단계: 받는 돈(+) 초록빛
                if (hasIn && t >= IN_START) {
                    if (!inSoundPlayed && typeof playSfx === "function") {
                        inSoundPlayed = true;
                        playSfx("cash-mid");
                    }
                    for (const src of inSources) {
                        const dt = t - src.at;
                        if (dt < 0) continue;
                        const born = easeOut(span(dt, 0, 0.24));
                        const gone = easeIn(span(dt, 0.72, 1.02));
                        const alpha = born * (1 - gone);
                        drawFloatingPill(src.x, src.y + 16 * (1 - born) - 10 * gone, src.item.label, src.item.formattedAmount, greenInk, alpha);
                        drawMoteStream(src.motes, goalX, goalY, dt - 0.18, 0.58, greenSprite, greenInk);
                    }
                    const pIn = easeOut(span(t, IN_START + 0.35, IN_END));
                    if (cashEl && t < OUT_START) {
                        cashEl.textContent = formatCompanyCash(mix(flow.openingCash, midCash, pIn));
                    }
                    if (hasGoal && pIn > 0.05 && t < OUT_START + 0.15) {
                        const glow = Math.sin(pIn * Math.PI);
                        ctx.save();
                        ctx.globalAlpha = glow * (light ? 0.24 : 0.36);
                        ctx.drawImage(greenSprite, goalRect.left - 24, goalY - 38, goalRect.width + 48, 76);
                        ctx.restore();
                    }
                }

                // 2단계: 내는 돈(-) 주황빛
                if (hasOut && t >= OUT_START) {
                    if (!outSoundPlayed && typeof playSfx === "function") {
                        outSoundPlayed = true;
                        playSfx("cash-small");
                    }
                    for (const dst of outTargets) {
                        const dt = t - dst.at;
                        if (dt < 0) continue;
                        const born = easeOut(span(dt, 0.12, 0.36));
                        const gone = easeIn(span(dt, 0.74, 1.02));
                        const alpha = born * (1 - gone);
                        const ink = dst.item.kind === "unpaid" ? unpaidInk : orangeInk;
                        const spr = dst.item.kind === "unpaid" ? sinkSprite : orangeSprite;
                        drawMoteStream(dst.motes, dst.x, dst.y, dt, 0.48, spr, ink);
                        drawFloatingPill(dst.x, dst.y - 10 * (1 - born) + 8 * gone, dst.item.label, dst.item.formattedAmount, ink, alpha);
                    }
                    const pOut = easeOut(span(t, OUT_START + 0.15, OUT_END));
                    if (cashEl) {
                        cashEl.textContent = formatCompanyCash(mix(midCash, flow.closingCash, pOut));
                    }
                    if (hasGoal && pOut > 0.05 && t < SUMMARY_AT + 0.2) {
                        const glow = Math.sin(pOut * Math.PI);
                        ctx.save();
                        ctx.globalAlpha = glow * (light ? 0.22 : 0.32);
                        ctx.drawImage(orangeSprite, goalRect.left - 24, goalY - 38, goalRect.width + 48, 76);
                        ctx.restore();
                    }
                }

                // 3단계: 이번 달 남은 돈 카드 + 적자 시 가라앉는 빛
                if (t >= SUMMARY_AT) {
                    if (!cardShown) {
                        cardShown = true;
                        document.body.append(card);
                        window.requestAnimationFrame(() => card.classList.add("is-visible"));
                    }
                    if (!endSoundPlayed && typeof playSfx === "function") {
                        endSoundPlayed = true;
                        if (flow.cashDelta > 0 && flow.unpaidAmount === 0) {
                            playSfx("deal-profit");
                        } else if (flow.cashDelta < 0 || flow.unpaidAmount > 0) {
                            playSfx("deal-loss");
                        }
                    }
                    if (flow.cashDelta < 0 || flow.unpaidAmount > 0) {
                        const sinkP = span(t, SUMMARY_AT, TOTAL_DURATION);
                        const sinkY = mix(goalY, goalY + 95, easeOut(sinkP));
                        ctx.save();
                        ctx.globalAlpha = (1 - sinkP) * (light ? 0.2 : 0.32);
                        ctx.drawImage(sinkSprite, window.innerWidth * 0.5 - 160, sinkY - 40, 320, 90);
                        ctx.restore();
                    }
                }

                if (t >= TOTAL_DURATION) {
                    resolve();
                    return;
                }
                window.requestAnimationFrame(frame);
            };
            window.requestAnimationFrame(frame);
        });
    } finally {
        window.removeEventListener("pointerdown", onSkip);
        window.removeEventListener("keydown", onSkip);
        if (cashEl && finalCashText !== null) {
            cashEl.textContent = finalCashText;
        }
        canvas.remove();
        card.remove();
    }
    return true;
}

/**
 * 3번: 신기록 순간 연출 (월매출 최고 기록, 유료 이용자 100만·1,000만 돌파).
 * @returns {Promise<boolean>} 재생되었으면 true
 */
export async function playCompanyRecordMoment(record, { playerKey = "default", playSfx, isAborted = () => false } = {}) {
    if (!record || !record.periodIndex || document.hidden || isAborted()) return false;
    const storageKey = `${RECORD_SEEN_PREFIX}${playerKey}`;
    if (!shouldPlayOnce(window.localStorage, storageKey, record.periodIndex)) return false;

    await waitForFrontScreen();
    if (document.hidden || isAborted()) return false;
    markPlayedOnce(window.localStorage, storageKey, record.periodIndex);

    const targetEl = findMetricElement(record.metricLabel);
    const banner = document.createElement("aside");
    banner.className = "cr-fx-banner";
    banner.setAttribute("role", "status");
    banner.setAttribute("aria-live", "polite");

    const kicker = document.createElement("span");
    kicker.className = "cr-fx-kicker";
    kicker.textContent = "신기록 달성";

    const title = document.createElement("strong");
    title.className = "cr-fx-title";
    title.textContent = record.title || "신기록";

    const value = document.createElement("b");
    value.className = "cr-fx-value";
    value.textContent = record.valueText || "";

    const sub = document.createElement("p");
    sub.className = "cr-fx-sub";
    sub.textContent = record.subText || "";

    banner.append(kicker, title, value, sub);

    if (typeof playSfx === "function") {
        playSfx("achieve");
    }

    if (reducedMotion()) {
        targetEl?.classList.add("cr-fx-target-glow");
        try {
            return await showCardOnly(banner, 2200, isAborted);
        } finally {
            targetEl?.classList.remove("cr-fx-target-glow");
        }
    }

    const rect = targetEl?.getBoundingClientRect();
    const hasTarget = Boolean(rect && rect.width > 0);
    const cx = hasTarget ? rect.left + rect.width * 0.5 : window.innerWidth * 0.5;
    const cy = hasTarget ? Math.max(28, Math.min(window.innerHeight - 28, rect.top + rect.height * 0.5)) : 120;

    const light = isLightTheme();
    const goldCore = light ? glowSprite("#b87914", "#85560f") : glowSprite("#fff6d6", "#e2b766");
    const goldWarm = light ? glowSprite("#d49320", "#a66c12") : glowSprite("#ffe099", "#f0b44c");

    const sparks = Array.from({ length: 34 }, (_, i) => {
        const angle = (Math.PI * 2 * i) / 34 + (Math.random() - 0.5) * 0.25;
        const speed = mix(70, 210, Math.random());
        return {
            angle,
            speed,
            size: mix(7, 18, Math.random() ** 1.6),
            delay: Math.random() * 0.12,
            life: mix(0.85, 1.45, Math.random()),
            gravity: mix(26, 64, Math.random())
        };
    });

    const { canvas, ctx, ratio } = createOverlayCanvas();
    targetEl?.classList.add("cr-fx-target-glow");
    document.body.append(banner);
    window.requestAnimationFrame(() => banner.classList.add("is-visible"));

    let skipped = false;
    const onSkip = () => { skipped = true; };
    window.addEventListener("pointerdown", onSkip, { passive: true });
    window.addEventListener("keydown", onSkip, { passive: true });

    const DURATION = 2.55;
    try {
        await new Promise((resolve) => {
            let start = null;
            const frame = (now) => {
                if (skipped || isAborted() || document.hidden) {
                    resolve();
                    return;
                }
                start ??= now;
                const t = (now - start) / 1000;
                ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
                ctx.clearRect(0, 0, window.innerWidth, window.innerHeight);

                // 중심 금빛 섬광
                const flash = Math.exp(-t * 3.8);
                if (flash > 0.02) {
                    ctx.save();
                    ctx.globalCompositeOperation = light ? "source-over" : "lighter";
                    ctx.globalAlpha = flash * (light ? 0.35 : 0.65);
                    const r = mix(42, 165, easeOut(span(t, 0, 0.55)));
                    ctx.drawImage(goldCore, cx - r, cy - r * 0.65, r * 2, r * 1.3);
                    ctx.restore();
                }

                // 방사형 금빛 입자 폭발
                ctx.save();
                ctx.globalCompositeOperation = light ? "source-over" : "lighter";
                for (const s of sparks) {
                    const dt = t - s.delay;
                    if (dt <= 0 || dt >= s.life) continue;
                    const p = dt / s.life;
                    const dist = s.speed * easeOut(p) * 0.85;
                    const x = cx + Math.cos(s.angle) * dist;
                    const y = cy + Math.sin(s.angle) * dist + 0.5 * s.gravity * dt * dt;
                    const size = s.size * (1 - p * 0.55);
                    ctx.globalAlpha = Math.min(1, dt * 10) * (1 - p) ** 1.3;
                    ctx.drawImage(s.size > 12 ? goldCore : goldWarm, x - size / 2, y - size / 2, size, size);
                }
                ctx.restore();

                if (t >= DURATION) {
                    resolve();
                    return;
                }
                window.requestAnimationFrame(frame);
            };
            window.requestAnimationFrame(frame);
        });
    } finally {
        window.removeEventListener("pointerdown", onSkip);
        window.removeEventListener("keydown", onSkip);
        targetEl?.classList.remove("cr-fx-target-glow");
        canvas.remove();
        banner.remove();
    }
    return true;
}

function showCardOnly(el, durationMs, isAborted) {
    return new Promise((resolve) => {
        document.body.append(el);
        window.requestAnimationFrame(() => el.classList.add("is-visible"));
        let done = false;
        const finish = () => {
            if (done) return;
            done = true;
            window.removeEventListener("pointerdown", finish);
            window.removeEventListener("keydown", finish);
            clearTimeout(timer);
            el.remove();
            resolve(true);
        };
        const timer = window.setTimeout(finish, durationMs);
        window.addEventListener("pointerdown", finish, { passive: true });
        window.addEventListener("keydown", finish, { passive: true });
        if (isAborted()) finish();
    });
}
