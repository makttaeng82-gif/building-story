package com.game.buildingstory.service.time;

import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.service.CompanyDilemmaService;
import com.game.buildingstory.service.CompanyNewsService;
import org.springframework.stereotype.Component;

/**
 * 비침습 월중(10일·20일) 기업 리듬 프로세서.
 * - 10일·20일이 아닌 날에는 DB 조회 없이 즉시 종료해 평소 틱 성능에 영향이 없다.
 * - 10일: 기업 현장 랜덤 뉴스·미니 이벤트 1건을 조용히 발행(강제 팝업 없음).
 * - 20일: 3개월 주기의 CEO 경영 딜레마 발생 조건을 확인해 상단 배너에만 조용히 등록(강제 팝업 없음).
 */
@Component
public class DailyCompanyMidMonthPulseProcessor implements DailyGameProcessor {
    private static final int ORDER = 360;

    private final PlayerCompanyRepository companyRepository;
    private final CompanyNewsService companyNewsService;
    private final CompanyDilemmaService companyDilemmaService;

    public DailyCompanyMidMonthPulseProcessor(
            PlayerCompanyRepository companyRepository,
            CompanyNewsService companyNewsService,
            CompanyDilemmaService companyDilemmaService
    ) {
        this.companyRepository = companyRepository;
        this.companyNewsService = companyNewsService;
        this.companyDilemmaService = companyDilemmaService;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public DailyProcessResult process(DailyProcessContext context) {
        int day = context.player().getDay();
        if (day != 10 && day != 20) {
            return DailyProcessResult.continueWithoutNotice();
        }
        PlayerCompany company = companyRepository.findByPlayer(context.player()).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational() || company.isOperationsSuspended()) {
            return DailyProcessResult.continueWithoutNotice();
        }
        if (day == 10) {
            companyNewsService.recordRandomFieldEvent(company);
        } else {
            companyDilemmaService.processSuccessfulMonth(company);
        }
        return DailyProcessResult.continueWithoutNotice();
    }
}
