package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

/** 운영자금 보호와 연말 배당성향 검토는 서로 다른 결정이다. */
final class NpcDividendPolicy {
    static final String NEWS_FAMILY = "배당정책";
    private static final int POLICY_STEP = 500;
    private static final int MAX_POLICY = 5_000;
    private static final int UPLIFT_FROM_BASE = 1_000;

    private NpcDividendPolicy() {
    }

    static long operatingReserve(long quarterlyCostOfRevenue, long quarterlyOperatingExpenses, long quarterlyInterest) {
        return (quarterlyCostOfRevenue + quarterlyOperatingExpenses + quarterlyInterest) / 3;
    }

    static Payment payment(long netIncome, int rate, long preDividendCash, long reserve, long shares) {
        long target = scale(Math.max(0, netIncome), rate) / shares;
        long actual = Math.min(target, Math.max(0, preDividendCash - reserve) / shares);
        return new Payment(actual, actual < target);
    }

    static long projectedPerShare(ListedCompany company) {
        long expectedRevenue = company.getExpectedRevenue();
        long expectedProfit = company.getExpectedNetIncome();
        long interest = scale(company.getDebt(), ListedCompanyFinancialService.QUARTERLY_INTEREST_BASIS_POINTS);
        long reserve = operatingReserve(expectedRevenue - scale(expectedRevenue, company.getGrossMarginBasisPoints()),
                scale(expectedRevenue, company.getOperatingExpenseBasisPoints()), interest);
        long projectedCash = company.getCash() + expectedProfit
                + scale(company.getNonCashAssets(), company.getAnnualDepreciationBasisPoints() / 4)
                - scale(expectedRevenue, company.getCapitalExpenditureBasisPoints());
        return payment(expectedProfit, company.appliedDividendPayoutBasisPoints(), projectedCash, reserve,
                company.getIssuedShares()).perShare();
    }

    static Optional<Decision> review(int base, int current, List<ListedCompanyQuarterlyReport> year) {
        if (year.size() != 4) return Optional.empty();
        var latest = year.getFirst();
        if (latest.getFiscalQuarter() != 4 || year.stream().anyMatch(report -> report.isBaselineHistory()
                || report.getFiscalYear() != latest.getFiscalYear()) || year.stream()
                .map(ListedCompanyQuarterlyReport::getFiscalQuarter).distinct().count() != 4) {
            return Optional.empty();
        }
        long profitableQuarters = year.stream().filter(report -> report.getNetIncome() > 0).count();
        long profit = year.stream().mapToLong(ListedCompanyQuarterlyReport::getNetIncome).sum();
        long freeCash = year.stream().mapToLong(report ->
                report.getNetIncome() + report.getDepreciation() - report.getCapitalExpenditure()).sum();
        long reserve = operatingReserve(latest.getCostOfRevenue(), latest.getOperatingExpenses(), latest.getInterestExpense());

        if (profit <= 0 || profitableQuarters <= 2) {
            return decrease(current, "최근 4분기 수익성 부진");
        }
        if (latest.getEndingNetAssets() <= 0 || latest.getEndingDebt() > latest.getEndingNetAssets()) {
            return decrease(current, "순자산 대비 부채 부담 확대");
        }
        if (latest.getEndingCash() < reserve && freeCash <= 0) {
            return decrease(current, "운영자금 부족과 잉여현금 감소");
        }
        int raised = Math.min(current + POLICY_STEP, Math.min(MAX_POLICY, base + UPLIFT_FROM_BASE));
        if (raised > current && profitableQuarters == 4
                && latest.getEndingCash() >= 2 * reserve
                && latest.getEndingDebt() <= latest.getEndingNetAssets() / 2
                && freeCash >= scale(profit, raised)) {
            return Optional.of(new Decision(raised, "4분기 연속 흑자와 배당을 감당할 잉여현금"));
        }
        return Optional.empty();
    }

    /** 연말 검토와 별도로, 이사회가 주가를 올리려고 배당을 늘릴 여유가 있는지 본다. */
    static Optional<Integer> affordableRaise(int base, int current, int uplift, List<ListedCompanyQuarterlyReport> year) {
        if (year.size() != 4 || year.stream().anyMatch(report -> report.isBaselineHistory() || report.getNetIncome() <= 0)) {
            return Optional.empty();
        }
        var latest = year.getFirst();
        int raised = Math.min(current + POLICY_STEP, Math.min(MAX_POLICY, base + uplift));
        long reserve = operatingReserve(latest.getCostOfRevenue(), latest.getOperatingExpenses(), latest.getInterestExpense());
        return raised > current && latest.getNextDividendPayoutBasisPoints() == null
                && latest.getEndingCash() >= reserve * 6 / 5
                && latest.getEndingDebt() <= latest.getEndingNetAssets() * 7 / 10 ? Optional.of(raised) : Optional.empty();
    }

    private static Optional<Decision> decrease(int current, String reason) {
        return current == 0 ? Optional.empty() : Optional.of(new Decision(Math.max(0, current - POLICY_STEP), reason));
    }

    private static long scale(long value, int bp) {
        return BigInteger.valueOf(value).multiply(BigInteger.valueOf(bp)).divide(BigInteger.valueOf(10_000)).longValueExact();
    }

    static String rateText(int bp) {
        return BigDecimal.valueOf(bp, 2).stripTrailingZeros().toPlainString() + "%";
    }

    record Payment(long perShare, boolean cashLimited) {
    }

    record Decision(int basisPoints, String reason) {
    }
}
