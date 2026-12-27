package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.CompanyExternalEvent;
import com.game.buildingstory.domain.CompanyExternalEventCategory;
import com.game.buildingstory.domain.CompanyListing;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyMonthlySettlement.ChangeState;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyAward;
import com.game.buildingstory.service.CompanyDepartmentActionService;
import com.game.buildingstory.service.CompanyMarketService;
import com.game.buildingstory.service.CompanyRivalCardService;
import com.game.buildingstory.service.CompanyRivalDynamicsService;
import com.game.buildingstory.service.CompanyRivalInfoService;
import com.game.buildingstory.service.CompanyRivalLines;
import com.game.buildingstory.service.CompanySettlementService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.PlayerCompanyService;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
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
    @Autowired private CompanyDepartmentActionService departmentActions;
    @Autowired private com.game.buildingstory.repo.CompanyExternalEventRepository events;
    @Autowired private com.game.buildingstory.repo.CompanyListingRepository listings;
    @Autowired private com.game.buildingstory.repo.StockPriceHistoryRepository prices;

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

    @Test
    void rivalValuesMoveEveryMonthAndStayTheSameWithinTheMonth() {
        PlayerCompany company = operatingCompany("rival-value");
        int[] ups = new int[3];
        int[] downs = new int[3];
        for (int month = 0; month < 120; month++) {
            settleNextMonth(company);
            List<CompanyCompetitor> rivals = competitors.findByCompanyOrderById(company);
            StringBuilder line = new StringBuilder("RV " + company.getMarketMonthsProcessed());
            for (int i = 0; i < rivals.size(); i++) {
                CompanyCompetitor rival = rivals.get(i);
                assertThat(rival.getMarketValue()).isPositive();
                assertThat(CompanyRivalInfoService.value(company, rivals, rival)).isEqualTo(rival.getMarketValue());
                Long before = rival.getMarketValueBefore();
                if (before != null && rival.getMarketValue() > before) ups[i]++;
                if (before != null && rival.getMarketValue() < before) downs[i]++;
                if (before != null && !before.equals(rival.getMarketValue())) assertThat(rival.getMarketValueReason()).isNotBlank();
                line.append(String.format(" | %.1f %s %d-%d", rival.getMarketValue() / 1e12, rival.getMarketValueReason(), rival.getDuelWins(), rival.getDuelLosses()));
            }
            if (month % 6 == 5) System.out.println(line);
        }
        System.out.println("RV " + java.util.Arrays.toString(ups) + java.util.Arrays.toString(downs) + " " + company.getRivalRecord().getPressLine());
        for (int i = 0; i < 3; i++) {
            assertThat(ups[i]).isPositive();
            assertThat(downs[i]).isPositive();
        }
    }

    @Test
    void anOldSaveWithoutValuesStillOpensAndFillsOnTheNextSettlement() throws Exception {
        PlayerCompany company = operatingCompany("rival-old");
        CompanyCompetitor frontier = competitors.findByCompanyOrderById(company).getFirst();
        assertThat(frontier.getMarketValue()).isNull();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, company.getPlayer().getId());

        assertThat(companyPage(session)).contains("data-company-rival-info=\"frontier\"", "data-company-rival-info-dialog=\"trust\"",
                "시가총액(추정)", "우리와 맞대결", "아직 없음").doesNotContain("data-company-rival-info=\"mine\"");
        assertThat(frontier.getMarketValue()).isNull();

        settleNextMonth(company);
        assertThat(frontier.getMarketValue()).isPositive();
    }

    @Test
    void aFinishedAttackIsRecordedAsAWinOrALoss() {
        PlayerCompany company = operatingCompany("duel");
        for (int month = 0; month < 2; month++) settleNextMonth(company);
        CompanyCompetitor popular = attackedBy(company, "popular");
        popular.startMove("전국 할인 공세 중", 10, company.getMarketMonthsProcessed(), 0.0);
        dynamics.processMonth(company, null);
        assertThat(popular.getDuelWins()).isEqualTo(1);
        assertThat(popular.getLastDuel()).startsWith("점유율 0.0% →");

        popular.startMove("전국 할인 공세 중", 10, company.getMarketMonthsProcessed(), 99.0);
        dynamics.processMonth(company, null);
        assertThat(popular.getDuelLosses()).isEqualTo(1);
    }

    @Test
    void theInterviewAnswerChangesHowThatRivalSeesUs() {
        PlayerCompany company = operatingCompany("press");
        for (int month = 0; month < 3; month++) settleNextMonth(company);
        var record = company.getRivalRecord();
        assertThat(record.getPressLine()).contains(" 대표, \"");

        var result = departmentActions.answerPressInterview(company.getPlayer().getId(), "BOLD_CHALLENGE");

        assertThat(result.succeeded()).isTrue();
        CompanyCompetitor heard = competitors.findByCompanyOrderById(company).stream()
                .filter(rival -> rival.getCompetitorKey().equals(record.getPressRivalKey())).findFirst().orElseThrow();
        assertThat(result.message()).contains(heard.getName() + ": 우리 인터뷰");
        int month = company.getMarketMonthsProcessed();
        assertThat(CompanyRivalLines.attitude(heard, CompanyRivalLines.Situation.CLOSE, month)).startsWith("우리 인터뷰");
        assertThat(CompanyRivalLines.attitude(heard, CompanyRivalLines.Situation.CLOSE, month + 4)).isEqualTo("슬슬 신경 쓰는 중");
    }

    @Test
    void anAccidentLowersTheRivalValueThroughItsLastMonth() {
        PlayerCompany company = operatingCompany("event-value");
        for (int month = 0; month < 2; month++) settleNextMonth(company);
        int month = company.getMarketMonthsProcessed();
        events.deleteAll(events.findByCompanyOrderByStartMarketMonthDescIdDesc(company));
        double calm = averageFrontierValue(company);

        events.save(new CompanyExternalEvent(company, "outage-test", "competitor-outage", CompanyExternalEventCategory.COMPETITOR, month - 1, month, 0));

        assertThat(averageFrontierValue(company)).isBetween(calm * 0.84, calm * 0.92);
    }

    /** 투자 심리가 무작위라 여러 번의 평균으로 견준다. */
    private double averageFrontierValue(PlayerCompany company) {
        return java.util.stream.IntStream.range(0, 40).mapToLong(i -> {
            dynamics.processMonth(company, null);
            return competitors.findByCompanyOrderById(company).getFirst().getMarketValue();
        }).average().orElseThrow();
    }

    @Test
    void growingFastIsCheckedByTheRivalJustAboveUs() {
        PlayerCompany company = operatingCompany("checked");
        for (int month = 0; month < 5; month++) settleNextMonth(company);
        assertThat(competitors.findByCompanyOrderById(company)).noneMatch(rival -> "우리 견제 중".equals(rival.moveLabelAt(6)));

        double before = company.getMarketShare();
        setShares(company, before, 34.0, 28.0, 10.0);
        dynamics.processMonth(company, null);
        assertThat(competitors.findByCompanyOrderById(company)).noneMatch(rival -> "우리 견제 중".equals(rival.moveLabelAt(company.getMarketMonthsProcessed() + 1)));

        // 부진 분기의 일시 약화는 견제를 막으므로 이 시험에서는 종료한다.
        CompanyCompetitor target = competitors.findByCompanyOrderById(company).get(1);
        target.startMove("", 0, 0, before);
        competitors.saveAndFlush(target);
        setShares(company, before + 3.0, 33.0, 26.0, 9.0);
        dynamics.processMonth(company, null);
        CompanyCompetitor popular = competitors.findByCompanyOrderById(company).get(1);
        int next = company.getMarketMonthsProcessed() + 1;
        assertThat(popular.moveLabelAt(next)).isEqualTo("우리 견제 중");
        assertThat(popular.boostAt(next)).isPositive().isLessThan(7.0);
        competitors.findByCompanyOrderById(company).forEach(CompanyCompetitor::closeCard);
        popular.offerCard("CHECK", company.getMarketMonthsProcessed(), next);
        competitors.saveAndFlush(popular);
        assertThat(cards.activeView(company, MONTHLY_COST).orElseThrow().title()).contains("빠르게 크는 우리를 견제");

        setShares(company, before + 6.0, 32.0, 25.0, 8.0);
        dynamics.processMonth(company, null);
        assertThat(competitors.findByCompanyOrderById(company).get(1).getLastReactionQuarter()).isEqualTo((company.getMarketMonthsProcessed() - 2) / 3 + 1);
    }

    @Test
    void rivalsPassingEachOtherIsNewsOnce() {
        PlayerCompany company = operatingCompany("swap");
        var record = company.getRivalRecord();
        // 분기가 바뀌는 달은 다른 소식이 섞이므로 피한다.
        for (int month : new int[]{1, 2, 4}) processMonthWith(company, month, 30.0, 24.0);

        processMonthWith(company, 5, 26.0, 28.0);
        assertThat(record.headlineWithin(5, 0)).isEqualTo("트러스트랩, 모두AI 제치고 점유율 2위");

        processMonthWith(company, 7, 28.0, 26.0);
        assertThat(record.headlineWithin(7, 0)).doesNotContain("모두AI, 트러스트랩 제치고");
    }

    @Test
    void rivalsPassingEachOtherDoesNotHideABiggerHeadline() {
        PlayerCompany company = operatingCompany("swap-quiet");
        for (int month : new int[]{1, 2, 4}) processMonthWith(company, month, 30.0, 24.0);

        company.getRivalRecord().announce("이번 달 큰 소식", 5);
        processMonthWith(company, 5, 26.0, 28.0);
        assertThat(company.getRivalRecord().headlineWithin(5, 0)).isEqualTo("이번 달 큰 소식");
    }

    private void processMonthWith(PlayerCompany company, int month, double popular, double trust) {
        setShares(company, 10.0, 90.0 - popular - trust, popular, trust);
        ReflectionTestUtils.setField(company, "marketMonthsProcessed", month);
        dynamics.processMonth(company, null);
    }

    @Test
    void theAwardIsGivenOnceEveryDecemberAndShownUntilSeen() throws Exception {
        PlayerCompany company = operatingCompany("award");
        Player player = company.getPlayer();
        for (int month = 0; month < 5; month++) settleNextMonth(company);
        int now = player.getMonth();
        ReflectionTestUtils.setField(player, "month", 12);
        dynamics.processMonth(company, null);
        assertThat(company.getRivalRecord().awards()).isEmpty();

        ReflectionTestUtils.setField(player, "month", now);
        company.applyDilemmaOutcome(2_000, 100, 100, 100, 0, 0, 30.0, 80.0);
        settleNextMonth(company);
        ReflectionTestUtils.setField(player, "month", 12);
        double brand = company.getBrandScore();
        dynamics.processMonth(company, null);

        var record = company.getRivalRecord();
        assertThat(record.awards()).hasSize(1);
        assertThat(record.awards().getFirst().scores()).hasSize(4);
        assertThat(record.awards().getFirst().winner()).isEqualTo(CompanyAward.OURS);
        assertThat(record.getAwardWins()).isEqualTo(1);
        assertThat(company.getBrandScore()).isEqualTo(brand + 3);
        assertThat(dynamics.settlementChanges(company)).anySatisfy(change -> assertThat(change.detail()).contains("올해의 AI 기업 대상"));
        dynamics.processMonth(company, null);
        assertThat(record.awards()).hasSize(1);

        companies.saveAndFlush(company);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        assertThat(companyPage(session)).doesNotContain("data-company-award-scene");
        company.markPromotionSeen();
        companies.saveAndFlush(company);
        assertThat(companyPage(session)).contains("data-company-award-scene", "첫 수상 · 브랜드 +3");
        mockMvc.perform(post("/companies/award/read").session(session)).andExpect(status().isOk());
        assertThat(companies.findById(company.getId()).orElseThrow().getRivalRecord().isAwardUnseen()).isFalse();
    }

    @Test
    void awardGrowthScoreFollowsTheShareGainedSinceTheLastAward() {
        PlayerCompany company = operatingCompany("award-growth");
        for (double share : new double[]{20, 21, 24}) {
            setShares(company, share, 50 - share, 26.0, 24.0);
            dynamics.processMonth(company, null);
        }
        List<CompanyCompetitor> rivals = competitors.findByCompanyOrderById(company);

        var growth = CompanyAward.standings(company, rivals, 2).stream()
                .collect(java.util.stream.Collectors.toMap(CompanyAward.Entry::key, CompanyAward.Entry::growth));
        assertThat(growth).containsEntry(CompanyAward.OURS, 32).containsEntry("frontier", 8).containsEntry("popular", 20);
        assertThat(CompanyAward.standings(company, rivals, 0)).allMatch(entry -> entry.growth() == 20);
        assertThat(CompanyAward.standings(company, rivals, 1).stream().filter(CompanyAward.Entry::ours).findFirst().orElseThrow().growth()).isEqualTo(29);
    }

    private void setShares(PlayerCompany company, double ours, double... rivalShares) {
        company.updateMarketResult(company.getTotalMarketUsers(), ours, 900_000, 80_000, 20_000, 10_000_000_000L);
        List<CompanyCompetitor> rivals = competitors.findByCompanyOrderById(company);
        for (int i = 0; i < rivals.size(); i++) rivals.get(i).changeMarketShare(rivalShares[i]);
        competitors.saveAllAndFlush(rivals);
    }

    @Test
    void passingARivalInMarketValueIsNewsOnlyWhenTheOldRankLasted() {
        PlayerCompany company = operatingCompany("value-rank");
        for (int month = 0; month < 3; month++) settleNextMonth(company);
        var record = company.getRivalRecord();
        CompanyListing listing = new CompanyListing(company, "player-company", 20, company.getPlayer().getElapsedDays(), 10_000_000_000L);
        listing.advancePreparationMonth(1);
        listing.completeListing(1_000_000_000_000L, 100_000L, 2_500_000L, 250_000_000_000L, company.getPlayer().getElapsedDays(), 1, 0);
        listings.save(listing);
        StockPriceHistory price = prices.save(new StockPriceHistory(company.getPlayer(), "player-company", 100, 100, 100, 100, 0));
        dynamics.processMonth(company, null);
        assertThat(record.rankNewsAt(company.getMarketMonthsProcessed())).isEmpty();
        for (int month = 0; month < 3; month++) settleNextMonth(company);

        prices.delete(price);
        price = prices.save(new StockPriceHistory(company.getPlayer(), "player-company", 10_000_000, 10_000_000, 10_000_000, 10_000_000, 0));
        dynamics.processMonth(company, null);
        assertThat(record.rankNewsAt(company.getMarketMonthsProcessed())).endsWith("제치고 시가총액 1위에 올랐습니다");
        assertThat(record.isRankUp()).isTrue();
        String news = record.rankNewsAt(company.getMarketMonthsProcessed());

        prices.delete(price);
        prices.save(new StockPriceHistory(company.getPlayer(), "player-company", 100, 100, 100, 100, 0));
        dynamics.processMonth(company, null);
        assertThat(record.headlineWithin(company.getMarketMonthsProcessed(), 0)).endsWith("밀려 시가총액 4위가 됐습니다");
        assertThat(record.rankNewsAt(company.getMarketMonthsProcessed())).isEqualTo(news);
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
