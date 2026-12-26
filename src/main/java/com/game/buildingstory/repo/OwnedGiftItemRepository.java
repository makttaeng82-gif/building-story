package com.game.buildingstory.repo;

import com.game.buildingstory.domain.OwnedGiftItem;
import org.springframework.data.jpa.repository.JpaRepository;

/** 비서 개편 전에 사 둔 선물을 환급할 때만 읽는다. */
public interface OwnedGiftItemRepository extends JpaRepository<OwnedGiftItem, Long> {
}
