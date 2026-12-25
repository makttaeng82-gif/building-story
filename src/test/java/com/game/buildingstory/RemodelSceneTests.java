package com.game.buildingstory;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.BuildingRemodel;
import com.game.buildingstory.service.GameService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** 리모델링 반짝임: 공사가 끝난 건물 한 채에만 단계와 오른 월세를 넘긴다. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:remodel-scene;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class RemodelSceneTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private GameService gameService;

    private Player player;
    private OwnedBuilding building;

    @BeforeEach
    void startGame() {
        player = new Player("remodel-scene", "pw-hash");
        player.completeSecretaryProfileSetup();
        playerRepository.save(player);
        gameService.completeStory(player.getId());
        building = gameService.allOwnedBuildings(player).getFirst();
        ReflectionTestUtils.setField(building, "occupied", true);
        ReflectionTestUtils.setField(player, "cash", 100_000_000_000L);
    }

    @Test
    void everyUpgradeReportsItsLevelAndTheRentShownOnTheCard() {
        for (int level = 1; level <= 3; level++) {
            age();
            long before = gameService.effectiveMonthlyRent(player, building);
            BuildingRemodel remodel = gameService.remodelBuilding(player.getId(), building.getId()).remodel();

            assertThat(remodel.look()).isEqualTo(level);
            assertThat(remodel.rentBefore()).isEqualTo(before);
            assertThat(remodel.rentAfter()).isEqualTo(gameService.effectiveMonthlyRent(player, building)).isGreaterThan(before);
        }
        age();
        BuildingRemodel maintenance = gameService.remodelBuilding(player.getId(), building.getId()).remodel();
        assertThat(maintenance.look()).isZero();
        assertThat(maintenance.rentAfter()).isEqualTo(maintenance.rentBefore());
    }

    @Test
    void rejectedWorkHasNoScene() {
        var tooNew = gameService.remodelBuilding(player.getId(), building.getId());
        assertThat(tooNew.remodel()).isNull();
        assertThat(tooNew.message()).contains("신축");

        age();
        ReflectionTestUtils.setField(player, "cash", 0L);
        var tooPoor = gameService.remodelBuilding(player.getId(), building.getId());
        assertThat(tooPoor.remodel()).isNull();
        assertThat(tooPoor.message()).contains("리모델링 비용 부족");
        assertThat(building.getRemodelLevel()).isZero();
    }

    @Test
    void cityPageMarksTheBuildingOnceAfterTheWork() throws Exception {
        age();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        mockMvc.perform(post("/buildings/{id}/remodel", building.getId()).session(session));

        String page = mockMvc.perform(get("/main").session(session)).andReturn().getResponse().getContentAsString();
        assertThat(page).contains("data-remodel-look=\"1\"", "data-remodel-rent=\"");
        assertThat(mockMvc.perform(get("/main").session(session)).andReturn().getResponse().getContentAsString())
                .doesNotContain("data-remodel-look", "data-remodel-rent");
    }

    private void age() {
        building.accelerateAgingDays(player.getElapsedDays(), 365);
    }
}
