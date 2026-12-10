/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.4.2",
    headline: "살아 움직이는 기업들",
    subtitle: "제품이 늙고 새 제품이 나옵니다. 사건은 여러 주에 걸쳐 이어집니다.",
    sections: [
        {
            icon: "🏭",
            badge: "기업",
            title: "제품과 수명주기",
            items: [
                "NPC 31개 기업에 대표 제품 2개씩. 제품별 매출 비중과 수명주기가 생겼습니다.",
                "성장 4년 → 성숙 4년 → 단종 수순 2년. 단종되면 후속 제품이 출시됩니다.",
                "대박·성공·보통·부진·실패에 따라 제품 비중과 수명이 달라집니다.",
                "기업 활동과 타임라인에서 채용·제품·수상 같은 일상을 확인할 수 있습니다."
            ]
        },
        {
            icon: "⛓️",
            badge: "사건",
            title: "체인과 초대형 이벤트",
            items: [
                "수주·운영위험·오너리스크가 3단계로 이어집니다. 2~5주에 걸쳐 진행됩니다.",
                "어닝 서프라이즈·쇼크, 신제품 대호황, 대형 사고, 초대형 오너리스크는 최대 10%까지 움직입니다.",
                "신규 상장은 상장일·첫 실적·락업 해제가 기록되고, 90일간 NEW 배지가 붙습니다."
            ]
        },
        {
            icon: "⚖️",
            badge: "밸런스",
            title: "장기 성장과 뉴스",
            items: [
                "NPC 성장률을 연 8~13%로 정규화했습니다. 20년 기준 3~12배 수준입니다.",
                "기업 뉴스 빈도를 연 2.2건 → 약 10건으로 늘렸습니다.",
                "사건 체인 확률을 낮춰 일반 뉴스를 덮지 않게 했습니다.",
                "경매 창 화면 맞춤, 최신 대화 자동 스크롤, 성격별 도발 대사도 함께 적용됩니다."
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
