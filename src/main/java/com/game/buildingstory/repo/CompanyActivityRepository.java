package com.game.buildingstory.repo;

import com.game.buildingstory.domain.CompanyActivity;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CompanyActivityRepository extends JpaRepository<CompanyActivity, Long> {
    List<CompanyActivity> findTop20ByPlayerAndStockKeyOrderByElapsedDayDescIdDesc(Player player, String stockKey);

    boolean existsByPlayerAndStockKeyAndElapsedDayGreaterThanEqual(Player player, String stockKey, int elapsedDay);
}
