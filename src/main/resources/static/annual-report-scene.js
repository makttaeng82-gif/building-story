import { loadImage } from "./deal-lights.js?v=2";
import { easeIn, easeInOut, easeOut, inkSeal, isSceneEnabled, mix, reducedMotion, sceneMoney, shake, span } from "./scene-kit.js?v=1";
import { onScreen } from "./rent-day.js?v=3";

/*
 * 연간 결산 마무리.
 *
 * 작년 순자산에서 올해 순자산까지 숫자가 움직이고, 멈추면 등급 도장이 찍힌다. 누르면 찍힌 모습으로 넘어간다.
 */
const COUNT_FROM = 0.35;
const COUNT_TO = 1.45;
const HIT = 2;
const END = 2.75;

// 멈췄을 때의 서버 표기("12억3456만원")와 같은 모양으로 센다.
const countText = (amount) => sceneMoney(amount).replace(/[ ,]/g, "");

/** 0~1만큼 진행됐을 때 보여 줄 연말 순자산과 증감. */
export function countedWorth(netWorth, growth, progress) {
    const gained = Math.round(growth * progress);
    const worth = netWorth - growth + gained;
    return {
        worth: `${worth < 0 ? "-" : ""}${countText(worth)}`,
        growth: `${gained < 0 ? "-" : gained > 0 ? "+" : ""}${countText(gained)}`
    };
}

/** 결산 창이 보이면 연출을 시작한다. 창은 data-annual-pending으로 숫자와 등급을 가린 채 열린다. */
export async function showAnnualReport(backdrop, { playSfx, playFanfare }) {
    const report = backdrop.querySelector(".annual-report-modal");
    const badge = report.querySelector(".annual-grade-badge");
    const grade = badge.querySelector("strong");
    const worth = report.querySelector("[data-annual-worth]");
    const growth = report.querySelector("[data-annual-growth]");
    const finals = [worth.textContent, growth.textContent];
    const letter = grade.textContent.trim();
    const cheer = () => { if (letter !== "C") playFanfare(); };
    grade.setAttribute("aria-label", letter);
    grade.innerHTML = inkSeal(letter, "currentColor");
    const seal = grade.querySelector("svg");
    const finish = () => {
        [worth.textContent, growth.textContent] = finals;
        backdrop.removeAttribute("data-annual-pending");
    };

    if (!isSceneEnabled() || reducedMotion()) {
        finish();
        cheer();
        return;
    }

    const stamp = document.createElement("img");
    stamp.className = "annual-stamp";
    stamp.alt = "";
    try {
        await loadImage("/assets/deal/stamp.webp");
        await onScreen();
    } catch {
        finish();
        cheer();
        return;
    }
    stamp.src = "/assets/deal/stamp.webp";
    badge.append(stamp);

    const [total, gained] = [Number(worth.dataset.annualWorth), Number(growth.dataset.annualGrowth)];
    const label = badge.querySelector("span");
    // 좁은 화면에서는 끝에 붙는 증감률이 다음 줄로 내려간다. 그 자리를 미리 비워 창이 들썩이지 않게 한다.
    growth.style.minHeight = `${growth.offsetHeight}px`;
    let start = null;
    let struck = false;
    const strike = () => {
        if (struck) return;
        struck = true;
        playSfx("stamp-seal", 1);
        window.setTimeout(cheer, 140);
    };
    const skip = () => { if (start !== null) start = Math.min(start, performance.now() - HIT * 1000); };
    backdrop.addEventListener("click", skip);

    const draw = (t) => {
        const counted = countedWorth(total, gained, easeInOut(span(t, COUNT_FROM, COUNT_TO)));
        [worth.textContent, growth.textContent] = t < COUNT_TO ? [counted.worth, counted.growth] : finals;

        const come = easeOut(span(t, COUNT_TO, 1.74));
        const slam = easeIn(span(t, 1.8, HIT));
        const lift = easeIn(span(t, HIT + 0.16, HIT + 0.5));
        const height = mix(mix(1, 0.42, come), 0, slam) + lift;
        const press = shake(t, HIT, 0.05, 40, 14);
        stamp.style.opacity = t < COUNT_TO ? 0 : Math.min(come * 3, 1) * (1 - span(t, HIT + 0.34, HIT + 0.5));
        stamp.style.transform = `translate(${height * 70}px,${height * -150}px) rotate(${height * 13}deg) scale(${1 + height * 0.35 + press},${1 + height * 0.35 - press})`;
        stamp.style.filter = `drop-shadow(${height * -26}px ${4 + height * 60}px ${3 + height * 22}px rgb(0 0 0 / ${0.6 - height * 0.35}))${slam > 0 && slam < 1 ? ` blur(${slam * 2}px)` : ""}`;

        seal.style.opacity = t >= HIT ? 1 : 0;
        label.style.opacity = easeOut(span(t, HIT + 0.2, HIT + 0.5));
        report.style.transform = `translateY(${shake(t, HIT, 5, 58, 12)}px)`;
    };
    try {
        await new Promise((done, fail) => {
            const frame = (now) => {
                try {
                    start ??= now;
                    const t = (now - start) / 1000;
                    draw(t);
                    backdrop.removeAttribute("data-annual-pending");
                    if (t >= HIT) strike();
                    if (t >= END || !backdrop.isConnected) done();
                    else window.requestAnimationFrame(frame);
                } catch (error) {
                    fail(error);
                }
            };
            window.requestAnimationFrame(frame);
        });
    } finally {
        backdrop.removeEventListener("click", skip);
        stamp.remove();
        finish();
        for (const element of [seal, label, growth, report]) element.removeAttribute("style");
    }
}
