package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "owned_gift_item", uniqueConstraints =
        @UniqueConstraint(name = "uk_owned_gift_player_key", columnNames = {"player_id", "gift_key"}))
public class OwnedGiftItem {
    /*
     * 비서 개편 전에 상점에서 사 둔 선물이다. 새로 생기지 않고, SecretaryRecruitMigration이 옛 가격으로 돌려준 뒤 지운다.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    private String giftKey;
    private int quantity;

    protected OwnedGiftItem() {
    }

    public OwnedGiftItem(Player player, String giftKey, int quantity) {
        this.player = player;
        this.giftKey = giftKey;
        this.quantity = Math.max(0, quantity);
    }

    public Long getId() {
        return id;
    }

    public Player getPlayer() {
        return player;
    }

    public String getGiftKey() {
        return giftKey;
    }

    public int getQuantity() {
        return quantity;
    }
}
