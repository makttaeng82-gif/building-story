package com.game.buildingstory.service;

import java.util.List;

/**
 * 주식 투자 성과 분석 화면에 표시할 누적 지표와 월별 실현 성과.
 *
 * <p>월별 수익률은 해당 월의 매도 원가 합계 대비 실현손익 비율이며, 평가손익·입출금·미정산 공모주는 제외한다.
 * 모든 수치는 전체 거래 이력 기준이다.</p>
 */
public record StockInvestmentPerformanceView(
        long totalRealizedProfit,
        String totalRealizedProfitText,
        String realizedTone,
        long sellCount,
        long winCount,
        String winRateText,
        String winRateDetail,
        long totalFees,
        String totalFeesText,
        long totalDividendIncome,
        String totalDividendIncomeText,
        long totalIncome,
        String totalIncomeText,
        String incomeTone,
        List<MonthlyPerformance> monthly
) {
    public record MonthlyPerformance(
            String label,
            String detail,
            String returnText,
            String realizedProfitText,
            String tone
    ) {
    }

    public static StockInvestmentPerformanceView empty() {
        return new StockInvestmentPerformanceView(
                0L, "0원", "flat",
                0L, 0L, "—", "매도 이력 없음",
                0L, "0원",
                0L, "0원",
                0L, "0원", "flat",
                List.of()
        );
    }
}
