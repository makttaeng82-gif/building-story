package com.game.buildingstory.domain;

/**
 * 부동산 단계 건물 특화 운영사업 6종.
 * 도시 해금 순서(청주→세종→대전→부산→인천→서울)에 따라 1종씩 개방되며,
 * 공실·퇴거 없이 고정 배수 수익을 제공한다(운영비는 일반 임대와 동일한 10%).
 */
public enum SpecializedBusinessType {
    PUBLIC_RENTAL("공공임대", "🏛️", "청주", 8, 200),
    COMMERCIAL_DISTRICT("상업구역", "🛍️", "세종", 10, 215),
    MEDICAL("메디컬", "🏥", "대전", 12, 225),
    INSTITUTION("기관사업", "🏢", "부산", 14, 235),
    HOTEL("호텔", "🏨", "인천", 15, 250),
    DATA_CENTER("데이터센터", "🖥️", "서울", 18, 265);

    public static final int MAX_PER_CITY = 2;
    public static final int MAX_GLOBAL_PER_TYPE = 2;
    public static final int CITY_SYNERGY_BONUS_PERCENT = 10;

    private final String displayName;
    private final String icon;
    private final String requiredCity;
    private final int conversionCostPercent;
    private final int rentMultiplierPercent;

    SpecializedBusinessType(
            String displayName,
            String icon,
            String requiredCity,
            int conversionCostPercent,
            int rentMultiplierPercent
    ) {
        this.displayName = displayName;
        this.icon = icon;
        this.requiredCity = requiredCity;
        this.conversionCostPercent = conversionCostPercent;
        this.rentMultiplierPercent = rentMultiplierPercent;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getIcon() {
        return icon;
    }

    public String getRequiredCity() {
        return requiredCity;
    }

    public int getConversionCostPercent() {
        return conversionCostPercent;
    }

    public int getRentMultiplierPercent() {
        return rentMultiplierPercent;
    }

    public String multiplierText() {
        return String.format("%.2fx", rentMultiplierPercent / 100.0);
    }

    public long conversionCost(long buildingMarketValue) {
        return Math.max(1L, Math.round(buildingMarketValue * (conversionCostPercent / 100.0)));
    }

    public long applyRentMultiplier(long baseRent) {
        return Math.max(0L, Math.round(baseRent * (rentMultiplierPercent / 100.0)));
    }

    public static SpecializedBusinessType fromKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        for (SpecializedBusinessType type : values()) {
            if (type.name().equalsIgnoreCase(key.trim())) {
                return type;
            }
        }
        return null;
    }
}
