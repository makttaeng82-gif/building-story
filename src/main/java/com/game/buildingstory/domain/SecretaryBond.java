package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 비서와 만나서 합류하기까지의 관계다.
 *
 * <p>{@link OwnedSecretary}에 행이 있으면 월급·단체방·업적·설립 조건에 모두 들어가므로,
 * 합류 전 상태는 이 표에 따로 둔다.</p>
 */
@Entity
@Table(name = "secretary_bond", uniqueConstraints =
        @UniqueConstraint(name = "uk_secretary_bond_player_key", columnNames = {"player_id", "secretary_key"}))
public class SecretaryBond {
    public static final int JOIN_AFFINITY = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    private String secretaryKey;
    private Integer metDay;
    private int affinity;
    private int affinityExperience;

    protected SecretaryBond() {
    }

    public SecretaryBond(Player player, String secretaryKey) {
        this.player = player;
        this.secretaryKey = secretaryKey;
        this.affinity = "secretary-1".equals(secretaryKey) ? 3 : 1;
    }

    public String getSecretaryKey() {
        return secretaryKey;
    }

    public boolean isMet() {
        return metDay != null;
    }

    public Integer getMetDay() {
        return metDay;
    }

    public void meet(int day) {
        if (metDay == null) {
            metDay = day;
        }
    }

    public int getAffinity() {
        return affinity;
    }

    public int getAffinityExperience() {
        return affinityExperience;
    }

    public int getRequiredAffinityExperience() {
        return OwnedSecretary.requiredAffinityExperienceAt(affinity);
    }
}
