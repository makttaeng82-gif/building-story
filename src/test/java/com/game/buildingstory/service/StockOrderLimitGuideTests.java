package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StockOrderLimitGuideTests {

    @Test
    void buyCappedByFiveDayLimitShowsQuantityOnFirstLineAndApproxWithRefillOnSecond() {
        var guide = StockOrderLimitGuide.of(
                101_679L, 0L, 5_000_000L, 899_891L, 899_891L, 899_891L, 0L, 4
        );
        assertThat(guide.buyLine()).isEqualTo("이번에 살 수 있는 최대 899,891주");
        assertThat(guide.buyApproxText()).startsWith("지금 주가로 약 ");
        assertThat(guide.buyRefillLine()).isEqualTo("D-4에 다시 채워집니다");
        assertThat(guide.buyExhausted()).isFalse();
        assertThat(guide.buyOwnershipCapped()).isFalse();
        assertThat(guide.sellLine()).isEqualTo("보유한 주식이 없습니다");
        assertThat(guide.sellRefillLine()).isEmpty();
    }

    @Test
    void buyCappedByCashShowsCashLimitOnlyWithoutRefill() {
        var guide = StockOrderLimitGuide.of(
                100_000L, 0L, 5_000_000L, 900_000L, 900_000L, 12_345L, 0L, 3
        );
        assertThat(guide.buyLine()).isEqualTo("예수금으로 살 수 있는 최대 12,345주");
        assertThat(guide.buyApproxText()).isEmpty();
        assertThat(guide.buyRefillLine()).isEmpty();
        assertThat(guide.buyOwnershipCapped()).isFalse();
    }

    @Test
    void buyOwnershipCappedRemainsTrueEvenWhenCashIsSmallerThanAvailableBuy() {
        // 20% 한도 남은 5만 주, 5일 한도 90만 주, 예수금으로 12,345주 -> 안내는 예수금 한도지만 buyOwnershipCapped=true
        var guide = StockOrderLimitGuide.of(
                100_000L, 9_950_000L, 50_000L, 900_000L, 50_000L, 12_345L, 900_000L, 4
        );
        assertThat(guide.buyLine()).isEqualTo("예수금으로 살 수 있는 최대 12,345주");
        assertThat(guide.buyApproxText()).isEmpty();
        assertThat(guide.buyRefillLine()).isEmpty();
        assertThat(guide.buyOwnershipCapped()).isTrue();
    }

    @Test
    void buyCappedByOwnershipLimitShowsTwentyPercentReason() {
        var remaining = StockOrderLimitGuide.of(
                100_000L, 9_950_000L, 50_000L, 900_000L, 50_000L, 50_000L, 900_000L, 4
        );
        assertThat(remaining.buyLine()).isEqualTo("한 회사 주식은 20%까지만 살 수 있습니다 · 남은 50,000주");
        assertThat(remaining.buyApproxText()).isEmpty();
        assertThat(remaining.buyRefillLine()).isEmpty();
        assertThat(remaining.buyOwnershipCapped()).isTrue();

        var full = StockOrderLimitGuide.of(
                100_000L, 10_000_000L, 0L, 900_000L, 0L, 0L, 1_050_000L, 4
        );
        assertThat(full.buyLine()).isEqualTo("한 회사 주식은 20%까지만 살 수 있습니다 · 남은 0주");
        assertThat(full.buyApproxText()).isEmpty();
        assertThat(full.buyRefillLine()).isEmpty();
        assertThat(full.buyOwnershipCapped()).isTrue();
        assertThat(full.sellLine()).isEqualTo("보유 10,000,000주 중 이번에 1,050,000주까지 팔 수 있습니다");
        assertThat(full.sellRefillLine()).isEqualTo("D-4에 다시 채워집니다");
    }

    @Test
    void sellAllShowsFullHoldingWithoutRefill() {
        var guide = StockOrderLimitGuide.of(
                50_000L, 250_000L, 5_000_000L, 900_000L, 900_000L, 10_000L, 250_000L, 2
        );
        assertThat(guide.sellLine()).isEqualTo("보유 250,000주를 모두 팔 수 있습니다");
        assertThat(guide.sellRefillLine()).isEmpty();
    }

    @Test
    void buyExhaustedButSellAvailableShowsIndependentGuides() {
        // 핵심 회귀 케이스: 매수 5일 한도는 0주지만 매도는 90만 주 가능한 상태
        var guide = StockOrderLimitGuide.of(
                120_000L, 1_500_000L, 3_000_000L, 0L, 0L, 0L, 900_000L, 4
        );
        assertThat(guide.buyLine()).isEqualTo("이번 5일 치 매수 물량을 모두 사용했습니다");
        assertThat(guide.buyApproxText()).isEmpty();
        assertThat(guide.buyRefillLine()).isEqualTo("D-4에 다시 채워집니다");
        assertThat(guide.buyExhausted()).isTrue();
        assertThat(guide.sellLine()).isEqualTo("보유 1,500,000주 중 이번에 900,000주까지 팔 수 있습니다");
        assertThat(guide.sellRefillLine()).isEqualTo("D-4에 다시 채워집니다");
        assertThat(guide.sellExhausted()).isFalse();
    }

    @Test
    void sellExhaustedShowsReasonAndRefillAndTrillionAmountFormatsCleanly() {
        var guide = StockOrderLimitGuide.of(
                200_000L, 12_000_000L, 5_000_000L, 6_000_000L, 5_000_000L, 5_000_000L, 0L, 1
        );
        assertThat(guide.sellLine()).isEqualTo("보유 12,000,000주 중 이번 5일 치 매도 물량을 모두 사용했습니다");
        assertThat(guide.sellRefillLine()).isEqualTo("D-1에 다시 채워집니다");
        assertThat(guide.sellExhausted()).isTrue();

        var trillionBuy = StockOrderLimitGuide.of(
                200_000L, 0L, 10_000_000L, 6_000_000L, 6_000_000L, 6_000_000L, 0L, 5
        );
        assertThat(trillionBuy.buyLine()).isEqualTo("이번에 살 수 있는 최대 6,000,000주");
        assertThat(trillionBuy.buyApproxText()).contains("1조");
        assertThat(trillionBuy.buyRefillLine()).isEqualTo("D-5에 다시 채워집니다");
    }
}
