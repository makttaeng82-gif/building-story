import { loadImage } from "./deal-lights.js?v=2";
import { easeInOut, easeOut, isSceneEnabled, mix, reducedMotion, span } from "./scene-kit.js?v=1";

/*
 * 첫 제품 출시 장면.
 *
 * 발표회를 골랐으면 불 꺼진 발표회장의 스크린이 켜지고, 아니면 밤의 사무실에서 창업팀 여섯 명이 화면을 지켜본다.
 * 이용자 수가 올라간 뒤 개발하면서 고른 내용이 하나씩 나온다. 누르면 끝 모습으로 건너뛴다.
 */
const HIT = 0.9;
const COUNT = [1.3, 2.7];
const STEPS_AT = 2.2;
const FLASHES = [[1.15, 17, 90], [1.42, 72, 94], [1.6, 41, 92], [2.05, 88, 89], [2.4, 30, 95]];

/** t초일 때의 모습을 그린다. */
export function drawLaunch({ dark, screen, flash, users, steps }, t, { target, stage }) {
    const lit = span(t, HIT, HIT + 0.5);
    const flicker = t < HIT + 0.24 && t > HIT + 0.1 ? 0.45 : 1;
    dark.style.opacity = mix(0.72, 0.06, easeInOut(lit));
    screen.style.opacity = easeOut(span(t, HIT, HIT + 0.3)) * flicker;
    users.textContent = Math.round(target * easeOut(span(t, ...COUNT))).toLocaleString("ko-KR");
    const shot = stage ? FLASHES.find(([at]) => t >= at && t < at + 0.16) : null;
    flash.style.opacity = shot ? 1 - span(t, shot[0], shot[0] + 0.16) : 0;
    if (shot) {
        flash.style.left = `${shot[1]}%`;
        flash.style.top = `${shot[2]}%`;
    }
    steps.forEach((step, index) => {
        step.style.opacity = easeOut(span(t, STEPS_AT + index * 0.3, STEPS_AT + index * 0.3 + 0.35));
    });
}

/** 날짜가 바뀌어 화면이 새로 고쳐져도 고르던 항목이 풀리지 않게 한다. */
export function keepFirstProductChoice() {
    const KEY = "buildingStory.firstProductChoice";
    const radios = [...document.querySelectorAll(".fp-form input[type='radio']")];
    try {
        const saved = window.sessionStorage.getItem(KEY);
        const found = radios.find((radio) => radio.value === saved && !radio.disabled);
        if (found) found.checked = true;
        radios.forEach((radio) => radio.addEventListener("change", () => window.sessionStorage.setItem(KEY, radio.value)));
        radios[0]?.form.addEventListener("submit", () => window.sessionStorage.removeItem(KEY));
    } catch {}
}

export async function setupLaunchScene({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-company-launch-scene]");
    if (!dialog) return;
    const find = (name) => dialog.querySelector(`[data-launch-${name}]`);
    const parts = {
        dark: find("dark"), screen: find("screen"), flash: find("flash"), users: find("users"),
        steps: [...dialog.querySelectorAll("[data-launch-step]")]
    };
    const options = { target: Number(dialog.dataset.users), stage: dialog.classList.contains("is-stage") };
    const name = dialog.querySelector("h2");
    name.style.setProperty("--launch-fit", Math.min(1, 9 / name.textContent.trim().length));
    const end = STEPS_AT + parts.steps.length * 0.3 + 0.4;
    const animated = isSceneEnabled() && !reducedMotion();
    const cues = options.stage
        ? [[HIT, "deal-door", 0.5], [1.2, "hq-applause", 0.9], [COUNT[1], "fanfare", 0.7]]
        : [[HIT, "deal-keys-down", 0.6], [COUNT[1], "fanfare", 0.7]];

    let skip = !animated;
    find("close").addEventListener("click", () => dialog.close());
    find("picture").addEventListener("click", () => { skip = true; });
    dialog.addEventListener("close", () => {
        dialog.remove();
        syncGamePauseState();
    });

    drawLaunch(parts, animated ? 0 : end, options);
    if (animated) {
        const image = dialog.querySelector("img").getAttribute("src");
        await Promise.race([loadImage(image).catch(() => {}), new Promise((resolve) => window.setTimeout(resolve, 2500))]);
    }
    dialog.showModal();
    syncGamePauseState();
    find("close").focus({ preventScroll: true });
    if (!animated) return;
    let start = null;
    let cue = 0;
    const frame = (now) => {
        if (!dialog.isConnected) return;
        start ??= now;
        const clock = skip ? end : (now - start) / 1000;
        if (skip && cue < cues.length) {
            playSfx(...cues.at(-1).slice(1));
            cue = cues.length;
        }
        while (cue < cues.length && clock >= cues[cue][0]) playSfx(...cues[cue++].slice(1));
        drawLaunch(parts, clock, options);
        if (clock < end) window.requestAnimationFrame(frame);
    };
    window.requestAnimationFrame(frame);
}
