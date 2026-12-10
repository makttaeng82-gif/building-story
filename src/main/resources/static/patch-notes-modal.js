/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.4.0",
    headline: "경매 대화 시스템 · 수수료 개편",
    subtitle: "경쟁자와 대화로 겨루는 경매와 새 주식 수수료를 확인하세요.",
    sections: [
        {
            icon: "🏛️",
            badge: "경매",
            title: "경쟁자와 대화로 겨루는 입찰",
            items: [
                "경쟁자 3명과 번갈아 호가를 부르고, 경매사가 라운드를 진행합니다. 최대 6라운드, 관망은 1회입니다.",
                "+1%는 싸지만 길어지고, +4%는 비싸지만 경쟁자가 겁먹고 빠집니다.",
                "낙찰 후 서명하면 건물이 넘어옵니다. 포기하면 평판 -10이며 참가비는 돌려받지 못합니다."
            ]
        },
        {
            icon: "📜",
            badge: "기록",
            title: "경매 기록",
            items: [
                "도시 화면의 '경매 기록'에서 최근 20건의 낙찰가와 시장가 대비 차이를 확인할 수 있습니다."
            ]
        },
        {
            icon: "📈",
            badge: "주식",
            title: "수수료 0.3% · 예약 주문 개선",
            items: [
                "매매 수수료를 0.3%로 조정했습니다.",
                "예약 매수가 부분 체결되고 남은 수량은 다음 기회에 다시 시도합니다. 즉시 체결되는 목표가는 등록할 수 없습니다."
            ]
        },
        {
            icon: "✨",
            badge: "연출",
            title: "버튼 클릭음과 화면 임팩트",
            items: [
                "모든 버튼에 클릭음과 눌림 효과를 넣었습니다. 설정에서 '클릭' 소리를 미리 들을 수 있습니다.",
                "현금이 변하면 화면 가장자리가 물들고, 날짜 카드가 넘어가는 연출이 있습니다."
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
