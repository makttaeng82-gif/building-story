package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyBranchNegotiationType;
import com.game.buildingstory.domain.CompanyBranchStatus;
import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyHeadquarters;
import com.game.buildingstory.domain.CompanyHeadquartersTier;
import com.game.buildingstory.domain.CompanyNewsCategory;
import com.game.buildingstory.domain.CompanyOverseasBranch;
import com.game.buildingstory.domain.CompanyOverseasRegion;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyHeadquartersRepository;
import com.game.buildingstory.repo.CompanyOverseasBranchRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 기업 본사 사옥(Lv.1~5) 및 글로벌 해외지사 4대 거점(SSOT) 관리 서비스.
 * - 기존 세이브의 globalBranchCount=1~4는 대형 부지(Lv.3 가능) · 보너스 중복 방지 · EV 소급 미가산으로 무손실 이관한다.
 * - 모든 정산·시장·인력·EV·계약 조회는 CompanyReadCache를 활용해 N+1 SQL을 방지한다.
 */
@Service
public class CompanyHeadquartersService {
    public static final int MAX_CONCURRENT_BRANCH_PROJECTS = 2;
    public static final long LV5_REQUIRED_MRR = 1_500_000_000_000L; // 본사 Lv.5 개방 조건: 매달 구독 매출 1조 5,000억+

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyHeadquartersRepository hqRepository;
    private final CompanyOverseasBranchRepository branchRepository;
    private final CompanyCashLedgerService cashLedgerService;
    private final CompanyNewsService newsService;
    private final CompanyRivalDynamicsService rivalDynamicsService;
    private final MoneyText moneyText;

    public CompanyHeadquartersService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyHeadquartersRepository hqRepository,
            CompanyOverseasBranchRepository branchRepository,
            CompanyCashLedgerService cashLedgerService,
            @org.springframework.context.annotation.Lazy CompanyNewsService newsService,
            CompanyRivalDynamicsService rivalDynamicsService,
            MoneyText moneyText
    ) {
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.hqRepository = hqRepository;
        this.branchRepository = branchRepository;
        this.cashLedgerService = cashLedgerService;
        this.newsService = newsService;
        this.rivalDynamicsService = rivalDynamicsService;
        this.moneyText = moneyText;
    }

    public record RivalAlertView(int month, String text) {}

    public record ActionResult(boolean succeeded, String message) {}

    public record NegotiationOptionView(
            String code,
            String name,
            String summary,
            String dueDiligenceText,
            String discountedStandardLandText,
            String discountedLargeLandText,
            String extraConditionText
    ) {}

    public record ActiveEventView(
            int eventId,
            String code,
            String targetCode,
            String targetLabel,
            String secretaryKey,
            String title,
            String description,
            String dmPreview,
            int monthsRemaining,
            String choiceALabel,
            String choiceAHint,
            boolean canAffordA,
            String blockReasonA,
            String choiceBLabel,
            String choiceBHint,
            boolean canAffordB,
            String blockReasonB
    ) {}

    public record BranchCardView(
            String regionCode,
            String cityName,
            String regionLabel,
            String specialtyLabel,
            String imagePath,
            String statusCode,
            String statusLabel,
            int branchLevel,
            boolean operating,
            boolean inProgress,
            boolean landReady,
            boolean largePlot,
            int progressPercent,
            String progressDetail,
            String negotiationTypeLabel,
            String requiredStageLabel,
            String standardTotalCostText,
            boolean stageUnlocked,
            boolean canStartNegotiation,
            String blockReason,
            String readinessTone,
            String readinessLabel,
            String dueDiligenceCostText,
            String standardLandCostText,
            String largeLandCostText,
            String constructionCostText,
            String constructionUpfrontText,
            String constructionMonthlyText,
            int constructionMonths,
            String monthlyOperatingCostText,
            String pactFeeText,
            int pactMonthsRemaining,
            String effectSummary,
            String techPactBonusSummary,
            long techPactGrantCost,
            String techPactGrantText,
            String standardTotalUpfrontText,
            String largeTotalUpfrontText,
            boolean canAffordStandardLand,
            boolean canAffordLargeLand,
            String landBuildBlockReason,
            boolean canExpandPlot,
            String plotExpansionCostText,
            String plotExpandBlockReason,
            boolean upgrading,
            int upgradeProgressPercent,
            String upgradeProgressDetail,
            boolean hasNextBranchLevel,
            int nextBranchLevel,
            String nextBranchEffectSummary,
            String nextBranchCostText,
            String nextBranchUpfrontText,
            String nextBranchMonthlyText,
            int nextBranchMonths,
            boolean canStartBranchUpgrade,
            String branchUpgradeBlockReason,
            boolean hasRivalInRegion,
            String rivalPresenceLabel,
            List<NegotiationOptionView> negotiationOptions
    ) {}

    public record HqCardView(
            int level,
            String displayName,
            String summary,
            String imagePath,
            boolean underConstruction,
            String pendingName,
            int progressPercent,
            int monthsRemaining,
            String remainingCostText,
            String monthlyInstallmentText,
            String monthlyMaintenanceText,
            String lastMonthSavingsText,
            String cumulativeSavingsText,
            String totalInvestedText,
            int recoveryPercent,
            String recoveryPercentText,
            boolean hasNextTier,
            String nextName,
            String nextSummary,
            String nextRequiredStageLabel,
            String nextTotalCostText,
            String nextUpfrontText,
            String nextMonthlyInstallmentText,
            int nextMonths,
            String nextMaintenanceText,
            boolean canStartUpgrade,
            String upgradeBlockReason,
            String roiTone,
            String roiBadgeLabel,
            String roiDetailText
    ) {}

    public record HeadquartersPageView(
            int hqLevel,
            int operatingBranchCount,
            int inProgressBranchCount,
            String totalAssetValueText,
            String cloudDiscountSummary,
            String platformDiscountSummary,
            String globalMarketSummary,
            String extraContractSummary,
            ActiveEventView activeEvent,
            HqCardView headquarters,
            List<BranchCardView> branches,
            Map<String, BranchCardView> branchByCode,
            List<CompanyRivalDynamicsService.RivalBoardItem> rivals
    ) {}

    /** 쓰기 트랜잭션 진입 시 본사 Lv.1 및 기존 globalBranchCount=1~4를 무손실 1회 이관한다. */
    @Transactional
    public CompanyHeadquarters ensureInitialized(PlayerCompany company) {
        CompanyHeadquarters hq = hqRepository.findByCompany(company)
                .orElseGet(() -> hqRepository.save(new CompanyHeadquarters(company)));
        int legacyCount = company.getGlobalBranchCount();
        if (legacyCount > 0) {
            List<CompanyOverseasBranch> existing = branchRepository.findByCompanyOrderById(company);
            if (existing.isEmpty()) {
                List<CompanyOverseasRegion> legacyOrder = List.of(
                        CompanyOverseasRegion.TOKYO,
                        CompanyOverseasRegion.SILICON_VALLEY,
                        CompanyOverseasRegion.LONDON,
                        CompanyOverseasRegion.SINGAPORE
                );
                for (int i = 0; i < Math.min(legacyCount, legacyOrder.size()); i++) {
                    branchRepository.save(CompanyOverseasBranch.migratedOperating(company, legacyOrder.get(i)));
                }
            }
        }
        return hq;
    }

    public record PhoneHqSnapshot(
            CompanyHeadquartersTier tier,
            boolean upgrading,
            ActiveEventView activeEvent,
            RivalAlertView rivalAlert
    ) {}

    @Transactional(readOnly = true)
    public PhoneHqSnapshot phoneSnapshot(PlayerCompany company) {
        if (company == null || company.getId() == null) {
            return new PhoneHqSnapshot(CompanyHeadquartersTier.LV1, false, null, null);
        }
        CompanyHeadquarters hq = cachedHeadquarters(company);
        CompanyHeadquartersTier tier = hq == null ? CompanyHeadquartersTier.LV1 : hq.getTier();
        boolean upgrading = hq != null && hq.getConstructionMonthsRemaining() > 0;
        ActiveEventView activeEv = (hq != null && hq.hasActiveEvent()) ? activeEventForPhone(company) : null;
        RivalAlertView rivalAlert = (hq != null && hq.getLastRivalAlertText() != null && !hq.getLastRivalAlertText().isBlank())
                ? rivalAlertForPhone(company) : null;
        return new PhoneHqSnapshot(tier, upgrading, activeEv, rivalAlert);
    }

    @Transactional(readOnly = true)
    public CompanyHeadquartersTier headquartersTier(PlayerCompany company) {
        if (company == null || company.getId() == null) {
            return CompanyHeadquartersTier.LV1;
        }
        CompanyHeadquarters hq = cachedHeadquarters(company);
        return hq == null ? CompanyHeadquartersTier.LV1 : hq.getTier();
    }

    @Transactional(readOnly = true)
    public boolean isHeadquartersUpgrading(PlayerCompany company) {
        if (company == null || company.getId() == null) {
            return false;
        }
        CompanyHeadquarters hq = cachedHeadquarters(company);
        return hq != null && hq.getConstructionMonthsRemaining() > 0;
    }

    @Transactional(readOnly = true)
    public List<CompanyOverseasBranch> branches(PlayerCompany company) {
        if (company == null || company.getId() == null) {
            return List.of();
        }
        return cachedBranches(company);
    }

    @Transactional(readOnly = true)
    public List<CompanyOverseasRegion> operatingRegions(PlayerCompany company) {
        if (company == null || company.getId() == null) {
            return List.of();
        }
        List<CompanyOverseasBranch> rows = cachedBranches(company);
        if (!rows.isEmpty()) {
            return rows.stream()
                    .filter(CompanyOverseasBranch::isOperating)
                    .map(CompanyOverseasBranch::getRegion)
                    .toList();
        }
        int legacyCount = company.getGlobalBranchCount();
        if (legacyCount <= 0) {
            return List.of();
        }
        return List.of(
                CompanyOverseasRegion.TOKYO,
                CompanyOverseasRegion.SILICON_VALLEY,
                CompanyOverseasRegion.LONDON,
                CompanyOverseasRegion.SINGAPORE
        ).subList(0, Math.min(4, legacyCount));
    }

    // ── 기업 정산 · 시장 · 인력 · EV · 계약 · 채권 · 세율 연동 집계 메서드 (SSOT) ──

    private int operatingLevelOf(PlayerCompany company, CompanyOverseasRegion target) {
        for (CompanyOverseasBranch b : cachedBranches(company)) {
            if (b.getRegion() == target && b.isOperating()) {
                return b.getBranchLevel();
            }
        }
        return operatingRegions(company).contains(target) ? 1 : 0;
    }

    @Transactional(readOnly = true)
    public int cloudDiscountPercent(PlayerCompany company) {
        return cloudDiscountBps(company) / 100;
    }

    /** 본사(최대 800bp) + 싱가포르 Lv.2(150bp)/Lv.3(300bp) 합산 상한 1,100bp (11%, 자체 IDC와 역할 분리). */
    @Transactional(readOnly = true)
    public int cloudDiscountBps(PlayerCompany company) {
        int hqBps = headquartersTier(company).getCloudDiscountPercent() * 100;
        int sgLv = operatingLevelOf(company, CompanyOverseasRegion.SINGAPORE);
        int sgBps = sgLv >= 3 ? 300 : (sgLv == 2 ? 150 : 0);
        return Math.min(1_100, hqBps + sgBps);
    }

    @Transactional(readOnly = true)
    public int platformDiscountBps(PlayerCompany company) {
        return headquartersTier(company).getPlatformDiscountBps();
    }

    @Transactional(readOnly = true)
    public int officeBenefitPercent(PlayerCompany company) {
        return headquartersTier(company).getOfficeBenefitPercent();
    }

    @Transactional(readOnly = true)
    public int turnoverReductionPercent(PlayerCompany company) {
        return headquartersTier(company).getTurnoverReductionPercent();
    }

    @Transactional(readOnly = true)
    public double departmentEfficiencyMultiplier(PlayerCompany company) {
        return 1.0 + headquartersTier(company).getEfficiencyBonusPercent() / 100.0;
    }

    @Transactional(readOnly = true)
    public int extraContractLimit(PlayerCompany company) {
        int bonus = headquartersTier(company).getContractLimitBonus();
        if (operatingLevelOf(company, CompanyOverseasRegion.TOKYO) >= 3) bonus += 1;
        if (operatingLevelOf(company, CompanyOverseasRegion.SINGAPORE) >= 3) bonus += 1;
        return bonus;
    }

    @Transactional(readOnly = true)
    public double b2bPriceMultiplier(PlayerCompany company) {
        return 1.0 + headquartersTier(company).getB2bPriceBonusPercent() / 100.0;
    }

    @Transactional(readOnly = true)
    public double proTargetBonusRatio(PlayerCompany company) {
        return headquartersTier(company).getProTargetBonusBps() / 10_000.0;
    }

    /** 도쿄 Lv.2(+6%) / Lv.3(+12%) 유료전환 속도 배율. */
    @Transactional(readOnly = true)
    public double planMixSpeedMultiplier(PlayerCompany company) {
        int tokyoLv = operatingLevelOf(company, CompanyOverseasRegion.TOKYO);
        return tokyoLv >= 3 ? 1.12 : (tokyoLv == 2 ? 1.06 : 1.0);
    }

    /** 실리콘밸리 Lv.2(+6%) / Lv.3(+12%) AI개발 프로젝트 속도 배율. */
    @Transactional(readOnly = true)
    public double rdSpeedMultiplier(PlayerCompany company) {
        int svLv = operatingLevelOf(company, CompanyOverseasRegion.SILICON_VALLEY);
        return svLv >= 3 ? 1.12 : (svLv == 2 ? 1.06 : 1.0);
    }

    /** 런던 Lv.2(-40bp) / Lv.3(-80bp) 신규 발행 회사채 금리 할인. */
    @Transactional(readOnly = true)
    public int newBondInterestDiscountBps(PlayerCompany company) {
        int londonLv = operatingLevelOf(company, CompanyOverseasRegion.LONDON);
        return londonLv >= 3 ? 80 : (londonLv == 2 ? 40 : 0);
    }

    /** 런던 Lv.2(-1%p) / Lv.3(-2%p) 분기 법인세율 효율 인하. */
    @Transactional(readOnly = true)
    public int corporateTaxRateReductionPercent(PlayerCompany company) {
        int londonLv = operatingLevelOf(company, CompanyOverseasRegion.LONDON);
        return londonLv >= 3 ? 2 : (londonLv == 2 ? 1 : 0);
    }

    @Transactional(readOnly = true)
    public boolean hasActiveEvent(PlayerCompany company) {
        CompanyHeadquarters hq = cachedHeadquarters(company);
        return hq != null && hq.hasActiveEvent();
    }

    @Transactional(readOnly = true)
    public ActiveEventView activeEventForPhone(PlayerCompany company) {
        if (company == null || company.getId() == null) return null;
        CompanyHeadquarters hq = cachedHeadquarters(company);
        return toActiveEventView(company, hq);
    }

    @Transactional(readOnly = true)
    public RivalAlertView rivalAlertForPhone(PlayerCompany company) {
        if (company == null || company.getId() == null) return null;
        CompanyHeadquarters hq = cachedHeadquarters(company);
        if (hq == null || hq.getLastRivalAlertText() == null || hq.getLastRivalAlertText().isBlank()) {
            return null;
        }
        // 3개월 경과한 과거 라이벌 알림은 신규 기기/세션에서 뒤늦게 재노출되지 않도록 자동 만료
        if (company.getMarketMonthsProcessed() - hq.getLastRivalAlertMonth() > 3) {
            return null;
        }
        return new RivalAlertView(hq.getLastRivalAlertMonth(), hq.getLastRivalAlertText());
    }

    @Transactional(readOnly = true)
    public double globalBranchCompetitivenessMultiplier(PlayerCompany company) {
        int pct = operatingRegions(company).stream()
                .mapToInt(CompanyOverseasRegion::getCompBonusPct)
                .sum();
        return 1.0 + Math.min(17, pct) / 100.0;
    }

    @Transactional(readOnly = true)
    public double globalBranchGrowthMultiplier(PlayerCompany company) {
        int pct = operatingRegions(company).stream()
                .mapToInt(CompanyOverseasRegion::getGrowthBonusPct)
                .sum();
        return 1.0 + Math.min(14, pct) / 100.0;
    }

    /** 월 본사 유지비 + 해외지사 기본 운영비 + 활성 고용공약비 합계. */
    @Transactional(readOnly = true)
    public long monthlyFixedOperatingCost(PlayerCompany company) {
        long hqCost = headquartersTier(company).getMonthlyMaintenanceCost();
        List<CompanyOverseasBranch> rows = cachedBranches(company);
        long branchCost;
        if (!rows.isEmpty()) {
            branchCost = rows.stream()
                    .mapToLong(b -> b.currentMonthlyOperatingCost() + b.currentMonthlyEmploymentPactFee())
                    .sum();
        } else {
            branchCost = operatingRegions(company).stream()
                    .mapToLong(CompanyOverseasRegion::getBaseMonthlyOperatingCost)
                    .sum();
        }
        return Math.addExact(hqCost, branchCost);
    }

    /** 현재 진행 중인 본사·해외지사 공사(신규/증축)의 다음 달 분납금 합계 (현금흐름 버퍼 판정용). */
    @Transactional(readOnly = true)
    public long pendingMonthlyConstructionInstallments(PlayerCompany company) {
        CompanyHeadquarters hq = cachedHeadquarters(company);
        long total = hq != null ? hq.nextMonthInstallmentDue() : 0L;
        for (CompanyOverseasBranch b : cachedBranches(company)) {
            total = Math.addExact(total, b.nextMonthInstallmentDue());
            total = Math.addExact(total, b.nextMonthUpgradeInstallmentDue());
        }
        return total;
    }

    @Transactional(readOnly = true)
    public int extraStrategyFinanceWorkload(PlayerCompany company) {
        List<CompanyOverseasBranch> rows = cachedBranches(company);
        if (rows.isEmpty()) {
            return operatingRegions(company).size() * 12;
        }
        int operating = (int) rows.stream().filter(CompanyOverseasBranch::isOperating).count();
        int inProgress = (int) rows.stream().filter(CompanyOverseasBranch::isInProgress).count();
        int sgLv = operatingLevelOf(company, CompanyOverseasRegion.SINGAPORE);
        int operatingLoad = operating * 12;
        if (sgLv >= 3) {
            operatingLoad = (int) Math.round(operatingLoad * 0.50);
        } else if (sgLv == 2) {
            operatingLoad = (int) Math.round(operatingLoad * 0.75);
        }
        return operatingLoad + inProgress * 6;
    }

    @Transactional(readOnly = true)
    public int extraHrWorkload(PlayerCompany company) {
        return cachedBranches(company).stream()
                .filter(b -> b.isOperating() && b.getEmploymentPactMonthsRemaining() > 0
                        && b.getNegotiationType() == CompanyBranchNegotiationType.EMPLOYMENT_PACT)
                .mapToInt(b -> b.getNegotiationType().getHrWorkloadAdded())
                .sum();
    }

    @Transactional(readOnly = true)
    public int extraTechDispatchWorkload(PlayerCompany company) {
        return cachedBranches(company).stream()
                .filter(b -> b.getStatus() == CompanyBranchStatus.CONSTRUCTING
                        && b.getNegotiationType() == CompanyBranchNegotiationType.TECH_COINVEST)
                .mapToInt(b -> b.getNegotiationType().getTechDispatchWorkloadAdded())
                .sum();
    }

    /** EV 반영용 자산가치 (완공 본사 60% + 신규 매입 토지 70% + 완공 신규 지사 60%, 공사중·레거시 제외). */
    @Transactional(readOnly = true)
    public long valuationAssetContribution(PlayerCompany company) {
        CompanyHeadquarters hq = cachedHeadquarters(company);
        long hqAsset = hq == null ? 0L : hq.getCompletedConstructionCost() * 60L / 100L;
        long branchAsset = cachedBranches(company).stream()
                .mapToLong(CompanyOverseasBranch::valuationAssetContribution)
                .sum();
        return Math.addExact(hqAsset, branchAsset);
    }

    // ── 플레이어 액션 ──

    @Transactional
    public ActionResult startHqUpgrade(long playerId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 본사 사옥을 증축할 수 없습니다.");
        }
        CompanyHeadquarters hq = ensureInitialized(company);
        if (hq.isUnderConstruction()) {
            return new ActionResult(false, "이미 본사 사옥 증축 공사가 진행 중입니다.");
        }
        CompanyHeadquartersTier next = hq.getTier().next();
        if (next == null) {
            return new ActionResult(false, "본사 사옥이 이미 최고 등급(Lv.5)입니다.");
        }
        if (company.getGrowthStage().ordinal() < next.getRequiredStage().ordinal()) {
            return new ActionResult(false, next.getRequiredStage().getDisplayName() + " 단계부터 증축할 수 있습니다.");
        }
        if (next == CompanyHeadquartersTier.LV5 && company.getMonthlyRecurringRevenue() < LV5_REQUIRED_MRR) {
            return new ActionResult(false, "매달 구독 매출 " + moneyText.format(LV5_REQUIRED_MRR) + " 이상부터 증축할 수 있습니다.");
        }
        long upfront = next.upfrontPayment();
        if (!cashLedgerService.withdraw(
                company,
                "hq:upgrade-upfront:lv" + next.getLevel(),
                CompanyCashFlowType.INVESTING,
                "본사 사옥 증축 착공금 (" + next.getDisplayName() + ")",
                upfront)) {
            return new ActionResult(false, "착공금 부족 (" + moneyText.format(upfront) + " 필요)");
        }
        hq.startUpgrade(next, upfront);
        hqRepository.save(hq);
        return new ActionResult(true, next.getDisplayName() + " 증축 착공 완료! 착공금 "
                + moneyText.format(upfront) + " 지급 · " + next.getConstructionMonths() + "개월간 월 "
                + moneyText.format(next.monthlyInstallment()) + " 분할 납부");
    }

    @Transactional
    public ActionResult startBranchNegotiation(long playerId, String regionCode, String pactCode) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 해외 협상을 시작할 수 없습니다.");
        }
        CompanyOverseasRegion region;
        CompanyBranchNegotiationType pact;
        try {
            region = CompanyOverseasRegion.valueOf(regionCode);
            pact = CompanyBranchNegotiationType.valueOf(pactCode);
        } catch (Exception e) {
            return new ActionResult(false, "잘못된 해외 거점 또는 협상안입니다.");
        }
        ensureInitialized(company);
        if (company.getGrowthStage().ordinal() < region.getRequiredStage().ordinal()) {
            return new ActionResult(false, region.getRequiredStage().getDisplayName() + " 단계부터 진출할 수 있습니다.");
        }
        if (branchRepository.findByCompanyAndRegion(company, region).isPresent()) {
            return new ActionResult(false, region.getCityName() + "는 이미 진행 중이거나 개설 완료되었습니다.");
        }
        long inProgress = branchRepository.findByCompanyOrderById(company).stream()
                .filter(CompanyOverseasBranch::isInProgress)
                .count();
        if (inProgress >= MAX_CONCURRENT_BRANCH_PROJECTS) {
            return new ActionResult(false, "해외 협상·건설은 동시에 최대 " + MAX_CONCURRENT_BRANCH_PROJECTS + "곳까지 진행할 수 있습니다.");
        }
        long dueDiligence = region.dueDiligenceCost();
        if (!cashLedgerService.withdraw(
                company,
                "branch:negotiation:" + region.name(),
                CompanyCashFlowType.INVESTING,
                region.getCityName() + " 현지 정부 협상·실사비 (" + pact.getDisplayName() + ")",
                dueDiligence)) {
            return new ActionResult(false, "협상 실사비 부족 (" + moneyText.format(dueDiligence) + " 필요)");
        }
        boolean hasRival = !rivalDynamicsService.isFirstMoverInRegion(company, region);
        int negMonths = hasRival ? Math.max(1, pact.getNegotiationMonths() - 1) : pact.getNegotiationMonths();
        branchRepository.save(CompanyOverseasBranch.startNegotiation(company, region, pact, negMonths));
        String rivalBonusNote = hasRival ? " · 후발 유치 우대(협상 1개월 단축)" : "";
        return new ActionResult(true, region.getCityName() + " " + pact.getDisplayName() + " 개시! ("
                + negMonths + "개월 소요" + rivalBonusNote + " · 실사비 " + moneyText.format(dueDiligence) + ")");
    }

    @Transactional
    public ActionResult purchaseLandAndStartConstruction(long playerId, String regionCode, boolean largePlot) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 토지 매입 및 착공을 진행할 수 없습니다.");
        }
        CompanyOverseasRegion region;
        try {
            region = CompanyOverseasRegion.valueOf(regionCode);
        } catch (Exception e) {
            return new ActionResult(false, "잘못된 해외 거점입니다.");
        }
        ensureInitialized(company);
        CompanyOverseasBranch branch = branchRepository.findByCompanyAndRegion(company, region).orElse(null);
        if (branch == null || branch.getStatus() != CompanyBranchStatus.LAND_READY) {
            return new ActionResult(false, "협상이 완료된 거점만 토지 매입 및 착공할 수 있습니다.");
        }
        long inProgress = branchRepository.findByCompanyOrderById(company).stream()
                .filter(CompanyOverseasBranch::isInProgress)
                .count();
        if (inProgress >= MAX_CONCURRENT_BRANCH_PROJECTS) {
            return new ActionResult(false, "동시 진행 한도(" + MAX_CONCURRENT_BRANCH_PROJECTS + "곳)를 초과해 착공할 수 없습니다.");
        }
        CompanyBranchNegotiationType pact = branch.getNegotiationType();
        long landCost = region.discountedLandCost(pact, largePlot);
        long techGrant = pact == CompanyBranchNegotiationType.TECH_COINVEST ? region.techPactGrantCost() : 0L;
        long upfrontBuild = region.constructionCost() * 40L / 100L;
        long totalNeeded = Math.addExact(Math.addExact(landCost, techGrant), upfrontBuild);
        if (company.getCorporateCash() < totalNeeded) {
            return new ActionResult(false, "자금 부족 (토지+착공금" + (techGrant > 0 ? "+기술기금" : "")
                    + " 합계 " + moneyText.format(totalNeeded) + " 필요)");
        }
        cashLedgerService.withdraw(company, "branch:land:" + region.name(),
                CompanyCashFlowType.INVESTING, region.getCityName() + (largePlot ? " 대형 부지 매입" : " 표준 부지 매입"), landCost);
        if (techGrant > 0L) {
            cashLedgerService.withdraw(company, "branch:tech-grant:" + region.name(),
                    CompanyCashFlowType.INVESTING, region.getCityName() + " 기술협력 기금 납부", techGrant);
        }
        cashLedgerService.withdraw(company, "branch:build-upfront:" + region.name(),
                CompanyCashFlowType.INVESTING, region.getCityName() + " 사옥 착공금 (40%)", upfrontBuild);
        branch.purchaseLandAndStartConstruction(largePlot, landCost, upfrontBuild);
        branchRepository.save(branch);
        return new ActionResult(true, region.getCityName() + " 토지 매입 및 사옥 착공 완료! ("
                + region.getConstructionMonths() + "개월간 월 " + moneyText.format(branch.getMonthlyInstallment()) + " 분할 납부)");
    }

    /** 표준 부지 -> 대형 복합 부지 차액 확장 (Lv.3 증축 가능). */
    @Transactional
    public ActionResult expandBranchPlot(long playerId, String regionCode) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 부지를 확장할 수 없습니다.");
        }
        CompanyOverseasRegion region;
        try {
            region = CompanyOverseasRegion.valueOf(regionCode);
        } catch (Exception e) {
            return new ActionResult(false, "잘못된 해외 거점입니다.");
        }
        ensureInitialized(company);
        CompanyOverseasBranch branch = branchRepository.findByCompanyAndRegion(company, region).orElse(null);
        if (branch == null || !branch.isOperating()) {
            return new ActionResult(false, "운영 중인 해외지사만 부지를 확장할 수 있습니다.");
        }
        if (branch.isLargePlot()) {
            return new ActionResult(false, "이미 대형 복합 부지입니다.");
        }
        long cost = region.plotExpansionCost(branch.getNegotiationType());
        if (!cashLedgerService.withdraw(
                company,
                "branch:plot-expand:" + region.name(),
                CompanyCashFlowType.INVESTING,
                region.getCityName() + " 대형 복합 부지 차액 확장",
                cost)) {
            return new ActionResult(false, "부지 확장비 부족 (" + moneyText.format(cost) + " 필요)");
        }
        branch.expandToLargePlot(cost);
        branchRepository.save(branch);
        return new ActionResult(true, region.getCityName() + " 대형 복합 부지 확장 완료! (지출 -" + moneyText.format(cost) + " · Lv.3 증축 가능)");
    }

    /** 운영 중 해외지사 Lv.2 / Lv.3 단일 버튼 증축 착공 (착공 40% + 월 분할 60%). */
    @Transactional
    public ActionResult startBranchUpgrade(long playerId, String regionCode) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 지사를 증축할 수 없습니다.");
        }
        CompanyOverseasRegion region;
        try {
            region = CompanyOverseasRegion.valueOf(regionCode);
        } catch (Exception e) {
            return new ActionResult(false, "잘못된 해외 거점입니다.");
        }
        ensureInitialized(company);
        CompanyOverseasBranch branch = branchRepository.findByCompanyAndRegion(company, region).orElse(null);
        if (branch == null || !branch.isOperating()) {
            return new ActionResult(false, "운영 중인 해외지사만 증축할 수 있습니다.");
        }
        if (branch.isUpgrading()) {
            return new ActionResult(false, "이미 지사 증축 공사가 진행 중입니다.");
        }
        int targetLevel = branch.getBranchLevel() + 1;
        if (targetLevel > 3) {
            return new ActionResult(false, "이미 최고 등급(Lv.3)입니다.");
        }
        if (targetLevel == 3 && !branch.isLargePlot()) {
            return new ActionResult(false, "Lv.3 증축을 위해서는 먼저 대형 복합 부지로 확장해야 합니다.");
        }
        CompanyGrowthStage reqStage = region.upgradeRequiredStage(targetLevel);
        if (company.getGrowthStage().ordinal() < reqStage.ordinal()) {
            return new ActionResult(false, reqStage.getDisplayName() + " 단계부터 Lv." + targetLevel + " 증축이 가능합니다.");
        }
        long total = region.upgradeCost(targetLevel);
        long upfront = total * 40L / 100L;
        if (!cashLedgerService.withdraw(
                company,
                "branch:upgrade-upfront:" + region.name() + ":lv" + targetLevel,
                CompanyCashFlowType.INVESTING,
                region.getCityName() + " Lv." + targetLevel + " 증축 착공금 (40%)",
                upfront)) {
            return new ActionResult(false, "증축 착공금 부족 (" + moneyText.format(upfront) + " 필요)");
        }
        branch.startLevelUpgrade(targetLevel, upfront);
        branchRepository.save(branch);
        return new ActionResult(true, region.getCityName() + " Lv." + targetLevel + " 증축 착공! ("
                + region.upgradeMonths(targetLevel) + "개월간 월 " + moneyText.format(branch.getUpgradeMonthlyInstallment()) + " 분할 납부)");
    }

    /** 방금 시작한 사옥 공사. 착공 장면을 그리는 데 필요한 값만 담는다. */
    public record Construction(String companyName, String name, int level, String imagePath, long upfront, long monthly, int months) {
    }

    /** site는 본사면 "HQ", 해외 지사면 지역 이름이다. 진행 중인 공사가 없으면 null. */
    @Transactional(readOnly = true)
    public Construction ongoingConstruction(long playerId, String site) {
        PlayerCompany company = companyRepository.findByPlayer(playerRepository.findById(playerId).orElseThrow()).orElseThrow();
        if ("HQ".equals(site)) {
            CompanyHeadquarters hq = hqRepository.findByCompany(company).orElseThrow();
            CompanyHeadquartersTier tier = hq.getPendingTier();
            return tier == null ? null : new Construction(company.getCompanyName(), tier.getDisplayName(), tier.getLevel(),
                    tier.getImagePath(), tier.upfrontPayment(), hq.getMonthlyInstallment(), hq.getConstructionMonthsRemaining());
        }
        CompanyOverseasRegion region = CompanyOverseasRegion.valueOf(site);
        CompanyOverseasBranch branch = branchRepository.findByCompanyAndRegion(company, region).orElseThrow();
        if (branch.isUpgrading()) {
            int level = branch.getPendingUpgradeLevel();
            return new Construction(company.getCompanyName(), region.getCityName(), level, region.getImagePath(),
                    region.upgradeCost(level) * 40L / 100L, branch.getUpgradeMonthlyInstallment(), region.upgradeMonths(level));
        }
        return branch.getStatus() != CompanyBranchStatus.CONSTRUCTING ? null
                : new Construction(company.getCompanyName(), region.getCityName(), 1, region.getImagePath(),
                region.constructionCost() * 40L / 100L, branch.getMonthlyInstallment(), region.getConstructionMonths());
    }

    @Transactional
    public boolean markOpeningSeen(long playerId, String opening) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return companyRepository.findByPlayer(player).map(company -> company.markOpeningSeen(opening)).orElse(false);
    }

    /** 사옥 고유 이벤트 선택 처리 (A 또는 B, 발생 ID 일치 필수). */
    @Transactional
    public ActionResult resolveActiveEvent(long playerId, String choiceKey, Integer expectedEventId) {
        if (choiceKey == null || (!"A".equalsIgnoreCase(choiceKey) && !"B".equalsIgnoreCase(choiceKey))) {
            return new ActionResult(false, "유효하지 않은 선택지입니다.");
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 사옥 이벤트를 처리할 수 없습니다.");
        }
        CompanyHeadquarters hq = ensureInitialized(company);
        if (!hq.hasActiveEvent()) {
            return new ActionResult(false, "현재 진행 중인 사옥 이벤트가 없습니다.");
        }
        if (expectedEventId == null || expectedEventId != hq.getActiveEventSeq()) {
            return new ActionResult(false, "이미 만료되었거나 다른 사옥 이벤트로 변경되었습니다. 화면을 새로고침해 확인해 주세요.");
        }
        var specOpt = CompanyHeadquartersEventCatalog.find(hq.getActiveEventCode());
        if (specOpt.isEmpty()) {
            hq.clearActiveEvent();
            hqRepository.save(hq);
            return new ActionResult(false, "만료된 사옥 이벤트입니다.");
        }
        var spec = specOpt.get();
        var choice = "B".equalsIgnoreCase(choiceKey) ? spec.choiceB() : spec.choiceA();
        if (choice.cashDelta() < 0L) {
            long spend = -choice.cashDelta();
            if (!cashLedgerService.withdraw(
                    company,
                    "hq-event:" + spec.code() + ":m" + company.getMarketMonthsProcessed(),
                    CompanyCashFlowType.OPERATING,
                    spec.targetLabel() + " 이벤트 (" + spec.title() + ")",
                    spend)) {
                return new ActionResult(false, "법인 현금이 부족합니다 (" + moneyText.format(spend) + " 필요)");
            }
        } else if (choice.cashDelta() > 0L) {
            cashLedgerService.deposit(
                    company,
                    "hq-event:" + spec.code() + ":m" + company.getMarketMonthsProcessed(),
                    CompanyCashFlowType.OPERATING,
                    spec.targetLabel() + " 이벤트 (" + spec.title() + ")",
                    choice.cashDelta()
            );
        }
        company.applyDilemmaOutcome(
                choice.benchmarkDelta(),
                choice.stabilityDelta(),
                choice.securityDelta(),
                0,
                choice.efficiencyDelta(),
                choice.techDebtDelta(),
                choice.brandDelta(),
                choice.marketingDelta()
        );
        hq.clearActiveEvent();
        hqRepository.save(hq);
        companyRepository.save(company);
        return new ActionResult(true, "[" + spec.targetLabel() + "] " + spec.title() + " 처리 완료 · " + choice.effectHint());
    }

    // ── 월간 정산 공정 진행 ──

    @Transactional
    public void processMonth(
            PlayerCompany company,
            long rawCloudCost,
            long recentAvgRevenue,
            long rawEmployeePayroll
    ) {
        CompanyHeadquarters hq = ensureInitialized(company);
        // 1) 본사 사옥 월 직접 순절감 기록 (UX 회수율 표시용)
        CompanyHeadquartersTier curTier = hq.getTier();
        long cloudSaved = rawCloudCost * curTier.getCloudDiscountPercent() / 100L;
        long platformSaved = recentAvgRevenue * curTier.getPlatformDiscountBps() / 10_000L;
        long officeSaved = rawEmployeePayroll * Math.max(0, 20 - curTier.getOfficeBenefitPercent()) / 100L;
        long netDirectSavings = cloudSaved + platformSaved + officeSaved - curTier.getMonthlyMaintenanceCost();
        hq.recordMonthlyDirectSavings(netDirectSavings);

        // 2) 운영중단이 아닐 때만 본사·해외지사 협상 및 분할 공사 전진 (현금 부족 시 무패널티 일시정지)
        if (!company.isOperationsSuspended()) {
            if (hq.isUnderConstruction()) {
                long due = hq.nextMonthInstallmentDue();
                if (company.getCorporateCash() >= due) {
                    if (due > 0L) {
                        cashLedgerService.withdraw(
                                company,
                                "hq:installment:m" + company.getMarketMonthsProcessed() + ":lv" + hq.getPendingTier().getLevel(),
                                CompanyCashFlowType.INVESTING,
                                "본사 사옥 증축 분납금 (" + hq.getPendingTier().getDisplayName() + ")",
                                due
                        );
                    }
                    boolean completed = hq.advanceConstructionMonth(due);
                    if (completed) {
                        CompanyHeadquartersTier doneTier = hq.getTier();
                        company.recordOpening("HQ", doneTier.getLevel());
                        if (doneTier == CompanyHeadquartersTier.LV2) {
                            company.recordHeadquartersMove(company.getPlayer().getElapsedDays());
                        }
                        newsService.recordCustomCompanyNews(
                                company,
                                "hq-upgrade-lv" + doneTier.getLevel(),
                                CompanyNewsCategory.MARKET,
                                company.getCompanyName() + ", '" + doneTier.getDisplayName() + "' 완공 및 이전",
                                "본사 사옥이 " + doneTier.getDisplayName() + "(Lv." + doneTier.getLevel() + ")으로 업그레이드되었습니다. (" + doneTier.getSummary() + ")",
                                "사옥 완공",
                                StockNewsDirection.POSITIVE,
                                doneTier.getIpoDisclosureBps() > 0 ? doneTier.getIpoDisclosureBps() : 60
                        );
                    }
                }
            }

            List<CompanyOverseasBranch> rows = branchRepository.findByCompanyOrderById(company);
            int operatingCount = 0;
            for (CompanyOverseasBranch branch : rows) {
                if (branch.getStatus() == CompanyBranchStatus.NEGOTIATING) {
                    boolean negDone = branch.advanceNegotiationMonth();
                    if (negDone) {
                        newsService.recordCustomCompanyNews(
                                company,
                                "branch-neg-done-" + branch.getRegion().name(),
                                CompanyNewsCategory.MARKET,
                                branch.getRegion().getCityName() + " 현지 정부 협상 타결",
                                branch.getNegotiationType().getDisplayName() + " 협상이 완료되었습니다. 사옥 탭에서 토지 매입 및 착공을 진행할 수 있습니다.",
                                "해외 협상",
                                StockNewsDirection.POSITIVE,
                                0
                        );
                    }
                } else if (branch.getStatus() == CompanyBranchStatus.CONSTRUCTING) {
                    long due = branch.nextMonthInstallmentDue();
                    if (company.getCorporateCash() >= due) {
                        if (due > 0L) {
                            cashLedgerService.withdraw(
                                    company,
                                    "branch:installment:" + branch.getRegion().name() + ":m" + company.getMarketMonthsProcessed(),
                                    CompanyCashFlowType.INVESTING,
                                    branch.getRegion().getCityName() + " 사옥 건설 분납금",
                                    due
                            );
                        }
                        boolean completed = branch.advanceConstructionMonth(due);
                        if (completed) {
                            company.recordOpening(branch.getRegion().name(), branch.getBranchLevel());
                            applyBranchOpeningBonusIfNeeded(company, branch);
                        }
                    }
                } else if (branch.isOperating()) {
                    branch.consumeMonthlyEmploymentPactFee();
                    if (branch.isUpgrading()) {
                        long upDue = branch.nextMonthUpgradeInstallmentDue();
                        if (company.getCorporateCash() >= upDue) {
                            if (upDue > 0L) {
                                cashLedgerService.withdraw(
                                        company,
                                        "branch:upgrade-inst:" + branch.getRegion().name() + ":lv" + branch.getPendingUpgradeLevel() + ":m" + company.getMarketMonthsProcessed(),
                                        CompanyCashFlowType.INVESTING,
                                        branch.getRegion().getCityName() + " Lv." + branch.getPendingUpgradeLevel() + " 증축 분납금",
                                        upDue
                                );
                            }
                            boolean upDone = branch.advanceUpgradeMonth(upDue);
                            if (upDone) {
                                company.recordOpening(branch.getRegion().name(), branch.getBranchLevel());
                                newsService.recordCustomCompanyNews(
                                        company,
                                        "branch-upgrade-" + branch.getRegion().name() + "-lv" + branch.getBranchLevel(),
                                        CompanyNewsCategory.MARKET,
                                        branch.getRegion().getCityName() + " Lv." + branch.getBranchLevel() + " 증축 완공",
                                        branch.getRegion().getCityName() + "가 Lv." + branch.getBranchLevel() + "로 증축되었습니다. ("
                                                + branch.getRegion().levelEffectSummary(branch.getBranchLevel()) + ")",
                                        "해외 증축",
                                        StockNewsDirection.POSITIVE,
                                        80
                                );
                            }
                        }
                    }
                    // 실리콘밸리 Lv.3: 분기 기술부채 자연감소 -1
                    if (branch.getRegion() == CompanyOverseasRegion.SILICON_VALLEY
                            && branch.getBranchLevel() >= 3
                            && company.getMarketMonthsProcessed() > 0
                            && company.getMarketMonthsProcessed() % 3 == 0) {
                        company.applyDilemmaOutcome(0, 0, 0, 0, 0, -1, 0.0, 0.0);
                    }
                }
                if (branch.isOperating()) {
                    operatingCount++;
                }
            }
            branchRepository.saveAll(rows);
            company.syncGlobalBranchCount(operatingCount);

            // 3) 사옥 고유 이벤트 주기 관리 (3개월 미응답 시 무페널티 자동 만료, 비활성 3개월 경과 시 반복 풀에서 1건 발생)
            hq.tickEventMonth();
            if (!hq.hasActiveEvent() && hq.getMonthsSinceLastEvent() >= 3) {
                List<String> eligibleTargets = new ArrayList<>();
                eligibleTargets.add("HQ");
                for (CompanyOverseasBranch b : rows) {
                    if (b.isOperating()) {
                        eligibleTargets.add(b.getRegion().name());
                    }
                }
                List<CompanyHeadquartersEventCatalog.EventSpec> pool = CompanyHeadquartersEventCatalog.forTargets(eligibleTargets);
                if (!pool.isEmpty()) {
                    List<CompanyHeadquartersEventCatalog.EventSpec> filtered = pool.size() > 1 && hq.getLastEventCode() != null
                            ? pool.stream().filter(e -> !e.code().equals(hq.getLastEventCode())).toList()
                            : pool;
                    int pickIdx = Math.floorMod(company.getMarketMonthsProcessed() * 7 + eligibleTargets.size() * 3, filtered.size());
                    var picked = filtered.get(pickIdx);
                    hq.activateEvent(picked.code(), picked.targetCode(), 3);
                }
            }
            // 4) 경쟁사 사옥·해외 거점 선점 레이스 및 플레이어 성장 맞대응
            rivalDynamicsService.processMonth(company, hq);
        }
        hqRepository.save(hq);
    }

    private void applyBranchOpeningBonusIfNeeded(PlayerCompany company, CompanyOverseasBranch branch) {
        if (branch.isOpeningBonusApplied()) {
            return;
        }
        CompanyOverseasRegion r = branch.getRegion();
        int bench = r.getBenchmarkDelta();
        int stab = r.getStabilityDelta();
        int sec = r.getSecurityDelta();
        int eff = r.getEfficiencyDelta();
        int debt = r.getTechDebtDelta();
        double brand = r.getBrandDelta();
        double mkt = r.getMarketingDelta();
        if (branch.getNegotiationType() == CompanyBranchNegotiationType.TECH_COINVEST) {
            switch (r) {
                case TOKYO -> mkt += 4.0;
                case SILICON_VALLEY -> bench += 6;
                case LONDON -> { sec += 3; stab += 2; }
                case SINGAPORE -> eff += 3;
            }
        }
        boolean firstMover = rivalDynamicsService.isFirstMoverInRegion(company, r);
        if (firstMover) {
            brand += 3.0;
        }
        company.applyDilemmaOutcome(bench, stab, sec, 0, eff, debt, brand, mkt);
        branch.markOpeningBonusApplied();
        PhoneRecords.first(company.getPlayer(), PhoneRecords.First.BRANCH);
        String title = firstMover
                ? "[선발 주자] " + company.getCompanyName() + ", 경쟁사보다 앞서 " + r.getCityName() + " 최초 개소!"
                : company.getCompanyName() + ", " + r.getCityName() + "(" + r.getRegionLabel() + ") 사옥 완공·개소";
        String body = r.getCityName() + " 사옥이 완공되어 정식 가동에 들어갔습니다. (시장 경쟁력 +" + r.getCompBonusPct()
                + "% · 시장 성장률 +" + r.getGrowthBonusPct() + "% 영구 반영)"
                + (firstMover ? " 경쟁사보다 먼저 거점을 선점했습니다. (선발 주자 브랜드 +3)" : "");
        newsService.recordCustomCompanyNews(
                company,
                "global-branch-" + r.name(),
                CompanyNewsCategory.MARKET,
                title,
                body,
                firstMover ? "글로벌 선점" : "글로벌 공시",
                StockNewsDirection.POSITIVE,
                120
        );
    }

    // ── 사옥 탭 5채 전용 화면 뷰 모델 조립 ──

    @Transactional(readOnly = true)
    public HeadquartersPageView headquartersView(
            PlayerCompany company,
            long rawCloudCost,
            long recentAvgRevenue,
            long rawEmployeePayroll,
            long essentialMonthlyCost,
            double strategyUtilizationPct
    ) {
        CompanyHeadquarters hq = cachedHeadquarters(company);
        CompanyHeadquartersTier tier = hq == null ? CompanyHeadquartersTier.LV1 : hq.getTier();
        List<CompanyOverseasBranch> rows = cachedBranches(company);
        Map<CompanyOverseasRegion, CompanyOverseasBranch> byRegion = new EnumMap<>(CompanyOverseasRegion.class);
        for (CompanyOverseasBranch row : rows) {
            byRegion.put(row.getRegion(), row);
        }
        // 레거시 세이브 읽기 전용 표시 폴백
        if (rows.isEmpty() && company.getGlobalBranchCount() > 0) {
            List<CompanyOverseasRegion> legacyOrder = List.of(
                    CompanyOverseasRegion.TOKYO, CompanyOverseasRegion.SILICON_VALLEY,
                    CompanyOverseasRegion.LONDON, CompanyOverseasRegion.SINGAPORE);
            for (int i = 0; i < Math.min(4, company.getGlobalBranchCount()); i++) {
                byRegion.put(legacyOrder.get(i), CompanyOverseasBranch.migratedOperating(company, legacyOrder.get(i)));
            }
        }

        int operatingCount = (int) byRegion.values().stream().filter(CompanyOverseasBranch::isOperating).count();
        int inProgressCount = (int) byRegion.values().stream().filter(CompanyOverseasBranch::isInProgress).count();
        long pendingInstallments = pendingMonthlyConstructionInstallments(company);

        // 본사 카드 + 직전 단계 대비 증분 ROI 진단 (공사 월분납금 포함 현금흐름 버퍼 체크)
        CompanyHeadquartersTier next = tier.next();
        boolean hqUnderConstruction = hq != null && hq.isUnderConstruction();
        boolean canUpgradeHq = false;
        String hqBlockReason = "";
        String roiTone = "neutral";
        String roiLabel = "최고 등급 달성";
        String roiDetail = "본사 사옥이 최종 단계(Lv.5)에 도달했습니다.";
        if (next != null) {
            boolean stageOk = company.getGrowthStage().ordinal() >= next.getRequiredStage().ordinal();
            boolean mrrOk = next != CompanyHeadquartersTier.LV5 || company.getMonthlyRecurringRevenue() >= LV5_REQUIRED_MRR;
            boolean affordable = company.getCorporateCash() >= next.upfrontPayment();
            canUpgradeHq = !company.isOperationsSuspended() && !hqUnderConstruction && stageOk && mrrOk && affordable;
            hqBlockReason = company.isOperationsSuspended() ? "운영중단 상태"
                    : hqUnderConstruction ? "증축 공사 진행 중"
                    : !stageOk ? next.getRequiredStage().getDisplayName() + " 단계부터 가능"
                    : !mrrOk ? "매달 구독 매출 " + moneyText.format(LV5_REQUIRED_MRR) + " 이상 필요"
                    : !affordable ? "착공금 부족 (" + moneyText.format(next.upfrontPayment()) + " 필요)"
                    : "";
            long incCloud = rawCloudCost * (next.getCloudDiscountPercent() - tier.getCloudDiscountPercent()) / 100L;
            long incPlatform = recentAvgRevenue * (next.getPlatformDiscountBps() - tier.getPlatformDiscountBps()) / 10_000L;
            long incOffice = rawEmployeePayroll * Math.max(0, tier.getOfficeBenefitPercent() - next.getOfficeBenefitPercent()) / 100L;
            long incMaint = next.getMonthlyMaintenanceCost() - tier.getMonthlyMaintenanceCost();
            long monthlyNetInc = incCloud + incPlatform + incOffice - incMaint;
            long bufferedMonthlyNeed = Math.addExact(essentialMonthlyCost, Math.addExact(pendingInstallments, next.monthlyInstallment()));
            boolean cashSafe = company.getCorporateCash() >= Math.addExact(next.upfrontPayment(), Math.multiplyExact(bufferedMonthlyNeed, 6L));
            if (monthlyNetInc <= 0L) {
                roiTone = "info";
                roiLabel = "운영효율 중심";
                roiDetail = "직접 비용 순절감 " + moneyText.format(monthlyNetInc) + "/월 · 이직방어·업무효율·B2B 단가 목적 투자";
            } else {
                long paybackMonths = Math.max(1L, Math.round(next.getUpgradeCost() / (double) monthlyNetInc));
                if (paybackMonths <= 24L && cashSafe) {
                    roiTone = "good";
                    roiLabel = "증축 추천 · 약 " + paybackMonths + "개월 회수";
                } else if (paybackMonths <= 36L) {
                    roiTone = "warn";
                    roiLabel = (cashSafe ? "중기 회수" : "현금 여력 확인") + " · 약 " + paybackMonths + "개월";
                } else {
                    roiTone = "neutral";
                    roiLabel = "시기상조 · 약 " + paybackMonths + "개월";
                }
                roiDetail = "직전 단계 대비 증분 순절감 월 +" + moneyText.format(monthlyNetInc)
                        + " (공사기간 제외 · 분납금 포함 6개월 버퍼 " + (cashSafe ? "충족" : "부족") + ")";
            }
        }
        long totalInvested = hq == null ? 0L : hq.getTotalInvestedCost();
        long cumSavings = hq == null ? 0L : hq.getCumulativeDirectSavings();
        double rawRecoveryPct = totalInvested <= 0L ? 0.0 : Math.min(999.0, Math.max(0.0, cumSavings * 100.0 / totalInvested));
        int recoveryPct = (int) Math.round(rawRecoveryPct);
        String recoveryPctText = rawRecoveryPct > 0.0 && rawRecoveryPct < 1.0
                ? String.format("%.1f%%", rawRecoveryPct)
                : recoveryPct + "%";

        HqCardView hqCard = new HqCardView(
                tier.getLevel(),
                tier.getDisplayName(),
                tier.getSummary(),
                tier.getImagePath(),
                hqUnderConstruction,
                hqUnderConstruction ? hq.getPendingTier().getDisplayName() : "",
                hqUnderConstruction ? hq.constructionProgressPercent() : 0,
                hqUnderConstruction ? hq.getConstructionMonthsRemaining() : 0,
                hqUnderConstruction ? moneyText.format(hq.getConstructionRemainingCost()) : "0원",
                hqUnderConstruction ? moneyText.format(hq.getMonthlyInstallment()) + "/월" : "0원/월",
                moneyText.format(tier.getMonthlyMaintenanceCost()) + "/월",
                moneyText.format(hq == null ? 0L : hq.getLastMonthDirectSavings()) + "/월",
                moneyText.format(cumSavings),
                moneyText.format(totalInvested),
                recoveryPct,
                recoveryPctText,
                next != null,
                next == null ? "" : next.getDisplayName(),
                next == null ? "" : next.getSummary(),
                next == null ? "" : next.getRequiredStage().getDisplayName(),
                next == null ? "" : moneyText.format(next.getUpgradeCost()),
                next == null ? "" : moneyText.format(next.upfrontPayment()),
                next == null ? "" : moneyText.format(next.monthlyInstallment()) + "/월",
                next == null ? 0 : next.getConstructionMonths(),
                next == null ? "" : moneyText.format(next.getMonthlyMaintenanceCost()) + "/월",
                canUpgradeHq,
                hqBlockReason,
                roiTone,
                roiLabel,
                roiDetail
        );

        // 해외 4대 거점 카드 (도쿄 · 실리콘밸리 · 런던 · 싱가포르 고정 2x2)
        List<BranchCardView> branchCards = new ArrayList<>();
        for (CompanyOverseasRegion r : CompanyOverseasRegion.values()) {
            CompanyOverseasBranch b = byRegion.get(r);
            boolean stageUnlocked = company.getGrowthStage().ordinal() >= r.getRequiredStage().ordinal();
            boolean operating = b != null && b.isOperating();
            boolean inProgress = b != null && b.isInProgress();
            boolean landReady = b != null && b.getStatus() == CompanyBranchStatus.LAND_READY;
            String statusCode = b == null ? "NOT_STARTED" : b.getStatus().name();
            String statusLabel = b == null ? "미진출" : (operating ? "운영 중 Lv." + b.getBranchLevel() : b.getStatus().getDisplayName());
            String progressDetail = b == null ? "협상 전"
                    : b.getStatus() == CompanyBranchStatus.NEGOTIATING ? "정부 협상 남은 기간 " + b.getNegotiationMonthsRemaining() + "개월"
                    : b.getStatus() == CompanyBranchStatus.LAND_READY ? "협상 타결 · 토지 매입 및 착공 대기"
                    : b.getStatus() == CompanyBranchStatus.CONSTRUCTING ? "사옥 건설 남은 기간 " + b.getConstructionMonthsRemaining() + "개월 (월 " + moneyText.format(b.getMonthlyInstallment()) + ")"
                    : (b.isLargePlot() ? "대형 복합 부지 · 운영 정상" : "표준 부지 · 운영 정상");

            boolean canStartNeg = b == null && !company.isOperationsSuspended()
                    && stageUnlocked && inProgressCount < MAX_CONCURRENT_BRANCH_PROJECTS
                    && company.getCorporateCash() >= r.dueDiligenceCost();
            String blockReason = company.isOperationsSuspended() ? "운영중단 상태"
                    : !stageUnlocked ? r.getRequiredStage().getDisplayName() + " 단계부터 진출 가능"
                    : inProgressCount >= MAX_CONCURRENT_BRANCH_PROJECTS ? "동시 진행 한도(" + MAX_CONCURRENT_BRANCH_PROJECTS + "곳) 도달"
                    : company.getCorporateCash() < r.dueDiligenceCost() ? "실사비 부족 (" + moneyText.format(r.dueDiligenceCost()) + ")"
                    : "";

            // 진출 적기 3중 신호등 (현금 6개월 버퍼 + 전략재무 <85% + 단계 충족)
            long safeBuffer = Math.multiplyExact(Math.addExact(essentialMonthlyCost, pendingInstallments), 6L);
            boolean cashReady = company.getCorporateCash() >= Math.addExact(r.dueDiligenceCost(), safeBuffer);
            boolean strategyReady = strategyUtilizationPct < 85.0;
            String readinessTone = operating ? "good"
                    : (stageUnlocked && cashReady && strategyReady ? "good" : (stageUnlocked ? "warn" : "neutral"));
            String readinessLabel = operating ? "정상 운영 중"
                    : !stageUnlocked ? r.getRequiredStage().getDisplayName() + " 필요"
                    : (cashReady && strategyReady ? "진출 적기" : (!strategyReady ? "전략재무 과부하 주의" : "여유 현금 확보 권장"));

            CompanyBranchNegotiationType pact = b != null ? b.getNegotiationType() : null;
            long stdLand = r.discountedLandCost(pact, false);
            long lrgLand = r.discountedLandCost(pact, true);
            long buildCost = r.constructionCost();
            long buildUpfront = buildCost * 40L / 100L;
            long buildMonthly = (buildCost - buildUpfront + r.getConstructionMonths() - 1) / r.getConstructionMonths();
            long techGrant = pact == CompanyBranchNegotiationType.TECH_COINVEST ? r.techPactGrantCost() : 0L;
            long stdTotalUpfront = Math.addExact(Math.addExact(stdLand, techGrant), buildUpfront);
            long lrgTotalUpfront = Math.addExact(Math.addExact(lrgLand, techGrant), buildUpfront);

            List<String> rivalsHere = rivalDynamicsService.rivalNamesInRegion(company, r);
            boolean hasRivalHere = !rivalsHere.isEmpty();
            String rivalLabel = hasRivalHere
                    ? "경쟁사 입주: " + String.join(" · ", rivalsHere) + (b == null ? " (협상 -1개월)" : "")
                    : (operating ? "선발 거점 운영 중" : "선점 가능 (최초 개소 브랜드 +3)");

            List<NegotiationOptionView> negOptions = new ArrayList<>();
            for (CompanyBranchNegotiationType opt : CompanyBranchNegotiationType.values()) {
                long optStdLand = r.discountedLandCost(opt, false);
                long optLrgLand = r.discountedLandCost(opt, true);
                int optNegMonths = hasRivalHere
                        ? Math.max(1, opt.getNegotiationMonths() - 1)
                        : opt.getNegotiationMonths();
                String negDurationTag = hasRivalHere
                        ? "협상 " + optNegMonths + "개월(후발 우대)"
                        : "협상 " + optNegMonths + "개월";
                String extra = switch (opt) {
                    case EMPLOYMENT_PACT -> "개소 후 24개월 공약비 표준 월 " + moneyText.format(r.employmentPactMonthlyFee(opt, false))
                            + " / 대형 월 " + moneyText.format(r.employmentPactMonthlyFee(opt, true)) + " · HR +6 · " + negDurationTag;
                    case TECH_COINVEST -> "착공 시 기금 " + moneyText.format(r.techPactGrantCost()) + " · AI/운영 각 +4 · " + r.getTechPactBonusSummary() + " · " + negDurationTag;
                    case INDEPENDENT -> "추가 공약비·부서 부담 없음 (" + negDurationTag + ")";
                };
                negOptions.add(new NegotiationOptionView(
                        opt.name(), opt.getDisplayName(), opt.getSummary(),
                        moneyText.format(r.dueDiligenceCost()),
                        moneyText.format(optStdLand),
                        moneyText.format(optLrgLand),
                        extra
                ));
            }

            long plotExpCost = r.plotExpansionCost(b == null ? null : b.getNegotiationType());
            boolean canExpandPlot = operating && b != null && !b.isLargePlot() && !company.isOperationsSuspended()
                    && company.getCorporateCash() >= plotExpCost;
            String plotExpandBlockReason = company.isOperationsSuspended() ? "운영중단 상태"
                    : company.getCorporateCash() < plotExpCost ? "현금 부족 (" + moneyText.format(plotExpCost) + " 필요)"
                    : "";
            boolean canBuildSlotOk = !company.isOperationsSuspended() && inProgressCount < MAX_CONCURRENT_BRANCH_PROJECTS;
            boolean canBuildStd = canBuildSlotOk && company.getCorporateCash() >= stdTotalUpfront;
            boolean canBuildLrg = canBuildSlotOk && company.getCorporateCash() >= lrgTotalUpfront;
            String landBuildBlockReason = company.isOperationsSuspended() ? "운영중단 상태에서는 착공할 수 없습니다."
                    : inProgressCount >= MAX_CONCURRENT_BRANCH_PROJECTS ? "동시 진행 한도(" + MAX_CONCURRENT_BRANCH_PROJECTS + "곳)에 도달해 착공 대기 중입니다."
                    : (!canBuildStd ? "법인 현금 부족 (표준 최소 " + moneyText.format(stdTotalUpfront) + " 필요)"
                    : (!canBuildLrg ? "대형 부지는 현금 부족 (" + moneyText.format(lrgTotalUpfront) + " 필요)" : ""));
            boolean upgrading = b != null && b.isUpgrading();
            int curLv = b == null ? 0 : b.getBranchLevel();
            boolean hasNextLv = operating && curLv < 3;
            int nextLv = hasNextLv ? curLv + 1 : 0;
            long nextLvCost = hasNextLv ? r.upgradeCost(nextLv) : 0L;
            long nextLvUpfront = nextLvCost * 40L / 100L;
            int nextLvMonths = hasNextLv ? r.upgradeMonths(nextLv) : 0;
            long nextLvMonthly = nextLvMonths > 0 ? (nextLvCost - nextLvUpfront + nextLvMonths - 1) / nextLvMonths : 0L;
            boolean nextLvStageOk = hasNextLv && company.getGrowthStage().ordinal() >= r.upgradeRequiredStage(nextLv).ordinal();
            boolean nextLvPlotOk = !hasNextLv || nextLv < 3 || (b != null && b.isLargePlot());
            boolean canStartUpgrade = hasNextLv && !upgrading && !company.isOperationsSuspended()
                    && nextLvStageOk && nextLvPlotOk && company.getCorporateCash() >= nextLvUpfront;
            String upBlockReason = !hasNextLv ? ""
                    : company.isOperationsSuspended() ? "운영중단 상태"
                    : upgrading ? "증축 공사 진행 중"
                    : !nextLvPlotOk ? "대형 복합 부지 확장 필요"
                    : !nextLvStageOk ? r.upgradeRequiredStage(nextLv).getDisplayName() + " 단계부터 가능"
                    : company.getCorporateCash() < nextLvUpfront ? "착공금 부족 (" + moneyText.format(nextLvUpfront) + ")"
                    : "";
            String upDetail = upgrading
                    ? "Lv." + b.getPendingUpgradeLevel() + " 증축 남은 기간 " + b.getUpgradeMonthsRemaining() + "개월 (월 " + moneyText.format(b.getUpgradeMonthlyInstallment()) + ")"
                    : "";

            branchCards.add(new BranchCardView(
                    r.name(), r.getCityName(), r.getRegionLabel(), r.getSpecialtyLabel(), r.getImagePath(),
                    statusCode, statusLabel, curLv,
                    operating, inProgress, landReady, b != null && b.isLargePlot(),
                    b == null ? 0 : b.progressPercent(), progressDetail,
                    pact == null ? "" : pact.getDisplayName(),
                    r.getRequiredStage().getDisplayName(), moneyText.format(r.getStandardTotalCost()), stageUnlocked, canStartNeg, blockReason,
                    readinessTone, readinessLabel,
                    moneyText.format(r.dueDiligenceCost()),
                    moneyText.format(stdLand),
                    moneyText.format(lrgLand),
                    moneyText.format(buildCost),
                    moneyText.format(buildUpfront),
                    moneyText.format(buildMonthly) + "/월",
                    r.getConstructionMonths(),
                    moneyText.format(operating ? r.monthlyOperatingCostForLevel(curLv) : r.getBaseMonthlyOperatingCost()) + "/월",
                    b != null && b.currentMonthlyEmploymentPactFee() > 0 ? moneyText.format(b.currentMonthlyEmploymentPactFee()) + "/월" : "없음",
                    b == null ? 0 : b.getEmploymentPactMonthsRemaining(),
                    r.levelEffectSummary(Math.max(1, curLv)),
                    r.getTechPactBonusSummary(),
                    techGrant,
                    moneyText.format(techGrant),
                    moneyText.format(stdTotalUpfront),
                    moneyText.format(lrgTotalUpfront),
                    canBuildStd,
                    canBuildLrg,
                    landBuildBlockReason,
                    canExpandPlot,
                    moneyText.format(plotExpCost),
                    plotExpandBlockReason,
                    upgrading,
                    upgrading ? b.upgradeProgressPercent() : 0,
                    upDetail,
                    hasNextLv,
                    nextLv,
                    hasNextLv ? r.levelEffectSummary(nextLv) : "",
                    moneyText.format(nextLvCost),
                    moneyText.format(nextLvUpfront),
                    moneyText.format(nextLvMonthly) + "/월",
                    nextLvMonths,
                    canStartUpgrade,
                    upBlockReason,
                    hasRivalHere,
                    rivalLabel,
                    negOptions
            ));
        }

        int totalCompPct = operatingRegions(company).stream().mapToInt(CompanyOverseasRegion::getCompBonusPct).sum();
        int totalGrowthPct = operatingRegions(company).stream().mapToInt(CompanyOverseasRegion::getGrowthBonusPct).sum();
        int totalCloudBps = cloudDiscountBps(company);
        int extraContracts = extraContractLimit(company);
        int b2bPriceBonus = tier.getB2bPriceBonusPercent();
        String extraContractSummary = (extraContracts > 0 && b2bPriceBonus > 0)
                ? "B2B 계약 +" + extraContracts + " · 단가 +" + b2bPriceBonus + "%"
                : (extraContracts > 0 ? "B2B 계약 +" + extraContracts
                : (b2bPriceBonus > 0 ? "B2B 단가 +" + b2bPriceBonus + "%" : "기본 한도"));
        Map<String, BranchCardView> branchByCode = new java.util.LinkedHashMap<>();
        for (BranchCardView bc : branchCards) {
            branchByCode.put(bc.regionCode(), bc);
        }
        return new HeadquartersPageView(
                tier.getLevel(),
                operatingCount,
                inProgressCount,
                moneyText.format(valuationAssetContribution(company)),
                totalCloudBps > 0 ? String.format("클라우드 -%.1f%%", totalCloudBps / 100.0) : "할인 없음",
                tier.getPlatformDiscountBps() > 0 ? String.format("플랫폼 -%.1f%%p", tier.getPlatformDiscountBps() / 100.0) : "기본 수수료",
                operatingCount > 0 ? "경쟁력 +" + Math.min(17, totalCompPct) + "% · 성장 +" + Math.min(14, totalGrowthPct) + "%" : "본사 단독 운영",
                extraContractSummary,
                toActiveEventView(company, hq),
                hqCard,
                branchCards,
                branchByCode,
                rivalDynamicsService.rivalBoard(company)
        );
    }

    private ActiveEventView toActiveEventView(PlayerCompany company, CompanyHeadquarters hq) {
        if (hq == null || !hq.hasActiveEvent()) {
            return null;
        }
        var specOpt = CompanyHeadquartersEventCatalog.find(hq.getActiveEventCode());
        if (specOpt.isEmpty()) {
            return null;
        }
        var s = specOpt.get();
        boolean suspended = company.isOperationsSuspended();
        boolean canA = !suspended && (s.choiceA().cashDelta() >= 0L || company.getCorporateCash() >= -s.choiceA().cashDelta());
        boolean canB = !suspended && (s.choiceB().cashDelta() >= 0L || company.getCorporateCash() >= -s.choiceB().cashDelta());
        String blockA = suspended ? "운영중단 상태"
                : (!canA ? "법인 현금 부족 (" + moneyText.format(-s.choiceA().cashDelta()) + " 필요)" : "");
        String blockB = suspended ? "운영중단 상태"
                : (!canB ? "법인 현금 부족 (" + moneyText.format(-s.choiceB().cashDelta()) + " 필요)" : "");
        return new ActiveEventView(
                hq.getActiveEventSeq(),
                s.code(), s.targetCode(), s.targetLabel(), s.secretaryKey(),
                s.title(), s.description(), s.dmPreview(),
                hq.getActiveEventMonthsRemaining(),
                s.choiceA().label(), s.choiceA().effectHint(), canA, blockA,
                s.choiceB().label(), s.choiceB().effectHint(), canB, blockB
        );
    }

    /** 기업 화면(view=company) 요약 패널용 SSOT 사옥·해외거점 현황 뷰. */
    @Transactional(readOnly = true)
    public CompanyDepartmentActionService.GlobalExpansionView globalExpansionSummaryView(PlayerCompany company) {
        CompanyHeadquartersTier tier = headquartersTier(company);
        List<CompanyOverseasRegion> openedRegions = operatingRegions(company);
        int opened = openedRegions.size();
        List<String> names = openedRegions.stream()
                .map(r -> r.getCityName() + " (" + r.getSpecialtyLabel() + ")")
                .toList();
        int totalCompPct = Math.min(17, openedRegions.stream().mapToInt(CompanyOverseasRegion::getCompBonusPct).sum());
        int totalGrowthPct = Math.min(14, openedRegions.stream().mapToInt(CompanyOverseasRegion::getGrowthBonusPct).sum());
        long fixedMonthly = monthlyFixedOperatingCost(company);
        String monthlyText = fixedMonthly > 0 ? moneyText.format(fixedMonthly) + "/월" : "0원/월";
        String bonusSummary = opened == 0
                ? "본사 " + tier.getDisplayName() + "(Lv." + tier.getLevel() + ") 단독 운영 중 · 월 고정비 " + monthlyText
                : String.format("본사 Lv.%d · 시장 경쟁력 +%d%% · 시장 성장률 +%d%% 영구 적용 · 월 사옥/거점 고정비 %s · 전략재무 업무량 +%d",
                        tier.getLevel(), totalCompPct, totalGrowthPct, monthlyText, extraStrategyFinanceWorkload(company));
        return new CompanyDepartmentActionService.GlobalExpansionView(
                opened, CompanyOverseasRegion.values().length, names, bonusSummary, monthlyText
        );
    }

    private CompanyHeadquarters cachedHeadquarters(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "companyHeadquarters",
                () -> hqRepository.findByCompany(company).orElse(null));
    }

    private List<CompanyOverseasBranch> cachedBranches(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "companyOverseasBranches",
                () -> branchRepository.findByCompanyOrderById(company));
    }
}
