package com.game.buildingstory;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.SecretaryBond;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.SecretaryBondRepository;
import com.game.buildingstory.service.CompanyFoundationEligibilityService;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.SecretaryRecruitCatalog;
import com.game.buildingstory.web.NextGoal;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:next-goal;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class NextGoalTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private SecretaryBondRepository bondRepository;
    @Autowired private OwnedBuildingRepository ownedBuildingRepository;
    @Autowired private GameService gameService;
    @Autowired private NextGoal nextGoal;
    @MockitoSpyBean private CompanyFoundationEligibilityService eligibility;

    private Player player;
    private Map<String, SecretaryBond> bonds;
    private final List<OwnedBuilding> owned = new ArrayList<>();

    @BeforeEach
    void startGame() {
        player = new Player("next-goal", "pw-hash");
        player.completeSecretaryProfileSetup();
        playerRepository.save(player);
        gameService.completeStory(player.getId());
        bonds = gameService.secretaryBonds(player);
        bonds.get("secretary-1").meet(1);
    }

    @Test
    void employedPlayerIsLedToReputationAndThenResignation() {
        player.setReputationForTest(400);
        assertThat(goal().title()).isEqualTo("세종 2호 열기");
        assertThat(goal().detail()).isEqualTo("평판 400 / 600 · 퇴사도 필요합니다");
        assertThat(goal().action()).isEqualTo("reputation");

        player.setReputationForTest(600);
        assertThat(goal().title()).isEqualTo("퇴사하고 전업 건물주 되기");
        assertThat(goal().action()).isNull();
        assertThat(goal().targetDay()).isEqualTo(31);

        ReflectionTestUtils.setField(player, "elapsedDays", 32);
        assertThat(goal().action()).isEqualTo("resign");
        assertThat(goal().targetDay()).isNull();
    }

    @Test
    void everyCityLeadsToItsSecondBuildingThenTheNextCity() {
        ReflectionTestUtils.setField(player, "employed", false);
        player.setReputationForTest(400);
        assertThat(goal().title()).isEqualTo("세종 2호 열기");

        player.setReputationForTest(700);
        assertThat(goal().title()).isEqualTo("세종 2호 구매하기");
        assertThat(goal().actionLabel()).isEqualTo("세종 가기");
        player.changeCity("세종");
        assertThat(goal().action()).isEqualTo("market");

        own("세종", 2);
        assertThat(goal().title()).isEqualTo("대전 열기");
        assertThat(goal().detail()).isEqualTo("평판 700 / 1,725");

        // 만난 비서는 그 뒤 2호를 팔아도 다시 사라고 하지 않는다.
        owned.clear();
        bonds.get("secretary-2").meet(40);
        assertThat(goal().title()).isEqualTo("대전 열기");
    }

    @Test
    void aFullCitySaysOneBuildingMustBeSoldFirst() {
        player.setReputationForTest(700);
        ReflectionTestUtils.setField(player, "employed", false);
        for (int count = 0; count < 7; count++) own("세종", 1);
        assertThat(goal().detail()).contains("사면 이 도시를 맡을 비서를 만납니다");
        own("세종", 1);
        assertThat(goal().title()).isEqualTo("세종 2호 구매하기");
        assertThat(goal().detail()).contains("한 채를 팔아야 살 수 있습니다");
    }

    @Test
    void seoulLeadsToTheGrantTheProposalAndTheFoundingConditions() {
        ReflectionTestUtils.setField(player, "employed", false);
        player.setReputationForTest(31_500);
        SecretaryRecruitCatalog.SECRETARY_KEYS.forEach(key -> bonds.get(key).meet(1));
        assertThat(goal().title()).isEqualTo("서울 3호 구매하기");
        own("서울", 3);
        assertThat(goal().title()).isEqualTo("서울 4호 구매하기");

        own("서울", 4);
        player.scheduleCompanyUnlock(player.getElapsedDays() + 180);
        ready(4, 2);
        assertThat(goal().title()).isEqualTo("기업 설립 준비하기");
        assertThat(goal().detail()).isEqualTo("숙련도·호감도 30 비서 4/6명 · 설립 자금 1,500억원 필요");
        assertThat(goal().targetDay()).isEqualTo(player.getElapsedDays() + 180);

        player.unlockCompanyContent();
        assertThat(goal().title()).isEqualTo("기업 설립 조건 채우기");
        assertThat(goal().detail()).isEqualTo("숙련도·호감도 30 비서 4/6명 · 관리직원 2/6명 · 설립 자금 1,500억원 필요");
        ready(6, 6);
        assertThat(goal().title()).isEqualTo("기업 설립 조건 채우기");
        player.addCash(150_000_000_000L);
        assertThat(goal().title()).isEqualTo("AI 기업 설립하기");
        assertThat(goal().action()).isEqualTo("company");
    }

    @Test
    void lineAppearsOnlyAfterTheBeginnerMissionsAndOnlyInTheCity() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        mockMvc.perform(get("/main").session(session)).andExpect(content().string(not(containsString("class=\"next-goal\""))));

        ReflectionTestUtils.setField(player, "elapsedDays", 32);
        player.setReputationForTest(700);
        mockMvc.perform(get("/main").session(session))
                .andExpect(content().string(containsString("퇴사 고민하기")))
                .andExpect(content().string(not(containsString("data-beginner-guide-bar"))));
        player.unlockStockContent();
        mockMvc.perform(get("/main").param("view", "stocks").session(session))
                .andExpect(content().string(not(containsString("class=\"next-goal\""))));
    }

    /** 화면을 열 때 설립 일정을 먼저 잡으므로, 서울 4호를 산 그날부터 남은 날이 보인다. */
    @Test
    void theDaySeoulFourIsBoughtAlreadyShowsTheCountdown() throws Exception {
        ReflectionTestUtils.setField(player, "employed", false);
        player.setReputationForTest(31_500);
        player.markSeoul3GrantClaimed();
        List.of("세종", "대전", "부산", "인천", "서울").forEach(player::claimGovernmentCityGrant);
        SecretaryRecruitCatalog.SECRETARY_KEYS.forEach(key -> {
            bonds.get(key).meet(1);
            bondRepository.save(bonds.get(key));
        });
        own("서울", 4);
        ownedBuildingRepository.saveAll(owned);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

        assertThat(player.hasCompanyUnlockSchedule()).isFalse();
        mockMvc.perform(get("/main").session(session))
                .andExpect(content().string(containsString("기업 설립 준비하기")))
                .andExpect(content().string(containsString("D-180")));
    }

    private NextGoal.Goal goal() {
        return nextGoal.of(player, owned, bonds, gameService.cityUnlocks(player));
    }

    private void own(String city, int slot) {
        owned.add(new OwnedBuilding(player, city, slot, "유형", "이름", 1, 1, 1, 0));
    }

    private void ready(int secretaries, int managers) {
        doReturn(new CompanyFoundationEligibilityService.Status(6, secretaries, managers, managers)).when(eligibility).status(any());
    }
}
