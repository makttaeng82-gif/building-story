package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventDefinition;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.GameEventRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 새 건물이 열렸다는 이벤트를 만든다.
 *
 * <p>평판은 건물 구매, 경매, 기부, 수리로도 오르고 퇴사로 한꺼번에 열리기도 한다. 오른 순간을 쫓지 않고
 * 마지막으로 알린 평판 단계와 지금 단계를 하루에 한 번 비교한다. 도시의 첫 건물은 {@link CityOpeningService}가 알린다.</p>
 */
@Service
public class BuildingUnlockService {
    private static final int NAMED_LIMIT = 3;

    private final ReputationCatalog reputationCatalog;
    private final BuildingCatalog buildingCatalog;
    private final GameEventRepository gameEventRepository;

    public BuildingUnlockService(ReputationCatalog reputationCatalog, BuildingCatalog buildingCatalog,
                                 GameEventRepository gameEventRepository) {
        this.reputationCatalog = reputationCatalog;
        this.buildingCatalog = buildingCatalog;
        this.gameEventRepository = gameEventRepository;
    }

    /** 알릴 건물이 있으면 이벤트 하나로 묶어 저장하고 true. 다른 이벤트가 떠 있는지는 부르는 쪽이 확인한다. */
    public boolean announceDue(Player player) {
        boolean resigned = !player.isEmployed();
        int reached = reputationCatalog.currentTier(player.getReputation(), resigned).requiredReputation();
        Integer announced = player.getAnnouncedUnlockReputation();
        if (announced != null && reached <= announced) {
            return false;
        }
        player.recordAnnouncedUnlockReputation(reached);
        if (announced == null) {
            // 예전 세이브는 이미 열린 건물을 다시 알리지 않고 지금부터 센다.
            return false;
        }
        List<ReputationTier> opened = reputationCatalog.newlyUnlocked(announced, reached, resigned).stream()
                .filter(tier -> tier.unlockBuildingSlot() > 1)
                .filter(tier -> !player.hasBuildingMilestone(tier.unlockCity(), tier.unlockBuildingSlot()))
                .toList();
        if (opened.isEmpty()) {
            return false;
        }
        announce(player, opened);
        return true;
    }

    private void announce(Player player, List<ReputationTier> opened) {
        ReputationTier top = opened.get(opened.size() - 1);
        if ("서울".equals(top.unlockCity())) {
            player.scheduleStockUnlock(player.getElapsedDays() + 2);
        }
        String names = opened.size() == 1
                ? top.unlockLabel() + " · " + building(top).name()
                : opened.stream().limit(NAMED_LIMIT)
                        .map(tier -> tier.unlockCity() + " " + building(tier).name())
                        .collect(Collectors.joining(", "));
        String more = opened.size() > NAMED_LIMIT ? " 외 " + (opened.size() - NAMED_LIMIT) + "곳" : "";
        gameEventRepository.save(new GameEvent(player, new GameEventDefinition(
                "unlock_" + top.unlockCity() + "_" + top.unlockBuildingSlot(),
                player.getMonth(),
                player.getDay(),
                "새 건물이 해금되었습니다",
                names + more + " 매물을 거래할 수 있습니다.",
                BuildingCatalog.imagePath(top.unlockCity(), top.unlockBuildingSlot()),
                "NONE"
        )));
    }

    private BuildingSpec building(ReputationTier tier) {
        return buildingCatalog.byCity(tier.unlockCity()).get(tier.unlockBuildingSlot() - 1);
    }
}
