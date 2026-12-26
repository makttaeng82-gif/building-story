package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedGiftItem;
import com.game.buildingstory.domain.OwnedPropertyManager;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.SecretaryTenantEvent;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedGiftItemRepository;
import com.game.buildingstory.repo.OwnedPropertyManagerRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.SecretaryTenantEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:secretary-recruit-tests;DB_CLOSE_DELAY=-1")
@Transactional
class SecretaryRecruitServiceTests {
    @Autowired private SecretaryRecruitService recruit;
    @Autowired private SecretaryRecruitMigration migration;
    @Autowired private EventFlowService events;
    @Autowired private SecretaryOperationsService operations;
    @Autowired private BuildingTradeService trades;
    @Autowired private CompanyFoundationStoryService foundationStory;
    @Autowired private PlayerRepository players;
    @Autowired private OwnedBuildingRepository buildings;
    @Autowired private OwnedSecretaryRepository secretaries;
    @Autowired private OwnedPropertyManagerRepository managers;
    @Autowired private SecretaryTenantEventRepository oldEvents;
    @Autowired private GameEventRepository gameEvents;
    @Autowired private OwnedGiftItemRepository oldGifts;
    @Autowired private CompanyPhoneService phone;
    @Autowired private SecretaryProfileService profiles;
    @Autowired private MonthlyRecordRepository records;

    private Player player;

    @BeforeEach
    void setUp() {
        player = players.save(new Player("recruit-" + System.nanoTime(), "hash"));
    }

    @Test
    void firstBuildingMeetsNobodyAndSecondBuildingMeetsTheCitysSecretaryOnce() {
        own("세종", 1);
        recruit.evaluate(player, false);
        assertThat(active()).isEmpty();

        OwnedBuilding second = own("세종", 2);
        recruit.evaluate(player, false);

        GameEvent scene = active().orElseThrow();
        assertThat(scene.getEffectKey()).isEqualTo("SECRETARY_SCENE:MEET:secretary-2");
        assertThat(scene.getTitle()).isEqualTo("절반짜리 관리비");
        assertThat(scene.getBody()).contains("설하은이 측정기를 들고").doesNotContain("{");
        assertThat(player.isPaused()).isTrue();

        events.completeEvent(player.getId(), scene.getId());
        assertThat(recruit.bonds(player).get("secretary-2").isMet()).isTrue();
        assertThat(secretaries.findByPlayerOrderById(player)).isEmpty();
        assertThat(second.isOccupied()).isFalse();

        buildings.delete(second);
        own("세종", 2);
        player.advanceDay();
        recruit.evaluate(player, false);
        assertThat(active()).isEmpty();
    }

    @Test
    void meetsOnePersonADayInCityOrder() {
        own("대전", 2);
        own("청주", 2);
        recruit.evaluate(player, false);
        assertThat(active().orElseThrow().getEffectKey()).endsWith("secretary-1");
        events.completeEvent(player.getId(), active().orElseThrow().getId());

        recruit.evaluate(player, false);
        assertThat(active()).isEmpty();
        player.advanceDay();
        recruit.evaluate(player, false);
        assertThat(active().orElseThrow().getEffectKey()).endsWith("secretary-3");
    }

    @Test
    void auctionInProgressDelaysTheMeeting() {
        own("청주", 2);
        recruit.evaluate(player, true);
        assertThat(active()).isEmpty();
    }

    @Test
    void joiningAssignsTheHomeCityAndKeepsTheOldReputationReward() {
        int before = player.getReputation();
        OwnedSecretary joined = recruit.join(player, "secretary-4");

        assertThat(joined.getAssignedCity()).isEqualTo("부산");
        assertThat(joined.getAffinity()).isEqualTo(5);
        assertThat(joined.getProficiency()).isEqualTo(17);
        assertThat(player.getReputation() - before).isEqualTo(1_000);

        recruit.join(player, "secretary-4");
        assertThat(secretaries.findByPlayerOrderById(player)).hasSize(1);
        assertThat(player.getReputation() - before).isEqualTo(1_000);
    }

    @Test
    void chiefMovesIntoSeoulFourWhicheverComesFirst() {
        OwnedBuilding home = own("서울", 4);
        assertThat(recruit.reservedForSecretary(player, home)).isTrue();
        recruit.join(player, "secretary-6");
        assertThat(home.getResidentSecretaryKey()).isEqualTo("secretary-6");

        player = players.save(new Player("recruit-chief-first", "hash"));
        recruit.join(player, "secretary-6");
        OwnedBuilding later = own("서울", 4);
        recruit.evaluate(player, false);
        assertThat(later.getResidentSecretaryKey()).isEqualTo("secretary-6");
    }

    @Test
    void chiefWaitsUntilAnExistingTenantLeavesSeoulFour() {
        OwnedBuilding home = own("서울", 4);
        home.moveIn(1);
        recruit.join(player, "secretary-6");
        assertThat(home.isSecretaryResident()).isFalse();

        home.moveOut();
        recruit.evaluate(player, false);
        assertThat(home.isSecretaryResident()).isTrue();
    }

    @Test
    void foundationComicWaitsForTheChiefUnlessSeoulThreeIsOwned() {
        own("서울", 2);
        assertThat(foundationStory.evaluateOnSeoulEntry(player)).isFalse();
        own("서울", 3);
        assertThat(foundationStory.evaluateOnSeoulEntry(player)).isTrue();

        player = players.save(new Player("recruit-comic", "hash"));
        own("서울", 2);
        recruit.join(player, "secretary-6");
        assertThat(foundationStory.evaluateOnSeoulEntry(player)).isTrue();
    }

    @Test
    void unpaidSecretaryStopsWorkingThenTakesLeaveAndReturnsAfterBackPay() {
        OwnedSecretary secretary = recruit.join(player, "secretary-1");
        assertThat(operations.rentBonusPercent(player, "청주")).isPositive();

        operations.processSalaries(player);
        assertThat(secretary.isOnLeave()).isFalse();
        assertThat(operations.rentBonusPercent(player, "청주")).isZero();

        operations.processSalaries(player);
        operations.processSalaries(player);
        assertThat(secretary.isOnLeave()).isTrue();
        assertThat(secretary.getUnpaidSalaryMonths()).isEqualTo(2);
        assertThat(secretary.getAssignedCity()).isEqualTo("청주");
        assertThat(player.getCash()).isZero();
        assertThat(operations.totalMonthlySalary(player)).isZero();
        assertThat(operations.trainSecretary(player.getId(), secretary.getId())).contains("휴직");

        long pay = operations.backPay(secretary);
        assertThat(operations.returnFromLeave(player.getId(), secretary.getId())).contains("부족");
        player.addCash(pay);
        assertThat(operations.returnFromLeave(player.getId(), secretary.getId())).contains("돌아왔습니다");
        assertThat(player.getCash()).isZero();
        assertThat(secretary.isOnLeave()).isFalse();
        assertThat(operations.rentBonusPercent(player, "청주")).isPositive();
    }

    @Test
    void oldSaveKeepsGrowthMovesSecretariesHomeAndDoesNotReplayScenes() {
        OwnedSecretary first = secretaries.save(new OwnedSecretary(player, "secretary-1", 30));
        first.startAffinityAt(28);
        first.assignTo("서울");
        OwnedSecretary second = secretaries.save(new OwnedSecretary(player, "secretary-2", 12));
        managers.save(new OwnedPropertyManager(player, "세종"));
        own("청주", 2);
        own("세종", 2);

        migration.migrate(player);

        assertThat(first.getAssignedCity()).isEqualTo("청주");
        assertThat(first.getProficiency()).isEqualTo(30);
        assertThat(first.getAffinity()).isEqualTo(28);
        assertThat(second.getAssignedCity()).isNull();
        player.advanceDay();
        recruit.evaluate(player, false);
        assertThat(active()).isEmpty();
    }

    @Test
    void oldTenantsLeaveWithoutLosingRentAndTheBuildingCanBeSold() {
        OwnedBuilding room = own("청주", 1);
        room.moveInSecretaryTenant("secretary-1");
        oldEvents.save(new SecretaryTenantEvent(player, room, "secretary-1", "청주", 1));
        OwnedBuilding seoul = own("서울", 1);
        seoul.moveInSecretaryTenant("secretary-6");
        oldEvents.save(new SecretaryTenantEvent(player, seoul, "secretary-6", "서울", 1));
        GameEvent window = gameEvents.save(new GameEvent(player, "secretary_request_secretary-1", "부탁", "본문",
                "/x.png", "SECRETARY_TENANT_REQUEST:secretary-1", "확인"));
        player.pause();

        migration.migrate(player);

        assertThat(window.getStatus()).isEqualTo(GameEventStatus.COMPLETED);
        assertThat(player.isPaused()).isFalse();
        for (OwnedBuilding building : java.util.List.of(room, seoul)) {
            assertThat(building.isOccupied()).isTrue();
            assertThat(building.isProtectedTenant()).isFalse();
            assertThat(building.isSecretaryResident()).isFalse();
        }
        assertThat(oldEvents.findByPlayer(player)).isEmpty();
        assertThat(secretaries.findByPlayerOrderById(player)).isEmpty();

        own("청주", 2);
        recruit.evaluate(player, false);
        assertThat(active().orElseThrow().getEffectKey()).endsWith("MEET:secretary-1");
    }

    @Test
    void secretaryWhoseFavorWasAlreadyPaidJoinsDuringMigration() {
        OwnedBuilding apartment = own("세종", 2);
        apartment.moveInSecretaryTenant("secretary-2");
        SecretaryTenantEvent event = new SecretaryTenantEvent(player, apartment, "secretary-2", "세종", 1);
        event.makeHireAvailable();
        oldEvents.save(event);

        migration.migrate(player);

        assertThat(secretaries.findByPlayerAndSecretaryKey(player, "secretary-2").orElseThrow().getAssignedCity())
                .isEqualTo("세종");
        assertThat(apartment.isSecretaryResident()).isFalse();
    }

    @Test
    void updateNoticeComesBeforeTheChiefsResidenceScene() {
        managers.save(new OwnedPropertyManager(player, "서울"));
        OwnedBuilding old = own("서울", 1);
        old.moveInSecretaryTenant("secretary-6");
        own("서울", 4);
        SecretaryTenantEvent event = new SecretaryTenantEvent(player, old, "secretary-6", "서울", 1);
        event.makeHireAvailable();
        oldEvents.save(event);

        migration.upgrade(player);

        GameEvent notice = events.activeEvent(player).orElseThrow();
        assertThat(notice.getEffectKey()).isEqualTo("SECRETARY_UPDATE");
        assertThat(notice.getBody()).contains("secretary-6|합류 · 기업 합류 대기");
        events.completeEvent(player.getId(), notice.getId());
        assertThat(events.activeEvent(player).orElseThrow().getEffectKey()).isEqualTo("CHIEF_RESIDENCE");
        assertThat(player.isPaused()).isTrue();
    }

    @Test
    void oldSaveIsToldOnceWhatTheUpdateChanged() {
        secretaries.save(new OwnedSecretary(player, "secretary-1", 30)).assignTo("청주");
        secretaries.save(new OwnedSecretary(player, "secretary-3", 12)).assignTo("부산");
        own("부산", 1).moveInSecretaryTenant("secretary-4");
        oldGifts.save(new OwnedGiftItem(player, "coffee-beans", 2));

        migration.upgrade(player);

        GameEvent notice = active().orElseThrow();
        assertThat(notice.getEffectKey()).isEqualTo("SECRETARY_UPDATE");
        assertThat(notice.getBody().split("\n")).containsExactly(
                "이제 비서마다 맡은 도시가 정해져 있습니다.",
                "secretary-3|부산 → 대전",
                "secretary-4|세입자에서 나감 · 부산 2호 건물에서 다시 만남",
                "상점에서 사 둔 선물은 현금 300,000원으로 돌려드렸습니다.",
                "선물은 이제 휴대폰 1:1 문자에서 바로 전합니다.");
        assertThat(player.isPaused()).isTrue();
        events.completeEvent(player.getId(), notice.getId());
        assertThat(player.isPaused()).isFalse();
        assertThat(active()).isEmpty();
    }

    @Test
    void oldSaveWithNothingChangedGetsNoNotice() {
        secretaries.save(new OwnedSecretary(player, "secretary-1", 30)).assignTo("청주");
        migration.upgrade(player);
        assertThat(active()).isEmpty();
        assertThat(player.isPaused()).isFalse();
    }

    @Test
    void chiefAlreadyLivingInSeoulFourStaysThroughMigration() {
        secretaries.save(new OwnedSecretary(player, "secretary-6", 27));
        OwnedBuilding home = own("서울", 4);
        home.moveInSecretaryTenant("secretary-6");
        migration.migrate(player);
        assertThat(home.getResidentSecretaryKey()).isEqualTo("secretary-6");
    }

    @Test
    void hiredChiefLeftInSeoulOneByAnOldSaveMovesOut() {
        secretaries.save(new OwnedSecretary(player, "secretary-6", 27));
        OwnedBuilding old = own("서울", 1);
        old.moveInSecretaryTenant("secretary-6");
        migration.migrate(player);
        assertThat(old.isSecretaryResident()).isFalse();
        assertThat(old.isOccupied()).isTrue();
    }

    @Test
    void openFirstTenantWindowClosesWithAnOrdinaryTenant() {
        OwnedBuilding room = own("청주", 1);
        GameEvent window = gameEvents.save(new GameEvent(player, "first_tenant_intro", "오래된 후배의 연락", "본문",
                "/x.png", GameEventCatalog.EFFECT_FIRST_TENANT_MOVE_IN, "확인"));
        migration.migrate(player);
        assertThat(window.getStatus()).isEqualTo(GameEventStatus.COMPLETED);
        assertThat(room.isOccupied()).isTrue();
        assertThat(room.isProtectedTenant()).isFalse();
    }

    @Test
    void anotherOpenWindowKeepsTheGamePausedAfterMigration() {
        gameEvents.save(new GameEvent(player, "secretary_request_secretary-1", "부탁", "본문",
                "/x.png", "SECRETARY_TENANT_REQUEST:secretary-1", "확인"));
        gameEvents.save(new GameEvent(player, "city_open_test", "세종", "본문", "/x.png", "CITY_OPEN:세종", "확인"));
        player.pause();
        migration.migrate(player);
        assertThat(active()).isPresent();
        assertThat(player.isPaused()).isTrue();
    }

    @Test
    void chiefResidenceCannotChangeContractBeforeTheChiefJoins() {
        OwnedBuilding home = own("서울", 4);
        assertThat(trades.toggleBuildingDepositMode(player.getId(), home.getId(), true)).contains("사택");
        assertThat(home.isDepositMode()).isFalse();
    }

    @Test
    void secretaryWithOneUnpaidMonthIsNotReadyForTheCompany() {
        OwnedSecretary secretary = secretaries.save(new OwnedSecretary(player, "secretary-1", 30));
        secretary.startAffinityAt(30);
        assertThat(operations.readySecretaryCount(player)).isEqualTo(1);
        secretary.recordUnpaidSalary();
        assertThat(operations.readySecretaryCount(player)).isZero();
    }

    @Test
    void oldSaveWithUnpaidMaximumSecretaryDoesNotOpenTheFoundingWindowAfterPaying() {
        OwnedSecretary secretary = secretaries.save(new OwnedSecretary(player, "secretary-1", 30));
        secretary.startAffinityAt(30);
        secretary.recordUnpaidSalary();
        migration.migrate(player);
        secretary.recordSalaryPaid();
        recruit.evaluate(player, false);
        assertThat(active()).isEmpty();
        assertThat(recruit.bonds(player).get("secretary-1").isFoundingMember()).isTrue();
    }

    @Test
    void foundingWindowOpensOncePerReadySecretaryAndCountsTheMembers() {
        OwnedSecretary first = secretaries.save(new OwnedSecretary(player, "secretary-1", 30));
        OwnedSecretary second = secretaries.save(new OwnedSecretary(player, "secretary-2", 30));
        first.startAffinityAt(30);
        second.startAffinityAt(29);
        second.recordUnpaidSalary();

        recruit.evaluate(player, false);
        GameEvent scene = active().orElseThrow();
        assertThat(scene.getEffectKey()).isEqualTo("SECRETARY_SCENE:READY:secretary-1");
        assertThat(scene.getTitle()).isEqualTo("낡은 수첩");
        assertThat(recruit.foundingMembers(player, "secretary-1").count()).isEqualTo(1);
        assertThat(recruit.foundingMembers(player, "secretary-1").members())
                .extracting(SecretaryRecruitService.FoundingMember::name)
                .containsExactly("설아름", "???", "???", "???", "???", "???");
        events.completeEvent(player.getId(), scene.getId());

        second.startAffinityAt(30);
        recruit.evaluate(player, false);
        assertThat(active()).isEmpty();
        second.recordSalaryPaid();
        recruit.evaluate(player, false);
        assertThat(active().orElseThrow().getEffectKey()).endsWith("READY:secretary-2");
        assertThat(recruit.foundingMembers(player, "secretary-2").count()).isEqualTo(2);
        events.completeEvent(player.getId(), active().orElseThrow().getId());
        recruit.evaluate(player, false);
        assertThat(active()).isEmpty();
    }

    @Test
    void oldSaveDoesNotReplayTheFoundingWindow() {
        secretaries.save(new OwnedSecretary(player, "secretary-1", 30)).startAffinityAt(30);
        migration.migrate(player);
        recruit.evaluate(player, false);
        assertThat(active()).isEmpty();
        assertThat(recruit.foundingMembers(player, "secretary-2").count()).isEqualTo(2);
    }

    @Test
    void phoneDoesNotCallTheChiefsResidenceAVacancyBeforeSheJoins() {
        own("서울", 4);
        assertThat(phoneView().realEstateSummary().vacantCount()).isZero();
        assertThat(phoneView().realEstateSummary().buildings().getFirst().status()).isEqualTo("사택 예정");

        own("서울", 1);
        assertThat(phoneView().realEstateSummary().vacantCount()).isEqualTo(1);
    }

    @Test
    void secretaryOnLeaveOrWithoutABuildingDoesNotReportFromTheCity() {
        own("청주", 1);
        OwnedSecretary secretary = recruit.join(player, "secretary-1");
        assertThat(phoneView().chatThreads()).anyMatch(thread -> thread.topicTag().contains("청주 공실"));

        secretary.recordUnpaidSalary();
        secretary.recordUnpaidSalary();
        secretary.takeLeave();
        assertThat(phoneView().chatThreads()).isEmpty();

        assertThat(operations.leadSecretaryName(player)).isNull();

        recruit.join(player, "secretary-2");
        assertThat(operations.leadSecretaryName(player)).isEqualTo("설하은");
        assertThat(phoneView().chatThreads()).isNotEmpty()
                .noneMatch(thread -> thread.messages().stream().anyMatch(message -> "secretary-1".equals(message.speakerKey())))
                .noneMatch(thread -> thread.messages().stream().anyMatch(message -> message.text().contains("0채")));
    }

    @Test
    void recordsUseTheNameThePlayerChose() {
        profiles.configure(player.getId(), List.of(new SecretaryProfileService.Change("secretary-1", "김민지", "회사원", null, false)));
        OwnedSecretary secretary = recruit.join(player, "secretary-1");
        player.addCash(100_000_000L);

        assertThat(operations.trainSecretary(player.getId(), secretary.getId())).startsWith("김민지 비서");
        operations.processSalaries(player);
        assertThat(records.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, 1))
                .hasSize(3).allMatch(record -> record.getMemo().contains("김민지"));
    }

    private CompanyPhoneService.PhoneView phoneView() {
        return phone.buildUniversalPhoneView(new CompanyPhoneService.UniversalInput(
                player, "city", false, false, buildings.findByPlayerOrderById(player), List.of(), 0L,
                secretaries.findByPlayerOrderById(player), List.of(), List.of(), null, 0, Map.of(), Map.of()));
    }

    private OwnedBuilding own(String city, int slot) {
        return buildings.save(new OwnedBuilding(player, city, slot, "건물", city + slot, 100_000_000L, 0L, 1_000_000L, 5));
    }

    private Optional<GameEvent> active() {
        return gameEvents.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE);
    }
}
