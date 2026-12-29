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
 * 플레이어가 획득한 칭호 하나.
 *
 * <p>평판 칭호와 업적 칭호를 함께 기록한다. achievedDay가 null이면 이번 업데이트 이전에
 * 이미 달성한 것으로, 타임라인에서 '기존 기록'으로 표시한다.</p>
 */
@Entity
@Table(indexes = @Index(name = "idx_player_title_player_title", columnList = "player_id, title"))
public class PlayerTitle {
    public static final String KIND_REPUTATION = "REPUTATION";
    public static final String KIND_ACHIEVEMENT = "ACHIEVEMENT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, length = 20)
    private String kind;

    private Integer achievedDay;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected PlayerTitle() {
    }

    public PlayerTitle(Player player, String title, String kind, Integer achievedDay) {
        this.player = player;
        this.title = title;
        this.kind = kind;
        this.achievedDay = achievedDay;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Player getPlayer() {
        return player;
    }

    public String getTitle() {
        return title;
    }

    public String getKind() {
        return kind;
    }

    public Integer getAchievedDay() {
        return achievedDay;
    }
}
