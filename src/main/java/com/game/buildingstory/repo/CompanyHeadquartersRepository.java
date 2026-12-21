package com.game.buildingstory.repo;

import com.game.buildingstory.domain.CompanyHeadquarters;
import com.game.buildingstory.domain.PlayerCompany;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompanyHeadquartersRepository extends JpaRepository<CompanyHeadquarters, Long> {
    Optional<CompanyHeadquarters> findByCompany(PlayerCompany company);
}
