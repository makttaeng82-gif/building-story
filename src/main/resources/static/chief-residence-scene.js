import { easeOut, isSceneEnabled, mix, reducedMotion, settle, span } from "./scene-kit.js?v=1";

/*
 * 서울 4호 총괄비서 사택 입주 장면.
 *
 * 여의도 대형 오피스복합 사진이 천천히 물러나며 총괄비서가 들어와 사는 까닭과 달라지는 점을 보여 준다.
 * 누르면 끝 모습으로 건너뛴다.
 */
const END = 3.6;
const CUES = [
    [0.35, "deal-door", 0.42],
    [1.35, "deal-keys-down", 0.5],
    [2.4, "achieve", 0.52]
];
const SEEN_KEY = "buildingStory.chiefResidenceSeen";

function draw({ photo, kicker, person, title, lineEls, facts }, t) {
    const zoom = mix(1.08, 1, easeOut(span(t, 0, END)));
    photo.style.transform = `scale(${zoom.toFixed(4)})`;

    const leadShow = easeOut(span(t, 0.25, 0.9));
    kicker.style.opacity = leadShow;
    kicker.style.transform = `translateY(${(1 - leadShow) * 10}px)`;
    person.style.opacity = leadShow;
    person.style.transform = `translateY(${(1 - leadShow) * 14}px)`;

    const titleShow = settle(span(t, 0.75, 1.65));
    title.style.opacity = titleShow;
    title.style.transform = `translateY(${(1 - titleShow) * 18}px)`;

    lineEls.forEach((el, index) => {
        const startAt = 1.2 + index * 0.38;
        const show = easeOut(span(t, startAt, startAt + 0.65));
        el.style.opacity = show;
        el.style.transform = `translateY(${(1 - show) * 12}px)`;
    });

    const factsShow = easeOut(span(t, 2.35, 3.15));
    facts.style.opacity = factsShow;
    facts.style.transform = `translateY(${(1 - factsShow) * 20}px)`;
}

export function showChiefResidenceScene({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-chief-residence-scene]");
    if (!dialog) return;
    const { photo, kicker, person, title, lines, facts, confirm } = Object.fromEntries(
        [...dialog.querySelectorAll("[data-residence]")].map((part) => [part.dataset.residence, part]));
    const lineEls = [...lines.querySelectorAll("p")];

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
    if (seen || !isSceneEnabled() || reducedMotion()) return open();

    const parts = { photo, kicker, person, title, lineEls, facts };
    let start = null;
    let cue = 0;
    let done = false;
    const finish = () => {
        if (cue < CUES.length) playSfx(...CUES.at(-1).slice(1));
        cue = CUES.length;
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
