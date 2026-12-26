package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "secretary_tenant_event", uniqueConstraints =
        @UniqueConstraint(name = "uk_secretary_tenant_player_key", columnNames = {"player_id", "secretary_key"}))
public class SecretaryTenantEvent {
    /*
     * 비서가 임차인으로 등장하는 장기 이벤트 상태다.
     *
     * 특정 건물에 비서가 거주하고, 플레이어가 요청을 해결하면 고용 가능 상태로 전환된다.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    private OwnedBuilding building;

    private String secretaryKey;
    private String city;
    private Integer startedDayCount;
    private Integer acceptedDayCount;
    private Integer dueDayCount;

    @Enumerated(EnumType.STRING)
    private SecretaryTenantEventStatus status;

    protected SecretaryTenantEvent() {
    }

    public SecretaryTenantEvent(Player player, OwnedBuilding building, String secretaryKey, String city, int startedDayCount) {
        this.player = player;
        this.building = building;
        this.secretaryKey = secretaryKey;
        this.city = city;
        this.startedDayCount = startedDayCount;
        this.status = SecretaryTenantEventStatus.TENANT;
    }

    public Long getId() {
        return id;
    }

    public Player getPlayer() {
        return player;
    }

    public OwnedBuilding getBuilding() {
        return building;
    }

    public String getSecretaryKey() {
        return secretaryKey;
    }

    public String getCity() {
        return city;
    }

    public SecretaryTenantEventStatus getStatus() {
        return status;
    }

    public void makeHireAvailable() {
        this.status = SecretaryTenantEventStatus.HIRE_AVAILABLE;
    }

    public void complete() {
        this.status = SecretaryTenantEventStatus.COMPLETED;
    }
}
