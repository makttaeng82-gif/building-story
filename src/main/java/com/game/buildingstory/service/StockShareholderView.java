package com.game.buildingstory.service;

import com.game.buildingstory.domain.ShareholderMeetingChoice;

import java.util.List;

/** 주주 명패 창. goal은 지금 고른 회사의 다음 등급, plaques는 작은 회사부터 늘어놓은 명패다. */
public record StockShareholderView(Goal goal, List<Plaque> plaques) {
    public long ownedCount() {
        return plaques.stream().filter(plaque -> plaque.tierTitle() != null).count();
    }

    public long openMeetingCount() {
        return plaques.stream().filter(Plaque::meetingOpen).count();
    }

    /** tierTitle은 아직 주주가 아니면 null, 금액은 더 오를 등급이 없으면 null이다. */
    public record Plaque(String key, String name, String tierTitle, String sharePercentText,
                         String nextTitle, Long nextCost, boolean meetingOpen) {
    }

    public record Step(String percentText, String title, String reward, boolean reached, boolean next) {
    }

    /** nextTitle이 null이면 가장 높은 등급이다. */
    public record Goal(String key, String name, String tierTitle, String sharePercentText, int progressPercent,
                       String nextTitle, long remainingShares, long cost, long securitiesCash,
                       int waitDays, long sharesPerUpdate, List<Step> steps, Meeting meeting) {
    }

    public record Meeting(State state, long everyQuarterBonus, long yearEndBonus,
                          int everyQuarterPercent, int yearEndPercent,
                          ShareholderMeetingChoice choice, int remainingPayments) {
        /** NOT_INVITED: 지분 1% 미만, NO_DIVIDEND: 배당이 없어 안건이 없음, WAITING: 다음 1월을 기다림. */
        public enum State { NOT_INVITED, NO_DIVIDEND, WAITING, OPEN, VOTED }
    }
}
