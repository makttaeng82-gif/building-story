package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;

/**
 * 여러 단계로 이어지는 기업 사건의 진행 상태.
 *
 * <p>단계별 기사는 StockNewsArticle로 발행하고, 이 엔티티는 다음 단계 시점과 현재 단계만 관리한다.
 * 기업당 활성 체인은 하나로 제한한다.</p>
 */
@Entity
public class CompanyEventChain {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = 40)
    private String stockKey;

    @Column(nullable = false, length = 24)
    private String chainType;

    @Column(nullable = false)
    private int stage;

    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false)
    private int nextStageDay;

    @Column(nullable = false)
    private int startedDay;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected CompanyEventChain() {
    }

    public CompanyEventChain(Player player, String stockKey, String chainType, int nextStageDay, int startedDay) {
        this.player = player;
        this.stockKey = stockKey;
        this.chainType = chainType;
        this.stage = 1;
        this.active = true;
        this.nextStageDay = nextStageDay;
        this.startedDay = startedDay;
        this.createdAt = LocalDateTime.now();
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

    public String getChainType() {
        return chainType;
    }

    public int getStage() {
        return stage;
    }

    public boolean isActive() {
        return active;
    }

    public int getNextStageDay() {
        return nextStageDay;
    }

    public int getStartedDay() {
        return startedDay;
    }

    public void advance(int nextStage, int nextStageDay) {
        this.stage = nextStage;
        this.nextStageDay = nextStageDay;
    }

    public void scheduleNextStage(int day) {
        this.nextStageDay = day;
    }

    public void close() {
        this.active = false;
    }
}
