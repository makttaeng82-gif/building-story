package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractStatus;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyOrganizationSystem;
import com.game.buildingstory.domain.CompanyQuarterlyReport;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCustomerContractRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.CompanyPromotionView;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/** 승급이 조용히 지나가지 않고, 막다른 화면으로 보내지 않는지 확인한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-promotion-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CompanyPromotionTests {
    @Autowired private CompanySettlementService settlementService;
    @Autowired private CompanyGrowthService growthService;
    @Autowired private CompanyCustomerContractService contractService;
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
        player = new Player("promotion_user", "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.unlockCompanyContent();
        player = playerRepository.save(player);
        company = companyRepository.save(new PlayerCompany(player, "승급 AI", "승급 플랫폼",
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
    void promotionIsShownUntilItIsReadAndOnlyOnce() throws Exception {
        assertThat(card()).isNull();
        promote();

        assertThat(card().stageName()).isEqualTo("성장기업");
        assertThat(card().fromName()).isEqualTo("설립기업");
        assertThat(card().rules()).anyMatch(rule -> rule.detail().contains("계약 한도 +3건, 주요 업무 +1개"))
                .anyMatch(rule -> rule.detail().contains("15% 오릅니다"));
        assertThat(card()).as("화면을 다시 열어도 확인 전에는 남는다").isNotNull();

        mockMvc.perform(post("/companies/promotion/read").sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andExpect(jsonPath("$.read").value(true));
        assertThat(card()).isNull();
    }

    @Test
    void midsizeCardExplainsWhatOpenedWithoutPromisingMoreWorkSlots() throws Exception {
        promote();
        company.promoteGrowthStage(CompanyGrowthStage.MIDSIZE);

        assertThat(card().fromName()).isEqualTo("성장기업");
        assertThat(card().stageName()).isEqualTo("중견기업");
        assertThat(card().rules()).anyMatch(rule -> rule.label().contains("본사 Lv.4와 런던 지사"))
                .anyMatch(rule -> rule.detail().equals("기업계약 한도 +2건"));
    }

    @Test
    void settlementNoticeMentionsThePromotion() {
        for (int month = 0; month < 2; month++) {
            settlementService.processMonthly(player);
            nextMonth();
        }
        // 직전 분기와 이번 분기말이 모두 승급 조건을 넘는 회사
        quarterlyRepository.save(new CompanyQuarterlyReport(company, 0, 0, 0, 0, 0, 0, 0,
                company.getCorporateCash(), 100_000_000_000L, 2_000_000L));
        company.updateMarketResult(20_000_000L, 30.0, 400_000L, 0, 0, 8_000_000_000L);
        ReflectionTestUtils.setField(company, "cloudPlan", "SCALE");
        ReflectionTestUtils.setField(company, "organizationSystem",
                CompanyOrganizationSystem.ENTERPRISE);

        assertThat(settlementService.processMonthly(player)).contains(" · 성장기업 승급");
        assertThat(company.getUnseenPromotionStage()).isEqualTo(CompanyGrowthStage.GROWTH);
    }

    @Test
    void nextStepFollowsTheContractPath() {
        promote();
        assertThat(contractService.nextContractStep(company).target()).isEqualTo("projects");

        CompanyCustomerContract trial = contract("trial", CompanyCustomerContractType.TRIAL);
        assertThat(contractService.nextContractStep(company).title()).contains("시험계약부터");

        ReflectionTestUtils.setField(trial, "status", CompanyCustomerContractStatus.ACTIVE);
        contractRepository.flush();
        assertThat(contractService.nextContractStep(company).title()).contains("진행 중인 시험계약");

        ReflectionTestUtils.setField(trial, "status", CompanyCustomerContractStatus.COMPLETED);
        contractRepository.flush();
        assertThat(contractService.nextContractStep(company).title()).isEqualTo("일반계약 제안을 기다리세요");

        contract("normal", CompanyCustomerContractType.NORMAL);
        assertThat(contractService.nextContractStep(company).title()).isEqualTo("일반계약 제안이 와 있습니다");
    }

    @Test
    void nextStepSaysSoWhenTheContractLimitIsFull() {
        promote();
        ReflectionTestUtils.setField(contract("trial", CompanyCustomerContractType.TRIAL),
                "status", CompanyCustomerContractStatus.COMPLETED);
        for (int index = 0; index < contractService.contractLimit(company); index++) {
            ReflectionTestUtils.setField(contract("normal" + index, CompanyCustomerContractType.NORMAL),
                    "status", CompanyCustomerContractStatus.ACTIVE);
        }
        contractRepository.flush();

        assertThat(contractService.nextContractStep(company).title()).isEqualTo("계약 한도가 찼습니다");
    }

    private void promote() {
        for (int quarter = 0; quarter < 2; quarter++) {
            quarterlyRepository.save(new CompanyQuarterlyReport(company, 200 + quarter, 200 + quarter * 3, 0, 0, 0, 0, 0,
                    company.getCorporateCash(), 100_000_000_000L, 2_000_000L));
        }
        assertThat(growthService.evaluateAndPromote(company)).isEqualTo(CompanyGrowthStage.GROWTH);
    }

    private CompanyCustomerContract contract(String key, CompanyCustomerContractType type) {
        return contractRepository.saveAndFlush(new CompanyCustomerContract(company, key, "고객", "구축", type, 0,
                0, 0, 0, 100, 40, 1_000L, 600L, 100L, 6, 6));
    }

    private CompanyPromotionView card() throws Exception {
        return (CompanyPromotionView) mockMvc.perform(get("/main").param("view", "company").param("direct", "1")
                        .sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andReturn().getModelAndView().getModel().get("companyPromotion");
    }

    private void nextMonth() {
        int month = player.getMonth();
        while (player.getMonth() == month) {
            player.advanceDay();
        }
    }
}
