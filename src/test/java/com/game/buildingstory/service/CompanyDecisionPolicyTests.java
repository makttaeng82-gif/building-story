package com.game.buildingstory.service;

import com.game.buildingstory.service.CompanyDecisionPolicy.Situation;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

import static com.game.buildingstory.service.CompanyDecisionType.COST_CUT;
import static com.game.buildingstory.service.CompanyDecisionType.EXPAND;
import static com.game.buildingstory.service.CompanyDecisionType.PRICE_WAR;
import static com.game.buildingstory.service.CompanyDecisionType.RAISE_DIVIDEND;
import static com.game.buildingstory.service.CompanyDecisionType.REPAY_DEBT;
import static org.assertj.core.api.Assertions.assertThat;

class CompanyDecisionPolicyTests {
    @Test
    void stanceDecidesWhatACompanyDoesFirst() {
        assertThat(mostChosen(situation(CompanyStance.GROWTH, 0, 50, 60))).isEqualTo(EXPAND);
        assertThat(mostChosen(situation(CompanyStance.PROFIT, 0, 50, 60))).isEqualTo(COST_CUT);
        assertThat(mostChosen(situation(CompanyStance.SHAREHOLDER, 0, 50, 60))).isEqualTo(RAISE_DIVIDEND);
        assertThat(mostChosen(situation(CompanyStance.STABLE, 0, 50, 60))).isEqualTo(REPAY_DEBT);
    }

    @Test
    void impossibleDecisionsAreNeverChosen() {
        var indebted = new Situation(CompanyStance.STABLE, 0, 100, 1_000, 0, false, 0, 0, 0, 110, false, 0);
        assertThat(choices(indebted)).containsOnlyKeys(COST_CUT);
    }

    @Test
    void laggingSharePriceMakesTheBoardDecideSooner() {
        assertThat(decisions(situation(CompanyStance.PROFIT, -25, 50, 60)))
                .isGreaterThan(decisions(situation(CompanyStance.PROFIT, -12, 50, 60)));
        assertThat(decisions(situation(CompanyStance.PROFIT, -12, 50, 60)))
                .isGreaterThan(decisions(situation(CompanyStance.PROFIT, 5, 50, 60)));
    }

    @Test
    void visibleCompanyNumbersMoveTheOddsOfSuccess() {
        var healthy = new Situation(CompanyStance.GROWTH, 0, 20, 200, 100, false, 200, 0, 500, 40, true, 300);
        var strained = new Situation(CompanyStance.GROWTH, 0, 100, 1_000, 0, false, -200, 0, -500, 120, true, -300);
        assertThat(CompanyDecisionPolicy.successPercent(EXPAND, healthy)).isEqualTo(78);
        assertThat(CompanyDecisionPolicy.successPercent(EXPAND, strained)).isEqualTo(25);
        assertThat(CompanyDecisionPolicy.successPercent(PRICE_WAR, healthy)).isEqualTo(70);
        assertThat(CompanyDecisionPolicy.successPercent(PRICE_WAR, strained)).isEqualTo(25);
    }

    /** 발표만 보고 사면 평균적으로 이득이 없어야 한다. */
    @Test
    void announcementAndResultAverageToZero() {
        for (var type : new CompanyDecisionType[]{EXPAND, COST_CUT, PRICE_WAR}) {
            for (int percent = 25; percent <= 80; percent++) {
                int opening = type.openingBasisPoints(percent);
                double later = (percent * (type.impactBasisPoints(true) - opening)
                        + (100 - percent) * (type.impactBasisPoints(false) - opening)) / 100.0;
                assertThat(later).as("%s %d%%", type, percent).isBetween(-1.0, 1.0);
            }
        }
    }

    @Test
    void everyNpcCompanyHasAStance() {
        assertThat(new StockCatalog().all()).allSatisfy(stock -> assertThat(CompanyStance.of(stock.key())).isNotNull());
    }

    private Situation situation(CompanyStance stance, int relativeReturn, int debtPercent, int expansionDebtPercent) {
        return new Situation(stance, relativeReturn, debtPercent, 1_000, 500, true, 0, 0, 0, expansionDebtPercent, true, 0);
    }

    private int decisions(Situation situation) {
        var random = new Random(7);
        int count = 0;
        for (int i = 0; i < 2_000; i++) {
            if (CompanyDecisionPolicy.decidesNow(situation, random)) count++;
        }
        return count;
    }

    private CompanyDecisionType mostChosen(Situation situation) {
        return choices(situation).entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
    }

    private Map<CompanyDecisionType, Integer> choices(Situation situation) {
        var random = new Random(7);
        var counts = new EnumMap<CompanyDecisionType, Integer>(CompanyDecisionType.class);
        for (int i = 0; i < 2_000; i++) {
            counts.merge(CompanyDecisionPolicy.choose(situation, random), 1, Integer::sum);
        }
        return counts;
    }
}
