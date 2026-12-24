package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.List;

import static com.game.buildingstory.service.StockNewsCertainty.CONFIRMED;
import static com.game.buildingstory.service.StockNewsCertainty.OUTLOOK;
import static com.game.buildingstory.service.StockNewsCertainty.RUMOR;
import static com.game.buildingstory.service.StockNewsDirection.NEGATIVE;
import static com.game.buildingstory.service.StockNewsDirection.POSITIVE;

/** 금리·정책·수급 등 거시 사건과 경기 국면 전환 기사를 관리한다. */
@Component
public class StockMarketNewsCatalog {
    private final List<StockMarketNewsDefinition> definitions = List.of(
            event("market-rate-cut", "금리", POSITIVE, OUTLOOK, "통화정책 관계자", 85, 2, 70,
                    "기준금리 인하 가능성 확대",
                    "물가 상승세가 둔화되면서 통화당국이 기준금리 인하 시점을 검토한다는 관측이 나왔다.",
                    "결정은 다음 통화정책 회의에서 나온다. 물가가 다시 오르면 미뤄질 수 있다."),
            event("market-rate-hike", "금리", NEGATIVE, OUTLOOK, "통화정책 관계자", 90, 2, 65,
                    "추가 금리 인상 경계감 확산",
                    "예상보다 높은 물가 지표로 통화당국이 추가 긴축을 논의할 수 있다는 전망이 제기됐다.",
                    "결정은 다음 통화정책 회의에서 나온다. 경기 지표가 나빠지면 동결될 수 있다."),
            event("market-fiscal-stimulus", "재정", POSITIVE, CONFIRMED, "정부 발표", 70, 3, 100,
                    "경기 보강 재정안 확정",
                    "정부가 설비투자와 소비 회복을 지원하는 추가 재정 집행안을 확정했다.",
                    "집행은 다음 분기부터 순차적으로 시작된다."),
            event("market-budget-delay", "재정", NEGATIVE, RUMOR, "정책 협의 자료", 55, 2, 55,
                    "주요 경기지원 예산 집행 지연설",
                    "부처 간 협의가 길어지면서 예정된 경기지원 예산의 집행 시점이 늦춰질 수 있다는 이야기가 나왔다.",
                    "정부는 협의가 진행 중이라며 일정 변경 여부는 밝히지 않았다."),
            event("market-credit-spread", "신용", NEGATIVE, CONFIRMED, "채권시장 통계", 80, 3, 100,
                    "회사채 신용 스프레드 확대",
                    "회사채 금리가 국채 금리보다 빠르게 오르며 기업 신용 위험에 대한 경계가 높아졌다.",
                    "만기가 돌아오는 회사채는 이전보다 높은 금리로 다시 발행해야 한다."),
            event("market-credit-easing", "신용", POSITIVE, CONFIRMED, "채권시장 통계", 65, 3, 100,
                    "기업 자금시장 경색 완화",
                    "회사채 발행 수요가 회복되고 신용 스프레드가 축소되면서 기업 자금조달 여건이 개선됐다.",
                    "미뤄졌던 회사채 발행도 다시 시작됐다."),
            event("market-foreign-inflow", "수급", POSITIVE, OUTLOOK, "시장 수급 동향", 60, 2, 70,
                    "외국계 자금 순유입 확대",
                    "대형주를 중심으로 외국계 투자자금의 순매수 규모가 늘고 있다.",
                    "유입이 일시적인지 이어질지는 다음 집계에서 확인된다."),
            event("market-foreign-outflow", "수급", NEGATIVE, OUTLOOK, "시장 수급 동향", 65, 2, 65,
                    "외국계 자금 이탈 경계",
                    "환율 변동과 대외 불확실성으로 외국계 투자자의 순매도 규모가 확대됐다.",
                    "이탈이 일시적인지 이어질지는 다음 집계에서 확인된다."),
            event("market-currency-stable", "환율", POSITIVE, CONFIRMED, "외환시장 통계", 45, 2, 100,
                    "환율 변동성 완화",
                    "외환시장의 급격한 변동이 잦아들며 수입 원가와 외화부채에 대한 불확실성이 낮아졌다.",
                    "변동 폭은 최근 1년 중 가장 작은 수준이다."),
            event("market-currency-spike", "환율", NEGATIVE, RUMOR, "외환시장 관계자", 70, 2, 55,
                    "환율 급등 가능성 경계",
                    "대외 자금 흐름이 불안정해지면서 단기간 환율이 크게 오를 수 있다는 관측이 확산됐다.",
                    "외환당국은 시장을 지켜보고 있다고만 밝혔다."),
            event("market-confidence-up", "경기지표", POSITIVE, CONFIRMED, "경제심리 조사", 55, 2, 100,
                    "소비·기업 심리지표 동반 개선",
                    "소비자심리와 기업경기 전망이 함께 상승하며 내수 회복 신호가 확인됐다.",
                    "두 지표가 함께 오른 것은 석 달 만이다."),
            event("market-inflation-up", "경기지표", NEGATIVE, CONFIRMED, "물가 통계", 75, 3, 100,
                    "물가 상승률 예상치 상회",
                    "소비자물가와 생산자물가가 시장 예상보다 높은 상승률을 기록했다.",
                    "식품과 에너지 가격이 상승분의 절반을 차지했다."),
            event("market-tax-cut", "정치세제", POSITIVE, OUTLOOK, "정책 협의", 70, 2, 65,
                    "배당 관련 세제 완화 논의",
                    "정책 협의에서 배당 관련 세제 완화 방안이 논의되고 있다는 관측이 나왔다.",
                    "실제 시행 여부와 적용 시점은 정해지지 않았다."),
            event("market-tax-hike", "정치세제", NEGATIVE, RUMOR, "정치권 논의", 115, 2, 55,
                    "금융투자 과세 강화 법안 재추진설",
                    "정치권 일각에서 대주주 양도세 기준 강화와 금융투자 과세 개편안을 다시 추진한다는 관측이 나왔다.",
                    "법안은 아직 발의되지 않았고 여야의 의견도 갈린다."),
            event("market-deregulation", "정치규제", POSITIVE, OUTLOOK, "정책 협의", 80, 2, 65,
                    "핵심 산업 인허가 완화 검토",
                    "첨단 기술·유통·제조 분야의 인허가 절차를 간소화하는 방안이 검토되고 있다.",
                    "시행 조건과 대상은 확정되지 않았다."),
            event("market-antitrust", "정치규제", NEGATIVE, OUTLOOK, "규제당국", 110, 2, 65,
                    "대기업·플랫폼 독과점 규제 강화 예고",
                    "규제당국이 시장 지배적 사업자의 수수료·거래 관행을 집중 점검하고 제재 수위를 높이겠다고 예고했다.",
                    "점검 대상과 제재 수위는 아직 공개되지 않았다."),
            event("market-tariff-shock", "지정학관세", NEGATIVE, CONFIRMED, "해외 통상당국", 130, 3, 100,
                    "주요 교역국 고율 관세·수출 통제 쇼크",
                    "주요 교역국이 핵심 품목에 대한 고율 관세 부과와 기술 수출 통제 조치를 전격 발표했다.",
                    "조치는 다음 분기부터 적용되며 품목별 예외는 협상 중이다."),
            event("market-trade-deal", "지정학관세", POSITIVE, CONFIRMED, "통상 발표", 110, 3, 100,
                    "핵심 교역국 무역협정 타결·관세 인하",
                    "주요 교역국과의 통상 협상이 타결되며 핵심 산업 품목의 관세 인하와 공급망 협력이 확정됐다.",
                    "인하된 관세는 다음 분기부터 적용된다.")
    );

    public List<StockMarketNewsDefinition> all() {
        return definitions;
    }

    public StockMarketNewsDefinition require(String key) {
        return definitions.stream().filter(event -> event.key().equals(key)).findFirst().orElseThrow();
    }

    private static StockMarketNewsDefinition event(
            String key,
            String family,
            StockNewsDirection direction,
            StockNewsCertainty certainty,
            String source,
            int priceImpactBasisPoints,
            int durationRefreshes,
            int confirmationChancePercent,
            String title,
            String firstParagraph,
            String secondParagraph
    ) {
        return definition(
                key, family, direction, certainty, source, priceImpactBasisPoints,
                durationRefreshes, confirmationChancePercent, title, firstParagraph, secondParagraph
        );
    }

    private static StockMarketNewsDefinition definition(
            String key,
            String family,
            StockNewsDirection direction,
            StockNewsCertainty certainty,
            String source,
            int priceImpactBasisPoints,
            int durationRefreshes,
            int confirmationChancePercent,
            String title,
            String firstParagraph,
            String secondParagraph
    ) {
        return new StockMarketNewsDefinition(
                key, family, direction, certainty, source, priceImpactBasisPoints, durationRefreshes,
                confirmationChancePercent,
                List.of(
                        new StockMarketNewsDefinition.StockNewsVariant(title, firstParagraph, secondParagraph),
                        new StockMarketNewsDefinition.StockNewsVariant(
                                "시장 점검 · " + title,
                                firstParagraph + " 세부 지표의 지속 여부를 확인하려는 움직임이 이어지고 있다.",
                                secondParagraph
                        ),
                        new StockMarketNewsDefinition.StockNewsVariant(
                                "거시 브리핑 · " + title,
                                firstParagraph,
                                secondParagraph + " 실제 영향은 향후 발표되는 지표와 정책 강도에 따라 달라질 수 있다."
                        )
                )
        );
    }
}
