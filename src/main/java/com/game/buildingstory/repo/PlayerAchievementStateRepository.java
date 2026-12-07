package com.game.buildingstory.repo;

import com.game.buildingstory.domain.PlayerAchievementState;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerAchievementStateRepository extends JpaRepository<PlayerAchievementState, Long> {
}
