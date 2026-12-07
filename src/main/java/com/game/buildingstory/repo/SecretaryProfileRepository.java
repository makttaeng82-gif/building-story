package com.game.buildingstory.repo;

import com.game.buildingstory.domain.SecretaryProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SecretaryProfileRepository extends JpaRepository<SecretaryProfile, Long> {
    List<SecretaryProfile> findByPlayerId(long playerId);
    Optional<SecretaryProfile> findByPlayerIdAndSecretaryKey(long playerId, String secretaryKey);

    @Query("""
            select p.secretaryKey as secretaryKey, p.displayName as displayName, p.occupation as occupation,
                   case when p.portrait is null then false else true end as hasPortrait
              from SecretaryProfile p where p.player.id = :playerId
            """)
    List<Summary> summaries(@Param("playerId") long playerId);

    interface Summary {
        String getSecretaryKey();
        String getDisplayName();
        String getOccupation();
        boolean getHasPortrait();
    }
}
