package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class CompanyRivalPolicyTests {
    private static double averageGrowth(String key, int penalty) {
        return IntStream.range(0, 100)
                .mapToDouble(roll -> CompanyRivalPolicy.growth(key, CompanyRivalPolicy.quarter(key, penalty, roll))).average().orElseThrow();
    }

    @ParameterizedTest
    @ValueSource(strings = {"frontier", "popular", "trust"})
    void quarterlyLuckKeepsTheAverageGrowthButSlowsTheLeader(String key) {
        assertThat(averageGrowth(key, CompanyRivalPolicy.leaderPenalty(false, 40))).isCloseTo(1.0, offset(0.02));
        double leading = averageGrowth(key, CompanyRivalPolicy.leaderPenalty(true, 28));
        assertThat(leading).isBetween(0.6, 0.9);
        assertThat(averageGrowth(key, CompanyRivalPolicy.leaderPenalty(true, 36))).isLessThan(leading).isPositive();
    }

    @Test
    void eachRivalAttacksInItsOwnWayWithSimilarWeight() {
        assertThat(java.util.List.of("frontier", "popular", "trust")).extracting(key -> CompanyRivalPolicy.attack(key).months())
                .doesNotHaveDuplicates();
        for (String key : java.util.List.of("frontier", "popular", "trust")) {
            var attack = CompanyRivalPolicy.attack(key);
            assertThat(attack.score() * attack.months()).isBetween(38.0, 44.0);
            assertThat(attack.asCheck().score()).isLessThan(attack.score());
        }
    }

    @Test
    void counterattackDependsOnWhoIsStrongerInTheRivalsField() {
        assertThat(new CompanyRivalPolicy.Contest("기술", 120, 100).counterScore(10)).isNegative();
        assertThat(new CompanyRivalPolicy.Contest("기술", 100, 100).counterScore(10))
                .isGreaterThan(new CompanyRivalPolicy.Contest("기술", 120, 100).counterScore(10));
        assertThat(new CompanyRivalPolicy.Contest("기술", 80, 100).counterScore(10))
                .isPositive().isLessThan(10);
    }
}
