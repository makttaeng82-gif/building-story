package com.game.buildingstory;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.StockInvestmentPerformanceView;
import com.game.buildingstory.service.StockLimitOrderService;
import com.game.buildingstory.service.StockQuoteView;
import com.game.buildingstory.service.StockService;
import com.game.buildingstory.service.CompanyPhoneService;
import com.game.buildingstory.web.MainPageModelAssembler;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** P1/P2 주식 개선(주문 가능 수량·예약 연동 취소·투자 성과) 회귀 테스트. */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:stock-p1p2-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class StockP1P2RegressionTests {
    @Autowired private PlayerRepository playerRepository;
    @Autowired private OwnedStockRepository ownedStockRepository;
    @Autowired private StockLimitOrderRepository limitOrderRepository;
    @Autowired private StockTradeHistoryRepository tradeHistoryRepository;
    @Autowired private StockService stockService;
    @Autowired private StockLimitOrderService stockLimitOrderService;
    @Autowired private CompanyPhoneService companyPhoneService;
    @Autowired private MockMvc mockMvc;

    private Player createPlayer(String username) {
        Player player = new Player(username, "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.unlockStockContent();
        player.addSecuritiesCash(10_000_000_000L);
        return playerRepository.save(player);
    }

    private OwnedStock giveShares(Player player, long quantity) {
        stockService.ensureMarketInitialized(player);
        OwnedStock stock = ownedStockRepository.findByPlayerAndStockKey(player, "bytecore")
                .orElseGet(() -> ownedStockRepository.save(new OwnedStock(player, "bytecore")));
        stock.buy(quantity, Math.multiplyExact(quantity, stockService.currentPriceForKey(player, "bytecore")));
        return ownedStockRepository.save(stock);
    }

    @Test
    void orderQuantityExposesMarketCashAndActualOrderableSeparately() {
        Player player = createPlayer("p1p2_quote");
        stockService.ensureMarketInitialized(player);
        StockQuoteView quote = stockService.selectedStockQuote(player, "bytecore");

        assertThat(quote.availableBuyQuantity()).isGreaterThan(0L);
        assertThat(quote.cashAffordableBuyQuantity()).isGreaterThanOrEqualTo(quote.maxAffordableBuyQuantity());
        assertThat(quote.maxAffordableBuyQuantity()).isLessThanOrEqualTo(quote.availableBuyQuantity());

        // 예수금을 1주 결제금액만 남기면 예수금 한도와 실제 주문 가능 수량은 1주로 제한되고 시장 유동성 한도와 구분된다.
        long oneShareCost = stockService.projectedBuyCost(quote.currentPrice(), 1L);
        player.spendSecuritiesCash(player.getSecuritiesCash() - oneShareCost);
        playerRepository.save(player);
        StockQuoteView restricted = stockService.selectedStockQuote(player, "bytecore");
        assertThat(restricted.cashAffordableBuyQuantity()).isEqualTo(1L);
        assertThat(restricted.maxAffordableBuyQuantity()).isEqualTo(1L);
        assertThat(restricted.availableBuyQuantity()).isGreaterThanOrEqualTo(restricted.maxAffordableBuyQuantity());
    }

    @Test
    void linkedCancelRemovesTakeProfitAndStopLossTogetherButKeepsBuyLimit() {
        Player player = createPlayer("p1p2_linked_cancel");
        giveShares(player, 10L);
        long price = stockService.currentPriceForKey(player, "bytecore");
        StockLimitOrder takeProfit = limitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_TAKE_PROFIT, price + 1_000L, 5L));
        StockLimitOrder stopLoss = limitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_STOP_LOSS, Math.max(1L, price - 1_000L), 5L));
        StockLimitOrder buyLimit = limitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_BUY_LIMIT, Math.max(1L, price - 2_000L), 3L));

        String notice = stockLimitOrderService.cancelOrder(player.getId(), takeProfit.getId(), true, stopLoss.getId());

        assertThat(notice).contains("예약 연동 취소", "익절 매도", "손절 매도");
        assertThat(limitOrderRepository.findById(takeProfit.getId())).isEmpty();
        assertThat(limitOrderRepository.findById(stopLoss.getId())).isEmpty();
        assertThat(limitOrderRepository.findById(buyLimit.getId())).isPresent();
        assertThat(stockLimitOrderService.ordersForStock(player, "bytecore")).hasSize(1);
    }

    @Test
    void investmentPerformanceAggregatesWinRateFeesDividendsAndMonthlyRealizedResults() {
        Player player = createPlayer("p1p2_performance");
        // 현재 월(두 번째 월)에 매도 1건, 이전 월에 매도 1건과 배당 1건을 기록한다.
        for (int i = 0; i < 45; i++) {
            player.advanceDay();
        }
        playerRepository.save(player);
        int firstMonthIndex = GameCalendar.monthIndex(player.getElapsedDays());
        tradeHistoryRepository.save(new StockTradeHistory(
                player, "bytecore", "바이트코어", "매도", 5L, 12_000L,
                60_000L, 180L, 59_820L, 50_000L, 9_820L, 0, true));
        tradeHistoryRepository.save(new StockTradeHistory(
                player, "bytecore", "바이트코어", "배당", 0L, 1_000L,
                5_000L, 0L, 5_000L, 0L, 0L, 0, false));
        for (int i = 0; i < 35; i++) {
            player.advanceDay();
        }
        playerRepository.save(player);
        tradeHistoryRepository.save(new StockTradeHistory(
                player, "neonsoft", "네온소프트", "매도", 3L, 9_000L,
                27_000L, 81L, 26_919L, 30_000L, -3_081L, 0, false));
        int currentMonthIndex = GameCalendar.monthIndex(player.getElapsedDays());

        StockInvestmentPerformanceView performance = stockService.investmentPerformance(player);

        assertThat(performance.totalRealizedProfit()).isEqualTo(9_820L - 3_081L);
        assertThat(performance.sellCount()).isEqualTo(2L);
        assertThat(performance.winCount()).isEqualTo(1L);
        assertThat(performance.winRateText()).isEqualTo("50.0%");
        assertThat(performance.totalFees()).isEqualTo(180L + 81L);
        assertThat(performance.totalDividendIncome()).isEqualTo(5_000L);
        assertThat(performance.totalIncome()).isEqualTo(9_820L - 3_081L + 5_000L);
        assertThat(performance.monthly()).hasSize(currentMonthIndex + 1);
        assertThat(performance.monthly().get(0).label())
                .isEqualTo((currentMonthIndex / 12 + 1) + "년 " + (currentMonthIndex % 12 + 1) + "월");
        assertThat(performance.monthly().get(0).realizedProfitText()).contains("-");
        assertThat(performance.monthly().get(0).returnText()).contains("-");
        assertThat(performance.monthly().get(1).label())
                .isEqualTo((firstMonthIndex / 12 + 1) + "년 " + (firstMonthIndex % 12 + 1) + "월");
        assertThat(performance.monthly().get(1).returnText()).contains("+");
        assertThat(performance.monthly().get(1).detail()).contains("1건 매도", "1승");
    }

    @Test
    void phoneStockAlertKeepsSpecificStockLink() {
        Player player = createPlayer("p1p2_phone_link");
        var stockAlert = new MainPageModelAssembler.NewsTickerItem(
                "보유주 급등", "바이트코어 +4.2% · 현재가 12,000원", "rise",
                null, "/main?view=stocks&stockKey=bytecore", null, null, null);
        var phoneView = companyPhoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "stocks", true, false, List.of(), List.of(), 0L, List.of(), List.of(stockAlert),
                List.of(), null, 0, Map.of(), Map.of()
        ));

        assertThat(phoneView.stockAlerts())
                .anySatisfy(alert -> {
                    assertThat(alert.badge()).isEqualTo("보유주 급등");
                    assertThat(alert.href()).isEqualTo("/main?view=stocks&stockKey=bytecore");
                });
    }

    @Test
    void phoneLeaseAlertOpensCityScreenInsteadOfDialogFragment() {
        Player player = createPlayer("p1p2_phone_lease");
        var leaseAlert = new MainPageModelAssembler.NewsTickerItem(
                "특수임대 제안", "청주 원룸 · 응답 D-5", "bargain",
                null, "/buildings/7/special-lease", "day", "청주 원룸 · 응답 ", 20);
        var phoneView = companyPhoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "city", true, false, List.of(), List.of(), 0L, List.of(), List.of(leaseAlert),
                List.of(), null, 0, Map.of(), Map.of()
        ));

        assertThat(phoneView.realEstateAlerts())
                .anySatisfy(alert -> {
                    assertThat(alert.badge()).isEqualTo("특수임대 제안");
                    assertThat(alert.href()).isEqualTo("/main?view=city");
                });
    }

    @Test
    void stockTickerItemLinksToStockScreenInsteadOfLeaseDialog() throws Exception {
        Player player = createPlayer("p1p2_ticker_link");
        giveShares(player, 10L);
        long price = stockService.currentPriceForKey(player, "bytecore");
        limitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_TAKE_PROFIT, price + 1_000L, 5L));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

        String html = mockMvc.perform(get("/main").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("예약 주문 1건 대기 중")
                .containsPattern("<a [^>]*class=\"ticker-action\"[^>]*href=\"/main\\?view=stocks&amp;stockKey=bytecore\"[^>]*>[^<]*예약 주문 1건")
                .doesNotContain("data-report-url=\"/main");
    }

    @Test
    void stockPageRendersLinkedCancelFormWhenTakeProfitAndStopLossCoexist() throws Exception {
        Player player = createPlayer("p1p2_linked_ui");
        giveShares(player, 10L);
        long price = stockService.currentPriceForKey(player, "bytecore");
        StockLimitOrder takeProfit = limitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_TAKE_PROFIT, price + 1_000L, 5L));
        StockLimitOrder stopLoss = limitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_STOP_LOSS, Math.max(1L, price - 1_000L), 5L));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

        MvcResult result = mockMvc.perform(get("/main")
                        .param("view", "stocks")
                        .param("stockKey", "bytecore")
                        .session(session))
                .andExpect(status().isOk())
                .andReturn();

        Object linked = result.getModelAndView().getModel().get("stockLimitLinkedOrderIds");
        assertThat(linked).isNotNull();
        assertThat(linked.toString()).contains(String.valueOf(takeProfit.getId()), String.valueOf(stopLoss.getId()));
        assertThat(result.getResponse().getContentAsString()).contains("cancel-linked");
        assertThat(result.getModelAndView().getModel().get("stockLimitOrders"))
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                .hasSize(2);
    }

    @Test
    void cancelLinkedEndpointRemovesBothReservationsAndReturnsNotice() throws Exception {
        Player player = createPlayer("p1p2_linked_post");
        giveShares(player, 10L);
        long price = stockService.currentPriceForKey(player, "bytecore");
        StockLimitOrder takeProfit = limitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_TAKE_PROFIT, price + 1_000L, 5L));
        StockLimitOrder stopLoss = limitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_STOP_LOSS, Math.max(1L, price - 1_000L), 5L));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

        mockMvc.perform(post("/stocks/limit-orders/{id}/cancel-linked", takeProfit.getId())
                        .param("stockKey", "bytecore")
                        .param("oppositeOrderId", stopLoss.getId().toString())
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main?view=stocks&stockKey=bytecore"))
                .andExpect(flash().attribute("notice", containsString("예약 연동 취소")));

        assertThat(limitOrderRepository.findById(takeProfit.getId())).isEmpty();
        assertThat(limitOrderRepository.findById(stopLoss.getId())).isEmpty();
    }
}
