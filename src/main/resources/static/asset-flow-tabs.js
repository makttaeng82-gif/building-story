import { reducedMotion } from "./scene-kit.js?v=1";

/*
 * 자산 흐름 세 탭(요약, 이번 달 내역, 지난 결산) 전환과 지난 결산 다시보기 연결.
 */
export function setupAssetFlowTabs(content, { initialTab = "sum", onOpenReplay, onOpenCompanyFinance } = {}) {
    if (!content) return null;
    const tabs = [...content.querySelectorAll("[data-af-tab]")];
    const panels = [...content.querySelectorAll("[data-af-panel]")];
    if (tabs.length === 0) return null;

    let currentTab = initialTab;

    const animateBars = () => {
        const bars = [...content.querySelectorAll("[data-af-bar]")];
        if (bars.length === 0) return;
        if (reducedMotion()) {
            bars.forEach((bar) => { bar.style.width = `${Math.max(0, Math.min(100, Number(bar.dataset.afBar) || 0))}%`; });
            return;
        }
        bars.forEach((bar) => { bar.style.width = "0%"; });
        window.requestAnimationFrame(() => {
            window.requestAnimationFrame(() => {
                bars.forEach((bar) => {
                    bar.style.width = `${Math.max(0, Math.min(100, Number(bar.dataset.afBar) || 0))}%`;
                });
            });
        });
    };

    const selectTab = (name) => {
        const exists = tabs.some((tab) => tab.dataset.afTab === name);
        currentTab = exists ? name : tabs[0].dataset.afTab;
        tabs.forEach((tab) => {
            tab.setAttribute("aria-selected", String(tab.dataset.afTab === currentTab));
        });
        panels.forEach((panel) => {
            panel.hidden = panel.dataset.afPanel !== currentTab;
        });
        if (currentTab === "sum") animateBars();
    };

    tabs.forEach((tab) => {
        tab.addEventListener("click", () => selectTab(tab.dataset.afTab));
    });

    content.querySelector("[data-open-company-finance]")?.addEventListener("click", (event) => {
        if (typeof onOpenCompanyFinance !== "function") return;
        event.preventDefault();
        onOpenCompanyFinance();
    });

    content.querySelectorAll("[data-annual-replay-year]").forEach((button) => {
        button.addEventListener("click", () => {
            const year = Number(button.dataset.annualReplayYear);
            if (!Number.isFinite(year) || typeof onOpenReplay !== "function") return;
            onOpenReplay(year, button);
        });
    });

    selectTab(currentTab);
    return {
        get currentTab() { return currentTab; },
        selectTab
    };
}
