package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.ColumnDefault;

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
    public static final int GIFT_INTERVAL_DAYS = 5;
    public static final int TEXT_INTERVAL_DAYS = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    private String secretaryKey;
    private Integer metDay;
    private int affinity;
    private int affinityExperience;
    /** 만나기 전 안부 문자를 나눈 수. 설아름에게만 있다. */
    @ColumnDefault("0")
    private int greetingCount;
    /** 만난 뒤 합류하기 전까지 문자를 나눈 수. */
    @ColumnDefault("0")
    private int textCount;
    private Integer lastTextDay;
    private Integer lastGiftDay;
    /** 단체방에 들어온 날. 개편 전에 고용한 비서는 null. */
    private Integer joinedDay;
    /** 설립 멤버가 된 날(호감도·숙련도 30). */
    private Integer foundingDay;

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
            lastTextDay = null;
        }
    }

    public Integer getJoinedDay() {
        return joinedDay;
    }

    public void recordJoin(int day) {
        joinedDay = day;
    }

    public boolean isFoundingMember() {
        return foundingDay != null;
    }

    public void becomeFoundingMember(int day) {
        if (foundingDay == null) {
            foundingDay = day;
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

    /** 합류 전 호감도는 합류할 수 있는 5에서 멈춘다. */
    public void addAffinityExperience(int amount) {
        affinityExperience += amount;
        while (affinity < JOIN_AFFINITY && affinityExperience >= getRequiredAffinityExperience()) {
            affinityExperience -= getRequiredAffinityExperience();
            affinity++;
        }
        if (affinity >= JOIN_AFFINITY) {
            affinityExperience = 0;
        }
    }

    public boolean isReadyToJoin() {
        return affinity >= JOIN_AFFINITY;
    }

    public int getGreetingCount() {
        return greetingCount;
    }

    public void recordGreeting(int day) {
        greetingCount++;
        lastTextDay = day;
    }

    public int getTextCount() {
        return textCount;
    }

    public void recordText(int day) {
        textCount++;
        lastTextDay = day;
    }

    public int textWaitDays(int today) {
        return lastTextDay == null ? 0 : Math.max(0, lastTextDay + TEXT_INTERVAL_DAYS - today);
    }

    public void recordGift(int day) {
        lastGiftDay = day;
    }

    public int giftWaitDays(int today) {
        return lastGiftDay == null ? 0 : Math.max(0, lastGiftDay + GIFT_INTERVAL_DAYS - today);
    }
}
