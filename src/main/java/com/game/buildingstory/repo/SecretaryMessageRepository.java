package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.SecretaryMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SecretaryMessageRepository extends JpaRepository<SecretaryMessage, Long> {
    List<SecretaryMessage> findByPlayerAndSecretaryKeyOrderById(Player player, String secretaryKey);

    /** 비서마다 마지막으로 나눈 문자 하나. */
    @Query("select m from SecretaryMessage m where m.id in"
            + " (select max(x.id) from SecretaryMessage x where x.player = :player group by x.secretaryKey)")
    List<SecretaryMessage> findLatestBySecretary(@Param("player") Player player);
}
