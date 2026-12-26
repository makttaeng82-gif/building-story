import { loadImage } from "./deal-lights.js?v=2";
import { onScreen } from "./rent-day.js?v=4";
import { isSceneEnabled, reducedMotion } from "./scene-kit.js?v=1";
import { drawSlip } from "./trade-slip.js?v=2";

/*
 * 분기 배당 전표.
 *
 * 분기 첫날 보유 종목에서 배당이 들어왔을 때, 주식 화면에서 전표 한 장으로 종목별 배당과 합계를 보여 준다.
 * 체결 전표(trade-slip)의 종이와 움직임을 그대로 쓰고, 시간을 멈추거나 조작을 막지 않으며 누르면 바로 치운다.
 */
const SEEN_KEY = "buildingStory.dividendSlipSeen";
const TEAR = 0.54;
const END = 4.6;

/** 원 단위 정확성을 유지하면서 읽기 쉽게 쓴다(만원 아래가 0이면 만원 단위, 0이 아니면 원 단위까지). */
export function formatExactWon(amount) {
    const num = Math.trunc(Number(amount) || 0);
    const sign = num < 0 ? "-" : "";
    const abs = Math.abs(num);
    if (abs < 10_000) return `${sign}${abs.toLocaleString("ko-KR")}원`;
    const jo = Math.floor(abs / 1e12);
    const eok = Math.floor(abs / 1e8) % 1e4;
    const man = Math.floor(abs / 1e4) % 1e4;
    const won = abs % 1e4;
    const parts = [];
    if (jo > 0) parts.push(`${jo.toLocaleString("ko-KR")}조`);
    if (eok > 0) parts.push(`${eok.toLocaleString("ko-KR")}억`);
    if (man > 0) parts.push(`${man.toLocaleString("ko-KR")}만`);
    if (won > 0) parts.push(won.toLocaleString("ko-KR"));
    return `${sign}${parts.join(" ")}원`;
}

function readSeenMap() {
    try {
        const parsed = JSON.parse(window.localStorage.getItem(SEEN_KEY) || "{}");
        return parsed && typeof parsed === "object" ? parsed : {};
    } catch {
        return {};
    }
}

export function isDividendSlipSeen(slip) {
    if (!slip || slip.playerId == null || slip.elapsedDays == null) return true;
    const seen = readSeenMap();
    return Number(seen[String(slip.playerId)]) === Number(slip.elapsedDays);
}

export function markDividendSlipSeen(slip) {
    if (!slip || slip.playerId == null || slip.elapsedDays == null) return;
    try {
        const seen = readSeenMap();
        seen[String(slip.playerId)] = Number(slip.elapsedDays);
        window.localStorage.setItem(SEEN_KEY, JSON.stringify(seen));
    } catch {}
}

export function buildDividendSlip(slip) {
    const element = document.createElement("div");
    element.className = "trade-slip is-dividend";
    element.setAttribute("role", "status");
    element.setAttribute("title", "누르면 닫힙니다");

    const body = document.createElement("div");
    body.className = "trade-slip-body dividend-slip-body";

    const head = document.createElement("div");
    head.className = "dividend-slip-head";
    const title = document.createElement("span");
    title.className = "trade-slip-title";
    title.textContent = "배당금 입금";
    const meta = document.createElement("span");
    meta.className = "dividend-slip-meta";
    meta.textContent = `${slip.quarterLabel} · ${slip.dateLabel}`;
    head.append(title, meta);

    const list = document.createElement("ul");
    list.className = "dividend-slip-list";
    for (const item of slip.items || []) {
        const li = document.createElement("li");
        if (item.otherCount > 0) li.className = "is-summary";
        const left = document.createElement("div");
        left.className = "dividend-slip-item-main";
        const name = document.createElement("strong");
        name.textContent = item.name;
        left.append(name);
        if (!item.otherCount) {
            const calc = document.createElement("small");
            calc.textContent = `${Number(item.perShare).toLocaleString("ko-KR")}원 × ${Number(item.quantity).toLocaleString("ko-KR")}주`;
            left.append(calc);
        }
        const amt = document.createElement("span");
        amt.className = "dividend-slip-item-amt";
        amt.textContent = formatExactWon(item.amount);
        li.append(left, amt);
        list.append(li);
    }

    const footer = document.createElement("div");
    footer.className = "dividend-slip-total";
    const totalLeft = document.createElement("div");
    const totalLabel = document.createElement("strong");
    totalLabel.textContent = `합계 (${Number(slip.stockCount).toLocaleString("ko-KR")}종목)`;
    const depositNote = document.createElement("small");
    depositNote.textContent = "증권 예수금으로 입금";
    totalLeft.append(totalLabel, depositNote);

    const totalAmt = document.createElement("b");
    totalAmt.className = "dividend-slip-total-amt";
    totalAmt.textContent = `+${formatExactWon(slip.totalAmount)}`;
    footer.append(totalLeft, totalAmt);

    body.append(head, list, footer);
    element.append(body);
    return element;
}

function waitForExistingSlip() {
    if (!document.querySelector(".trade-slip")) return Promise.resolve();
    return new Promise((resolve) => {
        const check = () => {
            if (!document.querySelector(".trade-slip")) resolve();
            else window.setTimeout(check, 120);
        };
        window.setTimeout(check, 120);
    });
}

/** 주식 화면에서 아직 보여 주지 않은 최근 분기 배당 전표가 있으면 보여 준다. */
export async function showDividendSlip({ playSfx, isBlocked }) {
    if (!isSceneEnabled()) return false;
    const host = document.querySelector("[data-dividend-slip]");
    if (!host?.dataset.dividendSlip) return false;
    let slip;
    try {
        slip = JSON.parse(host.dataset.dividendSlip);
    } catch {
        return false;
    }
    if (!slip || !slip.items?.length || !(Number(slip.totalAmount) > 0)) return false;
    if (isDividendSlipSeen(slip)) return false;

    await waitForExistingSlip();
    // 연간 결산(1월 1일) 등 차단 창이 떠 있으면 표시하지 않고 보류한다(다음 주식 화면 진입 시 표시).
    if (typeof isBlocked === "function" && isBlocked()) return false;

    try {
        await loadImage("/assets/deal/slip.webp");
        await onScreen();
    } catch {
        return false;
    }
    if (typeof isBlocked === "function" && isBlocked()) return false;

    markDividendSlipSeen(slip);
    const element = buildDividendSlip(slip);
    document.body.append(element);

    const still = reducedMotion();
    const cues = [[0, "deal-paper", 0.5], [TEAR, "trade-bell", 0.5], [TEAR + 0.32, "deal-profit", 0.55]];
    let dismissed = false;
    const dismiss = () => {
        if (dismissed) return;
        dismissed = true;
        element.remove();
    };
    element.addEventListener("click", dismiss, { once: true });

    await new Promise((resolve) => {
        let start = null;
        const finish = () => {
            dismiss();
            resolve();
        };
        const frame = (now) => {
            if (dismissed || !element.isConnected) {
                resolve();
                return;
            }
            start ??= now;
            const real = (now - start) / 1000;
            const t = still ? Math.max(1, Math.min(real, END - 0.33)) : Math.min(real, END);
            try {
                while (cues.length && (still ? real : t) >= cues[0][0]) playSfx(...cues.shift().slice(1));
                if (real < END) {
                    drawSlip(element, t, END);
                    window.requestAnimationFrame(frame);
                    return;
                }
            } catch {}
            finish();
        };
        window.requestAnimationFrame(frame);
    });
    return true;
}
