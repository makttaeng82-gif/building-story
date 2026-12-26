package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReputationCatalogTests {
    private final ReputationCatalog reputationCatalog = new ReputationCatalog();

    @Test
    void usesReducedReputationThresholdsForCityProgression() {
        assertThat(reputationCatalog.isBuildingUnlocked("청주", 4, 189, true)).isFalse();
        assertThat(reputationCatalog.isBuildingUnlocked("청주", 4, 190, true)).isTrue();
        assertThat(reputationCatalog.isBuildingUnlocked("대전", 4, 3_599, true)).isFalse();
        assertThat(reputationCatalog.isBuildingUnlocked("대전", 4, 3_600, true)).isTrue();
        assertThat(reputationCatalog.isBuildingUnlocked("부산", 4, 8_249, true)).isFalse();
        assertThat(reputationCatalog.isBuildingUnlocked("부산", 4, 8_250, true)).isTrue();
        assertThat(reputationCatalog.isBuildingUnlocked("서울", 4, 31_499, true)).isFalse();
        assertThat(reputationCatalog.isBuildingUnlocked("서울", 4, 31_500, true)).isTrue();
    }

    @Test
    void everythingFromSejongTwoNeedsResignation() {
        assertThat(reputationCatalog.isBuildingUnlocked("세종", 1, 375, false)).isTrue();
        for (String city : new String[] {"세종", "대전", "부산", "인천", "서울"}) {
            for (int slot = "세종".equals(city) ? 2 : 1; slot <= 4; slot++) {
                assertThat(reputationCatalog.isBuildingUnlocked(city, slot, 99_999, false)).as(city + slot).isFalse();
                assertThat(reputationCatalog.isBuildingUnlocked(city, slot, 99_999, true)).as(city + slot).isTrue();
            }
        }
    }
}
