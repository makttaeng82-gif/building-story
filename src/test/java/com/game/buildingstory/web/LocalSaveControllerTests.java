package com.game.buildingstory.web;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:local-saves;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("local-game")
class LocalSaveControllerTests {
    @Autowired private MockMvc mvc;
    @Autowired private PlayerRepository players;

    @Test
    void titleScreenFollowsTheSaveThatWasPlayedLast() throws Exception {
        mvc.perform(get("/login")).andExpect(content().string(not(containsString("이어하기"))));

        Player older = new Player("older-save", "hash");
        older.changeCity("부산");
        older = players.save(older);
        Player newer = players.save(new Player("newer-save", "hash"));
        // 플레이 기록이 없는 예전 저장끼리는 새로 만든 저장이 먼저다.
        mvc.perform(get("/login")).andExpect(model().attribute("latestSave",
                org.hamcrest.Matchers.hasProperty("id", org.hamcrest.Matchers.is(newer.getId()))));

        mvc.perform(post("/local-saves/continue").param("playerId", older.getId().toString()))
                .andExpect(redirectedUrl("/"));
        mvc.perform(get("/login"))
                .andExpect(model().attribute("latestSave",
                        org.hamcrest.Matchers.hasProperty("id", org.hamcrest.Matchers.is(older.getId()))))
                .andExpect(content().string(containsString("class=\"title-city\" src=\"/assets/title/city-busan.jpg\"")));

        mvc.perform(post("/local-saves/continue").param("playerId", "999999")).andExpect(redirectedUrl("/login"));
    }
}
