package com.game.buildingstory.repo;

import com.game.buildingstory.domain.PetProgress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PetProgressRepository extends JpaRepository<PetProgress, Long> {
    Optional<PetProgress> findByPlayerId(Long playerId);
}
