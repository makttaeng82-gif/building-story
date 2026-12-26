import { playSfx } from "./game-audio.js?v=14";

/*
 * 첫 이야기(/story) 한 장씩 넘기기 컨트롤러.
 *
 * - 처음 열었을 때는 소리를 내지 않고, 사용자가 한 번 이상 조작한 뒤에만 기존 효과음을 재생한다.
 * - 클릭·Enter·Space·오른쪽 화살표로 다음 장으로 넘기고, 왼쪽 화살표·이전 버튼으로 돌아간다.
 * - 건너뛰기는 마지막 장(4/4)으로만 이동하며 시작(POST /story/complete)을 자동으로 보내지 않는다.
 * - 마지막 장으로 막 넘어온 직후(450ms)에는 연타 클릭·키 입력이 시작 버튼에 닿지 않게 막는다.
 */
const START_GUARD_MS = 450;

const root = document.querySelector("[data-story-scene]");
if (root) {
    const slides = [...root.querySelectorAll("[data-story-slide]")];
    const dots = [...root.querySelectorAll("[data-story-dot]")];
    const counter = root.querySelector("[data-story-counter]");
    const skipBtn = root.querySelector("[data-story-skip]");
    const prevBtn = root.querySelector("[data-story-prev]");
    const nextBtn = root.querySelector("[data-story-next]");
    const hint = root.querySelector("[data-story-hint]");
    const startForm = root.querySelector("[data-story-start-form]");
    const startBtn = root.querySelector("[data-story-start]");
    const total = slides.length;
    const lastIndex = total - 1;

    let current = 0;
    let lastSlideEnteredAt = 0;

    function render(index, { sound = null, focusControl = false } = {}) {
        const clamped = Math.max(0, Math.min(lastIndex, index));
        const moved = clamped !== current;
        current = clamped;
        root.dataset.slide = String(current);

        slides.forEach((slide, idx) => {
            const active = idx === current;
            slide.classList.toggle("is-active", active);
            slide.setAttribute("aria-hidden", active ? "false" : "true");
        });

        dots.forEach((dot, idx) => {
            dot.classList.toggle("is-active", idx === current);
            dot.classList.toggle("is-past", idx < current);
        });

        if (counter) {
            counter.textContent = `${current + 1} / ${total}`;
        }

        const isFirst = current === 0;
        const isLast = current === lastIndex;

        if (prevBtn) prevBtn.disabled = isFirst;
        if (nextBtn) nextBtn.hidden = isLast;
        if (skipBtn) skipBtn.hidden = isLast;
        if (startForm) startForm.hidden = !isLast;
        if (hint) {
            hint.textContent = isLast
                ? "열쇠를 받아 첫 건물을 시작하세요"
                : "화면 클릭 · Enter · 방향키로 넘기기";
        }

        if (isLast && moved) {
            lastSlideEnteredAt = performance.now();
        }
        if (sound && moved) {
            playSfx(...sound);
        }
        if (focusControl) {
            if (isLast) {
                startBtn?.focus({ preventScroll: true });
            } else {
                nextBtn?.focus({ preventScroll: true });
            }
        }
    }

    function goNext() {
        if (current >= lastIndex) return;
        const nextIndex = current + 1;
        const sound = nextIndex === lastIndex ? ["deal-keys", 0.55] : ["deal-paper", 0.42];
        render(nextIndex, { sound });
    }

    function goPrev() {
        if (current <= 0) return;
        render(current - 1, { sound: ["ui-click", 0.35] });
    }

    function skipToLast() {
        if (current >= lastIndex) return;
        render(lastIndex, { sound: ["deal-keys", 0.55], focusControl: true });
    }

    function isStartGuarded() {
        return performance.now() - lastSlideEnteredAt < START_GUARD_MS;
    }

    root.dataset.storyInteractive = "true";
    render(0);

    nextBtn?.addEventListener("click", (event) => {
        event.stopPropagation();
        goNext();
    });

    prevBtn?.addEventListener("click", (event) => {
        event.stopPropagation();
        goPrev();
    });

    skipBtn?.addEventListener("click", (event) => {
        event.stopPropagation();
        skipToLast();
    });

    // 마지막 장에 막 도달한 직후의 연타 클릭·엔터가 시작 제출로 이어지지 않게 막는다.
    startBtn?.addEventListener("click", (event) => {
        if (isStartGuarded()) {
            event.preventDefault();
            event.stopPropagation();
        }
    });

    startForm?.addEventListener("submit", (event) => {
        if (current !== lastIndex || isStartGuarded()) {
            event.preventDefault();
            event.stopPropagation();
        }
    });

    // 슬라이드 영역 클릭 시 다음 장으로 넘긴다(마지막 장에서는 아무것도 제출하지 않는다).
    root.addEventListener("click", (event) => {
        if (current >= lastIndex) return;
        if (event.target.closest("button, a, form")) return;
        goNext();
    });

    document.addEventListener("keydown", (event) => {
        if (event.altKey || event.ctrlKey || event.metaKey) return;
        if (event.key === "ArrowRight") {
            event.preventDefault();
            goNext();
            return;
        }
        if (event.key === "ArrowLeft") {
            event.preventDefault();
            goPrev();
            return;
        }
        if (event.key === "Enter" || event.key === " ") {
            // 누르고 있는 키가 여러 장을 넘기거나 시작 버튼까지 누르지 않게 한다.
            if (event.repeat) {
                event.preventDefault();
                return;
            }
            if (current < lastIndex) {
                if (event.target instanceof HTMLElement && event.target.closest("[data-story-prev], [data-story-skip]")) {
                    return;
                }
                event.preventDefault();
                goNext();
                return;
            }
            if (isStartGuarded()) {
                event.preventDefault();
            }
        }
    });
}
