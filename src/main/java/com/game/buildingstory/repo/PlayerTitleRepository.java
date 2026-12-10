package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerTitle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlayerTitleRepository extends JpaRepository<PlayerTitle, Long> {
    List<PlayerTitle> findByPlayerOrderByAchievedDayDescIdDesc(Player player);

    boolean existsByPlayerAndTitle(Player player, String title);

    long countByPlayer(Player player);
}
