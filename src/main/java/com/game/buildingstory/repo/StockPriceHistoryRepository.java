package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockPriceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 주식 가격 캔들 이력 저장소다.
 *
 * <p>주식 화면은 목록용 최신 가격과 선택 종목의 전체 가격 이력을 나누어 조회한다.
 * 최신·직전 가격은 역순 조회하고, 차트 이력은 시간순으로 읽어 기간별 5일봉 또는 월봉으로 표시한다.</p>
 */
public interface StockPriceHistoryRepository extends JpaRepository<StockPriceHistory, Long> {
    boolean existsByPlayerAndStockKey(Player player, String stockKey);

    @Query("select distinct history.stockKey from StockPriceHistory history where history.player = :player")
    Set<String> findDistinctStockKeysByPlayer(@Param("player") Player player);

    @Query("select history.stockKey, count(history) from StockPriceHistory history where history.player = :player group by history.stockKey")
    List<Object[]> countByPlayerGroupedByStockKey(@Param("player") Player player);

    long countByPlayer(Player player);

    Optional<StockPriceHistory> findFirstByPlayerOrderByElapsedDaysDescIdDesc(Player player);

    Optional<StockPriceHistory> findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(Player player, String stockKey);

    List<StockPriceHistory> findTop2ByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(Player player, String stockKey);

    List<StockPriceHistory> findTop60ByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(Player player, String stockKey);

    long countByPlayerAndStockKey(Player player, String stockKey);

    Optional<StockPriceHistory> findFirstByPlayerAndStockKeyOrderByElapsedDaysAscIdAsc(Player player, String stockKey);

    List<StockPriceHistory> findByPlayerAndStockKeyOrderByElapsedDaysAscIdAsc(Player player, String stockKey);

    List<StockPriceHistory> findByPlayerOrderByElapsedDaysAscIdAsc(Player player);

    @Query("select max(history.elapsedDays) from StockPriceHistory history where history.player = :player and history.elapsedDays < :latestElapsedDays")
    Optional<Integer> findPreviousElapsedDays(
            @Param("player") Player player,
            @Param("latestElapsedDays") int latestElapsedDays
    );

    List<StockPriceHistory> findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(
            Player player,
            List<Integer> elapsedDays
    );

    List<StockPriceHistory> findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(
            Player player, int elapsedDays);

    List<StockPriceHistory> findByPlayerAndStockKeyInAndElapsedDaysInOrderByElapsedDaysAscIdAsc(
            Player player, List<String> stockKeys, List<Integer> elapsedDays);

    /** 종목 캔들이 (offset + 1)개 이상 존재하는지만 확인한다. 행 내용·순서가 아닌 존재 여부 전용이다. */
    @Query(value = """
            select 1 from stock_price_history
            where player_id = :playerId and stock_key = :stockKey
            offset :offset rows fetch next 1 row only
            """, nativeQuery = true)
    List<Integer> findMarkerAtOffset(@Param("playerId") long playerId,
                                     @Param("stockKey") String stockKey,
                                     @Param("offset") int offset);

    @Query(value = """
            select price.* from stock_price_history price where price.id in (
                select (select candle.id from stock_price_history candle
                        where candle.player_id = holding.player_id and candle.stock_key = holding.stock_key
                        order by candle.player_id, candle.stock_key, candle.elapsed_days desc, candle.id desc
                        fetch first 1 row only)
                from owned_stock holding where holding.player_id = :playerId and holding.quantity > 0
            )
            """, nativeQuery = true)
    List<StockPriceHistory> latestHeldPrices(@Param("playerId") long playerId);
}
