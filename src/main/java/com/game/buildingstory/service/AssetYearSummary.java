package com.game.buildingstory.service;

import java.util.List;

/**
 * 한 해 동안 쌓인 개인 자산 기록. 결산을 만들 때 한 번 읽는다.
 *
 * <p>recordedMonths가 12보다 작으면 업데이트한 해라 일부 달만 쌓인 것이다. 0이면 기록이 없다.
 * topBuilding은 올해 월세를 가장 많이 낸 보유 건물이고 없으면 null이다.</p>
 */
public record AssetYearSummary(int year, int recordedMonths, int firstMonth, long rentIncome, long stockProfit,
                               long buildingValueChange, long upkeep, long interest,
                               TopBuilding topBuilding, List<AnnualReviewView.Moment> moments) {

    public record TopBuilding(String name, String image, long rent) {}
}
