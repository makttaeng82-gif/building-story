package com.game.buildingstory.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyCompetitorTests {

    @Test
    void quarterlyBenchmarkGrowthConvergesToEachStrategyTarget() {
        CompanyCompetitor frontier = competitor("frontier", 230);
        CompanyCompetitor popular = competitor("popular", 185);
        CompanyCompetitor trust = competitor("trust", 195);

        for (int quarter = 0; quarter < 200; quarter++) {
            frontier.advanceQuarter(1.0);
            popular.advanceQuarter(1.0);
            trust.advanceQuarter(1.0);
        }

        assertThat(frontier.getBenchmark()).isEqualTo(2_600);
        assertThat(popular.getBenchmark()).isEqualTo(2_200);
        assertThat(trust.getBenchmark()).isEqualTo(2_400);
    }

    @Test
    void twentyYearGrowthRemainsBelowTargetWithoutStoppingEarlyProgress() {
        CompanyCompetitor frontier = competitor("frontier", 230);
        CompanyCompetitor popular = competitor("popular", 185);
        CompanyCompetitor trust = competitor("trust", 195);

        for (int quarter = 0; quarter < 80; quarter++) {
            frontier.advanceQuarter(1.0);
            popular.advanceQuarter(1.0);
            trust.advanceQuarter(1.0);
        }

        assertThat(frontier.getBenchmark()).isBetween(2_500, 2_600);
        assertThat(popular.getBenchmark()).isBetween(1_800, 2_200);
        assertThat(trust.getBenchmark()).isBetween(2_100, 2_400);
    }

    @Test
    void aBadQuarterLowersTechnologyAndAStrongGenerationSpeedsItUp() {
        CompanyCompetitor failed = competitor("frontier", 1_000);
        failed.advanceQuarter(-0.6);
        CompanyCompetitor steady = competitor("frontier", 1_000);
        steady.advanceQuarter(1.0);
        CompanyCompetitor ahead = competitor("frontier", 1_000);
        ahead.changeGenerationTrend(30);
        ahead.advanceQuarter(1.0);

        CompanyCompetitor atPeak = competitor("frontier", 2_600);
        atPeak.advanceQuarter(-0.6);

        assertThat(atPeak.getBenchmark()).isLessThan(2_600);
        assertThat(failed.getBenchmark()).isLessThan(1_000);
        assertThat(steady.getBenchmark()).isGreaterThan(1_000);
        assertThat(ahead.getBenchmark()).isGreaterThan(steady.getBenchmark());
    }

    @Test
    void eachRivalKeepsItsOwnStrengthInsteadOfBecomingPerfectInEverything() {
        CompanyCompetitor popular = competitor("popular", 185);
        CompanyCompetitor trust = competitor("trust", 195);
        for (int quarter = 0; quarter < 80; quarter++) {
            popular.advanceQuarter(1.0);
            trust.advanceQuarter(1.0);
        }

        assertThat(popular.getMarketing()).isGreaterThan(trust.getMarketing() + 20);
        assertThat(trust.getSecurity()).isGreaterThan(popular.getSecurity() + 15);
        assertThat(popular.getSecurity()).isLessThan(100);
    }

    @Test
    void aTemporaryMoveWorksOnlyUntilItsLastMonth() {
        CompanyCompetitor popular = competitor("popular", 185);
        assertThat(popular.boostAt(1)).isZero();

        popular.startMove("전국 할인 공세 중", 10, 16, 24.0);

        assertThat(popular.boostAt(16)).isEqualTo(10);
        assertThat(popular.moveLabelAt(16)).isEqualTo("전국 할인 공세 중");
        assertThat(popular.boostAt(17)).isZero();
        assertThat(popular.moveLabelAt(17)).isEmpty();
    }

    private CompanyCompetitor competitor(String key, int benchmark) {
        return new CompanyCompetitor(
                null, key, key, "test", benchmark,
                50, 50, 50, 50, 50, 25
        );
    }
}
