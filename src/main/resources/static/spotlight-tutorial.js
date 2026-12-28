import { showCompanyTab } from "./company-tabs.js?v=1";

const TUTORIAL_NO_AUTO_KEY = "buildingStory.spotlightTutorialNoAuto";
const TUTORIAL_FEATURE_TIPS_KEY = "buildingStory.spotlightFeatureTips";
const TUTORIAL_SEEN_KEY_PREFIX = "buildingStory.spotlightTutorialSeen.";
const FEATURE_TIP_SEEN_PREFIX = "buildingStory.featureTipSeen.";

const FEATURE_TIP_STEPS = {
    stocks: [
        {
            selector: ".stock-market-overview",
            title: "시장부터 살펴보기",
            desc: "종합지수는 시장 전체의 흐름입니다. 개별 종목은 지수와 다르게 움직일 수 있으니, 탭 상단에서 시세 갱신 일정을 확인하고 관심 있는 종목을 따로 살펴보세요.",
            rows: [
                ["종합지수", "시장 전체 흐름"],
                ["상승·하락 종목 수", "움직임이 시장 전반에 퍼졌는지 확인"]
            ]
        },
        {
            selector: ".stock-holding-summary .stock-panel-heading",
            title: "첫 매수 자금 입금하기",
            desc: "개인 현금과 증권 예수금은 따로 관리됩니다. 예수금이 0원이면 투자현황의 입출금을 열어 개인 현금 일부를 증권계좌로 옮기세요. 주문 영역의 예수금 입금을 누르면 1주에 부족한 금액부터 입력됩니다.",
            rows: [
                ["입금", "개인 현금 → 증권 예수금"],
                ["출금", "증권 예수금 → 개인 현금"]
            ]
        },
        {
            selector: ".stock-sidebar .stock-universe-head",
            title: "종목 고르고 비교하기",
            desc: "종목을 선택하면 가운데 차트와 회사 정보, 주문 대상이 함께 바뀝니다. 회사명 검색, 업종 필터, 급등·급락·시가총액·배당률 정렬과 관심종목으로 원하는 후보를 빠르게 좁혀 보세요.",
            rows: [
                ["정렬 · 업종 필터", "급등 순 · 급락 순 · 시가총액 · 변동성 · 배당률 + 업종별 필터"],
                ["관심종목 (★)", "자주 볼 종목을 별표로 모아 관리"]
            ]
        },
        {
            selector: "[data-stock-chart-region] .stock-chart-toolbar",
            title: "차트와 뉴스를 같이 보기",
            desc: "차트 기간을 바꾸면 단기 가격 움직임과 장기 흐름을 구분할 수 있습니다. 뉴스 표시가 있는 날은 눌러 그날의 관련 뉴스를 확인하고, 회사 정보에서 분기 실적도 함께 보세요.",
            rows: [
                ["캔들", "그 기간의 시가·고가·저가·종가"],
                ["연결 뉴스", "가격 움직임을 이해할 단서, 수익을 보장하지 않음"]
            ]
        },
        {
            selector: ".stock-order-form.active .stock-order-shares, .stock-owner-company-action",
            title: "시장가 주문과 자동 예약 주문",
            desc: "매수·매도 탭에서 수량을 입력해 즉시 거래하거나, 「예약」 탭에서 저점 매수·익절·손절 목표가를 미리 걸어둘 수 있습니다. 추가 매수 시 예상 평단가와 수익률 변화도 실시간으로 표시됩니다.",
            rows: [
                ["매매 수수료", "거래금액의 0.3%"],
                ["자동 예약 주문", "다른 화면에 있어도 목표가 도달 시 자동 체결"]
            ]
        },
        {
            selector: ".stock-holding-summary .stock-summary-primary",
            title: "거래 뒤 손익과 포트폴리오 확인",
            desc: "평가손익은 현재 보유 주식의 손익입니다. 투자현황 「포트폴리오」를 열면 실현손익·누적배당과 함께 업종별 보유 비중, 다음 분기 예상 총 배당금까지 한눈에 볼 수 있습니다.",
            rows: [
                ["평가손익 / 실현손익", "보유 중 변동 손익 vs 매도 확정 손익"],
                ["업종 분산 · 배당", "포트폴리오에서 업종 비중 바와 예상 분기 배당 확인"]
            ]
        }
    ],
    company: [
        {
            selector: ".company-band, .company-preparation-hero",
            title: "법인 자금과 현재 단계",
            desc: "설립할 때 개인 현금을 법인 자본금으로 옮깁니다. 설립 이후에는 개인 현금이 아닌 법인 현금으로 운영비를 냅니다. 상단에서 현재 기업 단계와 운영 중인 법인의 현금·매출·영업이익을 확인하세요.",
            rows: [
                ["설립 준비", "이름과 초기 자본금 지정"],
                ["운영 중", "현금 잔액과 손익은 별도로 확인"]
            ]
        },
        {
            selector: ".company-operations-panel .company-panel-head, .company-tutorial-panel, .company-foundation-form",
            title: "창업부터 부서 운영까지",
            desc: "설립 후 창업팀을 꾸리고 첫 제품을 출시하세요. 출시 후에는 조직 및 사업 현황의 부서나 사업을 선택하면 오른쪽에 상세 정보와 가능한 업무가 열립니다.",
            rows: [
                ["핵심제품", "구독 매출과 제품 개선"],
                ["회사 전체 슬롯", "동시에 진행할 수 있는 주요 업무 수"]
            ]
        },
        {
            selector: "[data-company-tabs], .company-preparation-hero",
            title: "업무 진행과 경영 실적 확인하기",
            desc: "제품을 출시하면 [기록] 탭에서 진행 중인 업무, 기업 뉴스, 경영 보고를 확인할 수 있습니다. 월간 정산과 분기 보고에서 수입·지출을 비교하고 다음 투자나 채용을 결정하세요.",
            rows: [
                ["진행 중인 업무", "담당과 남은 기간 확인"],
                ["경영 보고", "실적과 현금 변동 확인"]
            ]
        }
    ]
};

const TUTORIAL_STEPS = [
    {
        selector: ".date-card",
        title: "시간 진행 · 배속 · 연간 결산",
        desc: "게임 시간은 기본 5초마다 1일씩 흐르며, 상단 1x/2x 버튼으로 배속을 바꿀 수 있습니다. Space 키나 일시정지 버튼으로 언제든 시간을 멈출 수 있고, 매년 1월 1일엔 연간 결산 리포트가 발행됩니다.",
        rows: [
            ["진행 속도 · 일시정지", "1x(5초) / 2x(2.5초) · Space 키 즉시 전환"],
            ["월세 · 연간 결산", "매월 1일 정산 · 매년 1월 1일 연간 결산 리포트"],
            ["비서 월급 / 대출 이자", "15일 / 20일"]
        ]
    },
    {
        selector: ".status-grid",
        title: "상단 자산과 평판 현황",
        desc: "현재 보유 현금, 대출 잔액, 총 월세, 평판과 칭호를 한눈에 확인합니다. 평판이 올라갈수록 상위 매물과 다음 도시(세종·대전·부산·인천·서울)가 차례로 해금됩니다.",
        rows: [
            ["현금 · 대출", "가용 자금과 원금 잔액"],
            ["총 월세", "입주 건물 월세 합계"],
            ["평판 · 칭호", "도시·매물 해금 기준"]
        ]
    },
    {
        selector: ".status-card-job",
        optional: true,
        title: "재직 중 직장 업무와 퇴사",
        desc: "시간이 흐르는 동안 「업무 하기」로 이번 달 기준에 맞춰 승인·반려를 고르면 월급이 올라갑니다. 틀려도 감점은 없고, 퇴사하면 업무가 끝나며 퇴직금을 받습니다.",
        rows: [
            ["월급 범위", "최소 75만원 · 건당 50만원 · 6건 300만원 · 최대 9건 450만원"],
            ["매달 기준", "달마다 바뀌는 기준 1줄을 보고 승인(→) 또는 반려(←)"],
            ["퇴사 · 퇴직금", "30일 뒤부터 퇴사 가능 · 퇴직금 = 근무일 × 30만원 · 세종 2호부터는 퇴사 필수"]
        ]
    },
    {
        selector: ".skyline",
        title: "보유 건물과 상세 오버레이",
        desc: "보유 건물 카드를 클릭하면 화면이 늘어나지 않고 카드 바로 아래에 상세 오버레이가 열립니다. 수리요청이 뜨면 1개월 안에 처리해 평판 +5를 챙기세요.",
        rows: [
            ["건물 상세 보기", "건물 카드 클릭"],
            ["전체 비교", "보유 건물 비교"],
            ["1개월 내 수리", "평판 +5 · 퇴거 방지"]
        ]
    },
    {
        selector: ".market-panel",
        opsTab: "market",
        title: "매물 구매와 7단계 시세 평가",
        desc: "매물은 5일마다 갱신되며 현재 시세의 85%(급매)부터 115%(과열)까지 5% 단위 7단계로 등장합니다. 할인·할증은 매입가에만 적용되며, 보유 후에는 현재 시세와 리모델링·재개발을 반영해 평가됩니다.",
        rows: [
            ["할인 (85% ~ 95%)", "급매 85% · 저평가 90% · 소폭 저평가 95% (매입 즉시 차익)"],
            ["할증 (105% ~ 115%)", "소폭 고평가 105% · 고평가 110% · 과열 115%"],
            ["매물 가격 갱신", "5일마다 자동 갱신"]
        ]
    },
    {
        selector: ".secretary-focus",
        title: "비서 합류와 자동 수리",
        desc: "각 도시의 2호 건물을 취득해 비서를 만나고, 호감도 5에 도달하면 담당 도시에 합류합니다. 합류한 비서는 담당 도시의 자동 수리와 특수효과를 맡습니다.",
        rows: [
            ["담당 도시", "비서별 담당 도시 고정"],
            ["숙련도 성장", "자동 수리 범위·속도 강화"],
            ["호감도 성장", "비서 특수효과 수치 강화"]
        ]
    },
    {
        selector: ".info-grid",
        opsTab: "bank",
        title: "최근 기록과 대출 현황",
        desc: "최근 기록에서 월세·수리·뉴스 내역을 확인하고, 대출 현황에서 가용 한도와 월 이자를 관리합니다. 이자를 2개월 연속 연체하면 담보 건물이 강제매각되니 주의하세요.",
        rows: [
            ["가용 한도", "시세×등급 LTV + 임대신용 − 원금"],
            ["우대금리", "신용등급 AAA 3.2% ~ B 6.8%"],
            ["상환/연체", "부분상환 가능 · 2개월 연체 시 강제매각"]
        ]
    },
    {
        selector: ".workspace-reports",
        title: "자산 흐름과 업적",
        desc: "자산 흐름 창에서는 지난달 순자산이 왜 변했는지와 이번 달에 벌고 쓴 돈, 지난 결산을 볼 수 있습니다. 업적 창에서는 플레이 기록과 달성 목표를 확인하세요.",
        rows: [
            ["자산 흐름", "순자산이 변한 이유와 이번 달 수입·지출"],
            ["업적", "성장 목표와 달성 기록"]
        ]
    },
    {
        selector: ".workspace-sections",
        title: "도움말과 화면 이동 단축키",
        desc: "숫자 키로 도시와 주식·기업·도움말을 빠르게 오갈 수 있습니다. 궁금한 수치나 규칙이 생기면 언제든 도움말(단축키 9)을 열어 검색해 보세요.",
        rows: [
            ["도시 이동", "1 ~ 6"],
            ["주식 · 기업", "7 · 8"],
            ["도움말 열기", "9"]
        ]
    }
];

function readLocal(key) {
    try {
        return window.localStorage.getItem(key);
    } catch {
        return null;
    }
}

function writeLocal(key, value) {
    try {
        window.localStorage.setItem(key, value);
    } catch {
        // ignore
    }
}

export function setupSpotlightTutorial({ syncGamePauseState }) {
    const root = document.querySelector("[data-spotlight-tutorial]");
    if (!root) {
        return { open: () => {}, isOpen: () => false };
    }

    const shield = root.querySelector("[data-spotlight-shield]");
    const highlightBox = root.querySelector("[data-spotlight-box]");
    const card = root.querySelector("[data-spotlight-card]");
    const counter = root.querySelector("[data-spotlight-counter]");
    const titleEl = root.querySelector("[data-spotlight-title]");
    const descEl = root.querySelector("[data-spotlight-desc]");
    const rowsEl = root.querySelector("[data-spotlight-rows]");
    const noAutoCheckbox = root.querySelector("[data-spotlight-no-auto]");
    const featureTipsCheckbox = root.querySelector("[data-spotlight-feature-tips]");
    const resetTipsBtn = root.querySelector("[data-spotlight-reset-tips]");
    const prevBtn = root.querySelector("[data-spotlight-prev]");
    const nextBtn = root.querySelector("[data-spotlight-next]");
    const closeBtn = root.querySelector("[data-spotlight-close]");

    const playerId = root.dataset.tutorialPlayer || "default";
    const seenKey = `${TUTORIAL_SEEN_KEY_PREFIX}${playerId}`;
    const viewMode = document.body.dataset.viewMode || "city";
    const featureSteps = FEATURE_TIP_STEPS[viewMode];
    const currentSeenKey = featureSteps ? `${FEATURE_TIP_SEEN_PREFIX}${playerId}.${viewMode}` : seenKey;
    const modeLabel = root.querySelector("[data-spotlight-mode]");
    modeLabel.textContent = `${viewMode === "stocks" ? "주식" : viewMode === "company" ? "기업" : "부동산"} 튜토리얼`;
    const rawSteps = featureSteps || TUTORIAL_STEPS;
    let activeSteps = rawSteps;
    let stepIndex = 0;
    let opsTabBefore = null;

    function resolveActiveSteps() {
        const filtered = rawSteps.filter((step) => !step.optional || Boolean(step.selector && document.querySelector(step.selector)));
        activeSteps = filtered.length > 0 ? filtered : rawSteps;
    }
    resolveActiveSteps();

    function isOpen() {
        return !root.hidden;
    }

    function selectOpsTab(name) {
        document.querySelector(`[data-ops-tab="${name}"]:not(.active)`)?.click();
    }

    /** 카드를 옆에 둘 자리가 없으면 대상을 위로 올려 카드가 그 아래에 놓이게 한다. */
    function scrollToTarget(target) {
        const rect = target.getBoundingClientRect();
        const beside = card.getBoundingClientRect().width + 32;
        const fitsBeside = rect.right + beside <= window.innerWidth || rect.left >= beside;
        if (fitsBeside && rect.top >= 16 && rect.bottom <= window.innerHeight - 16) return;
        const topbar = document.querySelector(".app > .topbar");
        const covered = topbar && !topbar.contains(target) && getComputedStyle(topbar).position === "sticky" ? topbar.offsetHeight : 0;
        window.scrollBy({ top: rect.top - covered - 16, behavior: "instant" });
    }

    function positionSpotlight(target) {
        const vw = window.innerWidth;
        const vh = window.innerHeight;
        const cardRect = card.getBoundingClientRect();
        const cardW = cardRect.width || Math.min(440, vw - 24);
        const cardH = cardRect.height || 380;
        const margin = 14;

        if (!target?.getClientRects().length) {
            highlightBox.hidden = true;
            shield.classList.add("full-dim");
            card.style.left = `${Math.max(12, Math.round((vw - cardW) / 2))}px`;
            card.style.top = `${Math.max(12, Math.round((vh - cardH) / 2))}px`;
            return;
        }

        const rect = target.getBoundingClientRect();
        const pad = 6;
        const boxLeft = Math.max(4, rect.left - pad);
        const boxTop = Math.max(4, rect.top - pad);
        const boxW = Math.min(vw - boxLeft - 4, rect.width + pad * 2);
        const boxH = Math.min(vh - boxTop - 4, rect.height + pad * 2);

        shield.classList.remove("full-dim");
        highlightBox.style.left = `${Math.round(boxLeft)}px`;
        highlightBox.style.top = `${Math.round(boxTop)}px`;
        highlightBox.style.width = `${Math.round(boxW)}px`;
        highlightBox.style.height = `${Math.round(boxH)}px`;
        highlightBox.hidden = false;

        // Place card next to target: prefer right -> left -> bottom -> top -> 대상의 윗부분(아래쪽에 있으면 아랫부분)이 보이는 쪽
        let left;
        let top;
        if (boxLeft + boxW + margin + cardW <= vw - 12) {
            left = boxLeft + boxW + margin;
            top = Math.min(Math.max(12, boxTop), vh - cardH - 12);
        } else if (boxLeft - margin - cardW >= 12) {
            left = boxLeft - margin - cardW;
            top = Math.min(Math.max(12, boxTop), vh - cardH - 12);
        } else if (boxTop + boxH + margin + cardH <= vh - 12) {
            left = Math.min(Math.max(12, boxLeft), vw - cardW - 12);
            top = boxTop + boxH + margin;
        } else if (boxTop - margin - cardH >= 12) {
            left = Math.min(Math.max(12, boxLeft), vw - cardW - 12);
            top = boxTop - margin - cardH;
        } else {
            left = Math.max(12, vw - cardW - 12);
            top = boxTop + boxH / 2 > vh / 2 && boxTop > 100 ? 12 : vh - cardH - 12;
        }

        card.style.left = `${Math.max(12, Math.round(left))}px`;
        card.style.top = `${Math.max(12, Math.round(top))}px`;
    }

    function renderStep(shouldScroll) {
        const step = activeSteps[stepIndex] || activeSteps[0];
        counter.textContent = `${stepIndex + 1} / ${activeSteps.length}`;
        titleEl.textContent = step.title;
        descEl.textContent = step.desc;

        rowsEl.replaceChildren(...step.rows.map(([label, badge]) => {
            const wrap = document.createElement("div");
            const dt = document.createElement("dt");
            dt.textContent = label;
            const dd = document.createElement("dd");
            dd.textContent = badge;
            wrap.append(dt, dd);
            return wrap;
        }));

        prevBtn.disabled = stepIndex === 0;
        nextBtn.textContent = stepIndex === activeSteps.length - 1 ? "완료" : "다음";
        if (noAutoCheckbox) {
            noAutoCheckbox.checked = readLocal(TUTORIAL_NO_AUTO_KEY) === "true";
        }
        if (featureTipsCheckbox) {
            featureTipsCheckbox.checked = readLocal(TUTORIAL_FEATURE_TIPS_KEY) !== "false";
        }

        root.classList.toggle("is-first-step", stepIndex === 0);
        if (step.opsTab) selectOpsTab(step.opsTab);

        const target = step.selector ? document.querySelector(step.selector) : null;
        if (target?.getClientRects().length && shouldScroll) scrollToTarget(target);
        window.requestAnimationFrame(() => positionSpotlight(target));
    }

    function open(startIndex = 0) {
        // 튜토리얼 창과 직장 업무 창이 겹치지 않도록 열린 업무 창을 먼저 닫는다.
        document.querySelector("[data-job-work-dialog][open]")?.close();
        // 강조할 조직표가 있는 탭에서 시작한다.
        if (viewMode === "company") showCompanyTab("run");
        resolveActiveSteps();
        stepIndex = Math.max(0, Math.min(activeSteps.length - 1, startIndex));
        opsTabBefore = document.querySelector("[data-ops-tab].active")?.dataset.opsTab;
        root.hidden = false;
        writeLocal(currentSeenKey, "true");
        syncGamePauseState();
        renderStep(true);
        nextBtn?.focus();
    }

    function close() {
        if (root.hidden) {
            return;
        }
        root.hidden = true;
        highlightBox.hidden = true;
        selectOpsTab(opsTabBefore);
        syncGamePauseState();
    }

    prevBtn?.addEventListener("click", () => {
        if (stepIndex > 0) {
            stepIndex -= 1;
            renderStep(true);
        }
    });

    nextBtn?.addEventListener("click", () => {
        if (stepIndex < activeSteps.length - 1) {
            stepIndex += 1;
            renderStep(true);
        } else {
            close();
        }
    });

    closeBtn?.addEventListener("click", close);

    noAutoCheckbox?.addEventListener("change", () => {
        writeLocal(TUTORIAL_NO_AUTO_KEY, noAutoCheckbox.checked ? "true" : "false");
    });

    featureTipsCheckbox?.addEventListener("change", () => {
        writeLocal(TUTORIAL_FEATURE_TIPS_KEY, featureTipsCheckbox.checked ? "true" : "false");
    });

    resetTipsBtn?.addEventListener("click", () => {
        try {
            window.localStorage.removeItem(seenKey);
            Object.keys(FEATURE_TIP_STEPS).forEach((mode) => {
                window.localStorage.removeItem(`${FEATURE_TIP_SEEN_PREFIX}${playerId}.${mode}`);
            });
            resetTipsBtn.textContent = "기능 안내 기록을 초기화했습니다";
            window.setTimeout(() => {
                resetTipsBtn.textContent = "기능 안내 기록 초기화";
            }, 1800);
        } catch {
            // ignore
        }
    });

    document.addEventListener("keydown", (event) => {
        if (!isOpen()) {
            return;
        }
        if (event.key === "Escape") {
            event.preventDefault();
            close();
        } else if (event.key === "ArrowRight") {
            event.preventDefault();
            nextBtn?.click();
        } else if (event.key === "ArrowLeft") {
            event.preventDefault();
            if (stepIndex > 0) prevBtn?.click();
        }
    });

    const reposition = () => {
        if (!isOpen()) return;
        const step = activeSteps[stepIndex];
        const target = step?.selector ? document.querySelector(step.selector) : null;
        positionSpotlight(target);
    };
    window.addEventListener("resize", reposition);
    window.addEventListener("scroll", reposition, { passive: true });

    document.querySelectorAll("[data-spotlight-tutorial-open]").forEach((btn) => {
        btn.addEventListener("click", () => {
            const parentDetails = btn.closest("details");
            if (parentDetails) parentDetails.open = false;
            open(0);
        });
    });

    const autoEligible = root.dataset.tutorialAutoEligible === "true";
    const autoEnabled = featureSteps ? readLocal(TUTORIAL_FEATURE_TIPS_KEY) !== "false"
        : autoEligible && readLocal(TUTORIAL_NO_AUTO_KEY) !== "true";
    if (autoEnabled && readLocal(currentSeenKey) !== "true" && !document.querySelector("[data-job-work-dialog][open]")) {
        window.requestAnimationFrame(() => open());
    }

    return { open, close, isOpen };
}
