package com.game.buildingstory.service;

/** 방금 끝난 리모델링이나 유지보수 공사. 건물 사진이 반짝이는 연출에 필요한 값만 담는다. */
public record BuildingRemodel(
        long buildingId,
        /* 새 리모델링 단계(1~3). 단계가 오르지 않는 유지보수 공사는 0 */
        int look,
        /* 도시 화면의 건물 카드에 보이는 월세 */
        long rentBefore,
        long rentAfter) {

    /** 공사 결과 문구와 연출. 공사가 이뤄지지 않았으면 remodel은 null이다. */
    public record Result(String message, BuildingRemodel remodel) {
        static Result rejected(String message) {
            return new Result(message, null);
        }
    }
}
