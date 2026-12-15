/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.2",
    headline: "스마트폰 v3 대규모 개편 · 진짜 메신저 단체방 · 홈 배경화면 6종",
    subtitle: "보관함 4칸·알림 센터·회사/증권 감시/부동산 앱을 추가하고, 비서 단체방에 읽음·입력 중·리액션 손맛과 홈 배경화면 업적 해금을 도입했습니다.",
    sections: [
        {
            icon: "📱",
            badge: "스마트폰 v3",
            title: "보관함 4칸 · 알림 센터 · 회사 / 증권 감시 / 부동산 앱",
            items: [
                "홈 화면에 지갑·회사·설정·보관함(고정 4칸 폴더)을 배치하고 하단 Dock을 홈·단체방·알림·캘린더로 깔끔하게 재정비했습니다.",
                "알림 센터에 전체/긴급 필터·개별 읽음/삭제·모두 읽음을 도입해 FAB와 Dock 배지가 실시간으로 동기화됩니다. 도시·주식·기업 어느 화면에서도 동일한 기업 대기 결재를 확인합니다.",
                "보관함에서 증권 감시(관심종목·목표가 도달/재무장·주식 화면 바로가기)와 내 건물 관리(보유/공실/수리/특별임대 요약·해당 도시 바로 이동)를 확인할 수 있습니다."
            ]
        },
        {
            icon: "💬",
            badge: "단체방 손맛",
            title: "진짜 채팅방 타임라인 · 읽음 숫자 · 입력 중 · 리액션 · 비서 프로필",
            items: [
                "어색한 대화 페이지 전환 대신 '요즘 다들 어때? 💬' 버튼으로 기존 채팅을 유지한 채 아래로 새 화제가 자연스럽게 이어집니다.",
                "답장을 보내면 노란 안 읽음 숫자가 순차적으로 사라지고, 'OOO 님이 입력 중...' 애니메이션과 함께 비서들의 답장과 이모지 리액션 칩(클릭 토글 지원)이 올라옵니다.",
                "단체방 상단 접이식 '비서 프로필'에서 시점에 맞는 숙련도·호감도/신뢰도·담당 도시/부서·전략 대화 쿨다운을 한눈에 확인할 수 있습니다."
            ]
        },
        {
            icon: "🎨",
            badge: "커스터마이징 · 안정성",
            title: "홈 배경화면 6종 업적 해금 · 모바일/드롭다운 UI 개선",
            items: [
                "설정 앱에서 건물 보유·주식 해금·총자산·기업 운영·상장 조건에 따라 해금되는 홈 배경화면(월페이퍼) 6종을 자유롭게 바꿀 수 있습니다.",
                "390px 모바일 화면 좌측 케이스 잘림, Windows 다크 드롭다운 가독성, 계정 전환 시 폰 열림 상태 격리, 운영중단 중 기자 인터뷰 안내 문구 등을 정교하게 다듬었습니다."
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
