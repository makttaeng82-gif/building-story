package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyBranchNegotiationType;
import com.game.buildingstory.domain.CompanyBranchStatus;
import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyHeadquartersTier;
import com.game.buildingstory.domain.CompanyOverseasRegion;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyHeadquartersRepository;
import com.game.buildingstory.repo.CompanyOverseasBranchRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyHeadquartersService;
import com.game.buildingstory.service.CompanyInfrastructureService;
import com.game.buildingstory.service.CompanyMarketService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 2차 작업 Step A 회귀 및 180개월 장기 밸런스 검증 테스트.
 * 1) 기존 globalBranchCount 세이브 무손실 이관(대형부지, EV 소급 미가산, 월 운영비 동결)
 * 2) 본사 Lv.1->Lv.2 분할 증축 + 해외지사 자유 순서 3단계 설립 + /main?view=headquarters 5채 UI 렌더
 * 3) 사옥 미투자 vs 본사+해외지사 균형 투자 180개월 비교 실측
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hq-story-suite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanyHeadquartersStepATests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyHeadquartersRepository hqRepository;
    @Autowired private CompanyOverseasBranchRepository branchRepository;
    @Autowired private CompanyHeadquartersService headquartersService;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanySettlementService settlementService;
    @Autowired private CompanyInfrastructureService infrastructureService;
    @Autowired private CompanyMarketService marketService;
    @Autowired private PlatformTransactionManager txManager;

    private Player createLaunchedCompany(String username, long investment) {
        return new TransactionTemplate(txManager).execute(status -> {
            Player player = new Player(username, "pw-hash");
            player.completeSecretaryProfileSetup();
            player.completeStory();
            player.addCash(investment + 100_000_000_000L);
            player.unlockStockContent();
            player.unlockCompanyContent();
            player = playerRepository.save(player);

            long initialCash = investment - PlayerCompanyService.SECRETARY_TRAINING_COST;
            PlayerCompany company = companyRepository.save(new PlayerCompany(
                    player, "사옥AI", "알파클라우드",
                    investment, initialCash,
                    PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
            tutorialService.initializeCompany(player);
            departmentRepository.findByCompanyOrderById(company).forEach(dept -> {
                int count = switch (dept.getDepartmentType()) {
                    case AI_DEVELOPMENT -> 10;
                    case SALES_MARKETING -> 6;
                    case SERVICE_OPERATIONS -> 8;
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
            companyRepository.save(company);
            return player;
        });
    }

    @Test
    void legacySaveMigrationAndHqUpgradeAndFreeOrderBranch3StageAndHeadquartersView() throws Exception {
        // 1) 기존 세이브 globalBranchCount=2 무손실 이관 검증
        Player legacyPlayer = createLaunchedCompany("hq_legacy_p", PlayerCompanyService.RECOMMENDED_INVESTMENT);
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(legacyPlayer).orElseThrow();
            c.expandGlobalBranch();
            c.expandGlobalBranch();
            companyRepository.save(c);
            headquartersService.ensureInitialized(c);
            var rows = branchRepository.findByCompanyOrderById(c);
            assertThat(rows).hasSize(2);
            assertThat(rows).allSatisfy(b -> {
                assertThat(b.isOperating()).isTrue();
                assertThat(b.isLargePlot()).isTrue();
                assertThat(b.isMigratedLegacy()).isTrue();
                assertThat(b.isOpeningBonusApplied()).isTrue();
            });
            assertThat(headquartersService.valuationAssetContribution(c)).isEqualTo(0L); // EV 소급 급등 방지
            assertThat(headquartersService.monthlyFixedOperatingCost(c)).isEqualTo(600_000_000L); // 2억+4억 동결
        });

        // 2) 신규 유저: 본사 Lv.1 -> Lv.2 분할 증축 + 자유 순서(실리콘밸리 먼저!) 3단계 설립 + /main?view=headquarters 렌더
        Player p = createLaunchedCompany("hq_flow_p", PlayerCompanyService.RECOMMENDED_INVESTMENT);
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            c.promoteGrowthStage(CompanyGrowthStage.GROWTH);
            companyRepository.save(c);
        });

        // 본사 Lv.2 착공
        var upRes = headquartersService.startHqUpgrade(p.getId());
        assertThat(upRes.succeeded()).isTrue();

        var construction = headquartersService.ongoingConstruction(p.getId(), "HQ");
        assertThat(construction.name()).isEqualTo("테헤란로 독립 사옥");
        assertThat(construction.upfront()).isEqualTo(6_000_000_000L);
        assertThat(construction.months()).isEqualTo(3);

        // 자유 순서: 도쿄 없이 실리콘밸리 먼저 고용 확대 협약 시작!
        var negRes = headquartersService.startBranchNegotiation(
                p.getId(), CompanyOverseasRegion.SILICON_VALLEY.name(), CompanyBranchNegotiationType.EMPLOYMENT_PACT.name());
        assertThat(negRes.succeeded()).isTrue();

        // /main?view=headquarters 5채 UI 정상 렌더 + 구형 API 차단 + 일시정지 복귀 + 대형부지 공약비 20개월 교차 확인
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());
        String htmlHq = mockMvc.perform(get("/main").param("view", "headquarters").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlHq).contains("사옥AI 사옥 · 글로벌 거점", "스타트업 본사", "도쿄 지사", "실리콘밸리 지사", "런던 지사", "싱가포르 허브");
        assertThat(htmlHq).contains("data-company-theme-option=\"light\"");

        // 구형 POST /companies/global-branch/expand 차단 -> /main?view=headquarters 리다이렉트
        mockMvc.perform(post("/companies/global-branch/expand").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main?view=headquarters"));

        // 사옥 탭에서 일시정지 전환 시 /main?view=headquarters로 복귀
        mockMvc.perform(post("/pause/toggle").param("redirectView", "headquarters").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main?view=headquarters"));
        mockMvc.perform(post("/pause/toggle").param("redirectView", "headquarters").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main?view=headquarters"));

        // 대형부지 고용협약 24개월 공약비 > 대형부지 할인액 (20개월 교차 보장)
        long largeDiscount = CompanyOverseasRegion.TOKYO.baseLandCost() * 135L / 100L * 30L / 100L;
        long largeMonthlyFee = CompanyOverseasRegion.TOKYO.employmentPactMonthlyFee(CompanyBranchNegotiationType.EMPLOYMENT_PACT, true);
        assertThat(largeMonthlyFee * 20L).isEqualTo(largeDiscount);
        assertThat(largeMonthlyFee * 24L).isGreaterThan(largeDiscount);

        // 2개월 정산 -> 실리콘밸리 협상 완료(LAND_READY)
        for (int m = 0; m < 2; m++) {
            advanceOneCalendarMonth(p.getId());
        }
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            var sv = branchRepository.findByCompanyAndRegion(c, CompanyOverseasRegion.SILICON_VALLEY).orElseThrow();
            assertThat(sv.getStatus()).isEqualTo(CompanyBranchStatus.LAND_READY);
        });

        // 2~3단계: 대형 부지 매입 + 착공
        var buildRes = headquartersService.purchaseLandAndStartConstruction(
                p.getId(), CompanyOverseasRegion.SILICON_VALLEY.name(), true);
        assertThat(buildRes.succeeded()).isTrue();
        assertThat(headquartersService.ongoingConstruction(p.getId(), CompanyOverseasRegion.SILICON_VALLEY.name()).monthly()).isPositive();
        assertThat(headquartersService.ongoingConstruction(p.getId(), "HQ").months()).isEqualTo(1);

        // 추가 4개월 정산 -> 본사 Lv.2 완공 + 실리콘밸리 완공(OPERATING)
        for (int m = 0; m < 4; m++) {
            advanceOneCalendarMonth(p.getId());
        }
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            var hq = hqRepository.findByCompany(c).orElseThrow();
            assertThat(hq.getTier()).isEqualTo(CompanyHeadquartersTier.LV2);
            assertThat(c.getHeadquartersMovedElapsedDay()).isNotNull();
            assertThat(headquartersService.cloudDiscountPercent(c)).isEqualTo(2);
            assertThat(headquartersService.officeBenefitPercent(c)).isEqualTo(18);
            assertThat(headquartersService.valuationAssetContribution(c)).isGreaterThan(0L);

            var sv = branchRepository.findByCompanyAndRegion(c, CompanyOverseasRegion.SILICON_VALLEY).orElseThrow();
            assertThat(sv.isOperating()).isTrue();
            assertThat(sv.getEmploymentPactMonthsRemaining()).isEqualTo(24);
            assertThat(c.getGlobalBranchCount()).isEqualTo(1);
            assertThat(headquartersService.globalBranchCompetitivenessMultiplier(c)).isCloseTo(1.05, org.assertj.core.data.Offset.offset(1e-6));
        });

        // 완공 장면은 완공된 순서대로 한 번씩만 나온다.
        for (String[] opening : new String[][]{{"HQ:2", "테헤란로 독립 사옥"}, {"SILICON_VALLEY:1", "실리콘밸리 지사"}}) {
            for (String view : new String[]{"headquarters", "company"}) {
                assertThat(mainHtml(session, view)).contains("data-code=\"" + opening[0] + "\"", "data-name=\"" + opening[1] + "\"");
            }
            mockMvc.perform(post("/company/hq/openings/read").param("code", "TOKYO:1").session(session))
                    .andExpect(jsonPath("$.read").value(false));
            mockMvc.perform(post("/company/hq/openings/read").param("code", opening[0]).session(session))
                    .andExpect(jsonPath("$.read").value(true));
        }
        assertThat(mainHtml(session, "headquarters")).doesNotContain("data-kind=\"OPEN\"");
    }

    private String mainHtml(MockHttpSession session, String view) throws Exception {
        return mockMvc.perform(get("/main").param("view", view).session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    void balanceSimulation180Months_noHqVsBalancedHqAndBranches() {
        Player pBase = createLaunchedCompany("hq_sim_base", PlayerCompanyService.RECOMMENDED_INVESTMENT);
        Player pHq = createLaunchedCompany("hq_sim_invest", PlayerCompanyService.RECOMMENDED_INVESTMENT);

        int[] checkpoints = {36, 60, 120, 180};
        for (int m = 1; m <= 180; m++) {
            final int month = m;
            advanceOneSimMonth(pBase.getId(), month, false);
            advanceOneSimMonth(pHq.getId(), month, true);
            for (int cp : checkpoints) {
                if (month == cp) {
                    logSimSnapshot("BASE", cp, pBase.getId());
                    logSimSnapshot("HQ+BR", cp, pHq.getId());
                }
            }
        }

        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany cBase = companyRepository.findByPlayer(pBase).orElseThrow();
            PlayerCompany cHq = companyRepository.findByPlayer(pHq).orElseThrow();
            assertThat(cHq.isOperationsSuspended()).isFalse();
            assertThat(cHq.getMarketShare()).isLessThan(55.0); // 경쟁사 압살 방지
            assertThat(cHq.getMonthlyRecurringRevenue()).isGreaterThan(cBase.getMonthlyRecurringRevenue());
        });
    }

    private void advanceOneCalendarMonth(long playerId) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            Player refreshed = playerRepository.findById(playerId).orElseThrow();
            int startMonth = com.game.buildingstory.domain.GameCalendar.monthIndex(refreshed.getElapsedDays());
            while (com.game.buildingstory.domain.GameCalendar.monthIndex(refreshed.getElapsedDays()) == startMonth) {
                refreshed.advanceDay();
            }
            playerRepository.save(refreshed);
            settlementService.processMonthly(refreshed);
        });
    }

    private void advanceOneSimMonth(long playerId, int month, boolean investHq) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            Player p = playerRepository.findById(playerId).orElseThrow();
            int startMonth = com.game.buildingstory.domain.GameCalendar.monthIndex(p.getElapsedDays());
            while (com.game.buildingstory.domain.GameCalendar.monthIndex(p.getElapsedDays()) == startMonth) {
                p.advanceDay();
            }
            playerRepository.save(p);
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            // 정상 성장 모사: 분기마다 제품 벤치마크·완성도·안정성·마케팅 점진 개선 (양 시나리오 동일 조건)
            if (month % 3 == 0 && !c.isOperationsSuspended()) {
                c.applyDilemmaOutcome(45, 3, 2, 3, 2, -2, 2.5, 4.0);
                departmentRepository.findByCompanyOrderById(c).forEach(dept -> {
                    if (dept.getDepartmentType() == CompanyDepartmentType.SERVICE_OPERATIONS
                            && dept.getGeneralEmployeeCount() < 600) {
                        dept.transferInGeneralEmployees(8);
                        departmentRepository.save(dept);
                    }
                });
            }
            // 클라우드 수요 증가에 맞춰 단계 업그레이드
            long users = c.getPaidUsers();
            if (users > 350_000L && c.getCloudPlanType() == CompanyCloudPlan.STARTER) c.requestCloudPlan(CompanyCloudPlan.GROWTH);
            else if (users > 1_500_000L && c.getCloudPlanType() == CompanyCloudPlan.GROWTH) c.requestCloudPlan(CompanyCloudPlan.SCALE);
            else if (users > 8_000_000L && c.getCloudPlanType() == CompanyCloudPlan.SCALE) c.requestCloudPlan(CompanyCloudPlan.ENTERPRISE);
            else if (users > 40_000_000L && c.getCloudPlanType() == CompanyCloudPlan.ENTERPRISE) c.requestCloudPlan(CompanyCloudPlan.HYPERSCALE);

            if (investHq && !c.isOperationsSuspended()) {
                var hq = headquartersService.ensureInitialized(c);
                var next = hq.getTier().next();
                if (next != null && !hq.isUnderConstruction()
                        && c.getGrowthStage().ordinal() >= next.getRequiredStage().ordinal()
                        && c.getCorporateCash() >= next.upfrontPayment() * 3L) {
                    headquartersService.startHqUpgrade(playerId);
                }
                for (CompanyOverseasRegion r : CompanyOverseasRegion.values()) {
                    var opt = branchRepository.findByCompanyAndRegion(c, r);
                    if (opt.isEmpty() && c.getGrowthStage().ordinal() >= r.getRequiredStage().ordinal()
                            && c.getCorporateCash() >= r.getStandardTotalCost() * 2L) {
                        headquartersService.startBranchNegotiation(playerId, r.name(), CompanyBranchNegotiationType.INDEPENDENT.name());
                    } else if (opt.isPresent() && opt.get().getStatus() == CompanyBranchStatus.LAND_READY) {
                        headquartersService.purchaseLandAndStartConstruction(playerId, r.name(), true);
                    }
                }
            }
            settlementService.processMonthly(p);
        });
    }

    private void logSimSnapshot(String label, int month, long playerId) {
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            Player p = playerRepository.findById(playerId).orElseThrow();
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            var hqTier = headquartersService.headquartersTier(c);
            System.out.printf("[HQ-SIM %s M%d] stage=%s hq=Lv.%d br=%d share=%.2f%% mrr=%d억 cash=%d억 suspended=%s%n",
                    label, month, c.getGrowthStage().name(), hqTier.getLevel(), c.getGlobalBranchCount(),
                    c.getMarketShare(), c.getMonthlyRecurringRevenue() / 100_000_000L,
                    c.getCorporateCash() / 100_000_000L, c.isOperationsSuspended());
        });
    }
}
