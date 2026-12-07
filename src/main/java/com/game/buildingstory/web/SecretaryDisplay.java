package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.service.GameEventCatalog;
import com.game.buildingstory.service.SecretaryProfileService;
import com.game.buildingstory.service.SecretaryProfileService.Presentation;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

import java.util.List;
import java.util.Objects;

@Component
@RequestScope
public class SecretaryDisplay {
    private final SecretaryProfileService service;
    private Long playerId;
    private List<Presentation> cached;

    public SecretaryDisplay(SecretaryProfileService service) {
        this.service = service;
    }

    public List<Presentation> all(Player player) {
        if (cached == null || !Objects.equals(playerId, player.getId())) {
            playerId = player.getId();
            cached = service.presentations(playerId);
        }
        return cached;
    }

    public Presentation profile(Player player, String key) {
        return all(player).stream().filter(profile -> profile.key().equals(key)).findFirst().orElseThrow();
    }

    public Presentation eventProfile(Player player, GameEvent event) {
        String effect = event.getEffectKey();
        if (GameEventCatalog.EFFECT_FIRST_TENANT_MOVE_IN.equals(effect)) {
            return profile(player, "secretary-1");
        }
        if (effect == null || !effect.startsWith("SECRETARY_TENANT_") || !effect.contains(":")) {
            return null;
        }
        String key = effect.substring(effect.indexOf(':') + 1);
        return all(player).stream().filter(profile -> profile.key().equals(key)).findFirst().orElse(null);
    }
}
