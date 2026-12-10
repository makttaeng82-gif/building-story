package com.game.buildingstory.service;

import com.game.buildingstory.domain.StockPriceHistory;

import java.util.List;

/** 차트 한 지점에 필요한 가격, 지수, 뉴스, 실적 사건을 묶은 내부 데이터다. */
public record StockChartPoint(
        StockPriceHistory price,
        long marketIndexBasisPoints,
        List<News> news,
        boolean earningsEvent,
        boolean dividendEvent
) {
    public record News(Long id, String title, StockNewsCategory category, String date, String appliedDate, boolean dividendUpdate) {
        public News(Long id, String title, StockNewsCategory category, String date, String appliedDate) {
            this(id, title, category, date, appliedDate, false);
        }
    }
}
