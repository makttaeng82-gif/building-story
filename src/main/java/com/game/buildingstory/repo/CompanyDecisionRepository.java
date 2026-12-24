package com.game.buildingstory.repo;

import com.game.buildingstory.domain.CompanyDecision;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 상장기업의 경영 결정 기록을 조회한다. */
public interface CompanyDecisionRepository extends JpaRepository<CompanyDecision, Long> {
    List<CompanyDecision> findByPlayerAndFinishedDayIsNull(Player player);

    List<CompanyDecision> findByPlayerAndAnnouncedDayGreaterThan(Player player, int announcedDay);

    List<CompanyDecision> findTop4ByPlayerAndStockKeyOrderByAnnouncedDayDescIdDesc(Player player, String stockKey);
}
