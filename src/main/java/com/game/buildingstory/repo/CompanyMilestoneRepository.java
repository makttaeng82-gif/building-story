package com.game.buildingstory.repo;

import com.game.buildingstory.domain.CompanyMilestone;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyMilestoneRepository extends JpaRepository<CompanyMilestone, Long> {
    boolean existsByPlayerAndStockKeyAndKind(Player player, String stockKey, String kind);

    Optional<CompanyMilestone> findByPlayerAndStockKeyAndKind(Player player, String stockKey, String kind);

    List<CompanyMilestone> findByPlayerAndProcessedFalseAndDueDayLessThanEqual(Player player, int dueDay);

    long countByPlayer(Player player);
}
