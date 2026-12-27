package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.List;

/** 경쟁사의 제품 점수와 추정 시가총액. 시가총액은 보여 주기만 하며 점유율이나 주가 계산에는 쓰지 않는다. */
public final class CompanyRivalValuation {
    /** 시세 표시가 지나치게 잘게 나오지 않도록 100억 원 단위로 맞춘다. */
    private static final long UNIT = 10_000_000_000L;

    /** 우리 회사와 경쟁사에 같은 기준을 쓴다. 각 항목은 0~100이다. */
    public record Quality(double technology, double completeness, double stability, double security, double brand, double marketing) {
        double score() {
            return technology * 0.33 + completeness * 0.22 + stability * 0.14 + security * 0.09 + brand * 0.12 + marketing * 0.10;
        }

        public int rounded() { return (int) Math.round(score()); }
    }

    public static Quality quality(CompanyCompetitor rival, double marketBenchmark) {
        return new Quality(relativeTechnology(rival.getBenchmark(), marketBenchmark), rival.getCompleteness(), rival.getStability(),
                rival.getSecurity(), rival.getBrand(), rival.getMarketing());
    }

    public static Quality quality(PlayerCompany company, double marketBenchmark) {
        return new Quality(relativeTechnology(company.getPrototypeBenchmark(), marketBenchmark), company.getProductCompleteness(),
                company.getProductStability(), company.getProductSecurity(), company.getBrandScore(), company.getMarketingEffect());
    }

    public static double marketBenchmark(PlayerCompany company, List<CompanyCompetitor> rivals) {
        double weighted = company.getPrototypeBenchmark() * company.getMarketShare();
        for (CompanyCompetitor rival : rivals) {
            weighted += rival.getBenchmark() * rival.getMarketShare();
        }
        return weighted / 100.0;
    }

    static double relativeTechnology(int benchmark, double marketBenchmark) {
        return Math.max(0, Math.min(100, 50 + 125 * (benchmark / Math.max(1.0, marketBenchmark) - 1)));
    }

    public static long paidUsers(PlayerCompany company, CompanyCompetitor rival) {
        return Math.round(company.getTotalMarketUsers() * rival.getMarketShare() / 100.0);
    }

    public static long monthlyRevenue(PlayerCompany company, CompanyCompetitor rival) {
        return paidUsers(company, rival) * switch (rival.getCompetitorKey()) {
            case "frontier" -> 34_500L;
            case "popular" -> 24_000L;
            default -> 31_500L;
        };
    }

    /**
     * 우리 회사처럼 연 매출에 배수를 곱한다. 배수는 제품 점수로 정하고,
     * momentum은 공세·사고·투자 심리로 잠시 오르내리는 비율이다.
     */
    static long marketValue(PlayerCompany company, CompanyCompetitor rival, double score, double momentum) {
        double value = monthlyRevenue(company, rival) * 12.0 * (2.5 + score * 0.06)
                * (1 + rival.getGenerationTrendPercent() / 500.0) * (1 + momentum);
        return Math.max(UNIT, Math.round(value / UNIT) * UNIT);
    }

    private CompanyRivalValuation() {
    }
}
