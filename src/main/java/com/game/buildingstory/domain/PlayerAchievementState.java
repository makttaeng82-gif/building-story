package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class PlayerAchievementState {
    @Id
    private Long playerId;

    @Column(nullable = false, length = 4096)
    private String earnedKeys;

    protected PlayerAchievementState() {
    }

    public PlayerAchievementState(Long playerId, String earnedKeys) {
        this.playerId = playerId;
        this.earnedKeys = earnedKeys;
    }

    public String getEarnedKeys() {
        return earnedKeys;
    }

    public void updateEarnedKeys(String keys) {
        this.earnedKeys = keys;
    }
}
