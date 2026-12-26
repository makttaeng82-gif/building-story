/*
 * 패치 후 인게임 첫 진입 시 주요 변경사항을 1회만 안내하는 업데이트 모달.
 * 새 버전 배포 시 CURRENT_PATCH_NOTES.version과 항목만 갱신하면 자동 표시된다.
 */
// 화면에 이미 떠 있거나 그림을 읽은 뒤 곧 열릴 창. 장면은 열리기 전에도 문서에 있다.
const PENDING_WINDOWS = [
    "dialog[open]", "[data-spotlight-tutorial]:not([hidden])", ".event-modal-backdrop:not([hidden])",
    "[data-building-deal]:not([hidden])", "[data-city-opening]", "[data-stock-opening]",
    "[data-redevelopment-scene]", "[data-chief-residence-scene]", "[data-founding-story-scene]",
    "[data-resign-scene]"
].join(",");
const SEEN_VERSION_KEY = "buildingStory.seenPatchVersion";

export const CURRENT_PATCH_NOTES = {
    version: "v0.6.0",
    headline: "주식 개편 · 기업 경쟁 · 도시 장면과 날씨",
    subtitle: "뉴스를 읽고 판단하는 주식, 선택과 경쟁이 있는 기업, 날씨와 현장 소리가 더해졌습니다.",
    sections: [
        {
            badge: "주식",
            title: "뉴스는 단서로 · 상장사 경영 결정 · 주주 등급과 투표",
            items: [
                "뉴스에 정답이 적혀 있지 않습니다. 미확인 기사가 나온 뒤 시간이 지나 결론이 밝혀지며, 회사의 현금·부채·실적을 보고 직접 판단합니다.",
                "상장기업이 분기마다 스스로 투자·배당·차입 같은 경영 결정을 내리고, 결과가 재무와 주가에 남습니다. 큰일이 생기면 경쟁 종목에도 영향을 줍니다.",
                "종목 화면의 「최근 4분기」에서 소식, 실적, 배당을 한 줄로 이어 봅니다. 위험한 종목일수록 평균 수익과 손실 위험이 함께 커집니다.",
                "보유 지분에 따라 회사별 주주 등급 명패가 생기고, 주주총회 투표가 배당에 반영됩니다."
            ]
        },
        {
            badge: "기업",
            title: "첫 개발 선택 · 고객사 즉시 계약 · 경쟁 3사 · 구역 접기",
            items: [
                "첫 제품을 개발하는 4개월 동안 방향, 시제품 시험, 출시 시점과 방식을 고를 수 있고 출시 장면이 이어집니다.",
                "고객사 목록에서 회사를 골라 바로 계약할 수 있고, 중견기업용 중견계약이 새로 열렸습니다.",
                "부서 업무마다 얻는 것과 잃는 것이 함께 따르도록 바꾸고, 낮춘 퇴사 위험이 다음 달에 되돌아가던 문제를 고쳤습니다.",
                "경쟁 3사가 분기마다 성공과 실패를 겪으며 순위를 다투고 공세에 대응할 수 있습니다. 기업 화면 구역을 접어 두고 인사팀 채용 안내도 볼 수 있습니다."
            ]
        },
        {
            badge: "장면·날씨·소리",
            title: "도시 장면 5종 · 비와 함박눈 · 현장 소리와 입금음",
            items: [
                "새 도시 개방, 기업 상장식, 입주한 건물 수만큼 밝아지는 도시, 매달 1일 월세 받는 날, 리모델링 반짝임 장면이 추가됐습니다.",
                "도시마다 4~6일씩 비나 겨울 함박눈이 내리고 서서히 갭니다. 배경음악·효과음 음량을 맞추고 입금음을 금액별 3단계로 나눴습니다.",
                "도시 저녁·비·겨울 바람·사무실 현장 소리가 화면에 맞춰 흐릅니다. 날씨 화면은 설정의 '계절 효과', 현장 소리는 '현장 소리'에서 각각 끌 수 있습니다."
            ]
        },
        {
            badge: "직장 업무",
            title: "재직 중 서류 판정으로 월급 올리기",
            items: [
                "재직 중에 시간이 흐르는 채로 상단 직장 카드의 '업무 하기'에서 서류를 승인·반려할 수 있습니다. 퇴사하면 업무도 끝납니다.",
                "매달 기준이 바뀌며 틀려도 감점은 없습니다. 초반 가이드와 튜토리얼에도 안내를 넣었습니다."
            ]
        },
        {
            badge: "달라진 수치",
            title: "기존 저장에서 바뀌는 규칙 안내",
            items: [
                "재직 중 월급은 완료 건수(건당 50만원)에 따라 최소 75만원, 6건 300만원, 최대 9건 450만원으로 바뀌었습니다. 기존 저장은 업무를 시작하기 전 첫 달만 300만원을 그대로 받습니다.",
                "주식 뉴스는 다음 갱신이 아니라 나온 날의 5일봉에 바로 반영됩니다.",
                "자발적 퇴사 퇴직금은 경과일당 30만원으로 조정했습니다.",
                "글로벌기업 승급 월 반복매출 조건을 10조원에서 5조원으로 낮추고, 글로벌기업 계약 한도를 12건으로 조정했습니다.",
                "기업계약의 처리용량 부담을 5분의 1(용량 1단위당 월 이용료 10만원)로 줄이고, 대형계약(10~13%)과 전략계약(12~15%) 이용료를 맞췄습니다. 이미 맺은 계약은 유지됩니다."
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
    // 이제 막 시작한 사람은 달라진 점을 알 필요가 없다. 튜토리얼만 보여 준다.
    if (Number(document.body.dataset.elapsedDays) <= 1) {
        try {
            window.localStorage.setItem(SEEN_VERSION_KEY, CURRENT_PATCH_NOTES.version);
        } catch {}
        return;
    }

    window.setTimeout(() => {
        // 다른 중요 팝업(공모주 결과, 튜토리얼, 연간 결산 등)이 이미 열려 있으면 겹치지 않게 보류
        if (document.querySelector(PENDING_WINDOWS)) return;
        const dialog = createPatchNotesDialog();
        if (!dialog.open) {
            try {
                dialog.showModal();
            } catch {}
        }
    }, 350);
}
