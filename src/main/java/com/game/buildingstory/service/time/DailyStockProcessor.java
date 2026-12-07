package com.game.buildingstory.service.time;

import com.game.buildingstory.service.EventFlowService;
import com.game.buildingstory.service.StockLimitOrderService;
import com.game.buildingstory.service.StockService;
import org.springframework.stereotype.Component;

/** 주식 해금, 가격 갱신, 업종 뉴스, 지정가 예약 주문을 하루 흐름에 반영한다. */
@Component
public class DailyStockProcessor implements DailyGameProcessor {
    private static final int ORDER = 300;
    private final StockService stockService;
    private final StockLimitOrderService stockLimitOrderService;
    private final EventFlowService eventFlowService;

    public DailyStockProcessor(
            StockService stockService,
            StockLimitOrderService stockLimitOrderService,
            EventFlowService eventFlowService
    ) {
        this.stockService = stockService;
        this.stockLimitOrderService = stockLimitOrderService;
        this.eventFlowService = eventFlowService;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public DailyProcessResult process(DailyProcessContext context) {
        if (stockService.activateUnlockNoticeIfDue(context.player())) {
            return activeEventSignal(context);
        }
        stockService.processPriceUpdates(context.player());
        String limitNotice = stockLimitOrderService.processTriggeredOrders(context.player());
        return limitNotice.isBlank()
                ? DailyProcessResult.continueWithoutNotice()
                : DailyProcessResult.continueWith(limitNotice);
    }

    private DailyProcessResult activeEventSignal(DailyProcessContext context) {
        long eventId = eventFlowService.activeEvent(context.player()).orElseThrow().getId();
        return DailyProcessResult.stop("EVENT:" + eventId);
    }
}
