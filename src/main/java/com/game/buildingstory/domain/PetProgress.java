package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * 화면 펫의 육성 기록이다.
 *
 * <p>규칙은 screen-pet.js에 있고 서버는 화면이 보낸 내용을 그대로 보관한다.
 * 브라우저 저장소는 접속 주소(포트)가 바뀌면 비어 보이므로 저장파일에도 남긴다.</p>
 */
@Entity
@Table(name = "pet_progress")
public class PetProgress {
    public static final int MAX_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = MAX_LENGTH)
    private String state;

    private long savedAt;

    protected PetProgress() {
    }

    public PetProgress(Player player) {
        this.player = player;
    }

    public String getState() {
        return state;
    }

    public long getSavedAt() {
        return savedAt;
    }

    public void save(String state, long savedAt) {
        this.state = state;
        this.savedAt = savedAt;
    }
}
