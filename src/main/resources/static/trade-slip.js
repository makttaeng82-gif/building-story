import { loadImage } from "./deal-lights.js?v=2";
import { easeIn, easeOut, isSceneEnabled, mix, reducedMotion, sceneMoney, settle, shake, span } from "./scene-kit.js?v=1";

/*
 * 주식 체결 전표.
 *
 * 체결되면 화면 아래에서 전표가 한 줄씩 밀려 나와 종소리와 함께 뜯긴다. 매도면 번 돈이나 잃은 돈을 크게 보여 준다.
 * 누르는 것을 막지 않는다. 주문 뒤에 화면을 새로 고치므로 내용을 맡겨 두었다가 새 화면에서 그린다.
 */
const STORE_KEY = "buildingStory.tradeSlip";
const LAST_KEY = "buildingStory.lastTradeSlipAt";
const FULL = { rate: 1, end: 3.1 };
// 이어서 주문하면 짧게 보여 준다.
const QUICK = { rate: 1.7, end: 1.9 };
const QUICK_WITHIN_MS = 9000;
const FEEDS = [[0.02, 0.1], [0.14, 0.22], [0.26, 0.34], [0.38, 0.46]];
const TEAR = 0.54;

/** 주문 응답의 체결 내역을 전표에 적을 글로 바꾼다. */
export function slipFromTrade(trade) {
    const price = `${Number(trade.price).toLocaleString("ko-KR")}원`;
    const count = `${Number(trade.quantity).toLocaleString("ko-KR")}주`;
    const profit = Number(trade.profit);
    return {
        sell: Boolean(trade.sell),
        title: trade.sell ? "매도 체결" : "매수 체결",
        name: trade.name,
        detail: `${count} × ${price}`,
        amountLabel: trade.sell ? "받은 돈" : "낸 돈",
        amount: sceneMoney(trade.amount),
        profitLabel: profit === 0 ? "산 값 그대로" : profit > 0 ? "번 돈" : "잃은 돈",
        profit: trade.sell ? `${profit > 0 ? "+" : profit < 0 ? "-" : ""}${sceneMoney(profit)}` : "",
        tone: profit > 0 ? "gain" : profit < 0 ? "loss" : ""
    };
}

/** 새로 고친 화면에서 보여 줄 전표를 맡겨 둔다. 전표를 보여 주지 않을 설정이면 false. */
export function keepTradeSlip(trade) {
    if (!trade || !isSceneEnabled()) return false;
    try {
        window.sessionStorage.setItem(STORE_KEY, JSON.stringify(trade));
        return true;
    } catch {
        return false;
    }
}

const MARKUP = `
<div class="trade-slip-body">
  <span class="trade-slip-title" data-slip="title"></span>
  <b class="trade-slip-name" data-slip="name"></b>
  <span class="trade-slip-detail" data-slip="detail"></span>
  <dl><div><dt data-slip="amountLabel"></dt><dd data-slip="amount"></dd></div>
  <div class="trade-slip-profit" data-slip-profit><dt data-slip="profitLabel"></dt><dd data-slip="profit"></dd></div></dl>
</div>`;

export function buildSlip(slip) {
    const element = document.createElement("div");
    element.className = `trade-slip ${slip.sell ? "is-sell" : "is-buy"} ${slip.tone ? `is-${slip.tone}` : ""}`;
    element.setAttribute("role", "status");
    element.innerHTML = MARKUP;
    element.querySelectorAll("[data-slip]").forEach((part) => {
        part.textContent = slip[part.dataset.slip];
    });
    element.querySelector("[data-slip-profit]").hidden = !slip.profit;
    return element;
}

/** t초일 때의 전표 모습을 그린다. */
export function drawSlip(element, t, end) {
    const height = element.offsetHeight + 40;
    const fed = FEEDS.reduce((sum, [from, to]) => sum + easeOut(span(t, from, to)), 0) / FEEDS.length;
    const torn = settle(span(t, TEAR, TEAR + 0.34));
    const leave = easeIn(span(t, end - 0.32, end));
    const rattle = t < TEAR ? Math.sin(t * 130) * 1.1 : 0;
    const y = mix(height, 26, fed) - torn * 44 + shake(t, TEAR, 5, 30, 9) + leave * height * 1.5;
    element.style.transform = `translate(-50%, ${y}px) translateX(${rattle}px) rotate(${torn * -2.2 + shake(t, TEAR, 1.6, 26, 8) + leave * 7}deg)`;
    element.style.opacity = 1 - leave * 0.4;
    element.style.filter = `drop-shadow(0 ${2 + torn * 12}px ${3 + torn * 13}px rgb(0 0 0 / ${0.3 + torn * 0.12}))`;
}

/** 맡겨 둔 전표가 있으면 보여 준다. 차단 창이 떠 있으면 꺼내지 않고 닫힌 뒤 보여 준다. */
export async function showTradeSlip({ playSfx, isBlocked, waitReady }) {
    let trade;
    try {
        trade = JSON.parse(window.sessionStorage.getItem(STORE_KEY));
        if (!trade) return;
    } catch {
        return;
    }
    if (typeof isBlocked === "function" && isBlocked()) {
        if (typeof waitReady !== "function") return;
        const ok = await waitReady();
        if (!ok || isBlocked()) return;
    }
    let quick = false;
    try {
        trade = JSON.parse(window.sessionStorage.getItem(STORE_KEY));
        if (!trade) return;
        window.sessionStorage.removeItem(STORE_KEY);
        quick = Date.now() - Number(window.sessionStorage.getItem(LAST_KEY)) < QUICK_WITHIN_MS;
        window.sessionStorage.setItem(LAST_KEY, String(Date.now()));
    } catch {
        return;
    }
    await loadImage("/assets/deal/slip.webp");
    const { rate, end } = quick ? QUICK : FULL;

    const slip = slipFromTrade(trade);
    const element = buildSlip(slip);
    document.body.append(element);
    const still = reducedMotion();
    const cues = [[0, "deal-paper", 0.5], [TEAR, "trade-bell", quick ? 0.4 : 0.6]];
    if (slip.tone) cues.push([TEAR + 0.32, slip.tone === "gain" ? "deal-profit" : "deal-loss", quick ? 0.4 : 0.6]);
    let start = null;
    const frame = (now) => {
        start ??= now;
        const real = (now - start) / 1000;
        // 나오는 부분만 빨라지고, 읽는 시간은 end로 정한다.
        const t = still ? Math.max(1, Math.min(real, end - 0.33)) : Math.min(real * rate, Math.max(real, 1.2));
        try {
            while (cues.length && (still ? real : t) >= cues[0][0]) playSfx(...cues.shift().slice(1));
            if (real < end) {
                drawSlip(element, Math.min(t, end), end);
                window.requestAnimationFrame(frame);
                return;
            }
        } catch {}
        // 남아 있으면 날짜가 넘어가지 않으므로, 도중에 오류가 나도 반드시 치운다.
        element.remove();
    };
    window.requestAnimationFrame(frame);
}
