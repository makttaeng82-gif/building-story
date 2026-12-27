import { loadImage } from "./deal-lights.js?v=2";
import { clamp, easeIn, easeInOut, easeOut, inkSeal, isSceneEnabled, mix, reducedMotion, sceneMoney, settle, shake, span } from "./scene-kit.js?v=1";

/*
 * 기업 결재서.
 *
 * 결재한 내용이 적힌 서류가 화면 위에 놓이고, 결재란에 인장이 찍힌 뒤 치워진다.
 * 누르는 것을 막지 않으며, 화면을 누르면 바로 치운다.
 *
 * 고객사 계약은 같은 종이를 계약서로 쓴다. 합의한 조건이 한 줄씩 적히고 고객이 서명한 다음 인장을 찍는다.
 */
const TILT = 34;
const HIT = 0.86;
const LEAVE_TAKES = 0.34;
// 계약서에서 조건을 적고 서명하는 시간. 인장은 그만큼 늦게 찍힌다.
const DEAL_TAKES = 2.3;
const DEAL_LINE_EVERY = 0.42;
const FULL_END = 3.3;
const QUICK_END = 2.0;
const QUICK_RATE = 1.6;
const QUICK_WITHIN_MS = 9000;
const LAST_KEY = "buildingStory.lastDecisionAt";
const RED = "#b3211b";
const DARK = "#2c3a55";

const VERDICTS = [
    [/(?:시험|일반|중견|대형|전략)계약 체결 ·/, "계약"],
    [/압도적 가결/, "가결"],
    [/부결/, "부결", "warn"],
    [/가결/, "가결"],
    [/투자 유치 완료|(?:자사주|블록딜) [\d,]+주/, "체결"],
    [/처리 완료|결재 완료|면담 완료|채용 승인|전략 노선 확정|개시!|완료 ·/, "승인"]
];

/** 처리 결과 문구를 결재서에 적을 내용으로 바꾼다. 결재할 일이 아니면 null. */
export function decisionFromNotice(notice) {
    // 운영 재개는 전용 사옥 재가동 무대가 재생되므로 결재서를 겹쳐 띄우지 않는다.
    if (typeof notice === "string" && notice.includes("기업 운영 재개")) return null;
    const found = VERDICTS.find(([pattern]) => pattern.test(notice));
    if (!found) return null;
    const [subject, ...rest] = notice.replace(/\d[\d,]{3,}원/g, (won) => sceneMoney(Number(won.replace(/[,원]/g, ""))))
        .split(/!\s+|\s+·\s+|\s+(?=\([^()]*\)?(?:\s·|$))/)
        .map((part) => part.replace(/^\(|!$/g, "")).map((part) => (part.includes("(") ? part : part.replace(/\)$/, "")).trim()).filter(Boolean);
    return {
        seal: found[1],
        tone: found[2] || "good",
        contract: found[1] === "계약",
        subject: subject.replace(/^\[(.*?)\]\s*/, "$1 ").replace(/계약 체결$/, "계약"),
        lines: rest.slice(0, 6).map((text) => ({
            text,
            // 퇴사위험이나 기술부채는 줄어드는 것이 좋은 일이다.
            tone: /\+\d/.test(text) !== /퇴사위험|기술부채/.test(text) && /[+-]\d/.test(text) ? "up" : /[+-]\d/.test(text) ? "down" : ""
        }))
    };
}

const MARKUP = `
<div class="decision-plane">
  <div class="deal-shadow decision-paper-shadow" data-decision="paperShadow"></div>
  <div class="decision-paper" data-decision="paper">
    <b class="decision-title">결재서</b>
    <div class="decision-box"><i>담당</i><i>대표</i><span><svg viewBox="0 0 122 100"><path d="M14 58c12-24 24-38 30-34s-10 42-6 46 20-40 28-38-6 30 0 32 14-22 21-20-3 20 4 20 11-8 19-16M20 80c28-8 58-12 86-11"/></svg></span><span></span></div>
    <p class="decision-subject"></p>
    <ul></ul>
  </div>
  <div class="deal-shadow is-stamp" data-decision="stampShadow"></div>
  <img class="deal-stamp" data-decision="stamp" src="/assets/deal/stamp.webp" alt="">
</div>`;

export function buildDecision(decision) {
    const root = document.createElement("div");
    root.className = `decision-scene is-${decision.tone}`;
    root.setAttribute("aria-hidden", "true");
    root.innerHTML = MARKUP;
    if (decision.contract) {
        root.querySelector(".decision-title").textContent = "계약서";
        root.querySelector(".decision-box i").textContent = "고객";
    }
    const paper = root.querySelector(".decision-paper");
    paper.insertAdjacentHTML("beforeend", inkSeal(decision.seal, decision.tone === "warn" ? DARK : RED));
    paper.querySelector(".decision-subject").textContent = decision.subject;
    decision.lines.forEach((line) => {
        const row = document.createElement("li");
        row.textContent = line.text;
        if (line.tone) row.className = `is-${line.tone}`;
        paper.querySelector("ul").append(row);
    });
    const parts = Object.fromEntries([...root.querySelectorAll("[data-decision]")].map((part) => [part.dataset.decision, part]));
    return {
        root, seal: paper.querySelector(".deal-seal"), delay: decision.contract ? DEAL_TAKES : 0,
        lines: [...paper.querySelectorAll("li")], sign: paper.querySelector(".decision-box svg"), ...parts
    };
}

/** t초일 때의 모습을 그린다. leave는 0(놓여 있음)~1(치워짐). */
export function drawDecision({ root, paper, paperShadow, stamp, stampShadow, seal, delay, lines, sign }, real, leave) {
    // 종이가 놓인 뒤 delay초 동안은 조건과 서명만 채워진다. 인장의 시간은 그동안 멈춰 있어 아직 보이지 않는다.
    const t = real < 0.42 ? real : Math.max(0.42, real - delay);
    const pen = (line, from, takes) => { line.style.clipPath = `inset(-20% ${100 - 100 * span(real, from, from + takes)}% -20% 0)`; };
    if (delay) {
        lines.forEach((line, index) => pen(line, 0.62 + index * DEAL_LINE_EVERY, 0.34));
        pen(sign, 0.72 + lines.length * DEAL_LINE_EVERY, 0.45);
    }
    const k = Math.min(root.clientWidth / 430, root.clientHeight / 640, 1.25);
    root.style.setProperty("--deal-k", k);
    root.style.setProperty("--decision-dim", easeOut(span(t, 0, 0.3)) * (1 - leave));

    const come = settle(span(real, 0.02, 0.56));
    const hit = shake(t, HIT, 7, 58, 12);
    const x = mix(430, 0, come) - easeIn(leave) * 120;
    const y = mix(620, 0, come) - easeIn(leave) * 1050;
    const turn = mix(24, -2.4, come) - leave * 9;
    paper.style.transform = `translate3d(${x}px,${y + hit}px,1px) rotate(${turn}deg) scale(.5)`;
    paperShadow.style.transform = `translate3d(${x + 5}px,${y + hit + 9}px,.5px) rotate(${turn}deg)`;
    paperShadow.style.opacity = 0.55 * come;

    const hover = easeOut(span(t, 0.42, 0.66));
    const wind = easeInOut(span(t, 0.64, 0.77));
    const slam = easeIn(span(t, 0.76, HIT));
    const lift = easeIn(span(t, HIT + 0.17, HIT + 0.52));
    const z = mix(mix(mix(720, 140, hover), 190, wind), 0, slam) + lift * 820;
    const shown = t > 0.42 && t < HIT + 0.52 ? 1 : 0;
    const press = shake(t, HIT, 0.05, 40, 14);
    const speed = slam > 0 && slam < 1 ? slam * 13 : lift * 6;
    stamp.style.opacity = shown;
    stamp.style.transform = `translate3d(${104 + lift * 110}px,${-78 + hit}px,${z + 2}px) rotateX(${-TILT}deg) rotate(${mix(9, 0, slam) + lift * 10}deg) scale(${1 + press},${1 - press})`;
    stamp.style.filter = speed > 1 ? `blur(${speed / 5}px)` : "";
    stampShadow.style.opacity = shown * clamp(1 - z / 420) * 0.8;
    stampShadow.style.transform = `translate3d(${104 + z * 0.3}px,${-128 + z * 0.12}px,1.5px) scale(${1 + z / 500})`;
    stampShadow.style.filter = `blur(${5 + z / 14}px)`;
    seal.style.opacity = t >= HIT ? 1 : 0;
}

/** 처리 결과 문구에 맞는 결재서를 보여 준다. 다른 창이 떠 있으면(isBlocked) 인장 소리만 낸다. */
export function showDecision(notice, { playSfx, isBlocked }) {
    const decision = decisionFromNotice(notice);
    if (!decision) return;
    const hitAt = HIT + (decision.contract ? DEAL_TAKES : 0);
    const sounds = [[hitAt, "stamp-seal", 0.9]];
    if (decision.contract) sounds.unshift([0.08, "deal-paper", 0.7]);
    if (decision.contract) sounds.push([hitAt + 0.35, "deal-register", 0.5]);
    if (decision.tone === "warn") sounds.push([HIT + 0.35, "deal-loss", 0.45]);
    if (!isSceneEnabled() || isBlocked()) {
        playSfx("stamp-seal", 0.9);
        return;
    }

    let quick = false;
    try {
        quick = Date.now() - Number(window.sessionStorage.getItem(LAST_KEY) || 0) < QUICK_WITHIN_MS;
        window.sessionStorage.setItem(LAST_KEY, String(Date.now()));
    } catch {}
    const rate = quick ? QUICK_RATE : 1;
    const parts = buildDecision(decision);
    const still = reducedMotion();
    let leaveAt = (quick ? QUICK_END : FULL_END) + parts.delay / rate;
    let start = null;
    const clear = () => {
        // 계약서를 적는 중이면 바로 인장으로 넘어간다.
        const now = performance.now();
        if (start !== null && (now - start) / 1000 * rate < parts.delay) start = now - parts.delay / rate * 1000;
        // 인장이 찍히기 전에 누르면 찍힌 모습까지는 보여 준다.
        leaveAt = Math.min(leaveAt, Math.max((performance.now() - (start ?? performance.now())) / 1000, hitAt / rate + 0.25));
    };
    const frame = (now) => {
        start ??= now;
        const real = (now - start) / 1000;
        const t = still ? hitAt + 1 : real * rate;
        try {
            while (sounds.length && (still ? hitAt + real : t) >= sounds[0][0]) playSfx(...sounds.shift().slice(1));
            const leave = span(real, leaveAt, leaveAt + (still ? 0.01 : LEAVE_TAKES));
            if (leave < 1) {
                drawDecision(parts, t, leave);
                window.requestAnimationFrame(frame);
                return;
            }
        } catch {}
        // 남아 있으면 날짜가 넘어가지 않으므로, 도중에 오류가 나도 반드시 치운다.
        document.removeEventListener("pointerdown", clear, true);
        parts.root.remove();
    };
    Promise.all(["paper", "stamp"].map((name) => loadImage(`/assets/deal/${name}.webp`))).then(() => {
        document.body.append(parts.root);
        document.addEventListener("pointerdown", clear, true);
        window.requestAnimationFrame(frame);
    }).catch(() => {});
}
