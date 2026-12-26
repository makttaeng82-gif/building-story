/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
// 화면에 이미 떠 있거나 그림을 읽은 뒤 곧 열릴 창. 장면은 열리기 전에도 문서에 있다.
const PENDING_WINDOWS = [
    "dialog[open]", "[data-spotlight-tutorial]:not([hidden])", ".event-modal-backdrop:not([hidden])",
    "[data-building-deal]:not([hidden])", "[data-city-opening]", "[data-stock-opening]",
    "[data-redevelopment-scene]", "[data-chief-residence-scene]", "[data-founding-story-scene]",
    "[data-resign-scene]", ".trade-slip"
].join(",");
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.6.2",
    headline: "판매 창 안내 · 주식 속보 오류 수정",
    subtitle: "보내 주신 의견으로 건물 판매 창을 더 알기 쉽게 바꾸고, 잘못 열리던 속보를 고쳤습니다.",
    sections: [
        {
            badge: "안내",
            title: "건물 판매 창에 확률과 손익 표시",
            items: [
                "실제 판매가는 판매를 확정할 때 현재 시세의 85~115% 중 하나로 정해집니다. 이 내용을 판매 창에 적었습니다.",
                "평가율마다 나올 확률과 구매가 대비 손익을 보여 줍니다. 판매 규칙과 확률은 그대로입니다."
            ]
        },
        {
            badge: "고친 문제",
            title: "속보 연결 · 화면 연출 순서",
            items: [
                "주식 속보를 누르면 임대 협상 창이 열리던 오류를 고쳤습니다. 이제 해당 종목 화면으로 이동합니다.",
                "휴대폰의 특수임대 제안 알림이 잘못된 화면으로 이동하던 오류를 고쳤습니다.",
                "이벤트 창이 열려 있을 때 현금 증감, 건물 불빛, 칭호 같은 연출이 뒤에서 지나가지 않고 창을 닫은 뒤 나옵니다."
            ]
        },
        {
            badge: "새 그림",
            title: "창업 이야기",
            items: [
                "연구원 미팅과 여의도 소문 장면의 그림을 새로 그렸습니다."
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
                <button type="button" class="patch-notes-close" data-patch-close aria-label="닫기">×</button>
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
    // 이제 막 시작한 사람은 달라진 점을 알 필요가 없다. 튜토리얼만 보여 준다.
    if (Number(document.body.dataset.elapsedDays) <= 1) {
        try {
            window.localStorage.setItem(SEEN_VERSION_KEY, CURRENT_PATCH_NOTES.version);
        } catch {}
        return;
    }

    document.body.dataset.patchNotesPending = "1";
    window.setTimeout(() => {
        delete document.body.dataset.patchNotesPending;
        // 다른 중요 팝업(공모주 결과, 튜토리얼, 연간 결산 등)이 이미 열려 있으면 겹치지 않게 보류
        if (document.querySelector(PENDING_WINDOWS)) return;
        const dialog = createPatchNotesDialog();
        if (!dialog.open) {
            try {
                dialog.showModal();
            } catch {}
        }
    }, 350);
}
