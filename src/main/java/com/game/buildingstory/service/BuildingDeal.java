package com.game.buildingstory.service;

/** 방금 끝난 건물 매매. 매매 장면을 그리는 데 필요한 값만 담는다. */
public record BuildingDeal(
        Kind kind,
        long buildingId,
        String name,
        String city,
        String imagePath,
        /* 구매는 산 값, 판매는 판 값 */
        long price,
        /* 판매에서 이익과 손해를 견줄 처음 산 값 */
        long purchasePrice,
        long monthlyRent,
        long loanAmount,
        /* 판매 뒤 실제로 들어온 현금 */
        long payout,
        /* 구매 뒤 이 도시에서 가진 건물 수 */
        long cityCount) {

    public enum Kind { BUY, SELL }

    /** 매매 결과 문구와 장면. 매매가 이뤄지지 않았으면 deal은 null이다. */
    public record Result(String message, BuildingDeal deal) {
        static Result rejected(String message) {
            return new Result(message, null);
        }
    }
}
