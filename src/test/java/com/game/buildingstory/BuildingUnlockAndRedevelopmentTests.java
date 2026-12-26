package com.game.buildingstory;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.BuildingUnlockService;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.RedevelopmentAnnouncement;
import com.game.buildingstory.service.SettlementService;
import com.game.buildingstory.service.TitleService;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:unlock-redevelopment;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class BuildingUnlockAndRedevelopmentTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private GameService gameService;
    @Autowired private GameEventRepository gameEventRepository;
    @Autowired private BuildingUnlockService buildingUnlockService;
    @Autowired private SettlementService settlementService;
    @Autowired private TitleService titleService;

    private Player player;
    private MockHttpSession session;

    @BeforeEach
    void startGame() {
        player = new Player("unlock-redevelopment", "pw-hash");
        player.completeSecretaryProfileSetup();
        playerRepository.save(player);
        gameService.completeStory(player.getId());
        player.resume();
        session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
    }

    @Test
    void reputationFromAnySourceAnnouncesTheNewBuildingsOnce() {
        player.addReputation(100);

        assertThat(buildingUnlockService.announceDue(player)).isTrue();
        GameEvent event = gameService.activeEvent(player).orElseThrow();
        assertThat(event.getTitle()).isEqualTo("새 건물이 해금되었습니다");
        assertThat(event.getBody()).contains("청주 복대동 구식 오피스텔", "청주 율량동 소형 아파트").doesNotContain("가경동");
        assertThat(buildingUnlockService.announceDue(player)).isFalse();

        player.addReputation(-50);
        assertThat(buildingUnlockService.announceDue(player)).isFalse();
        player.addReputation(50);
        assertThat(buildingUnlockService.announceDue(player)).isFalse();
    }

    @Test
    void saveFromBeforeThisRecordIsNotFloodedWithOldBuildings() {
        ReflectionTestUtils.setField(player, "announcedUnlockReputation", null);
        player.setReputationForTest(200);

        assertThat(buildingUnlockService.announceDue(player)).isFalse();
        assertThat(gameService.activeEvent(player)).isEmpty();
    }

    @Test
    void buildingsAfterSejongTwoWaitForResignationAndOpenTogetherAfterIt() {
        player.setReputationForTest(1_300);
        assertThat(buildingUnlockService.announceDue(player)).isTrue();
        assertThat(gameService.activeEvent(player).orElseThrow().getBody()).doesNotContain("세종");
        assertThat(titleService.sync(player).nextProgressText()).contains("퇴사 필요");

        ReflectionTestUtils.setField(player, "employed", false);
        assertThat(buildingUnlockService.announceDue(player)).isTrue();
        assertThat(gameService.activeEvent(player).orElseThrow().getBody())
                .contains("세종 도담동 아파트 2채", "세종 어진동 오피스텔 4실", "세종 고운동 상가주택");
        assertThat(titleService.sync(player).nextProgressText()).doesNotContain("퇴사 필요");
    }

    @Test
    void employedPlayerKeepsAccessToCitiesAlreadyVisited() {
        player.setReputationForTest(5_000);
        assertThat(gameService.cityUnlocks(player)).containsEntry("세종", true).containsEntry("대전", false);
        assertThat(gameService.cityUnlockHint(player, "대전")).isEqualTo("퇴사 필요");
        assertThat(gameService.changeCity(player.getId(), "대전")).isEqualTo("아직 해금되지 않은 도시");

        player.claimGovernmentCityGrant("대전");
        assertThat(gameService.cityUnlocks(player)).containsEntry("대전", true).containsEntry("부산", false);
        gameService.changeCity(player.getId(), "대전");
        assertThat(player.getCurrentCity()).isEqualTo("대전");
    }

    @Test
    void finalRedevelopmentResultStopsTheCityAndShowsTheSceneWithTheRealChange() throws Exception {
        for (String stage : new String[] {"BUILDER_WON", "SAFETY_HOLD"}) {
            OwnedBuilding building = decide(stage, false);
            RedevelopmentAnnouncement result = RedevelopmentAnnouncement.of(gameService.activeEvent(player).orElseThrow());

            assertThat(result.fromStage()).isEqualTo(stage);
            assertThat(building.getReconstructionStage()).isEqualTo(result.approved() ? "APPROVED" : "CANCELLED");
            assertThat(result.valueBonusPercent()).isEqualTo(building.getReconstructionValueBonusPercent());
            assertThat(result.valueAfter() > result.valueBefore()).isEqualTo(result.approved());
            assertThat(result.incomeAfter() > result.incomeBefore()).isEqualTo(result.approved());
            assertThat(player.isPaused()).isTrue();
            mockMvc.perform(get("/main").param("view", "city").session(session)).andExpect(content().string(allOf(
                    containsString("data-redevelopment-scene"),
                    containsString(result.approved() ? "재개발 확정" : "재개발 백지화"),
                    containsString("BUILDER_WON".equals(stage) ? "건설사 수주" : "안전진단 보류"),
                    not(containsString("class=\"event-modal\"")))));

            long eventId = gameService.activeEvent(player).orElseThrow().getId();
            gameService.completeEvent(player.getId(), eventId);
            assertThat(gameService.activeEvent(player)).isEmpty();
            // 같은 건물로 두 번째 경우를 보려고 건물당 한 번뿐인 이벤트 이름을 비운다.
            ReflectionTestUtils.setField(gameEventRepository.findById(eventId).orElseThrow(), "eventKey", "used_" + eventId);
        }
    }

    @Test
    void resultDecidedOnAnotherScreenDoesNotPauseAndWaitsForTheCity() {
        decide("BUILDER_WON", true);

        assertThat(player.isPaused()).isFalse();
        assertThat(RedevelopmentAnnouncement.of(gameService.activeEvent(player).orElseThrow())).isNotNull();
    }

    @Test
    void resultOnADayWithAnotherEventShowsBothOneAfterAnother() {
        player.addReputation(100);
        assertThat(buildingUnlockService.announceDue(player)).isTrue();
        long unlockId = gameService.activeEvent(player).orElseThrow().getId();
        decide("BUILDER_WON", false);

        GameEvent first = gameService.activeEvent(player).orElseThrow();
        assertThat(RedevelopmentAnnouncement.of(first)).isNotNull();
        gameService.completeEvent(player.getId(), first.getId());
        assertThat(gameService.activeEvent(player).orElseThrow().getId()).isEqualTo(unlockId);
        assertThat(player.isPaused()).isTrue();
        gameService.completeEvent(player.getId(), unlockId);
        assertThat(gameService.activeEvent(player)).isEmpty();
        assertThat(player.isPaused()).isFalse();
    }

    private OwnedBuilding decide(String stage, boolean anotherScreen) {
        OwnedBuilding building = gameService.allOwnedBuildings(player).getFirst();
        ReflectionTestUtils.setField(building, "reconstructionValueBonusPercent", 0);
        ReflectionTestUtils.setField(building, "reconstructionRentBonusPercent", 0);
        building.updateReconstruction(stage, "BUILDER_WON".equals(stage) ? 30 : -5, 0, player.getElapsedDays());
        settlementService.runDailySettlement(player, anotherScreen);
        return building;
    }
}
