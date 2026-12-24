package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.SessionKeys;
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

/** 첫 제품을 고르고 출시하는 화면이 단계마다 그려지는지 본다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-first-product-page;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class CompanyFirstProductPageTests {
    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerCompanyRepository companyRepository;
    @Autowired private PlayerCompanyService companyService;
    @Autowired private CompanyTutorialService tutorialService;
    @Autowired private CompanyFoundationTestSupport foundationTestSupport;

    @Test
    void showsEachChoiceAndTheLaunchSceneOnce() throws Exception {
        Player player = new Player("first-product-page", "hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.addCash(PlayerCompanyService.RECOMMENDED_INVESTMENT * 2);
        player = playerRepository.save(player);
        foundationTestSupport.prepare(player);
        companyService.establish(player.getId(), "첫제품AI", "루미", PlayerCompanyService.RECOMMENDED_INVESTMENT);
        tutorialService.confirmFoundingTeam(player.getId(),
                List.of("dev-01", "dev-02", "dev-03", "sales-01", "ops-01", "ops-02"));
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());

        assertThat(page(session)).contains("첫 제품은 무엇으로 기억될까요?", "안정성 65 → 70");
        mockMvc.perform(post("/companies/tutorial/start").session(session).param("direction", "ENTERPRISE_TRUST"));
        assertThat(page(session)).contains("엔터프라이즈 신뢰 · 0 / 4개월").doesNotContain("/companies/tutorial/prototype");

        tutorialService.processMonthly(player);
        tutorialService.processMonthly(player);
        assertThat(page(session)).contains("믿음은 가는데, 똑똑하진 않아요.", "안정성 70 → 74");
        mockMvc.perform(post("/companies/tutorial/prototype").session(session).param("response", "PUSH_STRENGTH"));
        tutorialService.processMonthly(player);
        tutorialService.processMonthly(player);
        assertThat(page(session)).contains("어떻게 세상에 알릴까요?", "한 달 더 다듬기", "안정성 74 → 78");

        var launched = mockMvc.perform(post("/companies/tutorial/launch").session(session).param("event", "DISCOUNT")).andReturn();
        assertThat(company.getTutorialStage()).isEqualTo(CompanyTutorialStage.LAUNCHED);
        String scene = mockMvc.perform(get("/main").param("view", "company").session(session)
                .flashAttrs(launched.getFlashMap())).andReturn().getResponse().getContentAsString();
        assertThat(scene).contains("data-company-launch-scene", "data-users=\"288000\"", "안정성 70 → 74", "/assets/launch/office.webp");
        assertThat(page(session)).doesNotContain("data-company-launch-scene");
    }

    private String page(MockHttpSession session) throws Exception {
        return mockMvc.perform(get("/main").param("view", "company").session(session))
                .andReturn().getResponse().getContentAsString();
    }
}
