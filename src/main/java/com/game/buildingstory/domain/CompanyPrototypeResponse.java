package com.game.buildingstory.domain;

/** 시제품 시험 결과에 대한 답. 답하지 않으면 KEEP과 같다. */
public enum CompanyPrototypeResponse {
    FIX_WEAKNESS("약점을 고친다", 3_000_000_000L),
    PUSH_STRENGTH("강점을 더 민다", 3_000_000_000L),
    KEEP("그대로 간다", 0L);

    private final String displayName;
    private final long cost;

    CompanyPrototypeResponse(String displayName, long cost) {
        this.displayName = displayName;
        this.cost = cost;
    }

    public String getDisplayName() { return displayName; }
    public long getCost() { return cost; }
}
