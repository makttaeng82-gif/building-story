package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** 한 종목에서 현재 5일 갱신 구간 동안 누적된 플레이어 주문 흐름을 저장한다. */
@Entity
@Table(name = "stock_liquidity_state", uniqueConstraints =
        @UniqueConstraint(name = "uk_stock_liquidity_player_key", columnNames = {"player_id", "stock_key"}))
public class StockLiquidityState {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    private String stockKey;
    private long capacity;
    /** 인터뷰 등으로 매도 한도만 넓어진 구간의 매도 한도. null이면 capacity와 같다. */
    private Long sellCapacity;
    private long netPlayerBuyQuantity;
    private long referencePrice;
    private int refreshedElapsedDays;

    protected StockLiquidityState() {
    }

    public StockLiquidityState(Player player, String stockKey, long capacity, long referencePrice) {
        this.player = player;
        this.stockKey = stockKey;
        refresh(capacity, capacity, referencePrice, player.getElapsedDays());
    }

    public String getStockKey() { return stockKey; }
    public long getCapacity() { return capacity; }
    public long getSellCapacity() { return sellCapacity == null ? capacity : Math.max(capacity, sellCapacity); }
    public long getNetPlayerBuyQuantity() { return netPlayerBuyQuantity; }
    public long getReferencePrice() { return referencePrice; }
    public int getRefreshedElapsedDays() { return refreshedElapsedDays; }

    /** 새 5일 가격이 만들어지면 주문 누적량을 비우고 그 가격을 새 충격 기준가로 삼는다. */
    public void refresh(long capacity, long referencePrice, int elapsedDays) {
        refresh(capacity, capacity, referencePrice, elapsedDays);
    }

    /** 새 5일 가격이 만들어지면 주문 누적량을 비우고 매수 한도·매도 한도·기준가를 고정한다. */
    public void refresh(long capacity, long sellCapacity, long referencePrice, int elapsedDays) {
        if (capacity <= 0 || sellCapacity <= 0 || referencePrice <= 0) {
            throw new IllegalArgumentException("유동성 수량과 기준가는 1 이상이어야 합니다.");
        }
        this.capacity = capacity;
        this.sellCapacity = Math.max(capacity, sellCapacity);
        this.netPlayerBuyQuantity = 0;
        this.referencePrice = referencePrice;
        this.refreshedElapsedDays = elapsedDays;
    }

    /** 배당락 시 기준가만 배당만큼 낮추고 현재 5일 구간의 누적 주문량과 한도는 유지한다. */
    public void rebaseReferencePrice(long dividendPerShare) {
        if (dividendPerShare <= 0) {
            return;
        }
        this.referencePrice = Math.max(1L, this.referencePrice - dividendPerShare);
    }

    /** 규칙 변경으로 산출 한도가 달라져도 현재 5일 구간의 누적 주문은 보존한다. */
    public void updateCapacity(long newCapacity) {
        if (newCapacity <= 0) {
            throw new IllegalArgumentException("유동성 수량은 1 이상이어야 합니다.");
        }
        boolean wasExpanded = this.sellCapacity != null && this.sellCapacity > this.capacity;
        if (wasExpanded) {
            long nextBase = Math.max(newCapacity, Math.max(0L, netPlayerBuyQuantity));
            this.capacity = nextBase;
            this.sellCapacity = Math.max(nextBase, Math.max(this.sellCapacity, Math.max(0L, -netPlayerBuyQuantity)));
        } else {
            long preserved = Math.max(newCapacity, Math.abs(netPlayerBuyQuantity));
            this.capacity = preserved;
            this.sellCapacity = preserved;
        }
    }

    public void applyNetBuyChange(long signedQuantity) {
        long next = Math.addExact(netPlayerBuyQuantity, signedQuantity);
        if (next > capacity || next < -getSellCapacity()) {
            throw new IllegalArgumentException("현재 유동성을 초과한 주문입니다.");
        }
        netPlayerBuyQuantity = next;
    }
}
