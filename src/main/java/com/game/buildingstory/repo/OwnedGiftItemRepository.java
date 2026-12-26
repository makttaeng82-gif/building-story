package com.game.buildingstory.repo;

import com.game.buildingstory.domain.OwnedGiftItem;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 비서 개편 전에 사 둔 선물을 환급할 때만 읽는다. */
public interface OwnedGiftItemRepository extends JpaRepository<OwnedGiftItem, Long> {
    List<OwnedGiftItem> findByPlayer(Player player);
}
