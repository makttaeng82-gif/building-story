import { showCompanyTab } from "./company-tabs.js?v=1";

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

// 승급과 연간 결산이 같은 날 나오면 결산 창은 승급을 다 본 뒤에 연다.
function showWaitingAnnualReport(onAnnualReport) {
    const report = document.querySelector("[data-annual-report-modal][hidden]");
    if (!report) {
        return;
    }
    report.hidden = false;
    report.querySelector("button")?.focus();
    onAnnualReport(report);
}

export async function setupCompanyPromotion({ hasBlockingOverlay, syncGamePauseState, playFanfareSound, playSfx, onAnnualReport }) {
    const dialog = document.querySelector("[data-company-promotion-dialog]");
    if (!dialog) {
        return;
    }
    if (typeof hasBlockingOverlay === "function" && hasBlockingOverlay()) {
        showWaitingAnnualReport(onAnnualReport);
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
                showCompanyTab("records");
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
        showWaitingAnnualReport(onAnnualReport);
        if (typeof syncGamePauseState === "function") {
            syncGamePauseState();
        }
    });

    const fxOn = isFxEnabled();
    let plaqueShown = false;
    if (fxOn && !prefersReducedMotion()) {
        dialog.classList.add("is-fx");
        // 현판식이 끝날 때까지 다른 창이 끼어들지 않게 표시해 둔다.
        dialog.dataset.cpOpening = "";
        syncGamePauseState();
        try {
            const { playPlaque } = await import("./plaque-scene.js?v=1");
            plaqueShown = await playPlaque(
                { company: dialog.dataset.company, from: dialog.dataset.from, to: dialog.dataset.to }, { playSfx });
        } catch {}
        delete dialog.dataset.cpOpening;
    }

    dialog.showModal();
    if (typeof syncGamePauseState === "function") {
        syncGamePauseState();
    }
    if (fxOn && !plaqueShown && typeof playFanfareSound === "function") {
        playFanfareSound();
    }
    (goBtn || closeBtn)?.focus();
}
