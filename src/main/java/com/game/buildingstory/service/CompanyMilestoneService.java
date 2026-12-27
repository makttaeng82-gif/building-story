package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyMilestone;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.CompanyMilestoneRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 상장·락업 마일스톤을 기록한다.
 *
 * <p>기존 세이브는 기업 활동 로그를 처음 열 때 상장 기록을 백필한다. 가격·재무 효과는 없다.</p>
 */
@Service
@Transactional
public class CompanyMilestoneService {
    private static final int LOCKUP_DAYS = 180;

    private final CompanyMilestoneRepository milestoneRepository;
    private final StockPriceHistoryRepository priceHistoryRepository;
    private final CompanyActivityService activityService;
    private final PlayerRepository playerRepository;

    public CompanyMilestoneService(
            CompanyMilestoneRepository milestoneRepository,
            StockPriceHistoryRepository priceHistoryRepository,
            CompanyActivityService activityService,
            PlayerRepository playerRepository
    ) {
        this.milestoneRepository = milestoneRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.activityService = activityService;
        this.playerRepository = playerRepository;
    }

    /** 기존 세이브의 상장 기록을 가격 이력 첫 캔들로 조용히 복원한다. */
    public void ensureHistory(Player player, String stockKey) {
        if ("player-company".equals(stockKey) || hasListing(player, stockKey)) {
            return;
        }
        // 같은 종목을 처음 여는 요청이 겹치면 두 번째는 기다렸다가 저장된 기록을 확인한다.
        playerRepository.findByIdForUpdate(player.getId());
        if (hasListing(player, stockKey)) {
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
        if (firstDay >= 0 && firstDay + LOCKUP_DAYS > player.getElapsedDays()) {
            milestoneRepository.save(new CompanyMilestone(
                    player, stockKey, CompanyMilestone.KIND_LOCKUP, listingDay + LOCKUP_DAYS, false));
        }
    }

    private boolean hasListing(Player player, String stockKey) {
        return milestoneRepository.existsByPlayerAndStockKeyAndKind(player, stockKey, CompanyMilestone.KIND_LISTING);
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
            }
            milestone.markProcessed();
        }
    }
}
