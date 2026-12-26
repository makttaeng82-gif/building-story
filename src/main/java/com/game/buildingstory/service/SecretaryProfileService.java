package com.game.buildingstory.service;

import com.game.buildingstory.domain.SecretaryProfile;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.SecretaryProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SecretaryProfileService {
    private final SecretaryCatalog catalog;
    private final SecretaryProfileRepository profiles;
    private final PlayerRepository players;

    public SecretaryProfileService(SecretaryCatalog catalog, SecretaryProfileRepository profiles, PlayerRepository players) {
        this.catalog = catalog;
        this.profiles = profiles;
        this.players = players;
    }

    @Transactional(readOnly = true)
    public List<Presentation> presentations(Long playerId) {
        var custom = (playerId == null ? List.<SecretaryProfileRepository.Summary>of() : profiles.summaries(playerId))
                .stream().collect(Collectors.toMap(SecretaryProfileRepository.Summary::getSecretaryKey, Function.identity()));
        return catalog.all().stream().map(spec -> {
            var profile = custom.get(spec.key());
            boolean hasPortrait = profile != null && profile.getHasPortrait();
            return new Presentation(spec.key(), profile == null ? spec.name() : profile.getDisplayName(),
                    profile == null ? spec.origin() : profile.getOccupation(),
                    hasPortrait ? "/character-settings/portrait/" + spec.key() : spec.imagePath(), hasPortrait);
        }).toList();
    }

    /** 비서 키별 이름. 사용자가 바꾼 이름이 있으면 그 이름이다. */
    public Map<String, String> names(Long playerId) {
        return presentations(playerId).stream().collect(Collectors.toMap(Presentation::key, Presentation::name));
    }

    public String name(Long playerId, String key) {
        return names(playerId).getOrDefault(key, "비서");
    }

    @Transactional
    public void configure(long playerId, List<Change> changes) {
        for (Change change : changes) {
            if (catalog.find(change.key()).isEmpty()
                    || change.name().length() < 2 || change.name().length() > 5
                    || change.occupation().length() < 2 || change.occupation().length() > 7) {
                throw new IllegalArgumentException("이름은 2~5자, 직업은 2~7자로 입력하세요.");
            }
        }
        var player = players.findByIdForUpdate(playerId).orElseThrow();
        if (!changes.isEmpty()) {
            var existing = profiles.findByPlayerId(playerId).stream()
                    .collect(Collectors.toMap(SecretaryProfile::getSecretaryKey, Function.identity()));
            for (Change change : changes) {
                var profile = existing.getOrDefault(change.key(), new SecretaryProfile(player, change.key()));
                profile.update(change.name(), change.occupation(), change.portrait(), change.removePortrait());
                profiles.save(profile);
            }
        }
        player.completeSecretaryProfileSetup();
    }

    @Transactional(readOnly = true)
    public Optional<byte[]> portrait(long playerId, String key) {
        return profiles.findByPlayerIdAndSecretaryKey(playerId, key).map(SecretaryProfile::getPortrait);
    }

    public record Change(String key, String name, String occupation, byte[] portrait, boolean removePortrait) {}

    public record Presentation(String key, String name, String occupation, String imagePath, boolean hasPortrait) {
        public String label() {
            return occupation.isBlank() ? name : name + " · " + occupation;
        }
    }
}
