package com.game.buildingstory.web;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:opening-story-suite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class OpeningStoryPageTests {
    @Autowired private MockMvc mvc;
    @Autowired private PlayerRepository players;
    @Autowired private OwnedBuildingRepository ownedBuildings;

    @Test
    void storyPageRendersAllFourIllustrationsAndStartFormWithoutJs() throws Exception {
        Player player = players.save(new Player("opening-story-tester", "hash"));
        player.completeSecretaryProfileSetup();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

        String html = mvc.perform(get("/story").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(html).contains(
                "data-story-scene",
                "/story-scene.css?v=1",
                "/story-scene.js?v=1",
                "/assets/story/story-1.jpg",
                "/assets/story/story-2.jpg",
                "/assets/story/story-3.jpg",
                "/assets/story/story-4.jpg",
                "action=\"/story/complete\"",
                "청주 원룸 받고 시작하기"
        );

        mvc.perform(post("/story/complete").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main"));

        Player after = players.findById(player.getId()).orElseThrow();
        assertThat(after.isStorySeen()).isTrue();
        assertThat(ownedBuildings.findByPlayerOrderById(after)).hasSize(1);
        assertThat(ownedBuildings.findByPlayerOrderById(after).get(0).getCity()).isEqualTo("청주");
    }
}
