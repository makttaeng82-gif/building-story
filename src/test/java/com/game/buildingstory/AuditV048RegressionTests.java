package com.game.buildingstory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.game.buildingstory.desktop.LocalGameUpdater;
import com.game.buildingstory.domain.BuildingOffer;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.domain.StockLiquidityState;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.BuildingOfferRepository;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import com.game.buildingstory.repo.StockLiquidityStateRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.BuildingTradeService;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.StockLimitOrderService;
import com.game.buildingstory.service.StockService;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:audit-v048-reg;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AuditV048RegressionTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private MonthlyRecordRepository monthlyRecordRepository;
    @Autowired private BuildingOfferRepository buildingOfferRepository;
    @Autowired private OwnedBuildingRepository ownedBuildingRepository;
    @Autowired private LoanRepository loanRepository;
    @Autowired private StockLimitOrderRepository stockLimitOrderRepository;
    @Autowired private StockLiquidityStateRepository stockLiquidityStateRepository;
    @Autowired private StockTradeHistoryRepository stockTradeHistoryRepository;
    @Autowired private GameService gameService;
    @Autowired private BuildingTradeService buildingTradeService;
    @Autowired private StockService stockService;
    @Autowired private StockLimitOrderService stockLimitOrderService;
    @Autowired private com.game.buildingstory.service.AuctionService auctionService;
    @Autowired private com.game.buildingstory.repo.AuctionEventRepository auctionEventRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    private Player createCommittedPlayer(String username, boolean unlockStock, boolean unlockCompany, long cash, long securitiesCash) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            Player player = new Player(username, "pw-hash");
            player.completeSecretaryProfileSetup();
            player.completeStory();
            if (cash > player.getCash()) {
                player.addCash(cash - player.getCash());
            }
            if (securitiesCash > 0) {
                player.addSecuritiesCash(securitiesCash);
            }
            if (unlockStock) player.unlockStockContent();
            if (unlockCompany) player.unlockCompanyContent();
            return playerRepository.save(player);
        });
    }

    private MockHttpSession sessionFor(Player player) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        return session;
    }

    @Test
    void p1_concurrentDonationsSerializeAndKeepCashReputationAndRecordsConsistent() throws Exception {
        Player player = createCommittedPlayer("p1_donate_race", false, false, 32_000_000L, 0L);
        long playerId = player.getId();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Future<String> f1 = pool.submit(() -> {
                ready.countDown();
                go.await();
                return gameService.donate(playerId, 1);
            });
            Future<String> f2 = pool.submit(() -> {
                ready.countDown();
                go.await();
                return gameService.donate(playerId, 1);
            });
            ready.await();
            go.countDown();
            assertThat(f1.get()).contains("기부 완료");
            assertThat(f2.get()).contains("기부 완료");
        } finally {
            pool.shutdownNow();
        }

        Player reloaded = playerRepository.findById(playerId).orElseThrow();
        assertThat(reloaded.getCash()).isEqualTo(31_400_000L);
        assertThat(reloaded.getCumulativeDonation()).isEqualTo(600_000L);
        assertThat(reloaded.getReputation()).isEqualTo(2);

        List<MonthlyRecord> donationRecords = monthlyRecordRepository
                .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(reloaded, 0).stream()
                .filter(r -> r.getType() == RecordType.DONATION)
                .toList();
        assertThat(donationRecords).hasSize(2);
        assertThat(donationRecords.stream().map(MonthlyRecord::getCashAfter).toList())
                .containsExactlyInAnyOrder(31_700_000L, 31_400_000L);
    }

    @Test
    void p1_companyViewNormalDayTickUsesSoftTickWithoutFullReload() throws Exception {
        Player player = createCommittedPlayer("p1_company_soft_tick", true, true, 1_000_000_000_000L, 1_000_000_000_000L);
        MockHttpSession session = sessionFor(player);
        // 초기 시장 준비
        mockMvc.perform(get("/main").param("view", "stocks").session(session)).andExpect(status().isOk());

        Player before = playerRepository.findById(player.getId()).orElseThrow();
        MvcResult tickResult = mockMvc.perform(post("/tick")
                        .param("view", "company")
                        .param("expectedElapsedDays", String.valueOf(before.getElapsedDays()))
                        .session(session))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(tickResult.getResponse().getContentAsString());
        assertThat(json.get("refresh").asBoolean()).isFalse();
        assertThat(json.get("elapsedDays").asInt()).isEqualTo(before.getElapsedDays() + 1);
        assertThat(json.has("marketCountdown")).isTrue();
    }

    @Test
    void p1_expiredOfferBuyReturnsRedirectWithRefreshNoticeForCashAndLoan() throws Exception {
        Player player = createCommittedPlayer("p1_expired_offer", false, false, 100_000_000L, 0L);
        MockHttpSession session = sessionFor(player);
        mockMvc.perform(get("/main").session(session)).andExpect(status().isOk());

        long expiredOfferId = buildingOfferRepository.findByPlayerAndCityOrderById(player, player.getCurrentCity())
                .getFirst().getId();
        long cashBefore = playerRepository.findById(player.getId()).orElseThrow().getCash();

        // 매물 갱신으로 기존 offerId 만료
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Player managed = playerRepository.findById(player.getId()).orElseThrow();
            buildingTradeService.refreshOffers(managed);
        });

        // 현금 구매 시도 -> 500이 아닌 302 + 갱신 안내
        mockMvc.perform(post("/offers/{offerId}/buy", expiredOfferId)
                        .param("mode", "cash")
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"))
                .andExpect(flash().attribute("notice", org.hamcrest.Matchers.containsString("갱신")));

        // 대출 구매 시도 -> 500이 아닌 302 + 갱신 안내
        mockMvc.perform(post("/offers/{offerId}/buy", expiredOfferId)
                        .param("mode", "loan")
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"))
                .andExpect(flash().attribute("notice", org.hamcrest.Matchers.containsString("갱신")));

        Player after = playerRepository.findById(player.getId()).orElseThrow();
        assertThat(after.getCash()).isEqualTo(cashBefore);
        assertThat(ownedBuildingRepository.findByPlayerOrderById(after)).isEmpty();
        assertThat(loanRepository.findByPlayer(after)).isEmpty();
    }

    @Test
    void p2_stockOrderPreviewMatchesActualExecutionForOneShareLargeBuyAndPartialSell() throws Exception {
        Player player = createCommittedPlayer("p2_order_preview", true, true, 1_000_000_000_000L, 1_000_000_000_000L);
        MockHttpSession session = sessionFor(player);
        mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "bytecore").session(session))
                .andExpect(status().isOk());

        // 1주 매수 비교
        JsonNode oneBuyPreview = fetchPreview(session, "bytecore", "buy", 1);
        assertThat(oneBuyPreview.get("valid").asBoolean()).isTrue();
        mockMvc.perform(post("/stocks/bytecore/buy").param("quantity", "1").session(session))
                .andExpect(status().is3xxRedirection());
        StockTradeHistory oneBuyTrade = latestTrade(player.getId());
        assertThat(oneBuyTrade.getPrice()).isEqualTo(oneBuyPreview.get("averagePrice").asLong());
        assertThat(oneBuyTrade.getGrossAmount()).isEqualTo(oneBuyPreview.get("grossAmount").asLong());
        assertThat(oneBuyTrade.getFee()).isEqualTo(oneBuyPreview.get("fee").asLong());
        assertThat(oneBuyTrade.getNetAmount()).isEqualTo(oneBuyPreview.get("netAmount").asLong());

        // 대량(최대 체결 가능량의 50%) 매수 비교 (가격 영향 발생 구간)
        long maxBuy = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            return stockService.maxAffordableBuyQuantity(p, "bytecore");
        });
        long largeQty = Math.max(100L, maxBuy / 2);
        JsonNode largeBuyPreview = fetchPreview(session, "bytecore", "buy", largeQty);
        assertThat(largeBuyPreview.get("valid").asBoolean()).isTrue();
        mockMvc.perform(post("/stocks/bytecore/buy").param("quantity", String.valueOf(largeQty)).session(session))
                .andExpect(status().is3xxRedirection());
        StockTradeHistory largeBuyTrade = latestTrade(player.getId());
        assertThat(largeBuyTrade.getPrice()).isEqualTo(largeBuyPreview.get("averagePrice").asLong());
        assertThat(largeBuyTrade.getGrossAmount()).isEqualTo(largeBuyPreview.get("grossAmount").asLong());
        assertThat(largeBuyTrade.getFee()).isEqualTo(largeBuyPreview.get("fee").asLong());
        assertThat(largeBuyTrade.getNetAmount()).isEqualTo(largeBuyPreview.get("netAmount").asLong());

        // 부분 매도 비교
        long partialSellQty = Math.max(10L, largeQty / 2);
        JsonNode partialSellPreview = fetchPreview(session, "bytecore", "sell", partialSellQty);
        assertThat(partialSellPreview.get("valid").asBoolean()).isTrue();
        mockMvc.perform(post("/stocks/bytecore/sell").param("quantity", String.valueOf(partialSellQty)).session(session))
                .andExpect(status().is3xxRedirection());
        StockTradeHistory partialSellTrade = latestTrade(player.getId());
        assertThat(partialSellTrade.getPrice()).isEqualTo(partialSellPreview.get("averagePrice").asLong());
        assertThat(partialSellTrade.getGrossAmount()).isEqualTo(partialSellPreview.get("grossAmount").asLong());
        assertThat(partialSellTrade.getFee()).isEqualTo(partialSellPreview.get("fee").asLong());
        assertThat(partialSellTrade.getNetAmount()).isEqualTo(partialSellPreview.get("netAmount").asLong());
    }

    @Test
    void p2_buyLimitOrderWaitsOnExhaustedLiquidityAndCancelsOnInsufficientCash() {
        Player player = createCommittedPlayer("p2_limit_policy", true, false, 100_000_000L, 1_000_000_000_000L);
        long playerId = player.getId();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Player p = playerRepository.findById(playerId).orElseThrow();
            stockService.ensureMarketInitialized(p);
            long currentPrice = stockService.currentPriceForKey(p, "bytecore");
            // 조건 충족하는 저점 매수 예약 직접 생성
            stockLimitOrderRepository.save(new StockLimitOrder(p, "bytecore", "바이트코어",
                    StockLimitOrder.TYPE_BUY_LIMIT, currentPrice + 1_000L, 10L));
            // 유동성 완전 소진 상태로 설정 (예수금은 충분함)
            StockLiquidityState state = stockLiquidityStateRepository.findByPlayerAndStockKey(p, "bytecore").orElseThrow();
            state.applyNetBuyChange(state.getCapacity() - state.getNetPlayerBuyQuantity());
        });

        // 1) 유동성 소진 -> 취소되지 않고 대기해야 함
        String noticeOnNoLiquidity = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(playerId).orElseThrow();
            return stockLimitOrderService.processTriggeredOrders(p);
        });
        assertThat(noticeOnNoLiquidity).isBlank();
        assertThat(stockLimitOrderRepository.findByPlayerOrderByIdDesc(playerRepository.findById(playerId).orElseThrow()))
                .hasSize(1);

        // 2) 유동성 0 + 예수금 0원 동시 발생 -> 예수금 부족으로 즉시 취소되어야 함
        String noticeOnBothZero = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(playerId).orElseThrow();
            p.spendSecuritiesCash(p.getSecuritiesCash());
            return stockLimitOrderService.processTriggeredOrders(p);
        });
        assertThat(noticeOnBothZero).contains("예약 미체결(취소): 바이트코어 (예수금 부족)");
        assertThat(stockLimitOrderRepository.findByPlayerOrderByIdDesc(playerRepository.findById(playerId).orElseThrow()))
                .isEmpty();
    }

    @Test
    void reviewFix_nonCityViewsKeepTopBarLoanAndMonthlyRentValues() throws Exception {
        Player player = createCommittedPlayer("p2_topbar_noncity", true, true, 100_000_000L, 100_000_000L);
        MockHttpSession session = sessionFor(player);
        // 도시 진입 후 보유 건물(입주) + 대출 500만원 직접 생성
        mockMvc.perform(get("/main").session(session)).andExpect(status().isOk());
        long expectedLoan = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            BuildingOffer offer = buildingOfferRepository.findByPlayerAndCityOrderById(p, p.getCurrentCity()).getFirst();
            var building = ownedBuildingRepository.save(new com.game.buildingstory.domain.OwnedBuilding(p, offer));
            building.moveIn();
            var loan = loanRepository.save(new com.game.buildingstory.domain.Loan(p, building, 5_000_000L));
            return loan.remainingRepayment();
        });
        assertThat(expectedLoan).isPositive();

        MvcResult stocksResult = mockMvc.perform(get("/main").param("view", "stocks").session(session))
                .andExpect(status().isOk())
                .andReturn();
        assertThat((Long) stocksResult.getModelAndView().getModel().get("loanRemainingRepayment")).isEqualTo(expectedLoan);
        assertThat((Long) stocksResult.getModelAndView().getModel().get("totalMonthlyRent")).isPositive();

        MvcResult companyResult = mockMvc.perform(get("/main").param("view", "company").session(session))
                .andExpect(status().isOk())
                .andReturn();
        assertThat((Long) companyResult.getModelAndView().getModel().get("loanRemainingRepayment")).isEqualTo(expectedLoan);
    }

    @Test
    void auditExtra_concurrentResignAndCompleteEventAreIdempotentAndPaySeveranceOnce() throws Exception {
        Player player = createCommittedPlayer("extra_resign_race", false, false, 10_000_000L, 0L);
        long playerId = player.getId();
        // 30일 경과시켜 퇴사 가능 상태로 설정
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Player p = playerRepository.findById(playerId).orElseThrow();
            for (int i = 0; i < 31; i++) {
                p.advanceDay();
            }
        });

        // 동시 resign 2회 -> 활성 퇴사 이벤트는 1건만 생성
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready1 = new CountDownLatch(2);
            CountDownLatch go1 = new CountDownLatch(1);
            Future<String> r1 = pool.submit(() -> { ready1.countDown(); go1.await(); return gameService.resign(playerId); });
            Future<String> r2 = pool.submit(() -> { ready1.countDown(); go1.await(); return gameService.resign(playerId); });
            ready1.await();
            go1.countDown();
            r1.get();
            r2.get();

            var confirmEvent = gameService.activeEvent(playerId).orElseThrow();
            long confirmEventId = confirmEvent.getId();

            // 동시 completeEvent(RESIGN_CONFIRM) 2회 -> 예외 없이 RESIGN_PAYOUT 1건 생성
            CountDownLatch ready2 = new CountDownLatch(2);
            CountDownLatch go2 = new CountDownLatch(1);
            Future<?> c1 = pool.submit(() -> { ready2.countDown(); go2.await(); gameService.completeEvent(playerId, confirmEventId); return null; });
            Future<?> c2 = pool.submit(() -> { ready2.countDown(); go2.await(); gameService.completeEvent(playerId, confirmEventId); return null; });
            ready2.await();
            go2.countDown();
            c1.get();
            c2.get();

            var payoutEvent = gameService.activeEvent(playerId).orElseThrow();
            long payoutEventId = payoutEvent.getId();
            long cashBefore = playerRepository.findById(playerId).orElseThrow().getCash();

            // 동시 completeEvent(RESIGN_PAYOUT) 2회 -> 예외 없이 퇴직금 1회만 지급
            CountDownLatch ready3 = new CountDownLatch(2);
            CountDownLatch go3 = new CountDownLatch(1);
            Future<?> p1 = pool.submit(() -> { ready3.countDown(); go3.await(); gameService.completeEvent(playerId, payoutEventId); return null; });
            Future<?> p2 = pool.submit(() -> { ready3.countDown(); go3.await(); gameService.completeEvent(playerId, payoutEventId); return null; });
            ready3.await();
            go3.countDown();
            p1.get();
            p2.get();

            Player after = playerRepository.findById(playerId).orElseThrow();
            assertThat(after.isEmployed()).isFalse();
            long cashGain = after.getCash() - cashBefore;
            assertThat(cashGain).isPositive();
            long expectedSeverance = gameService.recentRecords(after).stream()
                    .filter(r -> r.getType() == RecordType.SALARY_INCOME)
                    .mapToLong(r -> r.getAmount() == null ? 0L : r.getAmount())
                    .sum();
            assertThat(cashGain).isEqualTo(expectedSeverance);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void auditExtra_missingAuctionIdReturnsRedirectWithout500() throws Exception {
        Player player = createCommittedPlayer("extra_missing_auction", false, false, 50_000_000L, 0L);
        MockHttpSession session = sessionFor(player);

        mockMvc.perform(post("/auctions/999999/raise").param("increment", "1").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));
        mockMvc.perform(post("/auctions/999999/cancel").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));
        mockMvc.perform(post("/auctions/999999/complete").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));
    }

    @Test
    void p2_patchNotesModalVersionMatchesAppVersionAndHelpDistinguishesCorporatePayroll() throws Exception {
        String modalJs = Files.readString(Path.of("src/main/resources/static/patch-notes-modal.js"));
        Matcher matcher = Pattern.compile("version:\\s*\"v([^\"]+)\"").matcher(modalJs);
        assertThat(matcher.find()).isTrue();
        assertThat(matcher.group(1)).isEqualTo(LocalGameUpdater.currentVersion());

        Player player = createCommittedPlayer("p3_info_check", false, false, 32_000_000L, 0L);
        MockHttpSession session = sessionFor(player);
        String infoHtml = mockMvc.perform(get("/info").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(infoHtml).contains("실무 교육");
        assertThat(infoHtml).contains("월초 정산");
        assertThat(infoHtml).contains("개인 고용");

        String mainHtml = mockMvc.perform(get("/main").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(mainHtml).contains("data-ticker-countdown=\"market\"");
        assertThat(mainHtml).contains("data-resign-target-day=");
    }

    @Test
    void auditV050_p1_duplicateAuctionRaiseWithStaleExpectedRateIsRejected() throws Exception {
        Player player = createCommittedPlayer("v050_auction_dup", false, false, 10_000_000_000L, 0L);
        var auction = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            return auctionService.open(p);
        });
        assertThat(auction).isNotNull();
        int initialRate = auction.getCurrentRatePercent();
        int initialTurn = auction.dialogueLines().size();

        // 첫 번째 요청은 정상 처리
        String first = gameService.raiseAuctionBid(player.getId(), auction.getId(), 1, initialRate, initialTurn);
        assertThat(first).doesNotContain("이미 갱신");

        var afterFirst = auctionEventRepository.findById(auction.getId()).orElseThrow();
        int rateAfterFirst = afterFirst.getCurrentRatePercent();
        int turnAfterFirst = afterFirst.dialogueLines().size();

        // 같은 화면의 구 expectedRate/expectedTurn으로 중복 도착한 두 번째 요청은 차단되어 추가 인상 없음
        String second = gameService.raiseAuctionBid(player.getId(), auction.getId(), 1, initialRate, initialTurn);
        assertThat(second).contains("이미 갱신");

        var afterSecond = auctionEventRepository.findById(auction.getId()).orElseThrow();
        assertThat(afterSecond.getCurrentRatePercent()).isEqualTo(rateAfterFirst);
        assertThat(afterSecond.dialogueLines().size()).isEqualTo(turnAfterFirst);
    }

    private JsonNode fetchPreview(MockHttpSession session, String stockKey, String side, long quantity) throws Exception {
        MvcResult result = mockMvc.perform(get("/stocks/{stockKey}/order-preview", stockKey)
                        .param("side", side)
                        .param("quantity", String.valueOf(quantity))
                        .session(session))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private StockTradeHistory latestTrade(long playerId) {
        Player p = playerRepository.findById(playerId).orElseThrow();
        return stockTradeHistoryRepository
                .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(p, 0)
                .getFirst();
    }
}
