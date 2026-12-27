package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractStatus;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyProductImprovementType;
import com.game.buildingstory.domain.CompanyShortTermProject;
import com.game.buildingstory.domain.CompanyShortTermProjectStatus;
import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCustomerContractRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyProductProjectRepository;
import com.game.buildingstory.repo.CompanyShortTermProjectRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyClientService.ClientState;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 고객사 조건이 회사마다 정해져 있고, 조건을 채운 고객과 바로 계약해 구축에 들어가는지 확인한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-client-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CompanyClientTests {
    @Autowired private CompanyClientService clientService;
    @Autowired private CompanyCustomerContractService contractService;
    @Autowired private CompanyWorkforceService workforceService;
    @Autowired private CompanyMajorWorkUsageService majorWorkUsageService;
    @Autowired private CompanyProductProjectService productProjectService;
    @Autowired private CompanyProductProjectRepository productProjectRepository;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private ListedCompanyService listedCompanyService;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyCustomerContractRepository contractRepository;
    @Autowired private CompanyShortTermProjectRepository shortTermProjectRepository;
    @Autowired private OwnedStockRepository ownedStockRepository;
    @Autowired private CompanyInfrastructureService infrastructureService;
    @Autowired private MockMvc mockMvc;

    private Player player;
    private PlayerCompany company;

    @BeforeEach
    void growingCompanyAfterItsFirstTrial() {
        player = new Player("client_user" + System.nanoTime(), "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.unlockCompanyContent();
        player = playerRepository.save(player);
        company = companyRepository.save(new PlayerCompany(player, "고객 AI", "고객 플랫폼",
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
        company.promoteGrowthStage(CompanyGrowthStage.GROWTH);
        var shortTerm = new CompanyShortTermProject(company, "first", "첫 단기사업", 0, 10, 10, 10);
        ReflectionTestUtils.setField(shortTerm, "status", CompanyShortTermProjectStatus.COMPLETED);
        shortTermProjectRepository.save(shortTerm);
        save("hanul-public", CompanyCustomerContractType.TRIAL, CompanyCustomerContractStatus.COMPLETED);
        product(200, 65, 45);
    }

    @Test
    void requirementsBelongToTheClientAndDoNotFollowMyProduct() {
        var before = state("neonsoft-office").conditions();
        product(900, 95, 95);
        var after = state("neonsoft-office").conditions();

        assertThat(before.requiredBenchmark()).isEqualTo(520).isEqualTo(after.requiredBenchmark());
        assertThat(before.requiredStability()).isEqualTo(75).isEqualTo(after.requiredStability());
        assertThat(before.requiredSecurity()).isEqualTo(70).isEqualTo(after.requiredSecurity());
        assertThat(before.met()).isFalse();
        assertThat(after.met()).isTrue();
    }

    @Test
    void negotiationSignsAndStartsBuildingAtOnceOnlyWhenEveryConditionIsMet() {
        clientService.chooseTarget(player.getId(), "motorline-support");
        product(430, 72, 63);
        assertThat(negotiate("motorline-support")).contains("조건에 아직 못 미칩니다");
        assertThat(contractService.buildingContracts(company)).isEmpty();
        assertThat(company.getActiveMajorWorkCount()).isZero();

        product(430, 72, 64);
        long fee = contractService.expectedMonthlyFee(company, state("motorline-support").client());
        assertThat(negotiate("motorline-support")).contains("모터라인 일반계약 체결", "구축 예상");
        var deal = contractService.buildingContracts(company).getFirst();
        assertThat(deal.getCatalogKey()).isEqualTo("motorline-support");
        assertThat(deal.getRequiredSecurity()).isEqualTo(64);
        assertThat(deal.getMonthlyFee()).isEqualTo(fee);
        assertThat(company.getActiveMajorWorkCount()).isEqualTo(2);
        assertThat(company.getTargetClientKey()).as("계약하면 고른 고객을 비운다").isNull();

        assertThat(negotiate("motorline-support")).as("두 번 눌러도 계약은 하나다").contains("계약할 수 없는");
        assertThat(contractService.buildingContracts(company)).hasSize(1);
    }

    @Test
    void negotiationSaysWhyItCannotStart() {
        product(560, 80, 80);
        assertThat(negotiate("goldenfood-menu")).as("아직 안 열린 중견계약").contains("계약할 수 없는");
        while (company.getActiveMajorWorkCount() + 1 < workforceService.companyMajorWorkSlotLimit(company)) {
            company.reserveMajorWork(workforceService.companyMajorWorkSlotLimit(company));
        }
        assertThat(negotiate("quickbox-logistics")).contains("슬롯이 2개 필요한데 1개");
        ReflectionTestUtils.setField(company, "activeMajorWorkCount", 0);
        for (int index = 0; index < contractService.contractLimit(company); index++) {
            save("other-" + index, CompanyCustomerContractType.NORMAL, CompanyCustomerContractStatus.ACTIVE);
        }
        assertThat(negotiate("quickbox-logistics")).contains("계약 한도");
        assertThat(contractService.buildingContracts(company)).isEmpty();
        assertThat(contractService.readyClientName(company)).isEmpty();
    }

    @Test
    void blockedNegotiationNamesTheWorkUsingTheSlots() {
        product(430, 72, 64);
        assertThat(productProjectService.start(player.getId(), CompanyProductImprovementType.MODEL_REFINEMENT))
                .contains("시작");
        var shortTerm = new CompanyShortTermProject(company, "training", "기업 교육용 AI 솔루션", 0, 10, 10, 10);
        ReflectionTestUtils.setField(shortTerm, "status", CompanyShortTermProjectStatus.ACTIVE);
        shortTermProjectRepository.save(shortTerm);
        ReflectionTestUtils.setField(company, "activeMajorWorkCount", workforceService.companyMajorWorkSlotLimit(company));
        assertThat(negotiate("motorline-support"))
                .contains("제품 개선 「추론 모델 고도화」 1개, 단기사업 「기업 교육용 AI 솔루션」 1개");

        productProjectRepository.deleteAll();
        ReflectionTestUtils.setField(shortTerm, "status", CompanyShortTermProjectStatus.COMPLETED);
        ReflectionTestUtils.setField(company, "activeMajorWorkCount", 0);
        departmentRepository.findByCompanyOrderById(company).forEach(department -> {
            ReflectionTestUtils.setField(department, "activeMajorWorkCount", 0);
            ReflectionTestUtils.setField(department, "allocatedMajorWorkload", 0);
        });
        assertThat(negotiate("motorline-support")).contains("체결");
        assertThat(majorWorkUsageService.describe(company)).isEqualTo("모터라인 구축 2개");
    }

    @Test
    void trialNeedsAFinishedShortTermBusiness() {
        contractRepository.deleteAll();
        shortTermProjectRepository.deleteAll();
        product(250, 68, 52);
        assertThat(negotiate("bytecore-knowledge")).contains("단기사업 1건");
    }

    @Test
    void aWaitingOfferDoesNotBlockNegotiationButStopsNewOffers() {
        product(430, 72, 64);
        save("quickbox-logistics", CompanyCustomerContractType.NORMAL, CompanyCustomerContractStatus.OFFERED);
        assertThat(contractService.processSuccessfulMonth(company, false).candidateGenerated()).isFalse();
        assertThat(contractService.readyClientName(company)).contains("모터라인");
        assertThat(negotiate("freshmeal-demand")).contains("프레시밀 일반계약 체결");
        assertThat(contractService.offeredContracts(company)).hasSize(1);
    }

    @Test
    void withoutAChoiceTheGoalIsTheBiggestReadyClientOrTheEasiestOne() {
        assertThat(goal()).isEqualTo("freshmeal-demand");
        product(430, 76, 64);
        assertThat(goal()).isEqualTo("motorline-support");
        save("motorline-support", CompanyCustomerContractType.NORMAL, CompanyCustomerContractStatus.ACTIVE);
        assertThat(goal()).isEqualTo("quickbox-logistics");
    }

    @Test
    void lockedAndLiveClientsCannotBeChosen() {
        assertThat(clientService.chooseTarget(player.getId(), "goldenfood-menu")).contains("고를 수 없는");
        assertThat(clientService.chooseTarget(player.getId(), "no-such-client")).contains("고를 수 없는");
        save("neonsoft-office", CompanyCustomerContractType.NORMAL, CompanyCustomerContractStatus.ACTIVE);
        assertThat(clientService.chooseTarget(player.getId(), "neonsoft-office")).contains("고를 수 없는");
        assertThat(company.getTargetClientKey()).isNull();

        company.promoteGrowthStage(CompanyGrowthStage.MIDSIZE);
        assertThat(clientService.chooseTarget(player.getId(), "goldenfood-menu")).contains("골든푸드");
        product(560, 74, 68);
        assertThat(negotiate("goldenfood-menu")).contains("골든푸드 중견계약 체결");
        var deal = contractService.buildingContracts(company).getFirst();
        assertThat(deal.getContractType()).isEqualTo(CompanyCustomerContractType.MIDSIZE);
        assertThat(deal.getContractDurationMonths()).isEqualTo(12);
    }

    @Test
    void largeShareholderGetsEasierStabilityAndSecurity() {
        listedCompanyService.ensureCompaniesInitialized(player);
        long issued = listedCompanyService.requireCompany(player, "neonsoft").getIssuedShares();
        OwnedStock stock = new OwnedStock(player, "neonsoft");
        stock.buy(issued / 20 - 1, 1L);
        ownedStockRepository.saveAndFlush(stock);
        assertThat(state("neonsoft-office").conditions().requiredSecurity()).isEqualTo(70);

        stock.buy(1, 1L);
        ownedStockRepository.flush();
        var eased = state("neonsoft-office").conditions();
        assertThat(eased.requiredBenchmark()).isEqualTo(520);
        assertThat(eased.requiredStability()).isEqualTo(70);
        assertThat(eased.requiredSecurity()).isEqualTo(65);
        assertThat(state("quickbox-logistics").conditions().requiredStability()).isEqualTo(76);
    }

    @Test
    void contractToleratesFivePointsBelowItsCondition() {
        var contract = save("motorline-support", CompanyCustomerContractType.NORMAL, CompanyCustomerContractStatus.ACTIVE);
        ReflectionTestUtils.setField(contract, "requiredStability", 72);
        ReflectionTestUtils.setField(contract, "requiredSecurity", 64);
        product(430, 67, 59);
        contractService.processSuccessfulMonth(company, false);
        assertThat(contract.getSlaViolations()).isZero();

        product(430, 67, 58);
        contractService.processSuccessfulMonth(company, false);
        assertThat(contract.getSlaViolations()).isEqualTo(1);
    }

    @Test
    void contractScreenShowsTheGoalAndLetsMePickAnotherClient() throws Exception {
        product(430, 72, 60);
        mockMvc.perform(post("/companies/clients/target").param("clientKey", "motorline-support")
                .sessionAttr(SessionKeys.PLAYER_ID, player.getId()));
        assertThat(company.getTargetClientKey()).isEqualTo("motorline-support");

        String html = mockMvc.perform(get("/main").param("view", "company").param("direct", "1")
                        .sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("내가 고른 다음 고객", "60 / 64 · 4 부족", "보안성 올리러 가기", "고객사 고르기")
                .doesNotContain("골든푸드", ">계약하기<");

        String clients = mockMvc.perform(get("/companies/clients").sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andReturn().getResponse().getContentAsString();
        assertThat(clients).contains("22건 중 1건 계약해 봄", "성능 560 · 안정성 74 · 보안성 68", "중견기업부터");

        assertThat(dealPage("motorline-support")).contains("아직 계약할 수 없습니다", "보안성 올리러 가기")
                .doesNotContain(">계약하기<", "다음 고객으로 정하기");
        product(430, 72, 64);
        assertThat(dealPage("motorline-support")).contains("이 고객사와 계약할까요?", ">계약하기<", "기한 6개월");
        mockMvc.perform(post("/companies/clients/negotiate").param("clientKey", "motorline-support")
                .sessionAttr(SessionKeys.PLAYER_ID, player.getId()));
        assertThat(contractService.buildingContracts(company)).extracting(CompanyCustomerContract::getCatalogKey)
                .containsExactly("motorline-support");
        mockMvc.perform(get("/companies/clients/deal").param("clientKey", "motorline-support")
                .sessionAttr(SessionKeys.PLAYER_ID, player.getId())).andExpect(status().isNotFound());
    }

    /** 프로 이용자는 처리용량을 6단위씩 쓰므로, 밀려나는 사람 수는 모자란 용량보다 적다. */
    @Test
    void dealPageEstimatesDisplacedUsersByTheCapacityTheyUse() throws Exception {
        product(430, 72, 64);
        company.updateMarketResult(10_000_000L, 2.0, 100_000L, 100_000L, 0L, 22_000_000_000L);
        var infrastructure = infrastructureService.snapshot(company);
        assertThat(infrastructure.demand()).isGreaterThan(infrastructure.usableCapacity());

        long fee = contractService.expectedMonthlyFee(company, state("motorline-support").client());
        long shortfall = fee / 100_000L;
        long displaced = Math.round((double) shortfall * 200_000L / infrastructure.demand());
        assertThat(displaced).isPositive().isLessThan(shortfall);
        assertThat(dealPage("motorline-support")).contains(
                String.format("연산 여유가 %,d 모자라", shortfall), String.format("기존 유료 약 %,d명", displaced), "남는 돈 (세금 전)", "밀려나는 이용자 매출 월");
    }

    /** 실제 요청처럼 트랜잭션 없이 열어도 창이 나온다. */
    @Test
    void dealPageOpensOutsideATransaction() throws Exception {
        product(430, 72, 64);
        TestTransaction.flagForCommit();
        TestTransaction.end();
        assertThat(dealPage("motorline-support")).contains(">계약하기<", "예상 ");
        assertThat(dealPage("neonsoft-office")).contains("성능 올리러 가기", "다음 고객으로 정하기");
    }

    @Test
    void clientListIsClosedBeforeTheFirstLaunch() throws Exception {
        ReflectionTestUtils.setField(company, "tutorialStage", CompanyTutorialStage.COMMERCIALIZATION_IN_PROGRESS);
        mockMvc.perform(get("/companies/clients").sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void catalogFeesStayInsideTheirContractType() {
        assertThat(CompanyClientCatalog.clients()).hasSize(22).allSatisfy(client -> assertThat(client.feePercent())
                .isBetween(client.type().getMinimumFeePercent(), client.type().getMaximumFeePercent()));
        assertThat(CompanyClientCatalog.clients().stream().map(CompanyClientCatalog.Client::key).distinct()).hasSize(22);
    }

    private String negotiate(String key) {
        return contractService.negotiate(player.getId(), key);
    }

    private String dealPage(String key) throws Exception {
        return mockMvc.perform(get("/companies/clients/deal").param("clientKey", key)
                        .sessionAttr(SessionKeys.PLAYER_ID, player.getId()))
                .andReturn().getResponse().getContentAsString();
    }

    private String goal() {
        return clientService.target(company, clientService.clientStates(company)).orElseThrow().state().client().key();
    }

    private ClientState state(String key) {
        return clientService.clientStates(company).stream()
                .filter(state -> state.client().key().equals(key)).findFirst().orElseThrow();
    }

    private void product(int benchmark, int stability, int security) {
        ReflectionTestUtils.setField(company, "prototypeBenchmark", benchmark);
        ReflectionTestUtils.setField(company, "productStability", stability);
        ReflectionTestUtils.setField(company, "productSecurity", security);
    }

    private CompanyCustomerContract save(
            String key, CompanyCustomerContractType type, CompanyCustomerContractStatus status) {
        var contract = new CompanyCustomerContract(company, key, "고객", "구축", type, 0,
                0, 0, 0, 100, 40, 1_000L, 600L, 100L, 12, 6);
        ReflectionTestUtils.setField(contract, "status", status);
        return contractRepository.saveAndFlush(contract);
    }
}
