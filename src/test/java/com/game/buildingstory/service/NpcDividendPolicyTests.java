package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcDividendPolicyTests {
    @Test
    void quarterCanPayLessWithoutChangingThePolicyRate() {
        long reserve = NpcDividendPolicy.operatingReserve(600, 240, 60);
        assertThat(reserve).isEqualTo(300);
        assertThat(NpcDividendPolicy.payment(400, 2_500, 500, reserve, 10))
                .isEqualTo(new NpcDividendPolicy.Payment(10, false));
        assertThat(NpcDividendPolicy.payment(400, 2_500, 350, reserve, 10))
                .isEqualTo(new NpcDividendPolicy.Payment(5, true));
        assertThat(NpcDividendPolicy.payment(400, 2_500, 300, reserve, 10))
                .isEqualTo(new NpcDividendPolicy.Payment(0, true));
        assertThat(NpcDividendPolicy.payment(-400, 2_500, 500, reserve, 10))
                .isEqualTo(new NpcDividendPolicy.Payment(0, false));
    }

    @Test
    void annualReviewKeepsTheBaseIdentityAndChangesOneStepOnlyAfterFourActualQuarters() {
        var healthy = IntStream.rangeClosed(1, 4).mapToObj(i -> report(2, 5 - i, 10, 1_000, 500L)).toList();
        assertThat(NpcDividendPolicy.review(2_500, 2_500, healthy))
                .hasValueSatisfying(change -> assertThat(change.basisPoints()).isEqualTo(3_000));
        assertThat(NpcDividendPolicy.review(0, 0, healthy))
                .hasValueSatisfying(change -> assertThat(change.basisPoints()).isEqualTo(500));
        assertThat(NpcDividendPolicy.review(0, 1_000, healthy)).isEmpty();
        assertThat(NpcDividendPolicy.review(2_500, 2_500, healthy.subList(0, 3))).isEmpty();
        when(healthy.getLast().isBaselineHistory()).thenReturn(true);
        assertThat(NpcDividendPolicy.review(2_500, 2_500, healthy)).isEmpty();
        when(healthy.getLast().isBaselineHistory()).thenReturn(false);
        when(healthy.getFirst().getEndingDebt()).thenReturn(3_000L);
        assertThat(NpcDividendPolicy.review(2_500, 2_500, healthy)).hasValueSatisfying(change -> {
            assertThat(change.basisPoints()).isEqualTo(2_000);
            assertThat(change.reason()).contains("부채");
        });
        when(healthy.getFirst().getEndingDebt()).thenReturn(1_500L);
        assertThat(NpcDividendPolicy.review(2_500, 2_500, healthy)).isEmpty();
    }

    @Test
    void historySeparatesPartialYearsQuarterlyChangesAndPolicyChanges() {
        var reports = new ArrayList<ListedCompanyQuarterlyReport>();
        reports.add(report(4, 1, 4, 1_000, 500));
        when(reports.getFirst().isDividendCashLimited()).thenReturn(true);
        for (int year = 3; year > 0; year--) {
            for (int quarter = 4; quarter > 0; quarter--) {
                reports.add(report(year, quarter, year * 10L, 1_000, 500));
            }
        }
        var change = reports.get(1);
        when(change.getNextDividendPayoutBasisPoints()).thenReturn(3_000);
        when(change.getAppliedDividendPayoutBasisPoints()).thenReturn(2_500);
        when(change.getDividendPolicyReason()).thenReturn("잉여현금");
        var history = StockDividendHistoryView.from(reports, value -> value + "원");
        assertThat(history.streak()).isEqualTo("주당배당 2년 연속 증가");
        assertThat(history.years().getFirst().change().text()).isEqualTo("확정 1/4분기");
        assertThat(history.years().get(1).change().text()).isEqualTo("+40원 (+50.0%)");
        assertThat(history.quarters().getFirst().change().direction()).isEqualTo("down");
        assertThat(history.quarters().getFirst().note()).isEqualTo("운영자금 보호");
        assertThat(history.policyChanges()).singleElement().satisfies(policy -> {
            assertThat(policy.effectivePeriod()).isEqualTo("4년 1분기부터");
            assertThat(policy.rates()).isEqualTo("25% → 30%");
        });
    }

    private ListedCompanyQuarterlyReport report(int year, int quarter, long dividend, long profit, long cash) {
        var report = mock(ListedCompanyQuarterlyReport.class);
        int period = (year - 1) * 4 + quarter - 1;
        int end = GameCalendar.elapsedDay(year + (quarter == 4 ? 1 : 0), quarter % 4 * 3 + 1, 1);
        when(report.getFiscalYear()).thenReturn(year);
        when(report.getFiscalQuarter()).thenReturn(quarter);
        when(report.getFiscalPeriodIndex()).thenReturn(period);
        when(report.getPublishedElapsedDay()).thenReturn(end);
        when(report.getDividendPerShare()).thenReturn(dividend);
        when(report.getNetIncome()).thenReturn(profit);
        when(report.getEndingCash()).thenReturn(cash);
        when(report.getEndingNetAssets()).thenReturn(2_000L);
        when(report.getCostOfRevenue()).thenReturn(450L);
        when(report.getOperatingExpenses()).thenReturn(150L);
        when(report.getNextDividendPayoutBasisPoints()).thenReturn(null);
        return report;
    }
}
