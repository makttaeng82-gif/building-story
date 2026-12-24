package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyHeadquarters;
import com.game.buildingstory.domain.CompanyOrganizationSystem;
import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyHeadquartersRepository;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyGuidance.Action;
import com.game.buildingstory.service.CompanyGuidance.ActionType;
import com.game.buildingstory.service.CompanyGuidance.Bottleneck;
import com.game.buildingstory.web.MoneyText;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/** 같은 회사 상태를 모든 안내가 같은 말로 전하고, 예상 효과가 실제 정산 계산과 같은지 확인한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-guidance-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CompanyGuidanceTests {
    @Autowired private CompanyGuidanceService guidanceService;
    @Autowired private CompanyInfrastructureService infrastructureService;
    @Autowired private CompanyWorkforceService workforceService;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanySecretaryAdvisorService advisorService;
    @Autowired private CompanyPhoneService phoneService;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyHeadquartersRepository headquartersRepository;
    @Autowired private GameEventRepository gameEventRepository;
    @Autowired private MoneyText moneyText;
    @Autowired private MockMvc mockMvc;

    private Player player;
    private PlayerCompany company;

    @BeforeEach
    void launchCompany() {
        player = new Player("guidance_user", "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.unlockCompanyContent();
        player = playerRepository.save(player);
        company = companyRepository.save(new PlayerCompany(player, "안내 AI", "안내 플랫폼",
                800_000_000_000L, 799_700_000_000L,
                PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
        tutorialService.initializeCompany(player);
        company.completeFoundingHire();
        company.startCommercialization();
        for (int month = 0; month < 4; month++) {
            company.advanceCommercializationMonth(1_000_000_000L);
        }
        company.launchFirstProduct();
        departmentRepository.findByCompanyOrderById(company).stream()
                .filter(department -> department.getGeneralEmployeeCount() == 0)
                .forEach(department -> department.assignFoundingWorkforce(
                        department.getDepartmentType() == CompanyDepartmentType.SERVICE_OPERATIONS ? 5 : 10));
    }

    @Test
    void noMissedUsersBeforeFirstSettlement() {
        var flow = guide().flow();

        assertThat(flow.bottleneck()).isEqualTo(Bottleneck.NONE);
        assertThat(flow.missedUsers()).isZero();
    }

    @Test
    void cloudEffectMatchesTheRealCapacityCalculation() {
        hireOperationsAndSettle(60);
        long wanted = 900_000L;
        fillCapacity(wanted);
        var before = guide();
        long paidBefore = company.getPaidUsers();
        Action cloud = action(before, ActionType.CLOUD);

        assertThat(before.primary().key()).isEqualTo("CAPACITY");
        assertThat(before.flow().bottleneck()).isEqualTo(Bottleneck.CLOUD);
        assertThat(before.flow().missedUsers()).isEqualTo(wanted - paidBefore);
        assertThat(cloud.enabled()).isTrue();

        infrastructureService.requestCloudPlan(player.getId(), CompanyCloudPlan.valueOf(cloud.params().get("plan")));
        company.applyPendingCloudPlan();
        long realGain = infrastructureService.applyCapacity(company, wanted, 0, 0).total() - paidBefore;

        assertThat(cloud.effectText()).isEqualTo("이것만 하면 이용자 +" + String.format("%.1f만명", realGain / 10_000.0));
    }

    @Test
    void whenBothAreShortOneActionLeavesTheOtherAsNextStep() {
        hireOperationsAndSettle(30);
        long operationsCapacity = infrastructureService.snapshot(company).operationsCapacity();
        long wanted = Math.max(operationsCapacity, CompanyCloudPlan.STARTER.getCapacity()) + 600_000L;
        fillCapacity(wanted);

        assertThat(guide().flow().bottleneck()).isEqualTo(Bottleneck.BOTH);
        assertThat(guide().primary().actions()).hasSize(2).allMatch(Action::enabled);

        while (action(guide(), ActionType.CLOUD).enabled()) {
            company.requestCloudPlan(CompanyCloudPlan.valueOf(action(guide(), ActionType.CLOUD).params().get("plan")));
        }

        var afterCloud = guide();
        assertThat(action(afterCloud, ActionType.CLOUD).disabledReason()).contains("예약됨");
        assertThat(action(afterCloud, ActionType.HIRE).enabled()).isTrue();
        assertThat(action(afterCloud, ActionType.HIRE).effectText()).contains("이용자 +");
    }

    @Test
    void hireActionUsesTheRealMonthlyLimitAndFirstMonthCapacity() {
        fillCapacity(900_000L);
        Action hire = action(guide(), ActionType.HIRE);
        int count = Integer.parseInt(hire.params().get("count"));
        assertThat(count).isEqualTo(workforceService.remainingMonthlyHireLimit(company));
        int predicted = workforceService.capacityAfterHiring(company, operations(), count);

        assertThat(workforceService.quickHireGeneralResult(player.getId(),
                CompanyDepartmentType.valueOf(hire.params().get("departmentType")), count).succeeded()).isTrue();
        Action next = action(guide(), ActionType.HIRE);
        assertThat(next.enabled()).isFalse();
        assertThat(next.disabledReason()).contains("입사 예정").contains("한도");

        operations().advanceHiringMonth();
        assertThat(workforceService.monthlyCapacity(company, operations())).isEqualTo(predicted);
    }

    @Test
    void finishedStepsMakeRoomForTheNextIssue() {
        fillCapacity(900_000L);
        company.applyDilemmaOutcome(0, 0, 0, 0, 0, 20, 0.0, 0.0);
        assertThat(guide().primary().key()).isEqualTo("CAPACITY");

        while (action(guide(), ActionType.CLOUD).enabled()) {
            company.requestCloudPlan(CompanyCloudPlan.valueOf(action(guide(), ActionType.CLOUD).params().get("plan")));
        }
        int count = Integer.parseInt(action(guide(), ActionType.HIRE).params().get("count"));
        workforceService.quickHireGeneralResult(player.getId(), CompanyDepartmentType.SERVICE_OPERATIONS, count);

        assertThat(guide().primary().key()).isNotEqualTo("CAPACITY");
        assertThat(guide().issues().getLast().key()).isEqualTo("CAPACITY");
    }

    @Test
    void exhaustedStepsThatStillFallShortAreNotReportedAsSolved() {
        fillCapacity(900_000L);
        while (action(guide(), ActionType.CLOUD).enabled()) {
            company.requestCloudPlan(CompanyCloudPlan.valueOf(action(guide(), ActionType.CLOUD).params().get("plan")));
        }
        int count = Integer.parseInt(action(guide(), ActionType.HIRE).params().get("count"));
        workforceService.quickHireGeneralResult(player.getId(), CompanyDepartmentType.SERVICE_OPERATIONS, count);

        var capacity = capacityIssue(guide());
        assertThat(capacity.tone()).isEqualTo("warn");
        assertThat(capacity.title()).isEqualTo("예약한 증설로도 부족합니다");
        assertThat(capacity.reason()).contains("다음 달");
    }

    @Test
    void temporaryReserveIsNotCountedAsPermanentCapacity() {
        hireOperationsAndSettle(60);
        fillCapacity(900_000L);

        company.activateReserveComputeCapacity(10_000_000L, 1L, player.getElapsedDays() + 30);
        long operationsCapacity = infrastructureService.snapshot(company).operationsCapacity();
        fillCapacity(operationsCapacity * 2);

        assertThat(action(guide(), ActionType.CLOUD).enabled()).isTrue();
        assertThat(capacityIssue(guide()).note()).contains("임시 예비용량은 30일 뒤");
    }

    @Test
    void cloudUpgradeIsNotOfferedWhenOperationsStillBlockAfterHiring() {
        company.requestCloudPlan(CompanyCloudPlan.GROWTH);
        fillCapacity(5_000_000L);

        assertThat(action(guide(), ActionType.HIRE).enabled()).isTrue();
        assertThat(action(guide(), ActionType.CLOUD).enabled()).isFalse();
        assertThat(guide().primary().note()).doesNotContain("둘 다 하면");
    }

    @Test
    void largerPlanSaysItReplacesTheReservedPlan() {
        hireOperationsAndSettle(1_000);
        fillCapacity(5_000_000L);
        Action first = action(guide(), ActionType.CLOUD);
        CompanyCloudPlan reserved = CompanyCloudPlan.valueOf(first.params().get("plan"));
        company.requestCloudPlan(reserved);

        assertThat(first.timingText()).doesNotContain("대신함");
        assertThat(action(guide(), ActionType.CLOUD).timingText()).contains("'" + reserved.getDisplayName() + "' 예약을 대신함");
    }

    @Test
    void largestCloudPlanPointsToTheOwnNetwork() {
        company.requestCloudPlan(CompanyCloudPlan.GLOBAL);
        company.applyPendingCloudPlan();
        fillCapacity(5_000_000_000L);
        // 후반 회사처럼 운영팀 한도가 가장 큰 클라우드보다 높은 상태
        var infrastructure = mock(CompanyInfrastructureService.class);
        when(infrastructure.operationsCapacityAfterHiring(
                any(), anyInt())).thenReturn(10_000_000_000L);
        when(infrastructure.subscriberDemand(company)).thenReturn(company.getPaidUsers());
        var guidance = new CompanyGuidanceService(infrastructure, workforceService, moneyText).guide(company,
                infrastructureService.snapshot(company), departments(), loads(), 1L, false, false);

        assertThat(guidance.primary().actions()).anyMatch(item -> item.type() == ActionType.NAVIGATE
                && item.target().equals("compute:network") && item.enabled());
        assertThat(guidance.primary().note()).doesNotContain("둘 다 하면");
    }

    @Test
    void hiringWithoutAnyGainPointsToTheOrganizationSystem() {
        fillCapacity(900_000L);
        var operations = operations();
        operations.changeApprovedHeadcount(2_000_000);
        operations.requestHires(1_000_000);
        operations.advanceHiringMonth();
        operations.advanceHiringMonth();
        ReflectionTestUtils.setField(company, "organizationSystem",
                CompanyOrganizationSystem.INTELLIGENT);
        fillCapacity(5_000_000_000L);
        var workforce = mock(CompanyWorkforceService.class);
        when(workforce.remainingMonthlyHireLimit(company)).thenReturn(100);
        when(workforce.remainingOrganizationSlots(company)).thenReturn(100);
        var guidance = new CompanyGuidanceService(infrastructureService, workforce, moneyText).guide(company,
                infrastructureService.snapshot(company), departments(), loads(), 1L, false, false);

        assertThat(capacityIssue(guidance).actions()).noneMatch(item -> item.type() == ActionType.HIRE)
                .anyMatch(item -> item.title().equals("조직관리 시스템 높이기"));
    }

    /** 인사조직팀이 채용을 늦추면 무엇을 늘려야 하는지 말해 준다. */
    @Test
    void slowHiringNamesTheHrTeamWhenItIsTheLimit() {
        ReflectionTestUtils.setField(company, "organizationSystem", CompanyOrganizationSystem.RECRUITING_PAYROLL);
        fillCapacity(900_000L);
        assertThat(capacityIssue(guide()).note()).doesNotContain("인사조직팀");

        var hr = new CompanyDepartment(company, CompanyDepartmentType.HR_ORGANIZATION);
        hr.assignFoundingWorkforce(5);
        departmentRepository.saveAndFlush(hr);
        int spare = workforceService.departmentLoad(company, CompanyDepartmentType.HR_ORGANIZATION).availableCapacity();
        ReflectionTestUtils.setField(hr, "allocatedMajorWorkload", spare - 3);
        assertThat(workforceService.remainingMonthlyHireLimit(company)).isEqualTo(3);
        assertThat(capacityIssue(guide()).note()).contains("한 달에 3명까지만", "인사조직팀을 늘리면");

        ReflectionTestUtils.setField(hr, "allocatedMajorWorkload", spare);
        assertThat(capacityIssue(guide()).actions()).anyMatch(item -> item.title().equals("인사조직팀 늘리기")
                && item.enabled() && item.target().equals("hr:org") && item.effectText().contains("옮기세요"));
    }

    @Test
    void fullOrganizationPointsToTheOrganizationUpgrade() {
        fillCapacity(900_000L);
        var sales = departments().stream()
                .filter(item -> item.getDepartmentType() == CompanyDepartmentType.SALES_MARKETING).findFirst().orElseThrow();
        int slots = workforceService.remainingOrganizationSlots(company);
        sales.changeApprovedHeadcount(sales.getGeneralEmployeeCount() + slots);
        sales.requestHires(slots);

        assertThat(guide().primary().actions()).anyMatch(item -> item.type() == ActionType.NAVIGATE
                && item.target().equals("hr:org") && item.enabled());
    }

    @Test
    void pageSecretaryAndPhoneNameTheSameBottleneck() {
        fillCapacity(900_000L);
        var infra = infrastructureService.snapshot(company);
        var guidance = guide();
        assertThat(infra.operationsBottlenecked()).isTrue();

        var context = new CompanySecretaryAdvisorService.Context(company, player.getElapsedDays(), departments(),
                loads(), List.of(), Map.of(), null, null, false, false, infra.utilizationPercent(), "스타터",
                infra.operationsBottlenecked(), 1L, guidance.flow());
        var phone = phoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "company", true, true, List.of(), List.of(), 0L, List.of(),
                List.of(), List.of(), context, 0, Map.of(), Map.of()));

        assertThat(guidance.primary().actions().getFirst().type()).isEqualTo(ActionType.HIRE);
        assertThat(phone.diagnosisTarget()).isEqualTo("operations");
        for (String view : List.of("executive", "sales", "operations")) {
            assertThat(advisorService.bubblesForKey(view, context))
                    .anyMatch(bubble -> bubble.badge().startsWith("운영팀 한도"))
                    .noneMatch(bubble -> bubble.badge().startsWith("클라우드"));
        }
    }

    @Test
    void phonePutsCapacityBeforeHeadquartersEventEvenWithoutADilemma() {
        var headquarters = headquartersRepository.save(new CompanyHeadquarters(company));
        String code = CompanyHeadquartersEventCatalog.all().getFirst().code();
        headquarters.activateEvent(code, "HQ", 3);

        assertThat(phoneNextAction()).isEqualTo("HQ_EVENT");
        fillCapacity(900_000L);
        assertThat(phoneNextAction()).isEqualTo("COMPANY_CLOUD_BOTTLENECK");
    }

    private String phoneNextAction() {
        var infra = infrastructureService.snapshot(company);
        var context = new CompanySecretaryAdvisorService.Context(company, player.getElapsedDays(), departments(),
                loads(), List.of(), Map.of(), null, null, false, false, infra.utilizationPercent(), "스타터",
                infra.operationsBottlenecked(), 1L, guide().flow());
        return phoneService.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "company", true, true, List.of(), List.of(), 0L, List.of(),
                List.of(), List.of(), context, 0, Map.of(), Map.of())).nextActionCode();
    }

    @Test
    void lowUsageNeverReportsOperationsAsBottleneck() {
        company.updateMarketResult(1_000_000L, 1.0, 10_000L, 0, 0, 200_000_000L);

        assertThat(infrastructureService.snapshot(company).operationsBottlenecked()).isFalse();
        assertThat(guide().flow().limited()).isFalse();
        assertThat(guide().issues()).noneMatch(issue -> "CAPACITY".equals(issue.key()));
    }

    @Test
    void foundationProposalOpensTheCompanyScreen() throws Exception {
        GameEvent event = gameEventRepository.save(new GameEvent(player, "foundation_test", "AI 기업 설립 제안", "본문",
                "AI 기업 설립 제안", CompanyAccessService.FOUNDATION_UNLOCK_EFFECT, "설립 준비하기"));

        mockMvc.perform(post("/events/" + event.getId() + "/complete")
                        .sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andExpect(redirectedUrl("/main?view=company"));
    }

    private void hireOperationsAndSettle(int count) {
        var operations = operations();
        operations.changeApprovedHeadcount(operations.getGeneralEmployeeCount() + count);
        operations.requestHires(count);
        operations.advanceHiringMonth();
        operations.advanceHiringMonth();
    }

    private void fillCapacity(long wanted) {
        var accepted = infrastructureService.applyCapacity(company, wanted, 0, 0);
        company.updateMarketResult(wanted * 10, 10.0, accepted.normal(), 0, 0, accepted.normal() * 20_000L);
    }

    private CompanyGuidance guide() {
        return guidanceService.guide(company, infrastructureService.snapshot(company), departments(), loads(),
                1L, false, false);
    }

    private CompanyGuidance.Issue capacityIssue(CompanyGuidance guidance) {
        return guidance.issues().stream().filter(issue -> "CAPACITY".equals(issue.key())).findFirst().orElseThrow();
    }

    private Action action(CompanyGuidance guidance, ActionType type) {
        return guidance.primary().actions().stream().filter(item -> item.type() == type).findFirst().orElseThrow();
    }

    private List<CompanyDepartment> departments() {
        return departmentRepository.findByCompanyOrderById(company);
    }

    private Map<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> loads() {
        return departments().stream().collect(java.util.stream.Collectors.toMap(
                CompanyDepartment::getDepartmentType, item -> workforceService.departmentLoad(company, item)));
    }

    private CompanyDepartment operations() {
        return departmentRepository.findByCompanyAndDepartmentType(
                company, CompanyDepartmentType.SERVICE_OPERATIONS).orElseThrow();
    }
}
