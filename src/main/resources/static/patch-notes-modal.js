/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.4.3",
    headline: "기업 정보와 실제 실적",
    subtitle: "제품·사건·실적을 한 곳에서 확인하고, 어닝은 실제 결과로 움직입니다.",
    sections: [
        {
            icon: "🏢",
            badge: "기업",
            title: "기업 정보 한눈에",
            items: [
                "활동·연혁 버튼이 기업 정보로 바뀌었습니다.",
                "제품 구성·수명주기·사건 단계를 요약 한 줄로 보여 줍니다.",
                "종목 목록에 신규 상장 NEW 배지, 기업 헤더에 사건 단계가 표시됩니다."
            ]
        },
        {
            icon: "📊",
            badge: "실적",
            title: "실제 결과와 가이던스",
            items: [
                "분기 정산 직후 실제 매출·영업이익·순이익과 다음 분기 가이던스가 기록됩니다.",
                "예상 대비 ±25% 이상이면 어닝 서프라이즈/쇼크로 표시됩니다.",
                "무작위 어닝 이벤트는 제거되어 실제 결과와 어긋나지 않습니다."
            ]
        },
        {
            icon: "🧭",
            badge: "수정",
            title: "슬롯과 제품 비중",
            items: [
                "체인이 일반 뉴스 슬롯을 차지하지 않도록 분리했습니다.",
                "후속 출시 후 제품 비중 합계가 100%로 유지됩니다.",
                "활동 로그는 단종 제품을 언급하지 않습니다."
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
