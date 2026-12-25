package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.GameEventRepository;
import org.springframework.stereotype.Service;

/**
 * 새 도시가 열렸다는 이벤트를 만든다.
 *
 * <p>평판은 월세 말고도 건물 구매, 기부, 임대 계약으로 오르므로 오른 순간을 쫓지 않고,
 * "열려 있지만 아직 알리지 않았고 가 본 적도 없는 도시"가 있는지를 하루에 한 번 확인한다.</p>
 */
@Service
public class CityOpeningService {
    public static final String EFFECT_PREFIX = "CITY_OPEN:";

    private final ReputationCatalog reputationCatalog;
    private final BuildingCatalog buildingCatalog;
    private final GameEventRepository gameEventRepository;

    public CityOpeningService(ReputationCatalog reputationCatalog, BuildingCatalog buildingCatalog,
                              GameEventRepository gameEventRepository) {
        this.reputationCatalog = reputationCatalog;
        this.buildingCatalog = buildingCatalog;
        this.gameEventRepository = gameEventRepository;
    }

    /** 알릴 도시가 있으면 하나만 이벤트로 저장하고 true. 다른 이벤트가 떠 있는지는 부르는 쪽이 확인한다. */
    public boolean announceDue(Player player) {
        return buildingCatalog.cities().stream()
                .filter(player::canClaimGovernmentCityGrant)
                .filter(city -> !"청주".equals(city))
                .filter(city -> reputationCatalog.isCityUnlocked(city, player.getReputation(), !player.isEmployed()))
                .filter(city -> !gameEventRepository.existsByPlayerAndEventKey(player, "city_open_" + city))
                .findFirst()
                .map(city -> announce(player, city))
                .isPresent();
    }

    private GameEvent announce(Player player, String city) {
        if ("서울".equals(city)) {
            player.scheduleStockUnlock(player.getElapsedDays() + 2);
        }
        return gameEventRepository.save(new GameEvent(
                player,
                "city_open_" + city,
                city + "이 열렸습니다",
                "이제 " + city + "의 건물을 거래할 수 있습니다.",
                "/assets/title/city-" + BuildingCatalog.citySlug(city) + ".jpg",
                EFFECT_PREFIX + city,
                "나중에 가기"
        ));
    }

    /** 도시 개방 이벤트가 가리키는 도시. 다른 이벤트면 null. */
    public static String openedCity(GameEvent event) {
        return event != null && event.getEffectKey().startsWith(EFFECT_PREFIX)
                ? event.getEffectKey().substring(EFFECT_PREFIX.length()) : null;
    }
}
