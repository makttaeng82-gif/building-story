package com.game.buildingstory.repo;

import com.game.buildingstory.domain.CompanyEventChain;
import com.game.buildingstory.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyEventChainRepository extends JpaRepository<CompanyEventChain, Long> {
    List<CompanyEventChain> findByPlayerAndActiveTrueOrderById(Player player);

    Optional<CompanyEventChain> findByPlayerAndStockKeyAndActiveTrue(Player player, String stockKey);

    long countByPlayerAndActiveTrue(Player player);

    boolean existsByPlayerAndStockKeyAndActiveTrue(Player player, String stockKey);
}
