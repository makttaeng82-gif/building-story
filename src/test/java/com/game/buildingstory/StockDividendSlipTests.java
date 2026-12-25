package com.game.buildingstory;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.ShareholderMeetingChoice;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import com.game.buildingstory.service.StockDividendService;
import com.game.buildingstory.service.StockDividendSlipView;
import com.game.buildingstory.service.StockService;
import com.game.buildingstory.service.StockShareholderService;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:stock-dividend-slip;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class StockDividendSlipTests {
    private static final int YEAR_END = 7;

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private ListedCompanyRepository listedCompanyRepository;
    @Autowired private OwnedStockRepository ownedStockRepository;
    @Autowired private StockTradeHistoryRepository tradeHistoryRepository;
    @Autowired private StockService stockService;
    @Autowired private StockDividendService dividendService;
    @Autowired private StockShareholderService shareholderService;

    private Player player;
    private MockHttpSession session;
    private List<ListedCompany> companies;

    @BeforeEach
    void setUp() throws Exception {
        player = new Player("dividend-tester", "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.addSecuritiesCash(500_000_000_000L);
        player.unlockStockContent();
        player = playerRepository.save(player);
        session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        mockMvc.perform(get("/main").param("view", "stocks").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-dividend-slip="))));
        companies = listedCompanyRepository.findByPlayer(player);
        assertThat(companies).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    void dividendSlipTotalMatchesExactWonPaidIncludingShareholderMeetingBonus() throws Exception {
        ListedCompany votedCompany = companies.get(0);
        ListedCompany secondCompany = companies.get(1);
        ReflectionTestUtils.setField(votedCompany, "latestSettledFiscalPeriod", YEAR_END);
        ReflectionTestUtils.setField(votedCompany, "dividendPayoutBasisPoints", 2_000);
        ReflectionTestUtils.setField(secondCompany, "latestSettledFiscalPeriod", YEAR_END);

        // 대주주(5%) 이상 보유 후 주주총회 배당 확대 투표(+20% 보너스)
        long votedQty = ShareholderTier.LARGE.requiredShares(votedCompany.getIssuedShares()) + 3;
        OwnedStock votedOwned = new OwnedStock(player, votedCompany.getStockKey());
        votedOwned.buy(votedQty, votedQty * 10_000L);
        ownedStockRepository.save(votedOwned);
        shareholderService.vote(player.getId(), votedCompany.getStockKey(), ShareholderMeetingChoice.EVERY_QUARTER);
        // 주주총회 투표 다음 분기(YEAR_END + 1) 배당에 보너스가 반영된다.
        ReflectionTestUtils.setField(votedCompany, "latestSettledFiscalPeriod", YEAR_END + 1);

        OwnedStock secondOwned = new OwnedStock(player, secondCompany.getStockKey());
        secondOwned.buy(137L, 137L * 10_000L);
        ownedStockRepository.save(secondOwned);

        long beforeCash = player.getSecuritiesCash();
        long paid1 = dividendService.payPersonalDividend(player, votedCompany, 1_333L);
        long paid2 = dividendService.payPersonalDividend(player, secondCompany, 777L);
        long expectedTotal = paid1 + paid2;

        // 실제 증권 예수금 증가액이 원 단위로 일치
        assertThat(player.getSecuritiesCash() - beforeCash).isEqualTo(expectedTotal);
        assertThat(paid1).isGreaterThan(1_333L * votedQty);

        StockDividendSlipView slip = StockDividendSlipView
                .fromHistories(stockService.tradeHistories(player), player.getId())
                .orElseThrow();
        assertThat(slip.totalAmount()).isEqualTo(expectedTotal);
        assertThat(slip.stockCount()).isEqualTo(2);
        long sumOfItems = slip.items().stream().mapToLong(StockDividendSlipView.Item::amount).sum();
        assertThat(sumOfItems).isEqualTo(expectedTotal);

        mockMvc.perform(get("/main").param("view", "stocks").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-dividend-slip=")))
                .andExpect(content().string(containsString(String.valueOf(expectedTotal))));
    }

    @Test
    void groupsOverflowStocksIntoOtherLineAndUsesOnlyLatestQuarterAndExcludesPlayerCompany() {
        // 이전 분기(91일) 배당
        ReflectionTestUtils.setField(player, "elapsedDays", 91);
        tradeHistoryRepository.save(new StockTradeHistory(
                player, companies.get(0).getStockKey(), "구분기종목", "배당", 10, 1000,
                10_000, 0, 10_000, 0, 0
        ));

        // 최근 분기(182일) 5종목 배당 + 자기 회사 배당(제외 대상)
        ReflectionTestUtils.setField(player, "elapsedDays", 182);
        long[] amounts = {500_000L, 1_200_000L, 300_000L, 900_000L, 150_000L};
        for (int i = 0; i < 5; i++) {
            ListedCompany c = companies.get(i);
            long qty = 100L;
            tradeHistoryRepository.save(new StockTradeHistory(
                    player, c.getStockKey(), "종목" + (i + 1), "배당", qty, amounts[i] / qty,
                    amounts[i], 0, amounts[i], 0, 0
            ));
        }
        tradeHistoryRepository.save(new StockTradeHistory(
                player, "player-company", "내회사", "배당", 1000, 5000,
                5_000_000L, 0, 5_000_000L, 0, 0
        ));

        StockDividendSlipView slip = StockDividendSlipView
                .fromHistories(stockService.tradeHistories(player), player.getId())
                .orElseThrow();

        assertThat(slip.elapsedDays()).isEqualTo(182);
        assertThat(slip.stockCount()).isEqualTo(5);
        assertThat(slip.totalAmount()).isEqualTo(3_050_000L);
        assertThat(slip.items()).hasSize(4);
        assertThat(slip.items().get(0).name()).isEqualTo("종목2");
        assertThat(slip.items().get(0).amount()).isEqualTo(1_200_000L);
        assertThat(slip.items().get(1).name()).isEqualTo("종목4");
        assertThat(slip.items().get(1).amount()).isEqualTo(900_000L);
        assertThat(slip.items().get(2).name()).isEqualTo("종목1");
        assertThat(slip.items().get(2).amount()).isEqualTo(500_000L);
        assertThat(slip.items().get(3).name()).isEqualTo("외 2종목");
        assertThat(slip.items().get(3).otherCount()).isEqualTo(2);
        assertThat(slip.items().get(3).amount()).isEqualTo(450_000L);
        assertThat(slip.items().stream().mapToLong(StockDividendSlipView.Item::amount).sum())
                .isEqualTo(slip.totalAmount());
    }

    @Test
    void returnsEmptyWhenNoDividendsOrOnlyPlayerCompanyDividend() {
        tradeHistoryRepository.save(new StockTradeHistory(
                player, "player-company", "내회사", "배당", 100, 1000,
                100_000L, 0, 100_000L, 0, 0
        ));
        tradeHistoryRepository.save(new StockTradeHistory(
                player, companies.get(0).getStockKey(), "매수종목", "매수", 10, 5000,
                50_000L, 50L, 50_050L, 0, 0
        ));
        assertThat(StockDividendSlipView.fromHistories(stockService.tradeHistories(player), player.getId())).isEmpty();
    }
}
