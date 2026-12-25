package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.SecretaryBond;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SecretaryBondRepository extends JpaRepository<SecretaryBond, Long> {
    List<SecretaryBond> findByPlayer(Player player);
}
