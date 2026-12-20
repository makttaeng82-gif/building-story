/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.5",
    headline: "개인 부동산 대출 확장 · 건물 특화 운영사업 6종 · 스마트폰 비서 능동 보고",
    subtitle: "서울 #3·#4 가격을 완화하고, 개인 신용등급(AAA~B)·부분상환·일괄 우대금리 갈아타기·보유 건물 담보 추가대출, 건물 특화 운영사업 6종(12슬롯·도시 시너지·42종 고유 이벤트), 스마트폰 실시간 증권 감시·비서 능동 보고를 도입했습니다.",
    sections: [
        {
            icon: "🏦",
            badge: "개인 대출 확장",
            title: "개인 신용등급(AAA~B) · 부분상환 · 일괄 갈아타기 · 담보 추가대출",
            items: [
                "순자산·LTV·평판·연체 이력에 따라 AAA(연 3.2% · LTV 70%) ~ B등급이 부여되며, 보유 건물 상세 화면에서 추가 담보대출(기존·신규 원금 가중평균 금리)을 실행할 수 있습니다.",
                "은행 탭을 담보대출과 일반·긴급대출로 분리하고 10%·25%·50%·전액 및 직접 입력(조·억·만 실시간 한글 단위 미리보기) 부분상환과 수수료 없는 일괄 우대금리 갈아타기를 추가했습니다.",
                "서울 #3(750억)·서울 #4(1,700억) 매입가를 완화하고 기존 월세는 유지했으며, 강제매각 시 부족 원금이 무담보 대출로 유지되도록 정합성을 보강했습니다."
            ]
        },
        {
            icon: "🏗️",
            badge: "특화 운영사업",
            title: "도시 해금별 특화 운영사업 6종 · 도시 시너지 +10% · 42종 고유 이벤트",
            items: [
                "청주 공공임대(2.00배) · 세종 상업구역(2.15배) · 대전 메디컬(2.25배) · 부산 기관사업(2.35배) · 인천 호텔(2.50배) · 서울 데이터센터(2.65배) 6종을 추가했습니다. 공실·퇴거 없이 리모델링·노후화가 유지됩니다.",
                "도시당 최대 2채(동일 도시 중복 불가)·전국 업종별 최대 2채 규칙과 무료 일반 임대 복귀·재배치를 지원하며, 한 도시에 2채를 운영하면 해당 도시 전 건물 월세·수익 +10% 시너지가 발동합니다. (담보대출 건물과 특화 건물은 상호 배타 적용)",
                "업종별 7종(총 42종) 월간 고유 이벤트가 발생하면 비서가 스마트폰 문자로 보너스 소식을 안내합니다."
            ]
        },
        {
            icon: "📱",
            badge: "스마트폰 고도화",
            title: "비서 능동 보고 4종 · 실시간 증권 감시 · 알림/문자 동기화",
            items: [
                "비서가 시너지 직전 기회, 대출 일괄 갈아타기 절감액, 관심종목 목표가 도달, 기업 운영팀 병목을 실제 수치·바로가기 버튼과 함께 1:1 문자로 먼저 보고하며, 하단 문자 아이콘과 홈 화면('설하은 새 메시지' / '외 N명')에 안 읽은 상태를 표시합니다.",
                "증권 감시가 재진입·15초 백그라운드에서 실시간으로 목표가를 감시해 주식 알림함·푸시·비서 문자로 연동되며, 입력 중인 목표가와 포커스를 유지합니다.",
                "전 화면 지갑 앱에서 개인 신용등급과 추가 담보대출 가능액을 상시 조회하고, 부동산 앱의 특화 인허가 현황·건물 상세/은행 탭 딥링크와 알림 삭제 동기화를 적용했습니다."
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
