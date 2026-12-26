import { createBuildingLights, loadImage } from "./deal-lights.js?v=2";
import { clamp, easeIn, easeInOut, easeOut, inkSeal, isSceneEnabled, mix, reducedMotion, sceneMoney, settle, shake, span } from "./scene-kit.js?v=1";

/*
 * 건물 매매, 대출 완납, 특화사업 개업, 사옥 착공·완공 장면.
 *
 * 구매: 계약서에 인장을 찍고 열쇠를 받으면 건물 창문에 아래층부터 불이 켜진다.
 * 판매: 열쇠를 넘기면 위층부터 불이 꺼지고 산 값과 판 값의 차이가 나온다.
 * 완납: 완납 확인서에 인장을 찍으면 온전히 내 것이 된 건물에 불이 켜진다.
 * 개업: 영업 신고증에 허가 인장이 찍히면 박수와 함께 건물에 불이 켜지고 달라진 수입이 나온다.
 * 착공: 공사 계약서에 인장을 찍으면 망치질 소리와 함께 공사 현장이 드러난다.
 * 완공: 비계와 가림막이 위에서부터 걷히고, 새 사옥에 아래층부터 불이 들어오며 박수와 함께 달라지는 점이 나온다.
 * 모든 움직임은 경과 시간(초) 하나로 정해지므로 건너뛰기는 시간을 끝으로 옮기는 것뿐이다.
 */
const PROPS = "/assets/deal";
const PLANE_TILT = 55;
// 인장 그림은 앞 모서리로 서므로 바닥 중심보다 이만큼 앞에 놓는다.
const STAMP_FOOT = 66;
const TIMELINE = {
    buy: { desk: [2.0, 2.65], focus: [1.95, 2.75], light: 2.45, lit: 3.95, caption: 3.05, settled: 4.2, end: 6.2 },
    sell: { desk: [1.05, 1.6], focus: [1.0, 1.65], light: 1.5, lit: 3.0, caption: 1.75, settled: 3.5, end: 5.8 },
    paid: { desk: [1.6, 2.25], focus: [1.55, 2.4], light: 2.1, lit: 3.6, caption: 2.7, settled: 3.9, end: 6.4 },
    business: { desk: [1.6, 2.25], focus: [1.55, 2.4], light: 2.1, lit: 3.6, caption: 2.7, settled: 4.0, end: 8 },
    build: { desk: [1.6, 2.25], focus: [1.55, 2.4], caption: 2.55, settled: 3.6, end: 6 },
    open: { focus: [0.05, 0.75], built: [1.25, 2.3], light: 2.35, lit: 4.3, caption: 3.75, settled: 4.9, end: 7.8 }
};
const CUES = {
    buy: [[0.08, "paper"], [1.06, "stamp"], [1.68, "keys"], [2.2, "door"], [3.1, "pay"]],
    sell: [[0.42, "keysDown"], [2.72, "result"]],
    paid: [[0.08, "paper"], [1.06, "stamp"], [2.1, "door"], [2.8, "clear"]],
    business: [[0.08, "paper"], [1.06, "stamp"], [2.1, "door"], [2.8, "applause"]],
    build: [[0.08, "paper"], [1.06, "stamp"], [2.0, "hammer"]],
    open: [[0.35, "hammer"], [2.3, "door"], [3.6, "applause"]]
};

const SOUNDS = {
    paper: ["deal-paper", 0.7], stamp: ["stamp-seal", 1], keys: ["deal-keys", 0.9], keysDown: ["deal-keys-down", 0.9],
    door: ["deal-door", 0.6], pay: ["deal-register", 0.55], gain: ["deal-profit", 0.8], loss: ["deal-loss", 0.8],
    clear: ["achieve", 0.55], hammer: ["hq-hammer", 0.6], applause: ["hq-applause", 0.6]
};
const LOAD_LIMIT_MS = 3000;

/** 서버가 넘긴 매매 결과를 장면에 쓸 글과 그림으로 바꾼다. */
export function dealFromData(data) {
    const price = Number(data.price);
    const common = {
        name: data.name,
        paper: { title: "건물 매매 계약서", rows: [["건물", data.name], ["위치", data.city], ["금액", sceneMoney(price)]], note: "위 건물의 소유권을 넘기고 받는다." },
        image: data.image,
        lights: lightsOf(data.image)
    };
    if (data.kind === "BUY") {
        const loan = Number(data.loanAmount);
        return {
            ...common,
            kind: "buy",
            sign: "매수인",
            kicker: `${data.city} · ${data.cityCount}번째 건물`,
            line: "내 건물이 됐습니다",
            figures: [
                { label: "산 값", text: sceneMoney(price) },
                ...(loan > 0 ? [{ label: "그중 대출", text: sceneMoney(loan) }] : []),
                { label: "입주하면 받을 월세", text: sceneMoney(Number(data.monthlyRent)) }
            ]
        };
    }
    const bought = Number(data.purchasePrice);
    const change = price - bought;
    const payout = Number(data.payout);
    return {
        ...common,
        kind: "sell",
        gain: change >= 0,
        sign: "매도인",
        kicker: data.city,
        line: payout > 0 ? `정산을 마치고 ${sceneMoney(payout)}을 받았습니다` : "정산하고 남은 돈이 없습니다",
        figures: [
            { label: "산 값", text: sceneMoney(bought) },
            { label: "판 값", text: sceneMoney(price) },
            change === 0
                ? { label: "차이", text: "0원" }
                : { label: change > 0 ? "산 값보다 더 받음" : "산 값보다 덜 받음", text: `${change > 0 ? "+" : "-"}${sceneMoney(change)}`, tone: change > 0 ? "gain" : "loss" }
        ]
    };
}

const lightsOf = (image) => image.replace("/buildings/", "/buildings/lights/").replace(/\.jpg$/, ".webp");

/** 담보대출을 모두 갚은 건물을 장면에 쓸 글과 그림으로 바꾼다. */
export function payoffFromData(data) {
    const amount = sceneMoney(Number(data.amount));
    return {
        kind: "paid",
        name: data.name,
        image: data.image,
        lights: lightsOf(data.image),
        sign: "은행",
        seal: "완납",
        paper: { title: "대출 완납 확인서", rows: [["건물", data.name], ["위치", data.city], ["금액", amount]], note: "위 건물에 걸린 대출을 모두 갚았음을 확인한다." },
        kicker: `${data.city} · 대출 완납`,
        line: data.debtFree === "true" ? "이제 남은 대출이 하나도 없습니다" : "이제 온전히 내 건물입니다",
        figures: [
            { label: "마지막으로 갚은 돈", text: amount },
            { label: "매달 아끼는 이자", text: sceneMoney(Number(data.interest)), tone: "gain" }
        ]
    };
}

/** 특화사업을 시작한 건물을 장면에 쓸 글과 그림으로 바꾼다. */
export function businessFromData(data) {
    const [before, after, deposit] = [Number(data.before), Number(data.after), Number(data.deposit)];
    const change = after - before;
    return {
        kind: "business",
        name: data.name,
        image: data.image,
        lights: lightsOf(data.image),
        sign: `${data.city}시장`,
        seal: "허가",
        paper: { title: "영업 신고증", rows: [["업종", data.business], ["건물", data.name], ["위치", data.city]], note: "위 건물에서 영업을 시작함을 확인한다." },
        kicker: `${data.city} · ${data.business} 개업`,
        line: data.synergy === "true"
            ? `특화사업 두 곳이 모여 ${data.city} 모든 건물의 수익이 10% 늘었습니다`
            : "공실과 퇴거 없이 매달 수익이 들어옵니다",
        figures: [
            { label: "입주 기준 월 순수익", text: `${sceneMoney(before)} → ${sceneMoney(after)}` },
            { label: change < 0 ? "줄어든 수익" : "늘어난 수익", text: `${change < 0 ? "-" : "+"}${sceneMoney(change)}`, tone: change < 0 ? "loss" : "gain" },
            { label: "전환비", text: sceneMoney(Number(data.cost)) },
            ...(deposit > 0 ? [{ label: "돌려준 보증금", text: sceneMoney(deposit) }] : [])
        ]
    };
}

// 사옥 카드의 줄임말을 장면에서는 풀어 쓴다.
const EFFECT_NAMES = { 클라우드: "클라우드 비용", 플랫폼: "플랫폼 수수료", 계약: "계약 한도", Pro: "프로 요금제 전환" };

/** "클라우드 -4% · 업무효율 +5%"를 항목별 이름과 값으로 나눈다. */
export function effectFigures(effects) {
    return effects.split(" · ").map((effect) => {
        const parts = effect.match(/^(.*?)\s+([+-]?\d[\d.,]*(?:%p|%|bp)?)(?:\s*\(.*\))?$/);
        return parts ? { label: EFFECT_NAMES[parts[1]] || parts[1], text: parts[2] } : { label: "달라지는 점", text: effect };
    });
}

/** 서버가 넘긴 사옥 착공·완공 결과를 장면에 쓸 글과 그림으로 바꾼다. */
export function headquartersFromData(data) {
    const level = Number(data.level);
    const beside = (folder) => data.image.replace("/hq/", `/hq/${folder}/`).replace(/\.png$/, ".webp");
    const common = {
        name: data.name,
        kicker: `${data.company} · ${level > 1 ? `Lv.${level} ` : ""}${data.kind === "OPEN" ? "완공" : "착공"}`,
        lights: beside("lights")
    };
    if (data.kind === "OPEN") {
        return {
            ...common,
            kind: "open",
            line: "공사가 끝나 불이 켜졌습니다",
            image: data.image,
            before: beside("build"),
            figures: effectFigures(data.effects)
        };
    }
    const upfront = sceneMoney(Number(data.upfront));
    return {
        ...common,
        kind: "build",
        line: "공사를 시작했습니다",
        image: beside("build"),
        sign: "발주인",
        paper: { title: "공사 도급 계약서", rows: [["건물", data.name], ["발주", data.company], ["금액", upfront]], note: "위 건물의 공사를 맡기고 맡는다." },
        figures: [
            { label: "낸 착공금", text: upfront },
            { label: "매달 낼 공사비", text: sceneMoney(Number(data.monthly)) },
            { label: "완공까지", text: `${data.months}개월` }
        ]
    };
}

const READERS = { PAID: payoffFromData, BUSINESS: businessFromData, BUILD: headquartersFromData, OPEN: headquartersFromData };

/** 매매, 완납, 개업, 착공, 완공 결과 요소를 읽어 장면을 보여 준다. 설정이 꺼져 있거나 준비가 늦으면 보여 주지 않고 false. */
export async function openBuildingDeal(element, { playSfx }) {
    if (!isSceneEnabled()) return false;
    const deal = (READERS[element.dataset.kind] || dealFromData)(element.dataset);
    const slot = ["buy", "business"].includes(deal.kind)
        ? document.querySelector(`.building-slot[data-building-id="${element.dataset.buildingId}"] .building-image`)
        : null;
    const playSound = (cue) => playSfx(...SOUNDS[cue === "result" ? (deal.gain ? "gain" : "loss") : cue]);
    return playDealScene(deal, { playSound, slot, onOpen: () => { element.hidden = true; }, tooLate: () => getComputedStyle(element).visibility === "hidden" });
}

const markup = (seal) => `
<div class="deal-stage" data-deal-stage>
  <canvas class="deal-view" data-deal-view></canvas>
  <div class="deal-desk" data-deal-desk aria-hidden="true"><div class="deal-plane">
    <div class="deal-wood"></div>
    <div class="deal-shadow is-paper" data-deal-paper-shadow></div>
    <div class="deal-paper" data-deal-paper>
      <b class="deal-paper-title" data-deal-paper-title></b>
      <dl data-deal-paper-rows></dl>
      <p data-deal-paper-note></p>
      <span class="deal-paper-sign" data-deal-text="sign"></span>
      ${inkSeal(seal)}
    </div>
    <div class="deal-shadow is-keys" data-deal-keys-shadow></div>
    <img class="deal-keys" data-deal-keys src="${PROPS}/keys.webp" alt="">
    <div class="deal-shadow is-stamp" data-deal-stamp-shadow></div>
    <img class="deal-stamp" data-deal-stamp src="${PROPS}/stamp.webp" alt="">
  </div></div>
  <div class="deal-caption" data-deal-caption>
    <span class="deal-kicker" data-deal-text="kicker"></span>
    <h2 id="deal-title" data-deal-text="name"></h2>
    <p class="deal-line" data-deal-text="line"></p>
    <dl class="deal-figures" data-deal-figures></dl>
  </div>
  <span class="deal-hint" data-deal-hint>누르면 넘어갑니다</span>
</div>`;

function buildDialog(deal) {
    const dialog = document.createElement("dialog");
    dialog.className = `deal-scene is-${deal.kind}`;
    dialog.tabIndex = -1;
    dialog.dataset.dealScene = "";
    dialog.setAttribute("aria-labelledby", "deal-title");
    dialog.innerHTML = markup(deal.seal || "건물주인");
    dialog.querySelectorAll("[data-deal-text]").forEach((el) => {
        el.textContent = deal[el.dataset.dealText] || "";
    });
    if (deal.paper) {
        dialog.querySelector("[data-deal-paper-title]").textContent = deal.paper.title;
        dialog.querySelector("[data-deal-paper-note]").textContent = deal.paper.note;
        dialog.querySelector("[data-deal-paper-rows]").append(...deal.paper.rows.flatMap(([label, value]) => {
            const [term, detail] = [document.createElement("dt"), document.createElement("dd")];
            term.textContent = label;
            detail.textContent = value;
            return [term, detail];
        }));
    }
    const figures = dialog.querySelector("[data-deal-figures]");
    deal.figures.forEach((figure) => {
        const row = document.createElement("div");
        if (figure.tone) row.className = `is-${figure.tone}`;
        const label = document.createElement("dt");
        const value = document.createElement("dd");
        label.textContent = figure.label;
        value.textContent = figure.text;
        row.append(label, value);
        figures.append(row);
    });
    return dialog;
}

/**
 * deal: { kind: "buy"|"sell"|"paid"|"business"|"build"|"open", image, lights, before, name, paper, sign, seal, kicker, line, figures: [{label, text, tone}] }
 * slot: 장면이 끝날 때 사진이 들어갈 도시 화면의 건물 사진(구매와 개업)
 * tooLate: 준비가 끝났을 때 이미 화면이 드러났으면 true. 뒤늦게 덮지 않는다.
 * at: 견본 확인용. 숫자를 주면 그 시각에 멈춘 화면만 그린다.
 */
export async function playDealScene(deal, { playSound = () => {}, slot = null, onOpen = () => {}, tooLate = () => false, at = null } = {}) {
    const still = reducedMotion();
    const images = await Promise.race([
        Promise.all([deal.image, deal.lights, deal.before || deal.image,
            ...(TIMELINE[deal.kind].desk ? ["desk", "paper", "keys", "stamp"] : []).map((name) => `${PROPS}/${name}.webp`)].map(loadImage)),
        new Promise((resolve) => window.setTimeout(resolve, LOAD_LIMIT_MS))
    ]);
    if (!images || tooLate()) return false;
    const [photo, map, before] = images;
    const dialog = buildDialog(deal);
    const part = (name) => dialog.querySelector(`[data-deal-${name}]`);
    const stage = part("stage");
    const canvas = part("view");
    const lights = createBuildingLights(canvas, photo, map, before);
    if (!lights) return false;

    const parts = {
        desk: part("desk"), paper: part("paper"), paperShadow: part("paper-shadow"), keys: part("keys"),
        keysShadow: part("keys-shadow"), stamp: part("stamp"), stampShadow: part("stamp-shadow"),
        caption: part("caption"), hint: part("hint"), seal: dialog.querySelector(".deal-seal"),
        rows: [...part("figures").children]
    };
    const line = TIMELINE[deal.kind];
    const buying = deal.kind === "buy";
    const selling = deal.kind === "sell";
    const signing = Boolean(line.desk) && !selling;
    let size = { w: 1, h: 1, k: 1 };

    const resize = () => {
        const w = Math.max(1, dialog.clientWidth);
        const h = Math.max(1, dialog.clientHeight);
        const ratio = Math.min(window.devicePixelRatio || 1, 1.5, 1920 / w);
        canvas.width = Math.round(w * ratio);
        canvas.height = Math.round(h * ratio);
        size = { w, h, k: Math.min(w / 540, h / 700) };
        dialog.style.setProperty("--deal-k", size.k);
        dialog.style.setProperty("--deal-plane-w", `${Math.ceil(w / size.k * 1.7)}px`);
    };

    /** 책상 위 물건 하나를 (x, y) 자리, 높이 z에 놓고 그림자를 맞춘다. */
    const lay = (el, shadow, { x, y, z = 0, turn = 0, stand = false, scale = 1, show = 1 }) => {
        el.style.opacity = show;
        el.style.transform = `translate3d(${x}px,${y}px,${z + 1}px) ${stand ? `rotateX(${-PLANE_TILT}deg)` : ""} rotate(${turn}deg) scale(${scale})`;
        shadow.style.opacity = show * clamp(1 - z / 420) * 0.8;
        shadow.style.transform = `translate3d(${x + z * 0.3}px,${y - (stand ? STAMP_FOOT : 0) + z * 0.12}px,.5px) rotate(${stand ? 0 : turn}deg) scale(${1 + z / 500})`;
        shadow.style.filter = `blur(${5 + z / 14}px)`;
    };

    const drawDesk = (t) => {
        const gone = line.desk ? easeInOut(span(t, ...line.desk)) : 1;
        const away = gone >= 1;
        parts.desk.style.visibility = away ? "hidden" : "visible";
        if (away) return;
        const hit = shake(t, 1.06, 9, 62, 11);
        const rise = signing ? 0 : (1 - easeOut(span(t, 0, 0.35))) * 0.5;
        parts.desk.style.transform = `translate(${hit * 0.35}px,${(gone * 0.72 + rise) * size.h + hit}px) scale(${1 + gone * 0.35})`;

        if (signing) {
            const come = settle(span(t, 0.05, 0.72));
            lay(parts.paper, parts.paperShadow, { x: mix(520, 0, come), y: mix(560, 0, come), z: mix(46, 0, come), turn: mix(31, -3, come), scale: 0.5 });
            const hover = easeOut(span(t, 0.56, 0.84));
            const wind = easeInOut(span(t, 0.82, 0.96));
            const slam = easeIn(span(t, 0.95, 1.06));
            const lift = easeIn(span(t, 1.24, 1.62));
            const z = mix(mix(mix(760, 150, hover), 205, wind), 0, slam) + lift * 860;
            lay(parts.stamp, parts.stampShadow, { x: 92 + lift * 130, y: 128 + STAMP_FOOT, z, turn: mix(9, 0, slam) + lift * 10, stand: true, show: t > 0.56 && t < 1.62 ? 1 : 0 });
            const speed = slam > 0 && slam < 1 ? slam * 13 : lift * 6;
            parts.stamp.style.filter = speed > 1 ? `blur(${speed / 5}px)` : "";
            parts.stamp.style.scale = t < 1.06 ? "1 1" : `${1 + shake(t, 1.06, 0.05, 40, 14)} ${1 - shake(t, 1.06, 0.05, 40, 14)}`;
            parts.seal.style.opacity = t >= 1.06 ? 1 : 0;

            const slide = settle(span(t, 1.42, 2.02));
            const fall = span(t, 1.42, 1.68);
            const hop = (from, to, high) => 4 * high * span(t, from, to) * (1 - span(t, from, to));
            lay(parts.keys, parts.keysShadow, { x: mix(560, -138, slide), y: mix(430, 138, slide),
                z: 240 * (1 - fall * fall) + hop(1.68, 1.81, 26) + hop(1.81, 1.88, 7), turn: mix(-150, 14, slide), show: buying && t > 1.42 ? 1 : 0 });
        } else {
            lay(parts.paper, parts.paperShadow, { x: 0, y: 0, turn: -3, scale: 0.5 });
            lay(parts.stamp, parts.stampShadow, { x: 0, y: 0, stand: true, show: 0 });
            const fall = span(t, 0.2, 0.42);
            const push = easeInOut(span(t, 0.62, 1.2));
            lay(parts.keys, parts.keysShadow, { x: mix(-60, 70, push), y: mix(150, -205, push),
                z: 200 * (1 - fall * fall) + 4 * 16 * span(t, 0.42, 0.52) * (1 - span(t, 0.42, 0.52)), turn: mix(8, 34, push), show: t > 0.2 ? 1 : 0 });
        }
    };

    const drawCaption = (t) => {
        const show = easeOut(span(t, line.caption, line.caption + 0.5));
        parts.caption.style.opacity = show;
        parts.caption.style.transform = `translateY(${(1 - show) * 18}px)`;
        parts.rows.forEach((row, i) => {
            const begin = !selling ? line.caption + 0.12 + i * 0.12 : line.caption + 0.1 + i * 0.42;
            const p = easeOut(span(t, begin, begin + 0.4));
            row.style.opacity = p;
            row.style.transform = `translateY(${(1 - p) * 12}px)`;
        });
        parts.hint.style.opacity = span(t, 0.8, 1.2) * 0.72;
    };

    const draw = (t, home = 0) => {
        // 불이 켜지는 시각이 없는 착공 장면은 공사 현장 그림을 있는 그대로 둔다.
        const p = line.light ? span(t, line.light, line.lit) : 1;
        const level = !selling ? 1.25 * mix(p, p * p, 0.4) : 1.25 * (1 - mix(p, easeInOut(p), 0.5));
        const focus = easeInOut(span(t, ...line.focus));
        lights.draw({
            lights: level,
            built: line.built ? easeInOut(span(t, ...line.built)) : 1,
            blur: (1 - focus) * 15 * (size.h / 800),
            zoom: mix(deal.kind === "open" ? 1.05 - 0.05 * easeInOut(span(t, 0.2, line.settled)) : 1 + 0.07 * easeInOut(span(t, 1.6, line.settled)) + shake(t, 1.06, signing ? 0.006 : 0, 50, 12), 1, home),
            aspect: stage.clientWidth / stage.clientHeight,
            focus: 1 - home,
            lift: (size.w < size.h ? 0.1 : 0.03) * (1 - home),
            shade: 0.62 * (1 - home),
            seed: Math.floor(t * 24) % 97
        });
        drawDesk(t);
        drawCaption(t);
    };

    document.body.append(dialog);
    dialog.showModal();
    onOpen();
    if (at !== null) {
        resize();
        draw(at);
        return true;
    }

    let start = performance.now() / 1000;
    let clock = still ? line.settled : 0;
    let cue = still ? CUES[deal.kind].length : 0;
    let closing = null;
    start -= clock;
    window.addEventListener("resize", resize);

    const run = () => new Promise((done, fail) => {
        resize();
        const leave = () => {
            if (closing) return;
            slot?.scrollIntoView({ block: "center", behavior: "instant" });
            if (slot) slot.style.visibility = "hidden";
            closing = { at: performance.now() / 1000, box: slot?.getBoundingClientRect() };
        };
        const next = () => {
            if (clock < line.settled) {
                start -= line.settled - clock;
                if (cue < CUES[deal.kind].length) playSound(CUES[deal.kind].at(-1)[1]);
                cue = CUES[deal.kind].length;
            } else {
                leave();
            }
        };
        dialog.addEventListener("click", next);
        dialog.addEventListener("keydown", (event) => {
            // 장면 뒤에 대기 중인 이벤트 창의 Enter 단축키가 함께 눌리지 않게 한다.
            event.stopPropagation();
            if (event.key !== "Enter" && event.key !== " ") return;
            event.preventDefault();
            next();
        });
        dialog.addEventListener("cancel", (event) => {
            event.preventDefault();
            leave();
        });
        const step = () => {
            const now = performance.now() / 1000;
            clock = now - start;
            while (cue < CUES[deal.kind].length && clock >= CUES[deal.kind][cue][0]) playSound(CUES[deal.kind][cue++][1]);
            if (clock >= line.end) leave();
            if (!closing) {
                stage.style.opacity = easeOut(span(clock - (still ? line.settled : 0), 0, 0.22));
                draw(clock);
                window.requestAnimationFrame(frame);
                return;
            }
            const box = still ? null : closing.box;
            const p = span(now, closing.at, closing.at + (box ? 0.52 : 0.32));
            const home = easeInOut(p);
            if (box) {
                stage.style.left = `${mix(0, box.left, home)}px`;
                stage.style.top = `${mix(0, box.top, home)}px`;
                stage.style.width = `${mix(size.w, box.width, home)}px`;
                stage.style.height = `${mix(size.h, box.height, home)}px`;
                stage.style.borderRadius = `${home * 10}px`;
                dialog.style.setProperty("--deal-back", 1 - home);
            } else {
                dialog.style.opacity = 1 - home;
            }
            draw(Math.max(clock, line.settled), box ? home : 0);
            parts.caption.style.opacity = 1 - span(p, 0, 0.3);
            parts.hint.style.opacity = 0;
            if (p < 1) window.requestAnimationFrame(frame);
            else done();
        };
        const frame = () => {
            try {
                step();
            } catch (error) {
                fail(error);
            }
        };
        window.requestAnimationFrame(frame);
    });

    // 도중에 오류가 나도 창이 남아 게임이 멈춘 채로 있지 않게 반드시 정리한다.
    try {
        await run();
    } finally {
        window.removeEventListener("resize", resize);
        if (slot) slot.style.visibility = "";
        dialog.remove();
        lights.dispose();
    }
    return true;
}
