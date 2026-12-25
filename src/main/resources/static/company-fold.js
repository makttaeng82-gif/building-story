/* 기업 화면의 구역 접기. 접은 구역은 제목과 한 줄 요약만 남고, 선택은 브라우저에 저장한다. */
const FOLD_KEY = "buildingStory.companyFolds";

function savedFolds() {
    try {
        return new Set((window.localStorage.getItem(FOLD_KEY) || "").split(" ").filter(Boolean));
    } catch {
        return new Set();
    }
}

export function setupCompanyFold() {
    // 단추가 없는 구역은 다시 펼칠 수 없으므로 접지 않는다.
    const sections = [...document.querySelectorAll("[data-fold]")].filter((section) => section.querySelector("[data-fold-toggle]"));
    const allButton = document.querySelector("[data-fold-all]");
    if (sections.length === 0) return;
    const folds = savedFolds();

    const render = () => {
        sections.forEach((section) => {
            const folded = folds.has(section.dataset.fold);
            const button = section.querySelector("[data-fold-toggle]");
            section.classList.toggle("is-folded", folded);
            button.setAttribute("aria-expanded", String(!folded));
            button.setAttribute("aria-label", `${section.dataset.foldName} ${folded ? "펼치기" : "접기"}`);
            button.textContent = folded ? "펼치기 ▾" : "접기 ▴";
        });
        if (allButton) {
            allButton.hidden = false;
            allButton.textContent = sections.every((section) => folds.has(section.dataset.fold)) ? "모두 펼치기" : "모두 접기";
        }
    };
    const change = (fold, targets) => {
        targets.forEach((section) => (fold ? folds.add(section.dataset.fold) : folds.delete(section.dataset.fold)));
        try {
            window.localStorage.setItem(FOLD_KEY, [...folds].join(" "));
        } catch { /* 저장하지 못해도 이번 화면에서는 접힌다. */ }
        render();
    };

    sections.forEach((section) => section.querySelector("[data-fold-toggle]")
        .addEventListener("click", () => change(!section.classList.contains("is-folded"), [section])));
    allButton?.addEventListener("click", () => change(!sections.every((section) => section.classList.contains("is-folded")), sections));
    // 접어 둔 구역으로 가는 링크를 누르면 먼저 펼친다.
    document.addEventListener("click", (event) => {
        const id = event.target.closest?.('a[href^="#"]')?.getAttribute("href").slice(1);
        const section = id && sections.find((item) => item.id === id && item.classList.contains("is-folded"));
        if (section) change(false, [section]);
    });
    render();
}
