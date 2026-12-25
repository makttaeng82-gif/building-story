package com.game.buildingstory.service;

import java.util.Locale;

/** 기사와 회사별 차이가 근거로 삼는 회사 숫자. 모두 종목 상세의 숫자로 확인할 수 있다. */
enum CompanyMetric {
    SURPRISE("최근 실적", "예상 대비 ", true),
    GROWTH("매출 증감", "전분기 대비 ", true),
    MARGIN("영업이익률", "", false),
    CASH("현금", "분기 매출의 ", false),
    DEBT("부채비율", "", false),
    PAYOUT("배당성향", "", false),
    MAIN_PRODUCT("주력 제품 비중", "매출의 ", false),
    PRODUCT_CYCLE("제품 성장세", "", true),
    SIZE("분기 매출", "", false);

    private final String label;
    private final String prefix;
    private final boolean signed;

    CompanyMetric(String label, String prefix, boolean signed) {
        this.label = label;
        this.prefix = prefix;
        this.signed = signed;
    }

    String label() {
        return label;
    }

    String text(double percent) {
        return prefix + String.format(Locale.ROOT, signed ? "%+.1f%%" : "%.1f%%", percent);
    }

    String shortText(double percent) {
        return String.format(Locale.ROOT, signed ? "%+.1f%%" : "%.1f%%", percent);
    }
}
