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
    @Query("""
            select article from StockNewsArticle article where article.player = :player
            and article.detailOnly is not true
            order by coalesce(article.dividendUpdateElapsedDay, article.publishedElapsedDays) desc, article.id desc
            """)
    List<StockNewsArticle> latestFeed(@Param("player") Player player, org.springframework.data.domain.Pageable page);
    @Query("""
            select article from StockNewsArticle article where article.player = :player
            and article.publishedElapsedDays < :firstDay and article.dividendUpdateElapsedDay >= :firstDay
            """)
    List<StockNewsArticle> earlierArticlesWithDividendUpdate(@Param("player") Player player, @Param("firstDay") int firstDay);
    Optional<StockNewsArticle> findFirstByPlayerAndDividendUpdateElapsedDayIsNotNullOrderByDividendUpdateElapsedDayDescIdDesc(Player player);

    List<StockNewsArticle> findTop12ByPlayerAndStockKeyOrderByPublishedElapsedDaysDescIdDesc(Player player, String stockKey);

    Optional<StockNewsArticle> findByIdAndPlayer(long id, Player player);

    Optional<StockNewsArticle> findFirstByPlayerAndCategoryInAndEventFamilyNotInAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
            Player player, List<com.game.buildingstory.service.StockNewsCategory> categories, List<String> excludedFamilies,
            int publishedElapsedDays);

    boolean existsByPlayerAndEventKey(Player player, String eventKey);
    @Query("""
            select count(article) > 0 from StockNewsArticle article where article.player = :player
            and article.detailOnly is not true
            and (article.publishedElapsedDays = :day or article.dividendUpdateElapsedDay = :day)
            """)
    boolean hasFeedUpdate(@Param("player") Player player, @Param("day") int day);

    Optional<StockNewsArticle> findFirstByPlayerAndEventKeyOrderByIdDesc(Player player, String eventKey);

    boolean existsByPlayerAndStockKeyAndEventFamilyAndPublishedElapsedDaysGreaterThanEqual(
            Player player, String stockKey, String eventFamily, int publishedElapsedDays);

    boolean existsByPlayerAndStockKeyAndPublishedElapsedDaysGreaterThanEqual(
            Player player, String stockKey, int publishedElapsedDays);

    boolean existsByPlayerAndStockKeyAndSpecialEventTrueAndEventFamilyNotAndPublishedElapsedDaysGreaterThanEqual(
            Player player, String stockKey, String excludedFamily, int publishedElapsedDays);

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
              and coalesce(article.dividendUpdateElapsedDay, article.publishedElapsedDays) < :ordinaryCutoff
              and (article.industryCostBasisPoints is null or article.publishedElapsedDays < :costCutoff)
            """)
    void deleteExpired(@Param("player") Player player, @Param("ordinaryCutoff") int ordinaryCutoff,
                       @Param("costCutoff") int costCutoff);

    Optional<StockNewsArticle> findFirstByPlayerAndEventFamilyOrderByIdDesc(Player player, String eventFamily);

}
