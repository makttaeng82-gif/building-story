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
    public static final long LV5_REQUIRED_MRR = 1_500_000_000_000L; // 본사 Lv.5 개방 조건: 월 반복매출 1조 5,000억+

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyHeadquartersRepository hqRepository;
    private final CompanyOverseasBranchRepository branchRepository;
    private final CompanyCashLedgerService cashLedgerService;
    private final CompanyNewsService newsService;
    private final MoneyText moneyText;

    public CompanyHeadquartersService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyHeadquartersRepository hqRepository,
            CompanyOverseasBranchRepository branchRepository,
            CompanyCashLedgerService cashLedgerService,
            @org.springframework.context.annotation.Lazy CompanyNewsService newsService,
            MoneyText moneyText
    ) {
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.hqRepository = hqRepository;
        this.branchRepository = branchRepository;
        this.cashLedgerService = cashLedgerService;
        this.newsService = newsService;
        this.moneyText = moneyText;
    }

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
            HqCardView headquarters,
            List<BranchCardView> branches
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

    @Transactional(readOnly = true)
    public CompanyHeadquartersTier headquartersTier(PlayerCompany company) {
        if (company == null || company.getId() == null) {
            return CompanyHeadquartersTier.LV1;
        }
        CompanyHeadquarters hq = cachedHeadquarters(company);
        return hq == null ? CompanyHeadquartersTier.LV1 : hq.getTier();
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

    // ── 기업 정산 · 시장 · 인력 · EV · 계약 연동 집계 메서드 (SSOT) ──

    @Transactional(readOnly = true)
    public int cloudDiscountPercent(PlayerCompany company) {
        return headquartersTier(company).getCloudDiscountPercent();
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
        return headquartersTier(company).getContractLimitBonus();
    }

    @Transactional(readOnly = true)
    public double b2bPriceMultiplier(PlayerCompany company) {
        return 1.0 + headquartersTier(company).getB2bPriceBonusPercent() / 100.0;
    }

    @Transactional(readOnly = true)
    public double proTargetBonusRatio(PlayerCompany company) {
        return headquartersTier(company).getProTargetBonusBps() / 10_000.0;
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

    /** 현재 진행 중인 본사·해외지사 공사의 다음 달 분납금 합계 (현금흐름 버퍼 판정용). */
    @Transactional(readOnly = true)
    public long pendingMonthlyConstructionInstallments(PlayerCompany company) {
        CompanyHeadquarters hq = cachedHeadquarters(company);
        long total = hq != null ? hq.nextMonthInstallmentDue() : 0L;
        for (CompanyOverseasBranch b : cachedBranches(company)) {
            total = Math.addExact(total, b.nextMonthInstallmentDue());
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
        return operating * 12 + inProgress * 6;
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
            return new ActionResult(false, "월 반복매출(MRR) " + moneyText.format(LV5_REQUIRED_MRR) + " 이상부터 증축할 수 있습니다.");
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
        branchRepository.save(CompanyOverseasBranch.startNegotiation(company, region, pact));
        return new ActionResult(true, region.getCityName() + " " + pact.getDisplayName() + " 개시! ("
                + pact.getNegotiationMonths() + "개월 소요 · 실사비 " + moneyText.format(dueDiligence) + ")");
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
                        newsService.recordCustomCompanyNews(
                                company,
                                "hq-upgrade-lv" + doneTier.getLevel(),
                                CompanyNewsCategory.MARKET,
                                company.getCompanyName() + ", '" + doneTier.getDisplayName() + "' 완공 및 이전",
                                "본사 사옥이 " + doneTier.getDisplayName() + "(Lv." + doneTier.getLevel() + ")으로 업그레이드되었습니다. " + doneTier.getSummary(),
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
                            applyBranchOpeningBonusIfNeeded(company, branch);
                        }
                    }
                } else if (branch.isOperating()) {
                    branch.consumeMonthlyEmploymentPactFee();
                }
                if (branch.isOperating()) {
                    operatingCount++;
                }
            }
            branchRepository.saveAll(rows);
            company.syncGlobalBranchCount(operatingCount);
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
        company.applyDilemmaOutcome(bench, stab, sec, 0, eff, debt, brand, mkt);
        branch.markOpeningBonusApplied();
        newsService.recordCustomCompanyNews(
                company,
                "global-branch-" + r.name(),
                CompanyNewsCategory.MARKET,
                company.getCompanyName() + ", " + r.getCityName() + "(" + r.getRegionLabel() + ") 사옥 완공·개소",
                r.getCityName() + " 사옥이 완공되어 정식 가동에 들어갔습니다. 시장 경쟁력 +" + r.getCompBonusPct()
                        + "% · 시장 성장률 +" + r.getGrowthBonusPct() + "%가 영구 반영됩니다.",
                "글로벌 공시",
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
                    : !mrrOk ? "월 반복매출(MRR) " + moneyText.format(LV5_REQUIRED_MRR) + " 이상 필요"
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
        int recoveryPct = totalInvested <= 0L ? 0 : (int) Math.min(999L, Math.round(cumSavings * 100.0 / totalInvested));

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

            List<NegotiationOptionView> negOptions = new ArrayList<>();
            for (CompanyBranchNegotiationType opt : CompanyBranchNegotiationType.values()) {
                long optStdLand = r.discountedLandCost(opt, false);
                long optLrgLand = r.discountedLandCost(opt, true);
                String extra = switch (opt) {
                    case EMPLOYMENT_PACT -> "개소 후 24개월 공약비 표준 월 " + moneyText.format(r.employmentPactMonthlyFee(opt, false))
                            + " / 대형 월 " + moneyText.format(r.employmentPactMonthlyFee(opt, true)) + " · HR +6";
                    case TECH_COINVEST -> "착공 시 기금 " + moneyText.format(r.techPactGrantCost()) + " · AI/운영 각 +4 · " + r.getTechPactBonusSummary();
                    case INDEPENDENT -> "추가 공약비·부서 부담 없음 (협상 3개월)";
                };
                negOptions.add(new NegotiationOptionView(
                        opt.name(), opt.getDisplayName(), opt.getSummary(),
                        moneyText.format(r.dueDiligenceCost()),
                        moneyText.format(optStdLand),
                        moneyText.format(optLrgLand),
                        extra
                ));
            }

            branchCards.add(new BranchCardView(
                    r.name(), r.getCityName(), r.getRegionLabel(), r.getSpecialtyLabel(), r.getImagePath(),
                    statusCode, statusLabel, b == null ? 0 : b.getBranchLevel(),
                    operating, inProgress, landReady, b != null && b.isLargePlot(),
                    b == null ? 0 : b.progressPercent(), progressDetail,
                    pact == null ? "" : pact.getDisplayName(),
                    r.getRequiredStage().getDisplayName(), stageUnlocked, canStartNeg, blockReason,
                    readinessTone, readinessLabel,
                    moneyText.format(r.dueDiligenceCost()),
                    moneyText.format(stdLand),
                    moneyText.format(lrgLand),
                    moneyText.format(buildCost),
                    moneyText.format(buildUpfront),
                    moneyText.format(buildMonthly) + "/월",
                    r.getConstructionMonths(),
                    moneyText.format(r.getBaseMonthlyOperatingCost()) + "/월",
                    b != null && b.currentMonthlyEmploymentPactFee() > 0 ? moneyText.format(b.currentMonthlyEmploymentPactFee()) + "/월" : "없음",
                    b == null ? 0 : b.getEmploymentPactMonthsRemaining(),
                    "경쟁력 +" + r.getCompBonusPct() + "% · 성장률 +" + r.getGrowthBonusPct() + "% (영구) · 상장 공시 +120bp",
                    r.getTechPactBonusSummary(),
                    techGrant,
                    moneyText.format(techGrant),
                    moneyText.format(stdTotalUpfront),
                    moneyText.format(lrgTotalUpfront),
                    company.getCorporateCash() >= stdTotalUpfront,
                    company.getCorporateCash() >= lrgTotalUpfront,
                    negOptions
            ));
        }

        int totalCompPct = operatingRegions(company).stream().mapToInt(CompanyOverseasRegion::getCompBonusPct).sum();
        int totalGrowthPct = operatingRegions(company).stream().mapToInt(CompanyOverseasRegion::getGrowthBonusPct).sum();
        return new HeadquartersPageView(
                tier.getLevel(),
                operatingCount,
                inProgressCount,
                moneyText.format(valuationAssetContribution(company)),
                tier.getCloudDiscountPercent() > 0 ? "클라우드 -" + tier.getCloudDiscountPercent() + "%" : "할인 없음",
                tier.getPlatformDiscountBps() > 0 ? String.format("플랫폼 -%.1f%%p", tier.getPlatformDiscountBps() / 100.0) : "기본 수수료",
                operatingCount > 0 ? "경쟁력 +" + Math.min(17, totalCompPct) + "% · 성장 +" + Math.min(14, totalGrowthPct) + "%" : "본사 단독 운영",
                tier.getContractLimitBonus() > 0 ? "B2B 계약 +" + tier.getContractLimitBonus() + " · 단가 +" + tier.getB2bPriceBonusPercent() + "%" : "기본 한도",
                hqCard,
                branchCards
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
                opened, CompanyOverseasRegion.values().length, names, bonusSummary, monthlyText,
                false, "", "", "", "", "", "", "", ""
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
