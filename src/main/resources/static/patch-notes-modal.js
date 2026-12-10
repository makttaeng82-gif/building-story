/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.4.1",
    headline: "칭호 도감 · 포트폴리오 개편",
    subtitle: "칭호를 모아 고르고, 투자현황을 범위별로 확인하세요.",
    sections: [
        {
            icon: "🏅",
            badge: "칭호",
            title: "칭호 도감과 선택",
            items: [
                "지금까지 달성한 칭호를 모아 보고 원하는 칭호를 골라 표시할 수 있습니다.",
                "경매·주식·부동산·생활 기록으로 얻는 업적 칭호 16종이 추가되었습니다.",
                "새 칭호를 얻으면 짧은 승급 배너가 표시되고, 타임라인에서 획득 시점을 볼 수 있습니다."
            ]
        },
        {
            icon: "📈",
            badge: "주식",
            title: "포트폴리오 범위 선택",
            items: [
                "포트폴리오 버튼에서 전체·이 주식·업종별을 골라 실현손익·배당·수수료를 확인합니다.",
                "종목·업종을 직접 선택할 수 있고, 전체 평가금액·전체 평가손익으로 라벨을 구분했습니다.",
                "매수·매도 예상 블록을 세 줄로 통일해 보유 주식이 없어도 같은 디자인으로 표시합니다."
            ]
        },
        {
            icon: "✨",
            badge: "편의",
            title: "입출금과 예약 주문",
            items: [
                "이체 금액에 콤마가 자동으로 붙고 조 단위 표기가 적용됩니다. 초과 입력은 안내 후 보정됩니다.",
                "예약 주문은 같은 종목·같은 유형 중복과 보유 수량 초과를 막고, N/15 한도를 보여줍니다."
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
    if (`v${document.body.dataset.gameVersion}` !== CURRENT_PATCH_NOTES.version) return;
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
