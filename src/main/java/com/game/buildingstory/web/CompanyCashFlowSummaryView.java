package com.game.buildingstory.web;

import java.util.List;

/** 대표실 '자금·손익' 탭에서 월간 손익 구조와 최근 법인 입출금 내역을 한눈에 보여준다. */
public record CompanyCashFlowSummaryView(
        boolean hasSettlement,
        String periodLabel,
        String totalRevenue,
        String totalExpenses,
        String operatingProfit,
        String operatingProfitTone,
        String operatingMarginText,
        String netIncome,
        String netIncomeTone,
        List<CostRow> costRows,
        List<LedgerRow> ledgerRows
) {
    public record CostRow(
            String label,
            String amountText,
            int sharePercent,
            String tone
    ) {}

    public record LedgerRow(
            String dateText,
            String flowLabel,
            String description,
            String amountText,
            boolean inflow
    ) {}
}
