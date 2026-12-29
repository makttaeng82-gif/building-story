package com.game.buildingstory.service;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * 주식 주문창의 매수·매도 수량 한도와 이유를 한 줄로 안내하는 뷰 모델.
 *
 * <p>한 번에 이유 하나만 보여 주어, 100% 버튼을 눌렀을 때 왜 덜 사지거나 덜 팔리는지 바로 알 수 있게 한다.</p>
 */
public record StockOrderLimitGuide(
        String buyLine,
        String buyApproxText,
        String buyRefillLine,
        boolean buyExhausted,
        boolean buyOwnershipCapped,
        String sellLine,
        String sellRefillLine,
        boolean sellExhausted,
        boolean sellExpanded
) {
    public static final StockOrderLimitGuide EMPTY = new StockOrderLimitGuide("", "", "", false, false, "", "", false, false);

    public static StockOrderLimitGuide of(
            long currentPrice,
            long ownedQuantity,
            long remainingOwnershipBuy,
            long liquidityBuy,
            long availableBuy,
            long maxAffordableBuy,
            long availableSell,
            int daysUntilNextUpdate
    ) {
        return of(currentPrice, ownedQuantity, remainingOwnershipBuy, liquidityBuy, availableBuy,
                maxAffordableBuy, availableSell, daysUntilNextUpdate, 0L, 0L);
    }

    public static StockOrderLimitGuide of(
            long currentPrice,
            long ownedQuantity,
            long remainingOwnershipBuy,
            long liquidityBuy,
            long availableBuy,
            long maxAffordableBuy,
            long availableSell,
            int daysUntilNextUpdate,
            long baseSellCapacity,
            long expandedSellCapacity
    ) {
        return of(currentPrice, ownedQuantity, remainingOwnershipBuy, liquidityBuy, availableBuy,
                maxAffordableBuy, availableSell, availableSell, daysUntilNextUpdate, baseSellCapacity, expandedSellCapacity);
    }

    public static StockOrderLimitGuide of(
            long currentPrice,
            long ownedQuantity,
            long remainingOwnershipBuy,
            long liquidityBuy,
            long availableBuy,
            long maxAffordableBuy,
            long liquiditySell,
            long availableSell,
            int daysUntilNextUpdate,
            long baseSellCapacity,
            long expandedSellCapacity
    ) {
        String refill = refillText(daysUntilNextUpdate);

        // 지분 20% 한도가 5일 한도보다 먼저(또는 같게) 걸리는지 문구 분기와 독립적으로 판정한다.
        boolean buyOwnershipCapped = remainingOwnershipBuy <= 0L || remainingOwnershipBuy <= liquidityBuy;
        String buyLine;
        String buyApproxText = "";
        String buyRefillLine = "";
        boolean buyExhausted = false;

        if (remainingOwnershipBuy <= 0L) {
            buyLine = "한 회사 주식은 20%까지만 살 수 있습니다 · 남은 0주";
        } else if (liquidityBuy <= 0L || availableBuy <= 0L) {
            buyLine = "이번 5일 치 매수 물량을 모두 사용했습니다";
            buyRefillLine = refill;
            buyExhausted = true;
        } else if (maxAffordableBuy < availableBuy) {
            buyLine = "예수금으로 살 수 있는 최대 " + qty(maxAffordableBuy) + "주";
        } else if (remainingOwnershipBuy <= liquidityBuy) {
            buyLine = "한 회사 주식은 20%까지만 살 수 있습니다 · 남은 " + qty(remainingOwnershipBuy) + "주";
        } else {
            long approxValue = safeMultiply(maxAffordableBuy, currentPrice);
            buyLine = "이번에 살 수 있는 최대 " + qty(maxAffordableBuy) + "주";
            buyApproxText = "지금 주가로 약 " + approxMoney(approxValue);
            buyRefillLine = refill;
        }

        String sellLine;
        String sellRefillLine = "";
        boolean sellExhausted = false;
        boolean sellExpanded = false;

        long extraCapacity = Math.max(0L, expandedSellCapacity - baseSellCapacity);
        long normalRemaining = Math.max(0L, liquiditySell - extraCapacity);
        long effectiveSellable = Math.min(ownedQuantity, availableSell);

        if (ownedQuantity <= 0L) {
            sellLine = "보유한 주식이 없습니다";
        } else if (availableSell <= 0L) {
            sellLine = "보유 " + qty(ownedQuantity) + "주 중 이번 5일 치 매도 물량을 모두 사용했습니다";
            sellRefillLine = refill;
            sellExhausted = true;
        } else if (baseSellCapacity > 0L && expandedSellCapacity > baseSellCapacity && effectiveSellable > normalRemaining) {
            sellLine = "지금 사람이 많아 이번에 " + qty(effectiveSellable) + "주까지 팔 수 있습니다";
            if (normalRemaining == 0L) {
                sellRefillLine = "평소 한도를 다 써서 지금부터는 "
                        + StockLiquidityPolicy.EXCESS_SELL_DISCOUNT_PERCENT + "% 싸게 팔립니다";
            } else {
                double multiplier = expandedSellCapacity / (double) baseSellCapacity;
                String multText = Math.abs(multiplier - Math.rint(multiplier)) < 0.05
                        ? String.format(Locale.ROOT, "%.0f", multiplier)
                        : String.format(Locale.ROOT, "%.1f", multiplier);
                sellRefillLine = "평소 " + qty(baseSellCapacity) + "주의 "
                        + multText
                        + "배 · 넘는 몫은 " + StockLiquidityPolicy.EXCESS_SELL_DISCOUNT_PERCENT + "% 싸게 팔립니다";
            }
            sellExpanded = true;
        } else if (availableSell < ownedQuantity) {
            sellLine = "보유 " + qty(ownedQuantity) + "주 중 이번에 " + qty(availableSell) + "주까지 팔 수 있습니다";
            sellRefillLine = refill;
        } else {
            sellLine = "보유 " + qty(ownedQuantity) + "주를 모두 팔 수 있습니다";
        }

        return new StockOrderLimitGuide(
                buyLine,
                buyApproxText,
                buyRefillLine,
                buyExhausted,
                buyOwnershipCapped,
                sellLine,
                sellRefillLine,
                sellExhausted,
                sellExpanded
        );
    }

    public static String refillText(int daysUntilNextUpdate) {
        return daysUntilNextUpdate <= 0
                ? "다음 주가 갱신 때 다시 채워집니다"
                : "D-" + daysUntilNextUpdate + "에 다시 채워집니다";
    }

    private static String qty(long value) {
        return NumberFormat.getNumberInstance(Locale.KOREA).format(Math.max(0L, value));
    }

    /** "약 915억원", "약 1조 2,340억원"처럼 한눈에 읽히는 근사 금액 표기. */
    static String approxMoney(long amount) {
        long abs = Math.max(0L, amount);
        long trillion = 1_000_000_000_000L;
        long hundredMillion = 100_000_000L;
        long tenThousand = 10_000L;
        if (abs >= trillion) {
            long jo = abs / trillion;
            long eok = Math.round((abs % trillion) / (double) hundredMillion);
            if (eok >= 10_000L) {
                jo += 1;
                eok = 0;
            }
            return eok > 0 ? qty(jo) + "조 " + qty(eok) + "억원" : qty(jo) + "조원";
        }
        if (abs >= hundredMillion) {
            long eok = Math.round(abs / (double) hundredMillion);
            return qty(eok) + "억원";
        }
        if (abs >= tenThousand) {
            long man = Math.round(abs / (double) tenThousand);
            return qty(man) + "만원";
        }
        return qty(abs) + "원";
    }

    private static long safeMultiply(long a, long b) {
        try {
            return Math.multiplyExact(Math.max(0L, a), Math.max(0L, b));
        } catch (ArithmeticException overflow) {
            return Long.MAX_VALUE;
        }
    }
}
