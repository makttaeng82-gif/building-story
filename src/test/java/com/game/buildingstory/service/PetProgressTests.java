package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pet-progress-tests;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Transactional
class PetProgressTests {
    @Autowired private PetProgressService pets;
    @Autowired private PlayerRepository players;
    @Autowired private MockMvc mvc;

    private Player player;

    @BeforeEach
    void setUp() {
        player = players.save(new Player("pet-" + System.nanoTime(), "hash"));
    }

    @Test
    void savedPetComesBack() throws Exception {
        mvc.perform(get("/pet-state").session(session(player))).andExpect(status().isOk()).andExpect(content().string(""));

        String pet = "{\"savedAt\":10,\"ragdoll\":{\"customName\":\"냥이\",\"exp\":300}}";
        send(player, pet).andExpect(status().isNoContent());

        mvc.perform(get("/pet-state").session(session(player))).andExpect(status().isOk()).andExpect(content().json(pet));
    }

    @Test
    void olderSaveArrivingLateDoesNotOverwrite() throws Exception {
        send(player, "{\"savedAt\":20,\"exp\":2}").andExpect(status().isNoContent());
        send(player, "{\"savedAt\":10,\"exp\":1}").andExpect(status().isNoContent());
        assertThat(pets.state(player.getId())).contains("\"exp\":2");

        send(player, "{\"savedAt\":30,\"exp\":3}").andExpect(status().isNoContent());
        assertThat(pets.state(player.getId())).contains("\"exp\":3");
    }

    @Test
    void laterSaveFromAnotherAddressNeverLowersExperience() throws Exception {
        send(player, "{\"savedAt\":100,\"type\":\"ragdoll\",\"ragdoll\":{\"exp\":300},\"piglet\":{\"exp\":0}}").andExpect(status().isNoContent());
        send(player, "{\"savedAt\":200,\"type\":\"piglet\",\"ragdoll\":{\"exp\":100},\"piglet\":{\"exp\":5}}").andExpect(status().isNoContent());

        mvc.perform(get("/pet-state").session(session(player))).andExpect(content().json(
                "{\"savedAt\":200,\"type\":\"piglet\",\"ragdoll\":{\"exp\":300},\"piglet\":{\"exp\":5}}", true));
    }

    @Test
    void petsAreKeptPerPlayer() throws Exception {
        Player other = players.save(new Player("pet-other-" + System.nanoTime(), "hash"));
        send(player, "{\"savedAt\":10}").andExpect(status().isNoContent());
        assertThat(pets.state(other.getId())).isNull();
    }

    @Test
    void unusableContentAndStrangersAreRejected() throws Exception {
        send(player, "[1]").andExpect(status().isBadRequest());
        send(player, "{\"exp\":1}").andExpect(status().isBadRequest());
        send(player, "{\"savedAt\":").andExpect(status().isBadRequest());
        send(player, "{\"savedAt\":10,\"x\":\"" + "a".repeat(2000) + "\"}").andExpect(status().isBadRequest());
        mvc.perform(post("/pet-state").contentType(MediaType.APPLICATION_JSON).content("{\"savedAt\":10}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/pet-state")).andExpect(status().isUnauthorized());
        assertThat(pets.state(player.getId())).isNull();
    }

    private ResultActions send(Player owner, String body) throws Exception {
        return mvc.perform(post("/pet-state").session(session(owner)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private MockHttpSession session(Player owner) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("PLAYER_ID", owner.getId());
        return session;
    }
}
