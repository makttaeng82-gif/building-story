package com.game.buildingstory.service;

import com.game.buildingstory.domain.AssetMonthRecord;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.AssetMonthRecordRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

/** 매월 1일 정산 직후의 자산을 남기고, 끝난 한 해의 기록을 결산에 넘긴다. */
@Service
public class AssetYearService {
    private final AssetMonthRecordRepository months;
    private final MonthlyRecordRepository records;
    private final StockTradeHistoryRepository trades;
    private final OwnedStockRepository stocks;
    private final OwnedBuildingRepository buildings;

    public AssetYearService(AssetMonthRecordRepository months, MonthlyRecordRepository records,
                            StockTradeHistoryRepository trades, OwnedStockRepository stocks,
                            OwnedBuildingRepository buildings) {
        this.months = months;
        this.records = records;
        this.trades = trades;
        this.stocks = stocks;
        this.buildings = buildings;
    }

    /** 1일 정산이 끝나고 순자산을 잰 직후에 한 번 부른다. 같은 달에 다시 부르면 아무것도 하지 않는다. */
    @Transactional
    public void recordMonth(Player player, NetWorthService.Snapshot snapshot) {
        int period = GameCalendar.monthIndex(player.getElapsedDays());
        AssetMonthRecord before = months.findFirstByPlayerOrderByPeriodIndexDesc(player).orElse(null);
        if (before != null && before.getPeriodIndex() >= period) {
            return;
        }
        int from = before == null ? player.getElapsedDays() : before.getElapsedDays();
        List<MonthlyRecord> recent = records
                .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, from);
        List<StockTradeHistory> recentTrades = trades
                .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, from);
        long stockCost = stocks.findByPlayer(player).stream()
                .filter(stock -> stock.getQuantity() > 0)
                .mapToLong(stock -> stock.getTotalCostBasis()).sum();
        AssetMonthRecord now = new AssetMonthRecord(player, period, snapshot.total(),
                snapshot.buildingAssets() - snapshot.debt() - snapshot.depositLiability(),
                snapshot.stockAssets() - stockCost,
                recent.stream().mapToLong(MonthlyRecord::getId).max().orElse(before == null ? 0L : before.getLastRecordId()),
                recentTrades.stream().mapToLong(StockTradeHistory::getId).max().orElse(before == null ? 0L : before.getLastTradeId()));
        // 한 달을 건너뛴 기록은 원인이 섞이므로 비교하지 않는다.
        if (before != null && before.getPeriodIndex() == period - 1) {
            List<MonthlyRecord> fresh = recent.stream()
                    .filter(record -> record.getId() > before.getLastRecordId()).toList();
            List<StockTradeHistory> freshTrades = recentTrades.stream()
                    .filter(trade -> trade.getId() > before.getLastTradeId()).toList();
            now.explain(before, causes(before, now, fresh, freshTrades), AssetMoments.pick(fresh));
        }
        months.save(now);
        PhoneRecords.assets(player, now, before);
    }

    private AssetMonthRecord.Causes causes(AssetMonthRecord before, AssetMonthRecord now,
                                           List<MonthlyRecord> records, List<StockTradeHistory> trades) {
        Map<AssetRecordKind, Long> sums = sumByKind(records);
        long moved = sum(sums, AssetRecordKind.BUILDING_TRADE)
                + sum(sums, AssetRecordKind.DEPOSIT) + sum(sums, AssetRecordKind.LOAN_PRINCIPAL);
        long companyMoves = 0L;
        long companyIn = 0L;
        for (MonthlyRecord record : records) {
            if (AssetRecordKind.of(record) != AssetRecordKind.COMPANY_MOVE) continue;
            if (record.getAmount() > 0) companyIn += record.getAmount();
            else companyMoves += record.getAmount();
        }
        return new AssetMonthRecord.Causes(
                sum(sums, AssetRecordKind.RENT),
                now.getBuildingEquity() - before.getBuildingEquity() + moved,
                now.getStockUnrealized() - before.getStockUnrealized() + tradeProfit(trades),
                sum(sums, AssetRecordKind.COMPANY_DIVIDEND),
                sum(sums, AssetRecordKind.JOB) + sum(sums, AssetRecordKind.SUPPORT),
                sum(sums, AssetRecordKind.PAY) + sum(sums, AssetRecordKind.REPAIR),
                sum(sums, AssetRecordKind.REMODEL),
                sum(sums, AssetRecordKind.BUILDING_COST),
                sum(sums, AssetRecordKind.INTEREST),
                sum(sums, AssetRecordKind.LIVING),
                companyMoves,
                companyIn);
    }

    static Map<AssetRecordKind, Long> sumByKind(List<MonthlyRecord> records) {
        Map<AssetRecordKind, Long> sums = new EnumMap<>(AssetRecordKind.class);
        for (MonthlyRecord record : records) {
            AssetRecordKind kind = AssetRecordKind.of(record);
            if (kind != AssetRecordKind.IGNORED) sums.merge(kind, record.getAmount(), Long::sum);
        }
        return sums;
    }

    static long sum(Map<AssetRecordKind, Long> sums, AssetRecordKind kind) {
        return sums.getOrDefault(kind, 0L);
    }

    /** 판 이익과 받은 배당. */
    static long tradeProfit(List<StockTradeHistory> trades) {
        return trades.stream().mapToLong(trade -> switch (trade.getTradeType()) {
            case "매도" -> trade.getRealizedProfit();
            case "배당" -> trade.getNetAmount();
            default -> 0L;
        }).sum();
    }

    /** 가장 최근 1일 기록. 비교할 앞 달이 없으면 null이다. */
    @Transactional(readOnly = true)
    public AssetMonthRecord lastMonth(Player player) {
        return months.findFirstByPlayerOrderByPeriodIndexDesc(player).filter(AssetMonthRecord::isCompared).orElse(null);
    }

    /** 1월 1일 정산 기록까지 남긴 뒤에 부른다. */
    @Transactional(readOnly = true)
    public AssetYearSummary completedYear(Player player, int year) {
        // N년 결산은 N년 1월 1일 정산 직후부터 다음 해 1월 1일 정산 직후까지다.
        int last = year * 12;
        List<AssetMonthRecord> rows = months
                .findByPlayerAndPeriodIndexBetweenOrderByPeriodIndex(player, last - 11, last).stream()
                .filter(AssetMonthRecord::isCompared).toList();
        if (rows.isEmpty()) {
            return new AssetYearSummary(year, 0, 0, 0L, 0L, 0L, 0L, 0L, null, List.of());
        }
        AssetYearSummary.TopBuilding top = buildings.findByPlayerOrderById(player).stream()
                .filter(building -> building.yearRent(year) > 0)
                .max(Comparator.comparingLong(building -> building.yearRent(year)))
                .map(building -> new AssetYearSummary.TopBuilding(building.getName(), imagePath(building), building.yearRent(year)))
                .orElse(null);
        return new AssetYearSummary(year, rows.size(), rows.getFirst().getPeriodIndex() - (year - 1) * 12,
                total(rows, AssetMonthRecord::getRent), total(rows, AssetMonthRecord::getStockProfit),
                total(rows, AssetMonthRecord::getBuildingValue), total(rows, AssetMonthRecord::getUpkeep),
                total(rows, AssetMonthRecord::getInterest), top,
                AssetMoments.ofYear(rows.stream().map(AssetMonthRecord::getMoment)));
    }

    private String imagePath(OwnedBuilding building) {
        return BuildingCatalog.imagePath(building.getCity(), building.getBuildingSlot() == null ? 1 : building.getBuildingSlot());
    }

    private long total(List<AssetMonthRecord> rows, ToLongFunction<AssetMonthRecord> value) {
        return rows.stream().mapToLong(value).sum();
    }
}
