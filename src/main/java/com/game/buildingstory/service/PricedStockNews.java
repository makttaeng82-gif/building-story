package com.game.buildingstory.service;

/**
 * 뉴스 한 건이 주가를 움직이는 크기를 정한다.
 *
 * <p>확정 기사는 나온 봉에서 전부 반영한다. 미확인 기사는 사실일 확률만큼만 먼저 반영하고,
 * 결론이 나오면 나머지를 반영하거나 되돌린다. 그래서 기사만 보고 따라 사서는 평균적으로 이득이 없다.</p>
 */
public interface PricedStockNews {
    StockNewsDirection direction();

    StockNewsCertainty certainty();

    int priceImpactBasisPoints();

    int durationRefreshes();

    int confirmationChancePercent();

    /** 사건이 사실로 확정됐을 때 주가가 움직이는 전체 폭. */
    default int fullImpactBasisPoints() {
        return direction().signed(priceImpactBasisPoints() * durationRefreshes());
    }

    /** 기사가 나온 봉에서 먼저 움직이는 폭. */
    default int openingImpactBasisPoints() {
        return certainty() == StockNewsCertainty.CONFIRMED
                ? fullImpactBasisPoints()
                : fullImpactBasisPoints() * expectedSharePercent() / 100;
    }

    /** 결론이 나기 전에 시장이 예상하는 평균 결과. 전체 폭에 대한 비율이다. */
    default int expectedSharePercent() {
        return confirmationChancePercent();
    }
}
