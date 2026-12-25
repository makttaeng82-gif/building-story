package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 초기 15개와 신규상장 후보 16개의 재무 체질을 정의한다.
 *
 * <p>금액은 원 단위이고 비율은 10,000이 100%인 basis point 단위다.
 * 기업별 값을 분리해 같은 위험등급이라도 매출 규모와 비용 구조가 달라지게 한다.</p>
 */
@Component
public class ListedCompanyFinancialCatalog {
    private final List<ListedCompanyFinancialProfile> profiles = List.of(
            profile("bytecore", 3_000_000_000_000L, 3_000_000_000_000L, 10_000_000_000_000L, 2_000_000_000_000L, 2_000_000_000_000L, 500, 5_800, 4_000, 500, 400, 2_500, 120),
            profile("neonsoft", 1_000_000_000_000L, 1_000_000_000_000L, 2_000_000_000_000L, 500_000_000_000L, 500_000_000_000L, 1_100, 7_000, 5_000, 600, 500, 1_500, 260),
            profile("cloudnine", 375_000_000_000L, 500_000_000_000L, 800_000_000_000L, 200_000_000_000L, 100_000_000_000L, 2_100, 7_500, 6_000, 900, 600, 0, 550),
            profile("freshmill", 3_750_000_000_000L, 1_000_000_000_000L, 7_000_000_000_000L, 2_000_000_000_000L, 1_000_000_000_000L, 350, 3_200, 2_400, 350, 450, 3_500, 100),
            profile("goldenfood", 1_500_000_000_000L, 500_000_000_000L, 3_000_000_000_000L, 1_000_000_000_000L, 500_000_000_000L, 1_000, 3_500, 2_650, 400, 500, 2_500, 220),
            profile("dailybrew", 450_000_000_000L, 200_000_000_000L, 900_000_000_000L, 300_000_000_000L, 100_000_000_000L, 2_150, 4_200, 3_600, 650, 600, 500, 500),
            profile("marketway", 6_250_000_000_000L, 1_500_000_000_000L, 10_000_000_000_000L, 3_000_000_000_000L, 2_000_000_000_000L, 300, 2_400, 1_900, 300, 400, 3_500, 90),
            profile("quickbox", 1_500_000_000_000L, 500_000_000_000L, 2_500_000_000_000L, 700_000_000_000L, 300_000_000_000L, 1_050, 3_800, 2_900, 550, 550, 1_500, 250),
            profile("hubstore", 375_000_000_000L, 150_000_000_000L, 600_000_000_000L, 200_000_000_000L, 50_000_000_000L, 2_150, 4_500, 4_000, 800, 650, 0, 520),
            profile("ironworks", 3_500_000_000_000L, 1_000_000_000_000L, 12_000_000_000_000L, 3_000_000_000_000L, 2_000_000_000_000L, 300, 3_600, 2_500, 700, 500, 3_000, 130),
            profile("motorline", 1_500_000_000_000L, 500_000_000_000L, 4_000_000_000_000L, 1_200_000_000_000L, 300_000_000_000L, 1_050, 4_000, 2_900, 700, 550, 2_000, 260),
            profile("nextchem", 450_000_000_000L, 300_000_000_000L, 1_500_000_000_000L, 500_000_000_000L, 100_000_000_000L, 2_200, 4_800, 4_000, 1_000, 650, 0, 580),
            profile("signalnet", 4_500_000_000_000L, 1_500_000_000_000L, 18_000_000_000_000L, 6_000_000_000_000L, 2_000_000_000_000L, 250, 4_500, 3_200, 900, 500, 4_000, 80),
            profile("bluewave", 1_750_000_000_000L, 600_000_000_000L, 6_000_000_000_000L, 2_000_000_000_000L, 400_000_000_000L, 1_000, 4_800, 3_600, 850, 550, 2_500, 240),
            profile("linktel", 500_000_000_000L, 200_000_000_000L, 2_000_000_000_000L, 800_000_000_000L, 100_000_000_000L, 2_150, 4_200, 3_500, 900, 650, 500, 500),
            profile("corevision", 700_000_000_000L, 1_000_000_000_000L, 2_400_000_000_000L, 600_000_000_000L, 400_000_000_000L, 1_400, 7_000, 5_200, 600, 450, 1_500, 280),
            profile("greentable", 4_400_000_000_000L, 1_000_000_000_000L, 9_000_000_000_000L, 2_400_000_000_000L, 1_600_000_000_000L, 500, 3_400, 2_700, 350, 450, 3_500, 110),
            profile("logibridge", 2_200_000_000_000L, 800_000_000_000L, 4_400_000_000_000L, 1_400_000_000_000L, 600_000_000_000L, 1_000, 3_600, 2_700, 550, 500, 2_000, 280),
            profile("hanbitrobotics", 1_000_000_000_000L, 800_000_000_000L, 3_000_000_000_000L, 900_000_000_000L, 400_000_000_000L, 1_800, 4_600, 3_200, 900, 650, 0, 560),
            profile("orbitalnet", 1_200_000_000_000L, 800_000_000_000L, 7_000_000_000_000L, 3_000_000_000_000L, 800_000_000_000L, 2_200, 6_000, 5_200, 1_200, 700, 0, 620),
            profile("dataforge", 2_400_000_000_000L, 2_000_000_000_000L, 6_000_000_000_000L, 1_000_000_000_000L, 1_000_000_000_000L, 800, 6_500, 4_800, 700, 500, 3_000, 130),
            profile("wellnessfood", 1_400_000_000_000L, 700_000_000_000L, 3_000_000_000_000L, 800_000_000_000L, 500_000_000_000L, 1_100, 4_000, 3_000, 500, 450, 2_000, 260),
            profile("metrocommerce", 6_000_000_000_000L, 1_600_000_000_000L, 12_000_000_000_000L, 3_000_000_000_000L, 2_000_000_000_000L, 400, 2_500, 2_000, 300, 400, 3_500, 100),
            profile("solidcell", 2_800_000_000_000L, 1_200_000_000_000L, 7_000_000_000_000L, 2_400_000_000_000L, 1_000_000_000_000L, 1_000, 3_800, 2_800, 750, 550, 2_000, 300),
            profile("skylink", 5_000_000_000_000L, 2_000_000_000_000L, 16_000_000_000_000L, 6_000_000_000_000L, 3_000_000_000_000L, 500, 4_700, 3_400, 850, 500, 4_000, 90),
            profile("cubelogic", 600_000_000_000L, 800_000_000_000L, 1_800_000_000_000L, 400_000_000_000L, 300_000_000_000L, 2_400, 7_200, 5_200, 950, 650, 0, 650),
            profile("tastelab", 2_000_000_000_000L, 1_200_000_000_000L, 4_000_000_000_000L, 1_200_000_000_000L, 800_000_000_000L, 2_000, 4_300, 3_500, 700, 600, 0, 540),
            profile("pickandgo", 3_000_000_000_000L, 1_200_000_000_000L, 4_000_000_000_000L, 1_400_000_000_000L, 600_000_000_000L, 2_300, 2_900, 2_400, 650, 550, 0, 600),
            profile("ecometal", 7_000_000_000_000L, 1_600_000_000_000L, 16_000_000_000_000L, 4_000_000_000_000L, 2_000_000_000_000L, 400, 3_400, 2_500, 700, 500, 3_500, 120),
            profile("nexusmobile", 2_800_000_000_000L, 1_000_000_000_000L, 6_400_000_000_000L, 2_200_000_000_000L, 800_000_000_000L, 900, 4_500, 3_400, 750, 550, 2_500, 260),
            profile("auroralabs", 700_000_000_000L, 1_000_000_000_000L, 1_600_000_000_000L, 300_000_000_000L, 200_000_000_000L, 2_500, 7_000, 5_200, 900, 650, 0, 680)
    );

    public ListedCompanyFinancialProfile require(String stockKey) {
        return profiles.stream()
                .filter(profile -> profile.stockKey().equals(stockKey))
                .findFirst()
                .orElseThrow();
    }

    /** NPC 재무 시뮬레이션이 직접 관리하는 고정 종목인지 확인한다. */
    public boolean supports(String stockKey) {
        return profiles.stream().anyMatch(profile -> profile.stockKey().equals(stockKey));
    }

    /** 같은 업종에서 원래 매출 규모가 가장 비슷한 상장기업. */
    Optional<StockSpec> closestRival(StockSpec stock, Collection<StockSpec> stocks) {
        if (!supports(stock.key())) return Optional.empty();
        double revenue = require(stock.key()).quarterlyRevenue();
        return stocks.stream()
                .filter(other -> !other.key().equals(stock.key()) && other.industry().equals(stock.industry()) && supports(other.key()))
                .min(Comparator.comparingDouble((StockSpec other) ->
                                Math.abs(Math.log(require(other.key()).quarterlyRevenue() / revenue)))
                        .thenComparing(StockSpec::key));
    }

    private ListedCompanyFinancialProfile profile(
            String stockKey,
            long quarterlyRevenue,
            long cash,
            long nonCashAssets,
            long debt,
            long otherLiabilities,
            int annualGrowthBasisPoints,
            int grossMarginBasisPoints,
            int operatingExpenseBasisPoints,
            int capitalExpenditureBasisPoints,
            int annualDepreciationBasisPoints,
            int dividendPayoutBasisPoints,
            int quarterlyNoiseBasisPoints
    ) {
        // 장기 복리 과열과 정체를 막기 위해 연간 성장률을 6.5~22%로 정규화한다.
        int normalizedGrowth = Math.clamp(annualGrowthBasisPoints, 650, 2_200);
        return new ListedCompanyFinancialProfile(
                stockKey,
                quarterlyRevenue,
                cash,
                nonCashAssets,
                debt,
                otherLiabilities,
                normalizedGrowth,
                grossMarginBasisPoints,
                operatingExpenseBasisPoints,
                capitalExpenditureBasisPoints,
                annualDepreciationBasisPoints,
                dividendPayoutBasisPoints,
                quarterlyNoiseBasisPoints
        );
    }
}
