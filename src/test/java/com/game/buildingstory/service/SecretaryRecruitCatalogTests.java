package com.game.buildingstory.service;

import com.game.buildingstory.service.SecretaryRecruitCatalog.Celebration;
import com.game.buildingstory.service.SecretaryRecruitCatalog.Scene;
import com.game.buildingstory.service.SecretaryRecruitCatalog.Stage;
import com.game.buildingstory.service.SecretaryRecruitCatalog.Text;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SecretaryRecruitCatalogTests {

    @Test
    void countsMatchSpecificationAndNoBlankLines() {
        int sceneCount = 0;
        int preJoinCount = 0;
        int groupCount = 0;
        int giftCount = 0;
        int repeatCount = 0;
        int celebrationCount = 0;

        for (String key : SecretaryRecruitCatalog.SECRETARY_KEYS) {
            for (Stage stage : Stage.values()) {
                Scene scene = SecretaryRecruitCatalog.scene(key, stage);
                assertThat(scene.title()).isNotBlank();
                assertThat(scene.button()).isNotBlank();
                assertThat(scene.lines()).isNotEmpty();
                scene.lines().forEach(line -> {
                    assertThat(line).isNotBlank();
                    assertThat(SecretaryRecruitCatalog.fill(line, "설아름")).doesNotContain("{");
                    assertThat(SecretaryRecruitCatalog.fill(line, "신수아")).doesNotContain("{");
                });
                sceneCount++;
            }

            List<Text> preJoin = SecretaryRecruitCatalog.preJoinTexts(key);
            assertThat(preJoin).hasSize("secretary-1".equals(key) ? 5 : 6);
            preJoin.forEach(t -> {
                assertThat(t.mine()).isNotBlank();
                assertThat(t.theirs()).isNotBlank();
                assertThat(SecretaryRecruitCatalog.fill(t.mine(), "설아름")).doesNotContain("{");
                assertThat(SecretaryRecruitCatalog.fill(t.theirs(), "신수아")).doesNotContain("{");
            });
            preJoinCount += preJoin.size();

            assertThat(SecretaryRecruitCatalog.welcome(key)).isNotBlank();
            assertThat(SecretaryRecruitCatalog.firstWord(key)).isNotBlank();
            assertThat(SecretaryRecruitCatalog.aloneWord(key)).isNotBlank();
            groupCount += 3;

            List<String> preGifts = SecretaryRecruitCatalog.preJoinGiftReactions(key);
            assertThat(preGifts).hasSize(3);
            preGifts.forEach(line -> assertThat(line).isNotBlank());
            giftCount += preGifts.size();

            for (String giftKey : SecretaryRecruitCatalog.GIFT_KEYS) {
                String reaction = SecretaryRecruitCatalog.giftReaction(key, giftKey);
                assertThat(reaction).isNotBlank();
                assertThat(SecretaryRecruitCatalog.fill(reaction, "설아름")).doesNotContain("{");
                giftCount++;
            }

            List<String> repeats = SecretaryRecruitCatalog.repeatGiftReactions(key);
            assertThat(repeats).hasSize(5);
            repeats.forEach(line -> assertThat(line).isNotBlank());
            repeatCount += repeats.size();

            for (Celebration occasion : Celebration.values()) {
                String line = SecretaryRecruitCatalog.celebration(key, occasion);
                assertThat(line).isNotBlank();
                assertThat(SecretaryRecruitCatalog.fill(line, "설아름")).doesNotContain("{");
                celebrationCount++;
            }
        }

        List<Text> greetings = SecretaryRecruitCatalog.greetings();
        assertThat(greetings).hasSize(3);
        greetings.forEach(t -> {
            assertThat(t.mine()).isNotBlank();
            assertThat(t.theirs()).isNotBlank();
        });

        assertThat(sceneCount).isEqualTo(18);
        assertThat(preJoinCount).isEqualTo(35);
        assertThat(greetings).hasSize(3);
        assertThat(groupCount).isEqualTo(18);
        assertThat(giftCount).isEqualTo(108);
        assertThat(repeatCount).isEqualTo(30);
        assertThat(celebrationCount).isEqualTo(30);
    }

    @Test
    void homeCityMapsAllSixSecretaries() {
        assertThat(SecretaryRecruitCatalog.homeCity("secretary-1")).isEqualTo("청주");
        assertThat(SecretaryRecruitCatalog.homeCity("secretary-2")).isEqualTo("세종");
        assertThat(SecretaryRecruitCatalog.homeCity("secretary-3")).isEqualTo("대전");
        assertThat(SecretaryRecruitCatalog.homeCity("secretary-4")).isEqualTo("부산");
        assertThat(SecretaryRecruitCatalog.homeCity("secretary-5")).isEqualTo("인천");
        assertThat(SecretaryRecruitCatalog.homeCity("secretary-6")).isEqualTo("서울");
    }

    @Test
    void fillAppliesKoreanParticlesAndHandlesNonKoreanNames() {
        String template = "{이름이} {이름은} {이름을} {이름의} {이름}";
        assertThat(SecretaryRecruitCatalog.fill(template, "설아름"))
                .isEqualTo("설아름이 설아름은 설아름을 설아름의 설아름");
        assertThat(SecretaryRecruitCatalog.fill(template, "신수아"))
                .isEqualTo("신수아가 신수아는 신수아를 신수아의 신수아");
        assertThat(SecretaryRecruitCatalog.fill(template, "Alex"))
                .isEqualTo("Alex가 Alex는 Alex를 Alex의 Alex");
        assertThat(SecretaryRecruitCatalog.fill(template, "A1"))
                .isEqualTo("A1가 A1는 A1를 A1의 A1");
        assertThat(SecretaryRecruitCatalog.fill(template, ""))
                .isEqualTo("비서가 비서는 비서를 비서의 비서");
        assertThat(SecretaryRecruitCatalog.fill(null, "설아름")).isEmpty();
    }
}
