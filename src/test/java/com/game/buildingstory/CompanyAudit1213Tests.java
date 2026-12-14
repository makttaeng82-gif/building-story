package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyValuationSnapshot;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyValuationSnapshotRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyIpoOverview;
import com.game.buildingstory.service.CompanyIpoService;
import com.game.buildingstory.service.PlayerCompanyService;
import com.game.buildingstory.web.MoneyText;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-audit-1213;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanyAudit1213Tests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository playerCompanyRepository;
    @Autowired private CompanyDepartmentRepository companyDepartmentRepository;
    @Autowired private CompanyValuationSnapshotRepository valuationSnapshotRepository;
    @Autowired private CompanyIpoService companyIpoService;
    @Autowired private MoneyText moneyText;
    @Autowired private PlatformTransactionManager transactionManager;

    private Player createUnlockedPlayer(String username, long cash) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            Player player = new Player(username, "pw-hash");
            player.completeSecretaryProfileSetup();
            player.completeStory();
            if (cash > player.getCash()) {
                player.addCash(cash - player.getCash());
            }
            player.unlockStockContent();
            player.unlockCompanyContent();
            return playerRepository.save(player);
        });
    }

    private MockHttpSession sessionFor(Player player) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        return session;
    }

    @Test
    void p1_foundationPresetsMatchServerPolicyAndRenderTransferAndRemainingPreview() throws Exception {
        Player player = createUnlockedPlayer("audit_preset_user", 1_500_000_000_000L);
        MockHttpSession session = sessionFor(player);

        String html = mockMvc.perform(get("/main").param("view", "company").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("최소 " + moneyText.format(PlayerCompanyService.MINIMUM_INVESTMENT));
        assertThat(html).contains("권장 " + moneyText.format(PlayerCompanyService.RECOMMENDED_INVESTMENT));
        assertThat(html).contains("공격적 " + moneyText.format(PlayerCompanyService.AGGRESSIVE_INVESTMENT));
        assertThat(html).doesNotContain("권장 3,000억");
        assertThat(html).doesNotContain("공격적 5,000억");
        assertThat(html).contains("id=\"companyTransferPreview\"");
        assertThat(html).contains("id=\"companyPersonalRemainingPreview\"");
    }

    @Test
    void p2p3_ipoOfferPriceUsesExactWonAndWorkCapacityShowsPendingWhenStrategyFinanceMissing() {
        Player player = createUnlockedPlayer("audit_ipo_user", 1_500_000_000_000L);
        PlayerCompany company = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany saved = playerCompanyRepository.save(new PlayerCompany(
                    p, "테스트 AI", "AI 플랫폼", 800_000_000_000L, 799_700_000_000L,
                    PlayerCompanyService.INITIAL_ISSUED_SHARES, p.getElapsedDays()));
            valuationSnapshotRepository.save(new CompanyValuationSnapshot(
                    saved, 1,
                    500_000_000_000L, 678_000_000_000L, 1_178_000_000_000L,
                    120_000_000_000L, 40_000_000_000L, 4, 0, 0L));
            return saved;
        });

        CompanyIpoOverview overview = new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findById(company.getId()).orElseThrow();
            return companyIpoService.overview(c);
        });

        assertThat(overview.strategyFinanceAvailable()).isFalse();
        assertThat(overview.offerOptions()).isNotEmpty();
        var opt25 = overview.offerOptions().stream().filter(o -> o.percent() == 25).findFirst().orElseThrow();
        assertThat(opt25.offerPrice()).isEqualTo(106_000L);
        assertThat(String.format(java.util.Locale.ROOT, "%,d원", opt25.offerPrice())).isEqualTo("106,000원");
        assertThat(moneyText.formatKoreanExact(opt25.proceeds())).isEqualTo("3,533억 3,340만 4,000원");
    }
}
