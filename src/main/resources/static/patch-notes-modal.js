/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.3.6",
    headline: "기업 임대 협상 개편 · 신규 BGM 6곡 추가",
    subtitle: "건물주이야기가 더 풍부한 협상과 사운드로 업데이트되었습니다.",
    sections: [
        {
            icon: "🏢",
            badge: "NEW",
            title: "기업 숙소 임대 협상 & 종이 계약서 개편",
            items: [
                "대기업(수리 면제) · 컨설팅(준프리미엄 · 노후 +90일) · 스타트업(고수익 · 수리 2배 · 노후 +180일) 3개 유형으로 재편했습니다.",
                "최대 3회 쌍방향 역제안(1% 미세조정), 상대방 마지노선 선언, 양보 시 불쾌감 완화, 고월세 건물 페널티가 추가되었습니다.",
                "자필 서명 · 도장 날인 효과음과 체결/결렬/합의 파기(농락) 전용 팝업이 추가되며, 공실 5채 이상 시 제안 빈도와 동시 한도가 상향됩니다."
            ]
        },
        {
            icon: "🎵",
            badge: "SOUND",
            title: "신규 배경음악 6곡 추가 & BGM 설정 개편",
            items: [
                "오케스트라 마림바 · 일렉기타 그루브 · 재즈 펑크 라운지 등 6곡이 추가되어 총 10곡을 감상할 수 있습니다.",
                "설정 창에서 순차/셔플 재생, 전체 선택/현재곡만, 2열 트랙 리스트와 재생 중 하이라이트를 지원합니다."
            ]
        },
        {
            icon: "📈",
            badge: "STOCK",
            title: "주식 · 공모주 편의성 개선",
            items: [
                "공모주 청약 시 거래내역 최상단에 청약대기 내역이 즉시 표시되며, 배정 결과 팝업이 모든 탭에서 정상 안내됩니다.",
                "보유종목 상단(비중 · 수량 · 평가손익 · 평가금액) 클릭 정렬과 날짜 경과 시 거래내역/시장뉴스 탭 유지가 적용되었습니다."
            ]
        },
        {
            icon: "👩‍💼",
            badge: "GROWTH",
            title: "비서 육성 · 실무 교육 · 총괄 사택 & 기업 기여도",
            items: [
                "보유 비서 목록에 기업 설립 준비도(숙련도·호감도 30 진행률)와 월 총 비서 급여 안내를 추가했습니다.",
                "배치 도시 매월 1일 숙련도 +1 및 15일 쿨타임 소액 실무 교육(숙련도 경험치 +2)으로 수동 수리 시에도 꾸준히 육성할 수 있습니다.",
                "6번 비서 서울 4번 거주 시 👑 총괄비서 전용 사택(수리 면제 · 기업 총괄 효율 +5%) 특전이 적용되며, 기업 화면에 비서 실시간 기여도와 급여 체불 패널티가 표시됩니다."
            ]
        },
        {
            icon: "✨",
            badge: "QoL",
            title: "알림 · UI 쾌적화",
            items: [
                "알림 금액을 조 · 억 · 만 단위로 깔끔하게 표기하고, 토스트를 최대 5개 · 반짝임 없이 더 여유롭게 표시합니다.",
                "날짜가 지날 때 배경 계절 파티클이 끊기지 않도록 개선했으며, 일반 임차인 입주 보호 기간을 45일로 조정했습니다."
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
