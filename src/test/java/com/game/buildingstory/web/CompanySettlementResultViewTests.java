package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.PlayerCompany;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class CompanySettlementResultViewTests {
    private static final long EOK = 100_000_000L;

    @Test
    void revenueLossIsNamedWhenItIsTheMainCause() {
        assertThat(profitDelta(settlement(100 * EOK, 10 * EOK, 0), settlement(50 * EOK, 11 * EOK, 0)))
                .contains("매출 -50억").doesNotContain("급여");
    }

    @Test
    void costIsNamedWhenItGrewMoreThanRevenueFell() {
        assertThat(profitDelta(settlement(100 * EOK, 10 * EOK, 0), settlement(99 * EOK, 40 * EOK, 0)))
                .contains("급여 +30억").doesNotContain("매출");
    }

    @Test
    void suspendedMonthSaysOperationsStopped() {
        var view = view(settlement(100 * EOK, 10 * EOK, 0), settlement(50 * EOK, 90 * EOK, 40 * EOK));

        assertThat(view.headline()).isEqualTo("운영중단 · 미지급 40억원");
        assertThat(view.tone()).isEqualTo("danger");
    }

    private String profitDelta(CompanyMonthlySettlement previous, CompanyMonthlySettlement latest) {
        return view(previous, latest).metrics().getLast().delta();
    }

    private CompanySettlementResultView view(CompanyMonthlySettlement previous, CompanyMonthlySettlement latest) {
        return CompanySettlementResultView.from(mock(PlayerCompany.class), List.of(latest, previous), List.of(), new MoneyText());
    }

    private CompanyMonthlySettlement settlement(long revenue, long payroll, long unpaid) {
        long profit = revenue - payroll;
        var settlement = new CompanyMonthlySettlement(null, 1, 1, 1, revenue, 0, 0, payroll, 0, 0, 0, 0, 0, 0, 0,
                profit, 0, profit, 0, 0, unpaid);
        ReflectionTestUtils.setField(settlement, "id", 1L);
        return settlement;
    }
}
