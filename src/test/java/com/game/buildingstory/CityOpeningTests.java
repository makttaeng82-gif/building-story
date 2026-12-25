package com.game.buildingstory;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CityOpeningService;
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
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:city-opening;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CityOpeningTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private GameService gameService;
    @Autowired private CityOpeningService cityOpeningService;

    private Player player;
    private MockHttpSession session;

    @BeforeEach
    void startGame() {
        player = new Player("city-opening", "pw-hash");
        player.completeSecretaryProfileSetup();
        playerRepository.save(player);
        gameService.completeStory(player.getId());
        player.resume();
        session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
    }

    @Test
    void reputationGainedOutsideMonthlyRentStillOpensTheCityOnTheNextDay() throws Exception {
        assertThat(cityOpeningService.announceDue(player)).isFalse();

        player.addReputation(400);
        GameEvent event = nextOpening();
        assertThat(CityOpeningService.openedCity(event)).isEqualTo("세종");
        assertThat(player.isPaused()).isTrue();
        mockMvc.perform(get("/main").param("view", "city").session(session)).andExpect(content().string(allOf(
                containsString("data-city-opening"), containsString("data-city=\"sejong\""),
                containsString("나성동 1층 상가"), containsString("세종으로 가기"),
                not(containsString("class=\"event-modal\"")))));
    }

    @Test
    void travelingFromTheOpeningPaysTheGrantOnceAndDoesNotAnnounceAgain() throws Exception {
        player.addReputation(400);
        GameEvent event = nextOpening();
        long cash = player.getCash();

        for (int press = 0; press < 2; press++) {
            mockMvc.perform(post("/events/" + event.getId() + "/complete").param("travel", "true").session(session));
        }

        assertThat(player.getCurrentCity()).isEqualTo("세종");
        assertThat(player.getCash() - cash).isEqualTo(150_000_000L);
        assertThat(gameService.activeEvent(player)).isEmpty();
        assertThat(cityOpeningService.announceDue(player)).isFalse();
    }

    @Test
    void postponedOpeningStaysInTheCityAndIsNotRepeated() throws Exception {
        player.addReputation(400);
        GameEvent event = nextOpening();

        mockMvc.perform(post("/events/" + event.getId() + "/complete").session(session));

        assertThat(player.getCurrentCity()).isEqualTo("청주");
        assertThat(player.isPaused()).isFalse();
        assertThat(cityOpeningService.announceDue(player)).isFalse();
    }

    @Test
    void citiesAlreadyVisitedAreNotAnnouncedAndNewOnesComeOneAtATime() {
        ReflectionTestUtils.setField(player, "employed", false);
        player.setReputationForTest(5_000);
        assertThat(player.claimGovernmentCityGrant("세종")).isTrue();

        assertThat(cityOpeningService.announceDue(player)).isTrue();
        assertThat(CityOpeningService.openedCity(gameService.activeEvent(player).orElseThrow())).isEqualTo("대전");
        assertThat(cityOpeningService.announceDue(player)).isTrue();
        assertThat(CityOpeningService.openedCity(gameService.activeEvent(player).orElseThrow())).isEqualTo("부산");
        assertThat(cityOpeningService.announceDue(player)).isFalse();
    }

    @Test
    void cityPictureFollowsTheNumberOfOccupiedBuildings() throws Exception {
        var building = gameService.allOwnedBuildings(player).getFirst();
        for (boolean occupied : new boolean[] {false, true}) {
            ReflectionTestUtils.setField(building, "occupied", occupied);
            mockMvc.perform(get("/main").param("view", "city").session(session)).andExpect(content().string(
                    containsString("/assets/title/evening/city-cheongju-" + (occupied ? 1 : 0) + ".webp")));
        }
        for (String city : new String[] {"cheongju", "sejong", "daejeon", "busan", "incheon", "seoul"}) {
            for (int stage = 0; stage < 8; stage++) {
                assertThat(getClass().getResource("/static/assets/title/evening/city-" + city + "-" + stage + ".webp")).isNotNull();
            }
        }
    }

    /** 지역 뉴스가 같은 날 먼저 뜨면 도시 개방은 다음 날로 밀린다. 드물게 겹쳐도 개방 이벤트까지 진행한다. */
    private GameEvent nextOpening() {
        for (int day = 0; day < 10; day++) {
            gameService.tick(player.getId(), false);
            GameEvent event = gameService.activeEvent(player).orElseThrow();
            if (CityOpeningService.openedCity(event) != null) return event;
            gameService.completeEvent(player.getId(), event.getId());
            player.resume();
        }
        throw new AssertionError("도시 개방 이벤트가 뜨지 않았습니다");
    }
}
