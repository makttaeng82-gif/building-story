package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.LongFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** 상장 이후 확정된 분기 배당을 연간 합계와 정책 변경 이력으로 표시한다. */
public record StockDividendHistoryView(
        String streak, List<Annual> years, List<Quarter> quarters, List<PolicyChange> policyChanges
) {
    static StockDividendHistoryView from(List<ListedCompanyQuarterlyReport> reports, LongFunction<String> won) {
        Map<Integer, List<ListedCompanyQuarterlyReport>> byYear = reports.stream().collect(Collectors.groupingBy(
                ListedCompanyQuarterlyReport::getFiscalYear, () -> new TreeMap<>(Comparator.reverseOrder()), Collectors.toList()));
        var totals = byYear.entrySet().stream().map(entry -> new YearTotal(entry.getKey(), entry.getValue().size(),
                entry.getValue().stream().mapToLong(ListedCompanyQuarterlyReport::getDividendPerShare).sum())).toList();
        var completed = totals.stream().filter(YearTotal::complete).toList();
        int increases = 0;
        for (int i = 0; i + 1 < completed.size(); i++) {
            var recent = completed.get(i);
            var previous = completed.get(i + 1);
            if (recent.year() - 1 != previous.year() || recent.total() <= previous.total()) break;
            increases++;
        }
        String streak = increases > 0 ? "주당배당 " + increases + "년 연속 증가"
                : completed.size() < 2 ? "연간 비교 자료 부족" : "연속 증가 없음";
        var annualRows = new ArrayList<Annual>();
        for (int i = 0; i < Math.min(5, totals.size()); i++) {
            var current = totals.get(i);
            var prior = i + 1 < totals.size() ? totals.get(i + 1) : null;
            boolean comparable = current.complete() && prior != null && prior.complete() && current.year() - 1 == prior.year();
            var change = comparable ? change(current.total(), prior.total(), won)
                    : new Change(current.complete() ? "전년 비교 없음" : "확정 " + current.quarters() + "/4분기", "flat");
            annualRows.add(new Annual(current.year() + "년" + (current.complete() ? "" : " (부분)"),
                    won.apply(current.total()), change));
        }
        var quarterly = IntStream.range(0, Math.min(8, reports.size())).mapToObj(i -> {
            var current = reports.get(i);
            var prior = i + 1 < reports.size() ? reports.get(i + 1) : null;
            var change = prior == null || current.getFiscalPeriodIndex() - 1 != prior.getFiscalPeriodIndex()
                    ? new Change("직전 비교 없음", "flat")
                    : change(current.getDividendPerShare(), prior.getDividendPerShare(), won);
            String note = current.isDividendCashLimited() ? "운영자금 보호"
                    : current.getDividendPerShare() == 0 && current.getNetIncome() <= 0 ? "적자 · 무배당" : "";
            return new Quarter(current.getFiscalYear() + "년 " + current.getFiscalQuarter() + "분기",
                    GameCalendar.dateText(current.getPublishedElapsedDay()), won.apply(current.getDividendPerShare()), change, note);
        }).toList();
        var policies = reports.stream().filter(report -> report.getNextDividendPayoutBasisPoints() != null)
                .limit(5).map(report -> new PolicyChange(GameCalendar.dateText(report.getDividendPolicyElapsedDay()),
                        NpcDividendPolicy.rateText(report.getAppliedDividendPayoutBasisPoints()) + " → "
                                + NpcDividendPolicy.rateText(report.getNextDividendPayoutBasisPoints()),
                        report.getDividendPolicyReason(), nextPeriodText(report) + "부터")).toList();
        return new StockDividendHistoryView(streak, List.copyOf(annualRows), quarterly, policies);
    }

    private static String nextPeriodText(ListedCompanyQuarterlyReport report) {
        int next = report.getFiscalPeriodIndex() + 1;
        return FiscalQuarter.fiscalYear(next) + "년 " + FiscalQuarter.quarter(next) + "분기";
    }

    private static Change change(long current, long prior, LongFunction<String> won) {
        long difference = current - prior;
        if (difference == 0) return new Change("변동 없음", "flat");
        String sign = difference > 0 ? "+" : "-";
        String percent = prior == 0 ? " · 무배당에서 지급"
                : String.format(Locale.ROOT, " (%+.1f%%)", difference * 100.0 / prior);
        return new Change(sign + won.apply(Math.abs(difference)) + percent, difference > 0 ? "up" : "down");
    }

    private record YearTotal(int year, int quarters, long total) {
        boolean complete() { return quarters == 4; }
    }

    public record Change(String text, String direction) {}
    public record Annual(String year, String dividend, Change change) {}
    public record Quarter(String period, String date, String dividend, Change change, String note) {}
    public record PolicyChange(String date, String rates, String reason, String effectivePeriod) {}
}
