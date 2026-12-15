/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.3",
    headline: "비서 1:1 개인문자·실시간 현황 브리핑 · 퇴사 분기 · 부동산 UI 정비",
    subtitle: "비서와의 1:1 문자에 실시간 현황 브리핑과 바로가기 액션 칩을 추가하고, 재직/퇴사·기업 전/후 시점에 맞춘 225개 고유 대화와 부동산 화면 레이아웃을 정교하게 다듬었습니다.",
    sections: [
        {
            icon: "💬",
            badge: "비서 1:1 문자",
            title: "실시간 현황 브리핑 · 원클릭 액션 칩 · 225개 고유 대화",
            items: [
                "비서 1:1 문자에 '📊 실시간 현황 브리핑'을 추가했습니다. 보유 건물·공실·수리·법인 현금·대기 결재·다가오는 일정을 실시간 수치로 보고받고, 말풍선 아래 액션 칩으로 해당 도시·부서·결재 데스크·인터뷰로 바로 이동할 수 있습니다.",
                "비서 6명별 기업 업무·부동산 업무·개인 이야기 총 225개 대화를 100% 고유 질문으로 정비하고, 실제 게임에 없는 기능이나 상태와 어긋나는 대사를 전면 제거했습니다.",
                "재직 중/퇴사(전업 건물주) 상태를 스마트폰 대화에 연동해, 퇴사 후에는 직장 급여·퇴사 타이밍 대신 전업 건물주 시점에 맞는 대화가 자연스럽게 출력됩니다."
            ]
        },
        {
            icon: "🏢",
            badge: "부동산 · 레이아웃",
            title: "부동산 관리본부 전환 시점 보정 · 비서 패널 균형 개선",
            items: [
                "서울 해금 직후 비서 육성(6명 전원 숙련도·호감도 30/30) 중에도 배치된 비서 초상화와 경험치 바가 가려지지 않도록, 부동산 관리본부 UI는 기업 개방 조건 충족 시점에 전환되도록 보정했습니다.",
                "도시 화면 우측 비서 패널 높이를 2×4 매물 그리드에 맞춰 다듬고 좌측 매물 카드가 불필요하게 아래로 늘어나지 않도록 레이아웃 정렬을 개선했습니다."
            ]
        }
    ]
};

function createPatchNotesDialog() {
    let dialog = document.getElementById("patch-notes-dialog");
    if (dialog) return dialog;

    dialog = document.createElement("dialog");
    dialog.id = "patch-notes-dialog";
    dialog.className = "patch-notes-dialog";
    dialog.setAttribute("aria-labelledby", "patch-notes-title");

    const sectionsHtml = CURRENT_PATCH_NOTES.sections.map((sec) => `
        <section class="patch-note-section">
            <div class="patch-note-sec-head">
                <span class="patch-note-icon" aria-hidden="true">${sec.icon}</span>
                <h3>${sec.title}</h3>
                <span class="patch-note-badge">${sec.badge}</span>
            </div>
            <ul>
                ${sec.items.map((item) => `<li>${item}</li>`).join("")}
            </ul>
        </section>
    `).join("");

    dialog.innerHTML = `
        <div class="patch-notes-shell">
            <header class="patch-notes-header">
                <div>
                    <div class="patch-notes-kicker">
                        <span class="patch-version-pill">${CURRENT_PATCH_NOTES.version}</span>
                        <span>업데이트 주요 변경사항</span>
                    </div>
                    <h2 id="patch-notes-title">${CURRENT_PATCH_NOTES.headline}</h2>
                    <p>${CURRENT_PATCH_NOTES.subtitle}</p>
                </div>
                <button type="button" class="patch-notes-close" data-patch-close aria-label="닫기">✕</button>
            </header>
            <div class="patch-notes-body">
                ${sectionsHtml}
            </div>
            <footer class="patch-notes-footer">
                <span class="patch-notes-hint">이 안내는 버전당 최초 1회만 표시됩니다.</span>
                <button type="button" class="patch-notes-confirm" data-patch-confirm>확인하고 시작하기</button>
            </footer>
        </div>
    `;

    const markSeenAndClose = () => {
        try {
            window.localStorage.setItem(SEEN_VERSION_KEY, CURRENT_PATCH_NOTES.version);
        } catch {}
        if (dialog.open) dialog.close();
    };

    dialog.querySelector("[data-patch-close]")?.addEventListener("click", markSeenAndClose);
    dialog.querySelector("[data-patch-confirm]")?.addEventListener("click", markSeenAndClose);
    dialog.addEventListener("cancel", () => {
        try {
            window.localStorage.setItem(SEEN_VERSION_KEY, CURRENT_PATCH_NOTES.version);
        } catch {}
    });
    dialog.addEventListener("click", (event) => {
        if (event.target === dialog) markSeenAndClose();
    });

    document.body.appendChild(dialog);
    return dialog;
}

export function setupPatchNotesModal() {
    window.openBuildingStoryPatchNotes = () => {
        const dialog = createPatchNotesDialog();
        if (!dialog.open) dialog.showModal();
    };
    if (`v${document.body.dataset.gameVersion}` !== CURRENT_PATCH_NOTES.version) return;

    if (!document.querySelector(".city-panel")
            && !document.querySelector(".stock-panel")
            && !document.body.classList.contains("view-company")) {
        return;
    }

    let seenVersion = "";
    try {
        seenVersion = window.localStorage.getItem(SEEN_VERSION_KEY) || "";
    } catch {
        return;
    }
    if (seenVersion === CURRENT_PATCH_NOTES.version) {
        return;
    }

    window.setTimeout(() => {
        // 다른 중요 팝업(공모주 결과, 튜토리얼, 연간 결산 등)이 이미 열려 있으면 겹치지 않게 보류
        if (document.querySelector("dialog[open]")) return;
        const spotlight = document.querySelector(".spotlight-tutorial-overlay:not([hidden])");
        if (spotlight) return;
        const dialog = createPatchNotesDialog();
        if (!dialog.open) {
            try {
                dialog.showModal();
            } catch {}
        }
    }, 350);
}
