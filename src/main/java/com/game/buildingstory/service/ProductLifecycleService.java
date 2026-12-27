package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerProductState;
import com.game.buildingstory.repo.PlayerProductStateRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * NPC 기업 제품의 수명주기와 후속 제품 출시를 관리한다.
 *
 * <p>성장 4년 → 성숙 4년 → 단종 수순 2년 → 단종. 단종 시 후속 제품을 출시해 순환을 만든다.
 * 내 기업은 기업 콘텐츠가 관리하므로 여기서 제외한다.</p>
 */
@Service
@Transactional
public class ProductLifecycleService {
    private static final String GROWTH = "GROWTH";
    private static final String MATURE = "MATURE";
    private static final String DECLINE = "DECLINE";
    private static final int DAYS_PER_YEAR = 365;

    public enum Outcome {
        HIT("대박", 120, 6),
        SUCCESS("성공", 105, 4),
        NORMAL("보통", 90, 3),
        WEAK("부진", 75, 2),
        FAIL("실패", 50, 1);

        private final String label;
        private final int shareMultiplierPercent;
        private final int growthYears;

        Outcome(String label, int shareMultiplierPercent, int growthYears) {
            this.label = label;
            this.shareMultiplierPercent = shareMultiplierPercent;
            this.growthYears = growthYears;
        }

        public String label() {
            return label;
        }
    }

    public record ProductView(String name, String category, int sharePercent, String stageLabel, String outcomeLabel) {
    }

    private final PlayerProductStateRepository repository;
    private final CompanyProductCatalog catalog;
    private final CompanyActivityService activityService;
    private final PlayerRepository playerRepository;
    private final Random random = new Random();

    public ProductLifecycleService(
            PlayerProductStateRepository repository,
            CompanyProductCatalog catalog,
            CompanyActivityService activityService,
            PlayerRepository playerRepository
    ) {
        this.repository = repository;
        this.catalog = catalog;
        this.activityService = activityService;
        this.playerRepository = playerRepository;
    }

    public void ensureInitialized(Player player, String stockKey) {
        if ("player-company".equals(stockKey) || repository.existsByPlayerAndStockKey(player, stockKey)) {
            return;
        }
        List<CompanyProductCatalog.Product> products = catalog.products(stockKey);
        if (products.isEmpty()) {
            return;
        }
        // 같은 종목을 처음 여는 요청이 겹치면 두 번째는 기다렸다가 저장된 제품을 쓴다.
        playerRepository.findByIdForUpdate(player.getId());
        if (repository.existsByPlayerAndStockKey(player, stockKey)) {
            return;
        }
        int today = player.getElapsedDays();
        int base = Math.floorMod(stockKey.hashCode(), 3);
        String[] pattern = {GROWTH, MATURE, DECLINE};
        for (int index = 0; index < products.size(); index++) {
            CompanyProductCatalog.Product product = products.get(index);
            String stage = pattern[(base + index) % pattern.length];
            int ageDays = switch (stage) {
                case GROWTH -> 2 * DAYS_PER_YEAR;
                case MATURE -> 5 * DAYS_PER_YEAR;
                default -> 9 * DAYS_PER_YEAR;
            };
            int offset = Math.floorMod(stockKey.hashCode() / 7 + index * 97, 180);
            int launchedDay = today - ageDays - offset;
            int nextStageDay = switch (stage) {
                case GROWTH -> launchedDay + 4 * DAYS_PER_YEAR;
                case MATURE -> launchedDay + 8 * DAYS_PER_YEAR;
                default -> launchedDay + 10 * DAYS_PER_YEAR;
            };
            repository.save(new PlayerProductState(
                    player, stockKey, stockKey + "-" + index, product.name(), product.category(),
                    product.revenueShareBasisPoints(), stage,
                    stage.equals(GROWTH) ? "SUCCESS" : stage.equals(MATURE) ? "NORMAL" : "WEAK",
                    launchedDay, nextStageDay));
        }
    }

    public void afterPriceUpdate(Player player) {
        int today = player.getElapsedDays();
        for (PlayerProductState state :
                repository.findByPlayerAndActiveTrueAndNextStageDayLessThanEqual(player, today)) {
            if (GROWTH.equals(state.getStage())) {
                state.advance(MATURE, today + 4 * DAYS_PER_YEAR);
                activityService.record(player, state.getStockKey(), "제품",
                        state.getName() + " 성숙기 진입", "성장세가 둔화되고 있다.", today);
            } else if (MATURE.equals(state.getStage())) {
                state.advance(DECLINE, today + 2 * DAYS_PER_YEAR);
                activityService.record(player, state.getStockKey(), "제품",
                        state.getName() + " 단종 수순", "후속 제품 준비에 들어갔다.", today);
            } else if (DECLINE.equals(state.getStage())) {
                state.retire();
                activityService.record(player, state.getStockKey(), "제품",
                        state.getName() + " 단종", "판매를 종료했다.", today);
                launchSuccessor(player, state);
            }
        }
    }

    public int growthAdjustmentBasisPoints(Player player, String stockKey) {
        ensureInitialized(player, stockKey);
        return growthAdjustment(repository.findByPlayerAndStockKeyAndActiveTrueOrderById(player, stockKey));
    }

    /** 회사별 제품 성장세. 아직 제품 기록이 없는 회사는 빠진다. */
    @Transactional(readOnly = true)
    public Map<String, Integer> growthAdjustments(Player player) {
        Map<String, Integer> adjustments = new HashMap<>();
        activeByStock(player).forEach((key, active) -> adjustments.put(key, growthAdjustment(active)));
        return adjustments;
    }

    /** 회사별로 매출이 가장 큰 제품의 비중(%). 기업 정보에 나오는 값과 같다. */
    @Transactional(readOnly = true)
    public Map<String, Double> mainProductSharePercents(Player player) {
        Map<String, Double> shares = new HashMap<>();
        activeByStock(player).forEach((key, active) -> shares.put(key,
                (double) Math.round(active.stream().mapToInt(PlayerProductState::getShareBasisPoints).max().orElse(0) / 100f)));
        return shares;
    }

    private Map<String, List<PlayerProductState>> activeByStock(Player player) {
        return repository.findByPlayerAndActiveTrue(player).stream().collect(Collectors.groupingBy(PlayerProductState::getStockKey));
    }

    private static int growthAdjustment(List<PlayerProductState> active) {
        int totalShare = active.stream().mapToInt(PlayerProductState::getShareBasisPoints).sum();
        if (totalShare <= 0) {
            return 0;
        }
        int weighted = 0;
        for (PlayerProductState state : active) {
            int stageBasisPoints = switch (state.getStage()) {
                case GROWTH -> 300;
                case MATURE -> 0;
                default -> -300;
            };
            weighted += state.getShareBasisPoints() * stageBasisPoints;
        }
        return Math.clamp(weighted / totalShare, -300, 300);
    }

    public List<ProductView> products(Player player, String stockKey) {
        ensureInitialized(player, stockKey);
        return repository.findByPlayerAndStockKeyAndActiveTrueOrderById(player, stockKey).stream()
                .map(state -> new ProductView(
                        state.getName(), state.getCategory(),
                        Math.round(state.getShareBasisPoints() / 100f),
                        stageLabel(state.getStage()),
                        Outcome.valueOf(state.getOutcome()).label()))
                .toList();
    }

    private void launchSuccessor(Player player, PlayerProductState retired) {
        Outcome outcome = rollOutcome();
        int today = player.getElapsedDays();
        String baseName = retired.getName().replaceAll("\\s+\\d+세대$", "");
        int generation = repository.findByPlayerAndStockKeyOrderById(player, retired.getStockKey()).size();
        String name = baseName + " " + generation + "세대";
        String key = retired.getStockKey() + "-gen-" + generation;
        int shareBasisPoints = Math.clamp(
                retired.getShareBasisPoints() * outcome.shareMultiplierPercent / 100, 1_000, 6_000);
        String stage = switch (outcome) {
            case HIT, SUCCESS -> GROWTH;
            case NORMAL, WEAK -> MATURE;
            case FAIL -> DECLINE;
        };
        int nextStageDay = switch (stage) {
            case GROWTH -> today + outcome.growthYears * DAYS_PER_YEAR;
            case MATURE -> today + 4 * DAYS_PER_YEAR;
            default -> today + DAYS_PER_YEAR;
        };
        repository.save(new PlayerProductState(
                player, retired.getStockKey(), key, name, retired.getCategory(),
                shareBasisPoints, stage, outcome.name(), today, nextStageDay));
        normalizeShares(player, retired.getStockKey());
        activityService.record(player, retired.getStockKey(), "제품",
                name + " 출시", outcome.label() + " 평가를 받고 있다.", today);
    }

    private void normalizeShares(Player player, String stockKey) {
        List<PlayerProductState> active = repository.findByPlayerAndStockKeyAndActiveTrueOrderById(player, stockKey);
        int total = active.stream().mapToInt(PlayerProductState::getShareBasisPoints).sum();
        if (total <= 0) {
            return;
        }
        int allocated = 0;
        for (int index = 0; index < active.size(); index++) {
            PlayerProductState state = active.get(index);
            int share = index == active.size() - 1
                    ? 10_000 - allocated
                    : (int) Math.round(state.getShareBasisPoints() * 10_000.0 / total);
            state.updateShareBasisPoints(share);
            allocated += share;
        }
    }

    private Outcome rollOutcome() {
        int roll = random.nextInt(100);
        if (roll < 10) return Outcome.HIT;
        if (roll < 40) return Outcome.SUCCESS;
        if (roll < 80) return Outcome.NORMAL;
        if (roll < 95) return Outcome.WEAK;
        return Outcome.FAIL;
    }

    private String stageLabel(String stage) {
        return switch (stage) {
            case GROWTH -> "성장";
            case MATURE -> "성숙";
            default -> "단종 수순";
        };
    }
}
