package com.game.buildingstory.domain;

/**
 * 부동산 가격 평가 상태다.
 *
 * <p>5% 단위 7단계(85% 급매 ~ 115% 과열)로 구성되며, 기존 DB 호환을 위해
 * UNDER(90), FAIR(100), OVER(110) 상수명은 그대로 유지한다.</p>
 */
public enum ValuationStatus {
    BARGAIN("급매", 85),
    UNDER("저평가", 90),
    UNDER_5("소폭 저평가", 95),
    FAIR("시장가", 100),
    OVER_5("소폭 고평가", 105),
    OVER("고평가", 110),
    OVERHEAT("과열", 115);

    private final String label;
    private final int rate;

    ValuationStatus(String label, int rate) {
        this.label = label;
        this.rate = rate;
    }

    public String label() {
        return label;
    }

    public int rate() {
        return rate;
    }

    public boolean isDiscounted() {
        return rate < 100;
    }

    public boolean isPremium() {
        return rate > 100;
    }

    public boolean isBargain() {
        return this == BARGAIN;
    }

    public boolean isOverheat() {
        return this == OVERHEAT;
    }

    public int diffPercent() {
        return Math.abs(rate - 100);
    }

    public String hintText() {
        if (isDiscounted()) {
            return "매입 한정 " + diffPercent() + "% 할인 · 보유 후에는 현재 시세 기준으로 평가";
        }
        if (isPremium()) {
            return "매입 한정 " + diffPercent() + "% 할증 · 보유 후에는 현재 시세 기준으로 평가";
        }
        return "";
    }
}
