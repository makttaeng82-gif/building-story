package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** AI 유료시장 성장, 경쟁사 점유율과 플레이어 구독 매출을 월 단위로 계산한다. */
@Service
public class CompanyMarketService {
    private static final long MAXIMUM_MARKET_USERS = 800_000_000L;
    private static final long NORMAL_PRICE = 20_000L;
    private static final long PRO_PRICE = 200_000L;
    private static final long MAX_PRICE = 1_000_000L;

    private final CompanyCompetitorRepository competitorRepository;
    private final CompanyInfrastructureService infrastructureService;
    private final CompanyExternalEventService externalEventService;
    private final CompanyHeadquartersService headquartersService;

    public CompanyMarketService(CompanyCompetitorRepository competitorRepository,
                                CompanyInfrastructureService infrastructureService,
                                CompanyExternalEventService externalEventService,
                                CompanyHeadquartersService headquartersService) {
        this.competitorRepository = competitorRepository;
        this.infrastructureService = infrastructureService;
        this.externalEventService = externalEventService;
        this.headquartersService = headquartersService;
    }

    @Transactional
    public void initializeMarket(PlayerCompany company) {
        if (competitorRepository.existsByCompany(company)) {
            return;
        }
        // 첫 달 할인으로 자사 점유율이 12%보다 높으면 경쟁사 몫(합계 88%)을 그만큼 줄인다.
        double rivalScale = (100.0 - company.getMarketShare()) / 88.0;
        competitorRepository.saveAll(List.of(
                new CompanyCompetitor(company, "frontier", "프론티어AI", "기술선도",
                        230, 32, 58, 42, 18, 35, 26 * rivalScale),
                new CompanyCompetitor(company, "popular", "모두AI", "대중화",
                        185, 42, 62, 40, 35, 60, 36 * rivalScale),
                new CompanyCompetitor(company, "trust", "트러스트랩", "신뢰중심",
                        195, 34, 78, 72, 27, 38, 26 * rivalScale)
        ));
    }

    @Transactional
    public MarketSnapshot processMonth(PlayerCompany company) {
        initializeMarket(company);
        List<CompanyCompetitor> competitors = competitorRepository.findByCompanyOrderById(company);
        double marketBenchmark = marketBenchmark(company, competitors);
        double playerScore = playerCompetitiveness(company, marketBenchmark);
        int processingMarketMonth = company.getMarketMonthsProcessed() + 1;
        List<Double> competitorScores = competitors.stream()
                .map(item -> competitorCompetitiveness(item, marketBenchmark, processingMarketMonth))
                .toList();
        double totalWeight = cube(playerScore) + competitorScores.stream().mapToDouble(this::cube).sum();
        double playerTargetShare = cube(playerScore) * 100.0 / totalWeight;
        double playerMovementSpeed = Math.max(0.05, Math.min(
                0.15, 0.05 + company.getMarketingEffect() * 0.001));
        boolean aggressiveShareMove = "AGGRESSIVE_GROWTH".equals(company.getPricingStrategy())
                || "MASS_PLATFORM".equals(company.getStrategicPositioning());
        double maxShareGain = aggressiveShareMove ? 1.6 : 1.0;
        double newPlayerShare = moveShare(company.getMarketShare(), playerTargetShare, playerMovementSpeed, maxShareGain);

        List<Double> movedCompetitorShares = new ArrayList<>();
        for (int index = 0; index < competitors.size(); index++) {
            double target = cube(competitorScores.get(index)) * 100.0 / totalWeight;
            movedCompetitorShares.add(moveShare(competitors.get(index).getMarketShare(), target, 0.10, 1.0));
        }
        double movedTotal = newPlayerShare + movedCompetitorShares.stream().mapToDouble(Double::doubleValue).sum();
        newPlayerShare = newPlayerShare * 100.0 / movedTotal;
        for (int index = 0; index < competitors.size(); index++) {
            competitors.get(index).changeMarketShare(movedCompetitorShares.get(index) * 100.0 / movedTotal);
        }

        double marketingMarketBoost = 1.0 + Math.max(0.0, company.getMarketingEffect() - 40.0) * 0.004;
        double pricingGrowthBoost = "AGGRESSIVE_GROWTH".equals(company.getPricingStrategy()) ? 1.18 : 1.0;
        double positioningGrowthBoost = "MASS_PLATFORM".equals(company.getStrategicPositioning()) ? 1.06 : 1.0;
        double mandateGrowthBoost = ("SH_GROWTH_REINVEST".equals(company.getActiveAgmMandate())
                || "CEO_GLOBAL_BLITZ".equals(company.getActiveAgmMandate())) ? 1.04 : 1.0;
        double marketGrowthRate = marketGrowthRate(company.getTotalMarketUsers(), marketBenchmark)
                * externalEventService.marketGrowthMultiplier(company, processingMarketMonth)
                * headquartersService.globalBranchGrowthMultiplier(company)
                * marketingMarketBoost
                * pricingGrowthBoost
                * positioningGrowthBoost
                * mandateGrowthBoost;
        long totalMarketUsers = Math.min(MAXIMUM_MARKET_USERS,
                Math.round(company.getTotalMarketUsers() * (1.0 + marketGrowthRate)));
        long targetPaidUsers = Math.round(totalMarketUsers * newPlayerShare / 100.0);
        PlanMix mix = planMix(company, marketBenchmark, targetPaidUsers);
        var accepted = infrastructureService.applyCapacity(company, mix.normal(), mix.pro(), mix.max());
        double pricingRevenueMultiplier = pricingRevenueMultiplier(company);
        long revenue = Math.round(subscriptionRevenue(accepted.normal(), accepted.pro(), accepted.max()) * pricingRevenueMultiplier);
        company.updateMarketResult(totalMarketUsers, newPlayerShare,
                accepted.normal(), accepted.pro(), accepted.max(), revenue);

        if (company.getMarketMonthsProcessed() % 3 == 0) {
            competitors.forEach(CompanyCompetitor::advanceQuarter);
        }
        return snapshot(company);
    }

    @Transactional(readOnly = true)
    public MarketSnapshot snapshot(PlayerCompany company) {
        List<CompanyCompetitor> competitors = competitorRepository.findByCompanyOrderById(company);
        double marketBenchmark = marketBenchmark(company, competitors);
        List<CompetitorSnapshot> competitorViews = competitors.stream()
                .map(item -> new CompetitorSnapshot(item.getName(), item.getStrategy(), item.getBenchmark(),
                        item.getCompleteness(), item.getStability(), item.getSecurity(), item.getMarketShare()))
                .sorted(Comparator.comparingDouble(CompetitorSnapshot::marketShare).reversed())
                .toList();
        int rank = 1 + (int) competitors.stream().filter(item -> item.getBenchmark() > company.getPrototypeBenchmark()).count();
        return new MarketSnapshot(company.getTotalMarketUsers(), company.getMarketShare(), marketBenchmark, rank,
                company.getNormalSubscribers(), company.getProSubscribers(), company.getMaxSubscribers(),
                company.getPaidUsers(), company.getMonthlyRecurringRevenue(), competitorViews);
    }

    private PlanMix planMix(PlayerCompany company, double marketBenchmark, long targetPaidUsers) {
        double relativeTechnology = company.getPrototypeBenchmark() / Math.max(1.0, marketBenchmark);
        CompanyGrowthStage growthStage = company.getGrowthStage();
        double targetPro = 0.0;
        double targetMax = 0.0;
        double marketingUpsellBoost = Math.max(0.0, company.getMarketingEffect() - 40.0) / 60.0;
        double techUpsellBoost = clamp((relativeTechnology - 1.0) / 0.8, 0.0, 1.0);
        double foundationSynergy = "FOUNDATION_MODEL".equals(company.getStrategicPositioning()) ? 1.35 : 1.0;
        double hqProBonus = headquartersService.proTargetBonusRatio(company);
        if (growthStage.isProPlanAvailable() && company.getProductCompleteness() >= 40) {
            targetPro = 0.10 + marketingUpsellBoost * 0.05 + techUpsellBoost * 0.05 * foundationSynergy + hqProBonus;
        }
        if (growthStage.isMaxPlanAvailable()
                && company.getProductCompleteness() >= 70 && company.getProductStability() >= 75
                && company.getProductSecurity() >= 70 && relativeTechnology >= 1.0) {
            targetPro = 0.11 + marketingUpsellBoost * 0.05 + techUpsellBoost * 0.06 * foundationSynergy + hqProBonus;
            targetMax = 0.01 + marketingUpsellBoost * 0.006 + techUpsellBoost * 0.014 * foundationSynergy;
        }
        long currentTotal = Math.max(1, company.getPaidUsers());
        double currentPro = growthStage.isProPlanAvailable()
                ? company.getProSubscribers() / (double) currentTotal : 0.0;
        double currentMax = growthStage.isMaxPlanAvailable()
                ? company.getMaxSubscribers() / (double) currentTotal : 0.0;
        double movementSpeed = 0.20
                * externalEventService.planMixSpeedMultiplier(company, company.getMarketMonthsProcessed() + 1)
                * headquartersService.planMixSpeedMultiplier(company);
        double proRatio = currentPro + (targetPro - currentPro) * movementSpeed;
        double maxRatio = currentMax + (targetMax - currentMax) * movementSpeed;
        long max = Math.round(targetPaidUsers * maxRatio);
        long pro = Math.round(targetPaidUsers * proRatio);
        long normal = Math.max(0, targetPaidUsers - pro - max);
        return new PlanMix(normal, pro, max);
    }

    private double marketBenchmark(PlayerCompany company, List<CompanyCompetitor> competitors) {
        double weighted = company.getPrototypeBenchmark() * company.getMarketShare();
        for (CompanyCompetitor competitor : competitors) {
            weighted += competitor.getBenchmark() * competitor.getMarketShare();
        }
        return weighted / 100.0;
    }

    private double playerCompetitiveness(PlayerCompany company, double marketBenchmark) {
        double techScore = relativeTechnologyScore(company.getPrototypeBenchmark(), marketBenchmark);
        double completeness = company.getProductCompleteness();
        double stability = company.getProductStability();
        double security = company.getProductSecurity();
        double marketing = company.getMarketingEffect();
        double brand = company.getBrandScore();

        double base = switch (company.getStrategicPositioning()) {
            case "FOUNDATION_MODEL" -> techScore * 0.38 + completeness * 0.24 + stability * 0.13
                    + marketing * 0.15 + brand * 0.10;
            case "MASS_PLATFORM" -> techScore * 0.28 + completeness * 0.22 + stability * 0.12
                    + marketing * 0.25 + brand * 0.13;
            case "ENTERPRISE_TRUST" -> techScore * 0.29 + completeness * 0.21 + stability * 0.17
                    + security * 0.11 + marketing * 0.12 + brand * 0.10;
            default -> techScore * 0.32 + completeness * 0.23 + stability * 0.14
                    + marketing * 0.21 + brand * 0.10;
        };
        double pricingAppeal = switch (company.getPricingStrategy()) {
            case "AGGRESSIVE_GROWTH" -> 1.32;
            case "PREMIUM_MARGIN" -> 0.85;
            default -> 1.0;
        };
        double globalBranchBonus = headquartersService.globalBranchCompetitivenessMultiplier(company);
        double mandateCompBonus = "CEO_RD_SURGE".equals(company.getActiveAgmMandate()) ? 1.03 : 1.0;
        return clamp(base * pricingAppeal * globalBranchBonus * mandateCompBonus, 1.0, 120.0);
    }

    private double pricingRevenueMultiplier(PlayerCompany company) {
        return switch (company.getPricingStrategy()) {
            case "AGGRESSIVE_GROWTH" -> 0.92;
            case "PREMIUM_MARGIN" -> 1.14;
            default -> 1.0;
        };
    }

    private double competitorCompetitiveness(
            CompanyCompetitor company,
            double marketBenchmark,
            int processingMarketMonth
    ) {
        return relativeTechnologyScore(company.getBenchmark(), marketBenchmark) * 0.35
                + company.getCompleteness() * 0.25
                + company.getStability() * 0.15
                + company.getBrand() * 0.15
                + company.getMarketing() * 0.10
                + externalEventService.competitorScoreModifier(
                        company.getCompany(), company.getCompetitorKey(), processingMarketMonth);
    }

    private double relativeTechnologyScore(int benchmark, double marketBenchmark) {
        return clamp(50 + 125 * (benchmark / Math.max(1.0, marketBenchmark) - 1), 0, 100);
    }

    private double marketGrowthRate(long users, double marketBenchmark) {
        double baseRate = interpolate(users,
                new long[]{2_000_000L, 20_000_000L, 150_000_000L, 600_000_000L, 800_000_000L},
                new double[]{0.05, 0.08, 0.04, 0.01, 0.002});
        double expectedBenchmark = interpolate(users,
                new long[]{2_000_000L, 20_000_000L, 150_000_000L, 600_000_000L, 800_000_000L},
                new double[]{200, 500, 1_200, 2_200, 2_500});
        double technologyModifier = clamp(0.7 + 0.3 * marketBenchmark / expectedBenchmark, 0.85, 1.15);
        return baseRate * technologyModifier;
    }

    private double interpolate(long value, long[] points, double[] values) {
        if (value <= points[0]) return values[0];
        for (int index = 1; index < points.length; index++) {
            if (value <= points[index]) {
                double ratio = (value - points[index - 1]) / (double) (points[index] - points[index - 1]);
                return values[index - 1] + (values[index] - values[index - 1]) * ratio;
            }
        }
        return values[values.length - 1];
    }

    private double moveShare(double current, double target, double speed, double maxGain) {
        return current + clamp((target - current) * speed, -1.0, maxGain);
    }

    private double cube(double value) { return value * value * value; }
    private double clamp(double value, double minimum, double maximum) { return Math.max(minimum, Math.min(maximum, value)); }

    private long subscriptionRevenue(long normal, long pro, long max) {
        return Math.addExact(Math.multiplyExact(normal, NORMAL_PRICE),
                Math.addExact(Math.multiplyExact(pro, PRO_PRICE), Math.multiplyExact(max, MAX_PRICE)));
    }

    private record PlanMix(long normal, long pro, long max) {
    }

    public record MarketSnapshot(long totalMarketUsers, double playerMarketShare, double marketBenchmark,
                                 int benchmarkRank, long normalSubscribers, long proSubscribers,
                                 long maxSubscribers, long paidUsers, long monthlyRecurringRevenue,
                                 List<CompetitorSnapshot> competitors) {
    }

    public record CompetitorSnapshot(String name, String strategy, int benchmark, int completeness,
                                     int stability, int security, double marketShare) {
    }
}
