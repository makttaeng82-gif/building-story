/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.0",
    headline: "기업 경영 대규모 개편 · CEO 스마트폰 · 장기 밸런스 & 업데이트 편의 개선",
    subtitle: "살아 움직이는 비서실·결재 데스크·대화형 주주총회·전 화면 CEO 스마트폰과 20년 장기 밸런스를 전면 고도화했습니다.",
    sections: [
        {
            icon: "🏢",
            badge: "기업 · 결재 데스크",
            title: "오늘의 결재 데스크 · 대화형 주총 · 해외 거점 개성화",
            items: [
                "기업 화면 상단 「오늘의 결재 데스크」에서 실시간 시장 이슈·부서 간 의견 충돌·전 부서 월간 고유업무를 한 화면에서 바로 처리할 수 있습니다.",
                "정기 주주총회가 임대차 제안 스타일의 말풍선 대화형 UI와 화면 중앙 가결/부결 결과 모달로 업그레이드되었습니다.",
                "도쿄·실리콘밸리·런던·싱가포르 해외 거점에 도시별 차등 효과와 월 운영비·전략재무 업무량·실효 미리보기를 적용했습니다.",
                "기업 뉴스(분류 탭)와 경영 보고(분기 보고 / 손익 추이·전망 2탭)를 주식 시장 뉴스 스타일로 깔끔하게 개편했습니다."
            ]
        },
        {
            icon: "📱",
            badge: "CEO 스마트폰",
            title: "전 화면 드래그 스마트폰 · 캘린더 · 시점별 단체방",
            items: [
                "부동산·주식·기업 어느 화면에서도 드래그해 배치할 수 있는 스마트폰(홈·시점/도시별 단체방·3탭 알림함·캘린더·지갑·인터뷰·쇼케이스·4종 스킨·PC 실시간 시계)을 추가했습니다.",
                "기업 개방 전에는 실제 고용·배치된 비서들이 담당 도시(청주·세종·대전·부산·인천·서울) 소식을 전하고, 기업 개방 후에는 6명 전 비서실 단체방으로 전환됩니다.",
                "비서 전략 대화 완료 반응이 비서 대화 박스 내부에 즉시 표시되며, 부서 자율 운영은 총지출 안전 현금선과 전역 긴급도 순으로 지능화되었습니다."
            ]
        },
        {
            icon: "⚖️",
            badge: "밸런스 · 최적화 · 업데이트",
            title: "장기 성장 밸런스(85 실무 상한·유지보수 쉴드) & 기존 탭 자동 재사용",
            items: [
                "부서당 월 1회 택일, 70+ 체감, 85 실무 상한 + 85+ 상위 유지보수 방어 쉴드, 분기 1회 기자 인터뷰로 20년 장기 경영의 깊이를 높였습니다.",
                "기업 화면 SQL 쿼리를 65% 이상 절감하고 20년 누적 세이브 응답 속도를 4배 이상 개선했습니다.",
                "자동 업데이트 재시작 시 고정 로컬 포트(18080)를 우선 사용해 새 창을 중복으로 띄우지 않고 기존 브라우저 탭이 자동으로 새로고침됩니다."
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
