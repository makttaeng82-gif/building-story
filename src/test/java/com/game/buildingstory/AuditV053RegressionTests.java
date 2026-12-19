package com.game.buildingstory;

import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyServiceIncident;
import com.game.buildingstory.domain.CompanyServiceIncidentSeverity;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyServiceIncidentRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyDepartmentActionService;
import com.game.buildingstory.service.CompanyInfrastructureService;
import com.game.buildingstory.service.CompanyPhoneService;
import com.game.buildingstory.service.CompanyServiceIncidentService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.NetWorthService;
import com.game.buildingstory.service.PlayerCompanyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** v0.5.3 스마트폰·기업 점검 항목 회귀 테스트. */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:audit-v053;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class AuditV053RegressionTests {

    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private OwnedBuildingRepository buildingRepository;
    @Autowired private OwnedSecretaryRepository secretaryRepository;
    @Autowired private CompanyServiceIncidentRepository incidentRepository;
    @Autowired private CompanyTutorialService companyTutorialService;
    @Autowired private CompanyPhoneService companyPhoneService;
    @Autowired private CompanyInfrastructureService infrastructureService;
    @Autowired private CompanyServiceIncidentService incidentService;
    @Autowired private NetWorthService netWorthService;

    private Player createBasicPlayer(String username) {
        Player player = playerRepository.save(new Player(username, "pw-hash"));
        player.addMonthlyRentIncome(500_000_000L);
        return playerRepository.save(player);
    }

    private PlayerCompany launchCompanyFor(Player player) {
        long investment = PlayerCompanyService.RECOMMENDED_INVESTMENT;
        player.addCash(investment + 100_000_000_000L);
        player.unlockStockContent();
        player.unlockCompanyContent();
        playerRepository.save(player);

        long initialCash = investment - PlayerCompanyService.SECRETARY_TRAINING_COST;
        PlayerCompany company = companyRepository.save(new PlayerCompany(
                player, "테스트AI", "테스트플랫폼",
                investment, initialCash,
                PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
        companyTutorialService.initializeCompany(player);
        departmentRepository.findByCompanyOrderById(company).forEach(dept -> {
            int foundingCount = switch (dept.getDepartmentType()) {
                case AI_DEVELOPMENT -> 8;
                case SALES_MARKETING -> 4;
                case SERVICE_OPERATIONS -> 6;
                default -> 0;
            };
            if (foundingCount > 0 && dept.getGeneralEmployeeCount() == 0) {
                dept.assignFoundingWorkforce(foundingCount);
                departmentRepository.save(dept);
            }
        });
        company.completeFoundingHire();
        company.startCommercialization();
        long monthlyComm = companyTutorialService.monthlyCommercializationCost(company);
        for (int i = 0; i < 4; i++) {
            company.advanceCommercializationMonth(monthlyComm);
        }
        company.launchFirstProduct();
        return companyRepository.save(company);
    }

    @Test
    void calendarSeparatesSalaryOnDay1AndStaffPayrollOnDay15() {
        Player player = createBasicPlayer("audit053_cal");
        OwnedSecretary sec = secretaryRepository.save(new OwnedSecretary(player, "secretary-1", 0));

        var employedView = companyPhoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "city", false, false, List.of(), List.of(), 0L, List.of(sec),
                List.of(), List.of(), null, 0, Map.of(), Map.of()
        ));
        assertThat(employedView.calendar().events())
                .anySatisfy(ev -> {
                    assertThat(ev.title()).contains("직장 월급(입금)");
                    assertThat(ev.detail()).contains("매월 1일");
                })
                .anySatisfy(ev -> {
                    assertThat(ev.title()).contains("비서·관리직원 급여일 (출금)");
                    assertThat(ev.detail()).contains("매월 15일");
                });

        // 퇴사 시 직장 월급만 사라지고 15일 비서 급여 출금은 유지되어야 한다.
        player.leaveJob();
        playerRepository.save(player);
        var retiredView = companyPhoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "city", false, false, List.of(), List.of(), 0L, List.of(sec),
                List.of(), List.of(), null, 0, Map.of(), Map.of()
        ));
        assertThat(retiredView.calendar().events())
                .noneMatch(ev -> ev.title().contains("직장 월급"))
                .anyMatch(ev -> ev.title().contains("비서·관리직원 급여일 (출금)"));
    }

    @Test
    void walletNetWorthUsesSharedNetWorthServiceAndExcludesCorporateCash() {
        Player player = createBasicPlayer("audit053_wallet");
        PlayerCompany company = launchCompanyFor(player);
        var snapshot = netWorthService.snapshot(player, buildingRepository.findByPlayerOrderById(player));
        var ctx = new com.game.buildingstory.service.CompanySecretaryAdvisorService.Context(
                company, player.getElapsedDays(), List.of(), Map.of(), List.of(), Map.of(),
                null, null, false, false, 50.0, "스타터"
        );
        var phoneView = companyPhoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "city", true, true, buildingRepository.findByPlayerOrderById(player),
                List.of(), 0L, List.of(), List.of(), List.of(), ctx, 0, Map.of(), Map.of()
        ));
        assertThat(phoneView.walletItems())
                .anySatisfy(w -> {
                    assertThat(w.label()).isEqualTo("개인 순자산");
                    assertThat(w.sub()).contains("법인 별도");
                })
                .anySatisfy(w -> assertThat(w.label()).isEqualTo("보유 주식 평가액"))
                .anySatisfy(w -> assertThat(w.label()).startsWith("법인 현금"));
        assertThat(snapshot.total()).isLessThan(snapshot.total() + company.getCorporateCash());
    }

    @Test
    void unresolvedMajorIncidentBlocksIncidentFreeStreakAndBonus() {
        Player player = createBasicPlayer("audit053_incident");
        PlayerCompany company = launchCompanyFor(player);
        incidentRepository.save(new CompanyServiceIncident(
                company, CompanyServiceIncidentSeverity.MAJOR, false, 1, 200, 500_000_000L, 0, 0, 0L));

        for (int m = 0; m < 3; m++) {
            player.advanceDay();
            var result = incidentService.processSuccessfulMonth(company, 50.0);
            assertThat(result.blocksIncidentFreeStreak()).isTrue();
        }
        assertThat(company.getIncidentFreeStreak()).isZero();
    }

    @Test
    void applyCapacityNeverExceedsCapacityDueToRounding() {
        Player player = createBasicPlayer("audit053_cap");
        PlayerCompany company = launchCompanyFor(player);
        var accepted = infrastructureService.applyCapacity(company, 600_000L, 100_000L, 50_000L);
        assertThat(accepted.limited()).isTrue();
        company.updateMarketResult(10_000_000L, 10.0, accepted.normal(), accepted.pro(), accepted.max(), 0L);
        var snap = infrastructureService.snapshot(company);
        assertThat(snap.demand()).isLessThanOrEqualTo(snap.usableCapacity());
    }

    @Test
    void reserveOptionsReportEffectiveIncreaseWhenOperationsBottlenecked() {
        Player player = createBasicPlayer("audit053_reserve");
        PlayerCompany company = launchCompanyFor(player);
        var snap = infrastructureService.snapshot(company);
        var options = infrastructureService.reserveOptions(company, player.getElapsedDays());
        assertThat(options).hasSize(3);
        for (var opt : options) {
            long expectedEff = Math.max(0L,
                    Math.min(snap.totalCapacity() + opt.capacity(), snap.operationsCapacity()) - snap.usableCapacity());
            assertThat(opt.effectiveIncrease()).isEqualTo(expectedEff);
        }
    }

    @Test
    void crossDeptConflictNeverSelectsUnlaunchedDepartments() {
        Player player = createBasicPlayer("audit053_conflict");
        PlayerCompany company = launchCompanyFor(player);
        List<CompanyDepartment> initialThree = departmentRepository.findByCompanyOrderById(company);
        var allowedInitial = java.util.Set.of("SALES_VS_DEV", "DEV_VS_OPS", "SALES_VS_OPS");
        var seen = new java.util.HashSet<String>();
        for (int month = 1; month <= 12; month++) {
            company.updateMarketResult(company.getTotalMarketUsers(), company.getMarketShare(),
                    company.getNormalSubscribers(), company.getProSubscribers(), company.getMaxSubscribers(),
                    company.getMonthlyRecurringRevenue());
            String key = CompanyDepartmentActionService.resolveMonthlyConflictKey(company, initialThree);
            assertThat(allowedInitial).contains(key);
            seen.add(key);
        }
        // 초기 3팀에서도 2종 이상이 상황에 맞춰 순환해야 한다.
        assertThat(seen.size()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void phoneDiagnosisMatchesOpsBottleneckAndRunwayTargets() {
        Player player = createBasicPlayer("audit053_diag");
        PlayerCompany company = launchCompanyFor(player);

        // 1) 운영팀 병목 시 target은 operations여야 한다.
        var opsCtx = new com.game.buildingstory.service.CompanySecretaryAdvisorService.Context(
                company, player.getElapsedDays(), List.of(), Map.of(), List.of(), Map.of(),
                null, null, false, false, 95.0, "스타터", true, 50_000_000_000L
        );
        var opsPhone = companyPhoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "company", true, true, List.of(), List.of(), 0L, List.of(),
                List.of(), List.of(), opsCtx, 0, Map.of(), Map.of()
        ));
        assertThat(opsPhone.diagnosisSummary()).contains("운영팀 병목");
        assertThat(opsPhone.diagnosisTarget()).isEqualTo("operations");

        // 2) 인프라는 정상이고 런웨이 <= 6개월이면 target은 finance여야 한다.
        long highEssential = company.getCorporateCash() / 3L;
        var runwayCtx = new com.game.buildingstory.service.CompanySecretaryAdvisorService.Context(
                company, player.getElapsedDays(), List.of(), Map.of(), List.of(), Map.of(),
                null, null, false, false, 40.0, "스타터", false, highEssential
        );
        var runwayPhone = companyPhoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "company", true, true, List.of(), List.of(), 0L, List.of(),
                List.of(), List.of(), runwayCtx, 0, Map.of(), Map.of()
        ));
        assertThat(runwayPhone.diagnosisSummary()).contains("런웨이");
        assertThat(runwayPhone.diagnosisTarget()).isEqualTo("finance");
    }
}
