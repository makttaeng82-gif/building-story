package com.game.buildingstory.domain;

/** 주주총회에서 던지는 표. 주주총회 뒤 네 번의 분기 배당에만 영향을 준다. */
public enum ShareholderMeetingChoice {
    EVERY_QUARTER("배당 확대"),
    YEAR_END("사업 투자");

    /** 연말에 한 번 받는 대신 매 분기 받는 것(4배)보다 조금 더 받는다. */
    public static final int YEAR_END_MULTIPLIER = 5;

    private final String title;

    ShareholderMeetingChoice(String title) {
        this.title = title;
    }

    public String title() { return title; }

    /** 주주총회 뒤 paymentNumber번째(1~4) 분기 배당에 더해지는 비율. */
    public int bonusPercent(ShareholderTier tier, int paymentNumber) {
        if (paymentNumber < 1 || paymentNumber > 4) return 0;
        if (this == EVERY_QUARTER) return tier.meetingBonusPercent();
        return paymentNumber == 4 ? tier.meetingBonusPercent() * YEAR_END_MULTIPLIER : 0;
    }
}
