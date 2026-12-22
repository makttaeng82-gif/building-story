package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyProductImprovementType;
import com.game.buildingstory.domain.CompanyQuarterlyReport;
import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCustomerContractRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyQuarterlyReportRepository;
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

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** 첫 정산과 첫 분기 보고 안내, 급한 문제가 없을 때의 할 일을 확인한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-early-guide-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CompanyEarlyGuideTests {
    @Autowired private CompanyNextStepService nextStepService;
    @Autowired private CompanyProductProjectService productProjectService;
    @Autowired private CompanyWorkforceService workforceService;
    @Autowired private CompanyReportingService reportingService;
    @Autowired private CompanySettlementService settlementService;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyQuarterlyReportRepository quarterlyRepository;
    @Autowired private CompanyCustomerContractRepository contractRepository;
    @Autowired private MockMvc mockMvc;

    private Player player;
    private PlayerCompany company;

    @BeforeEach
    void launchCompany() {
        player = new Player("next_step_user", "pw-hash");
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
                .forEach(department -> department.assignFoundingWorkforce(10));
    }

    @Test
    void noticesAppearOnlyWhenThereIsSomethingToOpen() throws Exception {
        assertThat(page().get("companyTutorialNotice")).isEqualTo("");

        settlementService.processMonthly(player);
        assertThat((String) page().get("companyTutorialNotice")).startsWith("첫 정산 결과가 나왔습니다");
        assertThat(page().get("companyTutorialReportAction")).isEqualTo(false);

        nextMonth();
        settlementService.processMonthly(player);
        assertThat(page().get("companyTutorialNotice")).as("보고가 없으면 열 것도 없다").isEqualTo("");

        nextMonth();
        settlementService.processMonthly(player);
        assertThat((String) page().get("companyTutorialNotice")).startsWith("분기 보고가 나왔습니다");
        assertThat(page().get("companyTutorialReportAction")).isEqualTo(true);

        reportingService.markRead(player.getId(), 1);
        assertThat(page().get("companyTutorialNotice")).isEqualTo("");
    }

    @Test
    void readingALaterReportAlsoEndsTheNotice() {
        company.recordFirstSettlement();
        quarterlyRepository.save(new CompanyQuarterlyReport(company, 12, 36, 0, 0, 0, 0, 0,
                company.getCorporateCash(), 0, 0));

        reportingService.markRead(player.getId(), 12);

        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.COMPLETED);
    }

    @Test
    void quietCompanyGetsOneActionThatReallyWorks() throws Exception {
        assertThat(page().get("companyNextStep")).as("급한 문제가 있으면 그것부터").isNull();
        ReflectionTestUtils.setField(company, "productStability", 80);
        ReflectionTestUtils.setField(company, "productSecurity", 80);
        ReflectionTestUtils.setField(company, "technicalDebt", 0);

        assertThat(page().get("companyNextStep")).isEqualTo(nextStepService.nextStep(company));
        assertThat(nextStepService.nextStep(company).target()).isEqualTo("core-product:product");
        assertThat(nextStepService.nextStep(company).title()).isEqualTo("제품 개선 방향을 고르세요");

        String advice = nextStepService.nextStep(company).text();
        assertThat(productProjectService.start(player.getId(), CompanyProductImprovementType.values()[0])).contains("시작");
        long realPercent = Math.round(workforceService.departmentLoad(company, CompanyDepartmentType.AI_DEVELOPMENT)
                .utilizationPercent());
        assertThat(realPercent).isGreaterThan(100);
        assertThat(advice).as("예고한 업무량이 시작한 뒤의 실제 값과 같다").contains(realPercent + "%까지");
        assertThat(nextStepService.nextStep(company).title()).isEqualTo("지금은 기다리면 됩니다");
        assertThat(nextStepService.nextStep(company).buttonLabel()).isEqualTo("진행 상황 보기");
    }

    @Test
    void offerThatCannotBeAcceptedIsNotRecommended() {
        productProjectService.start(player.getId(), CompanyProductImprovementType.values()[0]);
        contractRepository.saveAndFlush(new CompanyCustomerContract(company, "hard", "고객", "구축",
                CompanyCustomerContractType.TRIAL, 0, 9_999, 0, 0, 10, 10, 1_000L, 600L, 100L, 6, 6));

        assertThat(nextStepService.nextStep(company).title()).isEqualTo("지금은 기다리면 됩니다");
    }

    private Map<String, Object> page() throws Exception {
        return mockMvc.perform(get("/main").param("view", "company").param("direct", "1")
                        .sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andReturn().getModelAndView().getModel();
    }

    private void nextMonth() {
        int month = player.getMonth();
        while (player.getMonth() == month) {
            player.advanceDay();
        }
    }
}
