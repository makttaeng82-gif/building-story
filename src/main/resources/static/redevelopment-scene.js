import { createBuildingLights, loadImage } from "./deal-lights.js?v=4";
import { easeIn, easeInOut, easeOut, inkSeal, isSceneEnabled, mix, reducedMotion, sceneMoney, settle, shake, span } from "./scene-kit.js?v=1";

/*
 * 재개발 결과 발표 장면.
 *
 * 창문이 반만 켜진 건물 앞에 고시문이 놓이고 지나온 단계가 차례로 나온다. 도장이 찍히는 순간 결과가 드러나
 * 확정이면 남은 창문이 모두 켜지고, 백지화면 켜져 있던 창문까지 꺼진다. 누르면 끝 모습으로 건너뛴다.
 */
const STAMP_AT = 2.1;
const LIGHTS = [STAMP_AT + 0.15, STAMP_AT + 1.75];
const END = 4.3;
const WAITING = 0.6;
const ALL_ON = 1.25;
const SEEN_KEY = "buildingStory.redevelopmentSeen";
const cues = (approved) => [[0.2, "deal-paper", 0.7], [STAMP_AT, "stamp-seal", 1],
    approved ? [STAMP_AT + 0.7, "hq-applause", 0.55] : [STAMP_AT + 0.6, "deal-loss", 0.7]];

/** t초일 때의 모습을 그린다. */
function draw({ dialog, approved, lights, view, kicker, headline, steps, desk, verdict, seal, stamp, facts, value }, t) {
    if (lights) {
        const ratio = Math.min(window.devicePixelRatio || 1, 2, 1920 / dialog.clientWidth);
        const [w, h] = [Math.round(dialog.clientWidth * ratio), Math.round(dialog.clientHeight * ratio)];
        if (view.width !== w || view.height !== h) Object.assign(view, { width: w, height: h });
        lights.draw({
            lights: mix(WAITING, approved ? ALL_ON : 0, easeInOut(span(t, ...LIGHTS))),
            zoom: mix(1.12, 1, easeOut(span(t, 0, END))) + shake(t, STAMP_AT, 0.006, 50, 12),
            aspect: w / h, focus: 0, lift: w < h ? 0 : 0.06, shade: 0.2
        });
        view.style.opacity = easeOut(span(t, 0, 0.6));
    }
    kicker.style.opacity = easeOut(span(t, 0.2, 0.7));

    const come = settle(span(t, 0.2, 0.95));
    desk.style.opacity = easeOut(span(t, 0.2, 0.5));
    desk.style.transform = `translateY(${(1 - come) * 90 + shake(t, STAMP_AT, 7, 60, 11)}px)`;
    const drop = easeIn(span(t, STAMP_AT - 0.16, STAMP_AT));
    const lift = easeIn(span(t, STAMP_AT + 0.22, STAMP_AT + 0.62));
    const hover = easeOut(span(t, STAMP_AT - 0.75, STAMP_AT - 0.3));
    stamp.style.opacity = hover * (1 - lift);
    stamp.style.transform = `translate(${lift * 40}px,${mix(mix(-190, -84, hover), 0, drop) - lift * 170}px) rotate(${mix(8, 0, drop) + lift * 9}deg)`;
    seal.style.opacity = t >= STAMP_AT ? 1 : 0;
    verdict.style.opacity = easeOut(span(t, STAMP_AT, STAMP_AT + 0.4));

    const show = settle(span(t, STAMP_AT + 0.12, STAMP_AT + 0.95));
    headline.style.opacity = show;
    headline.style.transform = `translateY(${(1 - show) * 20}px)`;
    steps.forEach((step, index) => {
        const at = index === steps.length - 1 ? STAMP_AT + 0.35 : 0.65 + index * 0.4;
        const p = easeOut(span(t, at, at + 0.5));
        step.style.opacity = p;
        step.style.transform = `translateX(${(1 - p) * -14}px)`;
    });

    const factsShow = easeOut(span(t, STAMP_AT + 0.5, STAMP_AT + 1));
    facts.style.opacity = factsShow;
    facts.style.transform = `translateY(${(1 - factsShow) * 18}px)`;
    const count = easeInOut(span(t, STAMP_AT + 0.6, STAMP_AT + 1.7));
    value.el.textContent = count >= 1 ? value.text : sceneMoney(mix(value.from, value.to, count)).replace(/[ ,]/g, "");
}

export async function showRedevelopmentScene({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-redevelopment-scene]");
    if (!dialog) return;
    const { photo, view, kicker, headline, steps, desk, verdict, seal, stamp, facts, value, confirm } = Object.fromEntries(
        [...dialog.querySelectorAll("[data-redevelopment]")].map((part) => [part.dataset.redevelopment, part]));
    const approved = dialog.dataset.approved === "true";
    seal.innerHTML = inkSeal(approved ? "인가" : "취소");
    // 확인하기 전에는 닫히지 않는다. Esc의 cancel은 막히지 않을 때가 있어 닫히면 다시 연다.
    dialog.addEventListener("close", () => dialog.showModal());
    const open = () => {
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
        confirm.focus({ preventScroll: true });
    };

    let seen = false;
    try {
        seen = window.sessionStorage.getItem(SEEN_KEY) === dialog.dataset.event;
        window.sessionStorage.setItem(SEEN_KEY, dialog.dataset.event);
    } catch {}

    let lights = null;
    try {
        const pictures = await Promise.race([
            Promise.all([loadImage(photo.src), loadImage(photo.getAttribute("src").replace("/buildings/", "/buildings/lights/").replace(/\.jpg$/, ".webp"))]),
            new Promise((resolve) => window.setTimeout(resolve, 2500))
        ]);
        lights = pictures && createBuildingLights(view, ...pictures);
    } catch {}
    if (lights) {
        view.hidden = false;
        photo.hidden = true;
    }
    stamp.hidden = false;
    const parts = {
        dialog, approved, lights, view, kicker, headline, steps: [...steps.children], desk, verdict, seal, stamp, facts,
        value: { el: value, text: value.textContent, from: Number(value.dataset.from), to: Number(value.dataset.to) }
    };
    window.addEventListener("resize", () => { if (done && dialog.isConnected) draw(parts, END); });
    const sounds = cues(approved);
    let start = null;
    let cue = 0;
    let done = seen || !isSceneEnabled() || reducedMotion();
    if (done) {
        open();
        draw(parts, END);
        return;
    }
    const finish = () => {
        if (cue < sounds.length) playSfx(...sounds.at(-1).slice(1));
        cue = sounds.length;
        done = true;
        draw(parts, END);
        confirm.focus({ preventScroll: true });
    };
    open();
    draw(parts, 0);
    dialog.addEventListener("click", (event) => {
        if (done) return;
        event.preventDefault();
        finish();
    }, true);
    const frame = (now) => {
        if (done || !dialog.isConnected) return;
        start ??= now;
        const clock = (now - start) / 1000;
        while (cue < sounds.length && clock >= sounds[cue][0]) playSfx(...sounds[cue++].slice(1));
        if (clock >= END) return finish();
        draw(parts, clock);
        window.requestAnimationFrame(frame);
    };
    window.requestAnimationFrame(frame);
}
