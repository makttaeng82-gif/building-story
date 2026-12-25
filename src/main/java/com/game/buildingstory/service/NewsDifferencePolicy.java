package com.game.buildingstory.service;

import java.util.Map;

/**
 * 시장·업종 소식이 회사마다 다르게 닿는 기준을 정한다.
 *
 * <p>주가는 발표된 봉에서 함께 움직이고, 회사별 차이는 다음 분기 실적에서 예상과의 차이로 드러난다.
 * 실적을 정하는 여러 요인 가운데 하나로 작게 둔다. 크면 "금리가 오르면 고부채 매도"가 새 정답표가 된다.</p>
 */
final class NewsDifferencePolicy {
    /** 유리하거나 불리한 회사의 영업비용률 차이. */
    static final int OPERATING_EXPENSE_BASIS_POINTS = 30;
    private static final int MIN_INTEREST_BASIS_POINTS = 50;
    private static final int MAX_INTEREST_BASIS_POINTS = 150;
    /** 대형주와 고배당주가 해당 소식에 더 크게 움직이는 정도. */
    static final double UNEVEN_PRICE_SHARE = 0.4;

    private static final Map<String, Integer> INTEREST_CHANGES = Map.of(
            "market-rate-cut", -25, "market-rate-hike", 25, "market-credit-spread", 10, "market-credit-easing", -10);
    /** 수출 업종(IT·제조)이 유리하면 1, 불리하면 -1. */
    private static final Map<String, Integer> EXPORT_SIDES = Map.of(
            "market-currency-spike", 1, "market-tariff-shock", -1, "market-trade-deal", 1);
    private static final Map<String, Integer> INDUSTRY_EXPORTS = Map.of("IT", 1, "제조", 1, "식품", -1, "유통", -1);

    private NewsDifferencePolicy() {
    }

    enum PriceBasis { MARKET_CAP, PAYOUT }

    static int interestChange(String eventKey) {
        return INTEREST_CHANGES.getOrDefault(eventKey, 0);
    }

    static int changedInterest(int current, int change) {
        return Math.clamp(current + change, MIN_INTEREST_BASIS_POINTS, MAX_INTEREST_BASIS_POINTS);
    }

    /** 이 시장 소식이 업종에 유리하면 1, 불리하면 -1, 차이가 없으면 0. */
    static int industrySide(String eventKey, String industry) {
        return EXPORT_SIDES.getOrDefault(eventKey, 0) * INDUSTRY_EXPORTS.getOrDefault(industry, 0);
    }

    /** 업종 안에서 유리한 회사를 가르는 숫자. 비용 규제는 규모, 원가는 이익률, 수요는 성장으로 본다. */
    static CompanyMetric industryMetric(StockIndustryNewsDefinition definition) {
        return "규제".equals(definition.family()) ? CompanyMetric.SIZE
                : definition.fixedCost() != null ? CompanyMetric.MARGIN : CompanyMetric.GROWTH;
    }

    /** 원가가 내리면 이익률이 낮은 회사가 더 덕을 본다. */
    static int industrySideSign(StockIndustryNewsDefinition definition) {
        return definition.fixedCost() != null && definition.fixedCost().basisPoints() < 0 ? -1 : 1;
    }

    static PriceBasis priceBasis(String eventKey) {
        if (eventKey.startsWith("market-foreign-")) {
            return PriceBasis.MARKET_CAP;
        }
        return eventKey.startsWith("market-tax-") ? PriceBasis.PAYOUT : null;
    }
}
