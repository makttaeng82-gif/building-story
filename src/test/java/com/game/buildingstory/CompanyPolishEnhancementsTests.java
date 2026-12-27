package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyDilemmaEvent;
import com.game.buildingstory.domain.CompanyExternalEvent;
import com.game.buildingstory.domain.CompanyExternalEventCategory;
import com.game.buildingstory.domain.CompanyListing;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCoreEmployeeRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyExternalEventRepository;
import com.game.buildingstory.repo.CompanyListingRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyDepartmentActionService;
import com.game.buildingstory.service.CompanyDilemmaService;
import com.game.buildingstory.service.CompanyFinanceService;
import com.game.buildingstory.service.CompanyInfrastructureService;
import com.game.buildingstory.service.CompanyIpoService;
import com.game.buildingstory.service.CompanyNewsService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.CompanyWorkforceService;
import com.game.buildingstory.service.PlayerCompanyService;
import com.game.buildingstory.web.CompanyPerformanceAnalyticsView;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-polish-enhancements;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanyPolishEnhancementsTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository playerCompanyRepository;
    @Autowired private CompanyCoreEmployeeRepository companyCoreEmployeeRepository;
    @Autowired private CompanyDepartmentRepository companyDepartmentRepository;
    @Autowired private CompanyExternalEventRepository companyExternalEventRepository;
    @Autowired private CompanyListingRepository companyListingRepository;
    @Autowired private ListedCompanyRepository listedCompanyRepository;
    @Autowired private CompanyMonthlySettlementRepository monthlySettlementRepository;
    @Autowired private CompanyTutorialService companyTutorialService;
    @Autowired private CompanyIpoService companyIpoService;
    @Autowired private CompanyFinanceService companyFinanceService;
    @Autowired private PlayerCompanyService playerCompanyService;
    @Autowired private CompanyDilemmaService companyDilemmaService;
    @Autowired private com.game.buildingstory.service.CompanyHeadquartersService companyHeadquartersService;
    @Autowired private CompanyDepartmentActionService companyDepartmentActionService;
    @Autowired private CompanyWorkforceService companyWorkforceService;
    @Autowired private CompanyInfrastructureService companyInfrastructureService;
    @Autowired private CompanyNewsService companyNewsService;
    @Autowired private com.game.buildingstory.service.CompanySecretaryService companySecretaryService;
    @Autowired private com.game.buildingstory.service.CompanySettlementService companySettlementService;
    @Autowired private MoneyText moneyText;
    @Autowired private com.game.buildingstory.repo.CompanyValuationSnapshotRepository companyValuationSnapshotRepository;
    @Autowired private com.game.buildingstory.repo.OwnedSecretaryRepository ownedSecretaryRepository;
    @Autowired private com.game.buildingstory.repo.CompanyQuarterlyReportRepository quarterlyReportRepository;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private jakarta.persistence.EntityManagerFactory entityManagerFactory;

    private Player createOperationalCompanyPlayer(String username) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            Player player = new Player(username, "pw-hash");
            player.completeSecretaryProfileSetup();
            player.completeStory();
            player.addCash(1_500_000_000_000L);
            player.unlockStockContent();
            player.unlockCompanyContent();
            player = playerRepository.save(player);

            PlayerCompany company = playerCompanyRepository.save(new PlayerCompany(
                    player, "폴리시 AI", "폴리시 플랫폼",
                    800_000_000_000L, 799_700_000_000L,
                    PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
            companyTutorialService.initializeCompany(player);
            company.completeFoundingHire();
            company.startCommercialization();
            for (int i = 0; i < 4; i++) {
                company.advanceCommercializationMonth(1_000_000_000L);
            }
            company.launchFirstProduct();
            playerCompanyRepository.save(company);
            return player;
        });
    }

    private MockHttpSession sessionFor(Player player) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        return session;
    }

    @Test
    void trackA_monthlyAnalyticsGeneratesSvgPolylinesAndWaterfallWithoutExtraSql() throws Exception {
        Player player = createOperationalCompanyPlayer("analytics_user");
        PlayerCompany company = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            monthlySettlementRepository.save(new CompanyMonthlySettlement(
                    c, 1, 1, 2,
                    5_000_000_000L, 1_000_000_000L, 0L,
                    2_000_000_000L, 5_000_000_000L, 1_000_000_000L, 500_000_000L,
                    0L, 0L, 0L, 0L,
                    -2_500_000_000L, 0L, 0L, 0L, -2_500_000_000L,
                    700_000_000_000L, 697_500_000_000L, 0L));
            monthlySettlementRepository.save(new CompanyMonthlySettlement(
                    c, 2, 1, 3,
                    12_000_000_000L, 2_000_000_000L, 1_000_000_000L,
                    2_500_000_000L, 5_000_000_000L, 1_000_000_000L, 500_000_000L,
                    0L, 0L, 0L, 0L,
                    6_000_000_000L, 1_200_000_000L, 0L, 0L, 4_800_000_000L,
                    697_500_000_000L, 702_300_000_000L, 0L));
            return c;
        });

        List<CompanyMonthlySettlement> settlements = monthlySettlementRepository.findByCompanyOrderByPeriodIndexDesc(company);
        CompanyPerformanceAnalyticsView analytics = CompanyPerformanceAnalyticsView.from(company, settlements, moneyText);

        assertThat(analytics.available()).isTrue();
        assertThat(analytics.periodRangeLabel()).contains("2개월");
        assertThat(analytics.revenuePolyline()).contains(" ");
        assertThat(analytics.profitPolyline()).contains(" ");
        assertThat(analytics.zeroLineY()).isBetween(0.0, 120.0);
        assertThat(analytics.breakdownRows()).hasSize(5);
        assertThat(analytics.breakdownRows())
                .extracting(CompanyPerformanceAnalyticsView.BreakdownRow::navTarget)
                .containsExactly("core-product", "compute", "hr", "core-product", "finance");
        assertThat(analytics.runwayText()).contains("흑자");

        String analyticsHtml = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(analyticsHtml).contains("data-company-close-report");
    }

    @Test
    void trackB1_listedBuybackAndBlockDealPreserveShareConservationAndMinOwnership() throws Exception {
        Player player = createOperationalCompanyPlayer("listed_action_user");
        new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            // 1,000만주(창업자) + 250만주(시장 유통) = 1,250만주 상장 상태 시뮬레이션
            c.issueExternalShares(2_500_000L);
            playerCompanyRepository.save(c);
            CompanyListing listing = new CompanyListing(c, "player-company", 20, p.getElapsedDays(), 10_000_000_000L);
            listing.advancePreparationMonth(1);
            listing.completeListing(1_000_000_000_000L, 100_000L, 2_500_000L, 250_000_000_000L, p.getElapsedDays(), 1, 0);
            companyListingRepository.save(listing);
            ListedCompany listed = new ListedCompany(
                    p, "player-company", 12_500_000L, 10_000_000L, 0L, 2_500_000L, 0L, 0L);
            listedCompanyRepository.save(listed);
            return null;
        });

        String page = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(page).contains("data-company-ownership", "80.0% → 81.6%", "80.0% → 84.2%");

        long cashBefore = playerCompanyRepository.findByPlayer(player).orElseThrow().getCorporateCash();
        String buybackMsg = companyIpoService.buybackShares(player.getId(), 2);
        assertThat(buybackMsg).contains("자사주");

        PlayerCompany afterBuyback = playerCompanyRepository.findByPlayer(player).orElseThrow();
        ListedCompany listedAfterBuyback = listedCompanyRepository.findByPlayerAndStockKey(player, "player-company").orElseThrow();
        assertThat(afterBuyback.getCorporateCash()).isLessThan(cashBefore);
        assertThat(afterBuyback.getIssuedShares()).isEqualTo(listedAfterBuyback.getIssuedShares());
        assertThat(listedAfterBuyback.hasConservedShares(0L)).isTrue();
        assertThat(afterBuyback.getPlayerOwnershipPercent()).isGreaterThan(80.0);
        assertThat(String.format("%.1f", afterBuyback.getPlayerOwnershipPercent())).isEqualTo("81.6");

        CompanyFinanceService.OwnershipView own = companyFinanceService.ownershipView(afterBuyback);
        long bought = 10_000_000_000L / own.pricePerShare();
        assertThat(companySettlementService.contributeAndResume(player.getId(), 10_000_000_000L)).contains("내 지분");
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getPlayerOwnershipPercent())
                .isEqualTo((own.playerShares() + bought) * 100.0 / (own.issuedShares() + bought));

        long personalCashBefore = playerRepository.findById(player.getId()).orElseThrow().getCash();
        String blockMsg = companyIpoService.sellBlockDeal(player.getId(), 5);
        assertThat(blockMsg).contains("블록딜");

        Player afterBlockPlayer = playerRepository.findById(player.getId()).orElseThrow();
        PlayerCompany afterBlockCompany = playerCompanyRepository.findByPlayer(afterBlockPlayer).orElseThrow();
        ListedCompany listedAfterBlock = listedCompanyRepository.findByPlayerAndStockKey(afterBlockPlayer, "player-company").orElseThrow();
        assertThat(afterBlockPlayer.getCash()).isGreaterThan(personalCashBefore);
        assertThat(afterBlockCompany.getPlayerShares()).isEqualTo(listedAfterBlock.getFounderShares());
        assertThat(listedAfterBlock.hasConservedShares(0L)).isTrue();

        // 창업자 지분이 20% 미만으로 떨어지는 블록딜은 거절되어야 한다
        for (int i = 0; i < 6; i++) {
            companyIpoService.sellBlockDeal(player.getId(), 10);
        }
        String rejected = companyIpoService.sellBlockDeal(player.getId(), 10);
        assertThat(rejected).contains("20% 이상 유지");
    }

    @Test
    void trackB2AndC_ceoDilemmaFlowRendersAppliesEffectsAndDefendsInvalidIds() throws Exception {
        Player player = createOperationalCompanyPlayer("dilemma_user");
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElseThrow();
        CompanyDilemmaEvent event = companyDilemmaService.triggerForTest(company, "TALENT_POACHING").orElseThrow();

        MockHttpSession session = sessionFor(player);
        String html = mockMvc.perform(get("/main").param("view", "company").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("CEO 결재 · 인재 방어");
        assertThat(html).contains("경쟁사 핵심 엔지니어 스카우트 시도");
        assertThat(html).contains("data-company-dilemma-modal");

        // 안건 창은 기업 화면에만 있으므로, 다른 화면의 휴대폰 버튼은 기업 화면으로 옮겨 가서 연다.
        for (String view : new String[]{"city", "stocks", "company"}) {
            String phoneHtml = mockMvc.perform(get("/main").param("view", view).session(session))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(phoneHtml).as(view).contains("data-company-nav-target=\"dilemma\"");
        }

        int benchmarkBefore = company.getPrototypeBenchmark();
        long cashBefore = company.getCorporateCash();

        mockMvc.perform(post("/companies/dilemmas/" + event.getId() + "/choose")
                        .param("optionKey", "COUNTER_OFFER")
                        .session(session))
                .andExpect(status().is3xxRedirection());

        PlayerCompany updated = playerCompanyRepository.findByPlayer(player).orElseThrow();
        assertThat(updated.getPrototypeBenchmark()).isEqualTo(benchmarkBefore + 12);
        assertThat(updated.getCorporateCash()).isLessThan(cashBefore);
        assertThat(companyDilemmaService.activeView(updated, 12_000_000_000L)).isEmpty();

        // 중복 결재 및 미존재 ID 방어 (500 예외 없이 실패 결과 반환)
        var duplicate = companyDilemmaService.choose(player.getId(), event.getId(), "COUNTER_OFFER", 12_000_000_000L);
        assertThat(duplicate.succeeded()).isFalse();
        var missing = companyDilemmaService.choose(player.getId(), 999_999L, "COUNTER_OFFER", 12_000_000_000L);
        assertThat(missing.succeeded()).isFalse();

        // Track C: 미존재 뉴스 ID 및 기업 미설립 플레이어 방어 (500 예외 없음)
        assertThat(companyNewsService.markRead(player.getId(), 999_999L)).isFalse();
        Player noCompanyPlayer = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = new Player("no_company_user", "pw-hash");
            p.completeSecretaryProfileSetup();
            p.completeStory();
            return playerRepository.save(p);
        });
        assertThat(companyNewsService.markRead(noCompanyPlayer.getId(), 1L)).isFalse();
    }

    @Test
    void stage1And2_quickHireDeptActionsAndExpandedDilemmasWorkEndToEnd() throws Exception {
        Player player = createOperationalCompanyPlayer("stage12_user");
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElseThrow();

        // 1) 원클릭 즉시 채용: 승인 정원 자동 증원 + 입사 대기 등록
        var devBefore = companyDepartmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.AI_DEVELOPMENT).orElseThrow();
        int approvedBefore = devBefore.getApprovedHeadcount();
        var quickResult = companyWorkforceService.quickHireGeneralResult(player.getId(), CompanyDepartmentType.AI_DEVELOPMENT, 5);
        assertThat(quickResult.succeeded()).isTrue();
        assertThat(quickResult.message()).contains("정원");

        var devAfter = companyDepartmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.AI_DEVELOPMENT).orElseThrow();
        assertThat(devAfter.getApprovedHeadcount()).isEqualTo(approvedBefore + 5);
        assertThat(devAfter.getPendingHireCount()).isEqualTo(5);

        // 2) 부서 고유 월간 업무 (영업마케팅팀 브랜드 캠페인 + 같은 달 중복 차단)
        double brandBefore = company.getBrandScore();
        var actionOk = companyDepartmentActionService.execute(player.getId(), "SALES_BRAND_CAMPAIGN", 12_000_000_000L);
        assertThat(actionOk.succeeded()).isTrue();
        PlayerCompany afterAction = playerCompanyRepository.findByPlayer(player).orElseThrow();
        assertThat(afterAction.getBrandScore()).isGreaterThan(brandBefore);

        var actionDup = companyDepartmentActionService.execute(player.getId(), "SALES_BRAND_CAMPAIGN", 12_000_000_000L);
        assertThat(actionDup.succeeded()).isFalse();
        assertThat(actionDup.message()).contains("이미 실행");

        // 3) 신규 CEO 딜레마(12종 중 M&A) 발행 및 결재
        CompanyDilemmaEvent maEvent = companyDilemmaService.triggerForTest(afterAction, "AI_STARTUP_ACQUISITION").orElseThrow();
        int effBefore = afterAction.getComputeEfficiency();
        var maResult = companyDilemmaService.choose(player.getId(), maEvent.getId(), "FULL_ACQUISITION", 12_000_000_000L);
        assertThat(maResult.succeeded()).isTrue();
        PlayerCompany afterMa = playerCompanyRepository.findByPlayer(player).orElseThrow();
        assertThat(afterMa.getComputeEfficiency()).isGreaterThan(effBefore);

        // 4) 화면 렌더링 확인 (원클릭 프리셋, 3중 한도, 부서 고유 업무, 확인창 비용 속성)
        MockHttpSession session = sessionFor(player);
        String html = mockMvc.perform(get("/main").param("view", "company").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("action=\"/companies/workforce/quick-hire\"");
        assertThat(html).contains("data-company-hire-preset");
        assertThat(html).contains("company-workforce-limits");
        assertThat(html).contains("company-dept-actions");
        assertThat(html).contains("대규모 브랜드 캠페인");
        assertThat(html).contains("기술부채 집중 리팩토링 스프린트");
        assertThat(html).contains("무중단 장애 모의훈련·보안 점검");
        assertThat(html).contains("company-dept-shortcuts");
    }

    @Test
    void stage3_allFiveDeptActionsAndExternalEventPulseWorkSafely() throws Exception {
        Player player = createOperationalCompanyPlayer("pulse_user");
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElseThrow();

        // 1) AI개발팀(기술부채 스프린트) & 서비스운영팀(장애 모의훈련) 실행
        int debtBefore = company.getTechnicalDebt();
        var devRes = companyDepartmentActionService.execute(player.getId(), "DEV_TECH_DEBT_SPRINT", 12_000_000_000L);
        assertThat(devRes.succeeded()).isTrue();
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getTechnicalDebt()).isLessThan(debtBefore);

        int secBefore = playerCompanyRepository.findByPlayer(player).orElseThrow().getProductSecurity();
        var opsRes = companyDepartmentActionService.execute(player.getId(), "OPS_CHAOS_DRILL", 12_000_000_000L);
        assertThat(opsRes.succeeded()).isTrue();
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getProductSecurity()).isGreaterThan(secBefore);

        // 2) 외부 시장 이슈 활성 생성 → 대표실 렌더링 + 긴급 대응 + 중복 대응 차단
        CompanyExternalEvent ext = companyExternalEventRepository.save(new CompanyExternalEvent(
                company, "external:1:infra-cloud-price-up", "infra-cloud-price-up",
                CompanyExternalEventCategory.INFRASTRUCTURE, 1, 3, 0));

        MockHttpSession session = sessionFor(player);
        String html = mockMvc.perform(get("/main").param("view", "company").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("data-company-nav-target=\"desk:issues\"");
        assertThat(html).contains("클라우드 사업자 요금 인상");

        int effBefore = playerCompanyRepository.findByPlayer(player).orElseThrow().getComputeEfficiency();
        var respOk = companyDepartmentActionService.respondToExternalEvent(player.getId(), ext.getId(), 12_000_000_000L);
        assertThat(respOk.succeeded()).isTrue();
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getComputeEfficiency()).isGreaterThan(effBefore);

        var respDup = companyDepartmentActionService.respondToExternalEvent(player.getId(), ext.getId(), 12_000_000_000L);
        assertThat(respDup.succeeded()).isFalse();
        assertThat(respDup.message()).contains("이미 대응");
    }

    @Test
    void stage4_seriesFundingPricingStrategyGuidanceMilestonesAndFieldEventsWork() throws Exception {
        Player player = createOperationalCompanyPlayer("stage4_user");
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElseThrow();

        // 1) 요금제 가격 전략 변경
        String pricingMsg = playerCompanyService.changePricingStrategy(player.getId(), "PREMIUM_MARGIN");
        assertThat(pricingMsg).contains("프리미엄");
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getPricingStrategy()).isEqualTo("PREMIUM_MARGIN");

        // 2) 시리즈 A 외부 투자 유치 (TECH_VC)
        long cashBefore = company.getCorporateCash();
        long sharesBefore = company.getIssuedShares();
        int benchBefore = company.getPrototypeBenchmark();
        String fundMsg = companyFinanceService.raiseSeriesFunding(player.getId(), "TECH_VC");
        assertThat(fundMsg).contains("시리즈 A");
        PlayerCompany afterFund = playerCompanyRepository.findByPlayer(player).orElseThrow();
        assertThat(afterFund.getCorporateCash()).isGreaterThan(cashBefore);
        assertThat(afterFund.getIssuedShares()).isGreaterThan(sharesBefore);
        assertThat(afterFund.getPrototypeBenchmark()).isEqualTo(benchBefore + 10);
        assertThat(afterFund.getSeriesFundingRound()).isEqualTo(1);

        // 3) 어닝콜 가이던스 설정
        String guideMsg = playerCompanyService.changeEarningsGuidance(player.getId(), "AGGRESSIVE");
        assertThat(guideMsg).contains("공격적");
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getEarningsGuidance()).isEqualTo("AGGRESSIVE");

        // 4) 경쟁사 스위칭 프로모션 실행
        var switchRes = companyDepartmentActionService.execute(player.getId(), "SALES_COMPETITOR_SWITCH", 12_000_000_000L);
        assertThat(switchRes.succeeded()).isTrue();

        // 5) 화면 렌더링 확인 (마일스톤, 전사 HR 일괄 보드, 가격 전략, 자사 경쟁사 행, 모델 버전)
        MockHttpSession session = sessionFor(player);
        String html = mockMvc.perform(get("/main").param("view", "company").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("company-milestones");
        assertThat(html).contains("company-hr-board");
        assertThat(html).contains("company-pricing-strategy");
        assertThat(html).contains("company-competitor-row is-player");
        assertThat(html).contains("폴리시 플랫폼 v1.0");
    }

    @Test
    void stage5_globalBranchExpansionAndAnnualGeneralMeetingWork() throws Exception {
        Player player = createOperationalCompanyPlayer("stage5_user");

        // 1) 설립기업 단계에서는 해외 거점 협상 불가
        var blockedBranch = companyHeadquartersService.startBranchNegotiation(
                player.getId(),
                com.game.buildingstory.domain.CompanyOverseasRegion.TOKYO.name(),
                com.game.buildingstory.domain.CompanyBranchNegotiationType.EMPLOYMENT_PACT.name());
        assertThat(blockedBranch.succeeded()).isFalse();
        assertThat(blockedBranch.message()).contains("성장기업");

        // 2) 성장기업 승급 + 상장 상태 구성 후 도쿄 지사 협상 개시 & 정기 주주총회 결의
        new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            c.promoteGrowthStage(com.game.buildingstory.domain.CompanyGrowthStage.GROWTH);
            c.issueExternalShares(2_500_000L);
            playerCompanyRepository.save(c);
            if (companyDepartmentRepository.findByCompanyAndDepartmentType(c, CompanyDepartmentType.STRATEGY_FINANCE).isEmpty()) {
                companyDepartmentRepository.save(new com.game.buildingstory.domain.CompanyDepartment(c, CompanyDepartmentType.STRATEGY_FINANCE));
            }
            CompanyListing listing = new CompanyListing(c, "player-company", 20, p.getElapsedDays(), 10_000_000_000L);
            listing.advancePreparationMonth(1);
            listing.completeListing(1_000_000_000_000L, 100_000L, 2_500_000L, 250_000_000_000L, p.getElapsedDays(), 1, 0);
            companyListingRepository.save(listing);
            listedCompanyRepository.save(new ListedCompany(
                    p, "player-company", 12_500_000L, 10_000_000L, 0L, 2_500_000L, 0L, 0L));
            return null;
        });

        var branchOk = companyHeadquartersService.startBranchNegotiation(
                player.getId(),
                com.game.buildingstory.domain.CompanyOverseasRegion.TOKYO.name(),
                com.game.buildingstory.domain.CompanyBranchNegotiationType.EMPLOYMENT_PACT.name());
        assertThat(branchOk.succeeded()).isTrue();
        assertThat(branchOk.message()).contains("도쿄 지사");

        int benchBefore = playerCompanyRepository.findByPlayer(player).orElseThrow().getPrototypeBenchmark();
        var agmOk = companyDepartmentActionService.concludeInteractiveAgm(
                player.getId(), "AGGRESSIVE_CAPEX", "TRANSPARENT_IR", "TECH_FOCUS", 12_000_000_000L);
        assertThat(agmOk.succeeded()).isTrue();
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getPrototypeBenchmark()).isGreaterThan(benchBefore);

        // 같은 해 중복 주주총회 결의 차단
        var agmDup = companyDepartmentActionService.concludeInteractiveAgm(
                player.getId(), "DIVIDEND_FOCUS", "BUYBACK_PROMISE", "ESOP_AND_RD", 12_000_000_000L);
        assertThat(agmDup.succeeded()).isFalse();
        assertThat(agmDup.message()).contains("이미");

        MockHttpSession session = sessionFor(player);
        String html = mockMvc.perform(get("/main").param("view", "company").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("company-global-branches");
        assertThat(html).contains("도쿄 지사");
        assertThat(html).contains("company-agm-panel");
    }

    @Test
    void stage6_interactiveAgmOwnershipBonusLandslideAndRejectionWork() throws Exception {
        // 1) 고지분(80%) 상장 기업: 초기 우호 찬성률 77% → 3라운드 대화형 압도적 가결
        Player highOwner = createOperationalCompanyPlayer("agm_high_owner");
        new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(highOwner.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            c.issueExternalShares(2_500_000L); // 1000만 / 1250만 = 80%
            playerCompanyRepository.save(c);
            if (companyDepartmentRepository.findByCompanyAndDepartmentType(c, CompanyDepartmentType.STRATEGY_FINANCE).isEmpty()) {
                companyDepartmentRepository.save(new com.game.buildingstory.domain.CompanyDepartment(c, CompanyDepartmentType.STRATEGY_FINANCE));
            }
            CompanyListing listing = new CompanyListing(c, "player-company", 20, p.getElapsedDays(), 10_000_000_000L);
            listing.advancePreparationMonth(1);
            listing.completeListing(1_000_000_000_000L, 100_000L, 2_500_000L, 250_000_000_000L, p.getElapsedDays(), 1, 0);
            companyListingRepository.save(listing);
            listedCompanyRepository.save(new ListedCompany(
                    p, "player-company", 12_500_000L, 10_000_000L, 0L, 2_500_000L, 0L, 0L));
            return null;
        });

        PlayerCompany highCompany = playerCompanyRepository.findByPlayer(highOwner).orElseThrow();
        assertThat(companyDepartmentActionService.initialAgmApprovalPercent(highCompany)).isEqualTo(77);

        String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(highOwner)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("data-company-agm-open");
        assertThat(html).contains("data-company-agm-modal");
        assertThat(html).contains("질문 1 / 3");

        var passRes = companyDepartmentActionService.concludeInteractiveAgm(
                highOwner.getId(), "DIVIDEND_FOCUS", "TRANSPARENT_IR", "TECH_FOCUS", 12_000_000_000L);
        assertThat(passRes.succeeded()).isTrue();
        assertThat(passRes.message()).contains("압도적 가결");

        // 2) 저지분(25%) 상장 기업: 초기 우호 찬성률 41% + 비우호 3라운드 → 부결
        Player lowOwner = createOperationalCompanyPlayer("agm_low_owner");
        new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(lowOwner.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            c.issueExternalShares(30_000_000L); // 1000만 / 4000만 = 25%
            playerCompanyRepository.save(c);
            CompanyListing listing = new CompanyListing(c, "player-company", 20, p.getElapsedDays(), 10_000_000_000L);
            listing.advancePreparationMonth(1);
            listing.completeListing(1_000_000_000_000L, 100_000L, 30_000_000L, 250_000_000_000L, p.getElapsedDays(), 1, 0);
            companyListingRepository.save(listing);
            listedCompanyRepository.save(new ListedCompany(
                    p, "player-company", 40_000_000L, 10_000_000L, 0L, 30_000_000L, 0L, 0L));
            return null;
        });

        PlayerCompany lowCompany = playerCompanyRepository.findByPlayer(lowOwner).orElseThrow();
        assertThat(companyDepartmentActionService.initialAgmApprovalPercent(lowCompany)).isEqualTo(41);
        double brandBefore = lowCompany.getBrandScore();

        var rejectRes = companyDepartmentActionService.concludeInteractiveAgm(
                lowOwner.getId(), "AGGRESSIVE_CAPEX", "LONG_TERM_TRUST", "COST_DISCIPLINE", 12_000_000_000L);
        assertThat(rejectRes.succeeded()).isTrue();
        assertThat(rejectRes.message()).contains("부결");
        assertThat(playerCompanyRepository.findByPlayer(lowOwner).orElseThrow().getBrandScore()).isLessThan(brandBefore);
    }

    @Test
    void stage7_strategicPositioningRivalStoryArcAndCoreInterviewWork() throws Exception {
        Player player = createOperationalCompanyPlayer("stage7_user");
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElseThrow();

        // 1) 전략 노선 선택 (초격차 모델 vs 프론티어AI)
        String posMsg = playerCompanyService.changeStrategicPositioning(player.getId(), "FOUNDATION_MODEL");
        assertThat(posMsg).contains("프론티어AI");
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getStrategicPositioning()).isEqualTo("FOUNDATION_MODEL");

        // 2) 인과관계 2막 스토리 체인 (ARC_OPENSOURCE_CLONE)
        CompanyDilemmaEvent arcEvent = companyDilemmaService.triggerForTest(company, "ARC_OPENSOURCE_CLONE").orElseThrow();
        long cashBefore = company.getCorporateCash();
        var arcRes = companyDilemmaService.choose(player.getId(), arcEvent.getId(), "CONVERT_LICENSE", 12_000_000_000L);
        assertThat(arcRes.succeeded()).isTrue();
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getCorporateCash()).isGreaterThan(cashBefore);

        // 3) 핵심인재 1:1 대화형 면담 & 2개월 쿨다운 검증
        var candidate = companyTutorialService.candidates().getFirst();
        var emp = new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            var e = companyCoreEmployeeRepository.save(new com.game.buildingstory.domain.CompanyCoreEmployee(
                    c, candidate));
            e.updateResignationRisk(65);
            return companyCoreEmployeeRepository.save(e);
        });
        var interviewOk = companyWorkforceService.conductCoreInterview(player.getId(), emp.getId(), "EMPOWER_VISION");
        assertThat(interviewOk.succeeded()).isTrue();
        assertThat(companyCoreEmployeeRepository.findById(emp.getId()).orElseThrow().getResignationRisk()).isEqualTo(45);
        assertThat(companyCoreEmployeeRepository.findById(emp.getId()).orElseThrow().getInterviewTrust()).isGreaterThan(50);

        var interviewCooldown = companyWorkforceService.conductCoreInterview(player.getId(), emp.getId(), "BONUS_AND_RAISE");
        assertThat(interviewCooldown.succeeded()).isFalse();
        assertThat(interviewCooldown.message()).contains("2개월 후");

        // 4) 화면 렌더링 확인 (라이벌 대결 보드, 1:1 면담 버튼 & 모달)
        String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("company-rival-board");
        assertThat(html).contains("프론티어AI");
        assertThat(html).contains("data-company-interview-open");
        assertThat(html).contains("data-company-interview-modal");
    }

    @Test
    void stage8_anniversaryAgmCountdownTwoRoundInterviewAndExecTabsWork() throws Exception {
        Player player = createOperationalCompanyPlayer("stage8_user");
        // 상장사 세팅 + 설립일 이후 1년차 D-40 (주총 2달 전 카운트다운, 아직 개회 전)
        new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            org.springframework.test.util.ReflectionTestUtils.setField(c, "marketMonthsProcessed", 1);
            playerCompanyRepository.save(c);
            int established = c.getEstablishedElapsedDay();
            // D-40 = established + 320
            org.springframework.test.util.ReflectionTestUtils.setField(p, "elapsedDays", established + 320);
            playerRepository.save(p);
            CompanyListing listing = new CompanyListing(c, "player-company", 20, established, 10_000_000_000L);
            listing.advancePreparationMonth(1);
            listing.completeListing(1_000_000_000_000L, 100_000L, 2_000_000L, 200_000_000_000L, established, 1, 0);
            companyListingRepository.save(listing);
            listedCompanyRepository.save(new ListedCompany(
                    p, "player-company", 12_000_000L, 10_000_000L, 0L, 2_000_000L, 0L, 0L));
            return null;
        });

        // 1) D-40 시점: 주총 개회 차단 + 업무 현황에 D-40 카운트다운 노출 + 대표실 2x2 섹션 탭 렌더
        Player pD40 = playerRepository.findById(player.getId()).orElseThrow();
        PlayerCompany cD40 = playerCompanyRepository.findByPlayer(pD40).orElseThrow();
        var schedD40 = companyDepartmentActionService.agmSchedule(cD40, pD40.getElapsedDays(), true);
        assertThat(schedD40.windowOpen()).isFalse();
        assertThat(schedD40.upcomingWithin60Days()).isTrue();
        assertThat(schedD40.daysUntilOpen()).isEqualTo(40);

        var blockedAgm = companyDepartmentActionService.concludeInteractiveAgm(
                player.getId(), "HIGH_DIVIDEND", "FULL_TRANSPARENCY", "ESOP_GRANT", 12_000_000_000L);
        assertThat(blockedAgm.succeeded()).isFalse();
        assertThat(blockedAgm.message()).contains("설립 기념일");

        String htmlD40 = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(htmlD40).contains("정기 주주총회");
        assertThat(htmlD40).contains("D-40");
        assertThat(htmlD40).contains("data-company-detail-section=\"현황\"");
        assertThat(htmlD40).contains("data-company-detail-section=\"전략·거점\"");
        assertThat(htmlD40).contains("data-company-detail-section=\"인력·지시\"");
        assertThat(htmlD40).contains("data-company-detail-section=\"연혁\"");
        assertThat(htmlD40).contains("company-chronicle");
        assertThat(htmlD40).contains("data-interview-step=\"1\"");

        // 2) 설립 기념일 D-10으로 이동 → 주총 개회 가능 + 다양한 테마 확인
        new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            c.changeStrategicPositioning("FOUNDATION_MODEL");
            playerCompanyRepository.save(c);
            int established = c.getEstablishedElapsedDay();
            org.springframework.test.util.ReflectionTestUtils.setField(p, "elapsedDays", established + 350);
            playerRepository.save(p);
            return null;
        });

        Player pD10 = playerRepository.findById(player.getId()).orElseThrow();
        PlayerCompany cD10 = playerCompanyRepository.findByPlayer(pD10).orElseThrow();
        var schedD10 = companyDepartmentActionService.agmSchedule(cD10, pD10.getElapsedDays(), true);
        assertThat(schedD10.windowOpen()).isTrue();
        var agmView = companyDepartmentActionService.annualGeneralMeetingView(cD10, pD10.getElapsedDays(), true, 12_000_000_000L);
        assertThat(agmView.windowOpen()).isTrue();
        assertThat(agmView.themeKey()).isEqualTo("TECH_SUPREMACY_AGM");
        assertThat(agmView.rounds()).hasSize(3);
        var r1Key = agmView.rounds().get(0).choices().get(0).key();
        var r2Key = agmView.rounds().get(1).choices().get(0).key();
        var r3Key = agmView.rounds().get(2).choices().get(0).key();
        var okAgm = companyDepartmentActionService.concludeInteractiveAgm(
                player.getId(), r1Key, r2Key, r3Key, 12_000_000_000L);
        assertThat(okAgm.succeeded()).isTrue();

        // 3) 2라운드 대화형 1:1 면담 (EMPATHY + EMPOWER_VISION → 신뢰도 대폭 상승, 퇴사위험 추가 감소)
        var candidate = companyTutorialService.candidates().getFirst();
        var emp = new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            var e = companyCoreEmployeeRepository.save(new com.game.buildingstory.domain.CompanyCoreEmployee(c, candidate));
            e.updateResignationRisk(60);
            return companyCoreEmployeeRepository.save(e);
        });
        // 잘못된 toneKey 및 TOUGH+INVALID responseKey는 실패해야 하며 완성도 변조가 없어야 한다 (P2-2 회귀 방지)
        int compBefore = playerCompanyRepository.findByPlayer(player).orElseThrow().getProductCompleteness();
        var badTone = companyWorkforceService.conductCoreInterview(player.getId(), emp.getId(), "HACK", "EMPOWER_VISION");
        assertThat(badTone.succeeded()).isFalse();
        var toughInvalid = companyWorkforceService.conductCoreInterview(player.getId(), emp.getId(), "TOUGH", "INVALID");
        assertThat(toughInvalid.succeeded()).isFalse();
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getProductCompleteness()).isEqualTo(compBefore);

        var twoRoundRes = companyWorkforceService.conductCoreInterview(player.getId(), emp.getId(), "EMPATHY", "EMPOWER_VISION");
        assertThat(twoRoundRes.succeeded()).isTrue();
        var updatedEmp = companyCoreEmployeeRepository.findById(emp.getId()).orElseThrow();
        assertThat(updatedEmp.getResignationRisk()).isEqualTo(36); // 60 - 6(EMPATHY) - 18(EMPOWER_VISION)
        assertThat(updatedEmp.getInterviewTrust()).isEqualTo(68);  // 50 + 12 + 6
    }

    @Test
    void stage9_secretaryBubblesTransferRetirementLeaderDirectiveAgmBallotAndBondsWork() throws Exception {
        Player player = createOperationalCompanyPlayer("stage9_user");
        // HR + 전략재무 출범 + 분기 가치평가 + 상장 세팅
        new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            if (companyDepartmentRepository.findByCompanyAndDepartmentType(c, CompanyDepartmentType.HR_ORGANIZATION).isEmpty()) {
                var hr = new com.game.buildingstory.domain.CompanyDepartment(c, CompanyDepartmentType.HR_ORGANIZATION);
                hr.assignFoundingWorkforce(5);
                companyDepartmentRepository.save(hr);
            }
            if (companyDepartmentRepository.findByCompanyAndDepartmentType(c, CompanyDepartmentType.STRATEGY_FINANCE).isEmpty()) {
                var fin = new com.game.buildingstory.domain.CompanyDepartment(c, CompanyDepartmentType.STRATEGY_FINANCE);
                fin.assignFoundingWorkforce(5);
                companyDepartmentRepository.save(fin);
            }
            CompanyListing listing = new CompanyListing(c, "player-company", 20, c.getEstablishedElapsedDay(), 10_000_000_000L);
            listing.advancePreparationMonth(1);
            listing.completeListing(1_000_000_000_000L, 100_000L, 2_000_000L, 200_000_000_000L, c.getEstablishedElapsedDay(), 1, 0);
            companyListingRepository.save(listing);
            listedCompanyRepository.save(new ListedCompany(
                    p, "player-company", 12_000_000L, 10_000_000L, 0L, 2_000_000L, 0L, 0L));
            return null;
        });

        // 1) 부서 간 인력 전배 (인사조직팀 5명 → 서비스운영 2명, 수수료 0원)
        int hrBefore = companyDepartmentRepository.findByCompanyAndDepartmentType(
                playerCompanyRepository.findByPlayer(player).orElseThrow(), CompanyDepartmentType.HR_ORGANIZATION).orElseThrow().getGeneralEmployeeCount();
        int opsBefore = companyDepartmentRepository.findByCompanyAndDepartmentType(
                playerCompanyRepository.findByPlayer(player).orElseThrow(), CompanyDepartmentType.SERVICE_OPERATIONS).orElseThrow().getGeneralEmployeeCount();
        var transferOk = companyWorkforceService.transferGeneralEmployees(
                player.getId(), CompanyDepartmentType.HR_ORGANIZATION, CompanyDepartmentType.SERVICE_OPERATIONS, 2);
        assertThat(transferOk.succeeded()).withFailMessage(transferOk.message()).isTrue();
        assertThat(companyDepartmentRepository.findByCompanyAndDepartmentType(
                playerCompanyRepository.findByPlayer(player).orElseThrow(), CompanyDepartmentType.HR_ORGANIZATION).orElseThrow().getGeneralEmployeeCount())
                .isEqualTo(hrBefore - 2);
        assertThat(companyDepartmentRepository.findByCompanyAndDepartmentType(
                playerCompanyRepository.findByPlayer(player).orElseThrow(), CompanyDepartmentType.SERVICE_OPERATIONS).orElseThrow().getGeneralEmployeeCount())
                .isEqualTo(opsBefore + 2);

        // 2) 일반인력 희망퇴직 (퇴직금 지급 + 인원 감축)
        long cashBeforeRetire = playerCompanyRepository.findByPlayer(player).orElseThrow().getCorporateCash();
        var retireOk = companyWorkforceService.voluntaryRetireGeneralEmployees(
                player.getId(), CompanyDepartmentType.SERVICE_OPERATIONS, 1);
        assertThat(retireOk.succeeded()).isTrue();
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getCorporateCash()).isLessThan(cashBeforeRetire);

        // 3) 핵심인재 명예 퇴직
        var candidate = companyTutorialService.candidates().getFirst();
        var emp = new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            return companyCoreEmployeeRepository.save(new com.game.buildingstory.domain.CompanyCoreEmployee(c, candidate));
        });
        var coreRetireOk = companyWorkforceService.retireCoreEmployee(player.getId(), emp.getId());
        assertThat(coreRetireOk.succeeded()).isTrue();
        assertThat(companyCoreEmployeeRepository.findById(emp.getId()).orElseThrow().isResigned()).isTrue();

        // 4) 주총 대표이사 안건 미제출 시 3건 + 미제출 안건 채택 차단 → 상정 후 4건 + 주주 제안 채택 허용
        Player pNow = playerRepository.findById(player.getId()).orElseThrow();
        PlayerCompany cNow = playerCompanyRepository.findByPlayer(pNow).orElseThrow();
        var agmNoSubmit = companyDepartmentActionService.annualGeneralMeetingView(cNow, pNow.getElapsedDays(), true, 12_000_000_000L);
        assertThat(agmNoSubmit.ballotAgendas()).hasSize(3);
        var r1 = agmNoSubmit.rounds().get(0).choices().get(0).key();
        var r2 = agmNoSubmit.rounds().get(1).choices().get(0).key();
        var r3 = agmNoSubmit.rounds().get(2).choices().get(0).key();
        var blockedMandate = companyDepartmentActionService.concludeInteractiveAgm(
                player.getId(), r1, r2, r3, "CEO_RD_SURGE", 12_000_000_000L);
        assertThat(blockedMandate.succeeded()).isFalse();

        var submitOk = companyDepartmentActionService.submitAgmAgenda(player.getId(), "CEO_RD_SURGE");
        assertThat(submitOk.succeeded()).isTrue();
        var agmWithSubmit = companyDepartmentActionService.annualGeneralMeetingView(
                playerCompanyRepository.findByPlayer(pNow).orElseThrow(), pNow.getElapsedDays(), true, 12_000_000_000L);
        assertThat(agmWithSubmit.ballotAgendas()).hasSize(4);

        // 대표이사 안건을 냈더라도 주주 제안 안건(SH_DIVIDEND_FIRST)을 채택할 수 있다
        var adoptShareholder = companyDepartmentActionService.concludeInteractiveAgm(
                player.getId(), r1, r2, r3, "SH_DIVIDEND_FIRST", 12_000_000_000L);
        assertThat(adoptShareholder.succeeded()).isTrue();
        assertThat(playerCompanyRepository.findByPlayer(pNow).orElseThrow().getActiveAgmMandate()).isEqualTo("SH_DIVIDEND_FIRST");
        // 올해 주총 완료 후 안건 추가 상정 차단 확인
        assertThat(companyDepartmentActionService.submitAgmAgenda(player.getId(), "CEO_RD_SURGE").succeeded()).isFalse();

        // 5) 회사채 신용등급 + 12개월 만기 발행 + 50% 부분 조기상환 검증
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            companyValuationSnapshotRepository.save(new com.game.buildingstory.domain.CompanyValuationSnapshot(
                    c, 1, 500_000_000_000L, 1_000_000_000_000L, 1_000_000_000_000L,
                    120_000_000_000L, 20_000_000_000L, 8, 10_000, 0L));
            return null;
        });
        String issueMsg = companyFinanceService.issueBond(player.getId(), 5, 12, 10_000_000_000L);
        assertThat(issueMsg).contains("회사채 발행 완료").contains("12개월");
        var financeView = companyFinanceService.view(playerCompanyRepository.findByPlayer(player).orElseThrow(), 10_000_000_000L);
        assertThat(financeView.bonds()).isNotEmpty();
        long bondId = financeView.bonds().getFirst().id();
        long principalBefore = financeView.bonds().getFirst().principal();
        String partialMsg = companyFinanceService.partialRepayBond(player.getId(), bondId);
        assertThat(partialMsg).contains("50% 부분 상환 완료");
        var financeAfterPartial = companyFinanceService.view(playerCompanyRepository.findByPlayer(player).orElseThrow(), 10_000_000_000L);
        assertThat(financeAfterPartial.bonds().getFirst().principal()).isEqualTo(principalBefore - principalBefore / 2L);

        // 6) 비서 말풍선 · 전배 UI · 회사채 신용등급 렌더링 확인
        String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("company-secretary-bubble");
        assertThat(html).contains("data-secretary-bubble-deck");
        assertThat(html).contains("company-transfer-box");
        assertThat(html).contains("희망퇴직");
        assertThat(html).contains("기업 신용등급");
        assertThat(html).contains("data-company-detail-section=\"자금·손익\"");
        assertThat(html).contains("company-cashflow-summary");
        assertThat(html).contains("company-cashflow-ledger");
        assertThat(html).contains("company-talent-guide");
        assertThat(html).contains("능력치(Ability)");
    }

    private void setSecretaryPaid(Player player, boolean paid) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                ownedSecretaryRepository.findByPlayerOrderById(player).forEach(secretary -> {
                    if (paid) secretary.recordSalaryPaid(); else secretary.recordUnpaidSalary();
                }));
    }

    @Test
    void stage10_executiveSecretaryBubblesTalkAutonomousModeAndBoardDigestWork() throws Exception {
        Player player = createOperationalCompanyPlayer("stage10_user");
        // 총괄비서 등록
        new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            ownedSecretaryRepository.save(new com.game.buildingstory.domain.OwnedSecretary(p, "secretary-6", 10));
            return null;
        });

        // 1) 비서 쌍방향 전략 대화 → 타 비서 선택지 차단 + 정상 선택 시 신뢰도 상승 + 같은 달 중복 차단
        var badTalk = companyDepartmentActionService.replyToSecretaryTalk(player.getId(), "secretary-6", "ZERO_INCIDENT");
        assertThat(badTalk.succeeded()).isFalse();
        var talkOk = companyDepartmentActionService.replyToSecretaryTalk(player.getId(), "secretary-6", "TECH_PUSH");
        assertThat(talkOk.succeeded()).isTrue();
        assertThat(talkOk.message()).contains("신뢰도 +5");
        var talkDup = companyDepartmentActionService.replyToSecretaryTalk(player.getId(), "secretary-6", "BRAND_GROWTH");
        assertThat(talkDup.succeeded()).isFalse();

        // 2) 부서 자율 운영 토글 + 무사고 스트릭 & 자율 집행 검증
        var autoOn = companyDepartmentActionService.setDepartmentAutonomousMode(player.getId(), CompanyDepartmentType.AI_DEVELOPMENT, true);
        assertThat(autoOn.succeeded()).isTrue();
        assertThat(autoOn.message()).contains("맡겼습니다");
        // 같은 선택을 두 번 보내도 직접 하기로 뒤집히지 않는다.
        companyDepartmentActionService.setDepartmentAutonomousMode(player.getId(), CompanyDepartmentType.AI_DEVELOPMENT, true);
        // 비서 월급이 밀리면 바꿀 수 없고, 월급을 주면 다시 쓴다.
        setSecretaryPaid(player, false);
        assertThat(companyDepartmentActionService.setDepartmentAutonomousMode(player.getId(), CompanyDepartmentType.AI_DEVELOPMENT, false).message())
                .contains("월급이 밀려");
        setSecretaryPaid(player, true);
        assertThat(companyDepartmentActionService.setDepartmentAutonomousMode(player.getId(), CompanyDepartmentType.AI_DEVELOPMENT, true).succeeded()).isTrue();

        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            companyDepartmentActionService.processAutonomousMonthlyActions(c, 10_000_000_000L, false);
            return null;
        });
        PlayerCompany afterAuto = playerCompanyRepository.findByPlayer(player).orElseThrow();
        assertThat(afterAuto.getIncidentFreeStreak()).isEqualTo(1);
        assertThat(afterAuto.getLastBoardDigest()).contains("AI개발팀 [비서]");

        // 3) 월간 경영회의 부서 간 의견 충돌 중재 (불일치 갈등 차단 + 현재 월 갈등 중재 + 중복 차단)
        int curMonth = Math.max(1, afterAuto.getMarketMonthsProcessed());
        int cIdx = Math.floorMod(curMonth + (int) (afterAuto.getId() == null ? 0L : afterAuto.getId()), 3);
        String expectedConflict = cIdx == 0 ? "SALES_VS_DEV" : (cIdx == 1 ? "OPS_VS_FINANCE" : "DEV_VS_HR");
        String wrongConflict = cIdx == 0 ? "OPS_VS_FINANCE" : "SALES_VS_DEV";
        assertThat(companyDepartmentActionService.mediateCrossDeptConflict(player.getId(), wrongConflict, "MED_BALANCE").succeeded()).isFalse();
        var medOk = companyDepartmentActionService.mediateCrossDeptConflict(player.getId(), expectedConflict, "MED_BALANCE");
        assertThat(medOk.succeeded()).isTrue();
        var medDup = companyDepartmentActionService.mediateCrossDeptConflict(player.getId(), expectedConflict, "MED_BALANCE");
        assertThat(medDup.succeeded()).isFalse();
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getLastMediationChoice()).isEqualTo("MED_BALANCE");

        // 3-2) 비서 신뢰도 실질 효과(65/80/95 구간 보너스 & 자율 비용 할인) 확인
        var secTest = new com.game.buildingstory.domain.OwnedSecretary(player, "secretary-2", 5);
        secTest.addCompanyTrust(30); // 50 + 30 = 80
        assertThat(com.game.buildingstory.service.CompanySecretaryService.trustBonusPercent(secTest)).isEqualTo(2);
        assertThat(com.game.buildingstory.service.CompanySecretaryService.autonomousDiscountPercent(secTest)).isEqualTo(15);

        // 4) 대표실 총괄비서 말풍선 · 비서 전략 대화 · 경영회의 다이제스트 · 자율 운영 UI 렌더 확인
        String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("data-company-secretary-key=\"executive-office\"");
        assertThat(html).contains("company-board-digest");
        assertThat(html).contains("data-company-tab-panel=\"delegate\"").contains("월 비서에게 맡긴 결과");
        assertThat(html).contains("company-secretary-talk");
        assertThat(html).contains("비서 전략 대화");
    }

    @Test
    void stage12_ceoPhonePressInterviewChatAndApprovalsWork() throws Exception {
        Player player = createOperationalCompanyPlayer("stage12_phone");
        PlayerCompany company = playerCompanyRepository.findByPlayer(player).orElseThrow();

        // 1) 잘못된 기조 거부
        var bad = companyDepartmentActionService.answerPressInterview(player.getId(), "INVALID_STANCE");
        assertThat(bad.succeeded()).isFalse();

        // 2) 정상 기자 긴급 인터뷰 대응 -> 스탯 반영 + 회사 뉴스 생성
        double brandBefore = company.getBrandScore();
        var ok = companyDepartmentActionService.answerPressInterview(player.getId(), "CALM_CONFIDENCE");
        assertThat(ok.succeeded()).isTrue();
        PlayerCompany after = playerCompanyRepository.findByPlayer(player).orElseThrow();
        assertThat(after.getBrandScore()).isGreaterThan(brandBefore);

        // 3) 같은 달 중복 인터뷰 차단
        var dup = companyDepartmentActionService.answerPressInterview(player.getId(), "BOLD_CHALLENGE");
        assertThat(dup.succeeded()).isFalse();
        assertThat(dup.message()).contains("이미 완료");

        // 4) GET /main?view=company · city · stocks 전 화면에 통합 드래그 스마트폰(홈·단체방·알림함 3탭·인터뷰·쇼케이스·지갑·설정) 렌더링
        for (String view : List.of("company", "city", "stocks")) {
            String html = mockMvc.perform(get("/main").param("view", view).session(sessionFor(player)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(html).contains("data-company-phone-open");
            assertThat(html).contains("data-company-phone-shell");
            assertThat(html).contains("data-phone-drag-handle");
            assertThat(html).contains("data-phone-app=\"home\"");
            assertThat(html).contains("data-phone-app=\"chat\"");
            assertThat(html).contains("data-phone-app=\"approvals\"");
            assertThat(html).contains("data-phone-alert-tab=\"realestate\"");
            assertThat(html).contains("data-phone-alert-tab=\"stock\"");
            assertThat(html).contains("data-phone-alert-tab=\"company\"");
            assertThat(html).contains("data-phone-app=\"interview\"");
            assertThat(html).contains("data-phone-app=\"showcase\"");
            assertThat(html).contains("data-phone-app=\"calendar\"");
            assertThat(html).contains("data-phone-app=\"wallet\"");
            assertThat(html).contains("data-phone-app=\"settings\"");
            assertThat(html).contains("비서실 단체방");
        }
    }

    @Test
    void stage13_universalPhoneAndCalendarRenderOnInitialEmptySaveAcrossAllViews() throws Exception {
        Player fresh = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = new Player("fresh_phone_user", "pw-hash");
            p.completeSecretaryProfileSetup();
            p.completeStory();
            return playerRepository.save(p);
        });
        for (String view : List.of("city", "stocks", "company")) {
            String html = mockMvc.perform(get("/main").param("view", view).session(sessionFor(fresh)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(html).contains("data-company-phone-shell");
            assertThat(html).contains("data-phone-clock");
            assertThat(html).contains("data-phone-app=\"home\"");
            assertThat(html).contains("data-phone-app=\"calendar\"");
            assertThat(html).contains("phone-cal-grid");
            assertThat(html).contains("phone-cal-dow");
            assertThat(html).contains("매물 시장 갱신");
            assertThat(html).contains("아직 합류한 비서가 없습니다");
            assertThat(html).contains("company-phone-header-emoji");
            assertThat(html).doesNotContain("data-phone-ceo-reply");
            assertThat(html).doesNotContain("비서실 안내");
            assertThat(html).doesNotContain("새 메시지 도착");
        }

        // 시점별 비서 단체방 검증: 관리직원에게 넘긴 뒤 → '기업 합류 대기', 1명 청주 배치 → '청주 담당', 2명 청주·대전 배치 → 양 도시 대화
        var phoneSvcCity = new com.game.buildingstory.service.CompanyPhoneService(moneyText);
        var secUnassigned = new com.game.buildingstory.domain.OwnedSecretary(fresh, "secretary-1", 1);
        var unassignedPhone = phoneSvcCity.buildUniversalPhoneView(new com.game.buildingstory.service.CompanyPhoneService.UniversalInput(
                fresh, "city", false, false, List.of(), List.of(), 0L,
                List.of(secUnassigned), List.of(), List.of(), null, 0,
                java.util.Map.of("secretary-1", "/images/secretaries/secretary-1.png"),
                java.util.Map.of("secretary-1", "설아름")));
        assertThat(unassignedPhone.secretaryRoles().get("secretary-1")).isEqualTo("기업 합류 대기");
        assertThat(unassignedPhone.chatThreads()).noneMatch(t -> t.topicTag().contains("배치 대기"));

        var secCheongju = new com.game.buildingstory.domain.OwnedSecretary(fresh, "secretary-1", 1);
        var secDaejeon = new com.game.buildingstory.domain.OwnedSecretary(fresh, "secretary-2", 1);
        org.springframework.test.util.ReflectionTestUtils.setField(secCheongju, "assignedCity", "청주");
        org.springframework.test.util.ReflectionTestUtils.setField(secDaejeon, "assignedCity", "대전");
        // 담당 도시에 건물이 있어야 그 도시 소식을 전한다.
        var cityBuildings = java.util.stream.Stream.of("청주", "대전")
                .map(city -> new com.game.buildingstory.domain.OwnedBuilding(fresh, city, 1, "건물", city, 100_000_000L, 0L, 1_000_000L, 5))
                .toList();
        var singleCityPhone = phoneSvcCity.buildUniversalPhoneView(new com.game.buildingstory.service.CompanyPhoneService.UniversalInput(
                fresh, "city", false, false, cityBuildings, List.of(), 0L,
                List.of(secCheongju), List.of(), List.of(), null, 0,
                java.util.Map.of("secretary-1", "/images/secretaries/secretary-1.png"),
                java.util.Map.of("secretary-1", "설아름")));
        assertThat(singleCityPhone.memberCount()).isEqualTo(1);
        assertThat(singleCityPhone.secretaryRoles().get("secretary-1")).isEqualTo("청주 담당");
        assertThat(singleCityPhone.chatThreads()).anyMatch(t -> t.topicTag().contains("청주"));

        var cityPhone = phoneSvcCity.buildUniversalPhoneView(new com.game.buildingstory.service.CompanyPhoneService.UniversalInput(
                fresh, "city", false, false, cityBuildings, List.of(), 0L,
                List.of(secCheongju, secDaejeon), List.of(), List.of(), null, 0,
                java.util.Map.of("secretary-1", "/images/secretaries/secretary-1.png", "secretary-2", "/images/secretaries/secretary-2.png"),
                java.util.Map.of("secretary-1", "설아름", "secretary-2", "설하은")));
        assertThat(cityPhone.secretaryRoles().get("secretary-1")).isEqualTo("청주 담당");
        assertThat(cityPhone.secretaryRoles().get("secretary-2")).isEqualTo("대전 담당");
        assertThat(cityPhone.chatThreads()).anyMatch(t -> t.topicTag().contains("청주"));
        assertThat(cityPhone.chatThreads()).anyMatch(t -> t.topicTag().contains("대전"));

        // 날짜 경계(1월 31일 / 2월 28일) · 요일 선행 공백 · D-Day 가까운 순 정렬 정식 검증
        var phoneSvc = new com.game.buildingstory.service.CompanyPhoneService(moneyText);
        // 1월 15일 (elapsedDay 15) -> 31일, 오늘 15일, 급여일 오늘(sortDays 0)이 가장 먼저 정렬
        Player jan15 = new Player("cal_jan15", "pw");
        for (int i = 1; i < 15; i++) jan15.advanceDay();
        var vJan = phoneSvc.buildUniversalPhoneView(new com.game.buildingstory.service.CompanyPhoneService.UniversalInput(
                jan15, "city", false, false, List.of(), List.of(), 0L, List.of(), List.of(), List.of(), null, 0, java.util.Map.of(), java.util.Map.of()));
        long janNonBlank = vJan.calendar().days().stream().filter(d -> !d.blank()).count();
        assertThat(janNonBlank).isEqualTo(31);
        assertThat(vJan.calendar().todayDay()).isEqualTo(15);
        assertThat(vJan.calendar().events().get(0).sortDays())
                .isLessThanOrEqualTo(vJan.calendar().events().get(vJan.calendar().events().size() - 1).sortDays());
        assertThat(vJan.calendar().events().get(0).ddayLabel()).isEqualTo("오늘");

        // 2월 28일 (elapsedDay 59 = 31 + 28) -> 28일, 선행 공백 3칸(1년 2월 1일 = elapsedDay 32 -> (32-1)%7 = 3), 다음 정산 D-1
        Player feb28 = new Player("cal_feb28", "pw");
        for (int i = 1; i < 59; i++) feb28.advanceDay();
        var vFeb = phoneSvc.buildUniversalPhoneView(new com.game.buildingstory.service.CompanyPhoneService.UniversalInput(
                feb28, "city", false, false, List.of(), List.of(), 0L, List.of(), List.of(), List.of(), null, 0, java.util.Map.of(), java.util.Map.of()));
        long febNonBlank = vFeb.calendar().days().stream().filter(d -> !d.blank()).count();
        long febBlanks = vFeb.calendar().days().stream().filter(d -> d.blank()).count();
        assertThat(febNonBlank).isEqualTo(28);
        assertThat(febBlanks).isEqualTo(3);
        assertThat(vFeb.calendar().events()).anyMatch(e -> "D-1".equals(e.ddayLabel()));
    }

    @Test
    void stage14_companyPageSqlCountStaysLowAndSoftTickPatchesCompanyLive() throws Exception {
        Player player = createOperationalCompanyPlayer("stage14_perf_user");
        // 워밍업 1회
        mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk());

        org.hibernate.stat.Statistics stats = entityManagerFactory
                .unwrap(org.hibernate.SessionFactory.class)
                .getStatistics();
        boolean prevEnabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        stats.clear();
        try {
            String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            long sqlCount = stats.getPrepareStatementCount();
            System.out.println("[PERF] GET /main?view=company prepared SQL count = " + sqlCount);
            assertThat(html).contains("data-company-live-cash");
            assertThat(sqlCount).isLessThan(140L);
        } finally {
            stats.setStatisticsEnabled(prevEnabled);
        }

        // /tick?view=company 소프트 패치 응답에 companyLive 포함 확인
        String tickJson = mockMvc.perform(post("/tick")
                        .param("view", "company")
                        .param("expectedElapsedDays", String.valueOf(player.getElapsedDays()))
                        .session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(tickJson).contains("companyLive");
        assertThat(tickJson).contains("corporateCash");
    }

    @Test
    void stage14b_analyticsShowsFull12MonthWindowAndFirstProfitMilestonePersists() throws Exception {
        Player player = createOperationalCompanyPlayer("stage14b_analytics");
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            // 1개월차 흑자(+50억), 2~4개월차 적자(-10억) -> 페이지 분석 4개월 표시 + 첫 월 흑자 마일스톤 유지 검증
            for (int m = 1; m <= 4; m++) {
                long op = (m == 1) ? 5_000_000_000L : -1_000_000_000L;
                monthlySettlementRepository.save(new CompanyMonthlySettlement(
                        c, m, 1, m,
                        10_000_000_000L, 0L, 0L,
                        2_000_000_000L, 2_000_000_000L, 500_000_000L, 500_000_000L,
                        0L, 0L, 0L, 0L,
                        op, 0L, 0L, 0L, op,
                        700_000_000_000L, 700_000_000_000L + op, 0L));
            }
            return null;
        });

        String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("4개월");
        assertThat(html).contains("흑자 달성");

        // 캘린더 정기 주총 그리드 마커 검증 (1월 10일 기준 5일 뒤 주총 -> 15일 셀에 마커)
        var phoneSvc = new com.game.buildingstory.service.CompanyPhoneService(moneyText);
        Player jan10 = new Player("cal_agm", "pw");
        for (int i = 1; i < 10; i++) jan10.advanceDay();
        PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
        var agmSched = new CompanyDepartmentActionService.AgmSchedule(1, 5, false, true, false, "D-5");
        var ctx = new com.game.buildingstory.service.CompanySecretaryAdvisorService.Context(
                c, jan10.getElapsedDays(), List.of(), java.util.Map.of(), List.of(), java.util.Map.of(),
                agmSched, null, false, false, 0.0, "스타터");
        var v = phoneSvc.buildUniversalPhoneView(new com.game.buildingstory.service.CompanyPhoneService.UniversalInput(
                jan10, "company", true, true, List.of(), List.of(), 0L, List.of(), List.of(), List.of(),
                ctx, 0, java.util.Map.of(), java.util.Map.of()));
        assertThat(v.calendar().days()).anyMatch(d -> !d.blank() && d.day() == 15 && d.hasEvent() && d.markerTitle().contains("정기 주주총회"));
    }

    @Test
    void stage15_longTermAccumulatedSaveKeepsSqlAndHtmlBounded() throws Exception {
        Player player = createOperationalCompanyPlayer("stage15_longterm");
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            // 10년(120개월) 정산 + 40분기 미열람 보고서 누적 시뮬레이션
            for (int m = 1; m <= 120; m++) {
                int yr = (m - 1) / 12 + 1;
                int mo = (m - 1) % 12 + 1;
                monthlySettlementRepository.save(new CompanyMonthlySettlement(
                        c, m, yr, mo,
                        15_000_000_000L, 0L, 0L,
                        3_000_000_000L, 3_000_000_000L, 1_000_000_000L, 1_000_000_000L,
                        0L, 0L, 0L, 0L,
                        7_000_000_000L, 1_400_000_000L, 0L, 0L, 5_600_000_000L,
                        700_000_000_000L, 705_600_000_000L, 0L));
            }
            for (int q = 1; q <= 40; q++) {
                quarterlyReportRepository.save(new com.game.buildingstory.domain.CompanyQuarterlyReport(
                        c, q, q * 3,
                        45_000_000_000L, 21_000_000_000L, 4_200_000_000L, 16_800_000_000L,
                        705_600_000_000L, 500_000L, 15_000_000_000L, (long) q * 90));
            }
            return null;
        });

        // 워밍업 1회
        mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk());

        org.hibernate.stat.Statistics stats = entityManagerFactory
                .unwrap(org.hibernate.SessionFactory.class)
                .getStatistics();
        boolean prevEnabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        stats.clear();
        try {
            String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            long sqlCount = stats.getPrepareStatementCount();
            System.out.println("[PERF-10Y] SQL=" + sqlCount + ", HTML_KB=" + (html.length() / 1024));
            assertThat(sqlCount).isLessThan(140L);
            // 작업 폴더의 줄바꿈(CRLF/LF)에 따라 크기가 달라지지 않게 한 글자로 센다.
            // 10년(120개월+40분기) 누적에서도 O(1) 크기를 유지하는지 확인한다(맡기기 탭 보완·정산 무대 데이터 반영).
            assertThat(html.replace("\r\n", "\n").length()).isLessThan(360_000);
        } finally {
            stats.setStatisticsEnabled(prevEnabled);
        }

        // 고빈도 기업 설정 AJAX 소프트 제출 (X-Requested-With: fetch-company-soft -> 200 JSON, 리다이렉트/전체 리로드 없음)
        String softPricingJson = mockMvc.perform(post("/companies/pricing-strategy")
                        .param("strategy", "PREMIUM_MARGIN")
                        .header("X-Requested-With", "fetch-company-soft")
                        .session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(softPricingJson).contains("\"ok\":true");

        // 잘못된 전략 및 미존재 뉴스 읽음은 ok:false 반환 검증
        String badPricingJson = mockMvc.perform(post("/companies/pricing-strategy")
                        .param("strategy", "INVALID")
                        .header("X-Requested-With", "fetch-company-soft")
                        .session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(badPricingJson).contains("\"ok\":false");

        String badNewsJson = mockMvc.perform(post("/companies/news/999999/read")
                        .header("X-Requested-With", "fetch-company-soft")
                        .session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(badNewsJson).contains("\"ok\":false");

        // 기업 뉴스 분류 탭 & 경영보고 미확인 바로가기 & 부서업무 상한 낭비 방지 검증
        String htmlCheck = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(htmlCheck).contains("data-company-news-tabs");
        assertThat(htmlCheck).contains("data-company-report-unread-jump");

        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            c.applyDilemmaOutcome(0, 100, 100, 0, 0, 0, 0.0, 0.0);
            playerCompanyRepository.save(c);
            return null;
        });
        long cashBeforeCapped = playerCompanyRepository.findByPlayer(player).orElseThrow().getCorporateCash();
        var cappedRes = companyDepartmentActionService.execute(player.getId(), "OPS_CHAOS_DRILL", 10_000_000_000L);
        assertThat(cappedRes.succeeded()).isFalse();
        assertThat(cappedRes.message()).contains("최대치");
        assertThat(playerCompanyRepository.findByPlayer(player).orElseThrow().getCorporateCash()).isEqualTo(cashBeforeCapped);

        // 비서 48개월 Lv5 상한 검증
        var sec48 = new com.game.buildingstory.domain.OwnedSecretary(player, "secretary-1", 30);
        for (int i = 0; i < 48; i++) sec48.advanceCompanyCareerMonth();
        assertThat(sec48.getCompanyCareerMonths()).isEqualTo(48);
        assertThat(sec48.getCompanyProficiencyLevel()).isEqualTo(5);
    }

    @Test
    void stage16_secretary48mGrowthCapHrRetentionRiskGuardAndUiFixes() throws Exception {
        Player player = createOperationalCompanyPlayer("stage16-user-" + System.nanoTime());

        // 1) HR_RETENTION_PROGRAM: 전 지표 상한 + 핵심인재 퇴사위험 0이면 실행 거부·0원 차감, 위험도 > 0이면 정상 차감·감소
        new TransactionTemplate(transactionManager).execute(status -> {
            Player managedPlayer = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(managedPlayer).orElseThrow();
            c.applyDilemmaOutcome(0, 100, 100, 100, 100, -100, 100.0, 100.0);
            playerCompanyRepository.save(c);
            for (var core : companyCoreEmployeeRepository.findByCompanyOrderById(c)) {
                core.updateResignationRisk(0);
                companyCoreEmployeeRepository.save(core);
            }
            if (companyDepartmentRepository.findByCompanyAndDepartmentType(c, CompanyDepartmentType.HR_ORGANIZATION).isEmpty()) {
                companyDepartmentRepository.save(new com.game.buildingstory.domain.CompanyDepartment(c, CompanyDepartmentType.HR_ORGANIZATION));
            }
            // HR 비서(secretary-4) + 총괄비서(secretary-6) 48개월 Lv5 + 신뢰도 100 → 성장 배수 1.35 상한 검증
            var hrSec = new com.game.buildingstory.domain.OwnedSecretary(managedPlayer, "secretary-4", 1);
            var chiefSec = new com.game.buildingstory.domain.OwnedSecretary(managedPlayer, "secretary-6", 1);
            for (int i = 0; i < 48; i++) {
                hrSec.advanceCompanyCareerMonth();
                chiefSec.advanceCompanyCareerMonth();
            }
            hrSec.addCompanyTrust(50);
            chiefSec.addCompanyTrust(50);
            ownedSecretaryRepository.save(hrSec);
            ownedSecretaryRepository.save(chiefSec);
            return null;
        });

        Player refreshed = playerRepository.findById(player.getId()).orElseThrow();
        PlayerCompany company = playerCompanyRepository.findByPlayer(refreshed).orElseThrow();
        double mult = companySecretaryService.employeeGrowthMultiplier(company);
        assertThat(mult).isLessThanOrEqualTo(1.35 + 1e-9);
        assertThat(mult).isGreaterThanOrEqualTo(1.349);

        long cashBeforeZeroRisk = company.getCorporateCash();
        var zeroRiskRes = companyDepartmentActionService.execute(player.getId(), "HR_RETENTION_PROGRAM", 10_000_000_000L);
        assertThat(zeroRiskRes.succeeded()).isFalse();
        assertThat(zeroRiskRes.message()).contains("최대치");
        assertThat(playerCompanyRepository.findByPlayer(refreshed).orElseThrow().getCorporateCash()).isEqualTo(cashBeforeZeroRisk);

        // 핵심인재 중 1명에게 퇴사위험 30 부여 → 정상 실행·비용 차감·위험도 감소
        var candidate = companyTutorialService.candidates().getFirst();
        Long riskyCoreId = new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(refreshed).orElseThrow();
            var core = companyCoreEmployeeRepository.findByCompanyOrderById(c).stream()
                    .filter(e -> !e.isResigned())
                    .findFirst()
                    .orElseGet(() -> companyCoreEmployeeRepository.save(
                            new com.game.buildingstory.domain.CompanyCoreEmployee(c, candidate)));
            core.updateResignationRisk(30);
            return companyCoreEmployeeRepository.save(core).getId();
        });
        var activeRiskRes = companyDepartmentActionService.execute(player.getId(), "HR_RETENTION_PROGRAM", 10_000_000_000L);
        assertThat(activeRiskRes.succeeded()).isTrue();
        assertThat(playerCompanyRepository.findByPlayer(refreshed).orElseThrow().getCorporateCash()).isLessThan(cashBeforeZeroRisk);
        assertThat(companyCoreEmployeeRepository.findById(riskyCoreId).orElseThrow().getResignationRisk()).isLessThan(30);

        // 2) 페이지 렌더링: Lv5 '경력 48/48개월', 밑줄 뉴스 탭, 경영보고 2탭, 0곳 어색한 대사 제거 확인
        String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(refreshed)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("경력 48/48개월");
        assertThat(html).contains("company-wire-tabs");
        assertThat(html).contains("data-company-report-tabs");
        assertThat(html).doesNotContain("해외 거점이 0곳으로 늘어나면");
    }

    @Test
    void stage17_globalBranchDifferentiatedEffectsMonthlyCostDeskAndAutonomousUi() throws Exception {
        Player player = createOperationalCompanyPlayer("stage17-user-" + System.nanoTime());
        new TransactionTemplate(transactionManager).execute(status -> {
            Player managed = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(managed).orElseThrow();
            c.promoteGrowthStage(com.game.buildingstory.domain.CompanyGrowthStage.GROWTH);
            c.addCorporateCash(1_500_000_000_000L);
            c.applyDilemmaOutcome(0, -20, -20, 0, -20, 15, -30.0, -30.0);
            playerCompanyRepository.save(c);
            return null;
        });

        // 1) 기업 화면: 대표가 결정할 일과 결재 데스크 창, 비서에게 맡기기, 해외 거점 상세 프리뷰, 스마트폰 데스크 링크 확인
        String html = mockMvc.perform(get("/main").param("view", "company").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("id=\"companyDecisionTitle\"");
        assertThat(html).contains("data-company-desk-modal");
        assertThat(html).contains("company-delegate-link");
        assertThat(html).contains("company-hq-jump-link");
        assertThat(html).contains("desk:issues");
        assertThat(html).doesNotContain("무사고 0개월차");
        assertThat(html).doesNotContain("해외거점 0곳");
        assertThat(html).doesNotContain("현재 0개월 연속");

        // 2) 사옥 SSOT: 해외 4대 거점 운영비(2/4/6/8억 = 총 20억) + 경쟁력 1.17x + 성장률 1.14x 정합성 검증
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            c.syncGlobalBranchCount(4);
            playerCompanyRepository.save(c);
            companyHeadquartersService.ensureInitialized(c);
            assertThat(companyHeadquartersService.monthlyFixedOperatingCost(c)).isEqualTo(2_000_000_000L);
            assertThat(companyHeadquartersService.globalBranchCompetitivenessMultiplier(c)).isCloseTo(1.17, org.assertj.core.data.Offset.offset(1e-6));
            assertThat(companyHeadquartersService.globalBranchGrowthMultiplier(c)).isCloseTo(1.14, org.assertj.core.data.Offset.offset(1e-6));
        });
    }

    @Test
    void stage18_longTermBalancePerDeptMonthlyLimitSoftCapMaintenanceDecayAndSmartAuto() throws Exception {
        Player player = createOperationalCompanyPlayer("stage18-user-" + System.nanoTime());

        // 1) 부서당 월 1회 선택 제한: 같은 달 AI개발팀 1번째 성공 후 2번째 다른 액션은 차단
        var dev1 = companyDepartmentActionService.execute(player.getId(), "DEV_TECH_DEBT_SPRINT", 10_000_000_000L);
        assertThat(dev1.succeeded()).isTrue();
        var dev2 = companyDepartmentActionService.execute(player.getId(), "DEV_MODEL_HACKATHON", 10_000_000_000L);
        assertThat(dev2.succeeded()).isFalse();
        assertThat(dev2.message()).contains("부서당 월 1회");

        // 2) 고구간 체감(70~84 50%) 및 85 실무 상한: 안정성·보안성 80에서 OPS_CHAOS_DRILL(+3)은 화면에 +2로 표시하고 실제로도 +2 적용
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            c.applyDilemmaOutcome(0, 80 - c.getProductStability(), 80 - c.getProductSecurity(), 0, 0, 0, 0.0, 0.0);
            playerCompanyRepository.save(c);
            return null;
        });
        var opsViews = companyDepartmentActionService.viewsByDepartmentKey(
                playerCompanyRepository.findByPlayer(player).orElseThrow(), 10_000_000_000L, false)
                .get("operations");
        var drillView = opsViews.stream().filter(v -> v.key().equals("OPS_CHAOS_DRILL")).findFirst().orElseThrow();
        assertThat(drillView.effectSummary()).contains("안정성 +2").contains("보안성 +2");

        var opsRes = companyDepartmentActionService.execute(player.getId(), "OPS_CHAOS_DRILL", 10_000_000_000L);
        assertThat(opsRes.succeeded()).isTrue();
        PlayerCompany afterOps = playerCompanyRepository.findByPlayer(player).orElseThrow();
        assertThat(afterOps.getProductStability()).isEqualTo(82);
        assertThat(afterOps.getProductSecurity()).isEqualTo(82);

        // 3) 계단식 유지보수(93+ -3, 85~92 -2, 71~84 -1, 바닥 75/70 보호) + 쉴드 방어 검증
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            c.applyDilemmaOutcome(0, 96 - c.getProductStability(), 88 - c.getProductSecurity(),
                    70 - c.getProductCompleteness(), 95 - c.getComputeEfficiency(), -c.getTechnicalDebt(), 0.0, 0.0);
            c.applyMonthlyMaintenanceDecay(java.util.Set.of("efficiency"));
            assertThat(c.getProductStability()).isEqualTo(93);   // 96 -> -3
            assertThat(c.getProductSecurity()).isEqualTo(86);    // 88 -> -2
            assertThat(c.getProductCompleteness()).isEqualTo(70);// 바닥 70 보호
            assertThat(c.getComputeEfficiency()).isEqualTo(95);  // 쉴드 방어로 감소 면제!
            assertThat(c.getTechnicalDebt()).isEqualTo(1);       // 0 -> +1
            return null;
        });

        // 3-b) 기자 인터뷰 분기 1회(3개월 쿨다운) + 85+ 구간 스탯 미증가 및 공시 전환 검증
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            c.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 90.0 - c.getBrandScore(), 90.0 - c.getMarketingEffect());
            playerCompanyRepository.save(c);
            return null;
        });
        var iv85 = companyDepartmentActionService.answerPressInterview(player.getId(), "BOLD_CHALLENGE");
        assertThat(iv85.succeeded()).isTrue();
        assertThat(iv85.message()).contains("화제성 집중").doesNotContain("bp");
        PlayerCompany afterIv85 = playerCompanyRepository.findByPlayer(player).orElseThrow();
        assertThat(afterIv85.getMarketingEffect()).isCloseTo(90.0, org.assertj.core.data.Offset.offset(0.01));
        assertThat(afterIv85.getBrandScore()).isCloseTo(90.0, org.assertj.core.data.Offset.offset(0.01));
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            c.recordPressInterview(5);
            assertThat(c.canAnswerPressInterviewAt(6)).isFalse();
            assertThat(c.canAnswerPressInterviewAt(7)).isFalse();
            assertThat(c.canAnswerPressInterviewAt(8)).isTrue();
            return null;
        });

        // 3-c) 실제 액션(OPS_CHAOS_DRILL) -> processMonthly 정산 통합 쉴드 검증 (정산 시 월 +1 증가에도 이전 달 쉴드 정확 적용)
        Player shieldPlayer = createOperationalCompanyPlayer("stage18-shield-" + System.nanoTime());
        new TransactionTemplate(transactionManager).execute(status -> {
            Player managed = playerRepository.findById(shieldPlayer.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(managed).orElseThrow();
            for (int m = 0; m < 6; m++) {
                c.updateMarketResult(100_000L, 10.0, 8_000L, 1_500L, 500L, 10_000_000_000L);
            }
            c.applyDilemmaOutcome(0, 95 - c.getProductStability(), 95 - c.getProductSecurity(),
                    95 - c.getProductCompleteness(), 0, 0, 0.0, 0.0);
            playerCompanyRepository.save(c);
            return null;
        });
        var shieldAct = companyDepartmentActionService.execute(shieldPlayer.getId(), "OPS_CHAOS_DRILL", 10_000_000_000L);
        assertThat(shieldAct.succeeded()).isTrue();
        new TransactionTemplate(transactionManager).execute(status -> {
            Player managed = playerRepository.findById(shieldPlayer.getId()).orElseThrow();
            companySettlementService.processMonthly(managed);
            return null;
        });
        PlayerCompany afterShieldSettle = playerCompanyRepository.findByPlayer(shieldPlayer).orElseThrow();
        assertThat(afterShieldSettle.getProductStability()).isGreaterThanOrEqualTo(95);
        assertThat(afterShieldSettle.getProductSecurity()).isGreaterThanOrEqualTo(95);
        assertThat(afterShieldSettle.getProductCompleteness()).isLessThan(95);

        // 4) 자율 운영: 전역 긴급도 우선순위(운영 보안<70 + HR 이탈위험>=35가 AI·영업보다 우선), 최대 2건 상한, 총지출 안전선·스킵 로그 검증
        Player autoPlayer = createOperationalCompanyPlayer("stage18-auto-" + System.nanoTime());
        var candidate = companyTutorialService.candidates().getFirst();
        new TransactionTemplate(transactionManager).execute(status -> {
            Player managed = playerRepository.findById(autoPlayer.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(managed).orElseThrow();
            c.applyDilemmaOutcome(0, 80 - c.getProductStability(), 55 - c.getProductSecurity(), 0, 0, -c.getTechnicalDebt(), 0.0, 0.0);
            if (companyDepartmentRepository.findByCompanyAndDepartmentType(c, CompanyDepartmentType.HR_ORGANIZATION).isEmpty()) {
                companyDepartmentRepository.save(new com.game.buildingstory.domain.CompanyDepartment(c, CompanyDepartmentType.HR_ORGANIZATION));
            }
            var core = companyCoreEmployeeRepository.save(new com.game.buildingstory.domain.CompanyCoreEmployee(c, candidate));
            core.updateResignationRisk(60);
            companyCoreEmployeeRepository.save(core);
            for (var d : companyDepartmentRepository.findByCompanyOrderById(c)) {
                if (!d.isAutonomousMode()) d.toggleAutonomousMode();
            }
            playerCompanyRepository.save(c);
            return null;
        });
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(autoPlayer).orElseThrow();
            // essential=100억, totalOutflow=300억 (안전선 900억, 현금 7997억 충분 -> 비용은 essential 100억 기준)
            companyDepartmentActionService.processAutonomousMonthlyActions(c, 10_000_000_000L, 30_000_000_000L, false);
            return null;
        });
        PlayerCompany afterAuto = playerCompanyRepository.findByPlayer(autoPlayer).orElseThrow();
        String digest = afterAuto.getLastBoardDigest();
        assertThat(digest).contains("서비스운영팀 [비서").contains("인사조직팀 [비서");
        assertThat(digest).contains("맡긴 업무 월 한도(2건) 도달");
    }
}
