package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyBranchNegotiationType;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyOverseasBranch;
import com.game.buildingstory.domain.CompanyOverseasRegion;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyHeadquartersRepository;
import com.game.buildingstory.repo.CompanyOverseasBranchRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyHeadquartersEventCatalog;
import com.game.buildingstory.service.CompanyHeadquartersService;
import com.game.buildingstory.service.CompanySettlementService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.PlayerCompanyService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 2차 작업 Step B 통합 회귀 테스트:
 * 1) 해외지사 Lv.2~3 증축 + 표준->대형 부지 차액 확장 + 거점별 효과(도쿄·런던·싱가포르)
 * 2) 사옥 고유 이벤트 15종(발생 · 선택 처리 · 3개월 무페널티 자동 만료 · 스마트폰 1:1 톡 연동)
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hq-story-suite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanyHeadquartersStepBTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private OwnedSecretaryRepository secretaryRepository;
    @Autowired private CompanyHeadquartersRepository hqRepository;
    @Autowired private CompanyOverseasBranchRepository branchRepository;
    @Autowired private CompanyHeadquartersService headquartersService;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanySettlementService settlementService;
    @Autowired private PlatformTransactionManager txManager;

    private Player createGlobalCompany(String username) {
        return new TransactionTemplate(txManager).execute(status -> {
            Player player = new Player(username, "pw-hash");
            player.completeSecretaryProfileSetup();
            player.completeStory();
            player.addCash(2_000_000_000_000L);
            player.unlockStockContent();
            player.unlockCompanyContent();
            player = playerRepository.save(player);
            secretaryRepository.save(new OwnedSecretary(player, "secretary-6", 0));

            PlayerCompany company = companyRepository.save(new PlayerCompany(
                    player, "글로벌AI", "넥스트AI",
                    1_200_000_000_000L, 1_199_700_000_000L,
                    PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
            company.addCorporateCash(5_000_000_000_000L);
            tutorialService.initializeCompany(player);
            departmentRepository.findByCompanyOrderById(company).forEach(dept -> {
                int count = switch (dept.getDepartmentType()) {
                    case AI_DEVELOPMENT -> 20;
                    case SALES_MARKETING -> 12;
                    case SERVICE_OPERATIONS -> 16;
                    default -> 0;
                };
                if (count > 0 && dept.getGeneralEmployeeCount() == 0) {
                    dept.assignFoundingWorkforce(count);
                    departmentRepository.save(dept);
                }
            });
            company.completeFoundingHire();
            company.startCommercialization();
            long monthlyComm = tutorialService.monthlyCommercializationCost(company);
            for (int i = 0; i < 4; i++) {
                company.advanceCommercializationMonth(monthlyComm);
            }
            company.launchFirstProduct();
            company.promoteGrowthStage(CompanyGrowthStage.GLOBAL);
            companyRepository.save(company);
            return player;
        });
    }

    private void advanceOneCalendarMonth(long playerId) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            Player refreshed = playerRepository.findById(playerId).orElseThrow();
            int startMonth = GameCalendar.monthIndex(refreshed.getElapsedDays());
            while (GameCalendar.monthIndex(refreshed.getElapsedDays()) == startMonth) {
                refreshed.advanceDay();
            }
            playerRepository.save(refreshed);
            settlementService.processMonthly(refreshed);
        });
    }

    @Test
    void branchLv2AndLv3UpgradeAndPlotExpansionAndRegionEffects() {
        assertThat(CompanyHeadquartersEventCatalog.all()).hasSize(19);
        Player p = createGlobalCompany("hq_stepb_up");

        // 도쿄(표준 부지 Lv.1), 런던(대형 부지 Lv.1), 싱가포르(대형 부지 Lv.1) 준비
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            headquartersService.ensureInitialized(c);
            var tokyo = CompanyOverseasBranch.startNegotiation(c, CompanyOverseasRegion.TOKYO, CompanyBranchNegotiationType.INDEPENDENT);
            for (int i = 0; i < 3; i++) tokyo.advanceNegotiationMonth();
            tokyo.purchaseLandAndStartConstruction(false, CompanyOverseasRegion.TOKYO.baseLandCost(), CompanyOverseasRegion.TOKYO.constructionCost());
            for (int i = 0; i < 3; i++) tokyo.advanceConstructionMonth(0L);
            branchRepository.save(tokyo);

            branchRepository.save(CompanyOverseasBranch.migratedOperating(c, CompanyOverseasRegion.LONDON));
            branchRepository.save(CompanyOverseasBranch.migratedOperating(c, CompanyOverseasRegion.SINGAPORE));
        });

        // 도쿄 Lv.2 증축 착공 -> 3개월 완공
        assertThat(headquartersService.startBranchUpgrade(p.getId(), CompanyOverseasRegion.TOKYO.name()).succeeded()).isTrue();
        assertThat(headquartersService.startBranchUpgrade(p.getId(), CompanyOverseasRegion.LONDON.name()).succeeded()).isTrue();
        assertThat(headquartersService.startBranchUpgrade(p.getId(), CompanyOverseasRegion.SINGAPORE.name()).succeeded()).isTrue();
        for (int m = 0; m < 3; m++) advanceOneCalendarMonth(p.getId());

        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            assertThat(headquartersService.planMixSpeedMultiplier(c)).isCloseTo(1.06, org.assertj.core.data.Offset.offset(1e-6));
            assertThat(headquartersService.newBondInterestDiscountBps(c)).isEqualTo(40);
            assertThat(headquartersService.corporateTaxRateReductionPercent(c)).isEqualTo(1);
            assertThat(headquartersService.cloudDiscountBps(c)).isEqualTo(150);
        });

        // 도쿄는 표준 부지이므로 Lv.3 증축 차단 -> 차액 확장 후 Lv.3 증축 가능!
        var blockedLv3 = headquartersService.startBranchUpgrade(p.getId(), CompanyOverseasRegion.TOKYO.name());
        assertThat(blockedLv3.succeeded()).isFalse();
        assertThat(blockedLv3.message()).contains("대형 복합 부지");

        assertThat(headquartersService.expandBranchPlot(p.getId(), CompanyOverseasRegion.TOKYO.name()).succeeded()).isTrue();
        assertThat(headquartersService.startBranchUpgrade(p.getId(), CompanyOverseasRegion.TOKYO.name()).succeeded()).isTrue();
        for (int m = 0; m < 5; m++) advanceOneCalendarMonth(p.getId());

        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            assertThat(headquartersService.planMixSpeedMultiplier(c)).isCloseTo(1.12, org.assertj.core.data.Offset.offset(1e-6));
            assertThat(headquartersService.extraContractLimit(c)).isGreaterThanOrEqualTo(1);
        });
    }

    @Test
    void hqEventsTriggerResolveAndAutoExpireWithPhoneProactiveIntegration() throws Exception {
        Player p = createGlobalCompany("hq_stepb_ev");
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            headquartersService.ensureInitialized(c);
        });

        // 3개월 경과 -> 사옥 고유 이벤트 1건 자동 발생
        for (int m = 0; m < 3; m++) advanceOneCalendarMonth(p.getId());

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());
        String htmlHq = mockMvc.perform(get("/main").param("view", "headquarters").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlHq).contains("hq-event-banner", "/company/hq/events/resolve", "🏢 사옥 이벤트 확인 →");

        int activeEventId = new TransactionTemplate(txManager).execute(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            return hqRepository.findByCompany(c).orElseThrow().getActiveEventSeq();
        });
        assertThat(activeEventId).isGreaterThan(0);

        // P1 회귀: 잘못된 선택지("C") 및 만료된 이전 eventId 요청은 거부되고 활성 이벤트가 유지돼야 함
        var badChoice = headquartersService.resolveActiveEvent(p.getId(), "C", activeEventId);
        assertThat(badChoice.succeeded()).isFalse();
        var staleId = headquartersService.resolveActiveEvent(p.getId(), "A", activeEventId - 1);
        assertThat(staleId.succeeded()).isFalse();

        // P2 회귀: 고용협약 후 표준->대형 확장 총비용(24개월 공약비 포함)이 처음부터 대형/독자 대형보다 싸지는 역전이 없어야 함
        for (CompanyOverseasRegion r : CompanyOverseasRegion.values()) {
            long stdThenExpand24 = r.discountedLandCost(CompanyBranchNegotiationType.EMPLOYMENT_PACT, false)
                    + r.plotExpansionCost(CompanyBranchNegotiationType.EMPLOYMENT_PACT)
                    + r.employmentPactMonthlyFee(CompanyBranchNegotiationType.EMPLOYMENT_PACT, false) * 24L;
            long largeUpfront24 = r.discountedLandCost(CompanyBranchNegotiationType.EMPLOYMENT_PACT, true)
                    + r.employmentPactMonthlyFee(CompanyBranchNegotiationType.EMPLOYMENT_PACT, true) * 24L;
            long indepLarge = r.discountedLandCost(CompanyBranchNegotiationType.INDEPENDENT, true);
            assertThat(stdThenExpand24).isGreaterThan(largeUpfront24);
            assertThat(stdThenExpand24).isGreaterThan(indepLarge);
        }

        // 정상 eventId + 선택 B로 이벤트 처리 -> 클리어 확인
        mockMvc.perform(post("/company/hq/events/resolve")
                        .param("eventId", String.valueOf(activeEventId))
                        .param("choice", "B")
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main?view=headquarters"));

        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            assertThat(hqRepository.findByCompany(c).orElseThrow().hasActiveEvent()).isFalse();
        });

        // 다시 3개월 경과 -> 새 이벤트 발생 -> 응답하지 않고 3개월 경과 시 무페널티 자동 만료
        for (int m = 0; m < 3; m++) advanceOneCalendarMonth(p.getId());
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            assertThat(hqRepository.findByCompany(c).orElseThrow().hasActiveEvent()).isTrue();
        });
        for (int m = 0; m < 3; m++) advanceOneCalendarMonth(p.getId());
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            assertThat(hqRepository.findByCompany(c).orElseThrow().hasActiveEvent()).isFalse();
        });
    }
}
