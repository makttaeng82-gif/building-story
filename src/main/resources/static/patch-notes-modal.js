/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.6",
    headline: "서울 AI 창업 스토리 · 본사 사옥 Lv.1~5 & 해외 4대 거점 · 경쟁 3사 레이스 · 스마트폰/기업/도움말 전면 고도화",
    subtitle: "서울 2~4호 창업 스토리와 4컷 컷씬, 본사 사옥·해외 4대 거점·정밀 세계지도·경쟁 3사 라이벌 시스템을 신설하고, 스마트폰 대화 상황 필터·'지금 할 일' 가이드, 기업 인프라·자율운영·딥링크 UX, 도움말 9개 분류 체계를 전면 개편했습니다.",
    sections: [
        {
            icon: "🎬",
            badge: "창업 스토리",
            title: "서울 2~4호 AI 창업 스토리(1~2막) & 4컷 컷씬",
            items: [
                "서울 2호 매입 시 AI 창업 구상 4컷 컷씬, 서울 3호 매입 시 AI 연구팀 미팅 및 정부 창업 지원금 100억원 지급 이벤트가 진행됩니다.",
                "서울 4호(여의도) 확보 후 180일 준비 기간(제2막) 동안 스마트폰 [회사] 앱의 창업 준비 보드, 비서 1:1 단계별 보고, D-90 언론 공개/비공개 루머 분기를 통해 창업 준비 흐름을 이어갑니다.",
                "AI 기업 출범 직후 4컷 축하 컷씬이 재생되며, 기존 세이브와의 호환성을 유지합니다."
            ]
        },
        {
            icon: "🏢",
            badge: "사옥·글로벌",
            title: "본사 사옥 Lv.1~5 · 해외 4대 거점 3단계 · 정밀 세계지도 · 경쟁 3사",
            items: [
                "상단 「사옥」 탭을 신설하고 본사 Lv.1~5 및 도쿄·실리콘밸리·런던·싱가포르 9종 건축 일러스트와 Natural Earth 110m 정밀 세계지도(실시간 연결선 펄스·호버 툴팁·거점 클릭 이동)를 추가했습니다.",
                "본사 사옥은 착공금 40% + 월 분할납부로 Lv.5까지 증축할 수 있으며, 클라우드 요금 할인(최대 8%, 싱가포르 합산 최대 11%)·플랫폼 수수료·사무비 절감·B2B 단가·이직 방어·EV 자산가치가 연동됩니다.",
                "도쿄·실리콘밸리(성장기업+)와 런던·싱가포르(대기업+)에 원하는 순서대로 동시 최대 2곳까지 3단계(현지 정부 협상 3안 → 표준/대형 토지 매입 → 분할 건설) 진출 및 Lv.2~3 증축·대형 부지 확장이 가능합니다.",
                "프론티어AI·모두AI·트러스트랩 경쟁 3사도 사옥과 해외 거점에 입주하며, 빈 도시 최초 개소 시 선발 주자 브랜드 +3, 경쟁사 입주 도시는 후발 우대(협상 -1개월), 추월 시 맞대응 속보와 15종 사옥 고유 이벤트가 비서 1:1 문자로 도착합니다."
            ]
        },
        {
            icon: "📱",
            badge: "스마트폰·대화",
            title: "단체방 2줄 '지금 할 일 🧭' · 상황 맞춤 대화 대폭 확충 · 라이트모드 정비",
            items: [
                "비서실 단체방 하단 버튼을 2줄(3×2)로 개편하고 실시간 1순위 행동과 원클릭 이동 칩을 제공하는 '지금 할 일 🧭' 기능을 추가했습니다.",
                "단체방 '수고했어'/'회식 쏜다'를 각 8종으로, '요즘 다들 어때?'와 비서 1:1 '업무 수다'에 최신 사옥·해외지사·라이벌·특화·신용등급 대사를 대폭 확충하고, 현재 게임 단계(주식·대출·특화·성장·해외지사·상장)에 맞는 대화만 노출되도록 상황 필터링을 적용했습니다.",
                "비서 1:1 브리핑이 부서 현황 ↔ 사옥·일정으로 순환하며 자율운영 상태(월 2건 한도·현금선)와 담당 진단만 정확히 안내하고, 라이트모드 입력창·알림 탭 미읽음 배지·긴급 사옥/라이벌 푸시 우선순위·1:1 DM 2열 버튼 정렬을 정비했습니다."
            ]
        },
        {
            icon: "🏭",
            badge: "기업 UX 개선",
            title: "연산 인프라·B2B 수치 안내 · 자율운영 현황 바 · 상세 딥링크 포커싱",
            items: [
                "연산 인프라 패널에 외부 클라우드(임대) vs 자체 연산망(사내 IDC) 차이와 운영팀 한도·실제 처리한도(min) 가이드를 추가하고, B2B 계약의 필요/여유 연산량·B2C 잠식·예상 월 순증익과 수요/실제 점유율 분리 표기를 도입했습니다.",
                "기업 명령 확인 모달에 '업무 슬롯' 점유 여부를 추가하고, 오늘의 결재 데스크에 자율운영 집행 시점(매월 1일)·안전 현금선 충족 여부·예정/보류 카드 배지를 표시했습니다.",
                "상단 KPI에 요금제별 유료 이용자와 총 월 인건비, 가운데 표에 부서 '(전문성 : N)'과 비서 기업 직책을 표기했으며, GROWTH MILESTONE·경영 진단·증설 대안 버튼이 정확한 서브탭과 실행 카드로 바로 포커싱되도록 개선했습니다.",
                "단기사업/기업계약 제안 0건 시 '제안 없음' 표기, 조직 자동화 잠금 사유 수치화, 전배 인원 다크모드 가독성, 1:1 면담 되돌리기 제거 및 비정상 직원명 보정을 반영했습니다."
            ]
        },
        {
            icon: "📖",
            badge: "도움말 개편",
            title: "도움말 9개 전용 분류 재편 · 내용 전용 검색 하이라이트 · 커스텀 비서명",
            items: [
                "기존 '주식·기업'을 '주식 시장'·'AI 기업'·'사옥·해외거점'·'비서·스마트폰' 등 9개 전용 카테고리로 분리하고 전체 도감 정보를 도움말 내부에 통합했습니다.",
                "현재 보고 있는 화면(주식·기업·사옥)에 맞는 도움말 탭이 자동으로 열리며, 검색 시 분류명을 제외한 본문 일치 항목만 노란색 하이라이트로 강조되고 직접 설정한 비서 이름이 도감·검색에 자동 반영됩니다."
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
