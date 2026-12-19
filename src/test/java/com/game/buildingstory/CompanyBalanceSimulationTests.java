package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyOrganizationSystem;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyFinanceService;
import com.game.buildingstory.service.CompanyInfrastructureService;
import com.game.buildingstory.service.CompanyMarketService;
import com.game.buildingstory.service.CompanySettlementService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.PlayerCompanyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 기업 컨텐츠 장기 밸런스 자동 시뮬레이션 테스트.
 * 1) 최소 출자금(1,500억) + 시리즈 투자 활용 시 18개월 생존성 실측
 * 2) 권장 출자금(8,000억) + 조직관리 시스템 단계별 operationsCapacity 확장 및 LARGE/GLOBAL 수용력 실측
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-balance-sim;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanyBalanceSimulationTests {

    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository playerCompanyRepository;
    @Autowired private CompanyDepartmentRepository companyDepartmentRepository;
    @Autowired private CompanyMonthlySettlementRepository monthlySettlementRepository;
    @Autowired private CompanyTutorialService companyTutorialService;
    @Autowired private CompanySettlementService companySettlementService;
    @Autowired private CompanyFinanceService companyFinanceService;
    @Autowired private CompanyInfrastructureService companyInfrastructureService;
    @Autowired private CompanyMarketService companyMarketService;
    @Autowired private PlatformTransactionManager transactionManager;

    private Player createLaunchedPlayer(String username, long investment) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            Player player = new Player(username, "pw-hash");
            player.completeSecretaryProfileSetup();
            player.completeStory();
            player.addCash(investment + 100_000_000_000L);
            player.unlockStockContent();
            player.unlockCompanyContent();
            player = playerRepository.save(player);

            long initialCash = investment - PlayerCompanyService.SECRETARY_TRAINING_COST;
            PlayerCompany company = playerCompanyRepository.save(new PlayerCompany(
                    player, "시뮬 AI", "시뮬 플랫폼",
                    investment, initialCash,
                    PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
            companyTutorialService.initializeCompany(player);
            companyDepartmentRepository.findByCompanyOrderById(company).forEach(dept -> {
                int foundingCount = switch (dept.getDepartmentType()) {
                    case AI_DEVELOPMENT -> 8;
                    case SALES_MARKETING -> 4;
                    case SERVICE_OPERATIONS -> 6;
                    default -> 0;
                };
                if (foundingCount > 0 && dept.getGeneralEmployeeCount() == 0) {
                    dept.assignFoundingWorkforce(foundingCount);
                    companyDepartmentRepository.save(dept);
                }
            });
            company.completeFoundingHire();
            company.startCommercialization();
            long monthlyComm = companyTutorialService.monthlyCommercializationCost(company);
            for (int i = 0; i < 4; i++) {
                company.advanceCommercializationMonth(monthlyComm);
            }
            company.launchFirstProduct();
            playerCompanyRepository.save(company);
            return player;
        });
    }

    @Test
    void simA_minInvestmentWithSeriesFundingSurvivesInitialValley() {
        Player player = createLaunchedPlayer("sim_min_1500", PlayerCompanyService.MINIMUM_INVESTMENT);

        // 시리즈 A 투자 유치 (성장형 VC)
        String seriesA = companyFinanceService.raiseSeriesFunding(player.getId(), "GROWTH_VC");
        assertThat(seriesA).contains("시리즈 A");

        long minCash = Long.MAX_VALUE;
        boolean suspended = false;
        int monthsSimulated = 12;

        for (int m = 1; m <= monthsSimulated; m++) {
            final int month = m;
            new TransactionTemplate(transactionManager).execute(status -> {
                Player p = playerRepository.findById(player.getId()).orElseThrow();
                // 30일 전진 후 월 정산 실행
                for (int d = 0; d < 30; d++) {
                    p.advanceDay();
                }
                playerRepository.save(p);
                PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
                // 5개월차에 클라우드 용량 부족 시 GROWTH 전환 + 시리즈 B 유치
                if (month == 5 && c.getCloudPlanType() == CompanyCloudPlan.STARTER) {
                    c.requestCloudPlan(CompanyCloudPlan.GROWTH);
                    playerCompanyRepository.save(c);
                }
                companySettlementService.processMonthly(p);
                return null;
            });
            if (m == 5) {
                companyFinanceService.raiseSeriesFunding(player.getId(), "TECH_VC");
            }
            PlayerCompany after = playerCompanyRepository.findByPlayer(player).orElseThrow();
            minCash = Math.min(minCash, after.getCorporateCash());
            if (after.isOperationsSuspended()) {
                suspended = true;
                break;
            }
        }

        PlayerCompany finalCompany = playerCompanyRepository.findByPlayer(player).orElseThrow();
        System.out.printf("=== SIM A (1500억+시리즈A/B, 12개월) === cash=%,d, minCash=%,d, users=%,d, mrr=%,d, suspended=%s%n",
                finalCompany.getCorporateCash(), minCash, finalCompany.getPaidUsers(),
                finalCompany.getMonthlyRecurringRevenue(), suspended);
        assertThat(suspended).isFalse();
        assertThat(finalCompany.getPaidUsers()).isGreaterThan(300_000L);
    }

    @Test
    void simB_operationsCapacityScalesPastLargeAndGlobalThresholds() {
        Player player = createLaunchedPlayer("sim_scale", PlayerCompanyService.RECOMMENDED_INVESTMENT);
        long[] measured = new TransactionTemplate(transactionManager).execute(status -> {
            Player p = playerRepository.findById(player.getId()).orElseThrow();
            PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
            CompanyDepartment ops = companyDepartmentRepository
                    .findByCompanyAndDepartmentType(c, CompanyDepartmentType.SERVICE_OPERATIONS).orElseThrow();
            ops.changeApprovedHeadcount(1000);
            ops.requestHires(900);
            ops.advanceHiringMonth();
            ops.advanceHiringMonth();
            companyDepartmentRepository.save(ops);
            long manualCap = companyInfrastructureService.snapshot(c).operationsCapacity();

            // 실제 조직관리 시스템 승급(MANUAL -> RECRUITING_PAYROLL -> INTEGRATED_HR -> ... -> INTELLIGENT)을 거쳐 실측
            c.addCorporateCash(100_000_000_000_000L);
            for (var target : java.util.List.of(
                    com.game.buildingstory.domain.CompanyOrganizationSystem.RECRUITING_PAYROLL,
                    com.game.buildingstory.domain.CompanyOrganizationSystem.INTEGRATED_HR)) {
                c.startOrganizationUpgrade(target, target.getConstructionCost(), 1, 1, 0, 0);
                while (c.getPendingOrganizationSystem() != null) {
                    c.advanceOrganizationUpgrade(0L, 1, 0);
                }
            }
            playerCompanyRepository.save(c);
            long integratedHrCap = companyInfrastructureService.snapshot(c).operationsCapacity();

            for (var target : java.util.List.of(
                    com.game.buildingstory.domain.CompanyOrganizationSystem.ENTERPRISE,
                    com.game.buildingstory.domain.CompanyOrganizationSystem.REGIONAL,
                    com.game.buildingstory.domain.CompanyOrganizationSystem.INTELLIGENT)) {
                c.startOrganizationUpgrade(target, target.getConstructionCost(), 1, 1, 0, 0);
                while (c.getPendingOrganizationSystem() != null) {
                    c.advanceOrganizationUpgrade(0L, 1, 0);
                }
            }
            playerCompanyRepository.save(c);
            long intelligentCap = companyInfrastructureService.snapshot(c).operationsCapacity();
            return new long[]{manualCap, integratedHrCap, intelligentCap};
        });

        System.out.printf("=== SIM B (운영 906명, 실제 조직 승급 실측) === MANUAL=%,d, INTEGRATED_HR=%,d, INTELLIGENT=%,d%n",
                measured[0], measured[1], measured[2]);
        assertThat(measured[0]).isGreaterThan(1_500_000L);
        assertThat(measured[1]).isGreaterThan(15_000_000L);   // LARGE(1,500만) 돌파
        assertThat(measured[2]).isGreaterThan(80_000_000L);   // GLOBAL(8,000만) 돌파
    }

    @Test
    void simC_twentyYearLongTermSurvivalWithGrowth135B() {
        Player player = createLaunchedPlayer("sim_20y_base", PlayerCompanyService.RECOMMENDED_INVESTMENT);
        // 현실적인 CEO 운영: 시리즈 A 유치 + 프리미엄 가격 + 주기적 모델 고도화 + 90% 포화 시 클라우드 전환
        companyFinanceService.raiseSeriesFunding(player.getId(), "TECH_VC");
        new TransactionTemplate(transactionManager).execute(status -> {
            PlayerCompany c = playerCompanyRepository.findByPlayer(player).orElseThrow();
            c.changePricingStrategy("PREMIUM_MARGIN");
            playerCompanyRepository.save(c);
            return null;
        });

        boolean suspended = false;
        long minCash = Long.MAX_VALUE;
        for (int m = 1; m <= 240; m++) {
            final int month = m;
            new TransactionTemplate(transactionManager).execute(status -> {
                Player p = playerRepository.findById(player.getId()).orElseThrow();
                for (int d = 0; d < 30; d++) {
                    p.advanceDay();
                }
                playerRepository.save(p);
                PlayerCompany c = playerCompanyRepository.findByPlayer(p).orElseThrow();
                if (c.getCloudPlanType() == CompanyCloudPlan.STARTER
                        && companyInfrastructureService.snapshot(c, p.getElapsedDays()).utilizationPercent() >= 90.0) {
                    c.requestCloudPlan(CompanyCloudPlan.GROWTH);
                }
                // 분기마다 R&D 제품 개선 반영(경쟁사 분기 성장 대응)
                if (month % 3 == 0) {
                    c.applyDilemmaOutcome(4, 1, 0, 1, 0, -1, 0.4, 0.0);
                }
                // 자연 퇴사로 인한 공석 보충 + 성장기 운영팀 증원 (현실적인 인력 유지)
                int opsTarget = c.getCloudPlanType() == CompanyCloudPlan.STARTER ? 10 : 35;
                for (CompanyDepartment d : companyDepartmentRepository.findByCompanyOrderById(c)) {
                    int target = switch (d.getDepartmentType()) {
                        case AI_DEVELOPMENT -> 12;
                        case SALES_MARKETING -> 8;
                        case SERVICE_OPERATIONS -> opsTarget;
                        default -> 0;
                    };
                    int gap = target - d.getGeneralEmployeeCount() - d.getPendingHireCount();
                    if (gap > 0) {
                        d.changeApprovedHeadcount(Math.max(d.getApprovedHeadcount(), target));
                        d.requestHires(Math.min(gap, 5));
                    }
                }
                playerCompanyRepository.save(c);
                companySettlementService.processMonthly(p);
                return null;
            });
            PlayerCompany after = playerCompanyRepository.findByPlayer(player).orElseThrow();
            minCash = Math.min(minCash, after.getCorporateCash());
            if (after.isOperationsSuspended()) {
                suspended = true;
                System.out.printf("=== SIM C SUSPENDED at M%d === cash=%,d, users=%,d, mrr=%,d%n",
                        m, after.getCorporateCash(), after.getPaidUsers(), after.getMonthlyRecurringRevenue());
                break;
            }
        }
        PlayerCompany finalCompany = playerCompanyRepository.findByPlayer(player).orElseThrow();
        System.out.printf("=== SIM C (20년/240개월, GROWTH 135억) === cash=%,d, minCash=%,d, users=%,d, mrr=%,d, suspended=%s%n",
                finalCompany.getCorporateCash(), minCash, finalCompany.getPaidUsers(), finalCompany.getMonthlyRecurringRevenue(), suspended);
        assertThat(suspended).isFalse();
        assertThat(minCash).isGreaterThan(0L);
        assertThat(finalCompany.getPaidUsers()).isGreaterThan(400_000L);
    }
}
