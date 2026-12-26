import { createBuildingLights, loadImage } from "./deal-lights.js?v=4";
import { easeInOut, easeOut, isSceneEnabled, mix, reducedMotion, settle, span } from "./scene-kit.js?v=1";

/*
 * 창업 이야기 3종 장면 (잠실 지원금 미팅, 여의도 소문, AI 기업 설립 제안).
 *
 * 사옥 창문 지도가 있는 AI 기업 설립 제안은 deal-lights.js로 불빛이 켜지며 열리고,
 * 건물 사진 기반 장면은 천천히 줌아웃하며 대사와 요약표가 차례로 나타난다.
 * 누르면 끝 모습으로 건너뛴다.
 */
const SEEN_KEY = "buildingStory.foundingStorySeen";
const CUES_BY_KIND = {
    PROPOSAL: [[0.55, "deal-door", 0.45], [2.0, "fanfare", 0.72]],
    SEOUL3_GRANT: [[0.4, "deal-door", 0.42], [2.2, "cash-big", 0.62], [3.3, "achieve", 0.5]],
    D90_RUMOR: [[0.45, "deal-paper", 0.52], [1.85, "achieve", 0.48]]
};
const END = 3.8;

function draw({ dialog, lights, photo, view, kicker, title, body, facts, grantTarget, grantFinal }, t) {
    if (lights) {
        const ratio = Math.min(window.devicePixelRatio || 1, 2, 1920 / Math.max(1, dialog.clientWidth));
        const [w, h] = [Math.round(dialog.clientWidth * ratio), Math.round(dialog.clientHeight * ratio)];
        if (w > 0 && h > 0) {
            if (view.width !== w || view.height !== h) Object.assign(view, { width: w, height: h });
            lights.draw({
                lights: 1.3 * easeInOut(span(t, 0.5, 3.4)) ** 0.82,
                zoom: mix(1.1, 1, easeOut(span(t, 0, END))),
                aspect: w / h, focus: 0, middle: 0.5, shade: 0.05
            });
            view.style.opacity = easeOut(span(t, 0, 0.65));
        }
    } else {
        const zoom = mix(1.08, 1, easeOut(span(t, 0, END)));
        photo.style.transform = `scale(${zoom.toFixed(4)})`;
    }

    const kickerShow = easeOut(span(t, 0.35, 1.0));
    kicker.style.opacity = kickerShow;
    kicker.style.transform = `translateY(${(1 - kickerShow) * 10}px)`;

    const titleShow = settle(span(t, 0.75, 1.65));
    title.style.opacity = titleShow;
    title.style.transform = `translateY(${(1 - titleShow) * 18}px)`;

    const bodyShow = easeOut(span(t, 1.25, 2.05));
    body.style.opacity = bodyShow;
    body.style.transform = `translateY(${(1 - bodyShow) * 14}px)`;

    const factsShow = easeOut(span(t, 2.15, 3.05));
    facts.style.opacity = factsShow;
    facts.style.transform = `translateY(${(1 - factsShow) * 20}px)`;

    if (grantTarget) {
        if (t >= 3.25) {
            grantTarget.textContent = grantFinal;
        } else {
            const amount = Math.round(100 * easeOut(span(t, 2.2, 3.25)));
            grantTarget.textContent = `정부 창업 지원금 ${amount}억원`;
        }
    }
}

export async function showFoundingStoryScene({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-founding-story-scene]");
    if (!dialog) return;
    const { photo, view, kicker, title, body, facts, confirm } = Object.fromEntries(
        [...dialog.querySelectorAll("[data-founding]")].map((part) => [part.dataset.founding, part]));
    const cues = CUES_BY_KIND[dialog.dataset.kind] || CUES_BY_KIND.PROPOSAL;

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
    if (seen || !isSceneEnabled() || reducedMotion()) return open();

    let lights = null;
    if (dialog.dataset.lights) {
        try {
            const pictures = await Promise.race([
                Promise.all([loadImage(photo.src), loadImage(dialog.dataset.lights)]),
                new Promise((resolve) => window.setTimeout(resolve, 2500))
            ]);
            lights = pictures && createBuildingLights(view, ...pictures);
        } catch {}
    }
    if (lights) {
        view.hidden = false;
        photo.hidden = true;
    }

    const grantTarget = dialog.dataset.kind === "SEOUL3_GRANT" ? facts.querySelector("dd b") : null;
    const grantFinal = grantTarget ? grantTarget.textContent : "";
    const parts = { dialog, lights, photo, view, kicker, title, body, facts, grantTarget, grantFinal };
    let start = null;
    let cue = 0;
    let done = false;
    const finish = () => {
        if (cue < cues.length) playSfx(...cues.at(-1).slice(1));
        cue = cues.length;
        done = true;
        draw(parts, END);
        confirm.focus({ preventScroll: true });
    };

    draw(parts, 0);
    open();
    dialog.addEventListener("click", (event) => {
        if (done) return;
        event.preventDefault();
        finish();
    }, true);
    window.addEventListener("resize", () => { if (done && dialog.isConnected && lights) draw(parts, END); });

    const frame = (now) => {
        if (done || !dialog.isConnected) return;
        start ??= now;
        const clock = (now - start) / 1000;
        while (cue < cues.length && clock >= cues[cue][0]) playSfx(...cues[cue++].slice(1));
        if (clock >= END) return finish();
        draw(parts, clock);
        window.requestAnimationFrame(frame);
    };
    window.requestAnimationFrame(frame);
}
