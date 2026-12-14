package com.game.buildingstory.repo;

import com.game.buildingstory.domain.CompanyDilemmaEvent;
import com.game.buildingstory.domain.PlayerCompany;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompanyDilemmaEventRepository extends JpaRepository<CompanyDilemmaEvent, Long> {
    Optional<CompanyDilemmaEvent> findFirstByCompanyAndResolvedFalseOrderByIdDesc(PlayerCompany company);

    Optional<CompanyDilemmaEvent> findFirstByCompanyOrderByOccurredMarketMonthDesc(PlayerCompany company);

    boolean existsByCompanyAndEventKey(PlayerCompany company, String eventKey);

    boolean existsByCompanyAndDilemmaKey(PlayerCompany company, String dilemmaKey);
}
