package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

/** 종목 위험도별 5일 유동성과 주문량에 따른 평균·최종 가격 충격을 계산한다. */
@Component
public class StockLiquidityPolicy {
    private static final int MAX_MARGINAL_IMPACT_BASIS_POINTS = 800;
    public static final int EXCESS_SELL_IMPACT_BASIS_POINTS = 500;
    public static final int EXCESS_SELL_DISCOUNT_PERCENT = EXCESS_SELL_IMPACT_BASIS_POINTS / 100;

    public long capacity(StockSpec stock) {
        return capacity(stock, stock.issuedShares());
    }

    public long capacity(StockSpec stock, long tradableShares) {
        int capacityBasisPoints = switch (stock.riskType()) {
            case SAFE -> 50;
            case NORMAL -> 35;
            case AGGRESSIVE -> 20;
        };
        return Math.max(1L, Math.max(1L, tradableShares) * capacityBasisPoints / 10_000L);
    }

    /**
     * 누적 순매수 비율의 제곱을 한 주문 구간에서 적분해 평균 체결 충격을 구한다.
     * 따라서 같은 주문을 여러 번 나눠도 전체 평균 체결가는 사실상 같아진다.
     */
    public PriceImpact priceImpact(long capacity, long beforeNetBuy, long signedQuantity) {
        return priceImpact(capacity, capacity, beforeNetBuy, signedQuantity);
    }

    /**
     * 매도 한도가 평소 한도(buyCapacity)보다 넓어졌을 때의 가격 충격을 계산한다.
     * 순매도가 평소 한도 이하인 구간은 기존 제곱식을 그대로 쓰고, 넘는 매도 물량은 -5%(-500bp)로 체결한다.
     * 거래 뒤 시장가 최종 충격은 기존과 같이 -8%(-800bp)에서 멈춘다.
     */
    public PriceImpact priceImpact(long buyCapacity, long sellCapacity, long beforeNetBuy, long signedQuantity) {
        long effectiveSellCapacity = Math.max(buyCapacity, sellCapacity);
        long afterNetBuy = Math.addExact(beforeNetBuy, signedQuantity);
        if (buyCapacity <= 0 || signedQuantity == 0 || afterNetBuy > buyCapacity || afterNetBuy < -effectiveSellCapacity) {
            throw new IllegalArgumentException("가격 충격을 계산할 수 없는 주문입니다.");
        }
        int excessBasisPoints = signedQuantity < 0
                ? EXCESS_SELL_IMPACT_BASIS_POINTS
                : MAX_MARGINAL_IMPACT_BASIS_POINTS;
        double average = (impactIntegral(afterNetBuy, buyCapacity, excessBasisPoints)
                - impactIntegral(beforeNetBuy, buyCapacity, excessBasisPoints))
                / signedQuantity;
        double finalImpact = marginalImpact(afterNetBuy, buyCapacity);
        return new PriceImpact(
                (int) Math.round(average),
                (int) Math.round(finalImpact)
        );
    }

    private double marginalImpact(long netBuy, long capacity) {
        if (netBuy <= -capacity) {
            return -MAX_MARGINAL_IMPACT_BASIS_POINTS;
        }
        double ratio = netBuy / (double) capacity;
        return Math.copySign(MAX_MARGINAL_IMPACT_BASIS_POINTS * ratio * ratio, ratio);
    }

    private double impactIntegral(long netBuy, long capacity, int excessBasisPoints) {
        if (netBuy < -capacity) {
            double boundary = MAX_MARGINAL_IMPACT_BASIS_POINTS * (double) capacity / 3.0;
            return boundary + excessBasisPoints * (double) (-capacity - netBuy);
        }
        double absolute = Math.abs((double) netBuy);
        return MAX_MARGINAL_IMPACT_BASIS_POINTS * absolute * absolute * absolute
                / (3.0 * capacity * capacity);
    }

    public record PriceImpact(int averageBasisPoints, int finalBasisPoints) {
    }
}
