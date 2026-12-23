/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.5.7",
    headline: "건물 매매·주식·기업·사옥·승급 장면 추가 · 기업 '지금 할 일'",
    subtitle: "건물을 사고팔 때, 주식이 체결될 때, 기업의 중요한 순간마다 장면과 녹음된 소리를 넣었습니다. 기업 화면에서는 지금 무엇을 해야 하고 그 결과가 어땠는지 바로 볼 수 있습니다.",
    sections: [
        {
            icon: "🔑",
            badge: "장면 연출",
            title: "계약서와 열쇠, 불이 켜지는 건물, 새로 다는 현판",
            items: [
                "건물을 사면 계약서에 도장을 찍고 열쇠를 받은 뒤 건물에 불이 켜집니다. 팔면 불이 꺼지고 산 값과 판 값의 차이를 보여 줍니다. 경매로 낙찰받아도 구매 장면이 나옵니다.",
                "주식이 체결되면 전표가, 기업의 중요한 결정에는 결재서가 나옵니다. 사옥 착공과 완공, 기업 승급에도 장면이 있습니다.",
                "전체 화면 장면은 누르거나 Enter로 넘길 수 있고, 설정에서 끌 수 있습니다."
            ]
        },
        {
            icon: "🏭",
            badge: "기업 안내",
            title: "'지금 할 일' · 정산 결과 · 승급 카드 · 초반 안내",
            items: [
                "기업 화면 위쪽의 '지금 할 일'이 가장 급한 문제와 해결 방법을 알려 줍니다. 클라우드 변경과 운영팀 채용의 비용, 적용 시점, 예상 이용자를 비교할 수 있습니다.",
                "매월 정산 뒤 내 결정으로 늘어난 이용자를 '최근 정산'에서 확인할 수 있습니다.",
                "승급하면 새로 열린 기능, 달라진 규칙, 다음에 할 일을 카드로 보여 줍니다.",
                "첫 정산과 첫 분기 보고를 안내하고, 급한 문제가 없을 때도 할 일을 하나 골라 줍니다."
            ]
        },
        {
            icon: "🖥️",
            badge: "화면 정리",
            title: "기업 상세 화면 · 어두운 화면 글자색 · 휴대폰 경매 창",
            items: [
                "기업 상세 화면의 작은 글자를 키우고, 잘리거나 단어 중간에서 끊기던 글자를 고쳤습니다.",
                "어두운 화면에서 잘 보이지 않던 입력칸과 버튼의 글자색을 고쳤습니다.",
                "휴대폰 경매 창에서 금액이 한 글자씩 세로로 쪼개지고, 떠 있는 단추가 입찰 버튼을 가리던 문제를 고쳤습니다."
            ]
        },
        {
            icon: "🔊",
            badge: "소리·알림",
            title: "효과음과 체결 알림 수정",
            items: [
                "볼륨을 한 번도 조절하지 않으면 효과음이 들리지 않던 문제를 고쳤습니다.",
                "주식 매수·매도와 일부 기업 결정 뒤에 결과 알림이 나오지 않던 문제를 고쳤습니다."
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
