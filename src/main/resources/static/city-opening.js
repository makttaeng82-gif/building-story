import { createBuildingLights, loadImage } from "./deal-lights.js?v=4";
import { easeInOut, easeOut, isSceneEnabled, mix, reducedMotion, settle, span } from "./scene-kit.js?v=1";

/*
 * 도시 개방 장면.
 *
 * 불 꺼진 해질녘 도시에서 도심부터 창문이 켜져 바깥으로 번지고, 도시 이름과 처음 들어가면 받는 것이 나온다.
 * 누르면 끝 모습으로 건너뛴다. 창문 지도는 assets/title/lights(scripts/building-lights.py)를 쓴다.
 */
const LIGHTS = [0.7, 4.1];
const NAME_AT = 1.5;
const FACTS_AT = 3.1;
const END = 4.6;
const CUES = [[0.7, "deal-door", 0.45], [2.2, "fanfare", 0.75]];
const SEEN_KEY = "buildingStory.cityOpeningSeen";
// 화면이 좁아 그림 양옆이 잘릴 때 가운데에 둘 도심의 가로 위치.
const FOCUS = { cheongju: 0.66, sejong: 0.7, daejeon: 0.7, busan: 0.84, incheon: 0.28, seoul: 0.36 };

/** t초일 때의 모습을 그린다. */
function draw({ dialog, lights, view, letters, line, facts, middle }, t) {
    if (lights) {
        const ratio = Math.min(window.devicePixelRatio || 1, 2, 1920 / dialog.clientWidth);
        const [w, h] = [Math.round(dialog.clientWidth * ratio), Math.round(dialog.clientHeight * ratio)];
        if (view.width !== w || view.height !== h) Object.assign(view, { width: w, height: h });
        lights.draw({
            lights: 1.25 * easeInOut(span(t, ...LIGHTS)) ** 0.8,
            zoom: mix(1.14, 1, easeOut(span(t, 0, END))),
            aspect: w / h, focus: 0, middle, shade: 0.12
        });
        view.style.opacity = easeOut(span(t, 0, 0.7));
    }
    letters.forEach((letter, index) => {
        const show = settle(span(t, NAME_AT + index * 0.22, NAME_AT + index * 0.22 + 1.1));
        letter.style.opacity = show;
        letter.style.transform = `translateY(${(1 - show) * 0.34}em)`;
    });
    line.style.opacity = easeOut(span(t, NAME_AT + 0.9, NAME_AT + 1.5));
    const show = easeOut(span(t, FACTS_AT, FACTS_AT + 0.7));
    facts.style.opacity = show;
    facts.style.transform = `translateY(${(1 - show) * 22}px)`;
}

export async function showCityOpening({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-city-opening]");
    if (!dialog) return;
    const { photo, view, name, line, facts, go } = Object.fromEntries(
        [...dialog.querySelectorAll("[data-opening]")].map((part) => [part.dataset.opening, part]));
    const middle = FOCUS[dialog.dataset.city] ?? 0.5;
    dialog.style.setProperty("--opening-focus", `${middle * 100}%`);
    // 고르기 전에는 닫히지 않는다. Esc의 cancel은 막히지 않을 때가 있어 닫히면 다시 연다.
    dialog.addEventListener("close", () => dialog.showModal());
    const open = () => {
        dialog.showModal();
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
            Promise.all([loadImage(photo.src), loadImage(`/assets/title/lights/city-${dialog.dataset.city}.webp?v=2`)]),
            new Promise((resolve) => window.setTimeout(resolve, 2500))
        ]);
        lights = pictures && createBuildingLights(view, ...pictures);
    } catch {}
    if (!lights) return open();

    const letters = [...name.textContent.trim()].map((letter) => {
        const part = document.createElement("span");
        part.textContent = letter;
        return part;
    });
    name.replaceChildren(...letters);
    view.hidden = false;
    photo.hidden = true;
    const parts = { dialog, lights, view, letters, line, facts, middle };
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
