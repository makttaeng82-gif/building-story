const GROUPS = [
    ["부동산", [
        ["lease-offer", "특수임대 제안 · 계약", /특수\s*임대|임대차\s*제안/],
        ["tenant-leaving", "퇴거 · 퇴거 예고", /퇴거/],
        ["tenant-arrival", "입주 · 공실", /입주|공실/],
        ["rent-setting", "임대료 · 계약 방식 변경", /(?:월세|임대료).*(?:조정|변경)|계약 방식/],
        ["building-repair", "수리 요청 · 완료", /수리|노후도/],
        ["building-renewal", "재개발 · 리모델링", /재개발|리모델링|사업시행인가/],
        ["building-auction", "경매 · 입찰", /경매|낙찰|입찰|유찰/],
        ["building-deal", "건물 매매 · 급매", /급매|건물.{0,15}(구매|매입|매각|매도|매매|판매)|매물|매입 완료|매각 완료/],
        ["property-market", "부동산 시세 · 동향", /부동산|시세 동향/]
    ]],
    ["주식", [
        ["stock-delisting", "거래 정지 · 상장폐지", /상장\s*폐지|거래\s*(정지|재개)|관리종목/],
        ["stock-ipo", "상장 · 공모주 · 청약", /IPO|상장(?!\s*(?:사|기업|폐지))|공모|청약/i],
        ["stock-earnings", "상장사 실적 · 공시", /상장\s*(?:사|기업)|분기\s*실적|실적\s*공시|주주총회 투표/],
        ["stock-orders", "주문 · 체결 · 취소", /예약.{0,12}(매수|매도|체결|취소|등록)|예약주문|주문|(?:매수|매도)\s*(?:완료|실패|\d+주)|주식\s*(?:매수|매도)|주주가 됐습니다/],
        ["stock-market", "주가 · 주식 시장 속보", /주가|주식|증시|코스피|코스닥|급등|급락|폭등|폭락/]
    ]],
    ["기업", [
        ["company-incident", "장애 · 운영 중단", /장애|SLA|운영 중단|영업 중단/],
        ["company-contract", "고객 계약 · 납기", /고객사|구축|검수|시험계약|납기|계약 갱신|계약 서비스/],
        ["company-project", "제품 개발 · 프로젝트", /프로젝트|제품 개발|제품 출시|상용화/],
        ["company-construction", "인프라 · 공사", /데이터센터|인프라|착공|완공|공사/],
        ["company-staff", "기업 채용 · 인사", /기업\s*근무|핵심인력|핵심 직원|팀원|인력|직원\s*(?:채용|퇴사)|인사 발령/],
        ["company-finance", "기업 실적 · 투자 · 자금", /기업.{0,8}(정산|결산|투자|매출)|법인세|법인\s*(?:자금|조달금)|월 매출|출자|유상증자|자사주/],
        ["company-general", "기업 설립 · 운영", /기업|법인/]
    ]],
    ["자금", [
        ["cash-in", "증권계좌 입금", /^(?:입금액|[\d,.]+[^·]*원\s*입금)|증권계좌\s*입금/],
        ["cash-out", "증권계좌 출금", /^(?:출금액|[\d,.]+[^·]*원\s*출금)|증권계좌\s*출금/],
        ["rent-income", "월세 입금", /^월세\s*[+]\s*[\d.,]+.*원|월세\s*(?:수입|입금|정산)/],
        ["salary-income", "내 월급 · 급여 입금", /^(?:월급|급여)\s*[+]|월급.{0,8}(수령|입금)|급여\s*입금/],
        ["staff-salary", "비서 급여", /비서.{0,12}(급여|월급)/],
        ["manager-salary", "관리직원 급여", /관리직원.{0,12}(급여|월급)/],
        ["deposit", "임대 보증금 수령 · 반환", /보증금/],
        ["debt-warning", "대출 연체 · 압류 · 강제매각", /(?:대출|이자).{0,10}(연체|실패)|압류|강제\s*매각/],
        ["loan-interest", "대출 이자 납부", /대출\s*이자|^이자\s*[-+]/],
        ["loan-renewal", "대출 재심사 · 갱신", /대출.*(?:재심사|갱신)/],
        ["loan-principal", "대출 실행 · 원금 상환", /대출\s*(?:실행|상환|원금)|원금\s*상환/],
        ["dividend", "배당", /배당/],
        ["support", "지원금", /지원금/],
        ["expense", "관리비 · 운영비 · 기타 지출", /관리비|운영비|광고비|기부|사치품|고급품/],
        ["reports", "기타 정산 · 보고", /^월간 정산$|연간 보고|^순수익/]
    ]],
    ["비서 · 직장", [
        ["secretary-gift", "선물 · 호감도", /선물|호감도/],
        ["secretary-training", "교육 · 숙련도", /실무\s*교육|숙련도/],
        ["secretary-management", "비서 · 관리직원 배치와 고용", /비서|관리직원/],
        ["employment", "취업 · 퇴사 · 승급", /취업|퇴사|퇴직|사직|승급/]
    ]],
    ["게임 안내", [
        ["reputation", "평판 · 칭호", /평판|칭호/],
        ["progress", "도시 이동 · 해금 · 업적", /지역.{0,8}(변경|이동)|도시.{0,8}(변경|이동)|이동 완료|해금|업적|달성/],
        ["warnings", "기타 경고 · 처리 실패", null],
        ["other", "기타 안내", null]
    ]]
];

const TYPES = GROUPS.flatMap(([, types]) => types);
const LABELS = new Map(TYPES.map(([id, label]) => [id, label]));
const PRIORITY_TYPES = ["debt-warning", "staff-salary", "manager-salary", "dividend", "building-renewal", "stock-delisting"];
const PRIORITY_RULES = PRIORITY_TYPES.map((id) => TYPES.find(([type]) => type === id));

export function toastTypeLabel(type) {
    return LABELS.get(type);
}

export function classifyToastType(text) {
    const match = PRIORITY_RULES.find(([, , pattern]) => pattern.test(text))
        ?? TYPES.find(([, , pattern]) => pattern?.test(text));
    return match?.[0];
}

export function buildToastTypeControls(root) {
    const groups = [];
    for (const [title, types] of GROUPS) {
        const fieldset = document.createElement("fieldset");
        const legend = document.createElement("legend");
        const groupLabel = document.createElement("label");
        const groupInput = document.createElement("input");
        groupInput.type = "checkbox";
        groupLabel.append(groupInput, `${title} 전체`);
        legend.append(groupLabel);
        const options = document.createElement("div");
        const inputs = types.map(([id, label]) => {
            const option = document.createElement("label");
            const input = document.createElement("input");
            input.type = "checkbox";
            input.value = id;
            option.append(input, label);
            options.append(option);
            return input;
        });
        fieldset.append(legend, options);
        root.append(fieldset);
        groups.push({ groupInput, inputs });
    }
    return groups;
}
