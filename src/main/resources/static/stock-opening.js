import { createBuildingLights, loadImage } from "./deal-lights.js?v=4";
import { easeInOut, easeOut, isSceneEnabled, mix, reducedMotion, settle, span } from "./scene-kit.js?v=1";

/*
 * 주식 투자 개방 장면.
 *
 * 해질녘 서울 도심 창문 불빛이 켜지며 증권 계좌 개설과 거래 안내를 보여 준다.
 * 누르면 끝 모습으로 건너뛴다.
 */
const LIGHTS = [0.6, 3.8];
const NAME_AT = 1.25;
const FACTS_AT = 2.8;
const END = 4.3;
const CUES = [[0.65, "trade-bell", 0.55], [2.1, "fanfare", 0.72]];
const SEEN_KEY = "buildingStory.stockOpeningSeen";
const MIDDLE = 0.36;

function draw({ dialog, lights, view, kicker, letters, line, facts }, t) {
    if (lights) {
        const ratio = Math.min(window.devicePixelRatio || 1, 2, 1920 / dialog.clientWidth);
        const [w, h] = [Math.round(dialog.clientWidth * ratio), Math.round(dialog.clientHeight * ratio)];
        if (view.width !== w || view.height !== h) Object.assign(view, { width: w, height: h });
        lights.draw({
            lights: 1.25 * easeInOut(span(t, ...LIGHTS)) ** 0.8,
            zoom: mix(1.12, 1, easeOut(span(t, 0, END))),
            aspect: w / h, focus: 0, middle: MIDDLE, shade: 0.14
        });
        view.style.opacity = easeOut(span(t, 0, 0.7));
    }
    const kickerShow = easeOut(span(t, 0.85, 1.45));
    kicker.style.opacity = kickerShow;
    kicker.style.transform = `translateY(${(1 - kickerShow) * 10}px)`;

    letters.forEach((letter, index) => {
        const show = settle(span(t, NAME_AT + index * 0.1, NAME_AT + index * 0.1 + 0.95));
        letter.style.opacity = show;
        letter.style.transform = `translateY(${(1 - show) * 0.3}em)`;
    });
    line.style.opacity = easeOut(span(t, NAME_AT + 0.95, NAME_AT + 1.55));
    const show = easeOut(span(t, FACTS_AT, FACTS_AT + 0.7));
    facts.style.opacity = show;
    facts.style.transform = `translateY(${(1 - show) * 22}px)`;
}

export async function showStockOpening({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-stock-opening]");
    if (!dialog) return;
    const { photo, view, kicker, name, line, facts, go } = Object.fromEntries(
        [...dialog.querySelectorAll("[data-opening]")].map((part) => [part.dataset.opening, part]));
    dialog.style.setProperty("--opening-focus", `${MIDDLE * 100}%`);
    dialog.addEventListener("close", () => dialog.showModal());
    const open = () => {
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
        go.focus({ preventScroll: true });
    };

    let seen = false;
    try {
        seen = window.sessionStorage.getItem(SEEN_KEY) === dialog.dataset.event;
        window.sessionStorage.setItem(SEEN_KEY, dialog.dataset.event);
    } catch {}
    if (seen || !isSceneEnabled() || reducedMotion()) return open();

    let lights = null;
    try {
        const pictures = await Promise.race([
            Promise.all([loadImage(photo.src), loadImage("/assets/title/lights/city-seoul.webp?v=2")]),
            new Promise((resolve) => window.setTimeout(resolve, 2500))
        ]);
        lights = pictures && createBuildingLights(view, ...pictures);
    } catch {}
    if (!lights) return open();

    const letters = [...name.textContent.trim()].map((ch) => {
        const part = document.createElement("span");
        part.textContent = ch === " " ? "\u00a0" : ch;
        return part;
    });
    name.replaceChildren(...letters);
    view.hidden = false;
    photo.hidden = true;
    const parts = { dialog, lights, view, kicker, letters, line, facts };
    let start = null;
    let cue = 0;
    let done = false;
    const finish = () => {
        if (cue < CUES.length) playSfx(...CUES.at(-1).slice(1));
        cue = CUES.length;
        done = true;
        draw(parts, END);
        go.focus({ preventScroll: true });
    };
    draw(parts, 0);
    open();
    dialog.addEventListener("click", (event) => {
        if (done) return;
        event.preventDefault();
        finish();
    }, true);
    window.addEventListener("resize", () => { if (done && dialog.isConnected) draw(parts, END); });
    const frame = (now) => {
        if (done || !dialog.isConnected) return;
        start ??= now;
        const clock = (now - start) / 1000;
        while (cue < CUES.length && clock >= CUES[cue][0]) playSfx(...CUES[cue++].slice(1));
        if (clock >= END) return finish();
        draw(parts, clock);
        window.requestAnimationFrame(frame);
    };
    window.requestAnimationFrame(frame);
}
