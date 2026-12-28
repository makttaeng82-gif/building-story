package com.game.buildingstory.repo;

import com.game.buildingstory.domain.AnnualReview;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AnnualReviewRepository extends JpaRepository<AnnualReview, Long> {
    interface Grade {
        int getYear();
        String getCompanyGrade();
    }

    java.util.List<Grade> findByPlayerAndCompanyGradeIsNotNull(Player player);
    Optional<AnnualReview> findByPlayerAndYear(Player player, int year);
    boolean existsByPlayerAndYear(Player player, int year);
}
