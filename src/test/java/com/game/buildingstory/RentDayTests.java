package com.game.buildingstory;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.SettlementService;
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

/** 월세 받는 날: 1일에 건물마다 실제로 들어온 월세만 화면에 넘긴다. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:rent-day;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class RentDayTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private OwnedBuildingRepository ownedBuildingRepository;
    @Autowired private GameService gameService;
    @Autowired private SettlementService settlementService;

    private Player player;
    private OwnedBuilding building;

    @BeforeEach
    void startGame() {
        player = new Player("rent-day", "pw-hash");
        player.completeSecretaryProfileSetup();
        playerRepository.save(player);
        gameService.completeStory(player.getId());
        building = gameService.allOwnedBuildings(player).getFirst();
        ReflectionTestUtils.setField(building, "occupied", true);
    }

    @Test
    void firstDayShowsTheRentActuallyReceivedAfterOperatingCost() throws Exception {
        long before = player.getMonthlyRentIncome();
        settlementService.runDailySettlement(player);

        long received = player.getMonthlyRentIncome() - before;
        assertThat(received).isPositive();
        assertThat(building.rentPaidToday(player)).isEqualTo(received);
        assertThat(cityPage()).contains("data-rent-paid=\"" + received + "\"").doesNotContain("data-rent-city");

        ReflectionTestUtils.setField(player, "day", 2);
        assertThat(cityPage()).doesNotContain("data-rent-paid");
    }

    @Test
    void vacantBuildingShowsNothingEvenIfItPaidLastMonth() throws Exception {
        settlementService.runDailySettlement(player);
        ReflectionTestUtils.setField(building, "occupied", false);
        settlementService.runDailySettlement(player);

        assertThat(building.rentPaidToday(player)).isZero();
        assertThat(cityPage()).doesNotContain("data-rent-paid");
    }

    @Test
    void rentFromAnotherCityIsMarkedOnThatCityTab() throws Exception {
        settlementService.runDailySettlement(player);
        ReflectionTestUtils.setField(building, "city", "세종");
        ownedBuildingRepository.flush();

        assertThat(cityPage()).contains("data-rent-city").doesNotContain("data-rent-paid");
    }

    private String cityPage() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        return mockMvc.perform(get("/main").param("view", "city").session(session)).andReturn().getResponse().getContentAsString();
    }
}
