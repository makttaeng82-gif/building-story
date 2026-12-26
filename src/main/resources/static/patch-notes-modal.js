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
    version: "v0.6.1",
    headline: "비서 이야기 개편 · 새 장면 · 다음 목표",
    subtitle: "비서를 만나 가까워지고 함께 회사를 세우는 이야기로 바뀌고, 중요한 순간마다 장면이 생겼습니다.",
    sections: [
        {
            badge: "비서",
            title: "도시마다 만나는 비서 · 1:1 문자와 선물",
            items: [
                "도시마다 2호 건물을 사면 그 도시를 맡을 비서를 만납니다. 1:1 문자와 디저트 선물로 호감도 5를 채우면 함께 일하자고 말할 수 있습니다.",
                "합류한 비서는 담당 도시에서 일합니다. 선물은 1:1 문자에서 주며, 호감도에 따라 받을 수 있는 선물이 달라집니다.",
                "여섯 명의 숙련도와 호감도가 모두 30이 되면 설립 멤버가 모입니다. 회사를 세운 뒤에는 생일과 출시·상장·사옥 이전을 문자로 축하할 수 있습니다."
            ]
        },
        {
            badge: "새 장면",
            title: "퇴사부터 기업 설립까지",
            items: [
                "첫 이야기, 퇴사, 주식 개방, 서울 4호 사택, 창업 이야기, 재개발 결과를 전체 화면 장면으로 볼 수 있습니다.",
                "건물에 걸린 대출을 모두 갚거나 특화사업을 열면 서류에 도장을 찍고 건물에 불이 켜집니다.",
                "산 사치품이 전시장에 놓이고, 연간 결산 도장과 분기 배당 전표 장면이 추가됐습니다."
            ]
        },
        {
            badge: "안내",
            title: "다음 목표와 세입자 사연",
            items: [
                "초보자 미션이 끝난 뒤에도 회사를 세울 때까지 도시 화면에 다음 목표를 하나씩 보여 줍니다.",
                "세입자에게 이름과 사연이 생겨 입주와 퇴거 기록에 남습니다.",
                "튜토리얼이 가려진 탭을 열어 보여 주고, 도움말과 휴대폰 화면을 다듬었습니다."
            ]
        },
        {
            badge: "고친 문제",
            title: "퇴사 오류 · 매입 장면 · 해금 알림",
            items: [
                "퇴사를 취소한 날 다시 퇴사를 누르면 나던 오류를 고쳤습니다.",
                "건물을 연달아 살 때 매입 장면이 늦게 나오거나 빠지던 문제를 고쳤습니다.",
                "평판이 올라 새 건물이 열렸는데 알림이 빠지던 경우를 고쳤습니다."
            ]
        },
        {
            badge: "달라진 규칙",
            title: "기존 저장에서 바뀌는 점",
            items: [
                "비서의 숙련도와 호감도는 그대로이고, 담당 도시만 정해진 곳으로 바뀝니다. 바뀐 내용은 처음 열 때 한 번 알려 드립니다.",
                "상점의 선물 칸이 없어지고, 사 둔 선물은 값을 돌려드립니다.",
                "세종 2호부터는 퇴사해야 살 수 있습니다. 이미 들어가 본 도시는 계속 이용할 수 있고, 열린 도시의 경매에는 퇴사 조건이 없습니다.",
                "실무 교육의 숙련도 경험치가 2에서 5로 올랐습니다.",
                "회사를 세우기 전에 비서 월급이 두 달 밀리면 떠나지 않고 휴직하며, 밀린 월급을 내면 돌아옵니다."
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
