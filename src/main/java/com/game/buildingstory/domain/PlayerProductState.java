package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** 플레이어별 제품 수명주기 상태. NPC 기업에만 쓰고 내 기업은 기업 콘텐츠가 관리한다. */
@Entity
@Table(name = "player_product_state", uniqueConstraints =
        @UniqueConstraint(name = "uk_player_product_state",
                columnNames = {"player_id", "stock_key", "product_key"}))
public class PlayerProductState {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = 40)
    private String stockKey;

    @Column(nullable = false, length = 60)
    private String productKey;

    @Column(nullable = false, length = 40)
    private String name;

    @Column(nullable = false, length = 40)
    private String category;

    @Column(nullable = false)
    private int shareBasisPoints;

    @Column(nullable = false, length = 16)
    private String stage;

    @Column(nullable = false, length = 16)
    private String outcome;

    @Column(nullable = false)
    private int launchedDay;

    @Column(nullable = false)
    private int nextStageDay;

    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected PlayerProductState() {
    }

    public PlayerProductState(Player player, String stockKey, String productKey, String name, String category,
                              int shareBasisPoints, String stage, String outcome,
                              int launchedDay, int nextStageDay) {
        this.player = player;
        this.stockKey = stockKey;
        this.productKey = productKey;
        this.name = name;
        this.category = category;
        this.shareBasisPoints = shareBasisPoints;
        this.stage = stage;
        this.outcome = outcome;
        this.launchedDay = launchedDay;
        this.nextStageDay = nextStageDay;
        this.active = true;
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

    public String getProductKey() {
        return productKey;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public int getShareBasisPoints() {
        return shareBasisPoints;
    }

    public String getStage() {
        return stage;
    }

    public String getOutcome() {
        return outcome;
    }

    public int getLaunchedDay() {
        return launchedDay;
    }

    public int getNextStageDay() {
        return nextStageDay;
    }

    public boolean isActive() {
        return active;
    }

    public void advance(String nextStage, int nextStageDay) {
        this.stage = nextStage;
        this.nextStageDay = nextStageDay;
    }

    public void retire() {
        this.active = false;
    }

    public void schedule(int day) {
        this.nextStageDay = day;
    }

    public void updateShareBasisPoints(int shareBasisPoints) {
        this.shareBasisPoints = shareBasisPoints;
    }
}
