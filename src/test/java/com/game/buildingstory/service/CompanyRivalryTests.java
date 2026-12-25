package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-rivalry-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CompanyRivalryTests {
    @Autowired private PlayerRepository players;
    @Autowired private StockService stockService;
    @Autowired private CompanyRivalryService service;
    @Autowired private CompanySpecialEventService specialEvents;
    @Autowired private CompanyEventChainService chains;
    @Autowired private StockNewsFeedService feed;
    @Autowired private StockUniverseService universe;
    @Autowired private StockNewsArticleRepository articles;
    @Autowired private StockPriceHistoryRepository prices;

    @Test
    void disasterReachesTheClosestRivalOnTheSameDayAndGoesEitherWay() {
        var directions = new HashSet<StockNewsDirection>();
        for (int i = 0; i < 60 && directions.size() < 2; i++) {
            Player player = marketPlayer("rival-" + i);
            assertThat(specialEvents.trigger(player, "bytecore", CompanySpecialEventCatalog.SpecialType.DISASTER)).isTrue();

            service.publishDueNews(player);

            StockNewsArticle reaction = reactions(player).getFirst();
            assertThat(reaction.getStockKey()).isEqualTo("neonsoft");
            assertThat(reaction.getTitle()).contains("네온소프트").contains("바이트코어");
            assertThat(Math.abs(reaction.getPriceImpactBasisPoints())).isGreaterThanOrEqualTo(400);
            assertThat(reaction.appliedCompanyEffect().revenueImpactBasisPoints()).isNotZero();
            assertThat(reactions(player)).hasSize(1);
            directions.add(reaction.getDirection());
        }
        assertThat(directions).containsExactlyInAnyOrder(StockNewsDirection.POSITIVE, StockNewsDirection.NEGATIVE);
    }

    @Test
    void aCompanyWithItsOwnBigNewsOrAnEarlierReactionTodayDoesNotReactAgain() {
        Player pair = marketPlayer("rival-pair");
        specialEvents.trigger(pair, "bytecore", CompanySpecialEventCatalog.SpecialType.DISASTER);
        specialEvents.trigger(pair, "neonsoft", CompanySpecialEventCatalog.SpecialType.DISASTER);
        service.publishDueNews(pair);
        assertThat(reactions(pair)).extracting(StockNewsArticle::getStockKey).doesNotContain("bytecore", "neonsoft");

        Player shared = marketPlayer("rival-shared");
        List<StockSpec> sameRival = universe.stocks(shared).stream()
                .filter(stock -> universeRival(shared, stock.key()).equals("neonsoft")).toList();
        assertThat(sameRival).hasSizeGreaterThan(1);
        sameRival.forEach(stock -> specialEvents.trigger(shared, stock.key(), CompanySpecialEventCatalog.SpecialType.DISASTER));
        service.publishDueNews(shared);
        assertThat(reactions(shared)).extracting(StockNewsArticle::getStockKey).containsOnlyOnce("neonsoft");
    }

    @Test
    void bothArticlesLinkToEachOther() {
        Player player = marketPlayer("rival-links");
        specialEvents.trigger(player, "neonsoft", CompanySpecialEventCatalog.SpecialType.PRODUCT_BOOM);
        service.publishDueNews(player);

        assertThat(feed.latestArticles(player)).filteredOn(article -> !article.facts().isEmpty())
                .extracting(article -> article.facts().getFirst().links().getFirst().stockKey())
                .contains(universeRival(player, "neonsoft"), "neonsoft");
    }

    @Test
    void onlyAConfirmedContractReachesTheRival() {
        Player player = marketPlayer("rival-contract");
        chains.start(player, "bytecore", CompanyEventChainCatalog.ChainType.CONTRACT);
        service.publishDueNews(player);
        assertThat(reactions(player)).isEmpty();
    }

    @Test
    void playerCompanyHasNoRivalAndIsNeverPicked() {
        Player player = marketPlayer("rival-mine");
        assertThat(service.rival(player, CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY)).isEmpty();
        assertThat(universe.stocks(player)).allSatisfy(stock ->
                assertThat(service.rival(player, stock.key()).orElseThrow().industry()).isEqualTo(stock.industry()));
    }

    @Test
    void biggestMoverNamesTheReasonOrSaysThereWasNoDisclosure() {
        Player player = marketPlayer("mover");
        for (int i = 0; i < 5; i++) player.advanceDay();
        var stocks = universe.stocks(player);

        prices.save(candle(player, "bytecore", 110, 0, 0, 0));
        assertThat(mover(player, stocks)).extracting(StockMoverView::stockKey, StockMoverView::changeText,
                StockMoverView::direction, StockMoverView::reason).containsExactly("bytecore", "+10.00%", "up", "공시 없음");

        prices.save(candle(player, "neonsoft", 85, -900, 0, 0));
        assertThat(mover(player, stocks).reason()).isEqualTo("시장 전체 흐름");

        prices.save(candle(player, "cloudnine", 80, 0, 0, -1_200));
        assertThat(mover(player, stocks).reason()).isEqualTo("실적 발표");

        StockNewsArticle news = articles.save(new StockNewsArticle(player, "mover-news", "시험", "제조", "ironworks", "아이언웍스",
                StockNewsDirection.NEGATIVE, "회사 공시", "속보 · 아이언웍스, 대형 설비 사고", "", "", -1_400, 1));
        news.consumePriceRefresh(player.getElapsedDays());
        prices.save(candle(player, "ironworks", 75, 0, -1_400, 0));
        assertThat(mover(player, stocks).reason()).isEqualTo("대형 설비 사고");
    }

    @Test
    void biggestMoverStillNamesNewsThatExplainsOnlyPartOfTheMove() {
        Player player = marketPlayer("mover-part");
        for (int i = 0; i < 5; i++) player.advanceDay();
        var stocks = universe.stocks(player);
        StockNewsArticle news = articles.save(new StockNewsArticle(player, "mover-part-news", "시험", "제조", "ironworks", "아이언웍스",
                StockNewsDirection.POSITIVE, "회사 공시", "아이언웍스, 신형 설비 가동", "", "", 200, 1));
        news.consumePriceRefresh(player.getElapsedDays());

        prices.save(candle(player, "ironworks", 110, 0, 200, 0));
        assertThat(mover(player, stocks).reason()).isEqualTo("신형 설비 가동 외 여러 영향");

        prices.save(candle(player, "neonsoft", 85, 0, 0, -200));
        assertThat(mover(player, stocks).reason()).isEqualTo("실적 발표 외 여러 영향");

        prices.save(candle(player, "cloudnine", 80, 0, 300, 0));
        assertThat(mover(player, stocks).reason()).isEqualTo("좋은 소식에도 매도 우세");

        prices.save(candle(player, "bytecore", 125, 0, -300, 0));
        assertThat(mover(player, stocks).reason()).isEqualTo("나쁜 소식에도 매수 우세");
    }

    private StockMoverView mover(Player player, List<StockSpec> stocks) {
        return feed.biggestMover(player, stocks, player.getElapsedDays());
    }

    private StockPriceHistory candle(Player player, String key, long close, int market, int company, int earnings) {
        return new StockPriceHistory(player, key, 100, Math.max(100, close), Math.min(100, close), close, 1,
                market, 0, company, earnings, 0, 0, 0, 0, 0);
    }

    private String universeRival(Player player, String key) {
        return service.rival(player, key).orElseThrow().key();
    }

    private List<StockNewsArticle> reactions(Player player) {
        return articles.findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(player, 0).stream()
                .filter(article -> CompanyRivalryService.NEWS_FAMILY.equals(article.getEventFamily())).toList();
    }

    private Player marketPlayer(String name) {
        Player player = new Player(name, "hash");
        player.unlockStockContent();
        players.save(player);
        stockService.ensureMarketInitialized(player);
        return player;
    }
}
