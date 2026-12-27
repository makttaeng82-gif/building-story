package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCoreEmployee;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCoreEmployeeRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:dept-action-tradeoff;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CompanyDepartmentActionTradeoffTests {
    private static final long MONTHLY_COST = 10_000_000_000L;

    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyCoreEmployeeRepository coreEmployeeRepository;
    @Autowired private CompanyMonthlySettlementRepository monthlySettlementRepository;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanyWorkforceService workforceService;
    @Autowired private CompanyDepartmentActionService actionService;

    private Player player;
    private PlayerCompany company;

    @BeforeEach
    void launchCompany() {
        player = new Player("tradeoff-" + System.nanoTime(), "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.addCash(1_500_000_000_000L);
        player.unlockStockContent();
        player.unlockCompanyContent();
        player = playerRepository.save(player);
        company = companyRepository.save(new PlayerCompany(
                player, "대가 AI", "대가 플랫폼", 800_000_000_000L, 799_700_000_000L,
                PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
        tutorialService.initializeCompany(player);
        company.completeFoundingHire();
        company.startCommercialization();
        for (int i = 0; i < 4; i++) {
            company.advanceCommercializationMonth(1_000_000_000L);
        }
        company.launchFirstProduct();
        departmentRepository.save(new CompanyDepartment(company, CompanyDepartmentType.HR_ORGANIZATION));
    }

    @Test
    void retentionProgramLowersTheRiskForThreeSettlements() {
        CompanyCoreEmployee treated = underpaidEmployee();
        workforceService.processWorkforceMonth(company);
        int naturalRisk = treated.getResignationRisk();
        assertThat(naturalRisk).isGreaterThanOrEqualTo(18);

        assertThat(actionService.execute(player.getId(), "HR_RETENTION_PROGRAM", MONTHLY_COST).succeeded()).isTrue();
        assertThat(treated.getResignationRisk()).isEqualTo(naturalRisk - 18);

        for (int month = 1; month <= 3; month++) {
            workforceService.processWorkforceMonth(company);
            assertThat(treated.getResignationRisk()).as("%d번째 정산", month).isEqualTo(naturalRisk - 18);
        }
        workforceService.processWorkforceMonth(company);
        assertThat(treated.getResignationRisk()).isEqualTo(naturalRisk);
    }

    @Test
    void repeatedRiskChangesExpireSeparately() {
        CompanyCoreEmployee employee = underpaidEmployee();
        employee.adjustResignationRisk(-6);
        employee.advanceResignationRiskAdjustment();
        employee.adjustResignationRisk(3);
        assertThat(employee.getResignationRiskAdjustment()).isEqualTo(-3);

        employee.advanceResignationRiskAdjustment();
        assertThat(employee.getResignationRiskAdjustment()).isEqualTo(-3);
        employee.advanceResignationRiskAdjustment();
        assertThat(employee.getResignationRiskAdjustment()).isEqualTo(3);
        employee.advanceResignationRiskAdjustment();
        assertThat(employee.getResignationRiskAdjustment()).isZero();
    }

    @Test
    void retentionProgramPreventsTheQuarterlyResignationNotice() {
        monthlySettlementRepository.save(new CompanyMonthlySettlement(
                company, 1, 1, 2, 0L, 0L, 0L, 10_000_000_000L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                -10_000_000_000L, 0L, 0L, 0L, -10_000_000_000L, 30_000_000_000L, 20_000_000_000L, 0L));
        departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.AI_DEVELOPMENT)
                .orElseThrow().assignFoundingWorkforce(8);
        CompanyCoreEmployee untreated = unhappyEmployee(0);
        workforceService.processWorkforceMonth(company);
        assertThat(untreated.getResignationRisk()).isGreaterThanOrEqualTo(80);
        assertThat(untreated.getResignationNoticeMonths()).isEqualTo(1);

        CompanyCoreEmployee treated = unhappyEmployee(1);
        assertThat(actionService.execute(player.getId(), "HR_RETENTION_PROGRAM", MONTHLY_COST).succeeded()).isTrue();
        workforceService.processWorkforceMonth(company);
        assertThat(treated.getResignationRisk()).isLessThan(80);
        assertThat(treated.getResignationNoticeMonths()).isZero();
    }

    @Test
    void everyActionShowsWhatItGainsAndWhatItCosts() {
        departmentRepository.save(new CompanyDepartment(company, CompanyDepartmentType.STRATEGY_FINANCE));
        var actions = actionService.viewsByDepartmentKey(company, MONTHLY_COST, false).values().stream()
                .flatMap(List::stream).toList();

        assertThat(actions).hasSize(11).allSatisfy(action -> {
            assertThat(action.gains()).as(action.title()).isNotEmpty();
            assertThat(action.losses()).as(action.title()).isNotEmpty();
            assertThat(action.effectSummary()).contains("얻는 것: ").contains("\n잃는 것: ");
        });
    }

    @Test
    void executingAnActionPaysTheCostShownOnTheCard() {
        setStats(70, 60, 10, 50.0, 40.0);
        var view = view("sales", "SALES_COMPETITOR_SWITCH");
        assertThat(view.losses()).extracting(change -> change.label() + " " + change.value())
                .containsExactly("보안성 60 → 58");

        var result = actionService.execute(player.getId(), "SALES_COMPETITOR_SWITCH", MONTHLY_COST);

        assertThat(result.succeeded()).isTrue();
        assertThat(result.message()).endsWith("보안성 -2");
        assertThat(company.getProductSecurity()).isEqualTo(58);
        assertThat(company.getMarketingEffect()).isEqualTo(45.0);
    }

    @Test
    void actionIsBlockedWhenTheCostCannotBePaid() {
        setStats(30, 31, 36, 30.5, 40.0);
        long cash = company.getCorporateCash();

        assertBlocked("operations", "OPS_INFERENCE_TUNING", "안정성이 30 아래로");
        assertBlocked("sales", "SALES_COMPETITOR_SWITCH", "보안성이 30 아래로");
        assertBlocked("sales", "SALES_CONVERSION_DRIVE", "브랜드가 30 아래로");
        setStats(60, 60, 36, 50.0, 40.0);
        assertBlocked("development", "DEV_MODEL_HACKATHON", "기술부채가 40을 넘어");
        assertThat(company.getCorporateCash()).isEqualTo(cash);

        setStats(60, 32, 35, 50.0, 40.0);
        assertThat(view("sales", "SALES_COMPETITOR_SWITCH").available()).isTrue();
        assertThat(view("development", "DEV_MODEL_HACKATHON").available()).isTrue();
        assertThat(actionService.execute(player.getId(), "OPS_CHAOS_DRILL", MONTHLY_COST).succeeded()).isTrue();
    }

    @Test
    void marketingCostNeverBlocksAndStopsAtZero() {
        setStats(60, 60, 20, 50.0, 1.5);
        assertThat(view("development", "DEV_TECH_DEBT_SPRINT").losses().getFirst().value()).isEqualTo("1.5 → 0");
        assertThat(actionService.execute(player.getId(), "DEV_TECH_DEBT_SPRINT", MONTHLY_COST).succeeded()).isTrue();
        assertThat(company.getMarketingEffect()).isZero();
    }

    @Test
    void autonomousDepartmentSkipsTheBlockedActionAndPicksAnother() {
        setStats(80, 31, 10, 60.0, 40.0);
        ReflectionTestUtils.setField(company, "productCompleteness", 60);
        departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.SALES_MARKETING)
                .orElseThrow().toggleAutonomousMode();

        actionService.processAutonomousMonthlyActions(company, MONTHLY_COST, false);

        assertThat(company.getLastBoardDigest()).contains("유료전환 집중 프로모션 완료").doesNotContain("스위칭");
        var result = CompanyDelegationResult.decode(company.getLastDelegationResult());
        assertThat(result.month()).isEqualTo(company.getPlayer().getMonth());
        assertThat(result.entries().get(CompanyDepartmentType.SALES_MARKETING).title()).isEqualTo("유료전환 집중 프로모션");
        assertThat(result.entries().get(CompanyDepartmentType.SALES_MARKETING).detail()).isNotBlank().doesNotContain("완료");
        assertThat(company.getProductSecurity()).isEqualTo(31);
    }

    @Test
    void autonomousSalesDoesNotSpendBrandWhileBrandIsLow() {
        setStats(30, 31, 10, 50.0, 40.0);
        departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.SALES_MARKETING)
                .orElseThrow().toggleAutonomousMode();

        actionService.processAutonomousMonthlyActions(company, MONTHLY_COST, false);

        assertThat(company.getLastBoardDigest()).contains("대가로 낼 수치가 부족해 보류");
        assertThat(CompanyDelegationResult.decode(company.getLastDelegationResult()).entries().get(CompanyDepartmentType.SALES_MARKETING).outcome())
                .isEqualTo(CompanyDelegationResult.Outcome.TRADEOFF);
        assertThat(company.getBrandScore()).isEqualTo(50.0);
    }

    @Test
    void autonomousDepartmentPicksTheCheaperActionWhenCashIsTight() {
        setStats(30, 80, 10, 60.0, 40.0);
        ReflectionTestUtils.setField(company, "productCompleteness", 60);
        departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.HR_ORGANIZATION)
                .orElseThrow().toggleAutonomousMode();
        long workshop = 800_000_000L;
        long retention = 500_000_000L;
        ReflectionTestUtils.setField(company, "corporateCash", 30_000_000_000L + (workshop + retention) / 2);

        actionService.processAutonomousMonthlyActions(company, 10_000_000_000L, false);

        var entry = CompanyDelegationResult.decode(company.getLastDelegationResult()).entries().get(CompanyDepartmentType.HR_ORGANIZATION);
        assertThat(entry.title()).isEqualTo("핵심인재 처우·문화 리프레시");
        assertThat(entry.spentAmount()).isEqualTo(retention);
    }

    @Test
    void calmDepartmentsTakeTurnsButUrgentOnesComeFirst() {
        ReflectionTestUtils.setField(company, "corporateCash", 9_000_000_000_000L);
        departmentRepository.save(new CompanyDepartment(company, CompanyDepartmentType.STRATEGY_FINANCE));
        departmentRepository.findByCompanyOrderById(company).stream()
                .filter(department -> !department.isAutonomousMode()).forEach(CompanyDepartment::toggleAutonomousMode);
        java.util.Set<CompanyDepartmentType> ran = java.util.EnumSet.noneOf(CompanyDepartmentType.class);
        for (int month = 1; month <= 3; month++) {
            setStats(80, 75, 10, 70.0, 40.0);
            ReflectionTestUtils.setField(company, "productCompleteness", 60);
            ReflectionTestUtils.setField(company, "marketMonthsProcessed", month);
            ran.addAll(delegatedDepartments());
        }
        assertThat(ran).hasSize(5);

        for (int month = 4; month <= 5; month++) {
            setStats(30, 75, 10, 70.0, 40.0);
            ReflectionTestUtils.setField(company, "marketMonthsProcessed", month);
            assertThat(delegatedDepartments()).contains(CompanyDepartmentType.SERVICE_OPERATIONS);
        }
    }

    private List<CompanyDepartmentType> delegatedDepartments() {
        actionService.processAutonomousMonthlyActions(company, MONTHLY_COST, false);
        return CompanyDelegationResult.decode(company.getLastDelegationResult()).entries().entrySet().stream()
                .filter(entry -> entry.getValue().ran()).map(java.util.Map.Entry::getKey).toList();
    }

    private void assertBlocked(String department, String key, String reason) {
        var view = view(department, key);
        assertThat(view.available()).isFalse();
        assertThat(view.statusText()).isEqualTo("실행 불가");
        assertThat(view.blockReason()).startsWith(reason);
        var result = actionService.execute(player.getId(), key, MONTHLY_COST);
        assertThat(result.succeeded()).isFalse();
        assertThat(result.message()).startsWith(reason);
    }

    private CompanyDepartmentActionService.DepartmentActionView view(String department, String key) {
        return actionService.viewsByDepartmentKey(company, MONTHLY_COST, false).get(department).stream()
                .filter(action -> action.key().equals(key)).findFirst().orElseThrow();
    }

    private void setStats(int stability, int security, int technicalDebt, double brand, double marketing) {
        ReflectionTestUtils.setField(company, "productStability", stability);
        ReflectionTestUtils.setField(company, "productSecurity", security);
        ReflectionTestUtils.setField(company, "technicalDebt", technicalDebt);
        ReflectionTestUtils.setField(company, "brandScore", brand);
        ReflectionTestUtils.setField(company, "marketingEffect", marketing);
    }

    /** 낮은 연봉, 두 달 넘는 과부하, 부족한 현금이 겹쳐 분기 평가 때 퇴사를 통보할 인재. */
    private CompanyCoreEmployee unhappyEmployee(int candidate) {
        CompanyCoreEmployee employee = coreEmployeeRepository.save(
                new CompanyCoreEmployee(company, tutorialService.candidates().stream()
                        .filter(item -> item.departmentType() == CompanyDepartmentType.AI_DEVELOPMENT)
                        .skip(candidate).findFirst().orElseThrow()));
        ReflectionTestUtils.setField(employee, "expectedAnnualSalary", employee.getAnnualSalary() * 2);
        ReflectionTestUtils.setField(employee, "organizationFit", 60);
        ReflectionTestUtils.setField(employee, "consecutiveOverloadMonths", 3);
        ReflectionTestUtils.setField(company, "technicalDebt", 2_000);
        ReflectionTestUtils.setField(company, "corporateCash", 20_000_000_000L);
        ReflectionTestUtils.setField(company, "marketMonthsProcessed", 3);
        return employee;
    }

    private CompanyCoreEmployee underpaidEmployee() {
        CompanyCoreEmployee employee = coreEmployeeRepository.save(
                new CompanyCoreEmployee(company, tutorialService.candidates().getFirst()));
        ReflectionTestUtils.setField(employee, "expectedAnnualSalary", employee.getAnnualSalary() * 2);
        return employee;
    }
}
