package com.game.buildingstory.service;

import com.game.buildingstory.domain.StockPriceHistory;

import java.util.List;

/** 차트 한 지점에 필요한 가격, 지수, 뉴스, 그 봉에서 발표된 실적과 배당을 묶은 내부 데이터다. 없으면 null이다. */
public record StockChartPoint(
        StockPriceHistory price,
        long marketIndexBasisPoints,
        List<News> news,
        StockFinancialSnapshot.Quarter earnings,
        StockFinancialSnapshot.Quarter dividend
) {
    public record News(Long id, String title, StockNewsCategory category, String date, String appliedDate, boolean dividendUpdate,
                       int impactBasisPoints) {
        public News(Long id, String title, StockNewsCategory category, String date, String appliedDate) {
            this(id, title, category, date, appliedDate, false, 0);
        }
    }
}
