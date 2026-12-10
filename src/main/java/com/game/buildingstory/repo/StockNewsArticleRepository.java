package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StockNewsArticleRepository extends JpaRepository<StockNewsArticle, Long> {
    List<StockNewsArticle> findTop20ByPlayerOrderByPublishedElapsedDaysDescIdDesc(Player player);

    List<StockNewsArticle> findTop12ByPlayerAndStockKeyOrderByPublishedElapsedDaysDescIdDesc(Player player, String stockKey);

    Optional<StockNewsArticle> findByIdAndPlayer(long id, Player player);

    boolean existsByPlayerAndEventKey(Player player, String eventKey);

    boolean existsByPlayerAndStockKeyAndPublishedElapsedDaysGreaterThanEqual(
            Player player, String stockKey, int publishedElapsedDays);

    boolean existsByPlayerAndStockKeyAndSpecialEventTrueAndPublishedElapsedDaysGreaterThanEqual(
            Player player, String stockKey, int publishedElapsedDays);

    List<StockNewsArticle> findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
            Player player,
            int elapsedDays
    );

    List<StockNewsArticle> findByPlayerAndRemainingPriceRefreshesGreaterThan(Player player, int remainingPriceRefreshes);

    List<StockNewsArticle> findByPlayerAndIndustryCostPeriodAndIndustryCostBasisPointsIsNotNullOrderByIdDesc(
            Player player, int industryCostPeriod);

    List<StockNewsArticle> findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(
            Player player,
            int elapsedDays
    );

    @Modifying
    @Query("""
            delete from StockNewsArticle article where article.player = :player
              and article.publishedElapsedDays < :ordinaryCutoff
              and (article.industryCostBasisPoints is null or article.publishedElapsedDays < :costCutoff)
            """)
    void deleteExpired(@Param("player") Player player, @Param("ordinaryCutoff") int ordinaryCutoff,
                       @Param("costCutoff") int costCutoff);

}
