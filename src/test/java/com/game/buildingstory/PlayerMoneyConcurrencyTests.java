package com.game.buildingstory;

import com.game.buildingstory.domain.BuildingOffer;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.repo.BuildingOfferRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import com.game.buildingstory.repo.StockLiquidityStateRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.CompanyActivityService;
import com.game.buildingstory.service.CompanyMilestoneService;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.StockLimitOrderService;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 두 창에서 동시에 처리해도 현금·예수금·보유 주식이 옛 값으로 덮이지 않는지 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:player-money-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlayerMoneyConcurrencyTests {
    private static final long START_CASH = 2_000_000_000L;
    private static final long START_SECURITIES = 1_000_000_000L;

    @Autowired private PlayerRepository playerRepository;
    @Autowired private BuildingOfferRepository offerRepository;
    @Autowired private OwnedBuildingRepository ownedBuildingRepository;
    @Autowired private OwnedStockRepository ownedStockRepository;
    @Autowired private StockLimitOrderRepository limitOrderRepository;
    @Autowired private StockLiquidityStateRepository liquidityRepository;
    @Autowired private StockTradeHistoryRepository tradeHistoryRepository;
    @Autowired private GameService gameService;
    @Autowired private StockLimitOrderService stockLimitOrderService;
    @Autowired private CompanyMilestoneService milestoneService;
    @Autowired private CompanyActivityService activityService;
    @Autowired private com.game.buildingstory.service.ProductLifecycleService productLifecycleService;
    @Autowired private com.game.buildingstory.service.CompanyProductCatalog productCatalog;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private MockMvc mockMvc;

    private long createPlayer(String username, boolean stockUnlocked) {
        long id = tx().execute(status -> {
            Player player = new Player(username, "hash");
            player.completeSecretaryProfileSetup();
            player.completeStory();
            player.addCash(START_CASH - player.getCash());
            player.addSecuritiesCash(START_SECURITIES);
            if (stockUnlocked) player.unlockStockContent();
            return playerRepository.save(player).getId();
        });
        if (stockUnlocked) gameService.ensureStockMarketInitialized(gameService.player(id));
        return id;
    }

    private TransactionTemplate tx() {
        return new TransactionTemplate(transactionManager);
    }

    /** first가 아직 저장되지 않은 동안 second를 시작시켜 두 처리를 반드시 겹치게 한다. */
    private <T> T overlap(Runnable first, Supplier<T> second) throws Exception {
        CompletableFuture<T> competing = tx().execute(status -> {
            first.run();
            var pending = CompletableFuture.supplyAsync(second);
            assertThatThrownBy(() -> pending.get(400, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            return pending;
        });
        return competing.get(5, TimeUnit.SECONDS);
    }

    private void assertAccounts(long playerId, long cash, long securitiesCash) {
        Player player = gameService.player(playerId);
        assertThat(player.getCash()).as("현금").isEqualTo(cash);
        assertThat(player.getSecuritiesCash()).as("예수금").isEqualTo(securitiesCash);
    }

    /** 처음 보는 종목을 두 번 누르면 상장 기록을 두 번 저장하려다 화면이 오류로 끝났다. */
    @Test
    void openingAnUnseenStockTwiceRecordsItsListingOnce() throws Exception {
        long id = createPlayer("stock-first-view", true);
        Player player = gameService.player(id);
        overlap(() -> milestoneService.ensureHistory(player, "cloudnine"), () -> {
            milestoneService.ensureHistory(player, "cloudnine");
            return true;
        });
        assertThat(milestoneService.isNewListing(player, "cloudnine")).isFalse();
        assertThat(activityService.recent(player, "cloudnine")).filteredOn(row -> row.toString().contains("상장")).hasSize(1);
    }

    @Test
    void openingAnUnseenStockTwiceRecordsItsProductsOnce() throws Exception {
        long id = createPlayer("stock-products", true);
        Player player = gameService.player(id);
        overlap(() -> productLifecycleService.products(player, "cloudnine"), () -> {
            productLifecycleService.products(player, "cloudnine");
            return true;
        });
        assertThat(productLifecycleService.products(player, "cloudnine"))
                .hasSize(productCatalog.products("cloudnine").size());
    }

    @Test
    void pauseDuringTransferKeepsBothAccounts() throws Exception {
        long id = createPlayer("money-pause", true);
        overlap(() -> gameService.depositSecuritiesCash(id, 70_000L), () -> gameService.togglePause(id));
        assertAccounts(id, START_CASH - 70_000L, START_SECURITIES + 70_000L);
        assertThat(gameService.player(id).isPaused()).isTrue();
    }

    @Test
    void loanPurchaseDuringTransferKeepsBothAccounts() throws Exception {
        long id = createPlayer("money-loan", true);
        tx().executeWithoutResult(status -> {
            Player player = playerRepository.findById(id).orElseThrow();
            player.addReputation(10_000);
            ownedBuildingRepository.save(new OwnedBuilding(
                    player, "청주", "빌딩", "담보 건물", 5_000_000_000L, 0L, 50_000_000L, 1));
        });
        gameService.ensureOffers(gameService.player(id));
        Player before = gameService.player(id);
        BuildingOffer offer = offerRepository.findByPlayerAndCityOrderById(before, before.getCurrentCity()).getFirst();
        var result = overlap(() -> gameService.depositSecuritiesCash(id, 70_000L),
                () -> gameService.buyOffer(id, offer.getId(), true));
        assertThat(result.deal()).as(result.message()).isNotNull();
        assertAccounts(id, START_CASH - 70_000L - offer.cashForLoanPurchase(), START_SECURITIES + 70_000L);
    }

    @Test
    void repairingCompanyScheduleFromAnOldPageKeepsBothAccounts() {
        long id = createPlayer("money-company", true);
        tx().executeWithoutResult(status -> ownedBuildingRepository.save(new OwnedBuilding(
                playerRepository.findById(id).orElseThrow(), "서울", 4, "빌딩", "최종 건물", 1_000L, 0L, 10L, 1)));
        Player openedPage = gameService.player(id);
        gameService.depositSecuritiesCash(id, 70_000L);

        gameService.ensureCompanyUnlockSchedule(openedPage);

        assertThat(openedPage.hasCompanyUnlockSchedule()).isTrue();
        assertThat(gameService.player(id).hasCompanyUnlockSchedule()).isTrue();
        assertAccounts(id, START_CASH - 70_000L, START_SECURITIES + 70_000L);
    }

    @Test
    void repairingStockScheduleDuringTransferKeepsBothAccounts() throws Exception {
        long id = createPlayer("money-stock-open", false);
        tx().executeWithoutResult(status -> {
            Player player = playerRepository.findById(id).orElseThrow();
            player.addReputation(10_000);
            player.addCash(START_CASH * 10);
        });
        Player openedPage = gameService.player(id);
        overlap(() -> gameService.depositSecuritiesCash(id, 70_000L), () -> {
            gameService.ensureStockUnlockSchedule(openedPage);
            return null;
        });
        assertThat(gameService.player(id).hasStockUnlockSchedule()).isTrue();
        assertAccounts(id, START_CASH * 11 - 70_000L, START_SECURITIES + 70_000L);
    }

    @Test
    void openingStockPageDuringTradeKeepsTradedLiquidity() throws Exception {
        long id = createPlayer("money-liquidity", true);
        tx().executeWithoutResult(status -> {
            var state = liquidityRepository.findByPlayerAndStockKey(playerRepository.findById(id).orElseThrow(), "bytecore")
                    .orElseThrow();
            state.updateCapacity(state.getCapacity() + 1_000L);
        });
        overlap(() -> {
            assertThat(gameService.buyStock(id, "bytecore", 5L)).contains("매수");
            liquidityRepository.flush();
        }, () -> {
            gameService.ensureStockMarketInitialized(gameService.player(id));
            return null;
        });
        assertThat(liquidityRepository.findByPlayerAndStockKey(gameService.player(id), "bytecore").orElseThrow()
                .getNetPlayerBuyQuantity()).isEqualTo(5L);
    }

    @Test
    void linkedCancelLeavesAnOrderReplacedInAnotherWindow() throws Exception {
        long id = createPlayer("money-linked", true);
        assertThat(gameService.buyStock(id, "bytecore", 10L)).contains("매수");
        Player player = gameService.player(id);
        long price = gameService.selectedStockQuote(player, "bytecore").currentPrice();
        var takeProfit = limitOrderRepository.save(order(player, StockLimitOrder.TYPE_TAKE_PROFIT, price * 2));
        var seenStopLoss = limitOrderRepository.save(order(player, StockLimitOrder.TYPE_STOP_LOSS, price / 2));
        // 더 나중에 건 저점 매수는 반대 예약으로 고르지 않아야 한다.
        limitOrderRepository.save(order(player, StockLimitOrder.TYPE_BUY_LIMIT, price / 2));
        var session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, id);
        String page = mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "bytecore").session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(page).contains("name=\"oppositeOrderId\" value=\"" + seenStopLoss.getId() + "\"",
                "name=\"oppositeOrderId\" value=\"" + takeProfit.getId() + "\"");

        stockLimitOrderService.cancelOrder(id, seenStopLoss.getId());
        var newStopLoss = limitOrderRepository.save(order(player, StockLimitOrder.TYPE_STOP_LOSS, price / 3));
        mockMvc.perform(post("/stocks/limit-orders/{id}/cancel-linked", takeProfit.getId())
                        .param("stockKey", "bytecore").param("oppositeOrderId", seenStopLoss.getId().toString()).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("notice", containsString("연동 취소 보류")));

        assertThat(limitOrderRepository.findById(takeProfit.getId())).isPresent();
        assertThat(limitOrderRepository.findById(newStopLoss.getId())).isPresent();
    }

    private StockLimitOrder order(Player player, String type, long price) {
        return new StockLimitOrder(player, "bytecore", "바이트코어", type, Math.max(1L, price), 5L);
    }

    /** 날짜를 넘기는 중에도 각 처리로 바뀐 금액의 합과 마지막 잔액이 계좌별로 같아야 한다. */
    @Test
    void daysTradesTransfersPausesAndPagesTogetherKeepEachAccount() throws Exception {
        long id = createPlayer("money-together", true);
        var session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, id);
        // 도시 화면을 처음 열 때 받는 정착지원금은 미리 받아 둔다.
        mockMvc.perform(get("/main").session(session)).andExpect(status().isOk());
        AtomicLong cash = new AtomicLong(gameService.player(id).getCash());
        AtomicLong securities = new AtomicLong(gameService.player(id).getSecuritiesCash());

        List<Callable<Void>> work = new ArrayList<>();
        work.add(repeat(40, i -> record(id, cash, securities, () -> gameService.tick(id, false))));
        work.add(repeat(60, i -> record(id, cash, securities, () -> i % 3 == 2
                ? gameService.sellStock(id, "bytecore", 1L) : gameService.buyStock(id, "bytecore", 2L))));
        work.add(repeat(60, i -> record(id, cash, securities, () -> i % 2 == 0
                ? gameService.depositSecuritiesCash(id, 50_000L) : gameService.withdrawSecuritiesCash(id, 30_000L))));
        work.add(repeat(60, i -> gameService.togglePause(id)));
        work.add(repeat(8, i -> mockMvc.perform(get("/main").param("view", i % 2 == 0 ? "stocks" : "city").session(session))
                .andExpect(status().isOk())));
        var pool = Executors.newFixedThreadPool(work.size());
        try {
            for (Future<Void> done : pool.invokeAll(work)) done.get(60, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertAccounts(id, cash.get(), securities.get());
        Player player = gameService.player(id);
        long bought = 0L;
        for (var trade : tradeHistoryRepository.findByPlayerOrderByElapsedDaysDescIdDesc(player)) {
            if (!"bytecore".equals(trade.getStockKey())) continue;
            if ("매수".equals(trade.getTradeType())) bought += trade.getQuantity();
            if ("매도".equals(trade.getTradeType())) bought -= trade.getQuantity();
        }
        assertThat(bought).isPositive();
        assertThat(ownedStockRepository.findByPlayerAndStockKey(player, "bytecore").orElseThrow().getQuantity())
                .isEqualTo(bought);
    }

    private void record(long id, AtomicLong cash, AtomicLong securities, Supplier<String> action) {
        tx().executeWithoutResult(status -> {
            Player player = playerRepository.findByIdForUpdate(id).orElseThrow();
            long cashBefore = player.getCash();
            long securitiesBefore = player.getSecuritiesCash();
            action.get();
            cash.addAndGet(player.getCash() - cashBefore);
            securities.addAndGet(player.getSecuritiesCash() - securitiesBefore);
        });
    }

    private interface Step {
        void run(int index) throws Exception;
    }

    private Callable<Void> repeat(int count, Step step) {
        return () -> {
            for (int i = 0; i < count; i++) step.run(i);
            return null;
        };
    }
}
