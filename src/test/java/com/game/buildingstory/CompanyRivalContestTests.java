package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyMonthlySettlement.ChangeState;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyMarketService;
import com.game.buildingstory.service.CompanyRivalCardService;
import com.game.buildingstory.service.CompanyRivalDynamicsService;
import com.game.buildingstory.service.CompanySettlementService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.PlayerCompanyService;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 경쟁사 공세와 빈틈에 대응하고, 순위가 오가는 기록이 화면까지 이어지는지 확인한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-rival-contest;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CompanyRivalContestTests {
    private static final long MONTHLY_COST = 1_000_000_000_000L;

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository players;
    @Autowired private PlayerCompanyRepository companies;
    @Autowired private CompanyDepartmentRepository departments;
    @Autowired private OwnedSecretaryRepository secretaries;
    @Autowired private CompanyCompetitorRepository competitors;
    @Autowired private CompanyRivalDynamicsService dynamics;
    @Autowired private CompanyRivalCardService cards;
    @Autowired private CompanyMarketService market;
    @Autowired private CompanyTutorialService tutorial;
    @Autowired private CompanySettlementService settlements;

    @Test
    void eachResponseHasItsOwnPriceAndResult() {
        for (String choice : List.of("MATCH", "COUNTER", "STAY")) {
            PlayerCompany company = operatingCompany("attack-" + choice);
            CompanyCompetitor popular = attackedBy(company, "popular");
            company.applyDilemmaOutcome(0, 0, 0, 0, 0, 20, 0.0, 0.0);
            long cash = company.getCorporateCash();
            int debt = company.getTechnicalDebt();

            var result = cards.choose(company.getPlayer().getId(), popular.getId(), choice, MONTHLY_COST);

            assertThat(result.succeeded()).as(result.message()).isTrue();
            long paid = cash - company.getCorporateCash();
            int month = company.getMarketMonthsProcessed();
            switch (choice) {
                case "MATCH" -> {
                    assertThat(paid).isEqualTo(100_000_000_000L);
                    assertThat(popular.boostAt(month + 1)).isZero();
                    assertThat(company.getTechnicalDebt()).isEqualTo(debt);
                }
                case "COUNTER" -> {
                    assertThat(paid).isEqualTo(150_000_000_000L);
                    assertThat(popular.boostAt(month + 1)).isLessThan(10);
                    assertThat(company.getTechnicalDebt()).isEqualTo(debt + 3);
                }
                default -> {
                    assertThat(paid).isZero();
                    assertThat(popular.boostAt(month + 1)).isEqualTo(10);
                    assertThat(company.getTechnicalDebt()).isEqualTo(debt - 2);
                }
            }
            assertThat(cards.choose(company.getPlayer().getId(), popular.getId(), choice, MONTHLY_COST).succeeded()).isFalse();
        }
    }

    @Test
    void anUnaffordableResponseChangesNothing() {
        PlayerCompany company = operatingCompany("attack-poor");
        CompanyCompetitor popular = attackedBy(company, "popular");
        long cash = company.getCorporateCash();

        var result = cards.choose(company.getPlayer().getId(), popular.getId(), "MATCH", cash * 20);

        assertThat(result.succeeded()).isFalse();
        assertThat(company.getCorporateCash()).isEqualTo(cash);
        assertThat(popular.boostAt(company.getMarketMonthsProcessed() + 1)).isEqualTo(10);
        assertThat(cards.activeView(company, MONTHLY_COST)).isPresent();
    }

    @Test
    void aCardLeftAloneClosesByItselfAndTheAttackRunsItsCourse() {
        PlayerCompany company = operatingCompany("attack-late");
        CompanyCompetitor popular = attackedBy(company, "popular");
        int offered = company.getMarketMonthsProcessed();

        assertThat(popular.hasOpenCard(offered + 1)).isTrue();
        assertThat(popular.hasOpenCard(offered + 2)).isFalse();
        assertThat(popular.boostAt(offered + 4)).isEqualTo(10);
        assertThat(popular.boostAt(offered + 5)).isZero();
    }

    @Test
    void rivalsAskForAtMostTwoDecisionsAYearAndOnlyOneAtATime() {
        PlayerCompany company = operatingCompany("attack-limit");
        for (int month = 0; month < 48; month++) {
            settleNextMonth(company);
            int now = company.getMarketMonthsProcessed();
            List<CompanyCompetitor> rivals = competitors.findByCompanyOrderById(company);
            assertThat(rivals.stream().filter(rival -> rival.hasOpenCard(now)).count()).isLessThanOrEqualTo(1);
            assertThat(rivals.stream().filter(rival -> rival.getCardOfferedMonth() != null
                    && now - rival.getCardOfferedMonth() < 12).count()).isLessThanOrEqualTo(2);
        }
        assertThat(company.getRivalRecord().shareHistory()).hasSize(24);
    }

    @Test
    void takingTheTopSpotIsAnnouncedOnTheNextSettlement() {
        PlayerCompany company = operatingCompany("rank");
        for (int month = 0; month < 4; month++) settleNextMonth(company);
        assertThat(company.getRivalRecord().getShareStreak()).isNegative();

        company.updateMarketResult(1_000_000, 60.0, 900_000, 80_000, 20_000, 10_000_000_000L);
        dynamics.processMonth(company, null);

        assertThat(company.getRivalRecord().getShareStreak()).isEqualTo(1);
        assertThat(dynamics.settlementChanges(company)).anySatisfy(change -> {
            assertThat(change.state()).isEqualTo(ChangeState.AUTO);
            assertThat(change.detail()).contains("점유율 1위에 올랐습니다");
        });
    }

    @Test
    void companyScreenShowsTheRaceAndTheResponseWorksFromIt() throws Exception {
        PlayerCompany company = operatingCompany("race-page");
        for (int month = 0; month < 3; month++) settleNextMonth(company);
        CompanyCompetitor popular = attackedBy(company, "popular");
        companies.saveAndFlush(company);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, company.getPlayer().getId());

        String html = companyPage(session);
        assertThat(html).contains("업계 판도", "class=\"cr-line is-mine\"", "data-company-rival-modal",
                "/companies/rivals/" + popular.getId() + "/respond", "전국 할인 공세 중");

        mockMvc.perform(post("/companies/rivals/" + popular.getId() + "/respond").param("optionKey", "MATCH").session(session))
                .andExpect(status().is3xxRedirection());
        assertThat(companyPage(session)).contains("업계 판도", "맞불에 막힌 공세").doesNotContain("data-company-rival-modal");
    }

    private String companyPage(MockHttpSession session) throws Exception {
        return mockMvc.perform(get("/main").param("view", "company").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private CompanyCompetitor attackedBy(PlayerCompany company, String key) {
        CompanyCompetitor rival = competitors.findByCompanyOrderById(company).stream()
                .filter(item -> key.equals(item.getCompetitorKey())).findFirst().orElseThrow();
        competitors.findByCompanyOrderById(company).forEach(CompanyCompetitor::closeCard);
        int month = company.getMarketMonthsProcessed();
        rival.startMove("전국 할인 공세 중", 10, month + 4, company.getMarketShare());
        rival.offerCard("ATTACK", month, month + 2);
        return competitors.saveAndFlush(rival);
    }

    private void settleNextMonth(PlayerCompany company) {
        Player player = company.getPlayer();
        int start = GameCalendar.monthIndex(player.getElapsedDays());
        while (GameCalendar.monthIndex(player.getElapsedDays()) == start) player.advanceDay();
        settlements.processMonthly(player);
    }

    private PlayerCompany operatingCompany(String username) {
        Player player = new Player(username, "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.addCash(2_000_000_000_000L);
        player.unlockStockContent();
        player.unlockCompanyContent();
        player = players.save(player);
        secretaries.save(new OwnedSecretary(player, "secretary-6", 0));
        PlayerCompany company = companies.save(new PlayerCompany(player, "라이벌AI", "오메가AI",
                1_200_000_000_000L, 1_199_700_000_000L, PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
        company.addCorporateCash(30_000_000_000_000L);
        tutorial.initializeCompany(player);
        departments.findByCompanyOrderById(company).forEach(department -> {
            int count = switch (department.getDepartmentType()) {
                case AI_DEVELOPMENT -> 20;
                case SALES_MARKETING -> 12;
                case SERVICE_OPERATIONS -> 16;
                default -> 0;
            };
            if (count > 0 && department.getGeneralEmployeeCount() == 0) department.assignFoundingWorkforce(count);
        });
        company.completeFoundingHire();
        company.startCommercialization();
        long monthly = tutorial.monthlyCommercializationCost(company);
        for (int i = 0; i < 4; i++) company.advanceCommercializationMonth(monthly);
        company.launchFirstProduct();
        company.promoteGrowthStage(CompanyGrowthStage.GROWTH);
        market.initializeMarket(company);
        return companies.saveAndFlush(company);
    }
}
