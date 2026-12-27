/*
 * 기업 화면 낱말 풀이. 도움말과 기업 화면이 같은 글을 함께 쓴다.
 * 각 항목: term(화면 단어), text(쉬운 풀이 세 문장 이내), topicId(자세한 도움말 주제 id)
 */
export const COMPANY_TERMS = [
    {
        id: "glossary-money",
        title: "돈 낱말 (매출·비용·세금)",
        summary: "기업 화면에서 돈을 세는 말을 쉬운 말로 풀었습니다. 자세한 규칙은 각 낱말의 도움말 버튼에서 보세요.",
        terms: [
            { term: "영업이익", text: "번 돈에서 회사를 돌리는 데 쓴 돈을 뺀 것입니다. 빌린 돈의 이자는 빼지 않았습니다. 매출을 늘리거나 비용을 줄여 올립니다.", topicId: "company-settlement" },
            { term: "매달 구독 매출", text: "유료 이용자가 매달 내는 구독료를 모두 더한 돈입니다. 단기사업과 기업계약 수입은 들어가지 않습니다. 이용자를 늘리거나 비싼 요금제로 옮겨 올립니다.", topicId: "company-stages" },
            { term: "법인세", text: "석 달마다 버는 돈에서 내는 세금입니다. 빌린 돈 이자를 뺀 이익이 있을 때만 냅니다. 런던 지사나 전략재무 비서로 줄입니다.", topicId: "company-settlement" },
            { term: "회사채", text: "회사가 이자를 주기로 하고 빌린 돈입니다. 신용등급이 좋을수록 이자가 쌉니다. 갚지 못하면 회사가 멈춥니다.", topicId: "company-funding" },
            { term: "신용등급", text: "회사가 돈을 빌릴 때 매기는 신용 점수입니다. 높을수록 회사채 이자가 낮아집니다. 현금을 쌓고 빚을 갚아 올리며, 내 신용등급과는 다릅니다.", topicId: "company-funding" },
            { term: "차환", text: "비싼 회사채를 더 싼 이자의 빚으로 바꾸는 일입니다. 신용등급이 오르면 이자를 줄일 수 있습니다.", topicId: "company-funding" },
            { term: "배당", text: "분기 이익의 일부를 주주에게 나눠 주는 돈입니다. 내 지분만큼 내 현금으로 받습니다. 이익이 적거나 빚을 못 갚으면 줄 수 없습니다.", topicId: "company-funding" },
            { term: "운영중단 · 미지급", text: "내야 할 돈을 다 못 내 회사가 멈춘 상태입니다. 못 낸 돈은 미지급으로 남고 하던 일도 중단됩니다. 내 돈을 회사에 넣어 다시 움직일 수 있습니다.", topicId: "company-settlement" }
        ]
    },
    {
        id: "glossary-users-service",
        title: "이용자·서비스 낱말",
        summary: "이용자와 서비스 상태를 나타내는 말을 풀었습니다. 자세한 규칙은 각 낱말의 도움말 버튼에서 보세요.",
        terms: [
            { term: "점유율", text: "전체 이용자 가운데 우리 회사가 가진 몫입니다. 높을수록 매출이 늘어납니다. 좋은 제품과 광고, 저렴한 가격으로 올립니다.", topicId: "company-rival-race" },
            { term: "안정성", text: "서비스가 멈추지 않고 버티는 힘입니다. 낮으면 장애가 잦고 비싼 요금제 조건에 걸립니다. 장애 훈련과 서비스 안정화로 올립니다.", topicId: "company-product-stats" },
            { term: "완성도", text: "제품 기능이 얼마나 갖춰졌는지 나타내는 점수입니다. 높으면 비싼 요금제와 기업계약을 맺기 쉬워집니다. 개발팀 업무와 제품 개선으로 올립니다.", topicId: "company-product-stats" },
            { term: "보안성", text: "개인 정보와 서비스를 안전하게 지키는 힘입니다. 낮으면 보안 사고가 나기 쉽고 계약 조건에 걸립니다. 장애 훈련과 보안 업무로 올립니다.", topicId: "company-product-stats" },
            { term: "브랜드", text: "사람들이 우리 회사를 얼마나 잘 알고 믿는지 나타냅니다. 높으면 시장 경쟁과 계약에 유리합니다. 광고와 인터뷰, 상을 받아 올립니다.", topicId: "company-dept-actions" },
            { term: "마케팅효과", text: "광고와 홍보로 사람들의 관심을 얼마나 끌었는지 나타냅니다. 높으면 이용자와 계약이 늘기 쉽습니다. 광고비를 늘리거나 홍보 업무로 올립니다.", topicId: "company-policy" },
            { term: "이탈", text: "고객이나 직원이 회사를 떠나는 일입니다. 직원은 퇴사 위험, 고객은 계약 갱신으로 따로 관리합니다. 면담과 처우 개선으로 줄입니다.", topicId: "company-departments-talent" },
            { term: "갱신", text: "기업계약이 끝난 뒤 다시 계약하는 일입니다. 다시 맺으면 약속 위반 횟수가 0으로 돌아갑니다. 고객이 만족하도록 약속을 지키면 유지됩니다.", topicId: "company-projects-contracts" },
            { term: "약속 위반 (SLA)", text: "기업계약에서 약속한 서비스 기준을 못 지킨 횟수입니다. 두 번 쌓이면 계약이 중간에 끝나고 벌금이 붙습니다. 장애와 과부하를 막아 피합니다.", topicId: "company-projects-contracts" },
            { term: "전환율", text: "무료로 쓰던 사람이 돈을 내는 이용자로 바뀌는 비율입니다. 게임에서는 대화 문구에만 쓰이고 따로 계산하지 않습니다. 실제 이용자는 요금제와 성능으로 늘어납니다.", topicId: "company-policy" },
            { term: "해지율", text: "쓰던 고객이 서비스를 그만두는 비율입니다. 게임에서는 대화 문구에만 쓰이고 고객 이탈은 계약 규칙으로 처리합니다.", topicId: "company-projects-contracts" }
        ]
    },
    {
        id: "glossary-tech-compute",
        title: "기술·연산 낱말",
        summary: "제품 성능과 연산 설비에 쓰이는 말을 풀었습니다. 자세한 규칙은 각 낱말의 도움말 버튼에서 보세요.",
        terms: [
            { term: "기술부채", text: "급하게 만들면서 쌓인 손볼 거리입니다. 많을수록 장애가 잘 나고 개발팀 일이 늘어납니다. 개발팀 업무 '리팩토링'으로 줄입니다.", topicId: "company-product-stats" },
            { term: "벤치마크", text: "AI 모델의 성능을 잰 점수입니다. 높으면 경쟁과 계약, 상장에 유리합니다. 개발팀 업무와 성능 개선으로 올립니다.", topicId: "company-projects-contracts" },
            { term: "추론", text: "AI가 질문에 답을 계산해 내는 일입니다. 성능을 올리거나 비용을 줄이는 업무에 쓰입니다.", topicId: "company-dept-actions" },
            { term: "인프라", text: "이용자를 받을 수 있는 계산 설비와 운영 인력입니다. 부족하면 새 이용자를 못 받습니다. 클라우드, 사내 설비, 운영팀을 늘려 키웁니다.", topicId: "company-infra-autonomous" },
            { term: "클라우드", text: "빌려 쓰는 외부 계산 설비입니다. 비싼 요금제일수록 더 많이 받지만 월 비용도 큽니다. 다음 달 정산부터 바뀝니다.", topicId: "company-capacity-costs" },
            { term: "연산망", text: "회사가 직접 짓는 사내 계산 설비입니다. 완성하면 계속 쓸 수 있지만 공사비와 시간이 듭니다. 돈을 모아 짓거나 늘립니다.", topicId: "company-capacity-costs" },
            { term: "가동률", text: "가진 힘을 얼마나 쓰고 있는지입니다. 100%를 넘으면 새 이용자를 받지 못합니다. 설비나 운영 인력을 늘려 낮춥니다.", topicId: "company-infra-autonomous" },
            { term: "병목", text: "이용자를 더 받지 못하게 막고 있는 곳입니다. 클라우드와 운영팀 가운데 더 작은 쪽을 늘리면 풀립니다.", topicId: "company-infra-autonomous" },
            { term: "연산효율", text: "같은 일을 더 적은 계산으로 해내는 힘입니다. 높으면 같은 설비로 이용자를 더 받습니다. 최적화 업무와 비용 점검으로 올립니다.", topicId: "company-product-stats" },
            { term: "파이프라인", text: "AI 요청이 처리되는 작업 순서입니다. 이 순서를 손보는 업무가 성능과 안정성을 바꿉니다.", topicId: "company-dept-actions" },
            { term: "리팩토링", text: "쌓인 기술부채를 정리하는 개발팀 업무입니다. 기술부채는 줄지만 광고 효과는 조금 줄어듭니다.", topicId: "company-dept-actions" },
            { term: "해커톤", text: "짧은 기간에 몰아서 성능을 올리는 개발팀 업무입니다. 성능은 오르지만 안정성이 조금 떨어지고 기술부채가 늘어납니다.", topicId: "company-dept-actions" },
            { term: "GPU", text: "AI 계산에 쓰는 부품입니다. 뉴스에 나오며 회사 수치에 영향을 줄 때가 있습니다.", topicId: "company-product-stats" },
            { term: "긴급 대기", text: "밤이나 쉬는 날에도 문제가 생기면 바로 나설 수 있게 대기하는 일입니다. 게임에서는 비서 대화에 나오며, 그 대화에서 고르는 답이 회사 수치를 바꿉니다.", topicId: "company-departments-talent" }
        ]
    },
    {
        id: "glossary-org",
        title: "조직 낱말",
        summary: "부서와 경영 의사결정에 쓰이는 말을 풀었습니다. 자세한 규칙은 각 낱말의 도움말 버튼에서 보세요.",
        terms: [
            { term: "슬롯", text: "동시에 진행할 수 있는 주요 업무 자리입니다. 자리가 없으면 새 사업이나 계약을 시작할 수 없습니다. 회사가 성장하거나 부서가 강해지면 늘어납니다.", topicId: "company-stages" },
            { term: "업무량", text: "부서가 한 달에 해야 하는 일의 양입니다. 처리 능력보다 많으면 새 일을 맡기기 어렵습니다. 직원을 늘리거나 진행 중인 일을 줄여 조절합니다.", topicId: "company-stages" },
            { term: "숙련", text: "일을 얼마나 잘하는지 나타내는 정도입니다. 높으면 맡은 일의 효과가 커집니다. 비서는 기업 경력으로, 일반 직원은 인사 전문성으로 올립니다.", topicId: "company-departments-talent" },
            { term: "신뢰도", text: "비서나 핵심인재가 회사를 믿는 정도입니다. 비서 신뢰도가 높으면 역할 효과와 맡긴 일 할인이 커집니다. 비서는 대화와 축하로, 핵심인재는 면담으로 퇴사 위험을 관리합니다.", topicId: "company-departments-talent" },
            { term: "투명 경영", text: "회사가 투명하고 공정하게 운영되는지 나타내는 말입니다. 주주총회에서 '투명 경영' 안건이 통과되면 안정성과 보안성이 오릅니다.", topicId: "company-agm" },
            { term: "규제·보안 인증", text: "법과 규정, 보안 기준을 회사가 잘 지키는지 점검하는 일입니다. 시장 문제 대응 카드로 보안성, 안정성, 브랜드를 올립니다.", topicId: "company-events" }
        ]
    },
    {
        id: "glossary-invest-ipo",
        title: "투자·상장 낱말",
        summary: "투자 유치와 상장에 쓰이는 말을 풀었습니다. 자세한 조건은 각 낱말의 도움말 버튼에서 보세요.",
        terms: [
            { term: "기업가치", text: "회사를 팔 때 받을 수 있는 값입니다. 투자 유치와 회사채 한도, 상장 공모가의 기준이 됩니다. 현금과 이익, 회사 자산을 늘리면 오릅니다.", topicId: "company-funding" },
            { term: "유상증자", text: "내 돈을 회사에 넣고 새 주식을 받는 일입니다. 회사 현금과 내 지분이 늘고, 멈춘 회사를 다시 살릴 때도 씁니다.", topicId: "company-funding" },
            { term: "지분", text: "회사 주식 가운데 내가 가진 몫입니다. 50% 이하로 내려가면 한꺼번에 할 수 있는 일이 줄어듭니다. 회사에 돈을 넣거나 자사주를 사서 없애면 늘어납니다.", topicId: "company-funding" },
            { term: "시리즈 A·B", text: "상장 전에 회사 밖에서 돈을 받는 투자입니다. 새 주식을 내주고 사업에 쓸 돈을 받으며, 고른 투자자에 따라 효과가 다릅니다. 투자 뒤 내 지분은 51% 이상이어야 합니다.", topicId: "company-funding" },
            { term: "공모", text: "상장할 때 새 주식을 많은 사람에게 파는 일입니다. 받은 돈은 회사 현금이 되고, 내 지분은 줄어듭니다. 공모 뒤에도 내 지분이 20% 이상이어야 합니다.", topicId: "company-ipo-rules" },
            { term: "상장(IPO)", text: "회사를 주식시장에 올리는 일입니다. 조건을 채워 신청하면 공모와 시장 거래, 주주총회가 열립니다.", topicId: "company-ipo-rules" },
            { term: "이사회", text: "회사의 큰 결정을 주주와 함께 살피는 자리입니다. 내 지분이 낮으면 한꺼번에 할 수 있는 일이 줄고, 상장사는 주주총회에 안건을 올립니다.", topicId: "company-funding" },
            { term: "자사주 매입·소각", text: "상장 뒤 회사 돈으로 자기 주식을 사서 없애는 일입니다. 남은 주식 수가 줄어 내 지분이 커집니다.", topicId: "company-funding" },
            { term: "구주 블록딜", text: "상장 뒤 내 주식을 시장에 파는 일입니다. 회사 돈이 아니라 내 현금이 늘고, 판 뒤에도 지분 20% 이상을 남겨야 합니다.", topicId: "company-ipo-rules" },
            { term: "거점", text: "서울 본사와 해외 네 곳에 두는 회사 터전입니다. 해외 거점은 경쟁력과 성장에 도움이 되고, 지역마다 효과가 다릅니다. 협상과 땅 사기, 건설을 거쳐 만듭니다.", topicId: "hq-overseas-branches" },
            { term: "시너지", text: "투자사를 고를 때 함께 얻는 보너스입니다. 고른 투자사에 따라 성능, 브랜드, 안정성 같은 수치가 바로 오릅니다.", topicId: "company-funding" },
            { term: "부채비율", text: "회사가 가진 재산에 비해 빚이 얼마나 되는지 나타냅니다. 높으면 주식 화면의 경영 결정에서 위험한 회사로 봅니다. 빚을 갚고 이익을 쌓아 낮춥니다.", topicId: "stocks-decision" }
        ]
    }
];
