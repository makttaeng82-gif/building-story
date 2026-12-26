package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.service.SecretaryRecruitService;

import java.util.Arrays;
import java.util.List;

/** 서울 4호 총괄비서 사택 입주 장면에 보여 줄 내용. */
public record ChiefResidenceSceneView(
        long eventId,
        String secretaryName,
        String portraitPath,
        String title,
        List<String> lines,
        String actionLabel
) {
    /** 사택 입주 장면 이벤트가 아니면 null. */
    static ChiefResidenceSceneView of(GameEvent event, Player player, SecretaryDisplay secretaryDisplay) {
        if (!SecretaryRecruitService.isChiefResidenceEvent(event)) {
            return null;
        }
        var profile = secretaryDisplay.profile(player, SecretaryRecruitService.CHIEF_KEY);
        List<String> lines = event.getBody() == null
                ? List.of()
                : Arrays.stream(event.getBody().split("\n"))
                        .map(String::trim)
                        .filter(line -> !line.isEmpty())
                        .toList();
        return new ChiefResidenceSceneView(
                event.getId(),
                profile.name(),
                profile.imagePath(),
                event.getTitle(),
                lines,
                event.getActionLabel()
        );
    }
}
