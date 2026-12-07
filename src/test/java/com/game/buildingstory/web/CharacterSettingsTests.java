package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.GameEventCatalog;
import com.game.buildingstory.service.SecretaryCatalog;
import com.game.buildingstory.service.SecretaryProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:character-settings;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CharacterSettingsTests {
    @Autowired private MockMvc mvc;
    @Autowired private PlayerRepository players;
    @Autowired private GameEventRepository events;
    @Autowired private SecretaryProfileService profiles;
    @Autowired private SecretaryCatalog catalog;

    @Test
    void firstLoginOffersTwoModesAndAutomaticKeepsExistingProfiles() throws Exception {
        Player player = players.save(new Player("character-auto", "hash"));
        var session = session(player);
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/character-settings"));
        mvc.perform(get("/character-settings").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("자동 설정")));
        mvc.perform(post("/character-settings/automatic").session(session)).andExpect(redirectedUrl("/"));
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/story"));
        assertThat(profiles.presentations(player.getId())).allSatisfy(profile -> {
            var original = catalog.find(profile.key()).orElseThrow();
            assertThat(profile.name()).isEqualTo(original.name());
            assertThat(profile.occupation()).isEqualTo(original.origin());
            assertThat(profile.imagePath()).isEqualTo(original.imagePath());
            assertThat(profile.hasPortrait()).isFalse();
        });
        mvc.perform(post("/story/complete").session(session));
        mvc.perform(get("/info").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "src=\"" + catalog.find("secretary-1").orElseThrow().imagePath() + "\"")));
        var event = events.save(new GameEvent(player, "legacy_secretary_intro", "입주", "입주 안내",
                "/assets/events/secretary-6-intro.png", "SECRETARY_TENANT_INTRO:secretary-6", "확인"));
        mvc.perform(get("/main").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "class=\"event-image\" src=\"/assets/secretaries/secretary-6.png\"")));
        event.complete();
    }

    @Test
    void manualSettingsRenderAndPicturesBelongToOneSave() throws Exception {
        Player player = players.save(new Player("character-manual", "hash"));
        Player other = players.save(new Player("character-other", "hash"));
        var session = session(player);
        mvc.perform(get("/character-settings").param("edit", "true").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("placeholder=\"예: 김하늘\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("/assets/secretaries/"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("value=\"설아름\""))));
        var image = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB), "png", image);
        var save = multipart("/character-settings/save").file(new MockMultipartFile(
                "portrait-secretary-1", "portrait.png", "image/png", image.toByteArray()));
        catalog.all().forEach(spec -> save.param("name-" + spec.key(), "해봄")
                .param("occupation-" + spec.key(), "연구원"));

        mvc.perform(save.session(session)).andExpect(redirectedUrl("/"));
        mvc.perform(get("/character-settings").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("value=\"해봄\"")));
        mvc.perform(get("/character-settings/portrait/secretary-1").session(session))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"));
        mvc.perform(get("/character-settings/portrait/secretary-1").session(session(other)))
                .andExpect(status().isNotFound());
        assertThat(catalog.find("secretary-1").orElseThrow().monthlySalaryForProficiency(30)).isEqualTo(17_500_000);
        mvc.perform(post("/story/complete").session(session));
        mvc.perform(get("/main").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("해봄 · 연구원")));

        String help = mvc.perform(get("/info").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(help).contains("도움말 검색", "data-shortcut-default=\"Digit9\"", "해봄", "연구원",
                "src=\"/character-settings/portrait/secretary-1\"",
                "data-full-image=\"/character-settings/portrait/secretary-1\"")
                .doesNotContain(catalog.find("secretary-1").orElseThrow().imagePath());
        events.save(new GameEvent(player, "legacy_first_tenant", "첫 입주", "입주 안내",
                "/assets/events/first-tenant.png", GameEventCatalog.EFFECT_FIRST_TENANT_MOVE_IN, "확인"));
        mvc.perform(get("/main").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "class=\"event-image\" src=\"/character-settings/portrait/secretary-1\"")));
    }

    @Test
    void rejectsNamesAndOccupationsOutsideTheAllowedLengths() {
        Player player = players.save(new Player("character-length", "hash"));
        for (var change : java.util.List.of(
                new SecretaryProfileService.Change("secretary-1", "김", "연구원", null, false),
                new SecretaryProfileService.Change("secretary-1", "가나다라마바사", "연구원", null, false),
                new SecretaryProfileService.Change("secretary-1", "해봄", "군", null, false),
                new SecretaryProfileService.Change("secretary-1", "해봄", "가나다라마바사아", null, false))) {
            org.assertj.core.api.Assertions.assertThatIllegalArgumentException()
                    .isThrownBy(() -> profiles.configure(player.getId(), java.util.List.of(change)));
        }
    }

    private MockHttpSession session(Player player) {
        var session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        return session;
    }
}
