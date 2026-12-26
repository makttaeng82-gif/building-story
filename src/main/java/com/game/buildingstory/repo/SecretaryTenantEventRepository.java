package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.SecretaryTenantEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 비서 개편 전의 임차인 이벤트. 옛 저장파일을 옮길 때만 읽고 지운다. */
public interface SecretaryTenantEventRepository extends JpaRepository<SecretaryTenantEvent, Long> {
    List<SecretaryTenantEvent> findByPlayer(Player player);
}
