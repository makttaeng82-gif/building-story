package com.game.buildingstory.service;

import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-decision-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class NewsDifferenceTests {
    @Autowired private PlayerRepository players;
    @Autowired private StockService stockService;
    @Autowired private ListedCompanyFinancialService financials;
    @Autowired private EarningsDigestService digest;
    @Autowired private CompanyEventChainService chains;
    @Autowired private StockNewsFeedService feed;
    @Autowired private ListedCompanyRepository companies;
    @Autowired private OwnedStockRepository ownedStocks;
    @Autowired private StockNewsArticleRepository articles;

    @Test
    void marketEventsWithDifferencesExistInTheCatalog() {
        var keys = new StockMarketNewsCatalog().all().stream().map(StockMarketNewsDefinition::key).toList();
        assertThat(keys).contains("market-rate-cut", "market-rate-hike", "market-credit-spread", "market-credit-easing",
                "market-currency-spike", "market-tariff-shock", "market-trade-deal");
        assertThat(keys.stream().map(NewsDifferencePolicy::priceBasis).distinct().toList())
                .contains(NewsDifferencePolicy.PriceBasis.MARKET_CAP, NewsDifferencePolicy.PriceBasis.PAYOUT);
    }

    @Test
    void confirmedRateNewsChangesEveryCompanyInterestWithinLimits() {
        Player player = marketPlayer("difference-rate");

        assertThat(financials.interestChangeText(player, "market-rate-hike")).contains("1.00% → 1.25%");
        assertThat(companies.findByPlayer(player)).allMatch(company -> company.getInterestBasisPoints() == 100);

        financials.applyMarketNews(player, "market-rate-hike");
        assertThat(companies.findByPlayer(player)).allMatch(company -> company.getInterestBasisPoints() == 125);

        for (int i = 0; i < 5; i++) {
            financials.applyMarketNews(player, "market-rate-hike");
        }
        assertThat(companies.findByPlayer(player)).allMatch(company -> company.getInterestBasisPoints() == 150);
        assertThat(financials.interestChangeText(player, "market-rate-hike")).contains("1.50% 유지");
        assertThat(financials.applyMarketNews(player, "market-currency-spike")).isEmpty();
    }

    @Test
    void quarterlyResultsBecomeOneArticleWithHeldStocks() {
        Player player = marketPlayer("difference-digest");
        var held = new OwnedStock(player, "cloudnine");
        held.buy(1, 100_000);
        ownedStocks.save(held);
        while (financials.settlePreviousQuarterIfDue(player) == 0) {
            player.advanceDay();
        }

        digest.publish(player);

        var written = articles.findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(player, 0)
                .stream().filter(article -> EarningsDigestService.FAMILY.equals(article.getEventFamily())).toList();
        assertThat(written).hasSize(1);
        assertThat(StockNewsArticleView.Fact.parse(written.getFirst().getSummaryFacts()))
                .anySatisfy(fact -> {
                    assertThat(fact.label()).isEqualTo("내 보유 종목");
                    assertThat(fact.value()).startsWith("클라우드나인 ");
                });
        assertThat(written.getFirst().getTitle()).contains("분기 실적 한눈에 · 예상 웃돈 곳 ");
        assertThat(StockNewsArticleView.Fact.parse(written.getFirst().getSummaryFacts()))
                .anyMatch(fact -> fact.label().equals("예상 웃돈 곳") || fact.label().equals("예상 밑돈 곳"));
        assertThat(feed.latestDigest(player).orElseThrow().id()).isEqualTo(written.getFirst().getId());
    }

    @Test
    void chainEndsAsDecidedWhenTheFirstArticleWasWritten() {
        Player player = marketPlayer("difference-chain");
        for (String stockKey : new StockCatalog().initial().stream().map(StockSpec::key).limit(6).toList()) {
            var chain = chains.start(player, stockKey, CompanyEventChainCatalog.ChainType.CONTRACT);
            boolean planned = articles.findFirstByPlayerAndEventKeyOrderByIdDesc(player, stockKey + "-chain-contract-1")
                    .orElseThrow().getPlannedToHappen();
            chain.scheduleNextStage(player.getElapsedDays());
            chains.advanceDue(player);
            assertThat(articles.existsByPlayerAndEventKey(player, stockKey + "-chain-contract-2")).isEqualTo(planned);
            assertThat(articles.existsByPlayerAndEventKey(player, stockKey + "-chain-contract-2-cancelled")).isEqualTo(!planned);
        }
    }

    /** 앞 기사와 결론이 어긋나거나, 조사 결과가 없는데 끝난 것처럼 보이면 안 된다. */
    @Test
    void closingMatchesWhatHappened() {
        var definitions = new StockCompanyNewsCatalog(new StockCatalog()).publishable();
        for (String family : List.of("신사업", "규제품질", "정치규제")) {
            var definition = definitions.stream().filter(CompanyNewsEvidence::covers)
                    .filter(candidate -> candidate.family().equals(family)).findFirst().orElseThrow();
            var titles = Stream.of(true, false)
                    .map(happened -> CompanyNewsEvidence.closing(definition, happened).orElseThrow()).distinct().toList();
            assertThat(titles).as(family).hasSize(2);
        }
        var order = definitions.stream().filter(CompanyNewsEvidence::covers)
                .filter(candidate -> candidate.family().equals("수주")).findFirst().orElseThrow();
        assertThat(CompanyNewsEvidence.closing(order, true)).isEmpty();
    }

    @Test
    void everyChainAndSpecialEventCanBeWritten() {
        var spec = new StockCatalog().find("bytecore").orElseThrow();
        for (var type : CompanyEventChainCatalog.ChainType.values()) {
            assertThat(new CompanyEventChainCatalog().definition(spec, type, 1, true).variants()).hasSize(3);
        }
        for (var type : CompanySpecialEventCatalog.SpecialType.values()) {
            assertThat(new CompanySpecialEventCatalog().definition(spec, type, new java.util.Random()).variants()).hasSize(3);
        }
    }

    private Player marketPlayer(String name) {
        Player player = players.save(new Player(name, "hash"));
        player.unlockStockContent();
        stockService.ensureMarketInitialized(player);
        return player;
    }
}
