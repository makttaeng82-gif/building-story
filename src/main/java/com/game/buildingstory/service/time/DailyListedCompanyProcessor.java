package com.game.buildingstory.service.time;

import com.game.buildingstory.service.EarningsDigestService;
import com.game.buildingstory.service.ListedCompanyFinancialService;
import com.game.buildingstory.service.StockService;
import com.game.buildingstory.service.StockShareholderService;
import org.springframework.stereotype.Component;

/** 분기가 바뀐 뒤 첫 시장 갱신일에 상장기업 실적을 확정한다. 경매로 하루가 끊기면 주가 갱신과 함께 다음 날로 미룬다. */
@Component
public class DailyListedCompanyProcessor implements DailyGameProcessor {
    private static final int ORDER = 250;
    private final ListedCompanyFinancialService financialService;
    private final StockShareholderService shareholderService;
    private final StockService stockService;
    private final EarningsDigestService earningsDigestService;

    public DailyListedCompanyProcessor(ListedCompanyFinancialService financialService,
                                       StockShareholderService shareholderService, StockService stockService,
                                       EarningsDigestService earningsDigestService) {
        this.financialService = financialService;
        this.shareholderService = shareholderService;
        this.stockService = stockService;
        this.earningsDigestService = earningsDigestService;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public DailyProcessResult process(DailyProcessContext context) {
        if (!stockService.isPriceUpdateDue(context.player())
                || financialService.settlePreviousQuarterIfDue(context.player()) == 0) {
            return DailyProcessResult.continueWithoutNotice();
        }
        earningsDigestService.publish(context.player());
        var meetings = shareholderService.openMeetingNames(context.player());
        if (meetings.isEmpty()) {
            return DailyProcessResult.continueWithoutNotice();
        }
        return DailyProcessResult.continueWith(meetings.getFirst()
                + (meetings.size() > 1 ? " 외 " + (meetings.size() - 1) + "곳" : "") + "의 주주총회 투표가 열렸습니다");
    }
}
