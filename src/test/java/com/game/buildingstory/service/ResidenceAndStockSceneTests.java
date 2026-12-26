package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:residence-stock-tests;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Transactional
class ResidenceAndStockSceneTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository players;
    @Autowired private OwnedBuildingRepository buildings;
    @Autowired private GameEventRepository events;
    @Autowired private PlayerCompanyRepository companies;
    @Autowired private SecretaryRecruitService recruit;
    @Autowired private SecretaryProfileService profiles;
    @Autowired private EventFlowService eventFlow;
    @Autowired private StockService stocks;

    private Player player;

    @BeforeEach
    void setUp() {
        player = players.save(new Player("residence-stock-scene-tester", "hash"));
        player.completeStory();
        player.completeSecretaryProfileSetup();
    }

    @Test
    void chiefResidenceSceneOpensWhenBuyingSeoulFourAfterJoiningAndOnlyOnce() {
        recruit.join(player, SecretaryRecruitService.CHIEF_KEY);
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();

        OwnedBuilding seoul4 = own("서울", 4);
        recruit.evaluate(player, false);

        assertThat(seoul4.getResidentSecretaryKey()).isEqualTo(SecretaryRecruitService.CHIEF_KEY);
        GameEvent scene = events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
        assertThat(scene.getEffectKey()).isEqualTo(SecretaryRecruitService.CHIEF_RESIDENCE_EFFECT);

        eventFlow.completeEvent(player.getId(), scene.getId());
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();

        // 완료 뒤 다시 평가해도 다시 뜨지 않는다.
        recruit.evaluate(player, false);
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();
    }

    @Test
    void chiefResidenceSceneOpensWhenChiefJoinsAfterBuyingSeoulFour() {
        OwnedBuilding seoul4 = own("서울", 4);
        recruit.evaluate(player, false);
        // 합류 전에는 입주하지 않고 장면도 뜨지 않는다.
        assertThat(seoul4.isSecretaryResident()).isFalse();
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();

        recruit.join(player, SecretaryRecruitService.CHIEF_KEY);

        assertThat(seoul4.getResidentSecretaryKey()).isEqualTo(SecretaryRecruitService.CHIEF_KEY);
        GameEvent scene = events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
        assertThat(scene.getEffectKey()).isEqualTo(SecretaryRecruitService.CHIEF_RESIDENCE_EFFECT);
    }

    /** 서울 4호를 여러 채 사도 사택은 한 채뿐이고, 나머지는 세를 놓고 팔 수 있다. */
    @Test
    void onlyOneSeoulFourBecomesTheChiefResidence() {
        OwnedBuilding first = own("서울", 4);
        OwnedBuilding second = own("서울", 4);
        assertThat(recruit.reservedForSecretary(player, first)).isTrue();
        assertThat(recruit.reservedForSecretary(player, second)).isFalse();

        recruit.join(player, SecretaryRecruitService.CHIEF_KEY);
        recruit.evaluate(player, false);
        assertThat(first.getResidentSecretaryKey()).isEqualTo(SecretaryRecruitService.CHIEF_KEY);
        assertThat(second.isSecretaryResident()).isFalse();
        assertThat(recruit.reservedForSecretary(player, second)).isFalse();
    }

    @Test
    void chiefMovesIntoTheNextSeoulFourWhenTheFirstIsOccupied() {
        OwnedBuilding first = own("서울", 4);
        first.moveIn(player.getElapsedDays());
        OwnedBuilding second = own("서울", 4);
        assertThat(recruit.reservedForSecretary(player, second)).isTrue();

        recruit.join(player, SecretaryRecruitService.CHIEF_KEY);
        recruit.evaluate(player, false);
        assertThat(first.isSecretaryResident()).isFalse();
        assertThat(second.getResidentSecretaryKey()).isEqualTo(SecretaryRecruitService.CHIEF_KEY);
    }

    /** 장면은 회사를 세우기 전의 이야기라, 이미 회사를 세운 저장파일에서는 뜨지 않는다. */
    @Test
    void chiefMovesInWithoutTheSceneOnceTheCompanyExists() {
        recruit.join(player, SecretaryRecruitService.CHIEF_KEY);
        companies.save(new PlayerCompany(player, "사택회사", "플랫폼", 150_000_000_000L, 100_000_000_000L,
                PlayerCompanyService.INITIAL_ISSUED_SHARES, player.getElapsedDays()));
        OwnedBuilding seoul4 = own("서울", 4);
        recruit.evaluate(player, false);
        assertThat(seoul4.isSecretaryResident()).isTrue();
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();
    }

    @Test
    void oldSaveWithResidentChiefDoesNotShowResidenceScene() {
        recruit.join(player, SecretaryRecruitService.CHIEF_KEY);
        OwnedBuilding seoul4 = own("서울", 4);
        seoul4.moveInSecretaryTenant(SecretaryRecruitService.CHIEF_KEY);

        recruit.evaluate(player, false);
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();
    }

    @Test
    void chiefResidenceSceneWaitsForAuctionOrActiveEvent() {
        recruit.join(player, SecretaryRecruitService.CHIEF_KEY);
        OwnedBuilding seoul4 = own("서울", 4);

        // 경매 진행 중에는 입주·장면을 미룬다.
        recruit.evaluate(player, true);
        assertThat(seoul4.isSecretaryResident()).isFalse();
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();
        // 미루는 동안 일반 세입자가 먼저 들어오지 않게 비워 둔다.
        assertThat(recruit.reservedForSecretary(player, seoul4)).isTrue();

        // 다른 이벤트 창이 떠 있어도 겹치지 않는다.
        GameEvent other = events.save(new GameEvent(player, "other_event", "다른 이벤트", "설명", "", "NONE", "확인"));
        recruit.evaluate(player, false);
        assertThat(seoul4.isSecretaryResident()).isFalse();
        assertThat(events.findByPlayerAndStatus(player, GameEventStatus.ACTIVE)).hasSize(1);

        // 다른 이벤트가 끝난 뒤 평가하면 비로소 입주하고 장면이 뜬다.
        eventFlow.completeEvent(player.getId(), other.getId());
        recruit.evaluate(player, false);
        assertThat(seoul4.isSecretaryResident()).isTrue();
        GameEvent scene = events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
        assertThat(scene.getEffectKey()).isEqualTo(SecretaryRecruitService.CHIEF_RESIDENCE_EFFECT);
    }

    @Test
    void chiefResidenceSceneUsesCustomizedSecretaryNameAndRendersDialog() throws Exception {
        profiles.configure(player.getId(), List.of(
                new SecretaryProfileService.Change(SecretaryRecruitService.CHIEF_KEY, "서지윤", "전략가", null, false)));
        recruit.join(player, SecretaryRecruitService.CHIEF_KEY);
        own("서울", 4);
        recruit.evaluate(player, false);

        MockHttpSession session = sessionFor(player);
        mockMvc.perform(get("/main").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-chief-residence-scene")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("서지윤")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("총괄 전사 효율 +5%")));
    }

    @Test
    void stockOpeningSceneShowsTwoButtonsAndRoutesToStocksOrMain() throws Exception {
        player.addCash(3_500_000_000L);
        player.addReputation(9_000);
        stocks.ensureUnlockSchedule(player);
        player.advanceDay();
        player.advanceDay();
        assertThat(stocks.activateUnlockNoticeIfDue(player)).isTrue();

        GameEvent opening = events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
        assertThat(StockService.isStockOpeningEvent(opening)).isTrue();

        MockHttpSession session = sessionFor(player);
        mockMvc.perform(get("/main").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-stock-opening")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("주식 화면으로 가기")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("나중에 보기")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("증권 예수금")));

        // 1) "주식 화면으로 가기" 버튼 -> /main?view=stocks
        mockMvc.perform(post("/events/" + opening.getId() + "/complete")
                        .param("goStocks", "true")
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main?view=stocks"));
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();

        // 2) "나중에 보기" 버튼 -> /main
        Player second = players.save(new Player("stock-opening-later-tester", "hash"));
        second.completeStory();
        second.completeSecretaryProfileSetup();
        second.addCash(3_500_000_000L);
        second.addReputation(9_000);
        stocks.ensureUnlockSchedule(second);
        second.advanceDay();
        second.advanceDay();
        assertThat(stocks.activateUnlockNoticeIfDue(second)).isTrue();
        GameEvent secondOpening = events.findFirstByPlayerAndStatus(second, GameEventStatus.ACTIVE).orElseThrow();

        mockMvc.perform(post("/events/" + secondOpening.getId() + "/complete")
                        .session(sessionFor(second)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));
        assertThat(events.findFirstByPlayerAndStatus(second, GameEventStatus.ACTIVE)).isEmpty();
    }

    private OwnedBuilding own(String city, int slot) {
        return buildings.save(new OwnedBuilding(player, city, slot, "대형 오피스복합", "여의도 대형 오피스복합",
                170_000_000_000L, 0L, 1_833_333_300L, 185));
    }

    private static MockHttpSession sessionFor(Player target) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, target.getId());
        return session;
    }
}
