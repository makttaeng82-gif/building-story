/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.4.5",
    headline: "배당 공시와 기업 실적 개선",
    subtitle: "차트에서 배당일을 찾고, 뉴스가 재무와 주가에 미친 영향을 확인하세요.",
    sections: [
        {
            icon: "📊",
            badge: "배당·차트",
            title: "실적 발표 E, 배당 확정 D",
            items: [
                "상장한 내 기업의 배당 결정은 기존 실적 기사에 갱신합니다. 차트에서는 실적 발표일과 배당 확정일을 따로 확인할 수 있습니다.",
                "배당락에 따른 기준 주가 조정액과 추가 매도 압력 여부를 구분해 표시합니다."
            ]
        },
        {
            icon: "📰",
            badge: "뉴스",
            title: "뉴스의 반영 상태와 재무 효과",
            items: [
                "오너리스크는 위반 사실이 확정된 경우에만 15% 확률로 초대형 사건으로 확대되며, 이때만 대표가 교체됩니다.",
                "반영 예정과 반영 중을 구분하고, 재무 상세에는 누적 상한 적용 후 이번 사건의 추가분을 표시합니다.",
                "뉴스 필터의 검색 범위와 건수를 표시하고, 분리 차트에서 읽은 기사도 원래 화면에 반영합니다."
            ]
        },
        {
            icon: "🏷️",
            badge: "기업 정보",
            title: "확정 실적과 다음 분기 전망",
            items: [
                "긴 원화 숫자를 조·억·만 단위로 줄이고, 매출·영업이익·순이익을 항목별로 표시합니다.",
                "확정 실적과 다음 분기 전망을 나눠 표시합니다. 기존 차트 크기와 배치는 그대로입니다."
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
    if (`v${document.body.dataset.gameVersion}` !== CURRENT_PATCH_NOTES.version) return;
    window.openBuildingStoryPatchNotes = () => {
        const dialog = createPatchNotesDialog();
        if (!dialog.open) dialog.showModal();
    };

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
