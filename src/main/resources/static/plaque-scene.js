import { loadImage } from "./deal-lights.js?v=2";
import { easeIn, easeInOut, easeOut, mix, shake, span } from "./scene-kit.js?v=1";

/*
 * 기업 승급 현판식.
 *
 * 사옥 벽에 걸린 옛 현판을 떼고 새 단계가 새겨진 황동 현판을 단다. 끝나면 승급 카드가 열린다.
 */
const FRESH_START = 1.1;
const HIT = 1.98;
const SETTLED = 3.3;
const END = 4.9;
const CUES = [[0.78, "deal-keys-down", 0.6], [HIT, "stamp-seal", 1], [HIT + 0.14, "fanfare", 0.9]];

const plate = (name) => `<div class="plaque" data-plaque="${name}"><div class="plaque-text"><span></span><b></b></div><i data-plaque-shine></i></div>`;
const MARKUP = `
<div class="plaque-wall" data-plaque="wall"></div>
<div class="plaque-dark" data-plaque="dark"></div>
${plate("old")}${plate("fresh")}
<p class="plaque-caption" data-plaque="caption"></p>
<span class="deal-hint" data-plaque="hint">누르면 넘어갑니다</span>`;

/** from이 없으면 떼어 낼 옛 현판 없이 새 현판만 단다. */
export function buildPlaque({ company, from, to, caption = `${to}이 됐습니다` }) {
    const dialog = document.createElement("dialog");
    dialog.className = "plaque-scene";
    dialog.tabIndex = -1;
    dialog.dataset.plaqueScene = "";
    dialog.setAttribute("aria-label", `${company} · ${caption}`);
    dialog.innerHTML = MARKUP;
    const parts = Object.fromEntries([...dialog.querySelectorAll("[data-plaque]")].map((part) => [part.dataset.plaque, part]));
    for (const [part, stage] of [[parts.old, from], [parts.fresh, to]]) {
        part.querySelector("span").textContent = company;
        part.querySelector("b").textContent = stage;
        part.hidden = !stage;
        part.style.setProperty("--plaque-fit", Math.min(1, 14 / company.length));
    }
    parts.caption.textContent = caption;
    return { dialog, ...parts };
}

/** t초일 때의 모습을 그린다. */
export function drawPlaque({ wall, dark, old, fresh, caption, hint }, t) {
    const jolt = shake(t, HIT, 7, 60, 11);
    wall.style.transform = `translateY(${jolt * 0.5}px) scale(${1.04 + 0.03 * easeInOut(span(t, 0, SETTLED))})`;
    dark.style.opacity = mix(0.72, 0.42, easeOut(span(t, 0.15, 0.7))) - 0.42 * easeInOut(span(t, HIT, HIT + 0.7));

    // 옛 현판: 살짝 들렸다가 앞으로 떨어져 나간다.
    const loosen = easeOut(span(t, 0.62, 0.86));
    const drop = easeIn(span(t, 0.84, 1.4));
    old.style.opacity = 1 - span(t, 1.28, 1.4);
    old.style.transform = `translate(-50%,-50%) translate(${drop * -60}px,${drop * window.innerHeight * 0.95}px) rotate(${loosen * -3.5 - drop * 13}deg) scale(${1 + loosen * 0.05 + drop * 0.5})`;
    old.style.filter = `drop-shadow(0 ${6 + loosen * 16}px ${7 + loosen * 20}px rgb(0 0 0 / .72)) brightness(.62) saturate(.7) blur(${drop * 3}px)`;

    // 새 현판: 눈앞에서 벽으로 다가가 붙는다.
    const come = easeInOut(span(t, 1.36, 1.78));
    const push = easeIn(span(t, 1.8, HIT));
    const height = mix(mix(1.15, 0.16, come), 0, push);
    fresh.style.opacity = span(t, 1.36, 1.5);
    fresh.style.transform = `translate(-50%,-50%) translateY(${(1 - come) * window.innerHeight * -0.4 + jolt}px) rotate(${mix(-6, 0, come)}deg) scale(${1 + height})`;
    fresh.style.filter = `drop-shadow(0 ${7 + height * 90}px ${8 + height * 70}px rgb(0 0 0 / ${0.78 - height * 0.3})) blur(${(1 - come) * 5}px)`;
    fresh.style.setProperty("--shine", `${mix(-40, 140, easeInOut(span(t, HIT + 0.05, HIT + 1.15)))}%`);

    const show = easeOut(span(t, HIT + 0.45, HIT + 0.95));
    caption.style.opacity = show;
    caption.style.transform = `translate(-50%, ${(1 - show) * 16}px)`;
    hint.style.opacity = span(t, 0.6, 1) * 0.72;
}

/** 현판식을 보여 주고 끝나면 true로 돌아온다. 그림을 불러오지 못하면 바로 false. */
export async function playPlaque(promotion, { playSfx, onOpen }) {
    const ready = await Promise.race([
        Promise.all(["wall", "plaque"].map((name) => loadImage(`/assets/deal/${name}.webp`))).then(() => true, () => false),
        new Promise((resolve) => window.setTimeout(resolve, 3000))
    ]);
    if (!ready) return false;
    const parts = buildPlaque(promotion);
    const { dialog } = parts;
    document.body.append(dialog);
    dialog.showModal();
    onOpen?.();
    // 떼어 낼 현판이 없으면 새 현판이 다가오는 순간부터 시작한다.
    const opening = promotion.from ? 0 : FRESH_START;
    try {
        await new Promise((done, fail) => {
            let start = null;
            let clock = opening;
            let cue = CUES.findIndex(([at]) => at >= opening);
            let closingAt = null;
            const next = () => {
                if (clock < SETTLED) {
                    start -= (SETTLED - clock) * 1000;
                    if (cue < CUES.length) playSfx(...CUES.at(-1).slice(1));
                    cue = CUES.length;
                } else {
                    closingAt ??= clock;
                }
            };
            dialog.addEventListener("click", next);
            dialog.addEventListener("keydown", (event) => {
                event.stopPropagation();
                if (event.key !== "Enter" && event.key !== " ") return;
                event.preventDefault();
                next();
            });
            dialog.addEventListener("cancel", (event) => {
                event.preventDefault();
                closingAt ??= clock;
            });
            const frame = (now) => {
                try {
                    start ??= now;
                    clock = opening + (now - start) / 1000;
                    while (cue < CUES.length && clock >= CUES[cue][0]) playSfx(...CUES[cue++].slice(1));
                    if (clock >= END) closingAt ??= clock;
                    drawPlaque(parts, clock);
                    const closed = closingAt === null ? 0 : span(clock, closingAt, closingAt + 0.3);
                    dialog.style.opacity = easeOut(span(clock, opening, opening + 0.25)) * (1 - closed);
                    if (closed >= 1) done();
                    else window.requestAnimationFrame(frame);
                } catch (error) {
                    fail(error);
                }
            };
            window.requestAnimationFrame(frame);
        });
    } finally {
        dialog.remove();
    }
    return true;
}
