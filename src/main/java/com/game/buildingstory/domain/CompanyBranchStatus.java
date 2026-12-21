package com.game.buildingstory.domain;

/** 해외지사 3단계 설립 상태. */
public enum CompanyBranchStatus {
    NEGOTIATING("정부 협상 중"),
    LAND_READY("토지 매입 가능"),
    CONSTRUCTING("사옥 건설 중"),
    OPERATING("운영 중");

    private final String displayName;

    CompanyBranchStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() { return displayName; }
}
