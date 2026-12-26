import { playCashGainSound, playCashLossSound } from "./game-audio.js?v=14";
import { createCityWeatherRenderer, seasonForMonth } from "./city-weather.js?v=1";

/*
 * 도시 그림 위의 계절별 앰비언트 파티클(겨울 눈 · 봄 벚꽃 · 여름 빛망울 · 가을 낙엽)과
 * 모바일 게임 감성의 현금 증감 카운트업 + 스프링 팝업 + 반짝임 버스트 연출을 담당한다.
 */

const PREF_SEASON_BACKDROP = "buildingStory.pref.seasonBackdrop";
const PREF_CASH_FX = "buildingStory.pref.cashFx";
const PREF_NEWS_TICKER = "buildingStory.pref.newsTicker";

function syncNewsTickerVisibility() {
    const ticker = document.querySelector("[data-news-ticker]");
    if (!ticker) return;
    ticker.hidden = !isPrefEnabled(PREF_NEWS_TICKER);
}

function isPrefEnabled(key) {
    try {
        return window.localStorage.getItem(key) !== "off";
    } catch {
        return true;
    }
}

function mountSeasonCanvas(canvas, month) {
    if (!canvas || !(canvas instanceof HTMLCanvasElement)) {
        return;
    }
    if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) {
        return;
    }
    const ctx = canvas.getContext("2d");
    if (!ctx) {
        return;
    }

    const season = seasonForMonth(month);
    const count = season === "winter" ? 28 : (season === "summer" ? 52 : 44);
    const weather = createCityWeatherRenderer(canvas, canvas.closest(".city-hero-header"));

    let width = 0;
    let height = 0;
    let dpr = 1;

    function resize() {
        const rect = canvas.getBoundingClientRect();
        width = Math.max(1, Math.floor(rect.width));
        height = Math.max(1, Math.floor(rect.height));
        dpr = Math.min(window.devicePixelRatio || 1, 2);
        canvas.width = Math.floor(width * dpr);
        canvas.height = Math.floor(height * dpr);
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        weather.resize(width, height);
    }

    resize();
    window.addEventListener("resize", resize);

    function createParticle(randomY = false) {
        const depth = 0.5 + Math.random() * 0.75;
        if (season === "winter") {
            return {
                x: Math.random() * width,
                y: randomY ? Math.random() * height : -12,
                r: (1.2 + Math.random() * 1.9) * depth,
                vy: (0.28 + Math.random() * 0.42) * depth,
                vx: (0.10 + Math.random() * 0.24) * depth,
                phase: Math.random() * Math.PI * 2,
                sway: 0.26 + Math.random() * 0.36,
                alpha: 0.34 + Math.random() * 0.38
            };
        }
        if (season === "spring") {
            return {
                x: Math.random() * width,
                y: randomY ? Math.random() * height : -12,
                r: (3.2 + Math.random() * 2.8) * depth * 1.05,
                vy: (0.4 + Math.random() * 0.46) * depth,
                vx: (0.36 + Math.random() * 0.48) * depth,
                angle: Math.random() * Math.PI * 2,
                spin: (Math.random() - 0.5) * 0.04,
                phase: Math.random() * Math.PI * 2,
                alpha: 0.5 + Math.random() * 0.42
            };
        }
        if (season === "autumn") {
            const colors = ["#d88828", "#c85b28", "#b23c20", "#dfa83e", "#c9702c"];
            return {
                x: Math.random() * width,
                y: randomY ? Math.random() * height : -12,
                r: (3.4 + Math.random() * 2.8) * depth * 1.05,
                vy: (0.42 + Math.random() * 0.46) * depth,
                vx: (0.3 + Math.random() * 0.42) * depth,
                angle: Math.random() * Math.PI * 2,
                spin: (Math.random() - 0.5) * 0.036,
                phase: Math.random() * Math.PI * 2,
                color: colors[Math.floor(Math.random() * colors.length)],
                alpha: 0.52 + Math.random() * 0.42
            };
        }
        return {
            x: Math.random() * width,
            y: randomY ? Math.random() * height : height + 12,
            r: (2.0 + Math.random() * 3.0) * depth * 1.05,
            vy: -(0.22 + Math.random() * 0.36) * depth,
            vx: (Math.random() - 0.5) * 0.22,
            phase: Math.random() * Math.PI * 2,
            hue: Math.random() < 0.72 ? "gold" : "mint",
            alpha: 0.42 + Math.random() * 0.48
        };
    }

    const stateKey = `buildingStory.seasonParticles.hero.${season}`;
    let particles = null;
    try {
        const raw = window.sessionStorage.getItem(stateKey);
        if (raw) {
            const parsed = JSON.parse(raw);
            if (parsed && Array.isArray(parsed.list) && parsed.list.length === count && (Date.now() - parsed.ts) < 15000) {
                const elapsedFrames = Math.min(40, Math.max(0, (Date.now() - parsed.ts) / 16.67));
                particles = parsed.list.map((p) => ({
                    ...p,
                    x: p.x + (p.vx || 0) * elapsedFrames,
                    y: p.y + (p.vy || 0) * elapsedFrames
                }));
            }
        }
    } catch {}
    if (!particles) {
        particles = Array.from({ length: count }, () => createParticle(true));
    }

    const saveParticles = () => {
        try {
            window.sessionStorage.setItem(stateKey, JSON.stringify({ ts: Date.now(), list: particles }));
        } catch {}
    };
    window.addEventListener("pagehide", saveParticles);
    window.addEventListener("beforeunload", saveParticles);

    let rafId = 0;

    function tick(timeMs) {
        const enabled = isPrefEnabled(PREF_SEASON_BACKDROP);
        canvas.hidden = !enabled;
        if (!enabled || document.hidden || window.frameElement?.classList.contains("is-back")) {
            rafId = window.requestAnimationFrame(tick);
            return;
        }
        const t = timeMs * 0.001;
        ctx.clearRect(0, 0, width, height);

        const seasonScale = weather.step(ctx, timeMs);
        if (seasonScale < 0.02) {
            rafId = window.requestAnimationFrame(tick);
            return;
        }

        for (let i = 0; i < particles.length; i++) {
            const p = particles[i];
            if (season === "winter") {
                p.y += p.vy;
                p.x += p.vx + Math.sin(t * 1.1 + p.phase) * p.sway;
                if (p.y > height + 14 || p.x > width + 14) {
                    particles[i] = createParticle(false);
                    continue;
                }
                const a = p.alpha * seasonScale;
                const grad = ctx.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.r * 2.3);
                grad.addColorStop(0, `rgba(255, 253, 248, ${a})`);
                grad.addColorStop(0.5, `rgba(218, 234, 255, ${a * 0.5})`);
                grad.addColorStop(1, "rgba(218, 234, 255, 0)");
                ctx.fillStyle = grad;
                ctx.beginPath();
                ctx.arc(p.x, p.y, p.r * 2.3, 0, Math.PI * 2);
                ctx.fill();
            } else if (season === "spring") {
                p.y += p.vy;
                p.x += p.vx + Math.sin(t * 1.3 + p.phase) * 0.46;
                p.angle += p.spin;
                if (p.y > height + 14 || p.x > width + 14) {
                    particles[i] = createParticle(false);
                    continue;
                }
                ctx.save();
                ctx.translate(p.x, p.y);
                ctx.rotate(p.angle);
                ctx.globalAlpha = p.alpha * seasonScale;
                ctx.fillStyle = "rgb(255, 210, 226)";
                ctx.beginPath();
                ctx.ellipse(0, 0, p.r, p.r * 0.54, 0, 0, Math.PI * 2);
                ctx.fill();
                ctx.restore();
            } else if (season === "autumn") {
                p.y += p.vy;
                p.x += p.vx + Math.sin(t * 1.0 + p.phase) * 0.48;
                p.angle += p.spin;
                if (p.y > height + 14 || p.x > width + 14) {
                    particles[i] = createParticle(false);
                    continue;
                }
                ctx.save();
                ctx.translate(p.x, p.y);
                ctx.rotate(p.angle);
                ctx.globalAlpha = p.alpha * seasonScale;
                ctx.fillStyle = p.color;
                ctx.beginPath();
                ctx.moveTo(-p.r, 0);
                ctx.quadraticCurveTo(0, -p.r * 0.72, p.r, 0);
                ctx.quadraticCurveTo(0, p.r * 0.72, -p.r, 0);
                ctx.fill();
                ctx.restore();
            } else {
                p.y += p.vy;
                p.x += p.vx + Math.sin(t * 0.9 + p.phase) * 0.22;
                if (p.y < -14 || p.x < -14 || p.x > width + 14) {
                    particles[i] = createParticle(false);
                    continue;
                }
                const pulse = 0.65 + 0.35 * Math.sin(t * 2.2 + p.phase);
                const a = Math.min(0.95, p.alpha * pulse) * seasonScale;
                const grad = ctx.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.r * 2.6);
                if (p.hue === "mint") {
                    grad.addColorStop(0, `rgba(176, 242, 224, ${a})`);
                    grad.addColorStop(0.45, `rgba(116, 214, 192, ${a * 0.42})`);
                    grad.addColorStop(1, "rgba(116, 214, 192, 0)");
                } else {
                    grad.addColorStop(0, `rgba(255, 228, 152, ${a})`);
                    grad.addColorStop(0.45, `rgba(232, 186, 98, ${a * 0.44})`);
                    grad.addColorStop(1, "rgba(232, 186, 98, 0)");
                }
                ctx.fillStyle = grad;
                ctx.beginPath();
                ctx.arc(p.x, p.y, p.r * 2.6, 0, Math.PI * 2);
                ctx.fill();
            }
        }
        rafId = window.requestAnimationFrame(tick);
    }

    rafId = window.requestAnimationFrame(tick);
    window.addEventListener("buildingStory:settingsChanged", () => {
        const enabled = isPrefEnabled(PREF_SEASON_BACKDROP);
        canvas.hidden = !enabled;
        if (!enabled) {
            ctx.clearRect(0, 0, width, height);
        } else {
            resize();
        }
    });
    window.addEventListener("pagehide", () => window.cancelAnimationFrame(rafId));
}

function formatSignedManWon(diffAmount) {
    const rounded = Math.round(Number(diffAmount || 0));
    if (rounded === 0) return "±0원";
    const sign = rounded > 0 ? "+" : "-";
    const abs = Math.abs(rounded);
    const eok = Math.floor(abs / 100_000_000);
    const man = Math.floor((abs % 100_000_000) / 10_000);
    const won = abs % 10_000;
    if (eok > 0) {
        return `${sign}${eok}억${man > 0 ? `${man.toLocaleString("ko-KR")}만` : ""}원`;
    }
    if (man > 0) {
        return `${sign}${man.toLocaleString("ko-KR")}만원`;
    }
    return `${sign}${won.toLocaleString("ko-KR")}원`;
}

function setupRentAdjustPreviews() {
    document.querySelectorAll("[data-rent-adjust-box]").forEach((box) => {
        const buildingId = box.dataset.buildingId || "";
        const draftKey = buildingId ? `buildingStory.rentAdjustDraft.${buildingId}` : "";
        const currentPct = Number(box.dataset.currentPct || 0);
        const contractPct = Number(box.dataset.contractPct || currentPct);
        const baseNetAmount = Number(box.dataset.baseNetAmount || 0);
        const hasDeposit = box.dataset.hasDeposit === "true";
        const occupied = box.dataset.occupied === "true";
        const cityMoveIn = parseFloat(String(box.dataset.cityMovein || "35").replace("%", "")) || 35;
        const hiddenInput = box.querySelector("[data-rent-hidden-input]");
        const previewEl = box.querySelector("[data-rent-preview]");
        const applyBtn = box.querySelector("[data-rent-apply-btn]");
        const applyForm = box.querySelector(".rent-apply-bar");
        const pills = [...box.querySelectorAll("[data-rent-pill-value]")];

        function selectPill(pill, { persist = true } = {}) {
            if (!pill || pill.disabled) return;
            const targetPct = Number(pill.dataset.rentPillValue);
            pills.forEach((p) => p.classList.toggle("is-pending", Number(p.dataset.rentPillValue) === targetPct && targetPct !== currentPct));
            if (hiddenInput) hiddenInput.value = String(targetPct);
            if (applyBtn) applyBtn.disabled = targetPct === currentPct;
            if (persist && draftKey) {
                try {
                    if (targetPct === currentPct) window.sessionStorage.removeItem(draftKey);
                    else window.sessionStorage.setItem(draftKey, String(targetPct));
                } catch {}
            }
            if (!previewEl) return;

            const moveInMod = targetPct < 0 ? (-targetPct / 5) * 4 : -(targetPct / 5) * 3;
            const moveOutMod = targetPct < 0 ? -((-targetPct / 5) * 2) : Math.round((targetPct / 5) * 2.5);
            const effMoveIn = Math.max(0, Math.min(100, Math.round(cityMoveIn + moveInMod)));
            const signPct = targetPct > 0 ? `+${targetPct}%` : `${targetPct}%`;
            const signIn = moveInMod > 0 ? `+${moveInMod}%p` : `${moveInMod}%p`;
            const signOut = moveOutMod > 0 ? `+${moveOutMod}%p` : `${moveOutMod}%p`;

            let warn = "";
            const delta = targetPct - currentPct;
            const effectiveRise = Math.max(delta, targetPct - contractPct);
            if (occupied && delta > 0 && effectiveRise >= 10) {
                const risk = effectiveRise >= 20 ? 65 : (effectiveRise >= 15 ? 45 : 25);
                warn = ` · ${hasDeposit ? "퇴거 예고" : "즉시 퇴거"} 위험 ${risk}%`;
                previewEl.classList.add("is-warn");
            } else {
                previewEl.classList.remove("is-warn");
            }
            const pillNetAmount = Number(pill.dataset.netAmount || 0);
            const netDiffText = formatSignedManWon(pillNetAmount - baseNetAmount);
            previewEl.textContent = `${signPct} 선택 · 0% 대비 실수령 ${netDiffText} · 입주 ${effMoveIn}%(${signIn}) · 퇴거(${signOut})${warn}`;
        }

        pills.forEach((pill) => {
            pill.addEventListener("click", () => selectPill(pill, { persist: true }));
        });

        applyForm?.addEventListener("submit", () => {
            if (!draftKey) return;
            try { window.sessionStorage.removeItem(draftKey); } catch {}
        });

        if (draftKey) {
            try {
                const saved = window.sessionStorage.getItem(draftKey);
                if (saved !== null) {
                    const savedPct = Number(saved);
                    if (savedPct === currentPct) {
                        window.sessionStorage.removeItem(draftKey);
                    } else {
                        const targetPill = pills.find((p) => Number(p.dataset.rentPillValue) === savedPct);
                        if (targetPill && !targetPill.disabled) {
                            selectPill(targetPill, { persist: false });
                        }
                    }
                }
            } catch {}
        }
    });
}

export function setupSeasonAmbientCanvas() {
    syncNewsTickerVisibility();
    setupRentAdjustPreviews();
    window.addEventListener("buildingStory:settingsChanged", syncNewsTickerVisibility);
    const heroCanvas = document.querySelector("[data-season-canvas]");
    if (heroCanvas) {
        mountSeasonCanvas(heroCanvas, Number(heroCanvas.dataset.gameMonth || 1));
    }
}

function formatKoreanMoney(amount) {
    const sign = amount < 0 ? "-" : "";
    const abs = Math.abs(Math.trunc(amount));
    const jo = Math.floor(abs / 1000000000000);
    const eok = Math.floor((abs % 1000000000000) / 100000000);
    const man = Math.floor((abs % 100000000) / 10000);
    if (jo > 0 && eok > 0) return `${sign}${jo.toLocaleString("ko-KR")}조${eok.toLocaleString("ko-KR")}억원`;
    if (jo > 0) return `${sign}${jo.toLocaleString("ko-KR")}조원`;
    if (eok > 0 && man > 0) return `${sign}${eok.toLocaleString("ko-KR")}억${man.toLocaleString("ko-KR")}만원`;
    if (eok > 0) return `${sign}${eok.toLocaleString("ko-KR")}억원`;
    if (man > 0) return `${sign}${man.toLocaleString("ko-KR")}만원`;
    return `${sign}${abs.toLocaleString("ko-KR")}원`;
}

/** 상단 현금 칸의 표기(4152억8218만원)와 같게 쉼표 없이 적는다. */
export const cashText = (amount) => formatKoreanMoney(amount).replaceAll(",", "");

function animateCashRollup(el, fromValue, toValue, finalText) {
    const duration = 560;
    const start = performance.now();
    function frame(now) {
        const progress = Math.min(1, (now - start) / duration);
        const eased = 1 - Math.pow(1 - progress, 3);
        const current = Math.round(fromValue + (toValue - fromValue) * eased);
        el.textContent = progress >= 1 ? finalText : cashText(current);
        if (progress < 1) {
            window.requestAnimationFrame(frame);
        }
    }
    window.requestAnimationFrame(frame);
}

/** 지난번에 본 뒤로 현금이 얼마에서 얼마로 바뀌었는지. 아직 보여 주지 않은 변화가 없으면 null. */
export function pendingCashChange() {
    const el = document.getElementById("cashValue");
    if (!el?.dataset.cashRaw || !isPrefEnabled(PREF_CASH_FX)) return null;
    const player = document.body.dataset.achievementPlayer || "default";
    let raw = null;
    try { raw = window.sessionStorage.getItem(`buildingStory.lastCash.${player}`); } catch {}
    const [previous, current] = [Number(raw), Number(el.dataset.cashRaw)];
    return raw === null || !Number.isFinite(previous) || previous === current ? null : { el, previous, current };
}

/** 처음 본 금액은 창이 열려 있어도 바로 적어 둔다. 그래야 그 창에서 오간 돈을 창이 닫힌 뒤 보여 줄 수 있다. */
export function rememberFirstCash() {
    const raw = document.getElementById("cashValue")?.dataset.cashRaw;
    const key = `buildingStory.lastCash.${document.body.dataset.achievementPlayer || "default"}`;
    try { if (raw && window.sessionStorage.getItem(key) === null) window.sessionStorage.setItem(key, raw); } catch {}
}

/** counted면 숫자를 이미 다 올렸으므로(월세 받는 날) 다시 세지 않는다. quiet면 소리와 화면 가장자리 물들임 없이 숫자만 바꾼다(매매 장면이 이미 알린 거래). borrowed면 들어온 돈이 빚이므로 축하하지 않는다. */
export async function setupCashDeltaFeedback({ quiet = false, borrowed = false, counted = false, isBlocked, waitReady } = {}) {
    const cashEl = document.getElementById("cashValue");
    if (!cashEl || !cashEl.dataset.cashRaw) {
        return;
    }
    if (typeof isBlocked === "function" && isBlocked()) {
        if (typeof waitReady !== "function") return;
        const ok = await waitReady();
        if (!ok || isBlocked()) return;
    }
    if (!cashEl.isConnected) return;
    const playerId = document.body.dataset.achievementPlayer || "default";
    const key = `buildingStory.lastCash.${playerId}`;
    const current = Number(cashEl.dataset.cashRaw);
    if (!Number.isFinite(current)) {
        return;
    }

    let previous = null;
    try {
        const raw = window.sessionStorage.getItem(key);
        if (raw !== null) previous = Number(raw);
        window.sessionStorage.setItem(key, String(current));
    } catch {
        return;
    }

    if (previous === null || !Number.isFinite(previous) || previous === current) {
        return;
    }
    if (!isPrefEnabled(PREF_CASH_FX)) {
        return;
    }
    const delta = current - previous;
    const isGain = delta > 0;
    if (isGain && borrowed) quiet = true;
    if (!quiet) {
        if (isGain) playCashGainSound(delta);
        else playCashLossSound();
    }
    if (!quiet && !window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) {
        // 화면 가장자리가 한 번 물드는 임팩트. 어떤 거래든 현금이 변하면 같은 방식으로 피드백한다.
        const edgeClass = isGain ? "cash-edge-gain" : "cash-edge-loss";
        document.body.classList.remove("cash-edge-gain", "cash-edge-loss");
        document.body.classList.add(edgeClass);
        window.setTimeout(() => document.body.classList.remove(edgeClass), 820);
    }
    const card = cashEl.closest(".status-card");
    if (!card) {
        return;
    }

    const finalText = cashEl.textContent;
    if (!counted && !window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) {
        animateCashRollup(cashEl, previous, current, finalText);
    }

    card.classList.add("cash-card-relative", isGain ? "cash-card-pulse-gain" : "cash-card-pulse-loss");
    const badge = document.createElement("span");
    badge.className = `cash-delta-float ${isGain ? "gain" : "loss"}`;
    badge.textContent = (isGain ? "+" : "") + formatKoreanMoney(delta);
    badge.setAttribute("aria-hidden", "true");
    card.appendChild(badge);

    if (isGain && !borrowed && !counted) {
        // 모바일 게임 감성의 뾰롱뾰롱 샴페인 골드 스파클 6개 발산
        const angles = [-135, -105, -75, -45, -155, -25];
        angles.forEach((deg, idx) => {
            const spark = document.createElement("i");
            spark.className = "cash-sparkle";
            const rad = (deg * Math.PI) / 180;
            const dist = 26 + (idx % 3) * 12;
            spark.style.setProperty("--sx", `${Math.round(Math.cos(rad) * dist)}px`);
            spark.style.setProperty("--sy", `${Math.round(Math.sin(rad) * dist)}px`);
            spark.style.animationDelay = `${idx * 45}ms`;
            spark.setAttribute("aria-hidden", "true");
            card.appendChild(spark);
            window.setTimeout(() => spark.remove(), 900);
        });
    }

    cashEl.classList.add(isGain ? "cash-flash-gain" : "cash-flash-loss");
    window.setTimeout(() => {
        badge.remove();
        cashEl.classList.remove("cash-flash-gain", "cash-flash-loss");
        card.classList.remove("cash-card-pulse-gain", "cash-card-pulse-loss");
    }, 2100);
}
