const FX_PREF_KEY = "buildingStory.pref.settlementFx";

function isFxEnabled() {
    try {
        return window.localStorage.getItem(FX_PREF_KEY) !== "off";
    } catch {
        return true;
    }
}

function prefersReducedMotion() {
    return typeof window.matchMedia === "function"
        && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

export function setupCompanyPromotion({ hasBlockingOverlay, syncGamePauseState, playFanfareSound } = {}) {
    const dialog = document.querySelector("[data-company-promotion-dialog]");
    if (!dialog) {
        return;
    }
    if (typeof hasBlockingOverlay === "function" && hasBlockingOverlay()) {
        return;
    }

    let readSent = false;
    const markRead = () => {
        if (readSent) {
            return;
        }
        readSent = true;
        try {
            window.fetch("/companies/promotion/read", {
                method: "POST",
                keepalive: true
            }).catch(() => {});
        } catch {}
    };

    const closeBtn = dialog.querySelector("[data-cp-close]");
    const goBtn = dialog.querySelector("[data-cp-go]");
    const settlementBtn = dialog.querySelector("[data-cp-settlement]");

    if (closeBtn) {
        closeBtn.addEventListener("click", () => dialog.close());
    }
    if (goBtn) {
        // 기존 data-company-nav-target 핸들러보다 먼저 닫아 스크롤과 포커스가 자연스럽게 이어지게 한다.
        goBtn.addEventListener("click", () => {
            markRead();
            if (dialog.open) {
                dialog.close();
            }
        }, true);
    }
    if (settlementBtn) {
        settlementBtn.addEventListener("click", () => {
            markRead();
            if (dialog.open) {
                dialog.close();
            }
            const bar = document.querySelector("[data-company-settlement]");
            if (bar) {
                bar.open = true;
                bar.scrollIntoView({
                    behavior: prefersReducedMotion() ? "auto" : "smooth",
                    block: "center"
                });
                bar.querySelector("summary")?.focus();
            }
        });
    }

    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
    dialog.addEventListener("close", () => {
        markRead();
        if (typeof syncGamePauseState === "function") {
            syncGamePauseState();
        }
    });

    const fxOn = isFxEnabled();
    if (fxOn && !prefersReducedMotion()) {
        dialog.classList.add("is-fx");
    }

    dialog.showModal();
    if (typeof syncGamePauseState === "function") {
        syncGamePauseState();
    }
    if (fxOn && typeof playFanfareSound === "function") {
        playFanfareSound();
    }
    (goBtn || closeBtn)?.focus();
}
