package com.game.buildingstory;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.ShareholderMeetingChoice;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.StockDividendService;
import com.game.buildingstory.service.StockLimitOrderService;
import com.game.buildingstory.service.StockService;
import com.game.buildingstory.service.StockShareholderService;
import com.game.buildingstory.service.StockShareholderView.Meeting.State;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:stock-shareholder;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class StockShareholderTests {
    private static final String STOCK = "dailybrew";
    /** 4분기 결산 번호. 이 결산 직후가 1월 1일이다. */
    private static final int YEAR_END = 7;

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private ListedCompanyRepository listedCompanyRepository;
    @Autowired private OwnedStockRepository ownedStockRepository;
    @Autowired private StockPriceHistoryRepository priceHistoryRepository;
    @Autowired private StockTradeHistoryRepository tradeHistoryRepository;
    @Autowired private StockLimitOrderRepository limitOrderRepository;
    @Autowired private StockLimitOrderService limitOrderService;
    @Autowired private StockService stockService;
    @Autowired private GameService gameService;
    @Autowired private StockDividendService dividendService;
    @Autowired private StockShareholderService shareholderService;

    private Player player;
    private MockHttpSession session;
    private ListedCompany company;

    @BeforeEach
    void openStockMarket() throws Exception {
        player = new Player("shareholder", "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.addSecuritiesCash(900_000_000_000L);
        player.unlockStockContent();
        player = playerRepository.save(player);
        session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", STOCK).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("아직 주주 등급 없음")))
                .andExpect(content().string(containsString("shareholder-dialog")));
        company = listedCompanyRepository.findByPlayerAndStockKey(player, STOCK).orElseThrow();
        settledThrough(YEAR_END);
        ReflectionTestUtils.setField(company, "dividendPayoutBasisPoints", 2_000);
    }

    private void settledThrough(int period) {
        ReflectionTestUtils.setField(company, "latestSettledFiscalPeriod", period);
    }

    private OwnedStock hold(ShareholderTier tier) {
        OwnedStock stock = ownedStockRepository.findByPlayerAndStockKey(player, STOCK).orElse(null);
        long quantity = tier.requiredShares(company.getIssuedShares());
        if (stock == null) {
            stock = new OwnedStock(player, STOCK);
            stock.buy(quantity, quantity * 10_000L);
            return ownedStockRepository.saveAndFlush(stock);
        }
        ReflectionTestUtils.setField(stock, "quantity", quantity);
        return stock;
    }

    @Test
    void tierStartsExactlyAtItsShareAndRoundsUp() {
        assertThat(ShareholderTier.of(999, 1_000_000)).isEmpty();
        assertThat(ShareholderTier.of(1_000, 1_000_000)).contains(ShareholderTier.REGISTERED);
        assertThat(ShareholderTier.of(9_999, 1_000_000)).contains(ShareholderTier.REGISTERED);
        assertThat(ShareholderTier.of(10_000, 1_000_000)).contains(ShareholderTier.MAJOR);
        assertThat(ShareholderTier.of(50_000, 1_000_000)).contains(ShareholderTier.LARGE);
        assertThat(ShareholderTier.of(200_000, 1_000_000)).contains(ShareholderTier.CORE);
        for (ShareholderTier tier : ShareholderTier.values()) {
            long required = tier.requiredShares(1_234_567);
            assertThat(ShareholderTier.of(required, 1_234_567)).contains(tier);
            assertThat(ShareholderTier.of(required - 1, 1_234_567)).isNotEqualTo(java.util.Optional.of(tier));
        }
    }

    @Test
    void standingShowsTheNextTierAndStopsAtTheTop() {
        assertThat(StockShareholderService.standing(0, 1_000_000))
                .isEqualTo(new StockShareholderService.Standing(null, "등재 주주", 1_000, 0));
        assertThat(StockShareholderService.standing(5_500, 1_000_000))
                .isEqualTo(new StockShareholderService.Standing("등재 주주", "주요 주주", 4_500, 37));
        assertThat(StockShareholderService.standing(200_000, 1_000_000))
                .isEqualTo(new StockShareholderService.Standing("핵심 주주", null, 0, 100));
    }

    @ParameterizedTest
    @CsvSource({
            "MAJOR, EVERY_QUARTER, 10, 10, 10, 10", "LARGE, EVERY_QUARTER, 20, 20, 20, 20",
            "CORE, EVERY_QUARTER, 30, 30, 30, 30", "MAJOR, YEAR_END, 0, 0, 0, 50",
            "LARGE, YEAR_END, 0, 0, 0, 100", "CORE, YEAR_END, 0, 0, 0, 150"
    })
    void voteRaisesOnlyMyNextFourDividends(ShareholderTier tier, ShareholderMeetingChoice choice,
                                           int first, int second, int third, int fourth) {
        OwnedStock stock = hold(tier);
        assertThat(shareholderService.vote(player.getId(), STOCK, choice).succeeded()).isTrue();
        long companyCash = company.getCash();
        int[] bonuses = {first, second, third, fourth, 0};
        for (int index = 0; index < bonuses.length; index++) {
            settledThrough(YEAR_END + 1 + index);
            long before = player.getSecuritiesCash();
            long paid = dividendService.payPersonalDividend(player, company, 100);
            assertThat(paid).isEqualTo(100 * stock.getQuantity() * (100 + bonuses[index]) / 100);
            assertThat(player.getSecuritiesCash() - before).isEqualTo(paid);
        }
        assertThat(company.getCash()).isEqualTo(companyCash);
        assertThat(tradeHistoryRepository.findAll()).allSatisfy(trade ->
                assertThat(trade.getGrossAmount()).isBetween(trade.getPrice() * trade.getQuantity(),
                        (trade.getPrice() + 1) * trade.getQuantity()));
    }

    @Test
    void exDividendPriceIgnoresTheVote() {
        hold(ShareholderTier.CORE);
        shareholderService.vote(player.getId(), STOCK, ShareholderMeetingChoice.EVERY_QUARTER);
        settledThrough(YEAR_END + 1);
        var price = priceHistoryRepository.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, STOCK).orElseThrow();
        long before = price.getClosePrice();
        dividendService.payPersonalDividend(player, company, 100);
        assertThat(price.getClosePrice()).isEqualTo(before - 100);
    }

    @Test
    void bonusFollowsTheTierOnThePaymentDay() {
        hold(ShareholderTier.LARGE);
        shareholderService.vote(player.getId(), STOCK, ShareholderMeetingChoice.EVERY_QUARTER);
        settledThrough(YEAR_END + 1);
        OwnedStock stock = hold(ShareholderTier.REGISTERED);
        assertThat(dividendService.payPersonalDividend(player, company, 100)).isEqualTo(100 * stock.getQuantity());
    }

    @Test
    void meetingOpensOnceAYearForMajorShareholdersOfDividendPayers() {
        assertThat(meetingState()).isEqualTo(State.NOT_INVITED);
        hold(ShareholderTier.REGISTERED);
        assertThat(meetingState()).isEqualTo(State.NOT_INVITED);
        assertThat(vote()).isFalse();

        hold(ShareholderTier.MAJOR);
        assertThat(meetingState()).isEqualTo(State.OPEN);
        assertThat(shareholderService.openMeetingNames(player)).containsExactly("데일리브루");
        assertThat(shareholderService.view(player, null).goal().key()).isEqualTo(STOCK);
        settledThrough(YEAR_END + 1);
        assertThat(meetingState()).isEqualTo(State.WAITING);
        assertThat(vote()).isFalse();

        settledThrough(YEAR_END);
        ReflectionTestUtils.setField(company, "dividendPayoutBasisPoints", 0);
        assertThat(meetingState()).isEqualTo(State.NO_DIVIDEND);
        assertThat(vote()).isFalse();

        ReflectionTestUtils.setField(company, "dividendPayoutBasisPoints", 2_000);
        assertThat(vote()).isTrue();
        assertThat(vote()).isFalse();
        assertThat(shareholderService.openMeetingNames(player)).isEmpty();
        settledThrough(YEAR_END + 3);
        assertThat(shareholderService.view(player, STOCK).goal().meeting().remainingPayments()).isEqualTo(1);
        settledThrough(YEAR_END + 4);
        assertThat(meetingState()).isEqualTo(State.OPEN);
    }

    private State meetingState() {
        return shareholderService.view(player, STOCK).goal().meeting().state();
    }

    private boolean vote() {
        return shareholderService.vote(player.getId(), STOCK, ShareholderMeetingChoice.YEAR_END).succeeded();
    }

    @Test
    void plaquePageShowsTheGoalAndVoteAndExplainsARejectedVote() throws Exception {
        hold(ShareholderTier.MAJOR);
        mockMvc.perform(get("/stocks/shareholder-plaques").param("stockKey", STOCK).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("데일리브루 대주주까지")))
                .andExpect(content().string(containsString("data-shareholder-vote")))
                .andExpect(content().string(not(containsString("player-company"))));
        mockMvc.perform(post("/stocks/{key}/meeting-vote", STOCK).param("choice", "YEAR_END").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("사업 투자에 투표했습니다")))
                .andExpect(content().string(not(containsString("data-shareholder-vote"))));
        mockMvc.perform(post("/stocks/{key}/meeting-vote", STOCK).param("choice", "EVERY_QUARTER").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("지금은 투표할 수 있는 주주총회가 아닙니다")));
        assertThat(ownedStockRepository.findByPlayerAndStockKey(player, STOCK).orElseThrow().getMeetingVoteChoice())
                .isEqualTo(ShareholderMeetingChoice.YEAR_END);
    }

    @Test
    void rejectedVoteIsExplainedEvenBelowOnePercent() throws Exception {
        hold(ShareholderTier.REGISTERED);
        mockMvc.perform(post("/stocks/{key}/meeting-vote", STOCK).param("choice", "YEAR_END").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("지금은 투표할 수 있는 주주총회가 아닙니다")));
    }

    @Test
    void orderReportsAPromotionOnlyWhenTheTierRises() {
        long registered = ShareholderTier.REGISTERED.requiredShares(company.getIssuedShares());
        var below = gameService.orderStock(player.getId(), "buy", STOCK, registered - 1, 0);
        assertThat(below.status()).isEqualTo("SUCCESS");
        assertThat(below.promotion()).isNull();
        var first = gameService.orderStock(player.getId(), "buy", STOCK, 1, 0);
        assertThat(first.promotion()).isEqualTo(new GameService.ShareholderPromotion("데일리브루", null, "등재 주주"));
        assertThat(gameService.orderStock(player.getId(), "buy", STOCK, 1, 0).promotion()).isNull();
        assertThat(gameService.orderStock(player.getId(), "sell", STOCK, 10, 0).promotion()).isNull();
    }

    @Test
    void reservedBuyAnnouncesTheNewTier() {
        long registered = ShareholderTier.REGISTERED.requiredShares(company.getIssuedShares());
        long price = stockService.currentPriceForKey(player, STOCK);
        limitOrderRepository.save(new StockLimitOrder(player, STOCK, "데일리브루", StockLimitOrder.TYPE_BUY_LIMIT, price + 1_000, registered));
        assertThat(limitOrderService.processTriggeredOrders(player)).contains("데일리브루 등재 주주가 됐습니다");
        limitOrderRepository.save(new StockLimitOrder(player, STOCK, "데일리브루", StockLimitOrder.TYPE_BUY_LIMIT, price + 1_000_000, 1));
        assertThat(limitOrderService.processTriggeredOrders(player)).contains("예약 체결").doesNotContain("주주가 됐습니다");
    }
}
