package com.game.buildingstory.domain;

import java.util.Optional;

/** 발행주식 대비 보유 비율로 정하는 주주 등급. 저장하지 않고 지금 보유량으로 계산한다. */
public enum ShareholderTier {
    REGISTERED("등재 주주", "0.1%", 10, 0, "회사 이름을 새긴 명패"),
    MAJOR("주요 주주", "1%", 100, 10, "1년에 한 번 주주총회 투표"),
    LARGE("대주주", "5%", 500, 20, "주주총회에서 더 받는 배당 2배"),
    CORE("핵심 주주", "20%", 2_000, 30, "주주총회에서 더 받는 배당 3배");

    private final String title;
    private final String percentText;
    private final int requiredBasisPoints;
    private final int meetingBonusPercent;
    private final String reward;

    ShareholderTier(String title, String percentText, int requiredBasisPoints, int meetingBonusPercent, String reward) {
        this.title = title;
        this.percentText = percentText;
        this.requiredBasisPoints = requiredBasisPoints;
        this.meetingBonusPercent = meetingBonusPercent;
        this.reward = reward;
    }

    public String title() { return title; }
    public String percentText() { return percentText; }
    public String reward() { return reward; }

    /** 매 분기 배당을 더 받기로 했을 때 한 번에 늘어나는 비율. 0이면 주주총회에 참석할 수 없다. */
    public int meetingBonusPercent() { return meetingBonusPercent; }

    public long requiredShares(long issuedShares) {
        return Math.ceilDiv(Math.multiplyExact(issuedShares, (long) requiredBasisPoints), 10_000L);
    }

    public Optional<ShareholderTier> next() {
        return ordinal() + 1 < values().length ? Optional.of(values()[ordinal() + 1]) : Optional.empty();
    }

    public static Optional<ShareholderTier> of(long shares, long issuedShares) {
        ShareholderTier reached = null;
        for (ShareholderTier tier : values()) {
            if (issuedShares > 0 && shares >= tier.requiredShares(issuedShares)) reached = tier;
        }
        return Optional.ofNullable(reached);
    }
}
