package com.game.buildingstory.web;

/**
 * 도시 화면·전체 건물 현황 템플릿에서 건물마다 반복 호출하던 서비스 계산값을 조립 단계에서 미리 묶어 둔다.
 */
public record BuildingCardMetrics(
        long currentValue,
        long valuationProfit,
        String valuationProfitPercentText,
        long effectiveMonthlyRent,
        boolean canSell,
        String sellAvailabilityText
) {
}
