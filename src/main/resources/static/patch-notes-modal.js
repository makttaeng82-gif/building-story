/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.4",
    headline: "기업 경영 진단·증설 비교 · 부서 갈등 6종 · 주식 주문/성과 대폭 강화",
    subtitle: "기업 경영 진단 배너·증설 대안 4종 비교·실상황 부서 갈등 6종·결정 결과 보고서를 도입하고, 주식 주문 가능 수량 분리·예약 연동 취소·투자 성과 모달 및 스마트폰 캘린더/지갑 정확도를 개선했습니다.",
    sections: [
        {
            icon: "🩺",
            badge: "기업 경영 확장",
            title: "경영 진단 · 증설 대안 4종 비교 · 실상황 갈등 6종 · 결정 결과 보고서",
            items: [
                "인프라 가동률 85%+(클라우드/운영팀 병목 구분), 현금 런웨이 6개월 이하, 부서 과부하, 기술부채·안정/보안 주의 시 상단에 경영 진단 배너와 해결 화면 바로가기를 제공합니다.",
                "연산인프라에서 다음 클라우드·예비용량·서비스운영팀 +3명 증원(복리후생비 포함)·조직 자동화 4종의 비용과 실효 증가량을 한눈에 비교하고, 실효 증가 0인 증설 시 재확인 창을 띄웁니다.",
                "출범한 부서 조합과 실제 회사 상황에 맞춰 6종 부서 갈등이 순환하며, 분기 경영보고 상단에 최근 결산·시장 이슈·예비용량·자율운영을 1장으로 요약하는 결정 결과 보고서를 추가했습니다."
            ]
        },
        {
            icon: "📈",
            badge: "주식 · 예약 거래",
            title: "주문 가능 수량 분리 · 예약 연동 취소 · 매매 시뮬레이션 · 투자 성과 모달",
            items: [
                "예수금 기준 매수 가능 수량과 시장 주문 한도를 구분해 안내하고, 체결 예상가·거래 후 주가·예상 수익률 시뮬레이션과 누적 실현손익·승률·월별 성과를 보는 투자 성과 모달을 추가했습니다.",
                "동일 종목의 익절·손절 예약을 한 번에 정리하는 연동 취소 기능과 보유 수량 기준 매도 예약 자동 정리를 적용했으며, 폰 알림·관심종목에서 해당 종목 상세로 바로 이동할 수 있습니다."
            ]
        },
        {
            icon: "📱",
            badge: "스마트폰 · 정확도",
            title: "일정 실시간 동기화 · 개인 순자산 통일 · 비서 진단 연결 · 장애 무사고 보정",
            items: [
                "캘린더에서 직장 월급(1일 입금)과 비서·관리직원 급여(15일 출금), 경영 안건 예정일/결재 가능일을 명확히 분리하고, 날짜 경과 시 D-Day·정렬·긴급도가 새로고침 없이 즉시 갱신됩니다.",
                "지갑의 개인 순자산에 보유 주식 평가액·임대보증금·공모주 청약 대기금을 반영하고 법인 현금을 별도 분리했으며, 1:1 비서 브리핑에서 최우선 경영 진단과 해결 화면 액션 칩을 바로 제공합니다.",
                "중대 장애 미해결 중 무사고 스트릭이 오르던 문제와 처리용량 반올림 초과·SLA 오판을 수정했습니다."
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
