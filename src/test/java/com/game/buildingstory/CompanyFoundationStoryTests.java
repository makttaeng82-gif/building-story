package com.game.buildingstory;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.CompanyFoundationStoryService;
import com.game.buildingstory.service.EventFlowService;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.web.SessionKeys;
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

/** 서울 2·3호(1막 + 지원금 100억) -> 서울 4호 180일(2막) -> 기업 설립 4컷 축하 스토리 회귀 테스트. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:hq-story-suite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CompanyFoundationStoryTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private OwnedBuildingRepository buildingRepository;
    @Autowired private OwnedSecretaryRepository secretaryRepository;
    @Autowired private CompanyFoundationStoryService storyService;
    @Autowired private EventFlowService eventFlowService;
    @Autowired private GameService gameService;

    @Test
    void act1Seoul2DreamComicAct1Seoul3Grant100BAndAct2RoadmapAndD90Choice() throws Exception {
        Player p = playerRepository.save(new Player("story_p1", "pw-hash"));
        p.completeStory();
        p.addCash(500_000_000_000L);
        p.addReputation(50_000_000);
        p.changeCity("서울");
        playerRepository.save(p);

        // 서울 2호 보유 -> 신수아를 먼저 만나고, 합류한 뒤 서울 화면 진입 시 4컷 컷씬 모달 발동 + 스마트폰 [회사] 앱 창업 준비 보드 표시
        buildingRepository.save(new OwnedBuilding(p, "서울", 2, "빌딩", "강남 업무빌딩", 40_000_000_000L, 40_000_000_000L, 353_333_300L, 0));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());

        mockMvc.perform(get("/main").param("view", "city").session(session)).andExpect(status().isOk());
        GameEvent meeting = eventFlowService.activeEvent(p).orElseThrow();
        assertThat(meeting.getEffectKey()).isEqualTo("SECRETARY_SCENE:MEET:secretary-6");
        eventFlowService.completeEvent(p.getId(), meeting.getId());
        secretaryRepository.save(new OwnedSecretary(p, "secretary-6", 27));

        String htmlS2 = mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlS2).contains("강남의 밤, 새로운 꿈", "story-comic-grid", "AI 기업 창업 준비 보드");

        GameEvent ev2 = eventFlowService.activeEvent(p).orElseThrow();
        assertThat(ev2.getEffectKey()).isEqualTo(CompanyFoundationStoryService.EFFECT_SEOUL2_DREAM);
        eventFlowService.completeEvent(p.getId(), ev2.getId());
        assertThat(playerRepository.findById(p.getId()).orElseThrow().isSeoul2StorySeen()).isTrue();

        // 서울 3호 보유 -> 서울 화면 진입 시 연구원 미팅 모달 -> 확인 시 정부 창업 지원금 100억 1회 지급
        buildingRepository.save(new OwnedBuilding(p, "서울", 3, "빌딩", "잠실 중형 비즈니스타워", 75_000_000_000L, 75_000_000_000L, 780_000_000L, 0));
        long cashBeforeGrant = playerRepository.findById(p.getId()).orElseThrow().getCash();
        mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk());
        GameEvent ev3 = eventFlowService.activeEvent(p).orElseThrow();
        assertThat(ev3.getEffectKey()).isEqualTo(CompanyFoundationStoryService.EFFECT_SEOUL3_GRANT);
        eventFlowService.completeEvent(p.getId(), ev3.getId());

        Player afterGrant = playerRepository.findById(p.getId()).orElseThrow();
        assertThat(afterGrant.isSeoul3GrantClaimed()).isTrue();
        assertThat(afterGrant.getCash()).isEqualTo(cashBeforeGrant + CompanyFoundationStoryService.SEOUL3_STARTUP_GRANT);

        // 재호출 시 100억 중복 지급 방지
        storyService.applySeoul3Grant(afterGrant);
        assertThat(afterGrant.getCash()).isEqualTo(cashBeforeGrant + CompanyFoundationStoryService.SEOUL3_STARTUP_GRANT);

        // 제2막: 서울 4호 보유 시 총괄비서 사택 입주 장면이 먼저 뜨고, 확인한 뒤 D-90 구간 진입 시 여의도 루머 선택 모달 확인
        buildingRepository.save(new OwnedBuilding(p, "서울", 4, "빌딩", "여의도 대형 오피스복합", 170_000_000_000L, 170_000_000_000L, 1_833_333_300L, 0));
        afterGrant.scheduleCompanyUnlock(afterGrant.getElapsedDays() + 80); // D-80 (D-90~D-31 구간)
        playerRepository.save(afterGrant);

        mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk());
        GameEvent residence = eventFlowService.activeEvent(afterGrant).orElseThrow();
        assertThat(residence.getEffectKey()).isEqualTo(com.game.buildingstory.service.SecretaryRecruitService.CHIEF_RESIDENCE_EFFECT);
        eventFlowService.completeEvent(afterGrant.getId(), residence.getId());

        String htmlD80 = mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlD80).contains("여의도 AI 프로젝트 루머", "공개 티저로 기대감 선점", "비밀 유지 후 깜짝 발표");

        GameEvent evD90 = eventFlowService.activeEvent(afterGrant).orElseThrow();
        eventFlowService.cancelEvent(afterGrant.getId(), evD90.getId());
        assertThat(playerRepository.findById(afterGrant.getId()).orElseThrow().getFoundationStoryChoice())
                .isEqualTo(CompanyFoundationStoryService.CHOICE_STEALTH);
    }

    @Test
    void alreadyUnlockedCompanyPlayerDoesNotTriggerAct1Events() {
        Player p = playerRepository.save(new Player("story_unlocked", "pw-hash"));
        p.completeStory();
        p.unlockCompanyContent();
        p.changeCity("서울");
        playerRepository.save(p);
        buildingRepository.save(new OwnedBuilding(p, "서울", 2, "빌딩", "강남 업무빌딩", 40_000_000_000L, 40_000_000_000L, 353_333_300L, 0));

        assertThat(storyService.evaluateOnSeoulEntry(p)).isFalse();
        assertThat(eventFlowService.activeEvent(p)).isEmpty();
    }

    @Test
    void launchComicShowsInCompanyViewAndRedirectsBackToCompanyAndUnlockedRoadmapAndZeroSecFallback() throws Exception {
        Player p = playerRepository.save(new Player("story_launch_p", "pw-hash"));
        p.completeStory();
        p.addCash(500_000_000_000L);
        p.changeCity("청주");
        p.scheduleCompanyUnlock(p.getElapsedDays() + 25); // D-25 (서울 외 도시에서도 D-90 루머 및 0비서 폴백 동작)
        playerRepository.save(p);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, p.getId());

        // 0비서 상태에서도 제2막 알림함 폴백 노출
        String htmlZeroSec = mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlZeroSec).contains("창업 준비", "phone-stat-grid is-2col");

        // 서울이 아닌 도시에서도 D-90 루머(D-25 포함) 활성화 가능
        assertThat(storyService.activateD90RumorIfDue(p)).isTrue();
        GameEvent d90 = eventFlowService.activeEvent(p).orElseThrow();
        eventFlowService.completeEvent(p.getId(), d90.getId());

        // 설립 제안 수락 후(company==null) 폰 창업 보드가 "설립 제안 수락 완료" + 기업 화면 이동 버튼 표시
        Player unlocked = playerRepository.findById(p.getId()).orElseThrow();
        unlocked.unlockCompanyContent();
        playerRepository.save(unlocked);
        String htmlUnlocked = mockMvc.perform(get("/main").param("view", "city").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlUnlocked).contains("설립 제안 수락 완료", "기업 설립하러 가기 →");

        // 기업 설립 축하 4컷 모달: companyView에서 노출 + 완료 시 /main?view=company로 복귀
        storyService.triggerCompanyLaunchComic(unlocked, "테스트AI", "알파엔진");
        GameEvent launchEv = eventFlowService.activeEvent(unlocked).orElseThrow();
        assertThat(launchEv.getEffectKey()).isEqualTo(CompanyFoundationStoryService.EFFECT_COMPANY_LAUNCH_COMIC);

        String htmlCompany = mockMvc.perform(get("/main").param("view", "company").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(htmlCompany).contains("테스트AI 공식 출범", "story-comic-grid", "새로운 도전을 시작한다");

        mockMvc.perform(post("/events/" + launchEv.getId() + "/complete").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/main?view=company"));
    }
}
