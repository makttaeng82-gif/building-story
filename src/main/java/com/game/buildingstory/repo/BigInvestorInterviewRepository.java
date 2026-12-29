package com.game.buildingstory.repo;

import com.game.buildingstory.domain.BigInvestorInterview;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BigInvestorInterviewRepository extends JpaRepository<BigInvestorInterview, Long> {
    Optional<BigInvestorInterview> findFirstByPlayerAndStatusInOrderByIdDesc(
            Player player, Collection<BigInvestorInterview.Status> statuses
    );

    Optional<BigInvestorInterview> findFirstByPlayerAndStockKeyAndStatusInOrderByIdDesc(
            Player player, String stockKey, Collection<BigInvestorInterview.Status> statuses
    );

    Optional<BigInvestorInterview> findFirstByPlayerAndStockKeyOrderByIdDesc(Player player, String stockKey);

    List<BigInvestorInterview> findByPlayerAndStatusIn(Player player, Collection<BigInvestorInterview.Status> statuses);

    boolean existsByPlayerAndDecisionId(Player player, Long decisionId);

    void deleteByPlayerAndFinishedDayLessThan(Player player, int cutoffDay);

    void deleteByPlayer(Player player);
}
