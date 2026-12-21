package com.game.buildingstory.repo;

import com.game.buildingstory.domain.CompanyOverseasBranch;
import com.game.buildingstory.domain.CompanyOverseasRegion;
import com.game.buildingstory.domain.PlayerCompany;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyOverseasBranchRepository extends JpaRepository<CompanyOverseasBranch, Long> {
    List<CompanyOverseasBranch> findByCompanyOrderById(PlayerCompany company);
    Optional<CompanyOverseasBranch> findByCompanyAndRegion(PlayerCompany company, CompanyOverseasRegion region);
}
