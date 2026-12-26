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

/**
 * 1:1 문자에서 주고받은 한 번의 대화다. 합류 전 문자와 모든 선물을 남긴다.
 *
 * <p>이름은 사용자가 바꿀 수 있으므로 대사는 이름을 채우기 전의 원문으로 저장한다.</p>
 */
@Entity
@Table(name = "secretary_message", indexes = @Index(name = "ix_secretary_message", columnList = "player_id, secretary_key"))
public class SecretaryMessage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    private String secretaryKey;
    private int elapsedDay;
    /** 선물이면 선물 키, 문자면 null. */
    private String giftKey;
    @Column(length = 500)
    private String mine;
    @Column(length = 500)
    private String theirs;

    protected SecretaryMessage() {
    }

    private SecretaryMessage(Player player, String secretaryKey, String giftKey, String mine, String theirs) {
        this.player = player;
        this.secretaryKey = secretaryKey;
        this.elapsedDay = player.getElapsedDays();
        this.giftKey = giftKey;
        this.mine = mine;
        this.theirs = theirs;
    }

    public static SecretaryMessage text(Player player, String secretaryKey, String mine, String theirs) {
        return new SecretaryMessage(player, secretaryKey, null, mine, theirs);
    }

    public static SecretaryMessage gift(Player player, String secretaryKey, String giftKey, String theirs) {
        return new SecretaryMessage(player, secretaryKey, giftKey, null, theirs);
    }

    public String getSecretaryKey() {
        return secretaryKey;
    }

    public int getElapsedDay() {
        return elapsedDay;
    }

    public String getGiftKey() {
        return giftKey;
    }

    public String getMine() {
        return mine;
    }

    public String getTheirs() {
        return theirs;
    }
}
