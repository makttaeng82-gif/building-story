import { clamp, easeIn, easeInOut, easeOut, mix, span } from "./scene-kit.js?v=1";

/*
 * 사옥 무대 공용 기하·유틸리티.
 * 정산일 무대(company-settlement-stage.js), 위기·운영중단 무대(company-crisis-stage.js),
 * 상단 사옥 상태 사진(company-hq-photo.js)이 함께 사용한다.
 */

export { clamp, easeIn, easeInOut, easeOut, mix, span };

export const HQ_STAGE_LAYOUT = {
    1: { cx: 0.52, tx: 0.61, tw: 0.24, top: 0.08, base: 0.88, gate: 0.80 },
    2: { cx: 0.50, tx: 0.53, tw: 0.17, top: 0.08, base: 0.90, gate: 0.84 },
    3: { cx: 0.50, tx: 0.36, tw: 0.14, top: 0.07, base: 0.86, gate: 0.82 },
    4: { cx: 0.45, tx: 0.535, tw: 0.16, top: 0.08, base: 0.86, gate: 0.80 },
    5: { cx: 0.485, tx: 0.50, tw: 0.11, top: 0.08, base: 0.90, gate: 0.72 }
};

export const FONT_FAMILY = "'Pretendard Variable', Pretendard, 'Malgun Gothic', sans-serif";

export const smooth = (p) => p * p * (3 - 2 * p);

export function createRng(seed) {
    let s = seed | 0;
    return () => {
        s = (Math.imul(s ^ (s >>> 15), 1 | s) + 0x6D2B79F5) | 0;
        return ((s ^ (s >>> 14)) >>> 0) / 4294967296;
    };
}

export function makeCanvas(w, h) {
    const c = document.createElement("canvas");
    c.width = Math.max(1, Math.ceil(w));
    c.height = Math.max(1, Math.ceil(h));
    return c;
}

export function loadImage(src) {
    return new Promise((resolve, reject) => {
        const img = new Image();
        img.decoding = "async";
        img.onload = () => resolve(img);
        img.onerror = () => reject(new Error(`image load failed: ${src}`));
        img.src = src;
    });
}

/** 서버 MoneyText.format과 동일한 게임 금액 표기 ("45조7166억원", "3조5473억원"). */
export function formatStageMoney(amount) {
    if (!Number.isFinite(amount)) return "0원";
    const abs = Math.floor(Math.abs(amount));
    if (abs === 0) return "0원";
    const jo = Math.floor(abs / 1e12);
    const eok = Math.floor((abs % 1e12) / 1e8);
    const man = Math.floor((abs % 1e8) / 1e4);
    if (jo > 0) return `${jo}조${eok ? `${eok}억` : ""}원`;
    if (eok > 0) return `${eok}억${man ? `${man}만` : ""}원`;
    if (man > 0) return `${man}만원`;
    return `${abs}원`;
}
