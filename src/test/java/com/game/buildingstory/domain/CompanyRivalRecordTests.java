package com.game.buildingstory.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyRivalRecordTests {
    private final CompanyRivalRecord record = new CompanyRivalRecord();

    @Test
    void theFirstMonthIsNotAChangeSoOldSavesStartQuietly() {
        var change = record.record(true, false, 40);

        assertThat(change.shareFlipped()).isFalse();
        assertThat(change.techFlipped()).isFalse();
        assertThat(record.getShareStreak()).isEqualTo(1);
        assertThat(record.getFirstShareMonth()).isEqualTo(40);
        assertThat(record.getFirstTechMonth()).isNull();
    }

    @Test
    void losingAndRegainingBothCrownsIsRecordedOnce() {
        for (int month = 1; month <= 5; month++) record.record(true, true, month);
        var lost = record.record(false, true, 6);
        assertThat(lost.shareFlipped()).isTrue();
        assertThat(lost.previousShareMonths()).isEqualTo(5);
        assertThat(record.getReclaimedMonth()).isNull();

        record.record(true, true, 7);
        record.record(false, true, 8);
        record.record(true, true, 9);

        assertThat(record.getReclaimedMonth()).isEqualTo(7);
        assertThat(record.getBestBothStreak()).isEqualTo(5);
        assertThat(record.getBothStreak()).isEqualTo(1);
    }

    @Test
    void shareHistoryKeepsTheLatestTwoYears() {
        for (int month = 1; month <= 30; month++) record.remember(month, List.of(1.0, 2.0, 3.0));

        assertThat(record.shareHistory()).hasSize(24);
        assertThat(record.shareHistory().getFirst()).containsExactly(7.0, 1.0, 2.0, 3.0);
        assertThat(record.shareHistory().getLast().getFirst()).isEqualTo(30.0);
    }
}
