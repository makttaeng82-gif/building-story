package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** 최근 월 정산 이력으로부터 초경량 SVG 추이 차트와 손익 분해(워터폴)를 계산한다. */
public record CompanyPerformanceAnalyticsView(
        boolean available,
        String periodRangeLabel,
        String revenuePolyline,
        String profitPolyline,
        double zeroLineY,
        String latestRevenueText,
        String latestProfitText,
        String latestProfitTone,
        String runwayText,
        String runwayTone,
        List<BreakdownRow> breakdownRows
) {
    public record BreakdownRow(
            String label,
            String amountText,
            int barPercent,
            String tone,
            String navTarget
    ) {
    }

    public static CompanyPerformanceAnalyticsView empty() {
        return new CompanyPerformanceAnalyticsView(false, "", "", "", 32.0, "0원", "0원", "muted", "첫 결산 대기", "muted", List.of());
    }

    public static CompanyPerformanceAnalyticsView from(
            PlayerCompany company,
            List<CompanyMonthlySettlement> settlements,
            MoneyText moneyText
    ) {
        if (company == null || settlements == null || settlements.isEmpty()) {
            return empty();
        }
        List<CompanyMonthlySettlement> chronological = settlements.stream()
                .sorted(Comparator.comparingInt(CompanyMonthlySettlement::getPeriodIndex))
                .toList();
        int fromIndex = Math.max(0, chronological.size() - 12);
        List<CompanyMonthlySettlement> recent = chronological.subList(fromIndex, chronological.size());
        CompanyMonthlySettlement latest = recent.getLast();

        long minVal = 0L;
        long maxVal = 1L;
        for (CompanyMonthlySettlement s : recent) {
            minVal = Math.min(minVal, Math.min(s.getTotalRevenue(), s.getOperatingProfit()));
            maxVal = Math.max(maxVal, Math.max(s.getTotalRevenue(), s.getOperatingProfit()));
        }
        double span = Math.max(1.0, (double) (maxVal - minVal));
        double width = 260.0;
        double height = 64.0;
        double padX = 6.0;
        double padY = 6.0;
        double usableW = width - padX * 2;
        double usableH = height - padY * 2;

        StringBuilder revPoints = new StringBuilder();
        StringBuilder profitPoints = new StringBuilder();
        int count = recent.size();
        for (int i = 0; i < count; i++) {
            CompanyMonthlySettlement s = recent.get(i);
            double x = count == 1 ? width / 2.0 : padX + (usableW * i) / (count - 1);
            double revY = padY + usableH * (1.0 - (s.getTotalRevenue() - minVal) / span);
            double profY = padY + usableH * (1.0 - (s.getOperatingProfit() - minVal) / span);
            if (i > 0) {
                revPoints.append(' ');
                profitPoints.append(' ');
            }
            revPoints.append(String.format(Locale.ROOT, "%.1f,%.1f", x, revY));
            profitPoints.append(String.format(Locale.ROOT, "%.1f,%.1f", x, profY));
        }
        double zeroLineY = padY + usableH * (1.0 - (0.0 - minVal) / span);

        long revenue = latest.getTotalRevenue();
        long cloud = latest.getCloudCost();
        long payroll = latest.getPayrollCost();
        long devAndMkt = latest.getDevelopmentCost() + latest.getMarketingCost();
        long other = latest.getPlatformCost() + latest.getProjectCost() + latest.getContractCost()
                + latest.getIncidentCost() + latest.getFinancingCost();
        long opProfit = latest.getOperatingProfit();
        long scale = Math.max(1L, Math.max(revenue, Math.max(Math.abs(opProfit),
                Math.max(cloud, Math.max(payroll, Math.max(devAndMkt, other))))));

        List<BreakdownRow> rows = new ArrayList<>();
        rows.add(new BreakdownRow("매출", "+" + moneyText.format(revenue), pct(revenue, scale), "good", "core-product"));
        rows.add(new BreakdownRow("클라우드·인프라", "-" + moneyText.format(cloud), pct(cloud, scale), "cost", "compute"));
        rows.add(new BreakdownRow("인건비", "-" + moneyText.format(payroll), pct(payroll, scale), "cost", "hr"));
        rows.add(new BreakdownRow("개발·마케팅", "-" + moneyText.format(devAndMkt), pct(devAndMkt, scale), "cost", "core-product"));
        if (other > 0) {
            rows.add(new BreakdownRow("기타·이자", "-" + moneyText.format(other), pct(other, scale), "cost", "finance"));
        }
        String profitPrefix = opProfit > 0 ? "+" : "";
        rows.add(new BreakdownRow("영업이익", profitPrefix + moneyText.format(opProfit),
                pct(Math.abs(opProfit), scale), opProfit >= 0 ? "good" : "danger", "finance"));

        String runwayText;
        String runwayTone;
        if (opProfit >= 0) {
            runwayText = "흑자 운영 중";
            runwayTone = "good";
        } else {
            long monthlyBurn = Math.abs(opProfit);
            long months = monthlyBurn > 0 ? Math.max(0L, company.getCorporateCash() / monthlyBurn) : 99L;
            runwayText = months >= 24 ? "현금 여력 24개월+" : "예상 런웨이 약 " + months + "개월";
            runwayTone = months < 6 ? "danger" : (months < 12 ? "warn" : "muted");
        }

        return new CompanyPerformanceAnalyticsView(
                true,
                "최근 " + count + "개월 추이",
                revPoints.toString(),
                profitPoints.toString(),
                zeroLineY,
                moneyText.format(revenue),
                profitPrefix + moneyText.format(opProfit),
                opProfit >= 0 ? "good" : "danger",
                runwayText,
                runwayTone,
                List.copyOf(rows)
        );
    }

    private static int pct(long value, long scale) {
        if (value <= 0 || scale <= 0) {
            return 0;
        }
        return (int) Math.min(100L, Math.max(4L, Math.round(value * 100.0 / scale)));
    }
}
