package com.game.buildingstory.web;

import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.SettlementService.MonthlyRentEstimate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class MonthlyAssetFlow {
    private final StockTradeHistoryRepository trades;
    private final OwnedStockRepository positions;
    private final StockPriceHistoryRepository prices;

    public MonthlyAssetFlow(StockTradeHistoryRepository trades, OwnedStockRepository positions,
                            StockPriceHistoryRepository prices) {
        this.trades = trades;
        this.positions = positions;
        this.prices = prices;
    }

    @Transactional(readOnly = true)
    public Summary summarize(Player player, List<MonthlyRecord> records, boolean stocksUnlocked, boolean companyUnlocked) {
        return summarize(player, records, stocksUnlocked, companyUnlocked, null);
    }

    @Transactional(readOnly = true)
    public Summary summarize(Player player, List<MonthlyRecord> records, boolean stocksUnlocked, boolean companyUnlocked,
                             ExpectedFlow expectedFlow) {
        int today = player.getElapsedDays();
        int firstDay = today - player.getDay() + 1;
        long rent = 0;
        long interest = 0;
        long upkeep = 0;
        long companyDividends = 0;
        long buildingBuy = 0;
        long buildingSell = 0;
        long loanPrincipalRepayment = 0;
        long jobSalaryReceived = 0;
        long depositsReceived = 0;
        long depositsReturned = 0;
        for (MonthlyRecord record : records) {
            if (record.getElapsedDays() < firstDay || record.getElapsedDays() > today || record.getAmount() == null) {
                continue;
            }
            long amount = record.getAmount();
            switch (record.getType()) {
                case RENT_INCOME -> {
                    if ("반전세 보증금 수령".equals(record.getTitle())) depositsReceived += amount;
                    else rent += amount;
                }
                case MOVE_OUT -> {
                    if ("퇴거 · 보증금 반환".equals(record.getTitle())) depositsReturned += amount;
                }
                case TENANT_DEPOSIT -> {
                    if (amount > 0) depositsReceived += amount;
                    else depositsReturned += amount;
                }
                case LOAN_PAYMENT -> {
                    if ("대출이자".equals(record.getTitle())) interest += amount;
                    else if ("대출상환".equals(record.getTitle())) loanPrincipalRepayment += amount;
                }
                case PROPERTY_MANAGER, REPAIR_COMPLETE -> upkeep += amount;
                case SECRETARY_SALARY -> {
                    // Corporate payroll records are visible in the personal log but do not debit personal cash.
                    if (record.getMemo() == null || !record.getMemo().endsWith(" · 법인 지급")) upkeep += amount;
                }
                case COMPANY_DIVIDEND -> companyDividends += amount;
                case BUILDING_BUY -> buildingBuy += amount;
                case BUILDING_SELL -> buildingSell += amount;
                case SALARY_INCOME -> jobSalaryReceived += amount;
                default -> {
                }
            }
        }

        List<Section> sections = new ArrayList<>(3);
        sections.add(new Section("property", "부동산", "운영 순유입", rent + interest + upkeep, List.of(
                new Line("이번 달 1일 월세 실수령", rent),
                new Line("납부한 대출이자", interest),
                new Line("급여·관리·수리비", upkeep))));

        StockValuation stockValuation = null;
        if (stocksUnlocked) {
            long dividend = 0;
            long realized = 0;
            for (var trade : trades.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, firstDay)) {
                if (trade.getElapsedDays() > today) continue;
                if ("배당".equals(trade.getTradeType())) dividend += trade.getNetAmount();
                if ("매도".equals(trade.getTradeType())) realized += trade.getRealizedProfit();
            }
            sections.add(new Section("stocks", "주식", "실현 손익과 배당", realized + dividend, List.of(
                    new Line("매도 실현손익 · 수수료 반영", realized),
                    new Line("증권계좌 배당", dividend))));
            stockValuation = stockValuation(player);
        }
        if (companyUnlocked) {
            sections.add(new Section("company", "기업", "개인 수령 배당", companyDividends, List.of(
                    new Line("개인 현금으로 지급된 배당", companyDividends))));
        }
        long total = sections.stream().mapToLong(Section::amount).sum();
        List<Line> capitalLines = List.of(
                new Line("건물 매수 지출", buildingBuy),
                new Line("건물 매각 정산 · 매도비용·담보대출·보증금·위약금 반영", buildingSell),
                new Line("반전세 보증금 수령", depositsReceived),
                new Line("보증금 반환 · 별도 현금 지출", depositsReturned),
                new Line("대출 원금 즉시상환", loanPrincipalRepayment),
                new Line("직장 월급 수령", jobSalaryReceived));
        long capitalNet = buildingBuy + buildingSell + loanPrincipalRepayment + jobSalaryReceived + depositsReceived + depositsReturned;
        return new Summary(player.getYear() + "년 " + player.getMonth() + "월", player.getDay(),
                total, List.copyOf(sections), stockValuation, expectedFlow, rent, capitalNet, capitalLines);
    }

    private StockValuation stockValuation(Player player) {
        var holdings = positions.findByPlayer(player).stream().filter(position -> position.getQuantity() > 0).toList();
        if (holdings.isEmpty()) return null;
        long costBasis = holdings.stream().mapToLong(position -> position.getTotalCostBasis()).sum();
        var closes = prices.latestHeldPrices(player.getId()).stream()
                .collect(Collectors.toMap(StockPriceHistory::getStockKey, StockPriceHistory::getClosePrice));
        if (holdings.stream().anyMatch(position -> !closes.containsKey(position.getStockKey()))) {
            return new StockValuation(costBasis, null);
        }
        long marketValue = holdings.stream()
                .mapToLong(position -> closes.get(position.getStockKey()) * position.getQuantity())
                .sum();
        return new StockValuation(costBasis, marketValue);
    }

    public record Summary(String month, int day, long total, List<Section> sections, StockValuation stockValuation,
                          ExpectedFlow expectedFlow, long receivedRent, long capitalNet, List<Line> capitalLines) { }

    public record StockValuation(long costBasis, Long marketValue) {
        public Long profit() {
            return marketValue == null ? null : marketValue - costBasis;
        }

        public Double returnRate() {
            return marketValue == null || costBasis <= 0 ? null : (marketValue - costBasis) * 100.0 / costBasis;
        }
    }

    public record ExpectedFlow(long netTotal, List<Line> lines, MonthlyRentEstimate rent) { }

    public record Section(String key, String title, String caption, long amount, List<Line> lines) { }

    public record Line(String label, long amount) { }
}
