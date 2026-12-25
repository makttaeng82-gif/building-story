import { loadImage } from "./deal-lights.js?v=4";
import { onScreen } from "./rent-day.js?v=2";
import { clamp, easeIn, isSceneEnabled, mix, reducedMotion, sceneMoney, span } from "./scene-kit.js?v=1";

/*
 * 리모델링을 마친 건물 사진이 빛을 받아 반짝인다.
 * 빛줄기가 아래층부터 꼭대기까지 훑고, 창문 지도(assets/buildings/lights)로 찾은 실제 유리창이 차례로 빛난다.
 * 시간을 멈추지 않고 조작도 막지 않는다.
 */
const RISE = 1.25;
const TOP = 0.1 + RISE;
const RISE_EASE = 1.15;
const MAX_WIDTH = 760;
// 단계가 오를수록 많은 창이 빛난다. 0은 월세가 오르지 않는 유지보수 공사.
const LOOKS = [
    { flares: 0, sheen: 0.7, crown: 0, dust: 0, end: 1.7 },
    { flares: 14, sheen: 0.8, crown: 0.5, dust: 0, end: 3.1 },
    { flares: 24, sheen: 0.95, crown: 0.7, dust: 0, end: 3.1 },
    { flares: 38, sheen: 1.05, crown: 1, dust: 34, end: 3.6 }
];

const canvasOf = (width, height) => Object.assign(document.createElement("canvas"), { width, height });

/** 유리에 맺히는 빛. 가운데는 희고, 가로세로로 가는 빛살이 뻗는다. */
function flareSprite() {
    const size = 192;
    const sprite = canvasOf(size, size);
    const ctx = sprite.getContext("2d");
    const image = ctx.createImageData(size, size);
    for (let y = 0; y < size; y += 1) {
        for (let x = 0; x < size; x += 1) {
            const [dx, dy] = [Math.abs(x + 0.5 - size / 2), Math.abs(y + 0.5 - size / 2)];
            const r = Math.hypot(dx, dy);
            const fade = clamp(1 - r / (size / 2)) ** 1.5;
            const ray = Math.exp(-dy / 0.9) * Math.exp(-dx / 24) * 0.9 + Math.exp(-dx / 0.9) * Math.exp(-dy / 17) * 0.75;
            const core = Math.exp(-((r / 5) ** 2)) * 1.4 + Math.exp(-r / 11) * 0.42;
            const power = Math.min(1, (core + ray) * fade);
            const white = clamp(core * 0.9 + ray * 0.5);
            image.data.set([255, mix(205, 253, white), mix(130, 240, white), power * 255], (y * size + x) * 4);
        }
    }
    ctx.putImageData(image, 0, 0);
    return sprite;
}

/** 사진에서 벽면과 창문의 빛을 따로 떼고, 크게 빛날 창문 자리를 고른다. 자리는 canvas 픽셀. */
function readBuilding(photo, map, width, height, count) {
    const scale = Math.max(width / photo.naturalWidth, height / photo.naturalHeight);
    const [w, h] = [photo.naturalWidth * scale, photo.naturalHeight * scale];
    const [left, top] = [(width - w) / 2, (height - h) / 2];
    const sample = (draw) => {
        const ctx = canvasOf(width, height).getContext("2d", { willReadFrequently: true });
        draw(ctx);
        return ctx.getImageData(0, 0, width, height);
    };
    const colors = sample((ctx) => ctx.drawImage(photo, left, top, w, h)).data;
    const outline = sample((ctx) => ctx.drawImage(map, 0, map.naturalHeight / 2, map.naturalWidth, map.naturalHeight / 2, left, top, w, h)).data;
    const wall = new ImageData(width, height);
    const glass = new ImageData(width, height);
    const spots = [];
    let [roof, base, roofX, roofN, area, total] = [height, 0, 0, 0, 0, 0];
    for (let i = 0; i < colors.length; i += 4) {
        const inside = outline[i] / 255;
        if (inside < 0.1) continue;
        const [r, g, b] = [colors[i], colors[i + 1], colors[i + 2]];
        const light = (r * 0.3 + g * 0.59 + b * 0.11) / 255;
        const warm = clamp((r - b - 15) / 51) * clamp((light - 0.28) / 0.3) * 1.25;
        const pane = clamp(Math.max(warm, (light - 0.5) / 0.3)) * inside;
        const [x, y] = [(i / 4) % width, Math.floor(i / 4 / width)];
        wall.data.set([mix(r, 255, 0.35), mix(g, 244, 0.35), mix(b, 214, 0.35), inside * (0.24 + light * 0.5) * 255], i);
        glass.data.set([Math.min(255, r * 1.25 + 30), Math.min(255, g * 1.2 + 24), Math.min(255, b * 1.1 + 12), pane * 255], i);
        if (inside > 0.5) {
            area += 1;
            total += light;
            if (y < roof + 3) { roof = Math.min(roof, y); roofX += x; roofN += 1; }
            base = Math.max(base, y);
        }
        if (pane > 0.75) spots.push({ x, y, rank: light + Math.random() * 0.6 });
    }
    // 밝은 창부터, 서로 붙지 않게 고른다
    const gap = width * 0.055;
    const picked = [];
    for (const spot of spots.sort((a, b) => b.rank - a.rank)) {
        if (picked.length >= count) break;
        if (picked.every((other) => Math.hypot(other.x - spot.x, other.y - spot.y) > gap)) picked.push(spot);
    }
    const layer = (image) => {
        const canvas = canvasOf(width, height);
        canvas.getContext("2d").putImageData(image, 0, 0);
        return canvas;
    };
    // 옥상이 사진 밖으로 잘린 건물은 가장 높은 창에서 마지막 빛이 난다
    const cut = roof < height * 0.02 ? spots.filter(({ y }) => y > height * 0.14).sort((a, b) => a.y - b.y)[0] : null;
    return {
        wall: layer(wall), glass: layer(glass), spots: picked, roof, base,
        crown: cut || { x: roofN ? roofX / roofN : width / 2, y: roof + (base - roof) * 0.03 },
        // 외벽이 밝은 건물은 하얗게 날아가지 않게 빛을 줄인다
        exposure: mix(1, 0.5, span(total / Math.max(1, area), 0.42, 0.62))
    };
}

/** level 1~3은 리모델링 단계, 0은 유지보수. onTop은 빛이 꼭대기에 닿는 순간 한 번 불린다. */
async function shineBuilding(photoBox, { image, level, onTop }) {
    const look = LOOKS[level];
    const [photo, map] = await Promise.all([loadImage(image), loadImage(image.replace("/buildings/", "/buildings/lights/").replace(".jpg", ".webp?v=2"))]);
    const ratio = Math.min(window.devicePixelRatio || 1, 2, MAX_WIDTH / photoBox.clientWidth);
    const [width, height] = [Math.round(photoBox.clientWidth * ratio), Math.round(photoBox.clientHeight * ratio)];
    const canvas = canvasOf(width, height);
    canvas.className = "remodel-shine-canvas";
    canvas.setAttribute("aria-hidden", "true");
    const ctx = canvas.getContext("2d");
    const building = readBuilding(photo, map, width, height, look.flares);
    const { roof, base, spots, crown } = building;
    const sheen = look.sheen * building.exposure;
    const tall = base - roof;
    const flare = flareSprite();
    const veil = canvasOf(width, height);
    const veilCtx = veil.getContext("2d");
    const small = canvasOf(Math.ceil(width / 10), Math.ceil(height / 10));
    const smallCtx = small.getContext("2d");

    const sweepAt = (t) => mix(base + tall * 0.12, roof - tall * 0.1, 1 - (1 - span(t, 0.1, TOP)) ** RISE_EASE);
    // 빛이 그 높이를 지나는 시각
    const passing = (y) => 0.1 + RISE * (1 - (1 - clamp((base + tall * 0.12 - y) / (tall * 1.22))) ** (1 / RISE_EASE));
    spots.forEach((spot) => {
        spot.at = passing(spot.y) + Math.random() * 0.4;
        spot.size = width * mix(0.24, 0.6, Math.random() ** 2);
        spot.fall = mix(0.26, 0.5, Math.random());
        spot.again = level > 1 && Math.random() < 0.5 ? spot.at + mix(0.5, 0.95, Math.random()) : null;
    });
    const dust = Array.from({ length: look.dust }, () => ({
        x: crown.x + (Math.random() + Math.random() - 1) * width * 0.42,
        y: roof + (Math.random() - 0.35) * tall * 0.5,
        drift: (Math.random() - 0.5) * width * 0.08,
        drop: mix(0.16, 0.4, Math.random()) * height,
        at: TOP + Math.random() * 0.5,
        life: mix(0.9, 1.6, Math.random()),
        size: width * mix(0.035, 0.085, Math.random() ** 2),
        beat: mix(9, 17, Math.random()),
        phase: Math.random() * 6
    }));

    const spark = (x, y, size, power) => {
        if (power <= 0.01) return;
        ctx.globalAlpha = Math.min(1, power);
        ctx.drawImage(flare, x - size / 2, y - size / 2, size, size);
    };
    const pulse = (t, at, fall) => (t < at ? 0 : Math.min(1, (t - at) / 0.06) * Math.exp(-Math.max(0, t - at - 0.14) / fall));

    const draw = (t) => {
        ctx.globalCompositeOperation = "source-over";
        ctx.clearRect(0, 0, width, height);
        ctx.globalCompositeOperation = "lighter";
        const y = sweepAt(t);
        const out = 1 - easeIn(span(t, TOP - 0.1, TOP + 0.45));
        if (out > 0) {
            // 앞은 날카롭고 뒤로 길게 남는 빛. 조금 기울여 유리면을 타고 오르는 듯하게 한다.
            const slant = width * 0.09;
            const band = veilCtx.createLinearGradient(width / 2 - slant * 0.35, y - tall * 0.07, width / 2 + slant * 0.35, y + tall * 0.42);
            band.addColorStop(0, "rgba(255,255,255,0)");
            band.addColorStop(0.13, "rgba(255,255,255,1)");
            band.addColorStop(0.3, "rgba(255,255,255,.5)");
            band.addColorStop(1, "rgba(255,255,255,0)");
            for (const [layer, power] of [[building.wall, 0.5], [building.glass, 0.72]]) {
                veilCtx.globalCompositeOperation = "source-over";
                veilCtx.clearRect(0, 0, width, height);
                veilCtx.fillStyle = band;
                veilCtx.fillRect(0, 0, width, height);
                veilCtx.globalCompositeOperation = "source-in";
                veilCtx.drawImage(layer, 0, 0);
                ctx.globalAlpha = Math.min(1, power * sheen * out);
                ctx.drawImage(veil, 0, 0);
            }
            // 유리에서 번져 나오는 빛
            smallCtx.clearRect(0, 0, small.width, small.height);
            smallCtx.drawImage(veil, 0, 0, small.width, small.height);
            ctx.globalAlpha = Math.min(1, 0.4 * sheen * out);
            ctx.drawImage(small, 0, 0, width, height);
        }
        for (const spot of spots) {
            const power = pulse(t, spot.at, spot.fall);
            spark(spot.x, spot.y, spot.size * mix(0.7, 1, power), power);
            if (spot.again) spark(spot.x, spot.y, spot.size * 0.62, pulse(t, spot.again, spot.fall * 0.7) * 0.8);
        }
        if (look.crown) {
            const power = pulse(t, TOP - 0.06, 0.3);
            spark(crown.x, crown.y, width * mix(0.55, 1.25, look.crown) * mix(0.75, 1, power), power);
        }
        for (const mote of dust) {
            const p = (t - mote.at) / mote.life;
            if (p <= 0 || p >= 1) continue;
            const twinkle = 0.55 + 0.45 * Math.sin(t * mote.beat + mote.phase);
            spark(mote.x + mote.drift * Math.sin(p * 3 + mote.phase), mote.y + mote.drop * p, mote.size * 2.4, Math.sin(p * Math.PI) * twinkle);
        }
        ctx.globalAlpha = 1;
    };

    draw(0);
    photoBox.append(canvas);
    try {
        await new Promise((resolve) => {
            let start = null;
            let topped = false;
            const frame = (time) => {
                start ??= time;
                const t = (time - start) / 1000;
                draw(t);
                if (!topped && t >= TOP) {
                    topped = true;
                    onTop();
                }
                if (t < look.end && canvas.isConnected) return void window.requestAnimationFrame(frame);
                resolve();
            };
            window.requestAnimationFrame(frame);
        });
    } finally {
        canvas.remove();
    }
}

function rentLabel([before, after]) {
    const label = document.createElement("p");
    label.className = "remodel-rent";
    label.setAttribute("aria-hidden", "true");
    const from = document.createElement("span");
    from.textContent = `월세 ${sceneMoney(before)}`;
    const to = document.createElement("b");
    to.textContent = `→ ${sceneMoney(after)}`;
    label.append(from, to);
    return label;
}

/** 공사를 마치고 돌아온 도시 화면에서 그 건물 한 채만 반짝인다. */
export async function showRemodel(slot, { playSfx }) {
    if (reducedMotion() || !isSceneEnabled() || document.hidden) return;
    const photoBox = slot.querySelector(".slot-photo");
    const level = Number(slot.dataset.remodelLook);
    const rents = slot.dataset.remodelRent.split(",").map(Number);
    const badge = level ? slot.querySelector("[data-remodel-badge]") : null;
    if (badge) badge.style.opacity = "0";
    try {
        await onScreen();
        const box = photoBox.getBoundingClientRect();
        if (box.top < 0 || box.bottom > window.innerHeight) {
            slot.scrollIntoView({ block: "center", behavior: "smooth" });
            await new Promise((resolve) => window.setTimeout(resolve, 450));
        }
        playSfx("hq-hammer", 0.3);
        await shineBuilding(photoBox, {
            image: slot.querySelector(".building-image").getAttribute("src"), level,
            onTop: () => {
                if (badge) {
                    badge.style.opacity = "";
                    badge.animate([
                        { opacity: 0, transform: "scale(1.7)", filter: "brightness(2.4)" },
                        { opacity: 1, transform: "scale(1)", filter: "brightness(1.7)", offset: 0.4 },
                        { opacity: 1, transform: "scale(1)", filter: "brightness(1)" }
                    ], { duration: 700, easing: "cubic-bezier(.2,.8,.3,1)" });
                }
                if (rents[1] <= rents[0]) return;
                const label = rentLabel(rents);
                photoBox.append(label);
                label.animate([
                    { opacity: 0, transform: "translateY(10px)" },
                    { opacity: 1, transform: "none", offset: 0.12 },
                    { opacity: 1, transform: "none", offset: 0.84 },
                    { opacity: 0, transform: "translateY(-4px)" }
                ], { duration: 2600, fill: "both" }).finished.catch(() => {}).finally(() => label.remove());
            }
        });
    } finally {
        if (badge) badge.style.opacity = "";
    }
}
