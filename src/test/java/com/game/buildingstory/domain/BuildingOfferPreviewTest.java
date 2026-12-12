package com.game.buildingstory.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BuildingOfferPreviewTest {
    @Test
    void purchasePreviewUsesSameRentAndInterestRulesAsLoanEligibility() {
        Player player = new Player("preview-test", "hash");
        BuildingOffer offer = new BuildingOffer(
                player, "청주", 1, "원룸", "미리보기 원룸", 30_000_000L, 200_000L, 4, ValuationStatus.FAIR);

        assertThat(offer.expectedMonthlyNetRent()).isEqualTo(135_000L);
        assertThat(offer.loanAmount()).isEqualTo(24_000_000L);
        assertThat(offer.expectedMonthlyLoanInterest(player)).isEqualTo(96_000L);
        assertThat(offer.expectedMonthlyCashFlowWithLoan(player)).isEqualTo(39_000L);
        assertThat(offer.expectedNetYieldPercent()).isCloseTo(5.32, org.assertj.core.data.Offset.offset(0.01));
    }

    @Test
    void monthlyInterestRoundsUpToTheNextWon() {
        assertThat(Loan.monthlyInterestFor(0L)).isZero();
        assertThat(Loan.monthlyInterestFor(100_000L)).isEqualTo(400L);
        assertThat(Loan.monthlyInterestFor(100_001L)).isEqualTo(401L);
    }
}
