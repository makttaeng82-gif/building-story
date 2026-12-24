package com.game.buildingstory.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyGrowthStageTests {

    @Test
    void centralizesStageLimitsCostsPlansAndContractGrades() {
        assertThat(CompanyGrowthStage.FOUNDED.getMajorWorkSlotLimit()).isEqualTo(2);
        assertThat(CompanyGrowthStage.GROWTH.getMajorWorkSlotLimit()).isEqualTo(3);
        assertThat(CompanyGrowthStage.LARGE.getMajorWorkSlotLimit()).isEqualTo(4);
        assertThat(CompanyGrowthStage.GLOBAL.getMajorWorkSlotLimit()).isEqualTo(6);

        assertThat(CompanyGrowthStage.GROWTH.isProPlanAvailable()).isTrue();
        assertThat(CompanyGrowthStage.GROWTH.isMaxPlanAvailable()).isFalse();
        assertThat(CompanyGrowthStage.LARGE.isMaxPlanAvailable()).isTrue();

        assertThat(CompanyGrowthStage.FOUNDED.getHighestContractType())
                .isEqualTo(CompanyCustomerContractType.TRIAL);
        assertThat(CompanyGrowthStage.GLOBAL.getHighestContractType())
                .isEqualTo(CompanyCustomerContractType.STRATEGIC);

        assertThat(CompanyGrowthStage.values()).containsExactly(CompanyGrowthStage.FOUNDED, CompanyGrowthStage.GROWTH,
                CompanyGrowthStage.MIDSIZE, CompanyGrowthStage.LARGE, CompanyGrowthStage.GLOBAL);
        assertThat(CompanyGrowthStage.MIDSIZE.getContractLimit()).isEqualTo(7);
        assertThat(CompanyGrowthStage.MIDSIZE.getMajorWorkSlotLimit()).isEqualTo(3);
        assertThat(CompanyGrowthStage.MIDSIZE.isMaxPlanAvailable()).isFalse();
        assertThat(CompanyHeadquartersTier.LV4.getRequiredStage()).isEqualTo(CompanyGrowthStage.MIDSIZE);
        assertThat(CompanyHeadquartersTier.LV5.getRequiredStage()).isEqualTo(CompanyGrowthStage.LARGE);
        assertThat(CompanyOverseasRegion.LONDON.getRequiredStage()).isEqualTo(CompanyGrowthStage.MIDSIZE);
        assertThat(CompanyOverseasRegion.SINGAPORE.getRequiredStage()).isEqualTo(CompanyGrowthStage.LARGE);

        assertThat(CompanyGrowthStage.GLOBAL.qualifies(5_000_000_000_000L, 80_000_000L)).isTrue();
        assertThat(CompanyGrowthStage.GLOBAL.qualifies(4_999_999_999_999L, 80_000_000L)).isFalse();
        assertThat(CompanyGrowthStage.GLOBAL.qualifies(5_000_000_000_000L, 79_999_999L)).isFalse();

        assertThat(CompanyGrowthStage.GROWTH.getDevelopmentCostPercent()).isEqualTo(22);
        assertThat(CompanyGrowthStage.GROWTH.getMarketingCostPercent()).isEqualTo(10);
        assertThat(CompanyGrowthStage.GROWTH.getPlatformCostPercent()).isEqualTo(12);
        assertThat(CompanyGrowthStage.GROWTH.getGeneralSalaryMultiplier()).isEqualTo(1.15);
    }
}
