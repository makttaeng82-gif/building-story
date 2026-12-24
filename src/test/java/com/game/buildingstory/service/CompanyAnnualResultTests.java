package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** 연간 결산에 실리는 회사 성과와, 새 성장단계를 예전 저장 파일에 담을 수 있는지 확인한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-annual-result-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CompanyAnnualResultTests {
    private static final String OLD_REPORT = "1|B|900000000|100000000|125|3|5000000|행복빌라|2000000";

    @Autowired private CompanyAnnualResultService annualResultService;
    @Autowired private SettlementService settlementService;
    @Autowired private GameService gameService;
    @Autowired private CompanySchemaMigration migration;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private CompanyMonthlySettlementRepository settlementRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Player player;
    private PlayerCompany company;

    @BeforeEach
    void setUp() {
        player = playerRepository.save(new Player("annual_" + System.nanoTime(), "pw-hash"));
        while (player.getYear() < 3) {
            player.advanceDay();
        }
        company = companyRepository.save(new PlayerCompany(player, "결산 AI", "결산 플랫폼",
                800_000_000_000L, 799_700_000_000L, PlayerCompanyService.INITIAL_ISSUED_SHARES, 0));
    }

    @Test
    void sumsOnlyTheLastTwelveSettlementsAndComparesUsersWithLastYear() {
        assertThat(annualResultService.lastYear(player)).as("정산이 없던 해").isNull();
        for (int period = 10; period <= 24; period++) {
            settle(period, 100L, 10L, period == 12 ? 2_000_000L : null);
        }
        company.updateMarketResult(20_000_000L, 30.0, 3_000_000L, 0, 0, 100L);

        CompanyAnnualResult result = annualResultService.lastYear(player);

        assertThat(result.months()).isEqualTo(12);
        assertThat(result.revenue()).isEqualTo(1_200L);
        assertThat(result.operatingProfit()).isEqualTo(120L);
        assertThat(result.previousPaidUsers()).isEqualTo(2_000_000L);
        assertThat(result.paidUsers()).isEqualTo(3_000_000L);
        assertThat(result.promoted()).isFalse();
    }

    @Test
    void promotionRaisesTheGradeOnlyInTheYearItHappened() {
        settle(24, 100L, -10L, null);
        company.promoteGrowthStage(CompanyGrowthStage.MIDSIZE);

        settlementService.runDailySettlement(player);

        var report = gameService.annualReportView(player);
        // 순자산이 그대로인 해라 원래 등급은 B다.
        assertThat(report.grade()).isEqualTo("A");
        assertThat(report.company().stageName()).isEqualTo("중견기업");
        assertThat(report.company().gradeRaised()).isTrue();
        assertThat(report.company().profitPositive()).isFalse();
        assertThat(report.company().usersChangeText()).isEmpty();

        assertThat(annualResultService.lastYear(player).promoted())
                .as("지난 결산과 같은 단계면 다시 승급으로 세지 않는다").isFalse();
    }

    @Test
    void oldReportsStayReadableAndHistoryNeverOutgrowsItsColumn() {
        player.issueAnnualReport(1, 0L, OLD_REPORT);
        assertThat(gameService.annualReportView(player).company()).isNull();

        String longest = new CompanyAnnualResult("글로벌기업", 12, Long.MAX_VALUE, -Long.MAX_VALUE, 999_999_999L,
                999_999_999L, Long.MAX_VALUE, true, true).serialize();
        for (int year = 2; year <= 30; year++) {
            player.issueAnnualReport(year, 0L, year + OLD_REPORT.substring(1).replace("행복빌라", "가".repeat(40)) + longest);
        }
        playerRepository.saveAndFlush(player);
        assertThat(player.getAnnualReportHistory().length()).isLessThanOrEqualTo(4000);
        assertThat(gameService.annualReportHistory(player).getFirst().year()).isEqualTo(30);
        assertThat(gameService.annualReportHistory(player).getFirst().company().stageName()).isEqualTo("글로벌기업");
    }

    @Test
    void savesFromBeforeTheNewStageCanStoreIt() {
        String oldEnum = " ENUM('FOUNDED','GROWTH','LARGE','GLOBAL')";
        companyRepository.flush();
        jdbcTemplate.execute("ALTER TABLE player_company ALTER COLUMN growth_stage" + oldEnum);
        jdbcTemplate.execute("ALTER TABLE player_company ALTER COLUMN unseen_promotion_stage" + oldEnum);

        migration.run(null);

        company.promoteGrowthStage(CompanyGrowthStage.MIDSIZE);
        companyRepository.saveAndFlush(company);
        assertThat(jdbcTemplate.queryForObject("SELECT growth_stage || unseen_promotion_stage FROM player_company WHERE id = ?",
                String.class, company.getId())).isEqualTo("MIDSIZEMIDSIZE");
    }

    private void settle(int period, long revenue, long profit, Long users) {
        CompanyMonthlySettlement settlement = new CompanyMonthlySettlement(company, period, period / 12 + 1, period % 12 + 1,
                revenue, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, profit, 0, 0, 0, profit, 0, 0, 0);
        ReflectionTestUtils.setField(settlement, "paidUsers", users);
        settlementRepository.saveAndFlush(settlement);
    }
}
