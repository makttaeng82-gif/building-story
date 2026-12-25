package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerProductState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlayerProductStateRepository extends JpaRepository<PlayerProductState, Long> {
    List<PlayerProductState> findByPlayerAndStockKeyOrderById(Player player, String stockKey);

    List<PlayerProductState> findByPlayerAndStockKeyAndActiveTrueOrderById(Player player, String stockKey);

    List<PlayerProductState> findByPlayerAndActiveTrueAndNextStageDayLessThanEqual(Player player, int day);

    List<PlayerProductState> findByPlayerAndActiveTrue(Player player);

    boolean existsByPlayerAndStockKey(Player player, String stockKey);
}
