/**
 * 큰손 인터뷰 화면 연출: 차트 하단 군중 캔버스(34명), 비서 질문 카드, 반응 말풍선, 결과 신문 기사.
 *
 * - 주가 5일 갱신 시 차트 DOM이 교체되어도 캔버스와 사람 상태가 끊기지 않고 유지된다.
 * - 그림과 글은 현재 상태만 보여 주며 예측이나 권유를 하지 않는다.
 */

const REDUCED_MOTION = () => typeof window !== "undefined" && window.matchMedia?.("(prefers-reduced-motion: reduce)")?.matches === true;

function createCrowdPeople() {
    const people = [];
    const rows = [
        [0.64, 0.72, 14],
        [0.78, 0.90, 11],
        [0.95, 1.12, 9]
    ];
    let seed = 20261230;
    const rand = () => {
        seed = (seed * 1664525 + 1013904223) >>> 0;
        return seed / 4294967296;
    };
    rows.forEach(([y, scale, count], rowIndex) => {
        for (let i = 0; i < count; i++) {
            people.push({
                fx: (i + 0.5 + (rand() - 0.5) * 0.45) / count,
                y,
                s: scale * (0.92 + rand() * 0.16),
                ri: rowIndex,
                on: 0,
                ph: rand() * 7,
                hair: Math.floor(rand() * 4),
                phone: rand() < 0.45,
                side: rand() < 0.5 ? -1 : 1,
                arm: 0,
                rank: 0
            });
        }
    });
    people
        .map((person, index) => [Math.abs(person.fx - 0.5) * 0.9 + rand() * 0.55, index])
        .sort((a, b) => a[0] - b[0])
        .forEach(([, index], order) => {
            people[index].rank = order;
        });
    return people;
}

function drawRoundedRect(ctx, x, y, w, h, r) {
    ctx.beginPath();
    ctx.roundRect(x, y, w, h, r);
    ctx.fill();
}

function drawPerson(ctx, p, t, hot, down, light, x0, w, y0, h) {
    const e = p.on;
    if (e < 0.01) return;
    const s = p.s * (w < 420 ? 18 : 23);
    const X = x0 + (p.fx + (1 - e) * p.side * 0.48) * w;
    const bob = REDUCED_MOTION() ? 0 : Math.sin(t * 2.2 * (1 + hot * 0.7) + p.ph) * (1 + hot * 2.2);
    const Y = y0 + (p.y - 0.28) * h + bob + (1 - e) * 16;

    ctx.save();
    ctx.translate(X, Y);
    ctx.globalAlpha = Math.min(1, e * 1.6);

    const basePalette = light ? ["#475569", "#334155", "#1e293b"] : ["#1a2740", "#131e33", "#0c1526"];
    const base = basePalette[p.ri];
    const rim = down
        ? `rgba(104, 168, 255, ${0.5 - 0.1 * p.ri})`
        : `rgba(255, ${Math.round(155 - hot * 30)}, ${Math.round(145 - hot * 30)}, ${0.32 + hot * 0.4 - 0.06 * p.ri})`;

    if (p.arm > 0.02) {
        const ax = s * 0.72 * p.side;
        const ay = -s * (0.2 + 1.35 * p.arm);
        ctx.strokeStyle = base;
        ctx.lineWidth = s * 0.27;
        ctx.lineCap = "round";
        ctx.beginPath();
        ctx.moveTo(s * 0.62 * p.side, s * 1.05);
        ctx.quadraticCurveTo(s * 1.02 * p.side, s * 0.3, ax, ay);
        ctx.stroke();

        const glow = ctx.createRadialGradient(ax, ay - s * 0.2, 0, ax, ay - s * 0.2, s * 1.15);
        glow.addColorStop(0, `rgba(190, 222, 255, ${0.42 * p.arm})`);
        glow.addColorStop(1, "rgba(190, 222, 255, 0)");
        ctx.fillStyle = glow;
        ctx.fillRect(ax - s * 1.2, ay - s * 1.4, s * 2.4, s * 2.4);

        ctx.save();
        ctx.translate(ax, ay - s * 0.22);
        ctx.rotate(p.side * 0.1);
        ctx.fillStyle = "#070c16";
        drawRoundedRect(ctx, -s * 0.2, -s * 0.34, s * 0.4, s * 0.68, s * 0.06);
        ctx.fillStyle = "#d7e9ff";
        drawRoundedRect(ctx, -s * 0.155, -s * 0.28, s * 0.31, s * 0.55, s * 0.03);
        ctx.strokeStyle = "#e2475a";
        ctx.lineWidth = s * 0.045;
        ctx.beginPath();
        ctx.moveTo(-s * 0.11, s * 0.14);
        ctx.lineTo(0, s * 0.02);
        ctx.lineTo(s * 0.11, -s * 0.14);
        ctx.stroke();
        ctx.restore();
    }

    ctx.fillStyle = base;
    ctx.beginPath();
    ctx.moveTo(-s * 1.05, s * 9);
    ctx.lineTo(-s * 1.05, s * 3.4);
    ctx.bezierCurveTo(-s * 1.12, s * 1.15, -s * 0.95, s * 0.82, -s * 0.3, s * 0.66);
    ctx.lineTo(-s * 0.22, s * 0.3);
    ctx.lineTo(s * 0.22, s * 0.3);
    ctx.lineTo(s * 0.3, s * 0.66);
    ctx.bezierCurveTo(s * 0.95, s * 0.82, s * 1.12, s * 1.15, s * 1.05, s * 3.4);
    ctx.lineTo(s * 1.05, s * 9);
    ctx.fill();

    ctx.strokeStyle = rim;
    ctx.lineWidth = 1.4;
    ctx.beginPath();
    ctx.moveTo(-s * 1.04, s * 1.6);
    ctx.bezierCurveTo(-s * 1.04, s * 1.05, -s * 0.9, s * 0.82, -s * 0.3, s * 0.66);
    ctx.moveTo(s * 0.3, s * 0.66);
    ctx.bezierCurveTo(s * 0.9, s * 0.82, s * 1.04, s * 1.05, s * 1.04, s * 1.6);
    ctx.stroke();

    const longHair = p.hair === 1;
    ctx.fillStyle = base;
    ctx.beginPath();
    if (longHair) {
        ctx.ellipse(0, s * 0.12, s * 0.52, s * 0.66, 0, 0, Math.PI * 2);
        ctx.rect(-s * 0.5, s * 0.1, s, s * 0.62);
    } else {
        ctx.ellipse(0, 0, s * 0.45, s * 0.54, 0, 0, Math.PI * 2);
    }
    ctx.fill();
    if (p.hair === 2) {
        ctx.beginPath();
        ctx.arc(0, -s * 0.58, s * 0.2, 0, Math.PI * 2);
        ctx.fill();
    }
    ctx.beginPath();
    ctx.ellipse(0, longHair ? s * 0.12 : 0, longHair ? s * 0.52 : s * 0.45, longHair ? s * 0.66 : s * 0.54, 0, Math.PI * 1.06, Math.PI * 1.94);
    ctx.stroke();
    ctx.restore();
}

function parseInterviewState(root = document) {
    const script = root.querySelector("script[data-interview-state]");
    if (!script) return null;
    try {
        const parsed = JSON.parse(script.textContent || "null");
        return parsed && typeof parsed === "object" && parsed.id ? parsed : null;
    } catch {
        return null;
    }
}

function escapeHtml(text) {
    return String(text ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;");
}

function renderTrustDots(level) {
    const n = Math.max(0, Math.min(5, Number(level) || 0));
    return `<span class="stock-interview-dots" aria-hidden="true">${[1, 2, 3, 4, 5].map((i) => `<i class="${i <= n ? "on" : ""}"></i>`).join("")}</span>`;
}

function renderCompanyFacts(facts) {
    if (!Array.isArray(facts) || facts.length === 0) return "";
    return `<div class="stock-interview-facts"><span>회사 사정</span>${facts.map((f) => {
        const tone = f.tone === "good" || f.tone === "bad" ? f.tone : "mid";
        return `<span class="f ${tone}">${escapeHtml(f.label)} <b>${escapeHtml(f.value)}</b></span>`;
    }).join("")}</div>`;
}

export function renderCrowdOnCanvas(ctx, people, {
    state,
    t,
    dt,
    reducedMotion,
    light,
    W,
    H,
    currentPx,
    effectiveZoneHeight
}) {
    if (!ctx || currentPx < 20) return 0;
    const plotLeft = 16;
    const plotRight = W - (W < 500 ? 98 : 118);
    const axisBottom = H - 56;
    const zH = currentPx;
    const z0 = axisBottom - zH;
    const crowdCount = state ? Math.max(0, Math.min(people.length, Number(state.crowdCount) || 0)) : 0;
    const hot = crowdCount / people.length;
    const down = state?.candleDirection === "down";

    ctx.save();
    ctx.beginPath();
    ctx.rect(plotLeft, 24, Math.max(10, plotRight - plotLeft), Math.max(10, axisBottom - 24));
    ctx.clip();

    const bg = ctx.createLinearGradient(0, z0, 0, axisBottom);
    if (light) {
        bg.addColorStop(0, "rgba(248, 250, 252, 0)");
        bg.addColorStop(0.35, "rgba(241, 245, 249, 0.86)");
        bg.addColorStop(1, "rgba(226, 232, 240, 0.96)");
    } else {
        bg.addColorStop(0, "rgba(9, 14, 24, 0)");
        bg.addColorStop(0.35, "rgba(9, 14, 24, 0.85)");
        bg.addColorStop(1, "rgba(6, 10, 18, 0.98)");
    }
    ctx.fillStyle = bg;
    ctx.fillRect(plotLeft, z0, plotRight - plotLeft, axisBottom - z0);

    let drawn = 0;
    people.forEach((p) => {
        const wantOn = state && p.rank < crowdCount ? 1 : 0;
        p.on = reducedMotion
            ? wantOn
            : p.on + (wantOn - p.on) * (1 - Math.pow(0.02, dt * (wantOn ? 1.5 : 1) * (0.6 + p.rank / people.length)));
        const wantArm = wantOn && p.phone && hot > 0.5 && !down && p.ri < 2 ? 1 : 0;
        p.arm = reducedMotion ? wantArm : p.arm + (wantArm - p.arm) * (1 - Math.pow(0.03, dt));
        if (p.on >= 0.01) drawn++;
        drawPerson(ctx, p, t, hot, down, light, plotLeft, plotRight - plotLeft, z0, effectiveZoneHeight);
    });

    const fade = ctx.createLinearGradient(0, axisBottom - 44, 0, axisBottom);
    if (light) {
        fade.addColorStop(0, "rgba(226, 232, 240, 0)");
        fade.addColorStop(1, "rgba(226, 232, 240, 0.92)");
    } else {
        fade.addColorStop(0, "rgba(6, 10, 18, 0)");
        fade.addColorStop(1, "rgba(6, 10, 18, 0.92)");
    }
    ctx.fillStyle = fade;
    ctx.fillRect(plotLeft, axisBottom - 44, plotRight - plotLeft, 44);
    ctx.restore();
    return drawn;
}

function stageRank(stage) {
    if (stage === "ARTICLE") return 4;
    if (stage === "ACTIVE") return 3;
    if (stage === "ASKING_SECOND") return 2;
    if (stage === "ASKING_FIRST") return 1;
    return 0;
}

/**
 * 같은 인터뷰(id)에서 늦게 도착한 응답을 현재 화면 상태와 대조한다.
 * - 앞 단계(질문·진행 중 < 기사)이거나 같은 단계에서 remainingDays가 더 크면 stale로 거른다.
 * - 현재 질문을 해결하며 다음 단계(예: ASKING_SECOND -> ACTIVE)로 진행하는 응답은 수용하되,
 *   그사이 소프트 틱으로 줄어든 remainingDays가 되돌아가지 않도록 더 작은 날짜로 맞춘다.
 */
export function resolveActionView(currentState, nextView) {
    if (!currentState || !nextView || currentState.id !== nextView.id) {
        return { stale: false, view: nextView };
    }
    const curRank = stageRank(currentState.stage);
    const nextRank = stageRank(nextView.stage);
    if (nextRank < curRank) {
        return { stale: true, view: currentState };
    }
    const curDays = Number(currentState.remainingDays);
    const nextDays = Number(nextView.remainingDays);
    const bothFinite = Number.isFinite(curDays) && Number.isFinite(nextDays);
    if (nextRank === curRank && bothFinite && nextDays > curDays) {
        return { stale: true, view: currentState };
    }
    if (nextRank > curRank && bothFinite && nextDays > curDays) {
        return { stale: false, view: { ...nextView, remainingDays: curDays } };
    }
    return { stale: false, view: nextView };
}

export function isStaleActionResponse(currentState, nextView) {
    return resolveActionView(currentState, nextView).stale;
}

export function bubblePositionForCrowd(people, { crowdCount, remainingDays = 0, W, H, zoneHeight, bubbleWidth = 120 }) {
    const count = Math.max(0, Math.min(people.length, Number(crowdCount) || 0));
    if (count <= 0 || !W || !H || zoneHeight <= 0) return null;
    const plotLeft = 16;
    const plotRight = W - (W < 500 ? 98 : 118);
    const plotW = Math.max(40, plotRight - plotLeft);
    const axisBottom = H - 56;
    const z0 = axisBottom - zoneHeight;
    const visible = people.filter((p) => p.rank < count).sort((a, b) => a.rank - b.rank);
    if (visible.length === 0) return null;
    const pickIdx = visible.length <= 3 ? 0 : Math.abs(Number(remainingDays) || 0) % Math.min(visible.length, 6);
    const speaker = visible[pickIdx];
    const s = speaker.s * (plotW < 420 ? 18 : 23);
    const personX = plotLeft + speaker.fx * plotW;
    const personY = z0 + (speaker.y - 0.28) * zoneHeight;
    const headTopY = personY - s * 1.25;
    const halfW = Math.min(plotW / 2 - 4, Math.max(24, (Number(bubbleWidth) || 120) / 2));
    const minX = plotLeft + halfW + 4;
    const maxX = Math.max(minX, plotRight - halfW - 4);
    const left = Math.round(Math.max(minX, Math.min(maxX, personX)));
    const rawBottom = H - headTopY + 8;
    const bottom = Math.round(Math.max(76, Math.min(H - 36, rawBottom)));
    return { left, bottom };
}

export { createCrowdPeople };

export function initStockInterviewStage({ onNotice, onStateChange } = {}) {
    const isChartOnlyWindow = document.body.classList.contains("stock-chart-window");
    const people = createCrowdPeople();
    let state = parseInterviewState(document);
    let stateVersion = 0;
    let visible = true;
    let zone = state ? 1 : 0;
    let lastZoneHeight = 158;
    let lastTime = 0;
    let lastBubbleKey = "";
    let rafId = 0;
    let observer = null;
    let resizeTimer = 0;
    let trustAnimTimer = 0;

    function currentShell() {
        return document.querySelector(".stock-chart-shell[data-stock-chart]");
    }

    function ensureStage(shell) {
        if (!shell) return null;
        let stage = shell.querySelector("[data-interview-stage]");
        if (!stage) {
            stage = document.createElement("div");
            stage.className = "stock-interview-stage";
            stage.dataset.interviewStage = "";
            stage.innerHTML = `
                <canvas class="stock-interview-canvas" aria-hidden="true"></canvas>
                <div class="stock-interview-mood" data-interview-mood></div>
                <div class="stock-interview-ask" data-interview-ask hidden role="region" aria-label="큰손 인터뷰 질문"></div>
                <div class="stock-interview-paper" data-interview-paper hidden role="dialog" aria-label="인터뷰 결과 기사"></div>
            `;
            shell.append(stage);
        }
        return stage;
    }

    function isAskingState() {
        return !isChartOnlyWindow && Boolean(state) && (state.stage === "ASKING_FIRST" || state.stage === "ASKING_SECOND");
    }

    function placeAskBelow(shell) {
        if (!shell) return false;
        const svg = shell.querySelector("svg.stock-candle-chart");
        const svgH = svg?.clientHeight || shell.clientHeight || 0;
        return window.innerWidth <= 820 || (svgH > 0 && svgH < 340);
    }

    function ensureAskBelow(shell) {
        if (!shell || !shell.parentElement) return null;
        let below = shell.parentElement.querySelector("[data-interview-ask-below]");
        if (!below) {
            below = document.createElement("div");
            below.className = "stock-interview-ask is-below";
            below.dataset.interviewAskBelow = "";
            below.hidden = true;
            below.setAttribute("role", "region");
            below.setAttribute("aria-label", "큰손 인터뷰 질문");
            shell.after(below);
        }
        return below;
    }

    function targetZoneHeight(shell) {
        if (!shell || !state) return 0;
        if (isAskingState()) {
            if (placeAskBelow(shell)) {
                return state.stage === "ASKING_SECOND"
                        ? (shell.clientWidth < 520 ? 128 : 158)
                        : 0;
            }
            const stage = shell.querySelector("[data-interview-stage]");
            const ask = stage?.querySelector("[data-interview-ask]");
            const svg = shell.querySelector("svg.stock-candle-chart");
            const svgH = svg?.clientHeight || shell.clientHeight || 420;
            const askH = ask && !ask.hidden ? ask.offsetHeight : 0;
            return Math.min(Math.round(svgH * 0.62), Math.max(220, askH + 54));
        }
        return shell.clientWidth < 520 ? 128 : 158;
    }

    function syncMarkers(shell) {
        if (!shell) return;
        const markers = state?.markers && Array.isArray(state.markers) ? state.markers : [];
        const nextJson = markers.length ? JSON.stringify(markers) : "";
        if (shell.dataset.interviewMarkers !== nextJson) {
            shell.dataset.interviewMarkers = nextJson;
            shell.dispatchEvent(new CustomEvent("stock:chart-relayout"));
        }
    }

    function syncNewsStrip() {
        if (isChartOnlyWindow) return;
        const detail = document.querySelector("[data-stock-detail]");
        if (!detail) return;
        let strip = detail.querySelector(".stock-active-news-strip");
        let chip = detail.querySelector("[data-interview-news-chip]");
        if (!state) {
            chip?.remove();
            if (strip && strip.children.length === 0) strip.remove();
            return;
        }
        if (!strip) {
            strip = document.createElement("div");
            strip.className = "stock-active-news-strip";
            strip.setAttribute("aria-label", "이 종목의 최근 소식");
            const chartRegion = detail.querySelector("[data-stock-chart-region]");
            if (chartRegion) chartRegion.before(strip);
        }
        if (!chip) {
            chip = document.createElement("div");
            chip.className = "stock-active-news-chip is-interview";
            chip.dataset.interviewNewsChip = "";
            strip.prepend(chip);
        }
        const dueText = state.stage === "ARTICLE"
            ? "결과 발표"
            : (Number.isFinite(Number(state.remainingDays))
                ? `신사업 결과까지 D-${Math.max(0, Number(state.remainingDays))}`
                : (state.newsDueText || ""));
        chip.innerHTML = `
            <span class="stock-news-certainty-pill">${escapeHtml(state.newsBadge)}</span>
            <strong>${escapeHtml(state.newsText)}</strong>
            <em data-interview-news-due>${escapeHtml(dueText)}</em>
        `;
    }

    async function postInterviewAction(url, bodyParams) {
        const body = bodyParams ? new URLSearchParams(bodyParams) : undefined;
        const res = await fetch(url, {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8", "X-Requested-With": "fetch" },
            body
        });
        if (!res.ok) throw new Error("Interview request failed");
        return res.json();
    }

    function syncListTags(listTags) {
        if (!listTags || typeof listTags !== "object") return;
        document.querySelectorAll("[data-stock-row]").forEach((row) => {
            const tagEl = row.querySelector("[data-interview-list-tag]");
            if (tagEl) tagEl.textContent = listTags[row.dataset.stockRow] || "";
        });
    }

    function applyActionResponse(data, reqVersion, reqStockKey) {
        if (!data || typeof data !== "object") return;
        const currentStockKey = document.querySelector("[data-stock-detail]")?.dataset.stockDetail || "";
        const hasView = Object.prototype.hasOwnProperty.call(data, "view");
        const nextViewCandidate = hasView ? (data.view ?? null) : null;
        const resolved = hasView ? resolveActionView(state, nextViewCandidate) : { stale: false, view: state };
        const stale = resolved.stale
            || (!data.ok && reqVersion !== undefined && reqVersion !== stateVersion)
            || (reqStockKey && currentStockKey && reqStockKey !== currentStockKey);
        if (!stale) {
            if (data.listTags) {
                const tags = { ...data.listTags };
                if (resolved.view && resolved.view.stockKey && Number.isFinite(Number(resolved.view.remainingDays)) && tags[resolved.view.stockKey]) {
                    tags[resolved.view.stockKey] = `인터뷰 D-${Math.max(0, Number(resolved.view.remainingDays))}`;
                }
                syncListTags(tags);
            }
            const viewMatchesStock = !hasView
                || (resolved.view == null
                    ? (Boolean(data.ok) || !state || !reqStockKey || state.stockKey === reqStockKey)
                    : (!currentStockKey || !resolved.view.stockKey || resolved.view.stockKey === currentStockKey));
            if (hasView && viewMatchesStock) {
                const nextView = resolved.view ?? null;
                window.dispatchEvent(new CustomEvent("stock:interview-updated", { detail: nextView }));
                document.body.dataset.interviewRevision = String(Number(document.body.dataset.interviewRevision || 0) + 1);
                onStateChange?.(nextView);
            } else if (data.listTags) {
                document.body.dataset.interviewRevision = String(Number(document.body.dataset.interviewRevision || 0) + 1);
                onStateChange?.(state);
            }
        }
        if (data.message) onNotice?.(data.message, Boolean(data.ok));
    }

    function renderQuestionCard(stage, shell) {
        const inlineAsk = stage.querySelector("[data-interview-ask]");
        const belowAsk = ensureAskBelow(shell);
        if (!inlineAsk && !belowAsk) return;
        if (!isAskingState()) {
            if (inlineAsk) { inlineAsk.hidden = true; inlineAsk.replaceChildren(); }
            if (belowAsk) { belowAsk.hidden = true; belowAsk.replaceChildren(); }
            return;
        }
        const useBelow = placeAskBelow(shell);
        const ask = useBelow && belowAsk ? belowAsk : inlineAsk;
        const other = useBelow ? inlineAsk : belowAsk;
        if (other) {
            other.hidden = true;
            other.replaceChildren();
        }
        if (!ask) return;

        const avatarHtml = state.speakerAvatarUrl
            ? `<img src="${escapeHtml(state.speakerAvatarUrl)}" alt="${escapeHtml(state.speakerName)}">`
            : "";
        const trustLevel = Number(state.trustLevel) || 3;
        const trustLabel = state.trustLabel || "보통";
        const watchTrustHtml = state.trustCanRecover
            ? '믿음: <span class="up">조금 되찾음</span>'
            : "믿음: 그대로";
        const options = state.stage === "ASKING_FIRST"
            ? [
                {
                    value: "CONFIDENT",
                    title: "성공을 확신합니다",
                    desc: "사람이 많이 모여요",
                    trustDesc: '믿음: 맞으면 <span class="up">오름</span> · 틀리면 <span class="dn">크게 내림</span>',
                    endpoint: `/stocks/interview/${state.id}/answer`
                },
                {
                    value: "WATCH",
                    title: "지켜보겠습니다",
                    desc: "사람이 조금 모여요",
                    trustDesc: watchTrustHtml,
                    endpoint: `/stocks/interview/${state.id}/answer`
                },
                {
                    value: "DECLINED",
                    title: "답하지 않기",
                    desc: "평소 주식과 똑같아요",
                    trustDesc: "믿음: 그대로",
                    endpoint: `/stocks/interview/${state.id}/answer`
                }
            ]
            : [
                {
                    value: "STILL_CONFIDENT",
                    title: "그렇습니다",
                    desc: "다음에 크게 오르거나 크게 내려요",
                    trustDesc: '믿음: 맞으면 <span class="up">오름</span> · 틀리면 <span class="dn">더 크게 내림</span>',
                    endpoint: `/stocks/interview/${state.id}/answer-second`
                },
                {
                    value: "GOT_AHEAD",
                    title: "기대가 앞섰네요",
                    desc: "모인 사람이 조금 줄어요",
                    trustDesc: '믿음: 맞으면 <span class="up">조금 오름</span> · 틀려도 <span class="dn">조금만 내림</span>',
                    endpoint: `/stocks/interview/${state.id}/answer-second`
                }
            ];

        const answerDays = Math.max(0, Number(state.answerRemainingDays) || 0);
        const deadlineHtml = answerDays > 0
            ? `<span class="stock-interview-deadline" data-interview-answer-days>답할 시간 ${answerDays}일</span>`
            : "";

        ask.innerHTML = `
            <div class="stock-interview-ask-who">
                ${avatarHtml}
                <div class="stock-interview-ask-who-main">
                    <div class="stock-interview-speaker-row">
                        <span class="stock-interview-speaker-badge">${escapeHtml(state.speakerName)}</span>
                        ${deadlineHtml}
                    </div>
                    <p>${escapeHtml(state.questionPrompt)}</p>
                </div>
                <div class="stock-interview-trust">
                    내 말에 대한 믿음<br>${renderTrustDots(trustLevel)}<b>${escapeHtml(trustLabel)}</b>
                </div>
            </div>
            ${renderCompanyFacts(state.companyFacts)}
            <div class="stock-interview-opts ${options.length === 2 ? "is-two" : ""}">
                ${options.map((opt) => `
                    <button type="button" data-iv-answer="${opt.value}" data-iv-endpoint="${opt.endpoint}">
                        <b>${escapeHtml(opt.title)}</b>
                        <small>${escapeHtml(opt.desc)}</small>
                        <small>${opt.trustDesc}</small>
                    </button>
                `).join("")}
            </div>
        `;
        ask.hidden = false;

        ask.querySelectorAll("button[data-iv-answer]").forEach((btn) => {
            btn.addEventListener("click", async () => {
                const reqVersion = stateVersion;
                const reqStockKey = state?.stockKey || document.querySelector("[data-stock-detail]")?.dataset.stockDetail || "";
                ask.querySelectorAll("button").forEach((b) => { b.disabled = true; });
                try {
                    const data = await postInterviewAction(btn.dataset.ivEndpoint, { answer: btn.dataset.ivAnswer });
                    applyActionResponse(data, reqVersion, reqStockKey);
                } catch {
                    ask.querySelectorAll("button").forEach((b) => { b.disabled = false; });
                    onNotice?.("요청을 처리하지 못했습니다. 다시 시도해 주세요.", false);
                }
            });
        });
    }

    function renderArticle(stage) {
        const paper = stage.querySelector("[data-interview-paper]");
        if (!paper) return;
        if (trustAnimTimer) {
            window.clearTimeout(trustAnimTimer);
            trustAnimTimer = 0;
        }
        if (isChartOnlyWindow || !state || state.stage !== "ARTICLE" || !state.article) {
            paper.hidden = true;
            paper.replaceChildren();
            return;
        }
        const a = state.article;
        const initialLevel = REDUCED_MOTION() ? a.trustLevelAfter : a.trustLevelBefore;
        paper.innerHTML = `
            <div class="stock-interview-sheet">
                <div class="stock-interview-mast">
                    <b>건물주경제</b>
                    <span>${escapeHtml(a.stockName)} 특집</span>
                </div>
                <h3>${escapeHtml(a.headline)}</h3>
                <p class="stock-interview-sub">${escapeHtml(a.subhead)}</p>
                <dl class="stock-interview-dl">
                    <dt>내가 한 말</dt><dd>${escapeHtml(a.saidText)}</dd>
                    <dt>내가 판 날</dt><dd>${escapeHtml(a.sellTimingText)}</dd>
                    <dt>실제 결과</dt><dd>${escapeHtml(a.actualResultText)}</dd>
                    <dt>${escapeHtml(a.profitLabel)}</dt>
                    <dd class="${a.profitPositive ? "is-up" : "is-dn"}">${escapeHtml(a.profitText)}</dd>
                </dl>
                <div class="stock-interview-trust-row">
                    <span>내 말에 대한 믿음</span>
                    <span class="stock-interview-trust-change">${renderTrustDots(initialLevel)}<b>${escapeHtml(a.trustChangeLabel)}</b></span>
                    <small>${escapeHtml(a.trustNote)}</small>
                </div>
                <div class="stock-interview-paper-actions">
                    <button type="button" class="stock-interview-paper-close" data-iv-dismiss>닫기</button>
                </div>
            </div>
        `;
        paper.hidden = false;
        if (!REDUCED_MOTION() && a.trustLevelAfter !== a.trustLevelBefore) {
            trustAnimTimer = window.setTimeout(() => {
                paper.querySelectorAll(".stock-interview-trust-change .stock-interview-dots i").forEach((dot, idx) => {
                    dot.classList.toggle("on", idx < a.trustLevelAfter);
                });
            }, 500);
        }
        paper.querySelector("[data-iv-dismiss]")?.addEventListener("click", async (ev) => {
            const btn = ev.currentTarget;
            const reqVersion = stateVersion;
            const reqStockKey = state?.stockKey || document.querySelector("[data-stock-detail]")?.dataset.stockDetail || "";
            btn.disabled = true;
            try {
                const data = await postInterviewAction(`/stocks/interview/${state.id}/dismiss`);
                applyActionResponse(data, reqVersion, reqStockKey);
            } catch {
                btn.disabled = false;
                onNotice?.("기사를 닫지 못했습니다. 다시 시도해 주세요.", false);
            }
        });
    }

    function showReactionBubble(stage, shell) {
        const activeZeroCrowd = state && state.stage === "ACTIVE" && (Number(state.crowdCount) || 0) <= 0;
        if (isChartOnlyWindow || !state || !state.reactionBubble || state.stage === "ASKING_FIRST" || state.stage === "ASKING_SECOND" || activeZeroCrowd) {
            stage.querySelectorAll(".stock-interview-bub").forEach((el) => el.remove());
            lastBubbleKey = "";
            return;
        }
        const bubbleKey = `${state.id}:${state.remainingDays}:${state.reactionBubble}`;
        if (bubbleKey === lastBubbleKey) return;
        lastBubbleKey = bubbleKey;
        stage.querySelectorAll(".stock-interview-bub").forEach((el) => el.remove());
        const el = document.createElement("div");
        el.className = "stock-interview-bub";
        el.textContent = state.reactionBubble;
        stage.append(el);
        const svg = shell?.querySelector("svg.stock-candle-chart");
        const W = svg?.clientWidth || shell?.clientWidth || 0;
        const H = svg?.clientHeight || shell?.clientHeight || 0;
        const zH = targetZoneHeight(shell);
        const pos = bubblePositionForCrowd(people, {
            crowdCount: state.crowdCount,
            remainingDays: state.remainingDays,
            W,
            H,
            zoneHeight: zH,
            bubbleWidth: el.offsetWidth || 120
        });
        if (pos) {
            el.style.left = `${pos.left}px`;
            el.style.bottom = `${pos.bottom}px`;
        }
        window.setTimeout(() => el.remove(), 3500);
    }

    function applyState() {
        const shell = currentShell();
        if (!shell) return;
        const stage = ensureStage(shell);
        if (!stage) return;

        syncMarkers(shell);
        syncNewsStrip();
        stage.hidden = !state && zone < 0.02;

        const mood = stage.querySelector("[data-interview-mood]");
        if (mood) {
            mood.textContent = !isChartOnlyWindow && state && state.stage === "ACTIVE" ? (state.crowdStatusText || "") : "";
        }
        renderQuestionCard(stage, shell);
        renderArticle(stage);
        showReactionBubble(stage, shell);

        if (REDUCED_MOTION()) {
            zone = state ? 1 : 0;
            const zPx = Math.round(zone * targetZoneHeight(shell));
            shell.dataset.interviewZonePx = String(zPx);
            shell.dispatchEvent(new CustomEvent("stock:chart-relayout"));
            drawFrame(performance.now());
        } else if (!rafId) {
            rafId = requestAnimationFrame(loop);
        }
    }

    function drawFrame(ms) {
        const shell = currentShell();
        if (!shell) return;
        const stage = shell.querySelector("[data-interview-stage]");
        if (!stage) return;
        const canvas = stage.querySelector("canvas");
        if (!canvas) return;

        const t = ms / 1000;
        const dt = lastTime ? Math.min(0.05, Math.max(0.001, t - lastTime)) : 0.016;
        lastTime = t;

        const targetH = targetZoneHeight(shell);
        if (targetH > 0) lastZoneHeight = targetH;
        const wantZone = state && targetH > 0 ? 1 : 0;
        const prevZone = zone;
        zone = REDUCED_MOTION() ? wantZone : zone + (wantZone - zone) * (1 - Math.pow(0.015, dt));
        if (Math.abs(zone - wantZone) < 0.002) zone = wantZone;

        const effectiveZoneHeight = targetH > 0 ? targetH : lastZoneHeight;
        const currentPx = Math.round(zone * effectiveZoneHeight);
        if (String(currentPx) !== shell.dataset.interviewZonePx) {
            shell.dataset.interviewZonePx = String(currentPx);
            shell.dispatchEvent(new CustomEvent("stock:chart-relayout"));
        }

        stage.hidden = !state && zone < 0.02;
        if (stage.hidden) return;

        const svg = shell.querySelector("svg.stock-candle-chart");
        if (!svg) return;
        const svgTop = svg.offsetTop || 0;
        const W = svg.clientWidth || shell.clientWidth;
        const H = svg.clientHeight || shell.clientHeight;
        if (!W || !H) return;
        stage.style.top = `${svgTop}px`;
        stage.style.height = `${H}px`;
        stage.style.bottom = "auto";
        const dpr = window.devicePixelRatio || 1;
        const cw = Math.round(W * dpr);
        const ch = Math.round(H * dpr);
        if (canvas.width !== cw || canvas.height !== ch) {
            canvas.width = cw;
            canvas.height = ch;
        }
        const ctx = canvas.getContext("2d");
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        ctx.clearRect(0, 0, W, H);

        if (zone >= 0.02 && currentPx >= 20) {
            renderCrowdOnCanvas(ctx, people, {
                state,
                t,
                dt,
                reducedMotion: REDUCED_MOTION(),
                light: document.documentElement.dataset.stockTheme === "light",
                W,
                H,
                currentPx,
                effectiveZoneHeight
            });
        }

        if (!state && zone === 0 && prevZone > 0) {
            stage.hidden = true;
        }
    }

    function loop(ms) {
        if (!visible || REDUCED_MOTION()) {
            rafId = 0;
            return;
        }
        drawFrame(ms);
        if (state || zone > 0.01) {
            rafId = requestAnimationFrame(loop);
        } else {
            rafId = 0;
        }
    }

    function observeVisibility() {
        const shell = currentShell();
        if (!shell || typeof IntersectionObserver === "undefined") return;
        observer?.disconnect();
        observer = new IntersectionObserver((entries) => {
            visible = entries[0]?.isIntersecting !== false;
            if (visible && !REDUCED_MOTION() && !rafId && (state || zone > 0.01)) {
                rafId = requestAnimationFrame(loop);
            }
        });
        observer.observe(shell);
    }

    window.addEventListener("stock:interview-updated", (event) => {
        stateVersion += 1;
        state = event.detail === undefined ? parseInterviewState(document) : event.detail;
        observeVisibility();
        applyState();
    });

    window.addEventListener("stock:interview-day-tick", (event) => {
        if (!state) return;
        const delta = Math.max(1, Number(event.detail?.deltaDays) || 1);
        if (Number.isFinite(Number(state.remainingDays))) {
            state = { ...state, remainingDays: Math.max(0, Number(state.remainingDays) - delta) };
        }
        if (state.stage === "ASKING_FIRST" || state.stage === "ASKING_SECOND") {
            const nextAnswerDays = Math.max(0, (Number(state.answerRemainingDays) || 0) - delta);
            if (nextAnswerDays <= 0) {
                if (state.stage === "ASKING_SECOND") {
                    state = { ...state, stage: "ACTIVE", answerRemainingDays: 0 };
                    applyState();
                } else {
                    const expiredKey = state.stockKey;
                    state = null;
                    if (expiredKey) syncListTags({ [expiredKey]: "" });
                    applyState();
                }
            } else {
                state = { ...state, answerRemainingDays: nextAnswerDays };
                document.querySelectorAll("[data-interview-answer-days]").forEach((el) => {
                    el.textContent = `답할 시간 ${nextAnswerDays}일`;
                });
            }
        }
    });

    window.addEventListener("resize", () => {
        if (resizeTimer) window.clearTimeout(resizeTimer);
        resizeTimer = window.setTimeout(() => {
            resizeTimer = 0;
            if (state) applyState();
        }, 120);
    }, { passive: true });

    observeVisibility();
    applyState();
}
