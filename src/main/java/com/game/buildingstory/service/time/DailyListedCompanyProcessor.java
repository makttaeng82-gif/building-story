package com.game.buildingstory.service.time;

import com.game.buildingstory.service.ListedCompanyFinancialService;
import com.game.buildingstory.service.StockShareholderService;
import org.springframework.stereotype.Component;

/** 분기 첫날에 상장기업 실적을 확정하며, 중단 가능한 이벤트 처리보다 먼저 실행된다. */
@Component
public class DailyListedCompanyProcessor implements DailyGameProcessor {
    private static final int ORDER = 150;
    private final ListedCompanyFinancialService financialService;
    private final StockShareholderService shareholderService;

    public DailyListedCompanyProcessor(ListedCompanyFinancialService financialService,
                                       StockShareholderService shareholderService) {
        this.financialService = financialService;
        this.shareholderService = shareholderService;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public DailyProcessResult process(DailyProcessContext context) {
        if (financialService.settlePreviousQuarterIfDue(context.player()) == 0) {
            return DailyProcessResult.continueWithoutNotice();
        }
        var meetings = shareholderService.openMeetingNames(context.player());
        if (meetings.isEmpty()) {
            return DailyProcessResult.continueWithoutNotice();
        }
        return DailyProcessResult.continueWith(meetings.getFirst()
                + (meetings.size() > 1 ? " 외 " + (meetings.size() - 1) + "곳" : "") + "의 주주총회 투표가 열렸습니다");
    }
}
