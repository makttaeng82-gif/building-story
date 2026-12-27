import { clamp, createRng, loadImage, makeCanvas } from "./company-stage-core.js";

/*
 * 기업 화면 상단 사옥 상태 사진 (정적 야경 + 회사 전체 슬롯 사용 비율 / 치명 장애 비상등 / 운영중단 소등).
 * 시안(hdr.py / hq-state.png)과 동일한 고정 격자(150x84)와 색 비율을 사용한다.
 * 새로고침해도 같은 불빛 배치이며, 계속 도는 애니메이션은 넣지 않는다.
 */

const CW = 150;
const CH = 84;
const CACHE = new Map();

export function computeHqLightParams(state, usedSlots, slotLimit) {
    if (state === "SUSPENDED") {
        return { frac: 0.0, red: 0.0 };
    }
    if (state === "CRITICAL") {
        return { frac: 0.05, red: 0.12 };
    }
    const limit = Math.max(1, Number(slotLimit) || 1);
    const ratio = clamp((Number(usedSlots) || 0) / limit, 0, 1);
    return { frac: 0.22 + 0.78 * ratio, red: 0.0 };
}

function renderHqPhotoDataUrl(nightImg, litImg, { frac, red }) {
    const W = 320;
    const H = 180;
    const out = makeCanvas(W, H);
    const x = out.getContext("2d");

    // 1) 야경 베이스 (hdr.py의 N*1.15에 맞춘 밝기)
    x.fillStyle = "#070c18";
    x.fillRect(0, 0, W, H);
    x.save();
    x.filter = "brightness(1.15)";
    x.drawImage(nightImg, 0, 0, W, H);
    x.restore();

    if (frac <= 0 && red <= 0) {
        return out.toDataURL("image/webp", 0.9);
    }

    // 2) 고정 시드 창문 마스크 (새로고침해도 배치 불변)
    const rnd = createRng(3);
    const cell = makeCanvas(CW, CH);
    const cx = cell.getContext("2d");
    const cd = cx.createImageData(CW, CH);
    const d = cd.data;
    for (let i = 0; i < CW * CH; i++) {
        const rv = rnd();
        const k = i * 4;
        if (red > 0 && rv > 1 - red) {
            d[k] = 255;
            d[k + 1] = 51;
            d[k + 2] = 71;
            d[k + 3] = 255;
        } else if (rv < frac) {
            d[k] = 255;
            d[k + 1] = 255;
            d[k + 2] = 255;
            d[k + 3] = 255;
        } else {
            d[k] = 0;
            d[k + 1] = 0;
            d[k + 2] = 0;
            d[k + 3] = 255;
        }
    }
    cx.putImageData(cd, 0, 0);

    // 3) lit 이미지 * 창문 마스크 + 가우시안 글로우 합성
    const lit = makeCanvas(W, H);
    const lx = lit.getContext("2d");
    lx.drawImage(litImg, 0, 0, W, H);
    lx.globalCompositeOperation = "multiply";
    lx.drawImage(cell, 0, 0, W, H);

    const glow = makeCanvas(W / 2, H / 2);
    const gx = glow.getContext("2d");
    gx.filter = "blur(4px)";
    gx.drawImage(lit, 0, 0, glow.width, glow.height);
    gx.filter = "none";

    x.globalCompositeOperation = "lighter";
    x.globalAlpha = 1.0;
    x.drawImage(lit, 0, 0, W, H);
    x.globalAlpha = 0.7;
    x.drawImage(glow, 0, 0, W, H);
    x.globalAlpha = 1.0;
    x.globalCompositeOperation = "source-over";

    return out.toDataURL("image/webp", 0.9);
}

export async function setupCompanyHqPhoto() {
    const img = document.querySelector("img[data-hq-photo]");
    if (!img) return;
    const lv = Math.max(1, Math.min(5, Number(img.dataset.hqLevel || 1)));
    const state = img.dataset.hqState || "NORMAL";
    const used = Number(img.dataset.hqUsed || 0);
    const limit = Math.max(1, Number(img.dataset.hqLimit || 1));
    const cacheKey = `${lv}:${state}:${used}:${limit}`;

    if (CACHE.has(cacheKey)) {
        img.src = CACHE.get(cacheKey);
        return;
    }

    try {
        const [nightImg, litImg] = await Promise.all([
            loadImage(`/assets/hq/night${lv}.webp`),
            loadImage(`/assets/hq/lit${lv}.webp`)
        ]);
        if (!img.isConnected) return;
        const url = renderHqPhotoDataUrl(nightImg, litImg, computeHqLightParams(state, used, limit));
        CACHE.set(cacheKey, url);
        img.src = url;
    } catch {
        // 그림을 못 불러오면 기본 night{lv}.webp 그대로 둔다.
    }
}
