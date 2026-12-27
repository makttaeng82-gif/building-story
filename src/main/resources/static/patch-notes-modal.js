/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
// 화면에 이미 떠 있거나 그림을 읽은 뒤 곧 열릴 창. 장면은 열리기 전에도 문서에 있다.
const PENDING_WINDOWS = [
    "dialog[open]", "[data-spotlight-tutorial]:not([hidden])", ".event-modal-backdrop:not([hidden])",
    "[data-building-deal]:not([hidden])", "[data-city-opening]", "[data-stock-opening]",
    "[data-redevelopment-scene]", "[data-chief-residence-scene]", "[data-founding-story-scene]",
    "[data-resign-scene]", "[data-company-award-scene]", ".trade-slip"
].join(",");
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.6.10",
    headline: "사옥이 들려주는 회사 이야기",
    subtitle: "정산일과 신기록, 위기의 순간이 사옥 불빛으로 펼쳐지고, 어려운 기업 낱말은 눌러서 바로 볼 수 있습니다.",
    sections: [
        {
            badge: "새로워요",
            title: "사옥 무대",
            items: [
                "매월 1일 번 돈과 쓴 돈, 남은 현금을 사옥 무대에서 보여 줍니다. 월매출과 유료 이용자 신기록도 함께 축하합니다.",
                "치명 장애와 해결, 운영중단과 재가동 때 사옥 불빛이 바뀝니다. 화면을 누르면 바로 넘어갑니다."
            ]
        },
        {
            badge: "새로워요",
            title: "기업 낱말 풀이",
            items: [
                "기업 화면에서 점선 밑줄이 있는 낱말을 누르면 그 자리에 뜻이 나옵니다. 도움말에는 낱말 51개를 모았습니다.",
                "도움말 전체를 지금 게임에 맞게 고치고, '월 반복매출'은 '매달 구독 매출'처럼 쉬운 말로 바꿨습니다."
            ]
        },
        {
            badge: "달라졌어요",
            title: "비서에게 맡기기",
            items: [
                "다음 달에 할 일과 예상 비용을 미리 보고, 급한 부서 한 곳을 먼저 부탁할 수 있습니다.",
                "맡긴 일이 끝나면 결과를 카드로 하나씩 알려 줍니다."
            ]
        },
        {
            badge: "고쳤어요",
            title: "세이브와 보증금",
            items: [
                "게임을 켤 때 하루 한 번 세이브를 자동으로 백업합니다. 최근 3개를 남깁니다.",
                "수리를 미뤄 세입자가 나갈 때 보증금을 돌려주지 않던 문제. 이제 15일 전에 알리고 돌려줍니다."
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
