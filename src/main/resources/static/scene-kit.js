/* 장면들이 함께 쓰는 움직임 계산과 인장. 모든 장면은 경과 시간 하나로 그려진다. */
export const clamp = (v, lo = 0, hi = 1) => Math.max(lo, Math.min(hi, v));
export const span = (t, from, to) => clamp((t - from) / (to - from));
export const mix = (a, b, p) => a + (b - a) * p;
export const easeOut = (p) => 1 - (1 - p) ** 3;
export const settle = (p) => 1 - (1 - p) ** 5;
export const easeIn = (p) => p ** 3;
export const easeInOut = (p) => (p < 0.5 ? 4 * p ** 3 : 1 - (2 - 2 * p) ** 3 / 2);
export const shake = (t, at, amount, speed, fade) => (t < at ? 0 : amount * Math.exp(-(t - at) * fade) * Math.sin((t - at) * speed));

export const reducedMotion = () => Boolean(window.matchMedia?.("(prefers-reduced-motion: reduce)").matches);

const FX_PREF_KEY = "buildingStory.pref.dealFx";

/** 설정의 "장면 연출"이 켜져 있는지. */
export function isSceneEnabled() {
    try {
        return window.localStorage.getItem(FX_PREF_KEY) !== "off";
    } catch {
        return true;
    }
}

/** 만원 아래는 버리고 "42억 5,000만원"처럼 읽기 쉽게 띄어 쓴다. */
export function sceneMoney(amount) {
    const abs = Math.floor(Math.abs(amount));
    if (abs < 10_000) return `${abs.toLocaleString("ko-KR")}원`;
    const parts = [[1e12, "조", Infinity], [1e8, "억", 1e4], [1e4, "만", 1e4]]
        .map(([unit, name, cap]) => [Math.floor(abs / unit) % cap, name])
        .filter(([value]) => value > 0)
        .map(([value, name]) => `${value.toLocaleString("ko-KR")}${name}`);
    return `${parts.join(" ")}원`;
}

const SEAL_LAYOUT = {
    1: { size: 68, at: [[60, 84]] },
    2: { size: 45, at: [[60, 55], [60, 98]] },
    4: { size: 35, at: [[42, 56], [78, 56], [42, 92], [78, 92]] }
};

/** 고르지 않게 묻은 인주로 찍힌 둥근 인장. 글자는 1자, 2자 또는 4자. */
export function inkSeal(text, color = "#b3211b") {
    const { size, at } = SEAL_LAYOUT[text.length];
    return `
<svg class="deal-seal" viewBox="0 0 120 120" aria-hidden="true">
  <defs><filter id="deal-ink" x="-10%" y="-10%" width="120%" height="120%">
    <feTurbulence type="fractalNoise" baseFrequency=".055" numOctaves="3" seed="8" result="n"/>
    <feDisplacementMap in="SourceGraphic" in2="n" scale="3.4" result="d"/>
    <feTurbulence type="fractalNoise" baseFrequency=".34" numOctaves="2" seed="3"/>
    <feColorMatrix values="0 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0 0 0 -7 4.7" result="h"/>
    <feComposite in="d" in2="h" operator="in"/>
  </filter></defs>
  <g filter="url(#deal-ink)" fill="none" stroke="${color}">
    <circle cx="60" cy="60" r="53" stroke-width="5"/><circle cx="60" cy="60" r="46" stroke-width="1.6"/>
    <g fill="${color}" stroke="none" font-family="'Batang','Noto Serif KR','AppleMyungjo',serif" font-weight="700" font-size="${size}" text-anchor="middle">
      ${at.map(([x, y], i) => `<text x="${x}" y="${y}">${text[i]}</text>`).join("")}
    </g>
  </g>
</svg>`;
}
