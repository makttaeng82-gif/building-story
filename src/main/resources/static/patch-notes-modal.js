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
    version: "v0.6.9",
    headline: "올해의 AI 기업 · 경쟁사 정보",
    subtitle: "매년 12월 AI 기업 네 곳이 대상을 겨루고, 경쟁사의 속사정을 들여다볼 수 있습니다.",
    sections: [
        {
            badge: "새로워요",
            title: "올해의 AI 기업",
            items: [
                "매년 12월 1일, 우리와 경쟁사 세 곳 가운데 한 곳이 대상을 받습니다. 받으면 브랜드가 3 오릅니다.",
                "성장 · 경쟁 탭 맨 아래에서 지금 순위와 점수 올리는 법을 볼 수 있습니다."
            ]
        },
        {
            badge: "새로워요",
            title: "경쟁사 정보",
            items: [
                "업계 판도에서 경쟁사를 누르면 매달 바뀌는 추정 시가총액, 제품 점수, 강점과 약점, 맞대결 전적을 보여 줍니다.",
                "빠르게 크면 1위가 아니어도 경쟁사가 견제하고, 회사마다 공세 방식이 다릅니다. 경쟁사끼리 순위가 바뀌면 소식이 나옵니다."
            ]
        },
        {
            badge: "달라졌어요",
            title: "기업 화면과 휴대폰",
            items: [
                "기업 화면 오른쪽 상세를 넓혔고, 휴대폰 문자를 한 번에 모두 읽음으로 바꿀 수 있습니다.",
                "비서에게 맡기면 급한 일을 먼저 하고, 나머지는 오래 쉰 부서부터 돌아가며 합니다. 결과에 쓴 돈도 보입니다."
            ]
        },
        {
            badge: "고쳤어요",
            title: "채용과 핵심 인재",
            items: [
                "지금 채용할 수 있는 인원과 이번 달 남은 한도를 나눠 보여 줍니다.",
                "핵심 인재 월급 합계에 연수 중인 사람이 빠지던 문제"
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
