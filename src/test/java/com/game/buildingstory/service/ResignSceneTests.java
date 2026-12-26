package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.SessionKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:resign-scene-suite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class ResignSceneTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository players;
    @Autowired private GameEventRepository events;
    @Autowired private EventFlowService eventFlowService;

    private Player player;

    @BeforeEach
    void setUp() {
        player = players.save(new Player("resign-scene-tester", "hash"));
        player.completeStory();
        player.completeSecretaryProfileSetup();
        for (int i = 0; i < 40; i++) {
            player.advanceDay();
        }
    }

    @Test
    void manualResignRendersConfirmSceneAndCancelKeepsPlayerEmployed() throws Exception {
        long expectedSeverance = JobWorkService.severanceAmount(player);

        mockMvc.perform(post("/resign").session(sessionFor(player)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));

        GameEvent confirmEvent = events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
        assertThat(confirmEvent.getEffectKey()).isEqualTo(EventFlowService.RESIGN_CONFIRM_EFFECT);

        String html = mockMvc.perform(get("/main").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long cashBeforeCancel = players.findById(player.getId()).orElseThrow().getCash();

        assertThat(html).contains(
                "data-resign-scene",
                "data-stage=\"CONFIRM\"",
                "data-severance=\"" + expectedSeverance + "\"",
                "/assets/events/resign-think.jpg",
                "퇴사하고 전업 건물주 되기",
                "직장 계속 다니기"
        );
        assertThat(html).doesNotContain("class=\"event-modal-backdrop\"");

        mockMvc.perform(post("/events/" + confirmEvent.getId() + "/cancel").session(sessionFor(player)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));

        Player afterCancel = players.findById(player.getId()).orElseThrow();
        assertThat(afterCancel.isEmployed()).isTrue();
        assertThat(afterCancel.isPaused()).isFalse();
        assertThat(afterCancel.getCash()).isEqualTo(cashBeforeCancel);
        assertThat(events.findFirstByPlayerAndStatus(afterCancel, GameEventStatus.ACTIVE)).isEmpty();
    }

    @Test
    void playerCanOpenTheResignSceneAgainOnTheSameDayAfterCancelling() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/resign").session(sessionFor(player)))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(flash().attribute("notice", ""));
            GameEvent confirm = events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
            assertThat(confirm.getEffectKey()).isEqualTo(EventFlowService.RESIGN_CONFIRM_EFFECT);
            mockMvc.perform(post("/events/" + confirm.getId() + "/cancel").session(sessionFor(player)))
                    .andExpect(status().is3xxRedirection());
        }
        assertThat(players.findById(player.getId()).orElseThrow().isEmployed()).isTrue();
    }

    @Test
    void sixMonthOfferTransitionsConfirmToPayoutAndPaysExactSeveranceOnce() throws Exception {
        while (player.getElapsedDays() < 181) {
            player.advanceDay();
        }
        long expectedSeverance = JobWorkService.severanceAmount(player);

        String message = eventFlowService.processAutoResignation(player);
        assertThat(message).contains("6개월 근속 달성");

        GameEvent confirmEvent = events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
        String confirmHtml = mockMvc.perform(get("/main").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long cashBeforePayout = players.findById(player.getId()).orElseThrow().getCash();

        assertThat(confirmHtml).contains(
                "data-resign-scene",
                "data-stage=\"CONFIRM\"",
                "6개월 근속 달성 · 전업 전환",
                "data-severance=\"" + expectedSeverance + "\"",
                "/assets/events/resign-think.jpg"
        );
        assertThat(confirmHtml).doesNotContain("class=\"event-modal-backdrop\"");

        // 1단계 확인 -> 2단계(사직서 제출·퇴직금 수령) 장면 생성
        mockMvc.perform(post("/events/" + confirmEvent.getId() + "/complete").session(sessionFor(player)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));

        GameEvent payoutEvent = events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).orElseThrow();
        assertThat(payoutEvent.getEffectKey()).isEqualTo(EventFlowService.RESIGN_PAYOUT_EFFECT);

        // 새로고침해도 같은 PAYOUT 장면이 유지되고 아직 입금되지 않음
        for (int i = 0; i < 2; i++) {
            String payoutHtml = mockMvc.perform(get("/main").session(sessionFor(player)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

            assertThat(payoutHtml).contains(
                    "data-resign-scene",
                    "data-stage=\"PAYOUT\"",
                    "data-severance=\"" + expectedSeverance + "\"",
                    "/assets/events/resign-submit.jpg",
                    "퇴직금 수령하기"
            );
            assertThat(payoutHtml).doesNotContain("class=\"event-modal-backdrop\"");
        }
        assertThat(players.findById(player.getId()).orElseThrow().getCash()).isEqualTo(cashBeforePayout);

        // 2단계 수령 완료 -> 퇴사 완료 및 정확한 퇴직금 1회 지급
        mockMvc.perform(post("/events/" + payoutEvent.getId() + "/complete").session(sessionFor(player)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));

        // 중복 완료 요청에도 이중 지급 없음
        mockMvc.perform(post("/events/" + payoutEvent.getId() + "/complete").session(sessionFor(player)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));

        Player afterPayout = players.findById(player.getId()).orElseThrow();
        assertThat(afterPayout.isEmployed()).isFalse();
        assertThat(afterPayout.isPaused()).isFalse();
        assertThat(afterPayout.getCash()).isEqualTo(cashBeforePayout + expectedSeverance);
        assertThat(events.findFirstByPlayerAndStatus(afterPayout, GameEventStatus.ACTIVE)).isEmpty();
    }

    private MockHttpSession sessionFor(Player target) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, target.getId());
        return session;
    }
}
