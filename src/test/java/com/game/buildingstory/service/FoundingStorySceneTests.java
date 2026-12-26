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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:founding-story-scene-suite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class FoundingStorySceneTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository players;
    @Autowired private GameEventRepository events;

    private Player player;

    @BeforeEach
    void setUp() {
        player = players.save(new Player("founding-scene-tester", "hash"));
        player.completeStory();
        player.completeSecretaryProfileSetup();
        player.changeCity("서울");
    }

    @Test
    void proposalEventWithOldTextImageLabelRendersFoundingSceneAndDoesNotOverlapGenericModal() throws Exception {
        GameEvent ev = events.save(new GameEvent(
                player,
                "company_foundation_offer_" + player.getId(),
                "AI 기업 설립 제안",
                "서울의 부동산 사업이 안정 단계에 들어섰습니다.",
                "AI 기업 설립 제안",
                CompanyAccessService.FOUNDATION_UNLOCK_EFFECT,
                "설립 준비하기"
        ));
        player.pause();

        String html = mockMvc.perform(get("/main").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertThat(html).contains("data-founding-story-scene", "data-kind=\"PROPOSAL\"", "/assets/hq/hq-lv1.png", "설립 준비하기");
        assertThat(html).doesNotContain("class=\"event-modal-backdrop\"");

        mockMvc.perform(post("/events/" + ev.getId() + "/complete").session(sessionFor(player)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main?view=company"));
        assertThat(players.findById(player.getId()).orElseThrow().isCompanyContentUnlocked()).isTrue();
        assertThat(events.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE)).isEmpty();
    }

    @Test
    void seoul3GrantEventRendersFoundingSceneAndPays100BOnComplete() throws Exception {
        GameEvent ev = events.save(new GameEvent(
                player,
                "foundation_seoul3_grant_" + player.getId(),
                "연구원들과의 미팅 · 창업 초석 & 정부 지원금 100억",
                "잠실 비즈니스타워에서 핵심 AI 연구원들과 첫 공식 미팅을 가졌다.",
                "AI 연구팀 미팅 · 정부 창업 지원금 100억원",
                CompanyFoundationStoryService.EFFECT_SEOUL3_GRANT,
                "정부 창업 지원금 100억원 수령"
        ));
        player.pause();

        String html = mockMvc.perform(get("/main").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        long cashBeforeComplete = players.findById(player.getId()).orElseThrow().getCash();

        assertThat(html).contains("data-founding-story-scene", "data-kind=\"SEOUL3_GRANT\"", "/assets/events/research-meeting.webp", "정부 창업 지원금 100억원 수령");
        assertThat(html).doesNotContain("class=\"event-modal-backdrop\"");

        mockMvc.perform(post("/events/" + ev.getId() + "/complete").session(sessionFor(player)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));
        Player updated = players.findById(player.getId()).orElseThrow();
        assertThat(updated.isSeoul3GrantClaimed()).isTrue();
        assertThat(updated.getCash()).isEqualTo(cashBeforeComplete + CompanyFoundationStoryService.SEOUL3_STARTUP_GRANT);
    }

    @Test
    void d90RumorEventRendersTwoChoicesAndRecordsChoiceOnCancelOrComplete() throws Exception {
        GameEvent ev = events.save(new GameEvent(
                player,
                "foundation_d90_rumor_" + player.getId(),
                "여의도 AI 프로젝트 루머 · 언론 대응 선택",
                "설립 제안까지 약 60일 남은 시점, 어떤 전략으로 대응할까?",
                "여의도 AI 프로젝트 루머",
                CompanyFoundationStoryService.EFFECT_D90_RUMOR,
                "공개 티저로 기대감 선점"
        ));
        player.pause();

        String html = mockMvc.perform(get("/main").session(sessionFor(player)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertThat(html).contains("data-founding-story-scene", "data-kind=\"D90_RUMOR\"", "/assets/events/yeouido-rumor.webp", "/assets/events/lights/yeouido-rumor.webp",
                "공개 티저로 기대감 선점", "비밀 유지 후 깜짝 발표");
        assertThat(html).doesNotContain("class=\"event-modal-backdrop\"");

        mockMvc.perform(post("/events/" + ev.getId() + "/cancel").session(sessionFor(player)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));
        assertThat(players.findById(player.getId()).orElseThrow().getFoundationStoryChoice())
                .isEqualTo(CompanyFoundationStoryService.CHOICE_STEALTH);
    }

    private static MockHttpSession sessionFor(Player target) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, target.getId());
        return session;
    }
}
