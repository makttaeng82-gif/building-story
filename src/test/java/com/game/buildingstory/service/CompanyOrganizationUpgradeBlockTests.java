package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyLaunchEvent;
import com.game.buildingstory.domain.CompanyServiceIncident;
import com.game.buildingstory.domain.CompanyServiceIncidentSeverity;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyServiceIncidentRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.function.BiConsumer;

import static org.assertj.core.api.Assertions.assertThat;

/** 실제 요청처럼 테스트 트랜잭션 없이 부른다. 예약 실패가 저장 전체를 취소시키면 화면에 500이 나온다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-organization-block-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanyOrganizationUpgradeBlockTests {
    @Autowired private PlayerCompanyService companyService;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanyWorkforceService workforceService;
    @Autowired private CompanyDepartmentService departmentService;
    @Autowired private CompanyOrganizationService organizationService;
    @Autowired private CompanyFoundationTestSupport foundationTestSupport;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyServiceIncidentService incidentService;
    @Autowired private CompanyServiceIncidentRepository incidentRepository;
    @Autowired private TransactionTemplate transaction;

    @Test
    void fullSlotsOrBusyDepartmentAnswerWithAReasonInsteadOfAnError() {
        long playerId = transaction.execute(status -> readyPlayer("organization-block"));

        change(playerId, (company, hr) -> ReflectionTestUtils.setField(company, "activeMajorWorkCount",
                workforceService.companyMajorWorkSlotLimit(company)));
        assertThat(organizationService.startNextUpgrade(playerId)).contains("회사 전체 슬롯이 1개 필요한데 0개");

        change(playerId, (company, hr) -> {
            ReflectionTestUtils.setField(company, "activeMajorWorkCount", 0);
            ReflectionTestUtils.setField(hr, "activeMajorWorkCount", 4);
        });
        assertThat(organizationService.startNextUpgrade(playerId)).contains("인사조직팀 슬롯이 남아 있지 않습니다");

        change(playerId, (company, hr) -> {
            ReflectionTestUtils.setField(hr, "activeMajorWorkCount", 0);
            ReflectionTestUtils.setField(hr, "allocatedMajorWorkload", 10_000);
            assertThat(organizationService.view(company).nextBlocker()).contains("인사조직팀 업무 여유");
        });
        assertThat(organizationService.startNextUpgrade(playerId)).contains("인사조직팀 업무 여유", "인력을 늘리");

        change(playerId, (company, hr) -> {
            assertThat(company.getPendingOrganizationSystem()).isNull();
            assertThat(company.getActiveMajorWorkCount()).isZero();
            ReflectionTestUtils.setField(hr, "allocatedMajorWorkload", 0);
        });
        assertThat(organizationService.startNextUpgrade(playerId)).contains("구축 시작");
    }

    @Test
    void emergencyResponseAlsoAnswersWithTheRealReason() {
        long playerId = transaction.execute(status -> readyPlayer("incident-block"));
        long incidentId = transaction.execute(status -> incidentRepository.save(new CompanyServiceIncident(
                companyRepository.findByPlayer(playerRepository.findById(playerId).orElseThrow()).orElseThrow(),
                CompanyServiceIncidentSeverity.CRITICAL, false, 1, 100, 10_000_000_000L, 180, 120, 3_000_000_000L)).getId());

        change(playerId, (company, hr) -> ReflectionTestUtils.setField(company, "activeMajorWorkCount",
                workforceService.companyMajorWorkSlotLimit(company) - 1));
        assertThat(incidentService.startCriticalResponse(playerId, incidentId)).contains("회사 전체 슬롯 2개");

        change(playerId, (company, hr) -> {
            ReflectionTestUtils.setField(company, "activeMajorWorkCount", 0);
            ReflectionTestUtils.setField(development(company), "activeMajorWorkCount", 4);
        });
        assertThat(incidentService.startCriticalResponse(playerId, incidentId)).contains("AI개발팀 슬롯");

        change(playerId, (company, hr) -> {
            ReflectionTestUtils.setField(development(company), "activeMajorWorkCount", 0);
            ReflectionTestUtils.setField(development(company), "allocatedMajorWorkload", 10_000);
        });
        assertThat(incidentService.startCriticalResponse(playerId, incidentId)).contains("AI개발팀 업무 여유");

        change(playerId, (company, hr) -> {
            assertThat(company.getActiveMajorWorkCount()).isZero();
            ReflectionTestUtils.setField(development(company), "allocatedMajorWorkload", 0);
        });
        assertThat(incidentService.startCriticalResponse(playerId, incidentId)).isEqualTo("치명 장애 긴급 대응 시작");
        change(playerId, (company, hr) -> assertThat(company.getActiveMajorWorkCount()).isEqualTo(2));
    }

    private CompanyDepartment development(PlayerCompany company) {
        return departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.AI_DEVELOPMENT).orElseThrow();
    }

    private void change(long playerId, BiConsumer<PlayerCompany, CompanyDepartment> change) {
        transaction.executeWithoutResult(status -> {
            var company = companyRepository.findByPlayer(playerRepository.findById(playerId).orElseThrow()).orElseThrow();
            change.accept(company, departmentRepository.findByCompanyAndDepartmentType(
                    company, CompanyDepartmentType.HR_ORGANIZATION).orElseThrow());
        });
    }

    private long readyPlayer(String username) {
        Player player = new Player(username, "hash");
        player.addCash(PlayerCompanyService.RECOMMENDED_INVESTMENT);
        player = playerRepository.save(player);
        foundationTestSupport.prepare(player);
        companyService.establish(player.getId(), "조직테스트", "AI 플랫폼", PlayerCompanyService.MINIMUM_INVESTMENT);
        foundationTestSupport.clearPreparationStaff(player);
        tutorialService.confirmFoundingTeam(player.getId(),
                List.of("dev-01", "dev-02", "dev-03", "sales-01", "ops-01", "ops-02"));
        var company = companyRepository.findByPlayer(player).orElseThrow();
        company.startCommercialization();
        for (int month = 0; month < 4; month++) {
            tutorialService.processMonthly(player);
        }
        tutorialService.launch(player.getId(), CompanyLaunchEvent.QUIET);
        var development = departmentRepository.findByCompanyAndDepartmentType(
                company, CompanyDepartmentType.AI_DEVELOPMENT).orElseThrow();
        development.changeApprovedHeadcount(64);
        development.requestHires(56);
        development.advanceHiringMonth();
        departmentService.establish(player.getId(), CompanyDepartmentType.HR_ORGANIZATION);
        for (String candidate : List.of("hr-01", "hr-02", "hr-03")) {
            workforceService.hireCoreTalent(player.getId(), candidate);
        }
        workforceService.processWorkforceMonth(company);
        return player.getId();
    }
}
