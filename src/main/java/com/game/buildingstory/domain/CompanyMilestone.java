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

/**
 * 상장·락업·첫 실적처럼 한 번만 발생하는 기업 마일스톤.
 *
 * <p>(player, stockKey, kind) 유니크 제약으로 백필과 처리가 중복되지 않게 한다.</p>
 */
@Entity
@Table(name = "company_milestone", uniqueConstraints =
        @UniqueConstraint(name = "uk_company_milestone_player_stock_kind",
                columnNames = {"player_id", "stock_key", "kind"}))
public class CompanyMilestone {
    public static final String KIND_LISTING = "LISTING";
    public static final String KIND_LOCKUP = "LOCKUP";
    public static final String KIND_FIRST_EARNINGS = "FIRST_EARNINGS";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = 40)
    private String stockKey;

    @Column(nullable = false, length = 24)
    private String kind;

    @Column(nullable = false)
    private int dueDay;

    @Column(nullable = false)
    private boolean processed;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected CompanyMilestone() {
    }

    public CompanyMilestone(Player player, String stockKey, String kind, int dueDay, boolean processed) {
        this.player = player;
        this.stockKey = stockKey;
        this.kind = kind;
        this.dueDay = dueDay;
        this.processed = processed;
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

    public String getKind() {
        return kind;
    }

    public int getDueDay() {
        return dueDay;
    }

    public boolean isProcessed() {
        return processed;
    }

    public void markProcessed() {
        this.processed = true;
    }
}
