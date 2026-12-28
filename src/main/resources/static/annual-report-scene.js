import { loadImage } from "./deal-lights.js?v=2";
import { clamp, easeIn, easeInOut, easeOut, inkSeal, isSceneEnabled, mix, reducedMotion, sceneMoney, shake, span } from "./scene-kit.js?v=1";
import { onScreen } from "./rent-day.js?v=3";

/*
 * 연간 결산 두 장 연출.
 *
 * 각 장마다 작년에서 올해까지 숫자가 움직이고, 멈추면 등급 도장이 찍힌다.
 * 회사가 있으면 "회사 결산 보기"를 눌렀을 때 종이가 넘어가며 두 번째 장 도장이 찍힌다.
 */
const COUNT_FROM = 0.25;
const COUNT_TO = 1.3;
const HIT = 1.9;
const END = 2.7;
const TURN_MS = 620;

const countText = (amount) => sceneMoney(amount).replace(/[ ,]/g, "");

/** 0~1만큼 진행됐을 때 보여 줄 연말 순자산(또는 연 매출)과 증감. */
export function countedWorth(netWorth, growth, progress) {
    const gained = Math.round(growth * progress);
    const worth = netWorth - growth + gained;
    return {
        worth: `${worth < 0 ? "-" : ""}${countText(worth)}`,
        growth: `${gained < 0 ? "-" : gained > 0 ? "+" : ""}${countText(gained)}`
    };
}

/**
 * 두 장 전환과 Enter 키를 관리하는 순수 제어기.
 * Enter를 한 번 눌러 1장에서 2장으로 넘어갈 때 같은 입력이나 전환 중 입력으로 2장까지 바로 제출되지 않게 막는다.
 */
export function createAnnualReviewController({ hasSecond, onTurn, onFinish, onClose, replay = false }) {
    let page = 0;
    let turning = false;
    let finished = false;

    const advance = () => {
        if (finished || turning) return false;
        if (page === 0 && hasSecond) {
            turning = true;
            page = 1;
            const completeTurn = () => { turning = false; };
            onTurn?.(completeTurn);
            return "turn";
        }
        finished = true;
        if (replay) {
            onClose?.();
            return "close";
        }
        onFinish?.();
        return "finish";
    };

    const handleKeydown = (event) => {
        if (event.isComposing || event.repeat || event.ctrlKey || event.altKey || event.metaKey || event.shiftKey) {
            return false;
        }
        if (event.key === "Escape" && replay) {
            if (finished) return false;
            finished = true;
            event.preventDefault?.();
            onClose?.();
            return "close";
        }
        if (event.key !== "Enter") return false;
        event.preventDefault?.();
        event.stopPropagation?.();
        return advance();
    };

    return {
        get page() { return page; },
        get turning() { return turning; },
        get finished() { return finished; },
        advance,
        handleKeydown
    };
}

function mountInkSeal(gradeEl, uniqueId) {
    if (!gradeEl) return null;
    const letter = (gradeEl.dataset.annualGradeLetter || gradeEl.textContent || "").trim();
    if (!letter) return null;
    gradeEl.dataset.annualGradeLetter = letter;
    gradeEl.setAttribute("aria-label", letter);
    gradeEl.innerHTML = inkSeal(letter, "currentColor").replaceAll("deal-ink", uniqueId);
    return { letter, seal: gradeEl.querySelector("svg") };
}

/** 결산 창이 보이면 연출을 시작한다. 창은 data-annual-pending으로 숫자와 등급을 가린 채 열린다. */
export async function showAnnualReport(backdrop, { playSfx = () => {}, playFanfare = () => {}, onClose } = {}) {
    // 불러오는 사이에 닫혔으면 키 입력을 걸지 않는다.
    if (!backdrop?.isConnected) return;
    const win = backdrop.querySelector("[data-annual-win]") || backdrop;
    const mine = win.querySelector('[data-annual-sheet="mine"]');
    const corp = win.querySelector('[data-annual-sheet="corp"]');
    const replay = win.dataset.annualReplay === "true";

    if (!mine) {
        backdrop.removeAttribute("data-annual-pending");
        return;
    }

    let runId = 0;

    const playSheet = async (sheet, suffix) => {
        const id = ++runId;
        const badge = sheet.querySelector(".annual-badge");
        const gradeEl = badge?.querySelector("[data-annual-grade]");
        const label = badge?.querySelector("[data-annual-grade-label]");
        const worth = sheet.querySelector("[data-annual-worth]");
        const growth = sheet.querySelector("[data-annual-growth]");
        const finalWorth = worth ? worth.textContent : "";
        const finalGrowth = growth ? growth.textContent : "";

        const sealInfo = mountInkSeal(gradeEl, `annual-ink-${suffix}-${id}`);
        const letter = sealInfo?.letter || "";
        const seal = sealInfo?.seal || null;
        const cheer = () => { if (letter && letter !== "C") playFanfare(); };

        const finish = () => {
            if (worth) worth.textContent = finalWorth;
            if (growth) growth.textContent = finalGrowth;
            backdrop.removeAttribute("data-annual-pending");
        };

        if (!isSceneEnabled() || reducedMotion() || !worth) {
            finish();
            cheer();
            return;
        }

        const total = Number(worth.dataset.annualWorth);
        const hasGrowth = growth && growth.dataset.annualGrowth !== undefined && growth.dataset.annualGrowth !== "";
        const gained = hasGrowth ? Number(growth.dataset.annualGrowth) : total;

        let stamp = null;
        if (badge && seal) {
            stamp = document.createElement("img");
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
            if (id !== runId || !backdrop.isConnected) {
                finish();
                return;
            }
            stamp.src = "/assets/deal/stamp.webp";
            badge.append(stamp);
        } else {
            try {
                await onScreen();
            } catch {
                finish();
                return;
            }
            if (id !== runId || !backdrop.isConnected) {
                finish();
                return;
            }
        }

        if (growth) growth.style.minHeight = `${growth.offsetHeight}px`;
        let start = null;
        let struck = false;
        const strike = () => {
            if (struck || !seal) return;
            struck = true;
            playSfx("stamp-seal", 1);
            window.setTimeout(cheer, 140);
        };
        const skip = (event) => {
            if (event.target?.closest?.("button, a, form")) return;
            if (start !== null) start = Math.min(start, performance.now() - HIT * 1000);
        };
        sheet.addEventListener("click", skip);

        const draw = (t) => {
            const progress = easeInOut(span(t, COUNT_FROM, COUNT_TO));
            if (t < COUNT_TO && Number.isFinite(total) && Number.isFinite(gained)) {
                const counted = countedWorth(total, gained, progress);
                worth.textContent = counted.worth;
                if (hasGrowth) growth.textContent = counted.growth;
            } else {
                worth.textContent = finalWorth;
                if (growth) growth.textContent = finalGrowth;
            }

            if (stamp && seal) {
                const come = easeOut(span(t, COUNT_TO, 1.62));
                const slam = easeIn(span(t, 1.7, HIT));
                const lift = easeIn(span(t, HIT + 0.16, HIT + 0.5));
                const height = mix(mix(1, 0.42, come), 0, slam) + lift;
                const press = shake(t, HIT, 0.05, 40, 14);
                stamp.style.opacity = t < COUNT_TO ? 0 : Math.min(come * 3, 1) * (1 - span(t, HIT + 0.34, HIT + 0.5));
                stamp.style.transform = `translate(${height * 70}px,${height * -110}px) rotate(${height * 13}deg) scale(${1 + height * 0.35 + press},${1 + height * 0.35 - press})`;
                stamp.style.filter = `drop-shadow(${height * -26}px ${4 + height * 60}px ${3 + height * 22}px rgb(0 0 0 / ${0.6 - height * 0.35}))${slam > 0 && slam < 1 ? ` blur(${slam * 2}px)` : ""}`;
                seal.style.opacity = t >= HIT ? 1 : 0;
                if (label) label.style.opacity = easeOut(span(t, HIT + 0.2, HIT + 0.5));
                sheet.style.transform = `translateY(${shake(t, HIT, 5, 58, 12)}px)`;
            }
        };

        const duration = stamp && seal ? END : COUNT_TO + 0.15;
        try {
            await new Promise((done, fail) => {
                const frame = (now) => {
                    if (id !== runId || !backdrop.isConnected) {
                        done();
                        return;
                    }
                    try {
                        start ??= now;
                        const t = (now - start) / 1000;
                        draw(t);
                        backdrop.removeAttribute("data-annual-pending");
                        if (t >= HIT) strike();
                        if (t >= duration) done();
                        else window.requestAnimationFrame(frame);
                    } catch (error) {
                        fail(error);
                    }
                };
                window.requestAnimationFrame(frame);
            });
        } finally {
            sheet.removeEventListener("click", skip);
            stamp?.remove();
            finish();
            for (const element of [seal, label, growth, sheet]) element?.removeAttribute("style");
        }
    };

    const submitFinalForm = () => {
        const activeSheet = corp && !corp.hidden ? corp : mine;
        const form = activeSheet.querySelector("form.annual-report-actions");
        if (!form) return;
        const submitBtn = form.querySelector("button[type='submit']");
        if (submitBtn) submitBtn.disabled = true;
        if (typeof form.requestSubmit === "function") form.requestSubmit();
        else form.submit();
    };

    const turnToSecond = (doneTurn) => {
        if (!corp) {
            doneTurn();
            return;
        }
        runId++;
        const firstHeight = mine.offsetHeight;
        corp.hidden = false;
        const corpSeal = corp.querySelector("[data-annual-grade]");
        const corpLabel = corp.querySelector("[data-annual-grade-label]");
        if (corpSeal) corpSeal.style.opacity = "0";
        if (corpLabel) corpLabel.style.opacity = "0";

        const moving = isSceneEnabled() && !reducedMotion();
        const finishTurn = () => {
            mine.hidden = true;
            mine.removeAttribute("style");
            corp.removeAttribute("style");
            if (corpSeal) corpSeal.removeAttribute("style");
            if (corpLabel) corpLabel.removeAttribute("style");
            // 넘기는 장면을 끈 상태에서도 연달아 누른 Enter가 둘째 장까지 닫지 않게 같은 시간만큼 막는다.
            if (moving) doneTurn();
            else window.setTimeout(doneTurn, TURN_MS);
            corp.querySelector("button")?.focus?.({ preventScroll: true });
            void playSheet(corp, "corp");
        };

        if (!moving) {
            finishTurn();
            return;
        }

        mine.style.position = "absolute";
        mine.style.inset = "0 0 auto 0";
        mine.style.zIndex = "3";
        mine.style.height = `${firstHeight}px`;

        let start = null;
        const frame = (now) => {
            if (!backdrop.isConnected) {
                doneTurn();
                return;
            }
            start ??= now;
            const p = easeInOut(clamp((now - start) / TURN_MS));
            mine.style.transform = `translate(${-112 * p}%,${-18 * Math.sin(p * Math.PI)}px) rotate(${-7 * p}deg)`;
            mine.style.opacity = String(1 - span(p, 0.75, 1));
            corp.style.transform = `scale(${0.965 + 0.035 * p})`;
            if (p < 1) {
                window.requestAnimationFrame(frame);
            } else {
                finishTurn();
            }
        };
        window.requestAnimationFrame(frame);
    };

    const cleanupListeners = () => {
        document.removeEventListener("keydown", onKeydown, true);
    };

    const controller = createAnnualReviewController({
        hasSecond: Boolean(corp),
        replay,
        onTurn: turnToSecond,
        onFinish: () => {
            cleanupListeners();
            submitFinalForm();
        },
        onClose: () => {
            cleanupListeners();
            onClose?.();
        }
    });

    const onKeydown = (event) => {
        if (!backdrop.isConnected || backdrop.hidden || (backdrop.tagName === "DIALOG" && !backdrop.open)) return;
        // 다른 창이나 장면이 위에 떠 있으면 결산이 Enter를 가로채지 않는다.
        const top = document.elementFromPoint(window.innerWidth / 2, window.innerHeight / 2);
        if (top && !backdrop.contains(top)) return;
        controller.handleKeydown(event);
    };
    document.addEventListener("keydown", onKeydown, true);
    backdrop.addEventListener("close", cleanupListeners, { once: true });

    mine.querySelector("[data-annual-next]")?.addEventListener("click", (event) => {
        event.stopPropagation();
        controller.advance();
    });
    win.querySelectorAll("[data-annual-close]").forEach((btn) => {
        btn.addEventListener("click", (event) => {
            event.stopPropagation();
            controller.advance();
        });
    });
    win.querySelectorAll("form.annual-report-actions").forEach((form) => {
        form.addEventListener("submit", () => {
            cleanupListeners();
        });
    });

    await playSheet(mine, "mine");
}
