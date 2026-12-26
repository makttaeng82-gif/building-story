package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyLaunchDirection;
import com.game.buildingstory.domain.CompanyLaunchEvent;
import com.game.buildingstory.domain.CompanyLaunchProduct;
import com.game.buildingstory.domain.CompanyPrototypeResponse;
import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCoreEmployeeRepository;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-tutorial-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CompanyTutorialServiceTests {
    @Autowired private PlayerCompanyService playerCompanyService;
    @Autowired private CompanyTutorialService companyTutorialService;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyDepartmentRepository departmentRepository;
    @Autowired private CompanyCoreEmployeeRepository employeeRepository;
    @Autowired private MonthlyRecordRepository monthlyRecordRepository;
    @Autowired private OwnedSecretaryRepository ownedSecretaryRepository;
    @Autowired private CompanyFoundationTestSupport foundationTestSupport;
    @Autowired private CompanyCompetitorRepository competitorRepository;

    @BeforeEach
    void cleanDatabase() {
        monthlyRecordRepository.deleteAll();
        competitorRepository.deleteAll();
        employeeRepository.deleteAll();
        departmentRepository.deleteAll();
        companyRepository.deleteAll();
        ownedSecretaryRepository.deleteAll();
        playerRepository.deleteAll();
    }

    @Test
    void rejectsTeamWithoutRequiredDepartmentMix() {
        Player player = establishedPlayer("tutorial-invalid");
        long cashBefore = companyRepository.findByPlayer(player).orElseThrow().getCorporateCash();

        String notice = companyTutorialService.confirmFoundingTeam(player.getId(),
                List.of("dev-01", "dev-02", "dev-03", "dev-04", "dev-05", "sales-01"));

        assertThat(notice).contains("서비스운영 1명 이상");
        assertThat(employeeRepository.findAll()).isEmpty();
        assertThat(companyRepository.findByPlayer(player).orElseThrow().getCorporateCash()).isEqualTo(cashBefore);
    }

    @Test
    void hiresFoundingTeamDevelopsForFourMonthsAndLaunchesProduct() {
        Player player = establishedPlayer("tutorial-complete");
        String hireNotice = companyTutorialService.confirmFoundingTeam(player.getId(),
                List.of("dev-01", "dev-02", "dev-03", "sales-01", "ops-01", "ops-02"));
        var company = companyRepository.findByPlayer(player).orElseThrow();

        assertThat(hireNotice).contains("채용 완료");
        assertThat(employeeRepository.findByCompanyOrderById(company)).hasSize(6);
        assertThat(departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.AI_DEVELOPMENT).orElseThrow().getGeneralEmployeeCount()).isEqualTo(8);
        assertThat(departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.SALES_MARKETING).orElseThrow().getGeneralEmployeeCount()).isEqualTo(4);
        assertThat(departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.SERVICE_OPERATIONS).orElseThrow().getGeneralEmployeeCount()).isEqualTo(6);
        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.READY_TO_DEVELOP);
        assertThat(player.isPaused()).isTrue();

        // 방향을 고르기 전 버전에서 개발을 시작한 저장 파일은 예전과 같은 수치로 출시된다.
        company.startCommercialization();
        long cashBeforeDevelopment = company.getCorporateCash();
        long monthlyCost = companyTutorialService.monthlyCommercializationCost(company);
        for (int month = 0; month < 4; month++) {
            companyTutorialService.processMonthly(player);
        }

        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.LAUNCH_REVIEW);
        assertThat(company.getCorporateCash()).isEqualTo(cashBeforeDevelopment - monthlyCost * 4);
        assertThat(player.isPaused()).isTrue();
        assertThat(companyTutorialService.launch(player.getId(), CompanyLaunchEvent.QUIET).launched()).isTrue();
        assertThat(company.getLaunchedElapsedDay()).isEqualTo(player.getElapsedDays());
        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.LAUNCHED);
        assertThat(company.getPrototypeBenchmark()).isEqualTo(200);
        assertThat(company.getPaidUsers()).isEqualTo(240_000L);
        assertThat(company.getMonthlyRecurringRevenue()).isEqualTo(4_800_000_000L);
        assertThat(player.isPaused()).isFalse();
    }

    @Test
    void choicesDuringDevelopmentShapeTheLaunchedProduct() {
        Player player = readyToDevelop("tutorial-choices");
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        long monthlyCost = companyTutorialService.monthlyCommercializationCost(company);

        assertThat(companyTutorialService.startCommercialization(player.getId(), null)).contains("방향을 먼저");
        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.READY_TO_DEVELOP);
        companyTutorialService.startCommercialization(player.getId(), CompanyLaunchDirection.FOUNDATION_MODEL);
        long cash = company.getCorporateCash();

        assertThat(companyTutorialService.answerPrototypeTest(player.getId(), CompanyPrototypeResponse.FIX_WEAKNESS))
                .contains("답할 수 없는 단계");
        companyTutorialService.processMonthly(player);
        assertThat(companyTutorialService.processMonthly(player)).contains("시제품 시험 결과 도착");
        assertThat(player.isPaused()).isFalse();
        assertThat(company.getDevelopedProduct().benchmark()).isEqualTo(197);
        assertThat(companyTutorialService.answerPrototypeTest(player.getId(), CompanyPrototypeResponse.FIX_WEAKNESS))
                .isEqualTo("시제품 결재 완료 · 약점을 고친다 · 안정성 60 → 64 · 비용 30억원");
        assertThat(companyTutorialService.answerPrototypeTest(player.getId(), CompanyPrototypeResponse.PUSH_STRENGTH))
                .contains("답할 수 없는 단계");
        companyTutorialService.processMonthly(player);
        companyTutorialService.processMonthly(player);
        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.LAUNCH_REVIEW);

        companyTutorialService.extendCommercialization(player.getId());
        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.COMMERCIALIZATION_IN_PROGRESS);
        assertThat(company.isPrototypeTestOpen()).isFalse();
        assertThat(company.getDevelopedProduct()).isEqualTo(new CompanyLaunchProduct(215, 35, 64, 45, 50, 15));
        companyTutorialService.processMonthly(player);
        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.LAUNCH_REVIEW);
        assertThat(companyTutorialService.extendCommercialization(player.getId())).contains("더 다듬을 수 없는 단계");

        assertThat(companyTutorialService.launch(player.getId(), CompanyLaunchEvent.SHOWCASE).launched()).isTrue();
        assertThat(company.getCorporateCash()).isEqualTo(cash - monthlyCost * 5 - 6_000_000_000L);
        assertThat(company.getPrototypeBenchmark()).isEqualTo(215);
        assertThat(company.getProductCompleteness()).isEqualTo(37);
        assertThat(company.getProductStability()).isEqualTo(68);
        assertThat(company.getComputeEfficiency()).isEqualTo(50);
        assertThat(company.getTechnicalDebt()).isEqualTo(11);
        assertThat(company.getBrandScore()).isEqualTo(24.0);
        assertThat(company.getMarketingEffect()).isEqualTo(50.0);
        assertThat(company.getStrategicPositioning()).isEqualTo("FOUNDATION_MODEL");
        assertThat(companyTutorialService.launch(player.getId(), CompanyLaunchEvent.SHOWCASE).launched()).isFalse();
    }

    @Test
    void unansweredTestKeepsDirectionAndDiscountBringsMoreFirstUsers() {
        Player player = readyToDevelop("tutorial-discount");
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        companyTutorialService.startCommercialization(player.getId(), CompanyLaunchDirection.MASS_PLATFORM);
        for (int month = 0; month < 4; month++) {
            companyTutorialService.processMonthly(player);
        }

        companyTutorialService.launch(player.getId(), CompanyLaunchEvent.DISCOUNT);

        assertThat(company.getPrototypeBenchmark()).isEqualTo(195);
        assertThat(company.getProductCompleteness()).isEqualTo(40);
        assertThat(company.getPaidUsers()).isEqualTo(288_000L);
        assertThat(company.getNormalSubscribers()).isEqualTo(288_000L);
        assertThat(company.getMonthlyRecurringRevenue()).isEqualTo(5_760_000_000L);
        assertThat(company.getMarketShare()).isEqualTo(14.4);
        double rivals = competitorRepository.findByCompanyOrderById(company).stream()
                .mapToDouble(CompanyCompetitor::getMarketShare).sum();
        assertThat(rivals + company.getMarketShare()).isCloseTo(100.0, within(0.001));
    }

    @Test
    void choicesThatCannotBePaidChangeNothing() {
        Player player = readyToDevelop("tutorial-poor");
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        companyTutorialService.startCommercialization(player.getId(), CompanyLaunchDirection.ENTERPRISE_TRUST);
        companyTutorialService.processMonthly(player);
        companyTutorialService.processMonthly(player);
        long keep = companyTutorialService.monthlyCommercializationCost(company) * 2 + 1_000_000_000L;
        company.spendCorporateCash(company.getCorporateCash() - 1_000_000_000L);

        assertThat(companyTutorialService.answerPrototypeTest(player.getId(), CompanyPrototypeResponse.PUSH_STRENGTH)).contains("부족");
        assertThat(company.isPrototypeTestOpen()).isTrue();
        company.addCorporateCash(keep - 1_000_000_000L);
        companyTutorialService.processMonthly(player);
        companyTutorialService.processMonthly(player);

        assertThat(companyTutorialService.extendCommercialization(player.getId())).contains("부족");
        assertThat(companyTutorialService.launch(player.getId(), CompanyLaunchEvent.SHOWCASE).launched()).isFalse();
        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.LAUNCH_REVIEW);
        assertThat(company.getCorporateCash()).isEqualTo(1_000_000_000L);
        assertThat(companyTutorialService.launch(player.getId(), CompanyLaunchEvent.QUIET).launched()).isTrue();
        assertThat(company.getProductSecurity()).isEqualTo(60);
    }

    private Player readyToDevelop(String username) {
        Player player = establishedPlayer(username);
        companyTutorialService.confirmFoundingTeam(player.getId(),
                List.of("dev-01", "dev-02", "dev-03", "sales-01", "ops-01", "ops-02"));
        player.resume();
        return player;
    }

    private Player establishedPlayer(String username) {
        Player player = new Player(username, "hash");
        player.addCash(PlayerCompanyService.RECOMMENDED_INVESTMENT);
        player = playerRepository.save(player);
        foundationTestSupport.prepare(player);
        playerCompanyService.establish(player.getId(), "테스트AI", "인공지능 플랫폼", PlayerCompanyService.MINIMUM_INVESTMENT);
        foundationTestSupport.clearPreparationStaff(player);
        return player;
    }
}
