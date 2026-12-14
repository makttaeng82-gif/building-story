package com.game.buildingstory.repo;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyValuationSnapshot;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ListedCompanyValuationSnapshotRepository extends JpaRepository<ListedCompanyValuationSnapshot, Long> {
    List<ListedCompanyValuationSnapshot> findByListedCompany_Player(Player player);

    Optional<ListedCompanyValuationSnapshot> findByListedCompanyAndFiscalPeriodIndex(ListedCompany company, int fiscalPeriodIndex);

    Optional<ListedCompanyValuationSnapshot> findFirstByListedCompanyOrderByFiscalPeriodIndexDesc(ListedCompany company);
}
