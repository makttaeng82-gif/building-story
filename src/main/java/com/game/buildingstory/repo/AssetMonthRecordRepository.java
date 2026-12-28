package com.game.buildingstory.repo;

import com.game.buildingstory.domain.AssetMonthRecord;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 매월 1일 자산 기록. 한 달에 한 행만 쌓인다. */
public interface AssetMonthRecordRepository extends JpaRepository<AssetMonthRecord, Long> {
    Optional<AssetMonthRecord> findFirstByPlayerOrderByPeriodIndexDesc(Player player);

    List<AssetMonthRecord> findByPlayerAndPeriodIndexBetweenOrderByPeriodIndex(Player player, int from, int to);
}
