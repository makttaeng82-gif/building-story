package com.game.buildingstory.service;

/** 상장기업이 내릴 수 있는 경영 결정. 주가 폭은 보통 종목 기준이다. */
public enum CompanyDecisionType {
    EXPAND(500, -450),
    COST_CUT(300, -250),
    PRICE_WAR(350, -300),
    REPAY_DEBT(80, 80),
    RAISE_DIVIDEND(120, 120),
    REBUILD(0, 0);

    static final int REBUILD_START_BASIS_POINTS = -300;
    static final int REBUILD_END_BASIS_POINTS = 100;

    private final int successBasisPoints;
    private final int failureBasisPoints;

    CompanyDecisionType(int successBasisPoints, int failureBasisPoints) {
        this.successBasisPoints = successBasisPoints;
        this.failureBasisPoints = failureBasisPoints;
    }

    int impactBasisPoints(boolean success) {
        return success ? successBasisPoints : failureBasisPoints;
    }

    /** 발표한 날에는 성공할 확률만큼만 움직인다. 결과가 나오면 나머지를 움직여 평균은 0이 된다. */
    int openingBasisPoints(int successPercent) {
        return (successBasisPoints * successPercent + failureBasisPoints * (100 - successPercent)) / 100;
    }

    /** 결정한 날 바로 끝나는가. */
    boolean immediate() {
        return this == REPAY_DEBT || this == RAISE_DIVIDEND;
    }
}
