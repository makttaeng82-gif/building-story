package com.game.buildingstory.service;

import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** 매월 1일 기록과 "왜 변했나"가 실제 순자산 변화와 맞는지 확인한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:asset-flow-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class AssetFlowTests {
    private static final long EOK = 100_000_000L;

    @Autowired private AssetYearService assetYears;
    @Autowired private AssetFlowService assetFlow;
    @Autowired private NetWorthService netWorth;
    @Autowired private PlayerRepository players;
    @Autowired private OwnedBuildingRepository buildings;
    @Autowired private MonthlyRecordRepository records;
    @Autowired private PlayerCompanyRepository companies;
    @Autowired private CompanySettlementService companySettlements;

    private Player player;

    @BeforeEach
    void setUp() {
        player = players.save(new Player("asset_" + System.nanoTime(), "pw-hash"));
        while (player.getYear() < 2) player.advanceDay();
        player.addCash(9_000 * EOK);
    }

    @Test
    void explainsAMonthWithPurchaseDepositAndCompanyMoneyWithoutCallingThemLosses() {
        assertThat(view().lastMonth()).isNull();
        settleMonth();
        assertThat(view().lastMonth()).as("비교할 앞 달이 없다").isNull();

        // 같은 1일이라도 기록 뒤에 생긴 일은 다음 달에 센다.
        spend(RecordType.LUXURY_ITEM, "나를 위한 선물", 1 * EOK);
        buildings.save(new OwnedBuilding(player, "서울", null, "빌라", "시험 빌라", 50 * EOK, 50 * EOK, EOK / 10, 0, 0L));
        spend(RecordType.BUILDING_BUY, "현금구매", 51 * EOK);
        receive(RecordType.RENT_INCOME, "월세 정산", 9 * EOK);
        spend(RecordType.PROPERTY_MANAGER, "관리직원 월급", 2 * EOK);
        spend(RecordType.REPAIR_COMPLETE, "리모델링 완료", 3 * EOK);
        spend(RecordType.BUILDING_BUY, "경매 패찰", 4 * EOK);
        PlayerCompany company = companies.save(new PlayerCompany(player, "시험 AI", "시험 서비스",
                800 * EOK, 797 * EOK, PlayerCompanyService.INITIAL_ISSUED_SHARES, 0));
        assertThat(companySettlements.contributeAndResume(player.getId(), 3_000 * EOK)).startsWith("개인 유상증자 완료");
        nextMonth();
        settleMonth();

        var row = assetYears.lastMonth(player);
        assertThat(row.getRent()).isEqualTo(9 * EOK);
        assertThat(row.getUpkeep()).isEqualTo(-2 * EOK);
        assertThat(row.getRemodel()).isEqualTo(-3 * EOK);
        assertThat(row.getBuildingCost()).isEqualTo(-4 * EOK);
        assertThat(row.getBuildingValue()).as("중개 비용만큼만 줄었다").isEqualTo(-1 * EOK);
        assertThat(row.getLiving()).isEqualTo(-1 * EOK);
        assertThat(row.getCompanyOut()).isEqualTo(-3_000 * EOK);
        assertThat(row.getOther()).as("설명 못 한 돈").isZero();

        var change = view().lastMonth();
        assertThat(change.periodText()).isEqualTo("1월 1일 → 2월 1일");
        assertThat(change.causes()).hasSize(3);
        assertThat(change.causes().getFirst().label()).isEqualTo("월세 수입");
        assertThat(change.companyMoves()).singleElement()
                .satisfies(move -> assertThat(move.amountText()).isEqualTo("3,000억"));
        assertThat(company.getPlayerShares()).isPositive();
    }

    @Test
    void countsTheSameMonthOnlyOnceAndDoesNotCompareAcrossASkippedMonth() {
        settleMonth();
        settleMonth();
        nextMonth();
        nextMonth();
        settleMonth();
        assertThat(assetYears.lastMonth(player)).isNull();
        nextMonth();
        settleMonth();
        assertThat(assetYears.lastMonth(player)).isNotNull();
    }

    @Test
    void yearSummaryStartsFromTheFirstRecordedMonthAndGivesJanuaryRentToLastYear() {
        OwnedBuilding building = buildings.save(
                new OwnedBuilding(player, "서울", 1, "빌라", "효자 빌라", 50 * EOK, 50 * EOK, EOK, 0, 0L));
        while (player.getMonth() < 10) nextMonth();
        settleMonth();
        for (int month = 0; month < 3; month++) {
            nextMonth();
            receive(RecordType.RENT_INCOME, "월세 정산", 2 * EOK);
            building.addSettledRent(2 * EOK);
            settleMonth();
        }

        assertThat(player.getYear()).isEqualTo(3);
        AssetYearSummary summary = assetYears.completedYear(player, 2);
        assertThat(summary.recordedMonths()).isEqualTo(3);
        assertThat(summary.firstMonth()).isEqualTo(10);
        assertThat(summary.rentIncome()).isEqualTo(6 * EOK);
        assertThat(summary.topBuilding().name()).isEqualTo("효자 빌라");
        assertThat(summary.topBuilding().rent()).isEqualTo(6 * EOK);

        building.addYearRent(EOK);
        assertThat(building.yearRent(3)).as("1월 1일 정산 뒤에 받은 선금은 새해 몫").isEqualTo(EOK);
        assertThat(assetYears.completedYear(player, 1).recordedMonths()).isZero();
    }

    @Test
    void monthViewHidesEmptyRowsAndKeepsMovedMoneyOutOfTheTotal() {
        receive(RecordType.RENT_INCOME, "월세 정산", 5 * EOK);
        receive(RecordType.RENT_INCOME, "반전세 보증금 수령", 7 * EOK);
        spend(RecordType.LOAN_PAYMENT, "대출 부분상환", 4 * EOK);
        spend(RecordType.BUILDING_BUY, "경매 참가비", EOK);
        records.save(new MonthlyRecord(player, RecordType.SECRETARY_SALARY, "비서 월급", -EOK, 0, null, "비서 · 법인 지급"));

        var month = view().month();

        assertThat(month.totalText()).isEqualTo("+4억원");
        assertThat(month.groups()).hasSize(2);
        assertThat(month.groups().getFirst().rows()).extracting(AssetFlowView.Row::label)
                .containsExactly("월세 수입", "경매 비용·위약금");
        assertThat(month.groups().getLast().rows()).extracting(AssetFlowView.Row::label)
                .containsExactly("세입자 보증금", "대출 원금");
        assertThat(month.expected()).singleElement()
                .satisfies(row -> assertThat(row.amountText()).isEqualTo("약 +3억"));
        assertThat(view().stake()).isNull();
    }

    @Test
    void keepsTheThreeBiggestMomentsInDateOrder() {
        assertThat(AssetMoments.ofYear(Stream.of("20|2|대출 하나를 다 갚았어요", null, "50|3|새 건물 · A|B",
                "90|7|직장을 그만두고 건물주로 나섰어요", "60|9|경매로 새 건물 · C")))
                .containsExactly(new AnnualReviewView.Moment("3월", "새 건물 · A|B"),
                        new AnnualReviewView.Moment("7월", "직장을 그만두고 건물주로 나섰어요"),
                        new AnnualReviewView.Moment("9월", "경매로 새 건물 · C"));
    }

    @Test
    void shortensMoneyForAGlance() {
        assertThat(AssetFlowService.plain(9_500L)).isEqualTo("9,500");
        assertThat(AssetFlowService.plain(32_000_000L)).isEqualTo("3,200만");
        assertThat(AssetFlowService.plain(99_999_999L)).isEqualTo("1억");
        assertThat(AssetFlowService.plain(720_000_000L)).isEqualTo("7.2억");
        assertThat(AssetFlowService.plain(8_244_000_000L)).isEqualTo("82.4억");
        assertThat(AssetFlowService.plain(9_999_000_000L)).isEqualTo("100억");
        assertThat(AssetFlowService.plain(1_964_000_000_000L)).isEqualTo("1조 9,640억");
        assertThat(AssetFlowService.plain(999_999_000_000L)).isEqualTo("1조");
        assertThat(AssetFlowService.signed(-800_000_000L)).isEqualTo("−8억");
    }

    private AssetFlowView view() {
        return assetFlow.view(player, netWorthNow(), new AssetFlowService.Expected(3 * EOK, 0, 0, 0), List.of(), Map.of());
    }

    private long netWorthNow() {
        return netWorth.snapshot(player, buildings.findByPlayerOrderById(player)).total();
    }

    private void settleMonth() {
        assetYears.recordMonth(player, netWorth.snapshot(player, buildings.findByPlayerOrderById(player)));
    }

    private void nextMonth() {
        do player.advanceDay(); while (player.getDay() != 1);
    }

    private void spend(RecordType type, String title, long amount) {
        assertThat(player.spendCash(amount)).isTrue();
        records.save(new MonthlyRecord(player, type, title, -amount, 0, "시험 빌라", ""));
    }

    private void receive(RecordType type, String title, long amount) {
        player.addCash(amount);
        records.save(new MonthlyRecord(player, type, title, amount, 0, "시험 빌라", ""));
    }
}
