/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.8",
    headline: "홈과 게임 화면 전체 새 디자인 · 중견기업 단계 추가",
    subtitle: "홈부터 도시, 주식, 기업, 사옥, CEO 폰까지 화면을 새로 꾸몄습니다. 성장기업과 대기업 사이에는 중견기업 단계가 생겼습니다.",
    sections: [
        {
            badge: "새 디자인",
            title: "저녁 도시 풍경의 홈 · 도시 · 기업 · 사옥",
            items: [
                "홈 화면에 마지막에 플레이한 도시의 저녁 풍경이 나오고, '이어하기'가 그 저장을 바로 엽니다.",
                "도시 화면은 불 켜진 건물 사진으로, 기업과 사옥 화면은 건물 그림과 핵심 숫자 중심으로 바꿨습니다.",
                "이벤트, 경매, 비서, 연간 결산, 설정 같은 창도 같은 모습으로 맞췄습니다. 어두운 화면과 밝은 화면 모두 새로 다듬었습니다."
            ]
        },
        {
            badge: "주식·CEO 폰",
            title: "차트 중심의 주식 화면 · 휴대폰다운 CEO 폰",
            items: [
                "주식 화면을 현재가와 차트 중심으로 바꿨습니다. 휴대폰에서는 차트 바로 아래에서 주문할 수 있습니다.",
                "CEO 폰에 색 앱 아이콘과 도시 배경화면을 넣고, 지갑과 문자, 캘린더를 새로 꾸몄습니다."
            ]
        },
        {
            badge: "기업",
            title: "중견기업 단계 · 연간 결산의 회사 성과",
            items: [
                "최근 두 분기 모두 월 반복매출 1,200억원과 유료 이용자 300만명을 넘으면 중견기업이 됩니다. 본사 Lv.4와 런던 지사가 열리고 기업계약을 7건까지 맺을 수 있습니다.",
                "이미 대기업 이상인 회사는 그대로입니다. 성장기업은 대기업 조건을 채웠더라도 중견기업을 먼저 거칩니다.",
                "연간 결산에 회사의 매출, 영업이익, 이용자, 기업가치가 나오고, 승급한 해에는 등급이 한 단계 오릅니다."
            ]
        },
        {
            badge: "도움말·수정",
            title: "도움말 설명 보강 · 표시 오류 수정",
            items: [
                "칭호, 주문 규칙, 부서 업무 효과, 상장 조건, 주주총회 등의 설명을 도움말에 추가했습니다.",
                "가격 전략 옆의 단가와 성장 수치, 도움말의 승급 기준이 실제와 다르게 적혀 있던 것을 고쳤습니다.",
                "어두운 화면에서 경매 '포기' 단추의 글자가 보이지 않던 문제를 고쳤습니다."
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
