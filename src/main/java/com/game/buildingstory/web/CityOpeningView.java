package com.game.buildingstory.web;

import com.game.buildingstory.domain.EconomyBalanceRules;
import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.service.BuildingCatalog;
import com.game.buildingstory.service.BuildingSpec;
import com.game.buildingstory.service.CityOpeningService;

/** 도시 개방 장면에 보여 줄 내용. */
public record CityOpeningView(long eventId, String city, String cityKey, long grant, BuildingSpec firstBuilding) {
    /** 도시 개방 이벤트가 아니면 null. */
    static CityOpeningView of(GameEvent event, BuildingCatalog buildingCatalog) {
        String city = CityOpeningService.openedCity(event);
        return city == null ? null : new CityOpeningView(event.getId(), city, BuildingCatalog.citySlug(city),
                EconomyBalanceRules.governmentCityEntryGrant(city), buildingCatalog.byCity(city).get(0));
    }
}
