package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;

/**
 * 재개발의 마지막 결과(확정·백지화) 한 건.
 *
 * <p>발표 순간의 앞뒤 금액은 나중에 다시 계산할 수 없으므로 이벤트의 effectKey에 함께 적어 둔다.
 * 결과는 이미 반영된 뒤라 이벤트를 확인해도 따로 처리할 일은 없다.</p>
 */
public record RedevelopmentAnnouncement(long buildingId, boolean approved, String fromStage, int valueBonusPercent,
                                        long valueBefore, long valueAfter, long incomeBefore, long incomeAfter) {
    private static final String EFFECT_PREFIX = "REDEVELOPMENT:";

    GameEvent toEvent(Player player, OwnedBuilding building) {
        return new GameEvent(player,
                "redevelopment_" + buildingId,
                approved ? "재개발이 확정됐습니다" : "재개발이 백지화됐습니다",
                building.getCity() + " " + building.getName()
                        + (approved ? "의 재개발이 확정되어 시세와 월세가 올랐습니다." : "의 재개발이 백지화되어 시세가 내렸습니다."),
                BuildingCatalog.imagePath(building.getCity(), building.getBuildingSlot() == null ? 1 : building.getBuildingSlot()),
                EFFECT_PREFIX + String.join(":", String.valueOf(buildingId), approved ? "APPROVED" : "CANCELLED", fromStage,
                        String.valueOf(valueBonusPercent), String.valueOf(valueBefore), String.valueOf(valueAfter),
                        String.valueOf(incomeBefore), String.valueOf(incomeAfter)),
                "확인");
    }

    /** 재개발 결과 이벤트가 아니면 null. */
    public static RedevelopmentAnnouncement of(GameEvent event) {
        if (event == null || !event.getEffectKey().startsWith(EFFECT_PREFIX)) {
            return null;
        }
        String[] parts = event.getEffectKey().substring(EFFECT_PREFIX.length()).split(":");
        return new RedevelopmentAnnouncement(Long.parseLong(parts[0]), "APPROVED".equals(parts[1]), parts[2],
                Integer.parseInt(parts[3]), Long.parseLong(parts[4]), Long.parseLong(parts[5]),
                Long.parseLong(parts[6]), Long.parseLong(parts[7]));
    }
}
