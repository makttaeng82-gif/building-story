/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.1",
    headline: "4대 기업 전략 밸런스 개편 · 안정성 대폭 강화 · 주식/기업/경매 결함 수정",
    subtitle: "초격차 AI·대중 플랫폼 저가 공략·프리미엄 전략 균형을 재조정하고, 심층·극한 검수에서 발견된 핵심 결함을 모두 수정했습니다.",
    sections: [
        {
            icon: "⚖️",
            badge: "기업 밸런스",
            title: "4대 기업 전략 균형 튜닝 (초격차 AI · 저가 공략 · 프리미엄)",
            items: [
                "초격차 AI: 시장 평균을 웃도는 고벤치마크 달성 시 프로·맥스 고가 요금제 업셀 보너스(초격차 노선 1.35배 시너지)가 적용되어 R&D 투자가 매출로 환원됩니다.",
                "저가 점유율 공략·대중 플랫폼: 단가 부담을 완화(-8%)하고 시장 성장(+18% / 대중 +6%)과 월간 점유율 최대 상승폭(+1.6%p)을 확대해 박리다매 전략이 실제로 성립합니다.",
                "프리미엄 고마진: 단가 +14% · 대중 매력 -15%로 조정해 전략별 선택의 재미와 균형을 맞췄습니다."
            ]
        },
        {
            icon: "🏢",
            badge: "기업 안정성",
            title: "운영중단 재가동 · 결재 데스크 · 딜레마 12종 순환 · 장애 정산 보호",
            items: [
                "운영 기업 및 상용화 개발 중 현금이 고갈돼 중단됐을 때, 화면 상단 긴급 재가동 배너에서 부족액을 확인하고 즉시 개인 유상증자로 재가동할 수 있습니다.",
                "오늘의 결재 데스크 부서 갈등 중재 404 오류, B2B 구축 중 치명 장애 동시 발생 시 월 정산 롤백, 0원 주총 원장 오차, 일반 딜레마 12종 순환 오류를 모두 해결했습니다.",
                "제품 개선·단기 사업의 예상 기간과 비용 안내, 비서 전략 대화·부서 업무·딜레마 완료 결과 문구를 실제 적용 수치와 100% 일치시켰습니다."
            ]
        },
        {
            icon: "📈",
            badge: "주식 · 경매 · 스마트폰",
            title: "주식 개방일·공모주·차트 마커 · 경매 중복 인상 차단 · 스마트폰 계정 분리",
            items: [
                "주식 개방 예약일이 조건 달성 당일(+2일)에 정확히 저장되며, NPC 공모주 상장 예정일과 실제 배정 시장일을 일치시켰습니다.",
                "비시장일 배당 지급 시 차트 D 마커가 즉시 표시되고, 장기 차트에서도 과거 전체 분기의 실적(E)·배당(D) 마커가 유지됩니다.",
                "경매 동시 인상 중복 제출을 차단하고, 기업·주식 화면에서 도시 부동산 속보 때문에 모달 없이 시간이 멈추는 현상과 계정 전환 시 스마트폰 설정 공유 문제를 해결했습니다."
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
