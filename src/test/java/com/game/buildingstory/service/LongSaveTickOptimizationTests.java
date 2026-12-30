package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLiquidityState;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLiquidityStateRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class LongSaveTickOptimizationTests {
    @Autowired PlayerRepository playerRepository;
    @Autowired StockService stockService;
    @Autowired StockUniverseService stockUniverseService;
    @Autowired StockRiskProfileService stockRiskProfileService;
    @Autowired ListedCompanyRepository listedCompanyRepository;
    @Autowired ListedCompanyValuationService valuationService;
    @Autowired StockLiquidityService stockLiquidityService;
    @Autowired StockLiquidityStateRepository liquidityStateRepository;
    @Autowired StockPriceHistoryRepository priceHistoryRepository;
    @Autowired StockChartDataService stockChartDataService;
    @Autowired StockCatalog stockCatalog;

    private Player unlockedPlayer(String name) {
        Player player = playerRepository.save(new Player(name, "hash"));
        player.unlockStockContent();
        stockService.ensureMarketInitialized(player);
        return player;
    }

    @Test
    void batchRiskProfileMatchesSingleSpecForEveryStock() {
        Player player = unlockedPlayer("opt-risk-1");
        List<StockSpec> bases = stockUniverseService.baseStocks(player);
        List<StockSpec> batchSpecs = stockRiskProfileService.currentSpecs(player, bases);

        assertThat(batchSpecs).hasSameSizeAs(bases);
        for (int i = 0; i < bases.size(); i++) {
            StockSpec single = stockRiskProfileService.currentSpec(player, bases.get(i));
            assertThat(batchSpecs.get(i)).isEqualTo(single);
        }
    }

    @Test
    void batchLatestFairValuesMatchSingleValuationLookup() {
        Player player = unlockedPlayer("opt-val-1");
        Map<String, Long> batchFairValues = valuationService.latestFairValuesByPlayer(player);
        List<ListedCompany> companies = listedCompanyRepository.findByPlayer(player);

        assertThat(batchFairValues).isNotEmpty();
        for (ListedCompany company : companies) {
            Long expected = valuationService.latest(company).map(v -> v.getFairValueBase()).orElse(null);
            assertThat(batchFairValues.get(company.getStockKey())).isEqualTo(expected);
        }
    }

    @Test
    void refreshAllBatchMatchesCapacityPriceAndSellMultiplier() {
        Player player = unlockedPlayer("opt-liq-1");
        String targetKey = stockCatalog.initial().getFirst().key();
        stockLiquidityService.refreshAll(player, Map.of(targetKey, 2.5));

        List<StockLiquidityState> states = liquidityStateRepository.findByPlayer(player);
        assertThat(states).isNotEmpty();
        for (StockLiquidityState state : states) {
            long expectedLatestPrice = priceHistoryRepository
                    .findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, state.getStockKey())
                    .map(StockPriceHistory::getClosePrice)
                    .orElseThrow();
            assertThat(state.getReferencePrice()).isEqualTo(expectedLatestPrice);
            if (targetKey.equals(state.getStockKey())) {
                assertThat(state.getSellCapacity()).isEqualTo(Math.round(state.getCapacity() * 2.5));
            } else {
                assertThat(state.getSellCapacity()).isEqualTo(state.getCapacity());
            }
        }
    }

    @Test
    void ensureInitialHistoryMaintains146CandlesWithoutDuplicates() {
        Player player = unlockedPlayer("opt-hist-1");
        String key = stockCatalog.initial().getFirst().key();
        long countBefore = priceHistoryRepository.countByPlayerAndStockKey(player, key);
        assertThat(countBefore).isGreaterThanOrEqualTo(StockChartDataService.INITIAL_HISTORY_CANDLES);

        stockChartDataService.ensureInitialHistory(player);
        long countAfter = priceHistoryRepository.countByPlayerAndStockKey(player, key);
        assertThat(countAfter).isEqualTo(countBefore);
    }

    @Test
    void processPriceUpdatesUsesPreloadedCandlesAndValuationsCorrectly() {
        Player player = unlockedPlayer("opt-tick-1");
        int startDay = player.getElapsedDays();
        for (int i = 0; i < 5; i++) {
            player.advanceDay();
        }
        int updateDay = player.getElapsedDays();
        stockService.processPriceUpdates(player);

        List<StockPriceHistory> updated = priceHistoryRepository
                .findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(player, List.of(updateDay));
        assertThat(updated).hasSameSizeAs(stockUniverseService.baseStocks(player));
        assertThat(stockService.lastMarketUpdateDay(player)).isEqualTo(updateDay);
        assertThat(updateDay).isGreaterThan(startDay);
    }
}
