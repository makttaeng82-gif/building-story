package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.service.StockCatalog;
import com.game.buildingstory.service.StockSpec;
import com.game.buildingstory.service.StockService;

/** 주식 투자 개방 장면에 보여 줄 내용. */
public record StockOpeningView(long eventId, int stockCount, int industryCount, String feeText) {
    /** 주식 개방 이벤트가 아니면 null. */
    static StockOpeningView of(GameEvent event, StockCatalog stockCatalog) {
        if (!StockService.isStockOpeningEvent(event)) {
            return null;
        }
        var specs = stockCatalog.all();
        int industries = (int) specs.stream().map(StockSpec::industry).distinct().count();
        return new StockOpeningView(event.getId(), specs.size(), industries, "0.3%");
    }
}
