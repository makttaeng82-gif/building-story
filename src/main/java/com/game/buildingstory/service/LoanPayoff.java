package com.game.buildingstory.service;

/** 방금 담보대출을 모두 갚은 건물. 완납 장면을 그리는 데 필요한 값만 담는다. */
public record LoanPayoff(
        String name,
        String city,
        String imagePath,
        /* 마지막으로 갚은 원금 */
        long amount,
        /* 더는 내지 않는 월 이자 */
        long monthlyInterest,
        /* 다른 대출도 하나 없이 모두 갚았는지 */
        boolean debtFree) {
}
