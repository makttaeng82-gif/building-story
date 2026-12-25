package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.random.RandomGenerator;

/**
 * DB나 플레이어 상태를 직접 조회하지 않고 한 개의 5일봉을 계산한다.
 * 운영 서비스와 장기 시뮬레이터가 같은 가격식을 공유할 수 있도록 모든 입력과 난수 생성기를 외부에서 받는다.
 */
@Component
public class StockPriceModel {
    /**
     * 중립 국면 기준 파라미터. 실제 가격 갱신은 {@link #productionParameters(StockMarketRegime)}를 쓴다.
     * 확장기에는 회귀를 낮춰 추세를 허용하고, 침체기에는 높여 조정을 빠르게 한다.
     */
    public static final Parameters PRODUCTION_PARAMETERS = new Parameters(0.016, 1.0, 15.0, 0.0015, 10.0);

    public static Parameters productionParameters(StockMarketRegime regime) {
        double reversion = switch (regime) {
            case EXPANSION -> 0.010;
            case NEUTRAL -> 0.016;
            case RECESSION -> 0.022;
        };
        return parameters(reversion, PRODUCTION_PARAMETERS.valuationLimitPercent());
    }

    /** 내 회사 주식은 시장에서 사고팔 수 없으므로, 실적이 주가에 더 빨리 이어지게 한다. */
    public static Parameters playerCompanyParameters(StockMarketRegime regime) {
        double reversion = switch (regime) {
            case EXPANSION -> 0.020;
            case NEUTRAL -> 0.035;
            case RECESSION -> 0.045;
        };
        return parameters(reversion, 2.0);
    }

    private static Parameters parameters(double reversion, double valuationLimitPercent) {
        Parameters base = PRODUCTION_PARAMETERS;
        return new Parameters(
                reversion,
                valuationLimitPercent,
                base.pathLimitPercent(),
                base.earningsGapMultiplier(),
                base.earningsGapLimitPercent()
        );
    }

    public Result calculate(Input input, RandomGenerator random) {
        return calculate(input, PRODUCTION_PARAMETERS, random);
    }

    public Result calculate(Input input, Parameters parameters, RandomGenerator random) {
        if (input.previousClose() <= 0) {
            throw new IllegalArgumentException("직전 종가는 1원 이상이어야 합니다.");
        }
        if (input.idiosyncraticVolatilityPercent() < 0) {
            throw new IllegalArgumentException("고유 변동성은 0 이상이어야 합니다.");
        }

        double earningsPercent = clamp(
                input.earningsSurpriseBasisPoints() * parameters.earningsGapMultiplier(),
                -parameters.earningsGapLimitPercent(),
                parameters.earningsGapLimitPercent()
        );
        double valuationPercent = valuationEffectPercent(
                input.previousClose(), input.fairValue(), parameters.valuationReversionFactor(),
                parameters.valuationLimitPercent()
        );
        double idiosyncraticNoise = input.idiosyncraticVolatilityPercent() == 0
                ? 0.0
                : heavyTailed(random) * input.idiosyncraticVolatilityPercent();
        double noisePercent = input.trendPercent() + idiosyncraticNoise;
        double rawPathPercent = input.marketPercent() + input.industryPercent() + input.companyPercent()
                + earningsPercent + valuationPercent + noisePercent;
        double limitedPathPercent = clamp(
                rawPathPercent,
                -parameters.pathLimitPercent(),
                parameters.pathLimitPercent()
        );

        // 시장은 닫히지 않으므로 봉은 항상 앞 봉이 끝난 가격에서 시작한다.
        long open = input.previousClose();
        long close = Math.max(1L, applyPercent(open, limitedPathPercent));
        PricePath path = createPricePath(open, close, input.riskType(), random);
        int pathImpactBasisPoints = realizedBasisPoints(open, close);
        Attribution attribution = attributePath(
                input.marketPercent(), input.industryPercent(), input.companyPercent(), valuationPercent,
                earningsPercent, input.trendPercent(), idiosyncraticNoise,
                rawPathPercent, pathImpactBasisPoints
        );

        return new Result(
                open,
                path.high(),
                path.low(),
                close,
                attribution.marketBasisPoints(),
                attribution.industryBasisPoints(),
                attribution.companyBasisPoints(),
                attribution.earningsBasisPoints(),
                attribution.valuationBasisPoints(),
                attribution.trendBasisPoints(),
                attribution.idiosyncraticBasisPoints(),
                attribution.trendBasisPoints() + attribution.idiosyncraticBasisPoints(),
                pathImpactBasisPoints,
                percentChange(input.previousClose(), close)
        );
    }

    /** 표준편차 1인 두꺼운 꼬리 난수. 대부분 작고 가끔 크게 움직인다. */
    public static double heavyTailed(RandomGenerator random) {
        double chiSquare = 0;
        for (int i = 0; i < 4; i++) {
            double gaussian = random.nextGaussian();
            chiSquare += gaussian * gaussian;
        }
        double value = random.nextGaussian() / Math.sqrt(chiSquare / 4) / Math.sqrt(2);
        return Math.max(-3.6, Math.min(3.6, value));
    }

    private Attribution attributePath(
            double marketPercent,
            double industryPercent,
            double companyPercent,
            double valuationPercent,
            double earningsPercent,
            double trendPercent,
            double idiosyncraticPercent,
            double rawPathPercent,
            int realizedPathBasisPoints
    ) {
        if (realizedPathBasisPoints == 0 || Math.abs(rawPathPercent) < 0.000_001) {
            return new Attribution(0, 0, 0, 0, 0, 0, 0);
        }
        double scale = realizedPathBasisPoints / (rawPathPercent * 100.0);
        int market = (int) Math.round(marketPercent * 100.0 * scale);
        int industry = (int) Math.round(industryPercent * 100.0 * scale);
        int company = (int) Math.round(companyPercent * 100.0 * scale);
        int valuation = (int) Math.round(valuationPercent * 100.0 * scale);
        int earnings = (int) Math.round(earningsPercent * 100.0 * scale);
        int trend = (int) Math.round(trendPercent * 100.0 * scale);
        // 마지막 고유 변동 항에 반올림 잔차를 모아 모든 항의 합이 실제 경로 수익률과 정확히 일치하게 한다.
        int idiosyncratic = realizedPathBasisPoints - market - industry - company - valuation - earnings - trend;
        return new Attribution(market, industry, company, valuation, earnings, trend, idiosyncratic);
    }

    private double valuationEffectPercent(long currentPrice, long fairValue, double factor, double limitPercent) {
        if (fairValue <= 0) {
            return 0.0;
        }
        double gapPercent = Math.log(fairValue / (double) currentPrice) * 100.0;
        return clamp(gapPercent * factor, -limitPercent, limitPercent);
    }

    private PricePath createPricePath(long open, long close, StockRiskType riskType, RandomGenerator random) {
        long high = Math.max(open, close);
        long low = Math.min(open, close);
        double logOpen = Math.log(open);
        double logClose = Math.log(close);
        for (int step = 1; step < 5; step++) {
            double progress = step / 5.0;
            double bridgeScale = Math.sqrt(progress * (1.0 - progress));
            double logPrice = logOpen + (logClose - logOpen) * progress
                    + random.nextGaussian() * riskType.pathNoise() * bridgeScale;
            long price = Math.max(1L, Math.round(Math.exp(logPrice)));
            high = Math.max(high, price);
            low = Math.min(low, price);
        }
        return new PricePath(high, low);
    }

    private long applyPercent(long price, double percent) {
        return Math.round(price * (100.0 + percent) / 100.0);
    }

    private int realizedBasisPoints(long from, long to) {
        return (int) Math.round((to - from) * 10_000.0 / from);
    }

    private double percentChange(long from, long to) {
        return (to - from) * 100.0 / from;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public record Input(
            long previousClose,
            long fairValue,
            double marketPercent,
            double industryPercent,
            double companyPercent,
            /** 회사의 기세가 미는 힘. */
            double trendPercent,
            int earningsSurpriseBasisPoints,
            double idiosyncraticVolatilityPercent,
            StockRiskType riskType
    ) {
    }

    public record Parameters(
            double valuationReversionFactor,
            double valuationLimitPercent,
            double pathLimitPercent,
            double earningsGapMultiplier,
            double earningsGapLimitPercent
    ) {
    }

    public record Result(
            long open,
            long high,
            long low,
            long close,
            int marketImpactBasisPoints,
            int industryImpactBasisPoints,
            int companyImpactBasisPoints,
            int earningsImpactBasisPoints,
            int valuationImpactBasisPoints,
            int trendImpactBasisPoints,
            int idiosyncraticImpactBasisPoints,
            int noiseImpactBasisPoints,
            int pathImpactBasisPoints,
            double totalChangePercent
    ) {
    }

    private record Attribution(
            int marketBasisPoints,
            int industryBasisPoints,
            int companyBasisPoints,
            int valuationBasisPoints,
            int earningsBasisPoints,
            int trendBasisPoints,
            int idiosyncraticBasisPoints
    ) {
    }

    private record PricePath(long high, long low) {
    }
}
