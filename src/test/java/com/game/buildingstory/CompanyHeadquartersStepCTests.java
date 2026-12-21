package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyBranchNegotiationType;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyOverseasRegion;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyHeadquartersRepository;
import com.game.buildingstory.repo.CompanyOverseasBranchRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyHeadquartersService;
import com.game.buildingstory.service.CompanyMarketService;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 2차 작업 Step C 회귀 테스트:
 * - 경쟁사 사옥 증축 · 해외 거점 진출 · 후발 협상 -1개월 단축 · 선발 주자 프리미엄
 * - 플레이어 추월 시 경쟁사 맞대응(분기 쿨다운) + 비서 1:1 톡 연동 + 사옥 탭 경쟁사 입주 태그 렌더
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hq-story-suite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanyHeadquartersStepCTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private OwnedSecretaryRepository secretaryRepository;
    @Autowired private CompanyCompetitorRepository competitorRepository;
    @Autowired private CompanyHeadquartersRepository hqRepository;
    @Autowired private CompanyOverseasBranchRepository branchRepository;
    @Autowired private CompanyHeadquartersService headquartersService;
    @Autowired private CompanyRivalDynamicsService rivalDynamicsService;
    @Autowired private CompanyMarketService marketService;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanySettlementService settlementService;
    @Autowired private PlatformTransactionManager txManager;

    private Player createTestCompany(String username) {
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
                    player, "라이벌AI", "오메가AI",
                    1_200_000_000_000L, 1_199_700_000_000L,
                    PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
            company.addCorporateCash(3_000_000_000_000L);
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
            company.promoteGrowthStage(CompanyGrowthStage.GROWTH);
            companyRepository.save(company);
            marketService.initializeMarket(company);
            return player;
        });
    }

    @Test
    void rivalExpansionLatecomerDiscountFirstMoverAndCounterReactionWork() throws Exception {
        Player p = createTestCompany("hq_stepc_p");

        // 18개월 진행 -> 모두AI(도쿄 M15+), 프론티어AI(실리콘밸리 M18+) 진출 + 본사 Lv.2 성장
        for (int m = 0; m < 18; m++) {
            new TransactionTemplate(txManager).executeWithoutResult(s -> {
                Player refreshed = playerRepository.findById(p.getId()).orElseThrow();
                int startMonth = GameCalendar.monthIndex(refreshed.getElapsedDays());
                while (GameCalendar.monthIndex(refreshed.getElapsedDays()) == startMonth) {
                    refreshed.advanceDay();
                }
                playerRepository.save(refreshed);
                settlementService.processMonthly(refreshed);
            });
        }

        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            assertThat(rivalDynamicsService.rivalNamesInRegion(c, CompanyOverseasRegion.TOKYO)).contains("모두AI");
            assertThat(rivalDynamicsService.rivalNamesInRegion(c, CompanyOverseasRegion.SILICON_VALLEY)).contains("프론티어AI");
            assertThat(rivalDynamicsService.isFirstMoverInRegion(c, CompanyOverseasRegion.SINGAPORE)).isTrue();
            var frontier = competitorRepository.findByCompanyOrderById(c).stream()
                    .filter(r -> "frontier".equals(r.getCompetitorKey())).findFirst().orElseThrow();
            assertThat(frontier.getHeadquartersLevel()).isGreaterThanOrEqualTo(2);
            assertThat(hqRepository.findByCompany(c).orElseThrow().getLastRivalAlertText()).isNotBlank();
        });

        // 후발 유치 우대: 모두AI가 이미 입주한 도쿄에 독자 진출(원래 3개월) -> 2개월로 단축!
        var negRes = headquartersService.startBranchNegotiation(
                p.getId(), CompanyOverseasRegion.TOKYO.name(), CompanyBranchNegotiationType.INDEPENDENT.name());
        assertThat(negRes.succeeded()).isTrue();
        assertThat(negRes.message()).contains("후발 유치 우대");

        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            var tokyo = branchRepository.findByCompanyAndRegion(c, CompanyOverseasRegion.TOKYO).orElseThrow();
            assertThat(tokyo.getNegotiationTotalMonths()).isEqualTo(2);
        });

        // 사옥 탭 UI에 경쟁사 입주 태그 + 후발 협상 기간 단축 안내 + 스마트폰 비서 1:1 톡 보고 렌더 확인
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());
        String htmlHq = mockMvc.perform(get("/main").param("view", "headquarters").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlHq).contains("경쟁사 입주: 모두AI", "경쟁사 입주: 프론티어AI", "선점 가능 ✨", "협상 2개월(후발 우대)", "hq-rival|");
    }

    @Test
    void rivalCounterReactionCapsAndAlertExpiryAreEnforced() {
        Player p = createTestCompany("hq_stepc_cap");
        new TransactionTemplate(txManager).executeWithoutResult(s -> {
            PlayerCompany c = companyRepository.findByPlayer(p).orElseThrow();
            var rivals = competitorRepository.findByCompanyOrderById(c);
            var frontier = rivals.stream().filter(r -> "frontier".equals(r.getCompetitorKey())).findFirst().orElseThrow();
            var popular = rivals.stream().filter(r -> "popular".equals(r.getCompetitorKey())).findFirst().orElseThrow();
            var trust = rivals.stream().filter(r -> "trust".equals(r.getCompetitorKey())).findFirst().orElseThrow();

            // 상한 직전 값에서 Capped 메서드 호출 시 결과값이 정확히 상한에 고정되는지 검증
            while (frontier.getBenchmark() < 2_595) {
                frontier.improveBenchmarkCapped(0.5, 2_595);
            }
            frontier.improveBenchmarkCapped(0.015, 2_600);
            assertThat(frontier.getBenchmark()).isEqualTo(2_600);

            popular.boostMarketingCapped(94.9 - popular.getMarketing(), 94.9);
            popular.boostMarketingCapped(2.5, 95.0);
            assertThat(popular.getMarketing()).isEqualTo(95.0);

            trust.improveSecurityCapped(94 - trust.getSecurity(), 94);
            trust.improveSecurityCapped(2, 95);
            assertThat(trust.getSecurity()).isEqualTo(95);

            // 3개월 이내 알림은 노출되고, 3개월 초과 과거 알림은 자동 만료
            var hq = headquartersService.ensureInitialized(c);
            hq.recordRivalAlert("최근 알림", c.getMarketMonthsProcessed());
            hqRepository.save(hq);
            assertThat(headquartersService.rivalAlertForPhone(c)).isNotNull();

            hq.recordRivalAlert("오래된 알림", c.getMarketMonthsProcessed() - 4);
            hqRepository.save(hq);
            assertThat(headquartersService.rivalAlertForPhone(c)).isNull();
        });
    }
}
