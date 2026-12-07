package com.game.buildingstory.domain;

import jakarta.persistence.*;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"player_id", "secretary_key"}))
public class SecretaryProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;
    @Column(nullable = false)
    private String secretaryKey;
    private String displayName;
    private String occupation;
    @Lob
    private byte[] portrait;

    protected SecretaryProfile() {}

    public SecretaryProfile(Player player, String secretaryKey) {
        this.player = player;
        this.secretaryKey = secretaryKey;
    }

    public String getSecretaryKey() { return secretaryKey; }
    public byte[] getPortrait() { return portrait; }

    public void update(String displayName, String occupation, byte[] newPortrait, boolean removePortrait) {
        this.displayName = displayName;
        this.occupation = occupation;
        if (newPortrait != null || removePortrait) {
            this.portrait = newPortrait;
        }
    }
}
