import { reducedMotion } from "./scene-kit.js?v=1";
import { waitForUnblocked } from "./effect-gate.js?v=1";
import { isFrontPage } from "./front-page.js?v=1";
import { formatCompanyCash, isCompanyStageActive, markPlayedOnce, shouldPlayOnce, waitForFrontScreen } from "./company-settlement-fx.js";

/*
 * 4번: 비서에게 맡긴 결과 카드 연출.
 * - "비서에게 맡기기" 탭을 실제로 열었을 때, 같은 달에 한 번만 재생한다.
 * - 화면 상단의 법인 현금 숫자는 건드리지 않고, 카드 바닥의 "이번 달 쓴 돈" 합계만 올린다.
 * - 카드를 누르면 즉시 끝나고, 설정(pref.settlementFx)을 끄거나 움직임 줄이기면 결과만 바로 보여 준다.
 */

const FX_PREF_KEY = "buildingStory.pref.settlementFx";
const SEEN_PREFIX = "buildingStory.companyDelegationSeen.";
const SCROLL_KEY = "buildingStory.delegateScrollY";

function setupDelegationScrollPreserve() {
    try {
        const saved = window.sessionStorage.getItem(SCROLL_KEY);
        if (saved !== null) {
            window.sessionStorage.removeItem(SCROLL_KEY);
            const y = Number(saved);
            if (Number.isFinite(y) && y > 0) {
                window.requestAnimationFrame(() => window.scrollTo(0, y));
            }
        }
    } catch {}

    const forms = document.querySelectorAll(
        'form[action="/companies/departments/autonomous"], form[action="/companies/departments/delegation-priority"]'
    );
    forms.forEach((form) => {
        if (form.dataset.dgScrollBound === "1") return;
        form.dataset.dgScrollBound = "1";
        form.addEventListener("submit", () => {
            try {
                window.sessionStorage.setItem(SCROLL_KEY, String(window.scrollY || 0));
            } catch {}
        });
    });
}

function playerKey() {
    return document.body?.dataset?.shortcutPlayer || document.body?.dataset?.achievementPlayer || "default";
}

function isFxEnabled() {
    try {
        return window.localStorage.getItem(FX_PREF_KEY) !== "off";
    } catch {
        return true;
    }
}

function isReportVisible(reportEl) {
    if (!reportEl || !reportEl.isConnected) return false;
    let cur = reportEl;
    while (cur && cur !== document.body) {
        if (cur.hidden) return false;
        cur = cur.parentElement;
    }
    return reportEl.getBoundingClientRect().width > 0;
}

export function setupDelegationReport({ hasBlockingOverlay, playSfx } = {}) {
    setupDelegationScrollPreserve();
    const reportEl = document.querySelector("[data-dg-report]");
    if (!reportEl) return;
    if (reportEl.dataset.playEnabled !== "true") return;

    const reportKey = reportEl.dataset.reportKey || "";
    const storageKey = `${SEEN_PREFIX}${playerKey()}`;
    if (!shouldPlayOnce(window.localStorage, storageKey, reportKey)) return;

    let started = false;
    let observer = null;
    const panel = reportEl.closest("[data-company-panel]") || reportEl.parentElement;

    const attachObserver = () => {
        if (observer || !panel || typeof MutationObserver !== "function") return;
        observer = new MutationObserver(() => {
            if (isReportVisible(reportEl)) {
                tryStart();
            }
        });
        observer.observe(panel, { attributes: true, attributeFilter: ["hidden"] });
    };

    const tryStart = async () => {
        if (started || !isReportVisible(reportEl)) return;
        // 설정이나 움직임 줄이기가 중간에 바뀌었을 수 있으므로 시작 시점에 다시 확인한다.
        if (!isFxEnabled() || reducedMotion()) return;
        started = true;
        reportEl.classList.add("is-waiting");
        observer?.disconnect();
        observer = null;

        await waitForFrontScreen();
        const isAborted = () => !reportEl.isConnected || !isFrontPage();
        const isBlocked = () => (typeof hasBlockingOverlay === "function" && hasBlockingOverlay()) || isCompanyStageActive();
        const ready = await waitForUnblocked({ isBlocked, isAborted });
        reportEl.classList.remove("is-waiting");
        if (!ready || isAborted() || !isReportVisible(reportEl) || !isFxEnabled() || reducedMotion()) {
            // 대기 중 탭이 닫히거나 프레임이 물러난 경우, 다음 번 탭을 열 때 다시 시도할 수 있게 복원한다.
            started = false;
            if (reportEl.isConnected && shouldPlayOnce(window.localStorage, storageKey, reportKey)) {
                attachObserver();
            }
            return;
        }
        if (!shouldPlayOnce(window.localStorage, storageKey, reportKey)) return;

        markPlayedOnce(window.localStorage, storageKey, reportKey);
        playReport(reportEl, playSfx);
    };

    if (isReportVisible(reportEl)) {
        tryStart();
        return;
    }

    attachObserver();
}

function playReport(reportEl, playSfx) {
    let canvas = reportEl.querySelector("[data-dg-canvas]");
    if (!canvas) {
        canvas = document.createElement("canvas");
        canvas.className = "dg-report-fx";
        canvas.setAttribute("data-dg-canvas", "");
        canvas.setAttribute("aria-hidden", "true");
        reportEl.prepend(canvas);
    }
    const ctx = canvas?.getContext("2d");
    const items = [...reportEl.querySelectorAll(".dg-item")];
    const footEl = reportEl.querySelector(".dg-report-foot");
    const totalEl = reportEl.querySelector("[data-dg-total]");
    const totalAmount = Number(reportEl.dataset.totalSpent || 0);
    const finalTotalText = totalEl ? totalEl.textContent : "";

    let timers = [];
    let particles = [];
    let rafId = 0;
    let playing = true;

    const clearCanvas = () => {
        if (ctx && canvas) ctx.clearRect(0, 0, canvas.width, canvas.height);
    };

    const resizeCanvas = () => {
        if (!canvas || !ctx) return;
        const rect = reportEl.getBoundingClientRect();
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        canvas.width = Math.max(1, Math.round(rect.width * dpr));
        canvas.height = Math.max(1, Math.round(rect.height * dpr));
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    const cssVar = (name) => getComputedStyle(reportEl).getPropertyValue(name).trim() || "#7fd1a5";

    let lastTs = 0;
    const ensureLoop = () => {
        if (rafId || !ctx) return;
        lastTs = performance.now();
        const tick = (now) => {
            const dt = Math.min(40, now - lastTs);
            lastTs = now;
            clearCanvas();
            let alive = false;
            for (const p of particles) {
                p.life += dt;
                if (p.life >= p.max) continue;
                alive = true;
                const t = p.life / p.max;
                p.x += (p.vx * dt) / 1000;
                p.y += (p.vy * dt) / 1000;
                p.vx *= 0.94;
                p.vy *= 0.94;
                ctx.globalAlpha = (1 - t) * 0.85;
                ctx.fillStyle = p.color;
                ctx.beginPath();
                ctx.arc(p.x, p.y, p.r * (1 - t * 0.4), 0, Math.PI * 2);
                ctx.fill();
            }
            ctx.globalAlpha = 1;
            if (alive) {
                rafId = window.requestAnimationFrame(tick);
            } else {
                rafId = 0;
                particles = [];
                clearCanvas();
            }
        };
        rafId = window.requestAnimationFrame(tick);
    };

    const spawnSpark = (el, color) => {
        if (!el || !ctx) return;
        resizeCanvas();
        const base = reportEl.getBoundingClientRect();
        const r = el.getBoundingClientRect();
        if (!r.width) return;
        const cx = r.left - base.left + r.width / 2;
        const cy = r.top - base.top + r.height / 2;
        for (let i = 0; i < 10; i++) {
            const a = (Math.PI * 2 * i) / 10 + (Math.random() - 0.5) * 0.35;
            const spd = 28 + Math.random() * 44;
            particles.push({
                x: cx, y: cy,
                vx: Math.cos(a) * spd,
                vy: Math.sin(a) * spd - 8,
                r: 1.8 + Math.random() * 1.8,
                life: 0,
                max: 420 + Math.random() * 180,
                color
            });
        }
        ensureLoop();
    };

    const finishImmediately = () => {
        if (!playing) return;
        playing = false;
        timers.forEach(clearTimeout);
        timers = [];
        if (rafId) {
            window.cancelAnimationFrame(rafId);
            rafId = 0;
        }
        particles = [];
        clearCanvas();
        reportEl.classList.remove("is-animating");
        items.forEach((li) => {
            li.classList.add("is-shown");
            if (li.classList.contains("is-ran")) li.classList.add("is-checked");
            li.classList.remove("is-flash");
        });
        footEl?.classList.add("is-shown");
        if (totalEl) totalEl.textContent = finalTotalText;
        reportEl.removeEventListener("click", finishImmediately);
    };

    reportEl.classList.add("is-animating");
    items.forEach((li) => li.classList.remove("is-shown", "is-checked", "is-flash"));
    footEl?.classList.remove("is-shown");
    if (totalEl && totalAmount > 0) {
        totalEl.textContent = "0원";
    }
    reportEl.addEventListener("click", finishImmediately);

    let delay = 120;
    items.forEach((li) => {
        if (li.classList.contains("is-ran")) {
            timers.push(window.setTimeout(() => {
                if (!playing) return;
                li.classList.add("is-shown", "is-flash");
                timers.push(window.setTimeout(() => {
                    if (!playing) return;
                    li.classList.add("is-checked");
                    spawnSpark(li.querySelector(".dg-mark"), cssVar("--company-green"));
                    if (typeof playSfx === "function") playSfx("ui-click");
                }, 120));
                timers.push(window.setTimeout(() => li.classList.remove("is-flash"), 500));
            }, delay));
            delay += 480;
        } else {
            timers.push(window.setTimeout(() => {
                if (!playing) return;
                li.classList.add("is-shown");
            }, delay));
            delay += 200;
        }
    });

    timers.push(window.setTimeout(() => {
        if (!playing) return;
        footEl?.classList.add("is-shown");
        if (totalEl && totalAmount > 0) {
            const start = performance.now();
            const dur = 440;
            const step = (now) => {
                if (!playing) return;
                const t = Math.min(1, (now - start) / dur);
                const eased = 1 - Math.pow(1 - t, 3);
                const val = Math.round(totalAmount * eased);
                totalEl.textContent = t >= 1 ? finalTotalText : (val > 0 ? `-${formatCompanyCash(val)}` : "0원");
                if (t < 1) window.requestAnimationFrame(step);
            };
            window.requestAnimationFrame(step);
            spawnSpark(totalEl, cssVar("--company-orange"));
            if (typeof playSfx === "function") playSfx("cash-small");
        }
    }, delay + 60));

    timers.push(window.setTimeout(() => {
        playing = false;
        reportEl.classList.remove("is-animating");
        if (totalEl) totalEl.textContent = finalTotalText;
        reportEl.removeEventListener("click", finishImmediately);
    }, delay + 580));
}
