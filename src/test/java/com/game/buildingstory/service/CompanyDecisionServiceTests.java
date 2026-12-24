package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.CompanyDecisionRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-decision-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CompanyDecisionServiceTests {
    @Autowired private PlayerRepository players;
    @Autowired private StockService stockService;
    @Autowired private CompanyDecisionService service;
    @Autowired private ListedCompanyFinancialService financials;
    @Autowired private CompanyDecisionRepository decisions;
    @Autowired private ListedCompanyRepository companies;
    @Autowired private StockNewsArticleRepository articles;
    @Autowired private OwnedStockRepository ownedStocks;

    @Test
    void companiesDecideForYearsWithoutBreakingTheirBooks() {
        Player player = marketPlayer("decision-years");
        var sharesBefore = companies.findByPlayer(player).stream()
                .collect(Collectors.toMap(ListedCompany::getStockKey, ListedCompany::getIssuedShares));

        run(player, 6 * 365);

        assertThat(companies.findByPlayer(player)).allSatisfy(company -> {
            assertThat(company.hasBalancedFinancialPosition()).as(company.getStockKey()).isTrue();
            assertThat(company.getCash()).isNotNegative();
            assertThat(company.getDebt()).isNotNegative();
            assertThat(company.getIssuedShares()).isEqualTo(sharesBefore.get(company.getStockKey()));
        });
        var all = decisions.findAll();
        assertThat(all).hasSizeBetween(30, 100);
        assertThat(all.stream().map(decision -> decision.getType()).distinct()).hasSizeGreaterThanOrEqualTo(4);
        for (var stockKey : sharesBefore.keySet()) {
            var days = all.stream().filter(decision -> decision.getStockKey().equals(stockKey))
                    .filter(decision -> decision.getType() != CompanyDecisionType.REBUILD)
                    .map(decision -> decision.getAnnouncedDay()).sorted().toList();
            for (int i = 1; i < days.size(); i++) {
                assertThat(days.get(i) - days.get(i - 1)).isGreaterThanOrEqualTo(365);
            }
        }
        assertThat(all.stream().filter(decision -> decision.isActive()))
                .allMatch(decision -> decision.getDueDay() > player.getElapsedDays());
    }

    @Test
    void heldStockDecisionsReachTheFeedAndEveryDecisionStaysInCompanyDetail() {
        Player player = marketPlayer("decision-feed");
        var held = new OwnedStock(player, "cloudnine");
        held.buy(1, 100_000);
        ownedStocks.save(held);

        run(player, 4 * 365);

        List<StockNewsArticle> written = articles.findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(player, 0)
                .stream().filter(article -> CompanyDecisionService.NEWS_FAMILY.equals(article.getEventFamily())).toList();
        var feed = articles.latestFeed(player, org.springframework.data.domain.PageRequest.of(0, 1_000));
        assertThat(feed).containsAll(written.stream().filter(article -> article.getStockKey().equals("cloudnine")
                && article.getEventKey().startsWith("decision:")).toList());
        assertThat(written).anyMatch(article -> !feed.contains(article));
        var recorded = decisions.findAll().getFirst();
        var view = service.view(player, companies.findByPlayerAndStockKey(player, recorded.getStockKey()).orElseThrow());
        assertThat(view.current() != null || !view.past().isEmpty()).isTrue();
    }

    @Test
    void rebuildingCompanyStopsDividendsAndPaysDownDebt() {
        Player player = marketPlayer("decision-rebuild");
        ListedCompany company = companies.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
        company.applyDebtFinancing(company.getNetAssets() * 3 / 2);
        company.invest(company.getCash() * 9 / 10, 0);
        int before = company.debtPercent();
        assertThat(before).isGreaterThan(130);

        run(player, 120);
        assertThat(company.isRebuilding()).isTrue();
        assertThat(company.appliedDividendPayoutBasisPoints()).isZero();

        run(player, 3 * 365);
        assertThat(company.isRebuilding()).isFalse();
        assertThat(company.debtPercent()).isLessThan(before);
        assertThat(company.hasBalancedFinancialPosition()).isTrue();
    }

    @Test
    void failedRebuildIsNotRestartedWithinAYear() {
        Player player = marketPlayer("decision-rebuild-limit");
        ListedCompany company = companies.findByPlayerAndStockKey(player, "bytecore").orElseThrow();
        company.applyDebtFinancing(company.getNetAssets() * 20);
        company.invest(company.getCash() * 9 / 10, 0);

        run(player, 5 * 365);

        var rebuilds = decisions.findTop4ByPlayerAndStockKeyOrderByAnnouncedDayDescIdDesc(player, "bytecore").reversed().stream()
                .filter(decision -> decision.getType() == CompanyDecisionType.REBUILD).toList();
        assertThat(rebuilds.getFirst().getResult()).isEqualTo("목표 미달");
        assertThat(rebuilds).hasSizeGreaterThan(1);
        assertThat(rebuilds.get(1).getAnnouncedDay() - rebuilds.getFirst().getFinishedDay()).isGreaterThanOrEqualTo(365);
    }

    private Player marketPlayer(String name) {
        Player player = players.save(new Player(name, "hash"));
        player.unlockStockContent();
        stockService.ensureMarketInitialized(player);
        return player;
    }

    private void run(Player player, int days) {
        int last = player.getElapsedDays();
        for (int day = 1; day <= days; day++) {
            player.advanceDay();
            if (player.getElapsedDays() - last < 5) {
                continue;
            }
            financials.settlePreviousQuarterIfDue(player);
            service.publishDueNews(player, last);
            last = player.getElapsedDays();
        }
    }
}
