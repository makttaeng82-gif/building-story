package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockTradeHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 주식 체결 내역 저장소다.
 *
 * <p>보유 수량 계산과 별개로 사용자가 언제 무엇을 매수/매도했는지 보여주기 위해 별도 기록을 저장한다.</p>
 */
public interface StockTradeHistoryRepository extends JpaRepository<StockTradeHistory, Long> {
    java.util.Optional<StockTradeHistory> findFirstByPlayerOrderByIdDesc(Player player);

    List<StockTradeHistory> findTop12ByPlayerOrderByElapsedDaysDescIdDesc(Player player);

    long countByPlayerAndTradeTypeNot(Player player, String tradeType);

    List<StockTradeHistory> findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(Player player, int elapsedDays);

    List<StockTradeHistory> findByPlayerOrderByElapsedDaysDescIdDesc(Player player);

    interface AchievementTradeStats {
        String getKind();
        long getTradeCount();
        long getStockCount();
        Long getBestProfit();
        long getTotalNetAmount();
        long getTotalProfit();
    }

    @Query("""
            select trade.tradeType as kind, count(trade) as tradeCount, count(distinct trade.stockKey) as stockCount,
                   max(trade.realizedProfit) as bestProfit, sum(trade.netAmount) as totalNetAmount,
                   coalesce(sum(trade.realizedProfit), 0) as totalProfit
            from StockTradeHistory trade where trade.player = :player group by trade.tradeType
            """)
    List<AchievementTradeStats> achievementStats(@Param("player") Player player);

    @Query("select coalesce(sum(history.realizedProfit), 0) from StockTradeHistory history where history.player = :player")
    Long sumRealizedProfitByPlayer(@Param("player") Player player);

    @Query("select coalesce(sum(history.fee), 0) from StockTradeHistory history where history.player = :player")
    Long sumFeeByPlayer(@Param("player") Player player);

    @Query("select coalesce(sum(history.netAmount), 0) from StockTradeHistory history where history.player = :player and history.tradeType = '배당'")
    Long sumDividendIncomeByPlayer(@Param("player") Player player);

    interface TitleTradeSummary {
        long getNonDividendCount();
        Long getRealizedProfit();
        Long getDividendIncome();
        Long getTotalFees();
    }

    @Query("""
            select coalesce(sum(case when history.tradeType <> '배당' then 1L else 0L end), 0L) as nonDividendCount,
                   coalesce(sum(history.realizedProfit), 0L) as realizedProfit,
                   coalesce(sum(case when history.tradeType = '배당' then history.netAmount else 0L end), 0L) as dividendIncome,
                   coalesce(sum(history.fee), 0L) as totalFees
            from StockTradeHistory history where history.player = :player
            """)
    TitleTradeSummary titleTradeSummary(@Param("player") Player player);

    interface StockCumulativeStat {
        String getStockKey();
        Long getRealizedProfit();
        Long getDividendIncome();
        Long getFees();
    }

    @Query("""
            select history.stockKey as stockKey,
                   coalesce(sum(history.realizedProfit), 0) as realizedProfit,
                   coalesce(sum(case when history.tradeType = '배당' then history.netAmount else 0 end), 0) as dividendIncome,
                   coalesce(sum(history.fee), 0) as fees
            from StockTradeHistory history where history.player = :player group by history.stockKey
            """)
    List<StockCumulativeStat> cumulativeStatsByStock(@Param("player") Player player);
}
