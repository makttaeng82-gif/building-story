package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyMomentumPolicyTests {
    @Test
    void withoutACauseMomentumLastsTwoToFourQuarters() {
        var random = new Random(3) {
            @Override public double nextGaussian() { return 0; }
        };
        for (int trial = 0; trial < 500; trial++) {
            assertThat(CompanyMomentumPolicy.afterEarnings(1, 1, 0, 0, 50, random)).isEqualTo(1);
            assertThat(CompanyMomentumPolicy.afterEarnings(1, 4, 0, 0, 50, random)).isZero();
        }
    }

    @Test
    void goodAndBadEarningsStartEitherDirectionEquallyOften() {
        assertThat(shareOfUpturns(1_500, 50)).isBetween(0.46, 0.54);
        assertThat(shareOfUpturns(-1_500, 50)).isBetween(0.46, 0.54);
        // 이미 호황인 회사도 좋은 실적만으로는 계속될지 알 수 없다.
        var random = new Random(5);
        long kept = java.util.stream.IntStream.range(0, 5_000)
                .filter(trial -> CompanyMomentumPolicy.afterEarnings(1, 1, 1_500, 0, 50, random) == 1).count();
        assertThat(kept / 5_000.0).isBetween(0.46, 0.54);
    }

    @Test
    void momentumPushesPriceAndGrowthInTheSameDirection() {
        for (var risk : StockRiskType.values()) {
            assertThat(CompanyMomentumPolicy.driftPercent(1, risk)).isPositive()
                    .isEqualTo(-CompanyMomentumPolicy.driftPercent(-1, risk));
            assertThat(CompanyMomentumPolicy.driftPercent(0, risk)).isZero();
        }
        assertThat(CompanyMomentumPolicy.annualGrowthBasisPoints(1)).isPositive();
        assertThat(CompanyMomentumPolicy.annualGrowthBasisPoints(-1)).isNegative();
    }

    /** 좋은 실적이든 나쁜 실적이든 회사 사정이 같으면 호황이 될 확률도 같다. */
    @Test
    void companyStateTiltsTheDirection() {
        assertThat(shareOfUpturns(1_500, 66)).isBetween(0.62, 0.70);
        assertThat(shareOfUpturns(-1_500, 34)).isBetween(0.30, 0.38);
    }

    private double shareOfUpturns(int surprise, int upturnPercent) {
        var random = new Random(11);
        int up = 0;
        int started = 0;
        for (int trial = 0; trial < 5_000; trial++) {
            int next = CompanyMomentumPolicy.afterEarnings(0, 0, surprise, 0, upturnPercent, random);
            if (next != 0) started++;
            if (next > 0) up++;
        }
        return up / (double) started;
    }
}
