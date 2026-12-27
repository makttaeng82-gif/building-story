package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.CompanyExternalEvent;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.CompanyExternalEventRepository;
import com.game.buildingstory.repo.CompanyValuationSnapshotRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Random;

/** 경쟁사의 추정 시가총액을 정산 때 한 번 갱신하고, 우리 회사의 값과 순위를 견준다. */
@Service
public class CompanyRivalInfoService {
    private static final double MOOD = 0.06;

    private final CompanyListingBenefitService listingBenefitService;
    private final StockPriceHistoryRepository priceRepository;
    private final CompanyValuationSnapshotRepository valuationRepository;
    private final CompanyExternalEventRepository eventRepository;
    private final Random random = new Random();

    public CompanyRivalInfoService(CompanyListingBenefitService listingBenefitService, StockPriceHistoryRepository priceRepository,
                                   CompanyValuationSnapshotRepository valuationRepository, CompanyExternalEventRepository eventRepository) {
        this.listingBenefitService = listingBenefitService;
        this.priceRepository = priceRepository;
        this.valuationRepository = valuationRepository;
        this.eventRepository = eventRepository;
    }

    /** 상장했으면 시가총액, 아니면 최근 기업가치. 첫 분기 전이면 0이다. */
    public record OurValue(boolean listed, long amount) {}

    @Transactional(readOnly = true)
    public OurValue ourValue(PlayerCompany company) {
        if (listingBenefitService.isListed(company)) {
            long price = priceRepository.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(
                    company.getPlayer(), CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY).map(StockPriceHistory::getClosePrice).orElse(0L);
            if (price > 0) {
                return new OurValue(true, price * company.getIssuedShares());
            }
        }
        return new OurValue(false, CompanyReadCache.forCompany(company.getId(), "latestValuation",
                        () -> valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company))
                .map(snapshot -> snapshot.getEnterpriseValue()).orElse(0L));
    }

    /** 저장된 값. 이 기능이 생기기 전의 저장이면 투자 심리 없이 셈한다. */
    public static long value(PlayerCompany company, List<CompanyCompetitor> rivals, CompanyCompetitor rival) {
        return rival.getMarketValue() != null ? rival.getMarketValue()
                : CompanyRivalValuation.marketValue(company, rival,
                CompanyRivalValuation.quality(rival, CompanyRivalValuation.marketBenchmark(company, rivals)).score(), 0);
    }

    /** 이번 달 값과 그 이유를 적는다. quarters는 이번 달에 갈린 분기 성패다. */
    void settle(PlayerCompany company, List<CompanyCompetitor> rivals, Map<String, CompanyRivalPolicy.Quarter> quarters, int month) {
        double benchmark = CompanyRivalValuation.marketBenchmark(company, rivals);
        List<CompanyExternalEvent> events = eventRepository.findByCompanyOrderByStartMarketMonthDescIdDesc(company).stream()
                .filter(event -> event.isActiveAt(month)).toList();
        var history = company.getRivalRecord().shareHistory();
        for (int i = 0; i < rivals.size(); i++) {
            CompanyCompetitor rival = rivals.get(i);
            double event = CompanyExternalEventService.competitorScoreModifier(events, rival.getCompetitorKey());
            // 이번 정산에서 시작한 공세는 다음 달부터 작용한다. 화면의 움직임 표시와 같은 기준이다.
            double boost = rival.boostAt(month + 1);
            double momentum = (boost + event) / 100.0 + (random.nextDouble() * 2 - 1) * MOOD;
            long value = CompanyRivalValuation.marketValue(company, rival, CompanyRivalValuation.quality(rival, benchmark).score(), momentum);
            double shareBefore = history.isEmpty() ? rival.getMarketShare() : history.getLast().get(i + 1);
            rival.changeMarketValue(value, reason(rival, value, quarters.get(rival.getCompetitorKey()), boost, event,
                    rival.getMarketShare() - shareBefore));
        }
    }

    /** 오르내린 방향과 맞는 이유만 고른다. */
    private static String reason(CompanyCompetitor rival, long value, CompanyRivalPolicy.Quarter quarter, double boost, double event, double share) {
        Long before = rival.getMarketValue();
        if (before == null || before == value) return "";
        if (value > before) {
            if (quarter == CompanyRivalPolicy.Quarter.BREAKTHROUGH) return "새 제품이 큰 인기";
            if (event > 0) return "좋은 소식에 기대가 커짐";
            if (boost > 0) return "공세가 먹히는 중";
            return share >= 0.1 ? "이용자가 늘어남" : "투자자의 기대가 커짐";
        }
        if (quarter == CompanyRivalPolicy.Quarter.SETBACK) return "새 제품에 차질이 생김";
        if (event < 0) return "나쁜 소식에 투자자가 떠남";
        if (boost < 0) return "약점을 드러내 투자자가 떠남";
        return share <= -0.1 ? "이용자가 빠져나감" : "투자자의 기대가 식음";
    }
}
