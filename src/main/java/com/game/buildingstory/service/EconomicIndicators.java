package com.game.buildingstory.service;

import java.util.List;
import java.util.random.RandomGenerator;

/** 지난 분기의 경기를 세 지표로 보여준다. 서로 엇갈릴 수 있고 경기 국면의 이름은 알려 주지 않는다. */
record EconomicIndicators(int exports, int consumption, int investment) {
    static final String FAMILY = "분기 경기지표";

    static EconomicIndicators from(StockMarketRegimeService.RegimeExposure exposure, RandomGenerator random) {
        double strength = (exposure.expansionUpdates() - exposure.recessionUpdates())
                / (double) Math.max(1, exposure.totalUpdates());
        return new EconomicIndicators(read(strength, random), read(strength, random), read(strength, random));
    }

    private static int read(double strength, RandomGenerator random) {
        double value = strength + random.nextGaussian() * 0.7;
        return value > 0.35 ? 1 : value < -0.35 ? -1 : 0;
    }

    String summary() {
        return "수출 " + label(exports) + " · 소비 " + label(consumption) + " · 투자 " + label(investment);
    }

    StockMarketNewsDefinition news(int fiscalPeriodIndex) {
        String quarter = FiscalQuarter.fiscalYear(fiscalPeriodIndex) + "년 " + FiscalQuarter.quarter(fiscalPeriodIndex) + "분기";
        var article = new StockMarketNewsDefinition.StockNewsVariant(
                quarter + " 경기 지표 · " + summary(),
                "전분기와 비교해 수출은 " + label(exports) + ", 소비는 " + label(consumption)
                        + ", 설비투자는 " + NpcCompanyListingService.withJosa(label(investment), "으로", "로") + " 집계됐다.",
                "지난 석 달을 집계한 결과다. 지금의 경기는 다음 분기 지표에서 확인된다.");
        return new StockMarketNewsDefinition("market-indicators-" + fiscalPeriodIndex, FAMILY, StockNewsDirection.NEUTRAL,
                StockNewsCertainty.CONFIRMED, "통계당국", 0, 0, 100, List.of(article, article, article));
    }

    private static String label(int value) {
        return value > 0 ? "증가" : value < 0 ? "감소" : "보합";
    }
}
