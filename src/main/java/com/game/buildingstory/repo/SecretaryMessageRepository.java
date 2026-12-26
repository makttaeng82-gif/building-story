package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.SecretaryMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SecretaryMessageRepository extends JpaRepository<SecretaryMessage, Long> {
    List<SecretaryMessage> findByPlayerAndSecretaryKeyOrderById(Player player, String secretaryKey);
}
