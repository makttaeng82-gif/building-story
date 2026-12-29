package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerTitle;
import com.game.buildingstory.repo.AuctionEventRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.PlayerTitleRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 칭호 도감·선택·타임라인을 담당한다.
 *
 * <p>평판 칭호는 기존 ReputationCatalog를 그대로 쓰고, 업적 칭호는 플레이 통계에서 계산한다.
 * 기존 세이브에는 칭호 기록이 없으므로, 처음 동기화할 때 achievedDay를 null로 저장해
 * '기존 기록'으로 표시하고 승급 연출은 띄우지 않는다.</p>
 */
@Service
public class TitleService {
    private final PlayerTitleRepository titleRepository;
    private final ReputationCatalog reputationCatalog;
    private final BuildingCatalog buildingCatalog;
    private final AuctionEventRepository auctionEventRepository;
    private final StockTradeHistoryRepository tradeHistoryRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final PlayerRepository playerRepository;

    public TitleService(
            PlayerTitleRepository titleRepository,
            ReputationCatalog reputationCatalog,
            BuildingCatalog buildingCatalog,
            AuctionEventRepository auctionEventRepository,
            StockTradeHistoryRepository tradeHistoryRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            PlayerRepository playerRepository
    ) {
        this.titleRepository = titleRepository;
        this.reputationCatalog = reputationCatalog;
        this.buildingCatalog = buildingCatalog;
        this.auctionEventRepository = auctionEventRepository;
        this.tradeHistoryRepository = tradeHistoryRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.playerRepository = playerRepository;
    }

    public record TitleOption(String title, String kind, String description, String progressText, boolean earned) {
    }

    public record TitleAcquired(String title, String kind, String dateText) {
    }

    public record TitleView(
            String currentTitle,
            String selectedTitle,
            List<TitleOption> reputationTitles,
            List<TitleOption> achievementTitles,
            List<TitleAcquired> timeline,
            String promotionText,
            String nextTitle,
            String nextProgressText
    ) {
    }

    private record AchievementTitle(String title, String description, long target, long value) {
        boolean earned() {
            return value >= target;
        }

        String progressText() {
            return Math.min(value, target) + " / " + target;
        }
    }

    /** 평범한 하루 틱처럼 전체 칭호 동기화가 불필요할 때 현재 칭호만 가볍게 읽는다. */
    public String currentTitleQuick(Player player) {
        String selected = player.getSelectedTitle();
        if (selected != null && titleRepository.existsByPlayerAndTitle(player, selected)) {
            return selected;
        }
        return player.getTitle();
    }

    @Transactional
    public TitleView sync(Player player) {
        return sync(
                player,
                ownedBuildingRepository.countByPlayer(player),
                ownedBuildingRepository.countDistinctCityByPlayer(player),
                ownedSecretaryRepository.countByPlayer(player)
        );
    }

    /** 이미 조회해 둔 보유 건물·비서 수를 재사용해 중복 count 쿼리를 줄인다. */
    @Transactional
    public TitleView sync(Player player, long buildingCount, long distinctCityCount, long secretaryCount) {
        boolean resigned = !player.isEmployed();
        List<ReputationTier> earnedTiers = reputationCatalog.all().stream()
                .filter(tier -> player.getReputation() >= tier.requiredReputation())
                .filter(tier -> !tier.requiresResignation() || resigned)
                .toList();
        List<AchievementTitle> achievements = achievementTitles(player, buildingCount, distinctCityCount, secretaryCount);
        List<PlayerTitle> existing = titleRepository.findByPlayerOrderByAchievedDayDescIdDesc(player);
        java.util.Set<String> existingTitles = existing.stream()
                .map(PlayerTitle::getTitle)
                .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));
        boolean legacy = existing.isEmpty() && player.getElapsedDays() > 1;
        List<String> newlyEarned = new ArrayList<>();
        int beforeSize = existingTitles.size();
        for (ReputationTier tier : earnedTiers) {
            record(player, tier.title(), PlayerTitle.KIND_REPUTATION, legacy, existingTitles, newlyEarned);
        }
        for (AchievementTitle achievement : achievements) {
            if (achievement.earned()) {
                record(player, achievement.title(), PlayerTitle.KIND_ACHIEVEMENT, legacy, existingTitles, newlyEarned);
            }
        }
        boolean inserted = existingTitles.size() > beforeSize;

        List<TitleOption> reputationOptions = reputationCatalog.all().stream()
                .map(tier -> new TitleOption(
                        tier.title(),
                        PlayerTitle.KIND_REPUTATION,
                        "평판 " + tier.requiredReputation() + (tier.requiresResignation() && !resigned ? " · 퇴사 필요" : ""),
                        null,
                        earnedTiers.contains(tier)))
                .toList();
        List<TitleOption> achievementOptions = achievements.stream()
                .map(achievement -> new TitleOption(
                        achievement.title(),
                        PlayerTitle.KIND_ACHIEVEMENT,
                        achievement.description(),
                        achievement.earned() ? "달성" : achievement.progressText(),
                        achievement.earned()))
                .toList();
        List<PlayerTitle> latestTitles = inserted
                ? titleRepository.findByPlayerOrderByAchievedDayDescIdDesc(player)
                : existing;
        List<TitleAcquired> timeline = latestTitles.stream()
                .map(title -> new TitleAcquired(
                        title.getTitle(),
                        title.getKind(),
                        title.getAchievedDay() == null ? "기존 기록" : GameCalendar.dateText(title.getAchievedDay())))
                .toList();

        String selected = player.getSelectedTitle();
        boolean selectedOwned = selected != null && existingTitles.contains(selected);
        String current = selectedOwned ? selected : player.getTitle();
        ReputationTier next = reputationCatalog.all().stream()
                .filter(tier -> !earnedTiers.contains(tier))
                .findFirst()
                .orElse(null);
        String nextTitle = next == null ? "다음 칭호 없음" : next.title();
        String nextProgress = next == null
                ? "모든 평판 칭호를 달성했습니다"
                : player.getReputation() + " / " + next.requiredReputation() + " 평판"
                        + (next.requiresResignation() && !resigned ? " · 퇴사 필요" : "");

        // 첫 동기화(신규·기존 세이브)에는 배너를 띄우지 않는다. 이후 새 칭호만 알린다.
        String promotion = legacy || existing.isEmpty() || newlyEarned.isEmpty()
                ? "" : "새 칭호 · " + String.join(" · ", newlyEarned);
        return new TitleView(current, selectedOwned ? selected : null, reputationOptions, achievementOptions,
                timeline, promotion, nextTitle, nextProgress);
    }

    private void record(Player player, String title, String kind, boolean legacy,
                       java.util.Set<String> existingTitles, List<String> newlyEarned) {
        if (!existingTitles.add(title)) {
            return;
        }
        titleRepository.save(new PlayerTitle(player, title, kind, legacy ? null : player.getElapsedDays()));
        if (!legacy) {
            newlyEarned.add(title);
        }
    }

    @Transactional
    public String select(long playerId, String title) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        if (title == null || title.isBlank()) {
            player.selectTitle(null);
            return "기본 칭호로 변경했습니다";
        }
        if (!titleRepository.existsByPlayerAndTitle(player, title)) {
            return "아직 획득하지 않은 칭호입니다";
        }
        player.selectTitle(title);
        return "칭호 변경 · " + title;
    }

    private List<AchievementTitle> achievementTitles(Player player, long buildings, long cities, long secretaries) {
        long auctionWins = auctionEventRepository.countByPlayerAndSuccessfulTrue(player);
        long auctionEntries = auctionEventRepository.countByPlayer(player);
        var tradeSummary = tradeHistoryRepository.titleTradeSummary(player);
        long trades = tradeSummary == null ? 0L : tradeSummary.getNonDividendCount();
        long realized = tradeSummary == null || tradeSummary.getRealizedProfit() == null ? 0L : tradeSummary.getRealizedProfit();
        long dividend = tradeSummary == null || tradeSummary.getDividendIncome() == null ? 0L : tradeSummary.getDividendIncome();
        long donations = player.getCumulativeDonation();
        boolean resigned = !player.isEmployed();
        return List.of(
                new AchievementTitle("첫 망치", "경매에서 처음 낙찰", 1, auctionWins),
                new AchievementTitle("경매장 단골", "경매 낙찰 5회", 5, auctionWins),
                new AchievementTitle("고요한 승자", "경매 낙찰 10회", 10, auctionWins),
                new AchievementTitle("경매 입문", "경매 참가 3회", 3, auctionEntries),
                new AchievementTitle("주린이 탈출", "주식 1회 매매", 1, trades),
                new AchievementTitle("차트의 친구", "주식 매매 10회", 10, trades),
                new AchievementTitle("매매의 고수", "주식 매매 50회", 50, trades),
                new AchievementTitle("익절의 미학", "주식 실현손익 1억원", 100_000_000L, realized),
                new AchievementTitle("배당 수확자", "누적 배당 1,000만원", 10_000_000L, dividend),
                new AchievementTitle("다섯 개의 현관", "보유 건물 5채", 5, buildings),
                new AchievementTitle("빌딩 컬렉터", "보유 건물 15채", 15, buildings),
                new AchievementTitle("사람 부자", "비서 3명", 3, secretaries),
                new AchievementTitle("전국구", "4개 도시에 건물 보유", 4, cities),
                new AchievementTitle("작은 손길", "기부 1회", 1, donations),
                new AchievementTitle("조용한 후원자", "누적 기부 500만원", 5_000_000L, donations),
                new AchievementTitle("자유인", "회사를 그만두기", 1, resigned ? 1 : 0)
        );
    }
}
