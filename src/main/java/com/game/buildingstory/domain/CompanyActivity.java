package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 가격에 영향을 주지 않는 기업 활동 기록.
 *
 * <p>채용, 매장, 제품, 수상처럼 회사가 살아 움직이는 모습을 보여 주기 위한 짧은 소식이다.
 * 중요 뉴스(StockNewsArticle)와 분리해 시장 피드나 가격 계산에는 쓰지 않는다.</p>
 */
@Entity
@Table(indexes = @Index(name = "idx_company_activity_player_stock", columnList = "player_id, stock_key, elapsed_day DESC, id DESC"))
public class CompanyActivity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = 40)
    private String stockKey;

    @Column(nullable = false, length = 20)
    private String kind;

    @Column(nullable = false, length = 80)
    private String title;

    @Column(nullable = false, length = 300)
    private String body;

    @Column(nullable = false)
    private int elapsedDay;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected CompanyActivity() {
    }

    public CompanyActivity(Player player, String stockKey, String kind, String title, String body, int elapsedDay) {
        this.player = player;
        this.stockKey = stockKey;
        this.kind = kind;
        this.title = title;
        this.body = body;
        this.elapsedDay = elapsedDay;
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

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public int getElapsedDay() {
        return elapsedDay;
    }
}
