package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.CompanyQuarterlyReport;

/** 게임 달력을 상장기업의 회계연도와 분기로 변환한다. */
public final class FiscalQuarter {
    private FiscalQuarter() {
    }

    public static int currentPeriodIndex(Player player) {
        return (player.getYear() - 1) * 4 + (player.getMonth() - 1) / 3;
    }

    public static boolean isQuarterOpeningDay(Player player) {
        return player.getDay() == 1 && (player.getMonth() == 1
                || player.getMonth() == 4
                || player.getMonth() == 7
                || player.getMonth() == 10);
    }

    public static int fiscalYear(int periodIndex) {
        return Math.floorDiv(periodIndex, 4) + 1;
    }

    public static String periodTextFromMonthIndex(int monthIndex) {
        return GameCalendar.quarterTextFromMonthIndex(monthIndex);
    }

    /** 결산은 매달 1일에 지난달까지를 묶는다. 다른 상장사처럼 발표일이 아니라 끝난 달의 분기로 부른다. */
    public static String periodText(CompanyQuarterlyReport report, Player player) {
        if (report.getPublishedElapsedDay() > 0) {
            return GameCalendar.quarterTextFromElapsedDay(
                    Math.max(1, Math.min(report.getPublishedElapsedDay(), player.getElapsedDays()) - 1));
        }
        int currentMonthIndex = (player.getYear() - 1) * 12 + player.getMonth() - 1;
        return GameCalendar.quarterTextFromMonthIndex(
                Math.min(report.getEndingPeriodIndex(), currentMonthIndex) - 1);
    }

    public static int quarter(int periodIndex) {
        return Math.floorMod(periodIndex, 4) + 1;
    }

    public static int nextQuarterStartElapsedDay(Player player) {
        int quarterEndMonth = ((player.getMonth() - 1) / 3 + 1) * 3;
        int daysUntilNextQuarter = daysInMonth(player.getMonth()) - player.getDay() + 1;
        for (int month = player.getMonth() + 1; month <= quarterEndMonth; month++) {
            daysUntilNextQuarter += daysInMonth(month);
        }
        return player.getElapsedDays() + daysUntilNextQuarter;
    }

    private static int daysInMonth(int month) {
        return switch (month) {
            case 2 -> 28;
            case 4, 6, 9, 11 -> 30;
            default -> 31;
        };
    }
}
