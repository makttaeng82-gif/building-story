package com.game.buildingstory.domain;

/** 첫 제품을 세상에 알리는 방식. */
public enum CompanyLaunchEvent {
    QUIET("조용히 출시", "추가 효과 없음", 0L, 0.0, 0.0, 240_000L),
    SHOWCASE("발표회", "브랜드 +4 · 마케팅 +10", 3_000_000_000L, 4.0, 10.0, 240_000L),
    DISCOUNT("첫 달 할인", "첫 이용자 24만 → 28만 8,000명", 2_000_000_000L, 0.0, 0.0, 288_000L);

    private final String displayName;
    private final String effectText;
    private final long cost;
    private final double brandDelta;
    private final double marketingDelta;
    private final long firstUsers;

    CompanyLaunchEvent(
            String displayName, String effectText, long cost, double brandDelta, double marketingDelta, long firstUsers
    ) {
        this.displayName = displayName;
        this.effectText = effectText;
        this.cost = cost;
        this.brandDelta = brandDelta;
        this.marketingDelta = marketingDelta;
        this.firstUsers = firstUsers;
    }

    public String getDisplayName() { return displayName; }
    public String getEffectText() { return effectText; }
    public long getCost() { return cost; }
    public double getBrandDelta() { return brandDelta; }
    public double getMarketingDelta() { return marketingDelta; }
    public long getFirstUsers() { return firstUsers; }
}
