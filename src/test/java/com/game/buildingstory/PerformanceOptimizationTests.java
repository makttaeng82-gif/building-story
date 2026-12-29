package com.game.buildingstory;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerTitle;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.PlayerTitleRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.CityMarketIndexService;
import com.game.buildingstory.service.CompanyReadCache;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.TitleService;
import com.game.buildingstory.web.GameController;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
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
    private PlayerTitleRepository playerTitleRepository;
    @Autowired
    private GameService gameService;
    @Autowired
    private TitleService titleService;
    @Autowired
    private CityMarketIndexService cityMarketIndexService;
    @Autowired
    private GameController gameController;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @Transactional
    void titleTradeSummaryAndBuildingMarketValuesMatchFullCalculation() {
        Player player = playerRepository.save(new Player("perf-opt-title-" + System.nanoTime(), "hash"));

        OwnedBuilding b1 = new OwnedBuilding(player, "청주", 1, "원룸", "청주 원룸", 100_000_000L, 100_000_000L, 600_000L, 10);
        OwnedBuilding b2 = new OwnedBuilding(player, "세종", 1, "오피스텔", "세종 오피스텔", 300_000_000L, 280_000_000L, 1_500_000L, 10);
        b2.applyRemodel(player.getElapsedDays());
        ownedBuildingRepository.save(b1);
        ownedBuildingRepository.save(b2);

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
        assertThat(buildings).hasSize(2);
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
    }

    @Test
    @Transactional
    void tickWithRefreshFalseRecordsEarnedTitleOnExactDay() {
        Player player = playerRepository.save(new Player("perf-opt-tick-" + System.nanoTime(), "hash"));
        gameService.ensureOffers(player);
        // 기존 칭호 1건을 기록해 legacy 판정이 아닌 정상 진행 상태로 만든다.
        titleService.sync(player);
        // "주린이 탈출"(주식 1회 매매) 조건을 채우되 아직 sync하지 않은 상태
        stockTradeHistoryRepository.save(new StockTradeHistory(
                player, "stock-a", "종목A", "매수", 1, 10_000, 10_000, 10, 10_010, 10_010, 0));

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        var body = gameController.tick("company", player.getElapsedDays(), false, session);
        assertThat(body.get("refresh"))
                .withFailMessage("expected refresh=false, reasons=%s, notice=%s", body.get("refreshReasons"), body.get("notice"))
                .isEqualTo(false);

        Player reloaded = playerRepository.findById(player.getId()).orElseThrow();
        PlayerTitle earned = playerTitleRepository.findByPlayerOrderByAchievedDayDescIdDesc(reloaded).stream()
                .filter(t -> "주린이 탈출".equals(t.getTitle()))
                .findFirst()
                .orElse(null);
        assertThat(earned).isNotNull();
        assertThat(earned.getAchievedDay()).isEqualTo(reloaded.getElapsedDays());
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
                "idx_monthly_record_player_day"
        );
    }
}
