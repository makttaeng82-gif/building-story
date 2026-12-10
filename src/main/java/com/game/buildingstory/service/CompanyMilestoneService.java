package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyMilestone;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.CompanyMilestoneRepository;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 상장·락업·첫 실적 마일스톤을 기록한다.
 *
 * <p>기존 세이브는 기업 활동 로그를 처음 열 때 상장 기록을 백필한다. 가격·재무 효과는 없다.</p>
 */
@Service
@Transactional
public class CompanyMilestoneService {
    private static final int LOCKUP_DAYS = 180;

    private final CompanyMilestoneRepository milestoneRepository;
    private final StockPriceHistoryRepository priceHistoryRepository;
    private final ListedCompanyQuarterlyReportRepository reportRepository;
    private final CompanyActivityService activityService;

    public CompanyMilestoneService(
            CompanyMilestoneRepository milestoneRepository,
            StockPriceHistoryRepository priceHistoryRepository,
            ListedCompanyQuarterlyReportRepository reportRepository,
            CompanyActivityService activityService
    ) {
        this.milestoneRepository = milestoneRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.reportRepository = reportRepository;
        this.activityService = activityService;
    }

    /** 기존 세이브의 상장 기록을 가격 이력 첫 캔들로 조용히 복원한다. */
    public void ensureHistory(Player player, String stockKey) {
        if ("player-company".equals(stockKey)) {
            return;
        }
        if (milestoneRepository.existsByPlayerAndStockKeyAndKind(
                player, stockKey, CompanyMilestone.KIND_LISTING)) {
            return;
        }
        var first = priceHistoryRepository.findFirstByPlayerAndStockKeyOrderByElapsedDaysAscIdAsc(player, stockKey);
        if (first.isEmpty()) {
            return;
        }
        // 기존 세이브의 가격 이력에는 게임 시작 전 기준 캔들이 음수 일차로 들어 있을 수 있다.
        int firstDay = first.get().getElapsedDays();
        int listingDay = Math.max(0, firstDay);
        milestoneRepository.save(new CompanyMilestone(
                player, stockKey, CompanyMilestone.KIND_LISTING, listingDay, true));
        activityService.record(player, stockKey, "상장", firstDay < 0 ? "기존 상장" : "신규 상장",
                "첫 거래를 시작했다.", listingDay);
        if (firstDay >= 0) {
            milestoneRepository.save(new CompanyMilestone(
                    player, stockKey, CompanyMilestone.KIND_FIRST_EARNINGS, listingDay + 90, false));
        }
        if (firstDay >= 0 && firstDay + LOCKUP_DAYS > player.getElapsedDays()) {
            milestoneRepository.save(new CompanyMilestone(
                    player, stockKey, CompanyMilestone.KIND_LOCKUP, listingDay + LOCKUP_DAYS, false));
        }
    }

    /** 상장 90일 이내인지. 종목 헤더의 NEW 배지에 쓴다. */
    @Transactional(readOnly = true)
    public boolean isNewListing(Player player, String stockKey) {
        return milestoneRepository.findByPlayerAndStockKeyAndKind(player, stockKey, CompanyMilestone.KIND_LISTING)
                .map(milestone -> milestone.getDueDay() > 0
                        && milestone.getDueDay() >= player.getElapsedDays() - 90)
                .orElse(false);
    }

    public void afterPriceUpdate(Player player) {
        int today = player.getElapsedDays();
        for (CompanyMilestone milestone :
                milestoneRepository.findByPlayerAndProcessedFalseAndDueDayLessThanEqual(player, today)) {
            if (CompanyMilestone.KIND_LOCKUP.equals(milestone.getKind())) {
                activityService.record(player, milestone.getStockKey(), "락업",
                        "보호예수 6개월 해제", "유통물량이 늘어난다.", today);
            } else if (CompanyMilestone.KIND_FIRST_EARNINGS.equals(milestone.getKind())) {
                activityService.record(player, milestone.getStockKey(), "실적",
                        "첫 분기 실적 발표", "첫 분기 보고서를 공시했다.", today);
            }
            milestone.markProcessed();
        }
    }

    public void recordFirstEarnings(Player player, ListedCompany company) {
        if (milestoneRepository.existsByPlayerAndStockKeyAndKind(
                player, company.getStockKey(), CompanyMilestone.KIND_FIRST_EARNINGS)) {
            return;
        }
        long liveReports = reportRepository.countByListedCompanyAndBaselineHistoryFalseAndPublishedElapsedDayBetween(
                company, 0, Integer.MAX_VALUE);
        if (liveReports != 1) {
            return;
        }
        milestoneRepository.save(new CompanyMilestone(
                player, company.getStockKey(), CompanyMilestone.KIND_FIRST_EARNINGS,
                player.getElapsedDays(), true));
        activityService.record(player, company.getStockKey(), "실적",
                "첫 분기 실적 발표", "첫 분기 보고서를 공시했다.", player.getElapsedDays());
    }
}
