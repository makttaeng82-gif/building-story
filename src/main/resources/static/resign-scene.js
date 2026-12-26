import { easeOut, isSceneEnabled, mix, reducedMotion, sceneMoney, settle, span } from "./scene-kit.js?v=1";

/*
 * 퇴사 고민(CONFIRM)과 사직서 제출·퇴직금 수령(PAYOUT) 장면.
 *
 * 1024x1024 정사각 그림을 잘림 없이 액자로 보여 주며,
 * 제출 단계에서는 퇴직금이 0원에서 실제 지급액까지 올라간 뒤 수령 버튼이 나타난다.
 * 연출 도중 클릭하면 끝 모습으로 건너뛰되, 버튼 제출이나 퇴사 확정은 절대 일어나지 않는다.
 */
const SEEN_KEY = "buildingStory.resignSceneSeen";

function drawConfirm({ frame, kicker, title, body, severanceBox, changes, actions }, t) {
    const frameShow = easeOut(span(t, 0, 0.85));
    frame.style.opacity = frameShow;
    frame.style.transform = `scale(${mix(0.97, 1, frameShow).toFixed(4)})`;

    const kickerShow = easeOut(span(t, 0.25, 0.8));
    kicker.style.opacity = kickerShow;
    kicker.style.transform = `translateY(${(1 - kickerShow) * 8}px)`;

    const titleShow = settle(span(t, 0.45, 1.2));
    title.style.opacity = titleShow;
    title.style.transform = `translateY(${(1 - titleShow) * 14}px)`;

    const bodyShow = easeOut(span(t, 0.8, 1.45));
    body.style.opacity = bodyShow;
    body.style.transform = `translateY(${(1 - bodyShow) * 12}px)`;

    const infoShow = easeOut(span(t, 1.15, 1.85));
    severanceBox.style.opacity = infoShow;
    severanceBox.style.transform = `translateY(${(1 - infoShow) * 12}px)`;
    changes.style.opacity = infoShow;
    changes.style.transform = `translateY(${(1 - infoShow) * 12}px)`;

    const actionShow = easeOut(span(t, 1.55, 2.2));
    actions.style.opacity = actionShow;
    actions.style.transform = `translateY(${(1 - actionShow) * 10}px)`;
}

function drawPayout({ frame, kicker, title, body, severanceBox, changes, actions, amount, severance, amountFinal }, t) {
    const frameShow = settle(span(t, 0, 0.95));
    frame.style.opacity = frameShow;
    frame.style.transform = `scale(${mix(0.95, 1, frameShow).toFixed(4)})`;

    const kickerShow = easeOut(span(t, 0.35, 0.9));
    kicker.style.opacity = kickerShow;
    kicker.style.transform = `translateY(${(1 - kickerShow) * 8}px)`;

    const titleShow = settle(span(t, 0.65, 1.4));
    title.style.opacity = titleShow;
    title.style.transform = `translateY(${(1 - titleShow) * 16}px)`;

    const bodyShow = easeOut(span(t, 1.1, 1.75));
    body.style.opacity = bodyShow;
    body.style.transform = `translateY(${(1 - bodyShow) * 12}px)`;

    const boxShow = easeOut(span(t, 1.6, 2.25));
    severanceBox.style.opacity = boxShow;
    severanceBox.style.transform = `translateY(${(1 - boxShow) * 14}px)`;

    if (amount) {
        if (t >= 2.9) {
            amount.textContent = amountFinal;
        } else {
            const current = Math.round(severance * easeOut(span(t, 1.85, 2.9)));
            amount.textContent = sceneMoney(current);
        }
    }

    const tailShow = easeOut(span(t, 2.55, 3.25));
    changes.style.opacity = tailShow;
    changes.style.transform = `translateY(${(1 - tailShow) * 10}px)`;
    actions.style.opacity = tailShow;
    actions.style.transform = `translateY(${(1 - tailShow) * 10}px)`;
}

export function showResignScene({ playSfx, syncGamePauseState }) {
    const dialog = document.querySelector("[data-resign-scene]");
    if (!dialog) return;

    const parts = Object.fromEntries(
        [...dialog.querySelectorAll("[data-resign]")].map((part) => [part.dataset.resign, part])
    );
    const stage = dialog.dataset.stage === "PAYOUT" ? "PAYOUT" : "CONFIRM";
    const severance = Math.max(0, Number.parseInt(dialog.dataset.severance || "0", 10) || 0);
    const amountFinal = parts.amount ? parts.amount.textContent : "";
    const draw = stage === "PAYOUT" ? drawPayout : drawConfirm;
    const endTime = stage === "PAYOUT" ? 3.35 : 2.25;
    const cues = stage === "PAYOUT"
        ? [
            [0.3, "deal-paper", 0.55],
            [1.1, "stamp-seal", 0.58],
            [1.85, severance >= 100_000_000 ? "cash-big" : "cash-mid", 0.6],
            [2.95, "achieve", 0.52]
        ]
        : [[0.3, "deal-paper", 0.48]];

    // 고민 단계에서는 안전한 "직장 계속 다니기" 버튼에 초점을 둔다.
    const safeFocusTarget = stage === "CONFIRM" ? (parts.cancel || parts.primary) : parts.primary;

    // 실수로 퇴사하거나 창이 닫히지 않도록 Esc 및 backdrop 닫기를 막는다.
    dialog.addEventListener("cancel", (event) => event.preventDefault());
    dialog.addEventListener("close", () => {
        if (!dialog.isConnected) return;
        dialog.showModal();
        safeFocusTarget?.focus({ preventScroll: true });
    });

    const open = () => {
        if (!dialog.open) dialog.showModal();
        syncGamePauseState();
        safeFocusTarget?.focus({ preventScroll: true });
    };

    let seen = false;
    try {
        seen = window.sessionStorage.getItem(SEEN_KEY) === dialog.dataset.event;
        window.sessionStorage.setItem(SEEN_KEY, dialog.dataset.event);
    } catch {}
    if (seen || !isSceneEnabled() || reducedMotion()) {
        return open();
    }

    const drawState = { ...parts, severance, amountFinal };
    let start = null;
    let cue = 0;
    let done = false;
    let doneAt = 0;

    const finish = () => {
        if (done) return;
        if (cue < cues.length) playSfx(...cues.at(-1).slice(1));
        cue = cues.length;
        done = true;
        doneAt = performance.now();
        draw(drawState, endTime);
        safeFocusTarget?.focus({ preventScroll: true });
    };

    draw(drawState, 0);
    open();

    // 연출 중 클릭이나 Enter/Space는 건너뛰기만 하며, 버튼 제출은 절대 발생시키지 않는다.
    // 두 번 연달아 눌러 건너뛴 두 번째 클릭이 방금 나타난 퇴사 버튼에 닿지 않게 잠깐 더 막는다.
    dialog.addEventListener("click", (event) => {
        if (done && performance.now() - doneAt > 400) return;
        event.preventDefault();
        event.stopPropagation();
        finish();
    }, true);
    dialog.addEventListener("keydown", (event) => {
        if (done) return;
        if (event.key === "Enter" || event.key === " ") {
            event.preventDefault();
            event.stopPropagation();
            finish();
        }
    }, true);

    const frame = (now) => {
        if (done || !dialog.isConnected) return;
        start ??= now;
        const clock = (now - start) / 1000;
        while (cue < cues.length && clock >= cues[cue][0]) {
            playSfx(...cues[cue++].slice(1));
        }
        if (clock >= endTime) return finish();
        draw(drawState, clock);
        window.requestAnimationFrame(frame);
    };
    window.requestAnimationFrame(frame);
}
