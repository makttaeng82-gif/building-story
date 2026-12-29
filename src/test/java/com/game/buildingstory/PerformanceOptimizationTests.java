package com.game.buildingstory;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.CityMarketIndexService;
import com.game.buildingstory.service.CompanyReadCache;
import com.game.buildingstory.service.TitleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class PerformanceOptimizationTests {

    @Autowired
    private PlayerRepository playerRepository;
    @Autowired
    private OwnedBuildingRepository ownedBuildingRepository;
    @Autowired
    private StockTradeHistoryRepository stockTradeHistoryRepository;
    @Autowired
    private TitleService titleService;
    @Autowired
    private CityMarketIndexService cityMarketIndexService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @Transactional
    void titleTradeSummaryAndQuickTitleMatchFullSync() {
        Player player = playerRepository.save(new Player("perf-opt-title-" + System.nanoTime(), "hash"));

        stockTradeHistoryRepository.save(new StockTradeHistory(
                player, "stock-a", "종목A", "매수", 10, 100_000, 1_000_000, 1_000, 1_001_000, 1_001_000, 0));
        stockTradeHistoryRepository.save(new StockTradeHistory(
                player, "stock-a", "종목A", "매도", 10, 150_000, 1_500_000, 1_500, 1_498_500, 1_001_000, 497_500));
        stockTradeHistoryRepository.save(new StockTradeHistory(
                player, "stock-a", "종목A", "배당", 10, 5_000, 50_000, 0, 50_000, 0, 0));

        var summary = stockTradeHistoryRepository.titleTradeSummary(player);
        assertThat(summary.getNonDividendCount())
                .isEqualTo(stockTradeHistoryRepository.countByPlayerAndTradeTypeNot(player, "배당"));
        assertThat(summary.getRealizedProfit())
                .isEqualTo(stockTradeHistoryRepository.sumRealizedProfitByPlayer(player));
        assertThat(summary.getDividendIncome())
                .isEqualTo(stockTradeHistoryRepository.sumDividendIncomeByPlayer(player));
        assertThat(summary.getTotalFees())
                .isEqualTo(stockTradeHistoryRepository.sumFeeByPlayer(player));

        List<OwnedBuilding> buildings = ownedBuildingRepository.findByPlayerOrderById(player);
        var cityIndexes = cityMarketIndexService.indexPointsByCity(player);
        try (var ignored = CompanyReadCache.openScope(player.getId(), null)) {
            for (OwnedBuilding building : buildings) {
                assertThat(cityMarketIndexService.marketValue(building, cityIndexes))
                        .isEqualTo(cityMarketIndexService.marketValue(player, building));
            }
        }
        long distinctCities = buildings.stream().map(OwnedBuilding::getCity).distinct().count();
        assertThat(ownedBuildingRepository.countDistinctCityByPlayer(player)).isEqualTo(distinctCities);

        var full = titleService.sync(player);
        var reused = titleService.sync(player, buildings.size(), distinctCities, 0);
        assertThat(reused.currentTitle()).isEqualTo(full.currentTitle());
        assertThat(reused.achievementTitles()).isEqualTo(full.achievementTitles());
        assertThat(titleService.currentTitleQuick(player)).isEqualTo(full.currentTitle());

        // 업적 칭호를 선택한 뒤에도 currentTitleQuick이 동일한 칭호를 반환해야 한다.
        titleService.select(player.getId(), "주린이 탈출");
        Player reloaded = playerRepository.findById(player.getId()).orElseThrow();
        assertThat(titleService.currentTitleQuick(reloaded)).isEqualTo("주린이 탈출");
        assertThat(titleService.sync(reloaded).currentTitle()).isEqualTo("주린이 탈출");
    }

    @Test
    void performanceIndexesExistInSchema() {
        List<String> indexNames = jdbcTemplate.queryForList(
                "SELECT LOWER(INDEX_NAME) FROM INFORMATION_SCHEMA.INDEXES WHERE TABLE_SCHEMA = 'PUBLIC'",
                String.class
        );
        Set<String> set = indexNames.stream().collect(Collectors.toSet());
        assertThat(set).contains(
                "idx_stock_trade_player_day",
                "idx_stock_trade_player_type",
                "idx_stock_news_player_pub",
                "idx_stock_news_player_resolved",
                "idx_company_cash_period",
                "idx_company_activity_player_stock",
                "idx_monthly_record_player_day",
                "idx_owned_building_player_city",
                "idx_building_offer_player_city",
                "idx_player_title_player_title"
        );
    }
}
