package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/**
 * 종목별 지정가 자동 매수 · 익절 · 손절 예약 주문이다.
 */
@Entity
public class StockLimitOrder {
    public static final String TYPE_BUY_LIMIT = "BUY_LIMIT";
    public static final String TYPE_TAKE_PROFIT = "TAKE_PROFIT";
    public static final String TYPE_STOP_LOSS = "STOP_LOSS";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = 64)
    private String stockKey;

    @Column(nullable = false, length = 120)
    private String stockName;

    @Column(nullable = false, length = 24)
    private String orderType;

    private long targetPrice;
    private long quantity;
    private int createdElapsedDays;

    protected StockLimitOrder() {
    }

    public StockLimitOrder(Player player, String stockKey, String stockName, String orderType, long targetPrice, long quantity) {
        this.player = player;
        this.stockKey = stockKey;
        this.stockName = stockName;
        this.orderType = orderType;
        this.targetPrice = targetPrice;
        this.quantity = quantity;
        this.createdElapsedDays = player.getElapsedDays();
    }

    public Long getId() {
        return id;
    }

    public Player getPlayer() {
        return player;
    }

    public String getStockKey() {
        return stockKey;
    }

    public String getStockName() {
        return stockName;
    }

    public String getOrderType() {
        return orderType;
    }

    public long getTargetPrice() {
        return targetPrice;
    }

    public long getQuantity() {
        return quantity;
    }

    public int getCreatedElapsedDays() {
        return createdElapsedDays;
    }

    public void keepRemainingQuantity(long remainingQuantity) {
        if (remainingQuantity <= 0 || remainingQuantity >= quantity) {
            throw new IllegalArgumentException("남은 예약 수량이 올바르지 않습니다.");
        }
        quantity = remainingQuantity;
    }

    public boolean isTriggeredBy(long currentPrice) {
        if (currentPrice <= 0L) {
            return false;
        }
        return switch (orderType) {
            case TYPE_BUY_LIMIT, TYPE_STOP_LOSS -> currentPrice <= targetPrice;
            case TYPE_TAKE_PROFIT -> currentPrice >= targetPrice;
            default -> false;
        };
    }

    public String typeLabel() {
        return switch (orderType) {
            case TYPE_BUY_LIMIT -> "저점 매수";
            case TYPE_TAKE_PROFIT -> "익절 매도";
            case TYPE_STOP_LOSS -> "손절 매도";
            default -> orderType;
        };
    }

    public String conditionLabel() {
        return switch (orderType) {
            case TYPE_BUY_LIMIT -> "이하 매수";
            case TYPE_TAKE_PROFIT -> "이상 익절";
            case TYPE_STOP_LOSS -> "이하 손절";
            default -> "";
        };
    }

    public String cssTone() {
        return switch (orderType) {
            case TYPE_BUY_LIMIT -> "buy";
            case TYPE_TAKE_PROFIT -> "profit";
            case TYPE_STOP_LOSS -> "loss";
            default -> "buy";
        };
    }
}
