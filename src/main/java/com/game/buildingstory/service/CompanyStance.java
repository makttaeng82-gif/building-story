package com.game.buildingstory.service;

import java.util.Map;

/** 회사가 주가를 올리려고 할 때 무엇부터 하는지를 정하는 경영 성향. */
public enum CompanyStance {
    GROWTH("성장 우선", "빚을 내서라도 투자한다", 85, 110),
    PROFIT("이익 우선", "비용을 줄여 이익률을 지킨다", 50, 90),
    SHAREHOLDER("주주환원 우선", "배당부터 늘린다", 50, 90),
    STABLE("안정 우선", "빚부터 갚는다", 25, 60);

    private static final Map<String, CompanyStance> BY_STOCK = Map.ofEntries(
            Map.entry("bytecore", SHAREHOLDER), Map.entry("neonsoft", PROFIT), Map.entry("cloudnine", GROWTH),
            Map.entry("freshmill", STABLE), Map.entry("goldenfood", SHAREHOLDER), Map.entry("dailybrew", GROWTH),
            Map.entry("marketway", PROFIT), Map.entry("quickbox", GROWTH), Map.entry("hubstore", PROFIT),
            Map.entry("ironworks", STABLE), Map.entry("motorline", PROFIT), Map.entry("nextchem", GROWTH),
            Map.entry("signalnet", SHAREHOLDER), Map.entry("bluewave", PROFIT), Map.entry("linktel", GROWTH),
            Map.entry("corevision", STABLE), Map.entry("greentable", SHAREHOLDER), Map.entry("logibridge", GROWTH),
            Map.entry("hanbitrobotics", GROWTH), Map.entry("orbitalnet", GROWTH), Map.entry("dataforge", STABLE),
            Map.entry("wellnessfood", PROFIT), Map.entry("metrocommerce", SHAREHOLDER), Map.entry("solidcell", GROWTH),
            Map.entry("skylink", STABLE), Map.entry("cubelogic", GROWTH), Map.entry("tastelab", STABLE),
            Map.entry("pickandgo", GROWTH), Map.entry("ecometal", SHAREHOLDER), Map.entry("nexusmobile", PROFIT),
            Map.entry("auroralabs", PROFIT));

    private final String label;
    private final String habit;
    private final int borrowingPercent;
    private final int maxDebtPercent;

    CompanyStance(String label, String habit, int borrowingPercent, int maxDebtPercent) {
        this.label = label;
        this.habit = habit;
        this.borrowingPercent = borrowingPercent;
        this.maxDebtPercent = maxDebtPercent;
    }

    static CompanyStance of(String stockKey) {
        CompanyStance stance = BY_STOCK.get(stockKey);
        if (stance == null) {
            throw new IllegalArgumentException("경영 성향이 없는 종목입니다: " + stockKey);
        }
        return stance;
    }

    String text() {
        return label + " · " + habit;
    }

    int borrowingPercent() {
        return borrowingPercent;
    }

    /** 새 투자를 한 뒤에도 넘지 않으려는 부채비율. */
    int maxDebtPercent() {
        return maxDebtPercent;
    }
}
