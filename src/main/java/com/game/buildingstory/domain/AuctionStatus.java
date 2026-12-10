package com.game.buildingstory.domain;

/**
 * 경매 이벤트의 진행 상태다.
 *
 * <p>ACTIVE는 입찰 가능(서명 대기 포함), RESULT는 결과 표시 중, COMPLETED는 더 이상 화면에 표시하지 않는 종료 상태다.
 * 서명 대기는 별도 값이 아니라 AuctionEvent.signingPending으로 구분한다. H2 ENUM 컬럼은 값을 추가할 수 없어서
 * 상태 값을 늘리면 기존 세이브가 깨진다.</p>
 */
public enum AuctionStatus {
    ACTIVE,
    RESULT,
    COMPLETED
}
