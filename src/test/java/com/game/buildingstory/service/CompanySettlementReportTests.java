package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.CompanyMonthlySettlement.Change;
import com.game.buildingstory.domain.CompanyMonthlySettlement.ChangeState;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 정산 결과 카드가 말하는 "내 결정 효과"가 실제 정산 결과와 맞는지 확인한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-settlement-report-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CompanySettlementReportTests {
    @Autowired private CompanySettlementService settlementService;
    @Autowired private CompanyInfrastructureService infrastructureService;
    @Autowired private CompanyWorkforceService workforceService;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyMonthlySettlementRepository monthlyRepository;

    @Autowired private MockMvc mockMvc;

    private Player player;
    private PlayerCompany company;

    @BeforeEach
    void launchCompany() {
        player = new Player("report_user", "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.unlockCompanyContent();
        player = playerRepository.save(player);
        company = companyRepository.save(new PlayerCompany(player, "정산 AI", "정산 플랫폼",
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
        // 가입 희망자가 스타터 클라우드와 초기 운영팀 한도를 모두 넘는 회사
        company.updateMarketResult(9_000_000L, 20.0, 400_000L, 0, 0, 8_000_000_000L);
    }

    @Test
    void cloudEffectEqualsTheUsersTheOldLimitWouldHaveRejected() {
        hireOperations(60);
        settle();
        CompanyMonthlySettlement before = latest();
        assertThat(before.getUsableCapacity()).isEqualTo(CompanyCloudPlan.STARTER.getCapacity());

        company.requestCloudPlan(CompanyCloudPlan.GROWTH);
        nextMonth();
        settle();

        CompanyMonthlySettlement after = latest();
        long rejectedByOldLimit = after.getPaidUsers()
                - infrastructureService.applyCapacity(company, after.getWantedUsers(), 0, 0, before.getUsableCapacity()).total();
        assertThat(after.getDecisionUsers()).isPositive().isEqualTo(rejectedByOldLimit);
        assertThat(change(after, ChangeState.APPLIED).label()).contains("클라우드 '성장'");
        assertThat(change(after, ChangeState.APPLIED).detail()).startsWith("이용자 +");
    }

    @Test
    void hiresAreReadyFirstAndChangeUsersOneSettlementLater() {
        company.requestCloudPlan(CompanyCloudPlan.SCALE);
        settle();
        nextMonth();
        assertThat(workforceService.quickHireGeneralResult(player.getId(),
                CompanyDepartmentType.SERVICE_OPERATIONS, 5).succeeded()).isTrue();
        settle();

        CompanyMonthlySettlement joined = latest();
        assertThat(change(joined, ChangeState.READY).label()).contains("서비스운영팀 5명 입사");
        assertThat(change(joined, ChangeState.READY).detail()).contains("다음 정산부터").contains("더 받을 수 있음");
        assertThat(joined.getDecisionUsers()).isZero();

        nextMonth();
        settle();
        CompanyMonthlySettlement effective = latest();
        assertThat(change(effective, ChangeState.APPLIED).label()).contains("서비스운영팀 5명 입사");
        assertThat(effective.getDecisionUsers()).isPositive();
    }

    @Test
    void uselessCloudUpgradeSaysOperationsBlockedIt() {
        settle();
        company.requestCloudPlan(CompanyCloudPlan.GROWTH);
        long operationsCapacity = infrastructureService.snapshot(company).operationsCapacity();
        assertThat(operationsCapacity).isLessThan(CompanyCloudPlan.STARTER.getCapacity());
        nextMonth();
        settle();

        assertThat(latest().getDecisionUsers()).isZero();
        assertThat(change(latest(), ChangeState.APPLIED).detail()).contains("운영팀이 먼저 막혀");
    }

    @Test
    void marketChangesAreNotCreditedToThePlayer() {
        settle();
        nextMonth();
        settle();

        assertThat(latest().getDecisionUsers()).isZero();
        assertThat(latest().getChanges()).noneMatch(change -> change.state() == ChangeState.APPLIED);
    }

    @Test
    void settlementWithoutRecordedCapacityStillWorks() {
        hireOperations(60);
        settle();
        // 이 기능 이전의 세이브에는 이용자와 한도 기록이 없다.
        ReflectionTestUtils.setField(latest(), "usableCapacity", null);
        ReflectionTestUtils.setField(latest(), "changeNotes", null);
        monthlyRepository.flush();
        company.requestCloudPlan(CompanyCloudPlan.GROWTH);
        nextMonth();
        settle();

        assertThat(latest().getDecisionUsers()).isPositive();
    }

    @Test
    void resultPageExplainsWhyProfitFell() throws Exception {
        hireOperations(60);
        settle();
        company.requestCloudPlan(CompanyCloudPlan.SCALE);
        nextMonth();
        settle();

        String html = mockMvc.perform(get("/main").param("view", "company").param("direct", "1")
                        .sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("data-company-settlement").contains("클라우드·연산망 +")
                .contains("data-users-from=\"" + (latest().getPaidUsers() - latest().getDecisionUsers()) + "\"");
    }

    @Test
    void reservePurchaseCountsOnSavesWithoutRecordedCapacity() {
        hireOperations(60);
        settle();
        ReflectionTestUtils.setField(latest(), "usableCapacity", null);
        monthlyRepository.flush();
        nextMonth();
        company.activateReserveComputeCapacity(100_000L, 1L, player.getElapsedDays() + 30);
        settle();

        assertThat(change(latest(), ChangeState.APPLIED).label()).contains("임시 예비용량");
        assertThat(latest().getDecisionUsers()).isPositive();
    }

    @Test
    void noticeUsesReadableMoney() {
        assertThat(settlementService.processMonthly(player)).contains("순손익 ").doesNotContainPattern("\\d{7,}원");
    }

    private void settle() {
        assertThat(settlementService.processMonthly(player)).startsWith("기업 월 정산 완료");
        monthlyRepository.flush();
    }

    private void nextMonth() {
        int month = player.getMonth();
        while (player.getMonth() == month) {
            player.advanceDay();
        }
    }

    private void hireOperations(int count) {
        CompanyDepartment operations = departmentRepository.findByCompanyAndDepartmentType(
                company, CompanyDepartmentType.SERVICE_OPERATIONS).orElseThrow();
        operations.changeApprovedHeadcount(operations.getGeneralEmployeeCount() + count);
        operations.requestHires(count);
        operations.advanceHiringMonth();
        operations.advanceHiringMonth();
    }

    private CompanyMonthlySettlement latest() {
        return monthlyRepository.findByCompanyOrderByPeriodIndexDesc(company).getFirst();
    }

    private Change change(CompanyMonthlySettlement settlement, ChangeState state) {
        return settlement.getChanges().stream().filter(item -> item.state() == state).findFirst().orElseThrow();
    }
}
