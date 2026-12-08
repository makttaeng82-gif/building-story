package com.game.buildingstory.service;

/**
 * 주식 종목의 내부 변동성 등급이다.
 *
 * <p>종목의 고정 기본 성격으로, 한 캔들 안의 고가·저가 경로 흔들림 등을 결정한다.
 * 종가의 기업 고유 변동성은 StockSpec에서 종목별로 별도 관리한다.</p>
 */
public enum StockRiskType {
    SAFE("낮음", 0.006),
    NORMAL("보통", 0.011),
    AGGRESSIVE("높음", 0.018);

    private final String label;
    private final double pathNoise;

    StockRiskType(String label, double pathNoise) {
        this.label = label;
        this.pathNoise = pathNoise;
    }

    public String label() {
        return label;
    }

    public double pathNoise() {
        return pathNoise;
    }
}
