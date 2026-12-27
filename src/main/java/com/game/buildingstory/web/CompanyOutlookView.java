package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyOrganizationSystem;

import java.util.List;

/** 기업 업무를 시작하기 전에 얼마를 쓰고, 얼마를 얻고, 얼마나 걸리는지 세 칸과 한 줄로 보여 준다. */
public record CompanyOutlookView(List<Cell> cells, String line) {
    private static final long EOK = 100_000_000L;

    /** tone은 색을 고르는 이름이다. */
    public record Cell(String label, String value, String tone) {
    }

    /** 돈을 버는 업무. 큰 금액은 한눈에 들어오도록 억 단위로 맞추고, 남는 돈도 보이는 두 금액의 차이로 낸다. */
    static CompanyOutlookView earning(MoneyText moneyText, long cost, long income, String line) {
        long unit = unit(Math.max(cost, Math.abs(income)));
        long shownCost = Math.round(cost / (double) unit) * unit;
        long shownIncome = Math.round(income / (double) unit) * unit;
        long net = shownIncome - shownCost;
        return new CompanyOutlookView(List.of(
                new Cell("쓰는 돈", signed(moneyText, -shownCost), "out"),
                new Cell("버는 돈", signed(moneyText, shownIncome), ""),
                new Cell("남는 돈 (세금 전)", signed(moneyText, net), net < 0 ? "loss" : "net")), line);
    }

    /** 돈 대신 다른 것을 얻는 업무. */
    static CompanyOutlookView building(MoneyText moneyText, long cost, String period, String gainLabel, String gain, String line) {
        return new CompanyOutlookView(List.of(
                new Cell("쓰는 돈", signed(moneyText, -cost), "out"),
                new Cell("걸리는 기간", period, ""),
                new Cell(gainLabel, gain, "net")), line);
    }

    public static CompanyOutlookView organizationUpgrade(MoneyText moneyText, CompanyOrganizationSystem current, CompanyOrganizationSystem next) {
        long upfront = next.getConstructionCost() * 30 / 100;
        return building(moneyText, next.getConstructionCost(), "최소 " + next.getConstructionMonths() + "개월",
                "관리 한도", String.format("%,d명 → %,d명", current.getEmployeeLimit(), next.getEmployeeLimit()),
                "시작할 때 " + moneyText.format(upfront) + ", 나머지는 매월 약 "
                        + moneyText.format((next.getConstructionCost() - upfront) / next.getConstructionMonths())
                        + " · 처리능력 +" + percent(current) + "% → +" + percent(next) + "%");
    }

    private static long percent(CompanyOrganizationSystem system) {
        return Math.round((system.getCapacityMultiplier() - 1) * 100);
    }

    /** 확인창에 세 칸과 내는 때를 두 줄로 다시 보여 준다. */
    public String summary() {
        return String.join(" · ", cells.stream().map(cell -> cell.label() + " " + cell.value()).toList()) + "\n" + line;
    }

    /** 10억이 넘으면 억 아래를 줄인다. */
    static String brief(MoneyText moneyText, long amount) {
        long unit = unit(Math.abs(amount));
        return signed(moneyText, Math.round(amount / (double) unit) * unit);
    }

    private static long unit(long amount) {
        return amount >= 10 * EOK ? EOK : 1;
    }

    private static String signed(MoneyText moneyText, long amount) {
        return (amount > 0 ? "+" : "") + moneyText.format(amount);
    }
}
