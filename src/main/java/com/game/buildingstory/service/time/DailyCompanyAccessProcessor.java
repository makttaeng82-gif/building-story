package com.game.buildingstory.service.time;

import com.game.buildingstory.service.CompanyAccessService;
import com.game.buildingstory.service.CompanyFoundationStoryService;
import com.game.buildingstory.service.EventFlowService;
import org.springframework.stereotype.Component;

/** 기업 설립 제안일 및 제2막 D-90 루머를 확인하되 도시 밖에서는 이벤트 화면 전환을 미룬다. */
@Component
public class DailyCompanyAccessProcessor implements DailyGameProcessor {
    private static final int ORDER = 350;

    private final CompanyAccessService companyAccessService;
    private final CompanyFoundationStoryService companyFoundationStoryService;
    private final EventFlowService eventFlowService;

    public DailyCompanyAccessProcessor(
            CompanyAccessService companyAccessService,
            CompanyFoundationStoryService companyFoundationStoryService,
            EventFlowService eventFlowService
    ) {
        this.companyAccessService = companyAccessService;
        this.companyFoundationStoryService = companyFoundationStoryService;
        this.eventFlowService = eventFlowService;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public DailyProcessResult process(DailyProcessContext context) {
        companyAccessService.ensureUnlockSchedule(context.player());
        if (context.deferCityEvents()) {
            return DailyProcessResult.continueWithoutNotice();
        }
        boolean activated = companyAccessService.activateProposalIfDue(context.player())
                || companyFoundationStoryService.activateD90RumorIfDue(context.player());
        if (!activated) {
            return DailyProcessResult.continueWithoutNotice();
        }
        long eventId = eventFlowService.activeEvent(context.player()).orElseThrow().getId();
        return DailyProcessResult.stop("EVENT:" + eventId);
    }
}
