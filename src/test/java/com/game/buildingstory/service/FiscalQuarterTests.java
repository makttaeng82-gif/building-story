package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyQuarterlyReport;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Player;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FiscalQuarterTests {
    /** 10월 1일에 발표한 7~9월 실적은 다른 상장사와 같이 3분기 실적이다. */
    @Test
    void reportIsNamedAfterTheQuarterThatEnded() {
        assertThat(periodText(GameCalendar.elapsedDay(10, 10, 1))).isEqualTo("10년 3분기");
        assertThat(periodText(GameCalendar.elapsedDay(11, 1, 1))).isEqualTo("10년 4분기");
    }

    private String periodText(int publishedDay) {
        Player player = mock(Player.class);
        when(player.getElapsedDays()).thenReturn(publishedDay + 20);
        CompanyQuarterlyReport report = mock(CompanyQuarterlyReport.class);
        when(report.getPublishedElapsedDay()).thenReturn(publishedDay);
        return FiscalQuarter.periodText(report, player);
    }
}
