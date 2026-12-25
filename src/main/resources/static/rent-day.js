import { cashText, pendingCashChange } from "./city-atmosphere.js?v=16";
import { clamp, easeIn, easeInOut, easeOut, mix, reducedMotion, sceneMoney, span } from "./scene-kit.js?v=1";

/*
 * 월세 받는 날. 매달 1일, 입주한 건물마다 실제로 받은 월세가 차례로 떠올라 빛으로 흩어지고
 * 상단 현금으로 모이며 숫자가 올라간다. 다른 도시의 월세는 그 도시 탭에서 빛만 날아온다.
 * 시간을 멈추지 않고 조작도 막지 않는다.
 */
const STORAGE_KEY = "buildingStory.rentDay";
const START = 0.2;
const SPREAD = 0.6;
const LEAVE = 0.62;
const FLIGHT = 0.52;
const MOTES = 9;
const TRAIL = 0.16;

const inView = (box) => box.width > 0 && box.bottom > 0 && box.top < window.innerHeight;

function glowSprite(core, edge) {
    const sprite = document.createElement("canvas");
    sprite.width = sprite.height = 64;
    const ctx = sprite.getContext("2d");
    const fill = ctx.createRadialGradient(32, 32, 0, 32, 32, 32);
    fill.addColorStop(0, core);
    fill.addColorStop(0.18, core);
    fill.addColorStop(0.45, `${edge}66`);
    fill.addColorStop(1, `${edge}00`);
    ctx.fillStyle = fill;
    ctx.fillRect(0, 0, 64, 64);
    return sprite;
}

/** 뒤에서 준비 중인 화면(/play)이면 앞으로 나온 뒤의 첫 순간까지 기다린다. */
export function onScreen() {
    return new Promise((resolve) => {
        const check = () => (window.frameElement?.classList.contains("is-back") ? window.requestAnimationFrame(check) : resolve());
        window.requestAnimationFrame(check);
    });
}

/** 연출이 끝나면 풀린다. 현금 숫자를 끝까지 올렸으면 true. */
export async function showRentDay() {
    const homes = [...document.querySelectorAll("[data-rent-paid]")];
    const cities = [...document.querySelectorAll("[data-rent-city]")];
    if (!homes.length && !cities.length) return false;
    const today = `${document.body.dataset.achievementPlayer}.${document.body.dataset.elapsedDays}`;
    let seen = null;
    try {
        seen = window.sessionStorage.getItem(STORAGE_KEY);
        window.sessionStorage.setItem(STORAGE_KEY, today);
    } catch {}
    const cash = pendingCashChange();
    if (!cash || seen === today || reducedMotion() || document.hidden) return false;

    const finalText = cash.el.textContent;
    cash.el.textContent = cashText(cash.previous);
    try {
        await onScreen();
        return await play(cash, homes, cities, finalText);
    } finally {
        // 그사이 다음 날이 되어 현금이 또 바뀌었으면 새 값을 덮지 않는다
        if (Number(cash.el.dataset.cashRaw) === cash.current) cash.el.textContent = finalText;
    }
}

async function play(cash, homes, cities, finalText) {
    const goal = cash.el.getBoundingClientRect();
    // 화면을 내려 현금 칸이 보이지 않아도 빛은 그쪽으로 날아간다
    if (!goal.width) return false;
    const sources = [
        ...homes.map((slot) => ({ box: slot.querySelector(".slot-photo").getBoundingClientRect(), text: `+${sceneMoney(Number(slot.dataset.rentPaid))}` })),
        ...cities.map((tab) => ({ box: tab.getBoundingClientRect(), text: "" }))
    ].filter(({ box }) => inView(box));
    if (!sources.length) return false;

    const rising = cash.current > cash.previous;
    const canvas = document.createElement("canvas");
    canvas.className = "rent-day-canvas";
    canvas.setAttribute("aria-hidden", "true");
    const ctx = canvas.getContext("2d");
    const ratio = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.round(window.innerWidth * ratio);
    canvas.height = Math.round(window.innerHeight * ratio);
    document.body.append(canvas);

    const dark = document.documentElement.dataset.cityTheme === "dark";
    const light = dark ? glowSprite("#fff3cf", "#f0b44c") : glowSprite("#c98716", "#b87410");
    const warm = glowSprite("#ffe2a0", "#ffb84d");
    const step = Math.min(0.1, SPREAD / sources.length);
    const target = { x: goal.left + goal.width * 0.5, y: goal.top + goal.height * 0.5 };
    sources.forEach((source, index) => {
        const { box, text } = source;
        source.at = START + index * step;
        source.size = clamp(box.width * 0.085, 15, 24);
        source.x = box.left + box.width / 2;
        source.y = box.top + box.height * (text ? 0.54 : 0.5);
        source.motes = Array.from({ length: text ? MOTES : 4 }, () => {
            const spread = text ? box.width * 0.24 : box.width * 0.3;
            return {
                x: source.x + (Math.random() * 2 - 1) * spread,
                y: source.y + (Math.random() * 2 - 1) * 8,
                bend: 0.12 + (Math.random() - 0.5) * 0.18,
                late: Math.random() * 0.16,
                size: mix(9, 19, Math.random() ** 2)
            };
        });
    });
    const arrive = (source) => source.at + (source.text ? LEAVE : 0) + FLIGHT;
    const first = Math.min(...sources.map(arrive));
    const last = Math.max(...sources.map(arrive)) + 0.16;

    const drawAmount = (source, t) => {
        const { box } = source;
        const born = easeOut(span(t, 0, 0.3));
        const gone = easeIn(span(t, LEAVE - 0.04, LEAVE + 0.16));
        if (born <= 0 || gone >= 1) return;
        // 건물 안에서 새어 나온 따뜻한 빛이 사진 아래쪽을 물들인다
        ctx.save();
        ctx.beginPath();
        ctx.roundRect(box.left, box.top, box.width, box.height, 10);
        ctx.clip();
        ctx.globalCompositeOperation = "lighter";
        ctx.globalAlpha = 0.5 * born * (1 - gone);
        ctx.drawImage(warm, box.left - box.width * 0.1, box.top + box.height * 0.25, box.width * 1.2, box.height * 1.1);
        ctx.restore();
        ctx.save();
        ctx.globalAlpha = born * (1 - gone);
        ctx.font = `700 ${source.size}px ${getComputedStyle(document.body).fontFamily}`;
        ctx.textAlign = "center";
        ctx.textBaseline = "middle";
        ctx.shadowColor = "rgba(8, 10, 20, .85)";
        ctx.shadowBlur = 10 * ratio;
        ctx.fillStyle = "#ffe7ad";
        const y = source.y + box.height * 0.26 * (1 - born) - 8 * gone;
        ctx.fillText(source.text, source.x, y);
        ctx.shadowBlur = 3 * ratio;
        ctx.fillText(source.text, source.x, y);
        ctx.restore();
    };

    const place = (mote, p) => {
        const k = easeInOut(p) * 0.6 + easeIn(p) * 0.4;
        const [dx, dy] = [target.x - mote.x, target.y - mote.y];
        const [cx, cy] = [mote.x + dx * 0.35 - dy * mote.bend, mote.y + dy * 0.35 + dx * mote.bend];
        return [(1 - k) ** 2 * mote.x + 2 * k * (1 - k) * cx + k * k * target.x, (1 - k) ** 2 * mote.y + 2 * k * (1 - k) * cy + k * k * target.y];
    };
    const drawMotes = (source, t) => {
        ctx.globalCompositeOperation = dark ? "lighter" : "source-over";
        source.motes.forEach((mote) => {
            const p = span(t, mote.late, mote.late + FLIGHT);
            if (p <= 0 || p >= 1) return;
            const size = mote.size * mix(1, 0.7, p);
            const shown = Math.min(1, p * 7);
            // 지나온 길이 가늘어지는 빛줄기로 남아 속도가 느껴지게 한다
            ctx.strokeStyle = dark ? "#ffcf7a" : "#bd7a12";
            let from = place(mote, Math.max(0, p - TRAIL));
            for (let i = 1; i <= 12; i += 1) {
                const to = place(mote, Math.max(0, p - TRAIL * (1 - i / 12)));
                ctx.globalAlpha = shown * 0.6 * (i / 12) ** 2;
                ctx.lineWidth = size * 0.16 * (i / 12);
                ctx.beginPath();
                ctx.moveTo(...from);
                ctx.lineTo(...to);
                ctx.stroke();
                from = to;
            }
            ctx.globalAlpha = shown;
            ctx.drawImage(light, from[0] - size / 2, from[1] - size / 2, size, size);
        });
        ctx.globalAlpha = 1;
        ctx.globalCompositeOperation = "source-over";
    };

    const draw = (t) => {
        ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
        ctx.clearRect(0, 0, window.innerWidth, window.innerHeight);
        sources.forEach((source) => source.text && drawAmount(source, t - source.at));
        sources.forEach((source) => drawMotes(source, t - source.at - (source.text ? LEAVE : 0)));
        const heat = sources.reduce((sum, source) => {
            const since = t - arrive(source);
            return since < 0 ? sum : Math.max(sum, Math.exp(-since * 7));
        }, 0);
        if (heat > 0.02) {
            ctx.globalAlpha = heat * (dark ? 0.34 : 0.22);
            ctx.drawImage(light, goal.left - 24, target.y - 42, goal.width + 48, 84);
            ctx.globalAlpha = 1;
        }
        if (rising) cash.el.textContent = t >= last ? finalText : cashText(mix(cash.previous, cash.current, easeOut(span(t, first, last))));
    };

    try {
        await new Promise((resolve) => {
            let start = null;
            const frame = (time) => {
                start ??= time;
                const t = (time - start) / 1000;
                draw(t);
                if (t < last) return void window.requestAnimationFrame(frame);
                resolve();
            };
            window.requestAnimationFrame(frame);
        });
    } finally {
        canvas.remove();
    }
    return rising;
}
