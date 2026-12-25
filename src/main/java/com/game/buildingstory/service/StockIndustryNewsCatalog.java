package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.List;

import static com.game.buildingstory.service.StockNewsCertainty.CONFIRMED;
import static com.game.buildingstory.service.StockNewsCertainty.OUTLOOK;
import static com.game.buildingstory.service.StockNewsCertainty.RUMOR;
import static com.game.buildingstory.service.StockNewsDirection.NEGATIVE;
import static com.game.buildingstory.service.StockNewsDirection.POSITIVE;
import static com.game.buildingstory.service.StockIndustryNewsDefinition.CostLine.COST_OF_REVENUE;
import static com.game.buildingstory.service.StockIndustryNewsDefinition.CostLine.OPERATING_EXPENSE;

/**
 * 업종별 사건의 원본 문구와 수치 규칙을 관리한다.
 * 각 사건은 의미가 다른 원인과 결과를 가지며, 같은 사건이 장기간 뒤 다시 발생하더라도
 * 제목과 기사 관점이 그대로 반복되지 않도록 세 가지 편집 문구를 만든다.
 */
@Component
public class StockIndustryNewsCatalog {
    static final String FORECAST_COST_FAMILY = "관세·원가";
    private final List<StockIndustryNewsDefinition> definitions = List.of(
            event("it-data-center", "IT", "수요", POSITIVE, OUTLOOK, "업계 관계자", 90, 240, 3, 70,
                    "데이터센터 증설 논의, 서버 장비 발주 회복 기대",
                    "주요 사업자들이 미뤄왔던 데이터센터 증설 계획을 다시 검토하고 있다.",
                    "사업자 세 곳 가운데 두 곳은 아직 예산을 승인하지 않았다."),
            event("it-public-cloud", "IT", "정책", POSITIVE, CONFIRMED, "정부 발표", 70, 180, 3, 100,
                    "공공 클라우드 전환 예산 확정",
                    "정부가 공공 정보시스템의 클라우드 전환 예산을 확정했다.",
                    "올해 예산은 지난해보다 늘었고 발주는 다음 달부터 순서대로 나온다."),
            costedEvent("it-chip-shortage", "IT", "공급망", NEGATIVE, CONFIRMED, "산업 통계", 100, 55, COST_OF_REVENUE, 3, 100,
                    "기업용 반도체 공급 차질 장기화",
                    "주요 생산시설의 가동 차질로 기업용 반도체 출하량이 감소했다.",
                    "부품 납기는 평소의 두 배로 늘었고 조달 가격도 함께 올랐다."),
            costedEvent("it-license-cost", "IT", "원가", NEGATIVE, OUTLOOK, "증권가 분석", 65, 35, OPERATING_EXPENSE, 2, 65,
                    "핵심 소프트웨어 사용료 인상 가능성",
                    "해외 기술 공급사들이 기업용 소프트웨어 사용료 조정을 검토 중인 것으로 알려졌다.",
                    "공급사들은 인상 폭과 시점을 아직 정하지 않았다고 밝혔다."),
            costedEvent("it-ai-productivity", "IT", "기술", POSITIVE, CONFIRMED, "기업 공시 종합", 80, -45, OPERATING_EXPENSE, 4, 100,
                    "자동화 도입 확산으로 개발 생산성 개선",
                    "주요 IT 기업들이 반복 개발 업무에 자동화 도구를 본격 적용하고 있다.",
                    "도입한 회사들의 평균 개발 기간은 도입 전보다 짧아졌다."),
            costedEvent("it-security-rule", "IT", "규제", NEGATIVE, CONFIRMED, "관계부처", 55, 30, OPERATING_EXPENSE, 3, 100,
                    "보안 인증 기준 강화, 개발비 부담 증가",
                    "기업용 서비스에 적용되는 보안 인증 기준이 강화됐다.",
                    "새 기준은 이번 분기에 새로 맺는 계약부터 적용된다."),
            event("it-export-order", "IT", "수요", POSITIVE, RUMOR, "해외 매체", 75, 220, 2, 55,
                    "국산 장비 대규모 수출 협의설 확산",
                    "해외 통신사업자가 국내 IT 장비 기업들과 공급 조건을 논의한다는 보도가 나왔다.",
                    "계약 당사자와 규모는 아직 확인되지 않았다."),
            event("it-project-delay", "IT", "수요", NEGATIVE, RUMOR, "업계 제보", 70, 200, 2, 50,
                    "대형 전산 구축 사업 연기설",
                    "복수의 대형 전산 구축 사업이 예산 문제로 연기될 수 있다는 이야기가 퍼지고 있다.",
                    "발주 기관은 예산을 다시 따져 보고 있다고만 밝혔다."),

            costedEvent("food-grain-drop", "식품", "원가", POSITIVE, CONFIRMED, "원자재 통계", 65, -40, COST_OF_REVENUE, 3, 100,
                    "국제 곡물 가격 하락, 식품 원가 부담 완화",
                    "밀과 옥수수의 평균 수입가격이 전월보다 하락했다.",
                    "새 가격은 지금 쌓아 둔 재고를 다 쓴 뒤의 원료부터 적용된다."),
            costedEvent("food-grain-surge", "식품", "원가", NEGATIVE, CONFIRMED, "원자재 통계", 85, 55, COST_OF_REVENUE, 4, 100,
                    "곡물 가격 급등으로 제조원가 상승",
                    "기상 악화와 수출 제한이 겹치며 주요 곡물 가격이 빠르게 올랐다.",
                    "주요 식품회사들은 제품 가격을 올릴 계획을 아직 밝히지 않았다."),
            event("food-school-meal", "식품", "수요", POSITIVE, CONFIRMED, "교육부 발표", 55, 130, 3, 100,
                    "공공 급식 예산 확대안 확정",
                    "학교와 공공기관 급식 예산이 확대됐다.",
                    "납품업체는 지역별 입찰로 정한다."),
            costedEvent("food-label-rule", "식품", "규제", NEGATIVE, OUTLOOK, "관계부처", 45, 25, OPERATING_EXPENSE, 2, 75,
                    "식품 표시 기준 개정 예고",
                    "원산지와 영양정보 표시 항목을 확대하는 개정안이 예고됐다.",
                    "개정안은 의견을 듣는 중이고 시행일은 정해지지 않았다."),
            event("food-export-demand", "식품", "수요", POSITIVE, OUTLOOK, "무역 통계", 70, 190, 3, 70,
                    "가공식품 수출 주문 증가세",
                    "주요 시장의 가공식품 주문 문의와 통관 물량이 함께 늘고 있다.",
                    "늘어난 물량이 이어질지는 다음 달 통관 집계에서 확인된다."),
            costedEvent("food-cold-chain", "식품", "공급망", NEGATIVE, CONFIRMED, "물류업계", 55, 35, COST_OF_REVENUE, 3, 100,
                    "냉장 운송 단가 인상 확정",
                    "전력비와 차량 유지비 상승을 이유로 냉장 운송 단가가 인상됐다.",
                    "새 단가는 이번 분기에 갱신하는 계약부터 적용된다."),
            event("food-franchise-boom", "식품", "수요", POSITIVE, RUMOR, "가맹업계", 60, 170, 2, 55,
                    "외식 가맹점 출점 확대설",
                    "복수의 식품 브랜드가 신규 가맹점 모집 규모를 늘린다는 이야기가 나오고 있다.",
                    "실제 계약 수와 초기 출점 비용은 확인되지 않았다."),
            event("food-recall-rumor", "식품", "품질", NEGATIVE, RUMOR, "온라인 제보", 80, 210, 2, 45,
                    "일부 가공식품 품질 조사설 확산",
                    "감독기관이 특정 원재료를 사용하는 제품을 조사 중이라는 소문이 퍼졌다.",
                    "공식 회수 명령은 없다. 감독기관은 조사 여부를 밝히지 않았다."),

            event("retail-consumption", "유통", "수요", POSITIVE, OUTLOOK, "소비동향 조사", 65, 170, 3, 70,
                    "소비심리 회복 조짐, 유통 매출 개선 기대",
                    "가계의 선택적 소비 의향과 카드 사용액이 함께 반등했다.",
                    "카드 사용액은 두 달 연속 늘었지만 물가 상승분은 빼지 않은 숫자다."),
            costedEvent("retail-delivery-cost", "유통", "원가", NEGATIVE, CONFIRMED, "물류업계", 70, 45, OPERATING_EXPENSE, 3, 100,
                    "택배 단가 인상, 유통업계 배송비 부담 확대",
                    "주요 물류사들이 계약 배송 단가를 인상했다.",
                    "새 단가는 이번 분기에 갱신하는 계약부터 적용된다."),
            event("retail-holiday-sales", "유통", "수요", POSITIVE, CONFIRMED, "결제 통계", 75, 210, 3, 100,
                    "연휴 판매액 예상 상회",
                    "연휴 기간 온·오프라인 결제액이 사전 예상치를 웃돌았다.",
                    "온라인 결제액이 오프라인보다 더 많이 늘었다."),
            event("retail-platform-rule", "유통", "규제", NEGATIVE, OUTLOOK, "공정당국", 55, 140, 3, 70,
                    "온라인 플랫폼 수수료 규제 검토",
                    "당국이 판매자 수수료와 광고 노출 기준을 손보는 방안을 검토하고 있다.",
                    "판매자 단체와 플랫폼의 의견이 갈려 시행 여부는 정해지지 않았다."),
            costedEvent("retail-warehouse-auto", "유통", "기술", POSITIVE, CONFIRMED, "기업 공시 종합", 55, -35, OPERATING_EXPENSE, 4, 100,
                    "자동화 물류센터 가동률 상승",
                    "주요 유통기업의 자동화 물류센터가 안정화 단계에 들어섰다.",
                    "주문 한 건을 처리하는 시간과 잘못 보낸 물량이 모두 줄었다."),
            event("retail-inventory", "유통", "재고", NEGATIVE, CONFIRMED, "유통 통계", 65, 180, 3, 100,
                    "계절상품 재고 증가, 할인판매 압력 확대",
                    "예상보다 낮은 판매량으로 계절상품 재고가 늘었다.",
                    "회사들은 이번 달부터 할인 행사를 시작했다."),
            event("retail-merchant-growth", "유통", "수요", POSITIVE, RUMOR, "판매자 커뮤니티", 55, 150, 2, 55,
                    "대형 판매자 플랫폼 이동설",
                    "복수의 대형 판매자가 새로운 유통 플랫폼으로 입점을 검토한다는 소문이 나왔다.",
                    "계약을 맺은 판매자는 아직 공개되지 않았다."),
            costedEvent("retail-data-leak", "유통", "운영", NEGATIVE, RUMOR, "보안업계", 75, 50, OPERATING_EXPENSE, 2, 45,
                    "유통 플랫폼 고객정보 사고 조사설",
                    "한 유통 플랫폼의 고객정보 관리 실태를 조사 중이라는 이야기가 확산됐다.",
                    "회사 이름은 알려지지 않았고 당국 발표도 아직 없다."),

            event("manufacturing-export", "제조", "수요", POSITIVE, CONFIRMED, "무역 통계", 80, 220, 4, 100,
                    "산업재 수출 주문 증가",
                    "기계와 자동차 부품의 수출 계약액이 전분기보다 증가했다.",
                    "새 계약의 납품은 이번 분기부터 시작된다."),
            costedEvent("manufacturing-steel", "제조", "원가", NEGATIVE, CONFIRMED, "원자재 통계", 85, 55, COST_OF_REVENUE, 4, 100,
                    "산업용 강재 가격 급등",
                    "주요 강재의 현물가격과 장기 공급계약 가격이 함께 상승했다.",
                    "부품회사들은 납품가를 분기마다 다시 정한다."),
            event("manufacturing-subsidy", "제조", "정책", POSITIVE, CONFIRMED, "산업부 발표", 65, 170, 3, 100,
                    "자동화·친환경 생산설비 발주 증가",
                    "주요 제조시설에서 자동화 설비와 친환경 부품의 신규 발주가 늘었다.",
                    "발주의 절반은 이번 분기 안에 납품하는 조건이다."),
            event("manufacturing-strike", "제조", "생산", NEGATIVE, OUTLOOK, "노사협의 자료", 70, 190, 2, 65,
                    "주요 생산단지 노사협상 난항",
                    "근무체계와 임금 조정을 둘러싼 협상이 합의점을 찾지 못하고 있다.",
                    "노사는 다음 협상 날짜를 잡았고 생산은 아직 멈추지 않았다."),
            costedEvent("manufacturing-automation", "제조", "기술", POSITIVE, OUTLOOK, "설비업계", 55, -35, COST_OF_REVENUE, 4, 75,
                    "스마트공장 전환 속도 빨라져",
                    "주요 제조사가 검사와 조립 공정의 자동화 투자를 확대하고 있다.",
                    "투자를 마친 회사는 아직 일부이고 성과 집계는 나오지 않았다."),
            costedEvent("manufacturing-safety", "제조", "규제", NEGATIVE, CONFIRMED, "고용당국", 50, 30, OPERATING_EXPENSE, 3, 100,
                    "산업안전 점검 확대, 생산 일정 조정",
                    "고위험 제조시설을 대상으로 정기 점검 범위가 확대됐다.",
                    "점검을 받는 동안 해당 설비는 하루 이상 멈춘다."),
            event("manufacturing-contract", "제조", "수요", POSITIVE, RUMOR, "해외 산업지", 75, 220, 2, 55,
                    "국내 부품사 대형 공급계약설",
                    "해외 완성품 업체가 국내 부품기업과 장기 공급을 협의한다는 보도가 나왔다.",
                    "협상 대상과 계약 금액은 공개되지 않았다."),
            costedEvent("manufacturing-defect", "제조", "품질", NEGATIVE, RUMOR, "협력사 제보", 80, 50, OPERATING_EXPENSE, 2, 45,
                    "수출 부품 품질검사 확대설",
                    "일부 수출 부품의 품질 기준 충족 여부를 재검토한다는 소문이 돌고 있다.",
                    "재검사 대상과 수량은 확인되지 않았다."),

            event("telecom-data-demand", "통신", "수요", POSITIVE, CONFIRMED, "통신 통계", 55, 140, 4, 100,
                    "기업 데이터 사용량 증가세 지속",
                    "기업용 회선과 데이터센터 연결 트래픽이 꾸준히 증가했다.",
                    "기업용 회선의 신규 가입도 지난 분기보다 늘었다."),
            costedEvent("telecom-spectrum", "통신", "원가", NEGATIVE, CONFIRMED, "업계 브리핑", 70, 45, OPERATING_EXPENSE, 4, 100,
                    "기지국 운영·유지보수 비용 상승",
                    "통신시설 유지보수 계약의 단가가 올랐다.",
                    "새 단가는 이번 분기에 갱신하는 계약부터 적용된다."),
            event("telecom-government-network", "통신", "정책", POSITIVE, CONFIRMED, "정부 발표", 60, 160, 3, 100,
                    "공공 초고속망 구축사업 확대",
                    "지역 공공시설의 초고속 통신망 구축 예산이 확정됐다.",
                    "사업자는 지역별 입찰로 정한다."),
            event("telecom-price-cut", "통신", "규제", NEGATIVE, OUTLOOK, "정책 간담회", 55, 150, 3, 70,
                    "통신요금 인하 압력 확대",
                    "가계 통신비 부담을 낮추기 위한 요금제 개편 논의가 시작됐다.",
                    "인하 폭은 정해지지 않았고 통신사들은 반대 의견을 냈다."),
            costedEvent("telecom-network-share", "통신", "원가", POSITIVE, OUTLOOK, "업계 협의체", 45, -30, OPERATING_EXPENSE, 4, 75,
                    "통신망 공동 유지보수 협의 진전",
                    "통신사들이 겹치는 점검 업무를 줄이는 공동 유지보수 기준을 논의하고 있다.",
                    "비용을 어떻게 나눌지를 두고 의견이 갈린다."),
            costedEvent("telecom-outage", "통신", "운영", NEGATIVE, CONFIRMED, "장애 보고서", 65, 40, OPERATING_EXPENSE, 2, 100,
                    "지역 통신장애로 보상비 발생",
                    "대규모 지역 통신장애가 발생해 이용자 보상 절차가 시작됐다.",
                    "장애는 하루 만에 복구됐고 보상 신청을 받고 있다."),
            event("telecom-enterprise-deal", "통신", "수요", POSITIVE, RUMOR, "업계 관계자", 55, 150, 2, 55,
                    "대형 기업전용망 계약설",
                    "복수의 대기업이 통신망 운영사를 변경하는 협상을 진행한다는 이야기가 나왔다.",
                    "협상 당사자는 확인되지 않았다."),
            costedEvent("telecom-security", "통신", "운영", NEGATIVE, RUMOR, "보안업계", 65, 40, OPERATING_EXPENSE, 2, 45,
                    "통신망 보안 취약점 조사설",
                    "핵심 통신장비의 보안 취약점을 점검하고 있다는 소문이 확산됐다.",
                    "통신사들은 정기 점검이라고 설명했다."
            ),
            costEvent("manufacturing-import-parts-tariff", "제조", "수입 부품 관세", 30, 70,
                    "수입 부품에 적용할 관세 인상안이 검토되고 있다. 채택되면 제조업의 부품 조달 원가가 높아질 수 있다."),
            costEvent("food-ingredient-sourcing", "식품", "원재료 조달비 인하", -60, -20,
                    "주요 원재료의 공동 구매 단가를 낮추는 방안이 협의 중이다. 합의되면 식품업의 원가 부담이 줄어들 수 있다.")
    );

    public List<StockIndustryNewsDefinition> all() {
        return definitions;
    }

    private static StockIndustryNewsDefinition costEvent(String key, String industry, String subject,
                                                        int minimum, int maximum, String lead) {
        var range = new StockIndustryNewsDefinition.CostRange(subject, minimum, maximum);
        var direction = range.midpoint() > 0 ? NEGATIVE : POSITIVE;
        return new StockIndustryNewsDefinition(key, industry, FORECAST_COST_FAMILY, direction, OUTLOOK, "업계 브리핑",
                Math.abs(range.midpoint()), 0, 1, 80, List.of(
                new StockIndustryNewsDefinition.StockNewsVariant(subject + " 검토", lead, ""),
                new StockIndustryNewsDefinition.StockNewsVariant(industry + " 업계, " + subject + "에 주목", lead, ""),
                new StockIndustryNewsDefinition.StockNewsVariant("원가 전망 · " + subject, lead, "")
        ), range, null);
    }

    private static StockIndustryNewsDefinition event(
            String key,
            String industry,
            String family,
            StockNewsDirection direction,
            StockNewsCertainty certainty,
            String source,
            int priceImpactBasisPoints,
            int financialImpactBasisPoints,
            int durationRefreshes,
            int confirmationChancePercent,
            String title,
            String firstParagraph,
            String secondParagraph
    ) {
        return new StockIndustryNewsDefinition(
                key, industry, family, direction, certainty, source,
                priceImpactBasisPoints, financialImpactBasisPoints, durationRefreshes,
                confirmationChancePercent,
                variants(industry, title, firstParagraph, secondParagraph)
        );
    }

    private static StockIndustryNewsDefinition costedEvent(
            String key, String industry, String family, StockNewsDirection direction, StockNewsCertainty certainty,
            String source, int price, int cost, StockIndustryNewsDefinition.CostLine line, int duration, int chance,
            String title, String lead, String context
    ) {
        return new StockIndustryNewsDefinition(key, industry, family, direction, certainty, source, price, 0, duration,
                chance, variants(industry, title, lead, context), null, new StockIndustryNewsDefinition.FixedCost(cost, line));
    }

    private static List<StockIndustryNewsDefinition.StockNewsVariant> variants(
            String industry, String title, String lead, String context
    ) {
        return List.of(
                new StockIndustryNewsDefinition.StockNewsVariant(title, lead, context),
                new StockIndustryNewsDefinition.StockNewsVariant("업계 점검 · " + title,
                        lead + " 업계는 관련 지표를 다시 점검하고 있다.", context),
                new StockIndustryNewsDefinition.StockNewsVariant(industry + " 업종, " + title, lead,
                        context)
        );
    }
}
