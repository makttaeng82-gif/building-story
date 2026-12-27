package com.game.buildingstory.web;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.CompanyCoreEmployee;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyDevelopmentDirection;
import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.CompanyProductImprovementType;
import com.game.buildingstory.domain.CompanyDevelopmentBudgetPolicy;
import com.game.buildingstory.domain.CompanyMarketingBudgetPolicy;
import com.game.buildingstory.domain.CompanyComputeConstructionStatus;
import com.game.buildingstory.domain.CompanyCustomerContractStatus;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyLaunchEvent;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.PlayerCompanyService;
import com.game.buildingstory.service.CompanyNextStepService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.CompanySettlementService;
import com.game.buildingstory.service.CompanyWorkforceService;
import com.game.buildingstory.service.CompanyMarketService;
import com.game.buildingstory.service.CompanyInfrastructureService;
import com.game.buildingstory.service.CompanyProductProjectService;
import com.game.buildingstory.service.CompanyComputeConstructionService;
import com.game.buildingstory.service.CompanyShortTermProjectService;
import com.game.buildingstory.service.CompanyCustomerContractService;
import com.game.buildingstory.service.CompanyGrowthService;
import com.game.buildingstory.service.CompanyGuidance;
import com.game.buildingstory.service.CompanyGuidanceService;
import com.game.buildingstory.service.CompanyServiceIncidentService;
import com.game.buildingstory.service.CompanyDepartmentService;
import com.game.buildingstory.service.CompanySecretaryService;
import com.game.buildingstory.service.CompanyOrganizationService;
import com.game.buildingstory.service.CompanyFinanceService;
import com.game.buildingstory.service.CompanyIpoOverview;
import com.game.buildingstory.service.CompanyIpoPolicy;
import com.game.buildingstory.service.CompanyIpoRequirement;
import com.game.buildingstory.service.CompanyDepartmentActionService;
import com.game.buildingstory.service.CompanySecretaryAdvisorService;
import com.game.buildingstory.service.CompanyMajorWorkUsageService;
import com.game.buildingstory.service.CompanyPhoneService;
import com.game.buildingstory.service.CompanyReadCache;
import com.game.buildingstory.service.CompanyCashLedgerService;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.service.CompanyDilemmaService;
import com.game.buildingstory.service.CompanyRivalCardService;
import com.game.buildingstory.service.CompanyRivalDynamicsService;
import com.game.buildingstory.service.CompanyRivalInfoService;
import com.game.buildingstory.service.CompanyIpoService;
import com.game.buildingstory.service.CompanyFoundationEligibilityService;
import com.game.buildingstory.service.CompanyHeadquartersService;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.game.buildingstory.web.CompanyViewText.departmentKey;
import static com.game.buildingstory.web.CompanyViewText.formatPeople;
import static com.game.buildingstory.web.CompanyViewText.growthSpeedText;
import static com.game.buildingstory.web.CompanyViewText.progressPercent;
import static com.game.buildingstory.web.CompanyViewText.stabilityStatus;
import static com.game.buildingstory.web.CompanyViewText.stabilityTone;
import static com.game.buildingstory.web.CompanyViewText.technicalDebtStatus;
import static com.game.buildingstory.web.CompanyViewText.technicalDebtTone;

/** 기업 도메인이 완성되기 전까지 화면 검증용 데이터를 조립한다. */
@Component
public class CompanyPageModelAssembler {
    private final GameService gameService;
    private final PlayerCompanyService playerCompanyService;
    private final MoneyText moneyText;
    private final CompanyTutorialService companyTutorialService;
    private final CompanyNextStepService companyNextStepService;
    private final CompanySettlementService companySettlementService;
    private final CompanyWorkforceService companyWorkforceService;
    private final CompanyMarketService companyMarketService;
    private final CompanyInfrastructureService companyInfrastructureService;
    private final CompanyProductProjectService companyProductProjectService;
    private final CompanyComputeConstructionService companyComputeConstructionService;
    private final CompanyShortTermProjectService companyShortTermProjectService;
    private final CompanyCustomerContractService companyCustomerContractService;
    private final CompanyGrowthService companyGrowthService;
    private final CompanyServiceIncidentService companyServiceIncidentService;
    private final CompanyGuidanceService companyGuidanceService;
    private final CompanyReportingModelAssembler companyReportingModelAssembler;
    private final CompanyDepartmentService companyDepartmentService;
    private final CompanySecretaryService companySecretaryService;
    private final CompanyOrganizationService companyOrganizationService;
    private final CompanyFinanceService companyFinanceService;
    private final CompanyIpoService companyIpoService;
    private final CompanyDilemmaService companyDilemmaService;
    private final CompanyRivalCardService companyRivalCardService;
    private final CompanyRivalInfoService companyRivalInfoService;
    private final CompanyDepartmentActionService companyDepartmentActionService;
    private final CompanySecretaryAdvisorService companySecretaryAdvisorService;
    private final CompanyPhoneService companyPhoneService;
    private final CompanyCashLedgerService companyCashLedgerService;
    private final com.game.buildingstory.repo.CompanyCashTransactionRepository companyCashTransactionRepository;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final CompanyFoundationEligibilityService foundationEligibilityService;
    private final SecretaryDisplay secretaryDisplay;
    private final CompanyHeadquartersService companyHeadquartersService;
    private final CompanyClientBoardAssembler companyClientBoardAssembler;
    private final CompanyMajorWorkUsageService companyMajorWorkUsageService;

    public CompanyPageModelAssembler(
            GameService gameService,
            PlayerCompanyService playerCompanyService,
            MoneyText moneyText,
            CompanyTutorialService companyTutorialService,
            CompanyNextStepService companyNextStepService,
            CompanySettlementService companySettlementService,
            CompanyWorkforceService companyWorkforceService,
            CompanyMarketService companyMarketService,
            CompanyInfrastructureService companyInfrastructureService,
            CompanyProductProjectService companyProductProjectService,
            CompanyComputeConstructionService companyComputeConstructionService,
            CompanyShortTermProjectService companyShortTermProjectService,
            CompanyCustomerContractService companyCustomerContractService,
            CompanyGrowthService companyGrowthService,
            CompanyServiceIncidentService companyServiceIncidentService,
            CompanyGuidanceService companyGuidanceService,
            CompanyReportingModelAssembler companyReportingModelAssembler,
            CompanyDepartmentService companyDepartmentService,
            CompanySecretaryService companySecretaryService,
            CompanyOrganizationService companyOrganizationService,
            CompanyFinanceService companyFinanceService,
            CompanyIpoService companyIpoService,
            CompanyDilemmaService companyDilemmaService,
            CompanyRivalCardService companyRivalCardService,
            CompanyRivalInfoService companyRivalInfoService,
            CompanyDepartmentActionService companyDepartmentActionService,
            CompanySecretaryAdvisorService companySecretaryAdvisorService,
            CompanyPhoneService companyPhoneService,
            CompanyCashLedgerService companyCashLedgerService,
            com.game.buildingstory.repo.CompanyCashTransactionRepository companyCashTransactionRepository,
            OwnedSecretaryRepository ownedSecretaryRepository,
            CompanyFoundationEligibilityService foundationEligibilityService,
            SecretaryDisplay secretaryDisplay,
            CompanyHeadquartersService companyHeadquartersService,
            CompanyClientBoardAssembler companyClientBoardAssembler,
            CompanyMajorWorkUsageService companyMajorWorkUsageService
    ) {
        this.gameService = gameService;
        this.playerCompanyService = playerCompanyService;
        this.moneyText = moneyText;
        this.companyTutorialService = companyTutorialService;
        this.companyNextStepService = companyNextStepService;
        this.companySettlementService = companySettlementService;
        this.companyWorkforceService = companyWorkforceService;
        this.companyMarketService = companyMarketService;
        this.companyInfrastructureService = companyInfrastructureService;
        this.companyProductProjectService = companyProductProjectService;
        this.companyComputeConstructionService = companyComputeConstructionService;
        this.companyShortTermProjectService = companyShortTermProjectService;
        this.companyCustomerContractService = companyCustomerContractService;
        this.companyGrowthService = companyGrowthService;
        this.companyServiceIncidentService = companyServiceIncidentService;
        this.companyGuidanceService = companyGuidanceService;
        this.companyReportingModelAssembler = companyReportingModelAssembler;
        this.companyDepartmentService = companyDepartmentService;
        this.companySecretaryService = companySecretaryService;
        this.companyOrganizationService = companyOrganizationService;
        this.companyFinanceService = companyFinanceService;
        this.companyIpoService = companyIpoService;
        this.companyDilemmaService = companyDilemmaService;
        this.companyRivalCardService = companyRivalCardService;
        this.companyRivalInfoService = companyRivalInfoService;
        this.companyDepartmentActionService = companyDepartmentActionService;
        this.companySecretaryAdvisorService = companySecretaryAdvisorService;
        this.companyPhoneService = companyPhoneService;
        this.companyCashLedgerService = companyCashLedgerService;
        this.companyCashTransactionRepository = companyCashTransactionRepository;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.foundationEligibilityService = foundationEligibilityService;
        this.secretaryDisplay = secretaryDisplay;
        this.companyHeadquartersService = companyHeadquartersService;
        this.companyClientBoardAssembler = companyClientBoardAssembler;
        this.companyMajorWorkUsageService = companyMajorWorkUsageService;
    }

    public boolean hasEstablishedCompany(Player player) {
        return playerCompanyService.company(player).isPresent();
    }

    public boolean hasActiveHqEvent(PlayerCompany company) {
        return company != null && companyHeadquartersService.hasActiveEvent(company);
    }

    public void addHeadquartersPageAttributes(Player player, Model model) {
        var opt = playerCompanyService.company(player);
        if (opt.isEmpty()) {
            model.addAttribute("playerCompany", null);
            model.addAttribute("headquartersView", null);
            return;
        }
        PlayerCompany company = opt.get();
        try (var ignored = CompanyReadCache.openScope(player.getId(), company.getId())) {
            model.addAttribute("playerCompany", company);
            long rawCloudCost = companyInfrastructureService.rawMonthlyCloudCost(company);
            long recentAvgRevenue = companySettlementService.budgetSnapshot(company).platformCost() > 0L
                    ? Math.round(companySettlementService.budgetSnapshot(company).platformCost() * 10_000.0
                    / Math.max(1, company.getGrowthStage().getPlatformCostPercent() * 100
                    - companyHeadquartersService.platformDiscountBps(company)))
                    : company.getMonthlyRecurringRevenue();
            long rawEmployeePayroll = companyWorkforceService.rawEmployeePayroll(company);
            long essentialMonthlyCost = companySettlementService.essentialMonthlyCost(company, player);
            double strategyUtilPct = companyTutorialService.departments(company).stream()
                    .filter(d -> d.getDepartmentType() == CompanyDepartmentType.STRATEGY_FINANCE)
                    .mapToDouble(d -> companyWorkforceService.departmentLoad(company, d).utilizationPercent())
                    .findFirst().orElse(0.0);
            var hqView = companyHeadquartersService.headquartersView(
                    company, rawCloudCost, recentAvgRevenue, rawEmployeePayroll, essentialMonthlyCost, strategyUtilPct);
            model.addAttribute("headquartersView", hqView);
            model.addAttribute("companyOpening", CompanyOpeningView.of(company));
            model.addAttribute("companyTopMetrics", List.of(
                    metric("법인 현금", moneyText.format(company.getCorporateCash()),
                            company.isOperationsSuspended() ? "운영중단 상태" : "사옥 투자 가능 자금",
                            company.isOperationsSuspended() ? "danger" : ""),
                    metric("사옥 자산가치", hqView.totalAssetValueText(),
                            "본사 Lv." + hqView.hqLevel() + " · 해외 " + hqView.operatingBranchCount() + "/4", "good"),
                    metric("기업 단계", company.getGrowthStage().getDisplayName(),
                            hqView.globalMarketSummary(), "good")
            ));
        }
    }

    public void addCompanyPageAttributes(Player player, Model model) {
        var company = playerCompanyService.company(player);
        if (company.isPresent()) {
            addEstablishedCompanyAttributes(player, companyTutorialService.initializeCompany(player), model);
            return;
        }
        CompanyPreparationView preparation = preparation(player);
        model.addAttribute("companyPreparation", preparation);
        model.addAttribute("playerCompany", null);
        model.addAttribute("companyDashboard", previewDashboard(player));
        model.addAttribute("companyNews", List.of());
        model.addAttribute("companyManagementReports", List.of());
        model.addAttribute("companyFinancialForecast",
                CompanyFinancialForecastView.unavailable("기업 설립 후 전망을 제공합니다."));
        model.addAttribute("companyGrowthProgress", null);
        model.addAttribute("companyFinance", null);
        model.addAttribute("companyOverallUtilizationText", "최고 81% · 정상");
        model.addAttribute("companyOverallUtilizationTone", "");
        model.addAttribute("companyActiveMajorWorkCount", 4);
        model.addAttribute("companyMajorWorkSlotLimit", 6);
        model.addAttribute("companyDepartmentSlots", Map.of(
                "development", "0/1",
                "sales", "0/1",
                "operations", "0/1",
                "hr", "-",
                "finance", "-"
        ));
        model.addAttribute("companyTopMetrics", List.of(
                metric("최소 출자금", moneyText.format(preparation.minimumInvestment()), "개인 현금에서 이전", ""),
                metric("관리직원", preparation.propertyManagerCount() + " / 6명", "6개 도시 인계 필요", preparation.propertyManagerCount() >= 6 ? "good" : "warn"),
                metric("비서 성장", preparation.readySecretaryCount() + " / 6명", "숙련도·호감도 최대", preparation.readySecretaryCount() >= 6 ? "good" : "warn")
        ));
    }

    private void addEstablishedCompanyAttributes(Player player, PlayerCompany company, Model model) {
        try (var ignored = CompanyReadCache.openScope(player.getId(), company.getId())) {
            addEstablishedCompanyAttributesInScope(player, company, model);
        }
    }

    private void addEstablishedCompanyAttributesInScope(Player player, PlayerCompany company, Model model) {
        boolean operational = company.getTutorialStage().isOperational();
        var growthStage = operational
                ? companyGrowthService.stage(company) : null;
        model.addAttribute("companyPreparation", null);
        model.addAttribute("playerCompany", company);
        var secretaryOverview = operational ? companySecretaryService.overview(company) : null;
        model.addAttribute("companySecretaryOverview", secretaryOverview);
        model.addAttribute("companyTopMetrics", List.of(
                metric("법인 현금", moneyText.format(company.getCorporateCash()), "교육비 차감 완료", ""),
                metric("발행 지분", shareCountText(company.getIssuedShares()),
                        String.format("플레이어 %.1f%%", company.getPlayerOwnershipPercent()), "good"),
                metric("기업 단계", growthStage == null ? "설립 완료" : growthStage.getDisplayName(),
                        operational ? "제품 운영 중" : "상용화 준비",
                        operational ? "good" : "warn")
        ));
        model.addAttribute("companyEstablishedMonth", Math.max(1,
                (player.getElapsedDays() - company.getEstablishedElapsedDay()) / 30 + 1));
        var coreEmployees = companyTutorialService.coreEmployees(company);
        var departments = companyTutorialService.departments(company);
        model.addAttribute("companyCandidates", companyTutorialService.candidates());
        model.addAttribute("companyCoreEmployees", coreEmployees);
        model.addAttribute("companyDepartments", departments);
        model.addAttribute("companyDepartmentOpportunities",
                operational
                        ? companyDepartmentService.opportunities(company)
                        : List.of());
        model.addAttribute("companyMonthlyTutorialCost", companyTutorialService.monthlyCommercializationCost(company));
        model.addAttribute("companyFirstProduct", operational ? null : CompanyFirstProductView.of(company));
        model.addAttribute("companyLaunchScene",
                operational && model.getAttribute("companyLaunchEvent") instanceof CompanyLaunchEvent event
                        ? CompanyFirstProductView.LaunchScene.of(company, event) : null);
        var recentSettlements = operational ? companySettlementService.recentMonthlySettlements(company)
                : List.<com.game.buildingstory.domain.CompanyMonthlySettlement>of();
        var monthlySettlements = recentSettlements.size() <= 2 ? recentSettlements : recentSettlements.subList(0, 2);
        boolean hasEverMadeProfit = operational && companySettlementService.hasEverMadeOperatingProfit(company);
        long essentialMonthlyCost = companySettlementService.essentialMonthlyCost(company, player);
        long resumeRequiredTotal = company.getUnpaidSettlementAmount() + essentialMonthlyCost;
        long resumeShortfall = Math.max(0L, resumeRequiredTotal - company.getCorporateCash());
        long minFundingUnit = Math.max(1_000_000L, company.getPaidInCapital() / Math.max(1L, company.getIssuedShares()));
        long resumePrefill = resumeShortfall > 0 ? Math.max(resumeShortfall, minFundingUnit) : Math.max(10_000_000_000L, minFundingUnit);
        model.addAttribute("companyEssentialMonthlyCost", essentialMonthlyCost);
        model.addAttribute("companyResumeRequiredTotal", resumeRequiredTotal);
        model.addAttribute("companyResumeShortfall", resumeShortfall);
        model.addAttribute("companyResumePrefill", resumePrefill);
        var ipoOverview = operational ? companyIpoService.overview(company) : null;
        model.addAttribute("companyListingScene", ipoOverview != null && Boolean.TRUE.equals(model.getAttribute("companyListed"))
                ? CompanyListingSceneView.of(company, ipoOverview) : null);
        var agmSchedule = operational && ipoOverview != null && ipoOverview.isListed()
                ? companyDepartmentActionService.agmSchedule(company, player.getElapsedDays(), true)
                : null;
        CompanyDashboardView dashboard = operational
                ? liveDashboard(player, company, monthlySettlements, essentialMonthlyCost, agmSchedule)
                : previewDashboard(player);
        var financeView = operational
                ? companyFinanceService.view(company, essentialMonthlyCost)
                : null;
        model.addAttribute("companyDashboard", dashboard);
        model.addAttribute("companyDepartmentSlots",
                operational ? departmentSlotUsage(company) : Map.of());
        CompanyWorkSlotsView workSlots = operational ? workSlotsView(company) : null;
        model.addAttribute("companyWorkSlots", workSlots);
        model.addAttribute("companyExecutiveOffice",
                operational ? executiveOffice(player, company, dashboard, financeView, ipoOverview) : null);
        var workforceByKey = operational ? workforceViews(company, departments, coreEmployees) : Map.<String, CompanyWorkforceView>of();
        model.addAttribute("companyWorkforceByKey", workforceByKey);
        model.addAttribute("companyHrBoard",
                operational ? buildHrBoard(dashboard, workforceByKey) : List.of());
        model.addAttribute("companyMilestones",
                operational ? buildMilestones(company, hasEverMadeProfit, ipoOverview) : List.of());
        model.addAttribute("companySeriesFunding",
                operational ? companyFinanceService.seriesFundingView(company) : null);
        var hqTier = companyHeadquartersService.headquartersTier(company);
        model.addAttribute("companyHeadquarters", hqTier);
        model.addAttribute("companyGlobalExpansion",
                operational ? companyHeadquartersService.globalExpansionSummaryView(company) : null);
        model.addAttribute("companyAgm",
                agmSchedule != null
                        ? companyDepartmentActionService.annualGeneralMeetingView(company, agmSchedule, essentialMonthlyCost)
                        : null);
        model.addAttribute("companyCoreTalentByKey", operational
                ? coreTalentViews(company, player.getElapsedDays())
                : Map.of());
        model.addAttribute("companyDevelopmentBudgetPolicies", CompanyDevelopmentBudgetPolicy.values());
        model.addAttribute("companyMarketingBudgetPolicies", CompanyMarketingBudgetPolicy.values());
        model.addAttribute("companyBudget",
                operational ? companySettlementService.budgetSnapshot(company) : null);
        long quarterlyReportCount = operational ? companySettlementService.quarterlyReportCount(company) : 0;
        model.addAttribute("companyTutorialNotice", tutorialNotice(company, quarterlyReportCount));
        model.addAttribute("companyTutorialReportAction", quarterlyReportCount > 0);
        var companyOrganizationView = operational ? companyOrganizationService.view(company) : null;
        model.addAttribute("companyOrganization", companyOrganizationView);
        model.addAttribute("companyLatestSettlement", monthlySettlements.isEmpty() ? null : monthlySettlements.getFirst());
        model.addAttribute("companyQuarterlyReportCount", quarterlyReportCount);
        model.addAttribute("companyFinance",
                financeView);
        model.addAttribute("companyOwnership",
                operational ? companyFinanceService.ownershipView(company) : null);
        model.addAttribute("companyIpo",
                operational ? ipoView(company, ipoOverview) : null);
        model.addAttribute("companyListedActions",
                operational && ipoOverview != null && ipoOverview.isListed()
                        ? companyIpoService.listedCapitalActions(company)
                        : null);
        var activeDilemma = operational && !company.isOperationsSuspended()
                ? companyDilemmaService.activeView(company, essentialMonthlyCost).orElse(null)
                : null;
        model.addAttribute("companyDilemma", activeDilemma);
        model.addAttribute("companyRivalCard",
                operational ? companyRivalCardService.activeView(company, essentialMonthlyCost).orElse(null) : null);
        var rivals = operational ? companyRivalCardService.rivals(company) : List.<com.game.buildingstory.domain.CompanyCompetitor>of();
        var ourValue = operational ? companyRivalInfoService.ourValue(company) : null;
        model.addAttribute("companyRivalRace", operational ? CompanyRivalRaceView.from(company, rivals, ourValue) : null);
        model.addAttribute("companyAward", operational ? CompanyAwardView.from(company, rivals, player.getMonth()) : null);
        model.addAttribute("companyAwardScene", operational ? CompanyAwardView.scene(company) : null);
        model.addAttribute("companyRivalInfos", CompanyRivalInfoView.list(company, rivals, ourValue, moneyText,
                rival -> CompanyRivalDynamicsService.homeText(rival)));
        var deptActionsByKey = operational
                ? companyDepartmentActionService.viewsByDepartmentKey(
                        company, essentialMonthlyCost, ipoOverview != null && ipoOverview.isListed())
                : Map.<String, List<CompanyDepartmentActionService.DepartmentActionView>>of();
        model.addAttribute("companyDepartmentActionsByKey", deptActionsByKey);
        var externalEventResponses = operational
                ? companyDepartmentActionService.activeExternalEventResponses(company, essentialMonthlyCost)
                : List.<CompanyDepartmentActionService.ExternalEventResponseView>of();
        model.addAttribute("companyExternalEventResponses", externalEventResponses);
        companyReportingModelAssembler.addAttributes(company, player, operational, model);
        model.addAttribute("companyPerformanceAnalytics",
                operational ? CompanyPerformanceAnalyticsView.from(company, recentSettlements, moneyText)
                        : CompanyPerformanceAnalyticsView.empty());
        model.addAttribute("companyCashFlowSummary",
                operational ? buildCashFlowSummary(company, recentSettlements) : null);
        double cloudUtilPercent = 0.0;
        String cloudPlanName = company.getCloudPlanType().getDisplayName();
        CompanyInfrastructureService.InfrastructureSnapshot infrastructure = null;
        if (operational) {
            infrastructure = companyInfrastructureService.snapshot(company, player.getElapsedDays());
            cloudUtilPercent = infrastructure.utilizationPercent();
            var marketSnapshot = companyMarketService.snapshot(company);
            model.addAttribute("companyMarket", marketView(marketSnapshot));
            model.addAttribute("companyRivalComparison", buildRivalComparison(company, marketSnapshot));
            model.addAttribute("companyInfrastructure", infrastructureView(
                    company, infrastructure, player.getElapsedDays(), companyOrganizationView));
            model.addAttribute("companyProductProject", productProjectView(company, workSlots));
            model.addAttribute("companyShortTermProject", shortTermProjectView(company, workSlots));
            model.addAttribute("companyCustomerContract", customerContractView(company, infrastructure));
            model.addAttribute("companyContractCount", contractCountText(company));
            model.addAttribute("companyClientTarget", companyClientBoardAssembler.target(company));
            model.addAttribute("companyServiceIncident",
                    serviceIncidentView(company, infrastructure.utilizationPercent()));
            model.addAttribute("companyRecentProductResult", recentProductResult(company));
            model.addAttribute("companyRecentShortTermResult", recentShortTermResult(company));
            model.addAttribute("companyRecentContractResult", recentContractResult(company));
        }
        model.addAttribute("companyResumeRequiredAmount", Math.addExact(
                company.getUnpaidSettlementAmount(), essentialMonthlyCost));
        var activeIncidentOpt = operational
                ? companyServiceIncidentService.activeIncident(company)
                : java.util.Optional.<com.game.buildingstory.domain.CompanyServiceIncident>empty();
        model.addAttribute("companyHqPhoto", CompanyCrisisEventView.photoState(
                company,
                hqTier.getLevel(),
                hqTier.getDisplayName(),
                company.getActiveMajorWorkCount(),
                companyWorkforceService.companyMajorWorkSlotLimit(company),
                activeIncidentOpt
        ));
        Map<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> loadsByType = new java.util.EnumMap<>(CompanyDepartmentType.class);
        for (CompanyDepartment department : departments) {
            loadsByType.put(department.getDepartmentType(), companyWorkforceService.departmentLoad(company, department));
        }
        var highestLoad = loadsByType.entrySet().stream()
                .max(java.util.Comparator.comparingDouble(entry -> entry.getValue().utilizationPercent()));
        if (operational) {
            Map<String, com.game.buildingstory.domain.OwnedSecretary> secMap = new LinkedHashMap<>();
            CompanyReadCache.forPlayer(player.getId(), "ownedSecretaries",
                    () -> ownedSecretaryRepository.findByPlayerOrderById(player))
                    .forEach(s -> secMap.put(s.getSecretaryKey(), s));
            boolean opsBottlenecked = infrastructure.operationsBottlenecked();
            var guidance = companyGuidanceService.guide(company, infrastructure, departments, loadsByType,
                    essentialMonthlyCost, companyServiceIncidentService.activeIncident(company).isPresent(),
                    activeDilemma != null);
            model.addAttribute("companyGuidance", guidance);
            model.addAttribute("companyNextStep",
                    guidance.primary() == null ? companyNextStepService.nextStep(company) : null);
            var settlementResult = CompanySettlementResultView.from(company, recentSettlements, departments, moneyText);
            model.addAttribute("companySettlementResult", settlementResult);
            var latestForFlow = recentSettlements.isEmpty() ? null : recentSettlements.getFirst();
            List<com.game.buildingstory.domain.CompanyCashTransaction> settlementTxs = List.of();
            if (latestForFlow != null && latestForFlow.getSettlementStartTxId() != null && latestForFlow.getSettlementEndTxId() != null) {
                long startId = latestForFlow.getSettlementStartTxId();
                long endId = latestForFlow.getSettlementEndTxId();
                if (endId > startId) {
                    var cachedRecent = CompanyReadCache.forCompany(company.getId(), "recentCashTransactions",
                            () -> companyCashLedgerService.recentTransactions(company));
                    boolean covered = !cachedRecent.isEmpty()
                            && cachedRecent.getLast().getId() != null
                            && cachedRecent.getLast().getId() <= startId + 1;
                    settlementTxs = covered
                            ? cachedRecent.stream()
                                    .filter(tx -> tx.getId() != null && tx.getId() > startId && tx.getId() <= endId)
                                    .sorted(java.util.Comparator.comparingLong(com.game.buildingstory.domain.CompanyCashTransaction::getId))
                                    .toList()
                            : companyCashTransactionRepository
                                    .findByCompanyAndIdGreaterThanAndIdLessThanEqualOrderByIdAsc(company, startId, endId);
                }
            } else if (latestForFlow != null) {
                // 옛 세이브(tx 범위 미기록): 이미 캐시된 최근 장부(20건)에서 같은 periodIndex의 정산 당일 거래만 추출 (추가 SQL 0건)
                var cachedRecent = CompanyReadCache.forCompany(company.getId(), "recentCashTransactions",
                        () -> companyCashLedgerService.recentTransactions(company));
                var samePeriod = cachedRecent.stream()
                        .filter(tx -> tx.getPeriodIndex() == latestForFlow.getPeriodIndex())
                        .toList();
                Integer revDay = samePeriod.stream()
                        .filter(tx -> ("monthly:" + latestForFlow.getPeriodIndex() + ":revenue").equals(tx.getEventKey()))
                        .map(com.game.buildingstory.domain.CompanyCashTransaction::getElapsedDay)
                        .findFirst().orElse(null);
                if (revDay != null) {
                    settlementTxs = samePeriod.stream()
                            .filter(tx -> tx.getElapsedDay() == revDay)
                            .sorted(java.util.Comparator.comparingLong(com.game.buildingstory.domain.CompanyCashTransaction::getId))
                            .toList();
                }
            }
            int hqLevel = hqTier.getLevel();
            // 이번 버전 전에 끝난 정산(postMonthlyCash 없음)은 정산 직후 자동 지출을 알 수 없어 재생하지 않는다.
            var settlementFlow = (latestForFlow != null && latestForFlow.getPostMonthlyCash() != null)
                    ? CompanySettlementFlowView.from(latestForFlow, settlementTxs, company.getCompanyName(), hqLevel, moneyText)
                    : null;
            model.addAttribute("companySettlementFlowJson", settlementFlow == null ? "" : settlementFlow.toJson());
            var recordEvent = com.game.buildingstory.service.CompanyRecordService.viewFor(company, latestForFlow, moneyText);
            model.addAttribute("companyRecordEventJson", recordEvent == null ? "" : recordEvent.toJson());
            var opsProfile = secMap.containsKey("secretary-1") ? secretaryDisplay.profile(player, "secretary-1") : null;
            var crisisScenes = CompanyCrisisEventView.scenesFor(
                    player, company, hqLevel, activeIncidentOpt, secMap,
                    opsProfile == null ? "" : opsProfile.name(),
                    opsProfile == null ? "" : opsProfile.imagePath(),
                    moneyText);
            model.addAttribute("companyCrisisEventsJson", CompanyCrisisEventView.toJson(crisisScenes));
            model.addAttribute("companyOpening", CompanyOpeningView.of(company));
            model.addAttribute("companyPromotion", company.getUnseenPromotionStage() == null ? null
                    : CompanyPromotionView.of(company.getUnseenPromotionStage(),
                            companyCustomerContractService.nextContractStep(company), settlementResult));
            model.addAttribute("companyGrowthProgress", growthProgress(company, guidance.flow()));
            var advisorCtx = new CompanySecretaryAdvisorService.Context(
                    company,
                    player.getElapsedDays(),
                    departments,
                    loadsByType,
                    coreEmployees,
                    secMap,
                    agmSchedule,
                    financeView,
                    activeDilemma != null,
                    secretaryOverview != null && secretaryOverview.chiefResidenceActive(),
                    cloudUtilPercent,
                    cloudPlanName,
                    opsBottlenecked,
                    essentialMonthlyCost,
                    guidance.flow()
            );
            Map<String, List<CompanySecretaryAdvisorService.SecretaryBubble>> bubblesByKey = new LinkedHashMap<>();
            Map<String, CompanySecretaryAdvisorService.SecretaryTalkPrompt> talkByKey = new LinkedHashMap<>();
            for (String k : List.of("executive-office", "executive", "development", "sales", "operations", "hr", "finance",
                    "core-product", "projects", "contracts", "compute")) {
                bubblesByKey.put(k, companySecretaryAdvisorService.bubblesForKey(k, advisorCtx));
                talkByKey.put(k, companySecretaryAdvisorService.talkPromptForKey(k, advisorCtx));
            }
            model.addAttribute("companySecretaryBubblesByKey", bubblesByKey);
            model.addAttribute("companySecretaryTalkByKey", talkByKey);
            var boardDigest = companySecretaryAdvisorService.boardDigestView(advisorCtx);
            model.addAttribute("companyBoardDigest", boardDigest);
            model.addAttribute("companyDecisions", company.isOperationsSuspended() ? CompanyDecisionView.suspended()
                    : CompanyDecisionView.of(dashboard.decisions(), guidance, activeDilemma,
                            (CompanyDilemmaService.DilemmaView) model.getAttribute("companyRivalCard"), externalEventResponses,
                            boardDigest.mediation(), secretaryOverview.unpaidCount(),
                            (CompanyCustomerContractService.ContractStep) model.getAttribute("companyNextStep"),
                            companyServiceIncidentService.activeIncident(company)
                                    .map(incident -> "장애를 복구하는 중입니다 · " + incident.progressPercent() + "%").orElse(""), player.getElapsedDays()));
            // CEO 결재 데스크 집계 (추가 SQL 0건 — 이미 로드된 리스트/맵 재사용)
            int deskIssueCount = (int) externalEventResponses.stream()
                    .filter(CompanyDepartmentActionService.ExternalEventResponseView::available)
                    .count();
            int deskConflictCount = (boardDigest != null && boardDigest.mediation() != null && boardDigest.mediation().available()) ? 1 : 0;
            java.util.Map<String, Boolean> deptAutoByKey = new java.util.HashMap<>();
            for (var dept : departments) {
                String dk = switch (dept.getDepartmentType()) {
                    case AI_DEVELOPMENT -> "development";
                    case SALES_MARKETING -> "sales";
                    case SERVICE_OPERATIONS -> "operations";
                    case HR_ORGANIZATION -> "hr";
                    case STRATEGY_FINANCE -> "finance";
                };
                deptAutoByKey.put(dk, dept.isAutonomousMode());
            }
            java.util.Set<String> launchedDeptKeys = deptAutoByKey.keySet();
            List<Map<String, Object>> deskDeptActions = new java.util.ArrayList<>();
            Map<String, String> deptLabels = Map.of(
                    "development", "AI개발팀",
                    "sales", "영업마케팅팀",
                    "operations", "서비스운영팀",
                    "hr", "인사조직팀",
                    "finance", "전략재무팀"
            );
            // 정산이 쓰는 총지출과 같다: 영업비 + 세금 + 회사채 이자와 원금
            long latestOutflow = recentSettlements == null || recentSettlements.isEmpty() ? 0L
                    : recentSettlements.getFirst().getTotalRevenue() - recentSettlements.getFirst().getOperatingProfit()
                            + recentSettlements.getFirst().getCorporateTax() + recentSettlements.getFirst().getFinancingCost()
                            + recentSettlements.getFirst().getDebtPrincipalPayment();
            long autoSafetyBase = Math.max(essentialMonthlyCost, latestOutflow);
            long autoSafetyCash = Math.multiplyExact(Math.max(10_000_000_000L, autoSafetyBase), 3L);
            // 비서는 업무비를 내고도 남겨 둘 현금이 지켜질 때만 실행한다. 업무비는 최소 1억원이다.
            long autoSpendable = company.getCorporateCash() - autoSafetyCash;
            boolean secretaryUnpaid = secretaryOverview.unpaidCount() > 0;
            boolean autoCashReady = autoSpendable >= 100_000_000L && !company.isOperationsSuspended();
            model.addAttribute("companyDelegation", delegation(player, company, departments, deptActionsByKey, coreEmployees,
                    secMap, secretaryUnpaid, autoCashReady, essentialMonthlyCost, autoSafetyCash,
                    ipoOverview != null && ipoOverview.isListed(), moneyText.format(autoSafetyCash),
                    moneyText.format(Math.max(0L, autoSpendable))));

            long autoEnabled = deptAutoByKey.values().stream().filter(Boolean.TRUE::equals).count();
            String autoSummaryText;
            String autoSummaryTone;
            if (autoEnabled == 0) {
                autoSummaryText = "모든 부서의 월간 업무를 대표가 직접 합니다. [비서에게 맡기기]에서 부서마다 맡길 수 있습니다.";
                autoSummaryTone = "muted";
            } else if (secretaryUnpaid && !company.isOperationsSuspended()) {
                autoSummaryText = "비서 월급이 밀려 맡긴 업무를 쉽니다. 월급을 줄 때까지 부서 업무는 여기서 직접 하세요.";
                autoSummaryTone = "warn";
            } else if (!autoCashReady) {
                autoSummaryText = company.isOperationsSuspended() ? "회사 운영이 멈춰 비서에게 맡긴 업무도 쉽니다."
                        : "비서에게 맡긴 업무는 현금이 " + moneyText.format(100_000_000L - autoSpendable)
                        + " 부족해 이번 정산에 쉽니다. 급한 업무는 여기서 직접 하세요.";
                autoSummaryTone = "warn";
            } else {
                autoSummaryText = "맡긴 " + autoEnabled + "부서 가운데 급한 순으로 2건까지, 남겨 둘 현금이 지켜지면 다음 1일에 비서가 합니다. 이번 달 업무는 여기서 직접 할 수 있습니다.";
                autoSummaryTone = "good";
            }
            model.addAttribute("companyDeskAutonomousSummary", Map.of("text", autoSummaryText, "tone", autoSummaryTone));

            int deskActionAvailCount = 0;
            int deskActionDeptAvailCount = 0;
            for (String dk : List.of("development", "sales", "operations", "hr", "finance")) {
                if (!launchedDeptKeys.contains(dk)) continue;
                boolean deptHasAvailable = false;
                boolean isAuto = !secretaryUnpaid && Boolean.TRUE.equals(deptAutoByKey.get(dk));
                for (var act : deptActionsByKey.getOrDefault(dk, List.of())) {
                    if (act.available()) {
                        deskActionAvailCount++;
                        deptHasAvailable = true;
                    }
                    String statusTag;
                    String statusTone = "";
                    if (act.completedThisMonth()) {
                        statusTag = "이번 달 완료";
                    } else if (act.available()) {
                        if (isAuto) {
                            if (!autoCashReady) {
                                statusTag = "맡긴 업무 보류(현금 부족) · 직접 가능";
                                statusTone = "is-auto-hold";
                            } else {
                                statusTag = "비서가 맡은 부서 · 직접 가능";
                                statusTone = "is-auto-ready";
                            }
                        } else {
                            statusTag = "실행 가능";
                        }
                    } else {
                        statusTag = act.statusText() != null && act.statusText().contains("현금") ? "현금 부족"
                                : (act.statusText() != null && (act.statusText().contains("85") || act.statusText().contains("상한") || act.statusText().contains("최대")) ? "한도 도달"
                                : (act.statusText() != null && !act.statusText().isBlank() ? act.statusText() : "실행 불가"));
                    }
                    deskDeptActions.add(Map.of(
                            "deptKey", dk,
                            "deptLabel", deptLabels.getOrDefault(dk, dk),
                            "autonomous", isAuto,
                            "statusTag", statusTag,
                            "statusTone", statusTone,
                            "action", act
                    ));
                }
                if (deptHasAvailable) deskActionDeptAvailCount++;
            }
            model.addAttribute("companyDeskDeptActions", deskDeptActions);
            model.addAttribute("companyDeskCounts", Map.of(
                    "issues", deskIssueCount,
                    "conflict", deskConflictCount,
                    "actions", deskActionAvailCount,
                    "actionDepts", deskActionDeptAvailCount,
                    "launchedDepts", launchedDeptKeys.size(),
                    "total", deskIssueCount + deskConflictCount + deskActionDeptAvailCount
            ));
            int precomputedMaxHire = Math.min(
                    companyWorkforceService.remainingMonthlyHireLimit(company),
                    companyWorkforceService.remainingOrganizationSlots(company));
            model.addAttribute("_phoneCompanyCtx", advisorCtx);
            model.addAttribute("_phoneCompanyMaxHire", precomputedMaxHire);
            model.addAttribute("companyDecisionRetro", buildDecisionRetro(
                    company, recentSettlements, externalEventResponses, infrastructure));
        } else {
            model.addAttribute("companySecretaryBubblesByKey", Map.of());
            model.addAttribute("companySecretaryTalkByKey", Map.of());
            model.addAttribute("companyBoardDigest", null);
            model.addAttribute("companyDeskDeptActions", List.of());
            model.addAttribute("companyDeskCounts", Map.of("issues", 0, "conflict", 0, "actions", 0, "actionDepts", 0, "launchedDepts", 0, "total", 0));
            model.addAttribute("companyDecisionRetro", List.of());
        }
        model.addAttribute("companyOverallUtilizationText", highestLoad
                .map(entry -> entry.getKey().displayName() + " " + Math.round(entry.getValue().utilizationPercent()) + "%")
                .orElse("업무량 없음"));
        model.addAttribute("companyOverallUtilizationTone", highestLoad
                .map(entry -> entry.getValue().tone())
                .orElse("muted"));
        model.addAttribute("companyActiveMajorWorkCount", company.getActiveMajorWorkCount());
        model.addAttribute("companyMajorWorkSlotLimit", companyWorkforceService.companyMajorWorkSlotLimit(company));
    }

    record PhoneCompanyBundle(
            CompanySecretaryAdvisorService.Context ctx,
            int maxHire,
            long essentialMonthlyCost
    ) {}

    /** 비기업 뷰(부동산·주식)에서도 기업 뷰와 동일한 대기 결재·재무 요약·런웨이 필수비를 계산한다 (CompanyReadCache 적용). */
    PhoneCompanyBundle lightweightPhoneBundle(Player player) {
        var opt = playerCompanyService.company(player);
        if (opt.isEmpty() || !opt.get().getTutorialStage().isOperational()) {
            return null;
        }
        var c = opt.get();
        try (var ignored = CompanyReadCache.openScope(player.getId(), c.getId())) {
            var departments = companyTutorialService.departments(c);
            var coreEmployees = companyTutorialService.coreEmployees(c);
            Map<com.game.buildingstory.domain.CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> loadsByType = new LinkedHashMap<>();
            for (var department : departments) {
                loadsByType.put(department.getDepartmentType(), companyWorkforceService.departmentLoad(c, department));
            }
            long essentialMonthlyCost = companySettlementService.essentialMonthlyCost(c, player);
            var ipoOverview = companyIpoService.overview(c);
            var agmSchedule = ipoOverview != null && ipoOverview.isListed()
                    ? companyDepartmentActionService.agmSchedule(c, player.getElapsedDays(), true)
                    : null;
            var financeView = companyFinanceService.view(c, essentialMonthlyCost);
            boolean hasActiveDilemma = !c.isOperationsSuspended()
                    && companyDilemmaService.activeView(c, essentialMonthlyCost).isPresent();
            int maxHire = Math.min(
                    companyWorkforceService.remainingMonthlyHireLimit(c),
                    companyWorkforceService.remainingOrganizationSlots(c));
            var infra = companyInfrastructureService.snapshot(c, player.getElapsedDays());
            boolean opsBottlenecked = infra.operationsBottlenecked();
            var ctx = new CompanySecretaryAdvisorService.Context(
                    c, player.getElapsedDays(), departments, loadsByType, coreEmployees, Map.of(),
                    agmSchedule, financeView, hasActiveDilemma, false,
                    infra.utilizationPercent(), c.getCloudPlanType().getDisplayName(),
                    opsBottlenecked, essentialMonthlyCost, companyGuidanceService.flow(c, infra)
            );
            return new PhoneCompanyBundle(ctx, maxHire, essentialMonthlyCost);
        }
    }

    private String shareCountText(long shares) {
        if (shares % 10_000 == 0) {
            return String.format("%,d만주", shares / 10_000);
        }
        return String.format("%,d주", shares);
    }

    private CompanyIpoView ipoView(PlayerCompany company, CompanyIpoOverview overview) {
        var requirements = new java.util.ArrayList<>(overview.qualification().checks().stream()
                .map(check -> new CompanyIpoRequirementView(
                        requirementLabel(check.requirement()),
                        requirementValue(check.requirement(), check.currentValue()),
                        requirementTarget(check.requirement(), check.requiredValue()),
                        check.met(),
                        requirementGuidance(check),
                        requirementActionTarget(check),
                        requirementActionLabel(check)
                ))
                .toList());
        if (!overview.hasApplication()) {
            boolean prereqMet = overview.strategyFinanceAvailable();
            int activeSlots = company.getActiveMajorWorkCount();
            int maxSlots = companyWorkforceService.companyMajorWorkSlotLimit(company);
            String capCurrent = !prereqMet ? "판정 전" : (overview.workCapacityAvailable() ? "충족" : "부족");
            String capTarget = !prereqMet
                    ? "전략재무팀 출범·전문성 확보 후 판정"
                    : "회사 전체 슬롯 " + activeSlots + "/" + maxSlots
                            + " · 전략재무팀 슬롯 " + departmentSlotUsage(company).getOrDefault("finance", "-");
            String capGuidance = !prereqMet
                    ? "전략재무팀을 출범하고 전문성을 확보하면 슬롯을 판정합니다."
                    : (overview.workCapacityAvailable() ? ""
                    : activeSlots >= maxSlots ? workSlotsView(company).shortageText(1)
                    : "진행 중인 주요 업무 완료 후 신청 가능합니다.");
            String capActionTarget = !prereqMet ? "department:STRATEGY_FINANCE" : "work-queue";
            String capActionLabel = !prereqMet ? "부서 출범 확인" : (overview.workCapacityAvailable() ? "" : "진행 업무 확인");
            requirements.add(new CompanyIpoRequirementView(
                    "IPO 업무 여력",
                    capCurrent,
                    capTarget,
                    prereqMet && overview.workCapacityAvailable(),
                    capGuidance,
                    capActionTarget,
                    capActionLabel
            ));
        }
        var options = overview.offerOptions().stream()
                .map(option -> new CompanyIpoOfferView(
                        option.percent(),
                        String.format(java.util.Locale.ROOT, "%,d원", option.offerPrice()),
                        moneyText.formatKoreanExact(option.proceeds()),
                        String.format("%.1f%%", option.playerOwnershipPercent()),
                        option.newShares(),
                        option.preservesMinimumOwnership()
                ))
                .toList();
        boolean canApply = !overview.hasApplication()
                && overview.qualification().canApply()
                && overview.workCapacityAvailable()
                && company.getCorporateCash() >= CompanyIpoPolicy.PREPARATION_COST
                && !company.isOperationsSuspended();
        return new CompanyIpoView(
                ipoStatusLabel(overview),
                ipoStatusTone(overview),
                requirements,
                options,
                overview.selectedOfferPercent(),
                overview.preparationMonthsCompleted(),
                CompanyIpoPolicy.PREPARATION_MONTHS,
                moneyText.format(overview.preparationCost()),
                canApply,
                overview.isPreparing() || overview.isReady(),
                overview.isReady() && overview.qualification().canApply(),
                overview.isListed(),
                String.format(java.util.Locale.ROOT, "%,d원", overview.confirmedOfferPrice()),
                moneyText.formatKoreanExact(overview.confirmedProceeds()),
                String.format("%.1f%%", company.getPlayerOwnershipPercent())
        );
    }

    private String requirementGuidance(com.game.buildingstory.service.CompanyIpoQualification.RequirementCheck check) {
        if (check.met()) return "";
        long gap = Math.max(0L, check.requiredValue() - check.currentValue());
        return switch (check.requirement()) {
            case STRATEGY_FINANCE -> check.currentValue() <= 0
                    ? "전략재무팀 출범 및 인력 배치·교육 필요"
                    : "전문성 " + gap + " 부족 · 채용·교육으로 보강";
            case GROWTH_STAGE -> "구독 매출·유료 이용자 확대로 성장단계 승급 필요";
            case REPORT_HISTORY -> gap + "분기 추가 결산 필요";
            case RECURRING_REVENUE -> "매달 구독 매출 " + moneyText.format(gap) + " 부족 · 제품·영업 확대";
            case PAID_USERS -> String.format("유료 이용자 %,d명 부족 · 마케팅·계약 확대", gap);
            case BENCHMARK -> "벤치마크 " + gap + "점 부족 · AI개발·제품 개선";
            case EQUITY_VALUE -> "기업가치 " + moneyText.format(gap) + " 부족 · 매출·수익 개선 필요";
            case PROFITABILITY -> "최근 분기 영업이익 흑자 전환 필요";
            case FINANCIAL_HEALTH -> "법인현금·재무 건전성 확보 필요";
            case NO_CRITICAL_INCIDENT -> "진행 중인 긴급 장애 해결 후 신청 가능";
            case NO_EXISTING_LISTING -> "이미 상장 진행 또는 완료 상태";
        };
    }

    private String requirementActionTarget(com.game.buildingstory.service.CompanyIpoQualification.RequirementCheck check) {
        if (check.met()) return "";
        return switch (check.requirement()) {
            case STRATEGY_FINANCE -> check.currentValue() <= 0 ? "department:STRATEGY_FINANCE" : "finance";
            case GROWTH_STAGE, RECURRING_REVENUE, PAID_USERS, BENCHMARK, EQUITY_VALUE -> "core-product";
            case PROFITABILITY, FINANCIAL_HEALTH -> "finance";
            case NO_CRITICAL_INCIDENT -> "core-product:incident";
            default -> "";
        };
    }

    private String requirementActionLabel(com.game.buildingstory.service.CompanyIpoQualification.RequirementCheck check) {
        if (check.met()) return "";
        return switch (check.requirement()) {
            case STRATEGY_FINANCE -> check.currentValue() <= 0 ? "부서 출범" : "채용·교육";
            case GROWTH_STAGE, RECURRING_REVENUE, PAID_USERS, BENCHMARK, EQUITY_VALUE -> "제품·매출 확인";
            case PROFITABILITY, FINANCIAL_HEALTH -> "재무 관리";
            case NO_CRITICAL_INCIDENT -> "장애 대응";
            default -> "";
        };
    }

    private String ipoStatusLabel(CompanyIpoOverview overview) {
        if (overview.isListed()) return "상장 완료";
        if (overview.isReady()) return overview.qualification().canApply() ? "상장 확정 가능" : "최종 재심사 대기";
        if (overview.isPreparing()) return "상장 준비 중";
        if (overview.status() != null) return "신청 취소";
        return "신청 전";
    }

    private String ipoStatusTone(CompanyIpoOverview overview) {
        if (overview.isListed() || overview.isReady()) return "good";
        if (overview.isPreparing()) return "warn";
        return "";
    }

    private String requirementLabel(CompanyIpoRequirement requirement) {
        return switch (requirement) {
            case NO_EXISTING_LISTING -> "기존 IPO 없음";
            case GROWTH_STAGE -> "기업 단계";
            case REPORT_HISTORY -> "분기보고 이력";
            case PROFITABILITY -> "연속 흑자";
            case RECURRING_REVENUE -> "매달 구독 매출";
            case PAID_USERS -> "유료 이용자";
            case BENCHMARK -> "AI 벤치마크";
            case EQUITY_VALUE -> "기업가치";
            case STRATEGY_FINANCE -> "전략재무 전문성";
            case FINANCIAL_HEALTH -> "재무 건전성";
            case NO_CRITICAL_INCIDENT -> "치명 장애 없음";
        };
    }

    private String requirementValue(CompanyIpoRequirement requirement, long value) {
        return switch (requirement) {
            case NO_EXISTING_LISTING, FINANCIAL_HEALTH, NO_CRITICAL_INCIDENT -> value > 0 ? "충족" : "미충족";
            case GROWTH_STAGE -> CompanyGrowthStage.values()[(int) Math.max(0,
                    Math.min(value, CompanyGrowthStage.values().length - 1))].getDisplayName();
            case REPORT_HISTORY, PROFITABILITY -> value + "개 분기";
            case RECURRING_REVENUE, EQUITY_VALUE -> moneyText.format(value);
            case PAID_USERS -> formatPeople(value);
            case BENCHMARK -> value + "점";
            case STRATEGY_FINANCE -> value + "점";
        };
    }

    private String requirementTarget(CompanyIpoRequirement requirement, long value) {
        return switch (requirement) {
            case NO_EXISTING_LISTING, FINANCIAL_HEALTH, NO_CRITICAL_INCIDENT -> "필수";
            case GROWTH_STAGE -> CompanyGrowthStage.values()[(int) value].getDisplayName() + " 이상";
            default -> requirementValue(requirement, value) + " 이상";
        };
    }

    public record CompanyIpoView(
            String status,
            String tone,
            List<CompanyIpoRequirementView> requirements,
            List<CompanyIpoOfferView> offerOptions,
            int selectedOfferPercent,
            int preparationMonthsCompleted,
            int preparationMonthsRequired,
            String preparationCost,
            boolean canApply,
            boolean canCancel,
            boolean canConfirm,
            boolean listed,
            String confirmedOfferPrice,
            String confirmedProceeds,
            String playerOwnership
    ) {
    }

    public record CompanyIpoRequirementView(
            String label,
            String current,
            String target,
            boolean met,
            String guidance,
            String actionTarget,
            String actionLabel
    ) {
        public CompanyIpoRequirementView(String label, String current, String target, boolean met) {
            this(label, current, target, met, "", "", "");
        }
    }

    public record CompanyIpoOfferView(
            int percent,
            String offerPrice,
            String proceeds,
            String playerOwnership,
            long newShares,
            boolean available
    ) {
    }

    private CompanyWorkSlotsView workSlotsView(PlayerCompany company) {
        Map<String, CompanyWorkSlotsView.DepartmentSlots> departments = new LinkedHashMap<>();
        for (CompanyDepartment department : companyTutorialService.departments(company)) {
            var load = companyWorkforceService.departmentLoad(company, department);
            departments.put(departmentKey(department.getDepartmentType()), new CompanyWorkSlotsView.DepartmentSlots(
                    department.getDepartmentType().displayName(), load.usedSlots(), load.slotLimit()));
        }
        int used = company.getActiveMajorWorkCount();
        int limit = companyWorkforceService.companyMajorWorkSlotLimit(company);
        return new CompanyWorkSlotsView(
                used,
                limit,
                companyGrowthService.stage(company).getMajorWorkSlotLimit() - limit,
                // 한 업무가 쓰는 슬롯은 최대 2개라, 2개가 남아 있으면 이유를 적을 일이 없다.
                limit - used < 2 ? companyMajorWorkUsageService.describe(company) : "",
                departments
        );
    }

    private Map<String, String> departmentSlotUsage(PlayerCompany company) {
        Map<String, String> slots = new LinkedHashMap<>();
        for (CompanyDepartment department : companyTutorialService.departments(company)) {
            var load = companyWorkforceService.departmentLoad(company, department);
            slots.put(
                    departmentKey(department.getDepartmentType()),
                    load.usedSlots() + "/" + load.slotLimit()
            );
        }
        return slots;
    }

    private CompanyDashboardView liveDashboard(Player player, PlayerCompany company,
            List<com.game.buildingstory.domain.CompanyMonthlySettlement> settlements, long essentialMonthlyCost,
            CompanyDepartmentActionService.AgmSchedule agmSchedule) {
        var growthStage = companyGrowthService.stage(company);
        var market = companyMarketService.snapshot(company);
        var infrastructure = companyInfrastructureService.snapshot(company, player.getElapsedDays());
        var departments = companyTutorialService.departments(company).stream()
                .map(department -> liveDepartment(player, company, department, infrastructure))
                .toList();
        var latest = settlements.isEmpty() ? null : settlements.getFirst();
        var previous = settlements.size() < 2 ? null : settlements.get(1);
        long latestRevenue = latest == null ? company.getMonthlyRecurringRevenue() : latest.getTotalRevenue();
        long latestProfit = latest == null ? 0 : latest.getOperatingProfit();
        long previousRevenue = previous == null ? 0 : previous.getTotalRevenue();
        long previousProfit = previous == null ? 0 : previous.getOperatingProfit();
        int chiefEfficiencyPercent = (int) Math.round(
                (companySecretaryService.chiefEfficiencyMultiplier(company) - 1.0) * 100);

        var developmentSecretary = companySecretary(player, company, CompanyDepartmentType.AI_DEVELOPMENT);
        var salesSecretary = companySecretary(player, company, CompanyDepartmentType.SALES_MARKETING);
        var operationsSecretary = companySecretary(player, company, CompanyDepartmentType.SERVICE_OPERATIONS);
        var activeProductProject = companyProductProjectService.activeProject(company);
        var activeShortTermProject = companyShortTermProjectService.activeProject(company);
        var earningShortTermProject = companyShortTermProjectService.earningProject(company);
        var offeredShortTermProjectList = companyShortTermProjectService.offeredProjects(company);
        int offeredShortTermProjects = offeredShortTermProjectList.size();
        var buildingCustomerContract = companyCustomerContractService.buildingContract(company);
        var activeCustomerContracts = companyCustomerContractService.activeContracts(company);
        var renewalCustomerContracts = companyCustomerContractService.renewalContracts(company);
        var offeredCustomerContractList = companyCustomerContractService.offeredContracts(company);
        int offeredCustomerContracts = offeredCustomerContractList.size();
        var activeConstruction = companyComputeConstructionService.activeConstruction(company);
        var activeIncident = companyServiceIncidentService.activeIncident(company);
        String productStatus = company.isOperationsSuspended()
                ? "운영중단"
                : activeProductProject.map(project -> "개선 진행").orElse("정상 운영");
        String productTone = company.isOperationsSuspended()
                ? "danger"
                : activeProductProject.map(project -> "warn").orElse("good");
        int productMonthsLeft = activeProductProject.map(project -> companyProductProjectService.estimateActiveMonths(
                company, project.getRemainingWork(), project.getMonthlyAssignedWork())).orElse(0);
        String productResult = activeProductProject
                .map(project -> project.getImprovementType().getDisplayName() + " · " + productMonthsLeft + "개월 남음")
                .orElse("유료 이용자 " + String.format("%,d명", company.getPaidUsers()));
        int productProgress = activeProductProject
                .map(com.game.buildingstory.domain.CompanyProductProject::progressPercent)
                .orElse(company.getProductCompleteness());
        List<CompanyDashboardView.OperationItem> businesses = List.of(
                operation("core-product", "사업", "핵심제품", company.getServiceName() + " · 구독형 AI 플랫폼",
                        productStatus, productTone, "AI개발팀", "상시 운영",
                        productResult, productProgress,
                        metrics(
                                metric("AI 벤치마크", company.getPrototypeBenchmark() + "점", "최초 상용화 기준", "good"),
                                metric("유료 이용자", String.format("%,d명", company.getPaidUsers()), "일반 요금제", ""),
                                metric("매달 구독 매출", moneyText.format(company.getMonthlyRecurringRevenue()), "실제 정산 연결", "good"),
                                marketShareMetric(company, market),
                                metric("안정성", company.getProductStability() + " · " + stabilityStatus(company.getProductStability()),
                                        "서비스 운영·제품 개선으로 상승", stabilityTone(company.getProductStability())),
                                metric("기술부채", company.getTechnicalDebt() + " · " + technicalDebtStatus(company.getTechnicalDebt()),
                                        "제품 개선 프로젝트로 감소", technicalDebtTone(company.getTechnicalDebt()))
                        ), developmentSecretary),
                operation("projects", "사업", "단기 프로젝트", "시장 기회를 활용하는 3개월 수익 사업",
                        activeShortTermProject.isPresent() ? "수행 중"
                                : earningShortTermProject.isPresent() ? "수익 정산"
                                : offeredShortTermProjects > 0 ? "제안 도착" : "제안 없음",
                        activeShortTermProject.isPresent() || offeredShortTermProjects > 0 ? "warn"
                                : earningShortTermProject.isPresent() ? "good" : "muted",
                        "영업마케팅팀", "초기 동시 1건",
                        activeShortTermProject.map(project -> project.getName() + " " + project.progressPercent() + "%")
                                .orElseGet(() -> earningShortTermProject
                                        .map(project -> project.getName() + " 수익 "
                                                + (project.getRevenueMonthsProcessed() + 1) + "/3개월")
                                        .orElse(offeredShortTermProjects + "건 제안")),
                        activeShortTermProject.map(com.game.buildingstory.domain.CompanyShortTermProject::progressPercent)
                                .orElseGet(() -> earningShortTermProject
                                        .map(project -> project.getRevenueMonthsProcessed() * 100 / 3)
                                        .orElse(0)),
                        metrics(
                                metric("진행 사업", activeShortTermProject.isPresent() ? "1건" : "0건", "초기 한도 1건", ""),
                                metric("수익 사업", earningShortTermProject.isPresent() ? "1건" : "0건", "완료 후 3개월", "good"),
                                metric("신규 제안", offeredShortTermProjects + "건", "유효기간 2개월", offeredShortTermProjects > 0 ? "warn" : ""),
                                metric("월 가용 업무", companyShortTermProjectService.availableMonthlyWork(company) + "점",
                                        "영업마케팅팀", "")
                        ), salesSecretary),
                operation("contracts", "사업", "기업계약", "기업 고객용 AI 구축과 월 이용 계약",
                        buildingCustomerContract.isPresent() ? "구축 중"
                                : !renewalCustomerContracts.isEmpty() ? "갱신 결정"
                                : offeredCustomerContracts > 0 ? "제안 도착"
                                : !activeCustomerContracts.isEmpty() ? "계약 운영" : "계약 없음",
                        buildingCustomerContract.isPresent() || offeredCustomerContracts > 0
                                || !renewalCustomerContracts.isEmpty() ? "warn"
                                : !activeCustomerContracts.isEmpty() ? "good" : "muted",
                        "AI개발팀 · 서비스운영팀",
                        contractCountText(company),
                        buildingCustomerContract
                                .map(contract -> contract.getClientName() + " " + contract.buildProgressPercent() + "%")
                                .orElseGet(() -> !activeCustomerContracts.isEmpty()
                                        ? activeCustomerContracts.getFirst().getClientName() + " "
                                                + (activeCustomerContracts.getFirst().getActiveMonthsProcessed() + 1)
                                                + "/" + activeCustomerContracts.getFirst().getContractDurationMonths() + "개월"
                                        : offeredCustomerContracts + "건 제안"),
                        buildingCustomerContract
                                .map(com.game.buildingstory.domain.CompanyCustomerContract::buildProgressPercent)
                                .orElseGet(() -> !activeCustomerContracts.isEmpty()
                                        ? activeCustomerContracts.getFirst().getActiveMonthsProcessed() * 100
                                                / activeCustomerContracts.getFirst().getContractDurationMonths()
                                        : 0),
                        metrics(
                                metric("구축 계약", buildingCustomerContract.isPresent() ? "1건" : "0건",
                                        "회사 전체 슬롯 2개 사용", ""),
                                metric("활성 계약", activeCustomerContracts.size() + "건",
                                        "최대 " + companyCustomerContractService.contractLimit(company) + "건", "good"),
                                metric("월 계약매출", moneyText.format(
                                                companyCustomerContractService.activeMonthlyFee(company)),
                                        "운영비 15%는 따로 나감", "good"),
                                metric("약속 위반", activeCustomerContracts.stream()
                                                .mapToInt(com.game.buildingstory.domain.CompanyCustomerContract::getSlaViolations)
                                                .sum() + "회",
                                        renewalCustomerContracts.isEmpty() ? "운영 계약 기준" : "갱신 결정 필요",
                                        renewalCustomerContracts.isEmpty() ? "" : "warn"),
                                metric("신규 제안", offeredCustomerContracts + "건", "유효기간 3개월",
                                        offeredCustomerContracts > 0 ? "warn" : "")
                        ), salesSecretary),
                operation("compute", "설비", "연산인프라", "클라우드 " + infrastructure.plan().getDisplayName()
                                + " · 자체망 " + infrastructure.network().name(),
                        company.isOperationsSuspended() ? "계약 중단" : activeConstruction
                                .map(construction -> construction.getStatus() == CompanyComputeConstructionStatus.PAYMENT_DUE ? "대금 대기" : "공사 중")
                                .orElse(infrastructure.status()),
                        company.isOperationsSuspended() ? "danger" : activeConstruction.map(construction -> "warn").orElse(infrastructure.tone()),
                        "서비스운영팀", "클라우드·자체망", activeConstruction
                                .map(construction -> construction.displayName() + " " + construction.progressPercent() + "%")
                                .orElse("가동률 " + Math.round(infrastructure.utilizationPercent()) + "%"),
                        activeConstruction.map(com.game.buildingstory.domain.CompanyComputeConstruction::progressPercent)
                                .orElse((int) Math.min(100, Math.round(infrastructure.utilizationPercent()))),
                        metrics(
                                metric("운영 방식",
                                        infrastructure.network().capacity() > 0 ? "혼합 운용" : "외부 클라우드",
                                        infrastructure.network().capacity() > 0
                                                ? "클라우드와 자체 연산망 병행" : "초기 설비투자 없음", ""),
                                metric("월 운영비",
                                        moneyText.format(companyInfrastructureService.monthlyInfrastructureCost(company)),
                                        "현재 시장이슈 보정 반영", "warn"),
                                metric("처리수요", String.format("%,d", infrastructure.demand()),
                                        "가용 " + String.format("%,d", infrastructure.usableCapacity()), infrastructure.tone()),
                                metric("자체망 용량", String.format("%,d", infrastructure.network().capacity()), infrastructure.network().name(), ""),
                                metric("연산효율", String.valueOf(company.getComputeEfficiency()), "제품 기준", "")
                        ), operationsSecretary)
        );

        List<CompanyDashboardView.WorkItem> workQueue = new java.util.ArrayList<>();
        // 대표가 정해야 하는 일은 decisions에만 넣는다. 현금·용량·과부하는 CompanyGuidance가 판단한다.
        List<CompanyDecisionView.Item> decisions = new java.util.ArrayList<>();
        if (company.getPendingOrganizationSystem() != null) {
            workQueue.add(new CompanyDashboardView.WorkItem(
                    "보통",
                    "warn",
                    company.getPendingOrganizationSystem().getDisplayName() + " 구축",
                    "인사조직팀",
                    company.getOrganizationUpgradeMonthsRemaining() + "개월",
                    "잔여 " + moneyText.format(company.getOrganizationUpgradeRemainingCost()),
                    "hr"
            ));
        }
        activeProductProject.ifPresent(project -> workQueue.add(new CompanyDashboardView.WorkItem(
                "보통", "warn", project.getImprovementType().getDisplayName(), "AI개발팀",
                productMonthsLeft + "개월",
                project.progressPercent() + "%",
                "core-product"
        )));
        activeShortTermProject.ifPresent(project -> workQueue.add(new CompanyDashboardView.WorkItem(
                "보통", "warn", project.getName(), "영업마케팅팀",
                (int) Math.ceil(project.getRemainingWork() / (double) project.getMonthlyAssignedWork()) + "개월",
                project.progressPercent() + "%",
                "projects"
        )));
        earningShortTermProject.filter(
                com.game.buildingstory.domain.CompanyShortTermProject::isRiskDecisionRequired
        ).ifPresent(project -> decisions.add(CompanyDecisionView.Item.go(
                CompanyDecisionView.Order.URGENT, "danger", "긴급", project.getName() + " 환불 요구",
                "정하기 전까지 이 사업의 수익이 들어오지 않습니다", "", "대응 정하기", "projects")));
        buildingCustomerContract.ifPresent(contract -> workQueue.add(new CompanyDashboardView.WorkItem(
                "높음", "warn", contract.getClientName() + " 구축",
                "AI개발팀 · 서비스운영팀",
                Math.max(
                        (int) Math.ceil(contract.getRemainingDevelopmentWork()
                                / (double) contract.getAssignedDevelopmentWork()),
                        (int) Math.ceil(contract.getRemainingOperationsWork()
                                / (double) contract.getAssignedOperationsWork())
                ) + "개월",
                contract.buildProgressPercent() + "%",
                "contracts"
        )));
        activeConstruction.ifPresent(construction -> workQueue.add(new CompanyDashboardView.WorkItem(
                construction.getStatus() == CompanyComputeConstructionStatus.PAYMENT_DUE ? "높음" : "보통",
                construction.getStatus() == CompanyComputeConstructionStatus.PAYMENT_DUE ? "danger" : "warn",
                construction.displayName(), "서비스운영팀",
                construction.getStatus() == CompanyComputeConstructionStatus.PAYMENT_DUE ? "대금 지급" : (construction.getTotalMonths() - construction.getElapsedMonths()) + "개월",
                construction.getStatus() == CompanyComputeConstructionStatus.PAYMENT_DUE ? "완공 대기" : construction.progressPercent() + "%",
                "compute"
        )));
        if (agmSchedule != null && agmSchedule.windowOpen()) {
            decisions.add(CompanyDecisionView.Item.go(CompanyDecisionView.Order.OPEN, "good", "주주총회",
                    "제" + agmSchedule.fiscalYear() + "기 정기 주주총회", "지금 열 수 있습니다 · 주주 질문에 답하고 운영 방침을 정합니다",
                    "", "주주총회 열기", "finance:agm"));
        } else if (agmSchedule != null && agmSchedule.upcomingWithin60Days()) {
            workQueue.addFirst(new CompanyDashboardView.WorkItem(
                    "예정", "warn", "정기 주주총회 D-" + agmSchedule.daysUntilOpen() + "일",
                    "전략재무팀 · 주주총회", "D-" + agmSchedule.daysUntilOpen() + "일", "설립 기념일 예정", "finance"
            ));
        }
        companyWorkforceService.resignationWarnings(company).forEach(employee -> decisions.add(CompanyDecisionView.Item.go(
                CompanyDecisionView.Order.URGENT, "danger", "긴급", employee.getName() + " 잔류 협상",
                employee.getDepartmentType().displayName() + " · 그냥 두면 회사를 떠날 수 있습니다 (퇴사 위험 " + employee.getResignationRisk() + ")",
                "다음 정산 전", "협상하기", departmentKey(employee.getDepartmentType()) + ":core")));
        activeIncident.ifPresent(incident -> {
            String title = incidentTitle(incident) + " · " + incident.getSeverity().getDisplayName();
            if (incident.getStatus() == com.game.buildingstory.domain.CompanyServiceIncidentStatus.RESPONSE_IN_PROGRESS) {
                workQueue.add(new CompanyDashboardView.WorkItem("긴급", "danger", title,
                        "AI개발팀 · 서비스운영팀", "복구 중", incident.progressPercent() + "%", "core-product"));
            } else {
                decisions.add(CompanyDecisionView.Item.go(CompanyDecisionView.Order.DAMAGE, "danger", "긴급", title,
                        "놔두면 이용자와 고객계약이 계속 줄어듭니다", "바로 결정", "장애 대응하기", "core-product:incident"));
            }
        });
        if (!renewalCustomerContracts.isEmpty()) {
            decisions.add(CompanyDecisionView.Item.go(CompanyDecisionView.Order.DATED, "danger", "결재",
                    "기업계약 갱신 " + renewalCustomerContracts.size() + "건", "계약이 끝나 연장할지 정해야 합니다", "",
                    "갱신 정하기", "contracts"));
        }
        int month = company.getMarketMonthsProcessed();
        if (offeredCustomerContracts > 0) {
            int expires = offeredCustomerContractList.stream()
                    .mapToInt(com.game.buildingstory.domain.CompanyCustomerContract::getExpiresMarketMonth).min().orElse(month + 3);
            decisions.add(CompanyDecisionView.Item.offer("기업계약 제안 " + offeredCustomerContracts + "건",
                    expires - month, player.getElapsedDays(), "contracts"));
        }
        if (offeredShortTermProjects > 0) {
            int expires = offeredShortTermProjectList.stream()
                    .mapToInt(com.game.buildingstory.domain.CompanyShortTermProject::getExpiresMarketMonth).min().orElse(month + 2);
            decisions.add(CompanyDecisionView.Item.offer("단기사업 제안 " + offeredShortTermProjects + "건",
                    expires - month, player.getElapsedDays(), "projects"));
        }
        var financeView = companyFinanceService.view(company, essentialMonthlyCost);
        boolean financeLaunched = departments.stream().anyMatch(department -> "finance".equals(department.key()));
        // 나눌 돈이 없으면 정할 것도 없다.
        if (financeView.dividendPending() && (!financeLaunched || financeView.maximumDividend() > 0)) {
            String dividendStatus = financeLaunched
                    ? "배당 가능 " + moneyText.format(financeView.maximumDividend()) : "전략재무팀 출범 필요";
            decisions.add(CompanyDecisionView.Item.go(CompanyDecisionView.Order.OPEN, "warn", "결재", "분기 배당 결정",
                    dividendStatus, "", financeLaunched ? "배당 정하기" : "부서 출범하기",
                    financeLaunched ? "finance" : "department:STRATEGY_FINANCE"));
        }
        workQueue.sort(java.util.Comparator.comparingInt(item -> switch (item.priority()) {
            case "긴급" -> 0;
            case "높음" -> 1;
            default -> 2;
        }));

        List<CompanyDashboardView.ReportItem> reports = latest == null ? List.of() : List.of(
                report("매출", latestRevenue, previousRevenue),
                report("영업이익", latestProfit, previousProfit),
                report("인건비", latest.getPayrollCost(), previous == null ? 0 : previous.getPayrollCost()),
                report("기말 법인현금", latest.getClosingCash(), previous == null ? latest.getOpeningCash() : previous.getClosingCash())
        );

        return new CompanyDashboardView(
                new CompanyDashboardView.Identity(company.getCompanyName(), growthStage.getDisplayName(), company.getServiceName(),
                        "설립 " + Math.max(1, (player.getElapsedDays() - company.getEstablishedElapsedDay()) / 30 + 1) + "개월차", "서울", "플레이어"),
                List.of(
                        metric("법인현금", moneyText.format(company.getCorporateCash()),
                                company.isOperationsSuspended() ? "현재 잔액 · 운영중단"
                                        : (activeIncident.filter(inc -> inc.getSeverity() == com.game.buildingstory.domain.CompanyServiceIncidentSeverity.CRITICAL).isPresent()
                                                ? "현재 잔액 · 긴급 장애 대응 필요" : "현재 잔액 · 정상 운영"),
                                (company.isOperationsSuspended()
                                        || activeIncident.filter(inc -> inc.getSeverity() == com.game.buildingstory.domain.CompanyServiceIncidentSeverity.CRITICAL).isPresent())
                                        ? "danger" : ""),
                        metric(latest == null ? "매달 구독 매출" : "최근 월매출", moneyText.format(latestRevenue),
                                latest == null
                                        ? "현재 구독 기준 · 첫 정산 전"
                                        : "확정값 · 현재 구독 매출 " + moneyText.format(company.getMonthlyRecurringRevenue()),
                                "good"),
                        metric("영업이익",
                                latest == null ? moneyText.format(latestProfit)
                                        : (latestProfit >= 0 ? "▲ " : "▼ ") + moneyText.format(latestProfit),
                                latest == null ? "첫 정산 대기" : latestProfit >= 0 ? "최근 월 확정 · 이익" : "최근 월 확정 · 손실",
                                latestProfit >= 0 ? "good" : "danger"),
                        metric("유료 이용자", String.format("%,d명", company.getPaidUsers()),
                                "일반 " + formatPeople(market.normalSubscribers())
                                        + " · 프로 " + formatPeople(market.proSubscribers())
                                        + " · 맥스 " + formatPeople(market.maxSubscribers()), ""),
                        marketShareMetric(company, market)
                ),
                "core-product",
                departments,
                businesses,
                workQueue,
                decisions,
                companyServiceIncidentService.incidents(company).stream()
                        .limit(3)
                        .map(incident -> new CompanyDashboardView.NewsItem(
                                incident.getOccurredMarketMonth() + "개월차",
                                incident.isSecurityIncident() ? "보안"
                                        : incident.isComputeIncident() ? "설비" : "서비스",
                                incident.getSeverity().getDisplayName() + " "
                                        + incidentTitle(incident) + " 발생",
                                "기업 운영실"
                        ))
                        .toList(),
                reports
        );
    }

    private CompanyServiceIncidentView serviceIncidentView(
            PlayerCompany company,
            double infrastructureUtilizationPercent
    ) {
        int probability = companyServiceIncidentService.currentProbabilityBasisPoints(
                company, infrastructureUtilizationPercent);
        var active = companyServiceIncidentService.activeIncident(company);
        if (active.isEmpty()) {
            return new CompanyServiceIncidentView(
                    "정상",
                    "미처리 장애 없음",
                    "안정성·기술부채·가동률 기준으로 월말에 판정",
                    String.format("%.2f%%", probability / 100.0),
                    "good",
                    0,
                    null,
                    false,
                    false,
                    "",
                    "",
                    "", "", "", ""
            );
        }
        var incident = active.get();
        boolean decisionRequired = incident.getStatus()
                == com.game.buildingstory.domain.CompanyServiceIncidentStatus.AWAITING_DECISION;
        boolean responseRequired = incident.getStatus()
                == com.game.buildingstory.domain.CompanyServiceIncidentStatus.RESPONSE_REQUIRED;
        String status = decisionRequired ? "대응 결정"
                : responseRequired ? "긴급 착수 필요" : "긴급 대응 중";
        String detail = decisionRequired
                ? "긴급 복구는 제품 손상을 일부 회복하고, 고객 보상은 비용을 절반으로 줄입니다."
                : responseRequired
                ? "회사 전체 슬롯 2개와 AI개발팀·서비스운영팀 슬롯이 1개씩 필요합니다."
                : "AI개발팀과 서비스운영팀이 긴급 복구를 진행하고 있습니다.";
        return new CompanyServiceIncidentView(
                status,
                incidentTitle(incident)
                        + " · " + incident.getSeverity().getDisplayName(),
                detail,
                String.format("%.2f%%", probability / 100.0),
                "danger",
                incident.progressPercent(),
                incident.getId(),
                decisionRequired,
                responseRequired,
                moneyText.format(incident.getFullResponseCost()),
                moneyText.format(incident.getFullResponseCost() / 2),
                moneyText.format(incident.getMonthlyResponseCost()),
                "최소 " + CompanyServiceIncidentService.CRITICAL_MINIMUM_MONTHS + "개월",
                moneyText.format(incident.getMonthlyResponseCost() * CompanyServiceIncidentService.CRITICAL_MINIMUM_MONTHS),
                responseRequired ? companyServiceIncidentService.responseBlocker(company) : ""
        );
    }

    private CompanyMarketView marketView(CompanyMarketService.MarketSnapshot market) {
        return new CompanyMarketView(
                String.format("%,d명", market.totalMarketUsers()),
                String.format("%.2f%%", market.playerMarketShare()),
                String.format("%.1f점", market.marketBenchmark()),
                market.benchmarkRank() + "위",
                "일반 " + percent(market.normalSubscribers(), market.paidUsers())
                        + " · 프로 " + percent(market.proSubscribers(), market.paidUsers())
                        + " · 맥스 " + percent(market.maxSubscribers(), market.paidUsers()),
                String.format("%,d명", market.normalSubscribers()),
                String.format("%,d명", market.proSubscribers()),
                String.format("%,d명", market.maxSubscribers()),
                market.competitors().stream().map(item -> new CompanyMarketView.Competitor(
                        item.name(), item.strategy(), item.benchmark() + "점",
                        String.format("%.2f%%", item.marketShare()), String.valueOf(item.completeness()),
                        String.valueOf(item.stability()), String.valueOf(item.security())
                )).toList()
        );
    }

    private CompanyInfrastructureView infrastructureView(
            PlayerCompany company,
            CompanyInfrastructureService.InfrastructureSnapshot infrastructure,
            int currentElapsedDay,
            CompanyOrganizationView orgView
    ) {
        return new CompanyInfrastructureView(
                infrastructure.plan().getDisplayName(),
                infrastructure.pendingPlan() == null ? "없음" : infrastructure.pendingPlan().getDisplayName(),
                String.format("%,d", infrastructure.demand()),
                String.format("%,d", infrastructure.cloudCapacity()),
                infrastructure.network().name(),
                String.format("%,d", infrastructure.network().capacity()),
                moneyText.format(infrastructure.network().monthlyCost()),
                String.format("%,d", infrastructure.permanentCapacity()),
                String.format("%,d", infrastructure.reserveCapacity()),
                String.format("%,d", infrastructure.totalCapacity()),
                infrastructure.reserveRemainingDays() > 0 ? infrastructure.reserveRemainingDays() + "일" : "없음",
                infrastructure.reserveRemainingDays() > 0 ? moneyText.format(company.getReserveComputeCost()) : "0원",
                infrastructure.reserveRemainingDays() > 0,
                String.format("%,d", infrastructure.operationsCapacity()),
                String.format("%,d", infrastructure.usableCapacity()),
                String.format("%.1f%%", infrastructure.utilizationPercent()),
                infrastructure.status(),
                infrastructure.tone(),
                companyInfrastructureService.plans().stream().map(plan -> new CompanyInfrastructureView.PlanOption(
                        plan.name(), plan.getDisplayName(), String.format("%,d", plan.getCapacity()),
                        moneyText.format(companyInfrastructureService.monthlyCloudCost(company, plan)),
                        plan == company.getCloudPlanType()
                )).toList(),
                companyInfrastructureService.reserveOptions(company, currentElapsedDay).stream()
                        .map(option -> new CompanyInfrastructureView.ReserveOption(
                                option.percentage(), String.format("%,d", option.capacity()),
                                String.format("%,d", option.effectiveIncrease()),
                                option.effectiveIncrease() == 0L, option.operationsBottlenecked(),
                                moneyText.format(option.cost()), option.available(), option.reason()
                        )).toList(),
                buildCapacityAlternatives(company, infrastructure, currentElapsedDay, orgView),
                companyComputeConstructionService.activeConstruction(company)
                        .map(construction -> new CompanyInfrastructureView.Construction(
                                construction.displayName(),
                                construction.getElapsedMonths() + " / " + construction.getTotalMonths() + "개월",
                                construction.progressPercent(),
                                moneyText.format(construction.getCompletionPayment()),
                                construction.getStatus() == CompanyComputeConstructionStatus.PAYMENT_DUE
                        ))
                        .orElse(null),
                nextConstructionView(company)
        );
    }

    private CompanyInfrastructureView.NextConstruction nextConstructionView(PlayerCompany company) {
        var opportunity = companyComputeConstructionService.opportunity(company);
        var step = opportunity.step();
        if (step == null) {
            return new CompanyInfrastructureView.NextConstruction(
                    "최종 증설 완료", null, "-", "-", "-", false, opportunity.reason());
        }
        return new CompanyInfrastructureView.NextConstruction(
                step.displayName(),
                CompanyOutlookView.building(moneyText, step.totalCost(), step.months() + "개월",
                        "완공 용량", String.format("%,d", step.capacity()),
                        "착공할 때 " + moneyText.format(step.upfrontPayment())
                                + ", 완공할 때 " + moneyText.format(step.totalCost() - step.upfrontPayment())
                                + " · 완공 후 운영비 월 " + moneyText.format(step.monthlyCost())),
                moneyText.format(step.upfrontPayment()),
                moneyText.format(step.monthlyCost()),
                step.months() + "개월",
                opportunity.available(),
                opportunity.reason()
        );
    }

    private List<CompanyInfrastructureView.CapacityAlternative> buildCapacityAlternatives(
            PlayerCompany company,
            CompanyInfrastructureService.InfrastructureSnapshot infra,
            int currentElapsedDay,
            CompanyOrganizationView orgView
    ) {
        List<CompanyInfrastructureView.CapacityAlternative> rows = new java.util.ArrayList<>();
        boolean opsBottlenecked = infra.totalCapacity() >= infra.operationsCapacity();

        // 1) 다음 클라우드 요금제 (3개월 월 이용료 차액 vs 현재 운영팀 기준 실효 증가)
        var plans = companyInfrastructureService.plans();
        int curIdx = plans.indexOf(infra.plan());
        if (curIdx >= 0 && curIdx + 1 < plans.size()) {
            var nextPlan = plans.get(curIdx + 1);
            long curCost = companyInfrastructureService.monthlyCloudCost(company, infra.plan());
            long nextCost = companyInfrastructureService.monthlyCloudCost(company, nextPlan);
            long delta3m = Math.max(0L, (nextCost - curCost) * 3L);
            long nextTotal = Math.addExact(nextPlan.getCapacity(), Math.addExact(infra.network().capacity(), infra.reserveCapacity()));
            long effGain = Math.max(0L, Math.min(nextTotal, infra.operationsCapacity()) - infra.usableCapacity());
            rows.add(new CompanyInfrastructureView.CapacityAlternative(
                    "클라우드 " + nextPlan.getDisplayName() + " 변경",
                    moneyText.format(delta3m) + " (3개월 차액)",
                    "+" + String.format("%,d", effGain) + (effGain == 0L ? " (운영팀 병목)" : ""),
                    effGain > 0L ? "다음 월 정산부터 영구 적용" : "운영팀 증원/자동화 선행 필요",
                    "compute:cloud",
                    !opsBottlenecked && effGain > 0L
            ));
        }

        // 2) 30일 예비용량 10%
        var reserve10 = companyInfrastructureService.reserveOptions(company, currentElapsedDay).stream()
                .findFirst().orElse(null);
        if (reserve10 != null) {
            rows.add(new CompanyInfrastructureView.CapacityAlternative(
                    "30일 예비용량 " + reserve10.percentage() + "%",
                    moneyText.format(reserve10.cost()) + " (30일 단기)",
                    "+" + String.format("%,d", reserve10.effectiveIncrease()),
                    reserve10.effectiveIncrease() > 0L ? "즉시 적용 · 30일 후 만료" : "운영팀 한도 병목으로 즉시 효과 0",
                    "compute:reserve",
                    false
            ));
        }

        // 3) 서비스운영팀 일반인력 +3명 증원 (즉시 채용비 + 3개월 월급, 복리후생·사무비 20% 반영)
        long hireFee = companyWorkforceService.hiringFeePerPerson(company, CompanyDepartmentType.SERVICE_OPERATIONS) * 3L;
        long salary3m = Math.round(companyWorkforceService.generalMonthlySalary(company, CompanyDepartmentType.SERVICE_OPERATIONS) * 9.0 * 1.20);
        long opsCost3m = Math.addExact(hireFee, salary3m);
        rows.add(new CompanyInfrastructureView.CapacityAlternative(
                "서비스운영팀 +3명 증원",
                moneyText.format(opsCost3m) + " (채용+3개월·복리포함)",
                opsBottlenecked ? "운영한도 영구 확장" : "클라우드 여유 시 병목 예방",
                opsBottlenecked ? "부서 업무량 여유여도 인원 기반 수용한도(운영팀 한도) 확장에 최우선" : "다음 달 입사 · 영구 한도 증가",
                "operations:workforce",
                opsBottlenecked
        ));

        // 4) 조직관리 시스템 자동화 승급 (차기 승급 미달 조건 함께 노출)
        var nextOrg = company.getOrganizationSystem().next();
        if (nextOrg != null) {
            String orgNote = nextOrg.getConstructionMonths() + "개월 소요 · "
                    + (orgView != null
                    ? (company.isOperationsSuspended() ? orgView.nextRequirement()
                            : !orgView.nextAvailable() ? "승급 조건: " + orgView.nextRequirement()
                            : orgView.nextBlocker().isEmpty() ? "즉시 착공 가능" : orgView.nextBlocker())
                    : "장기 스케일업 핵심");
            rows.add(new CompanyInfrastructureView.CapacityAlternative(
                    "조직 자동화 (" + nextOrg.getDisplayName() + ")",
                    "총비용 " + moneyText.format(nextOrg.getConstructionCost()) + " (나눠 냄)",
                    "운영팀 한도 배수 대폭 확장",
                    orgNote,
                    "hr:org",
                    false
            ));
        }
        return rows;
    }

    private List<Map<String, String>> buildDecisionRetro(
            PlayerCompany company,
            List<com.game.buildingstory.domain.CompanyMonthlySettlement> recentSettlements,
            List<CompanyDepartmentActionService.ExternalEventResponseView> externalEventResponses,
            CompanyInfrastructureService.InfrastructureSnapshot infra
    ) {
        List<Map<String, String>> rows = new java.util.ArrayList<>();
        if (recentSettlements != null && !recentSettlements.isEmpty()) {
            var latest = recentSettlements.get(0);
            String deltaText;
            if (recentSettlements.size() >= 2) {
                var prev = recentSettlements.get(1);
                long revDelta = latest.getTotalRevenue() - prev.getTotalRevenue();
                long opDelta = latest.getOperatingProfit() - prev.getOperatingProfit();
                deltaText = "전월 대비 매출 " + (revDelta >= 0 ? "+" : "-") + moneyText.format(Math.abs(revDelta))
                        + " · 영업손익 " + (opDelta >= 0 ? "+" : "-") + moneyText.format(Math.abs(opDelta));
            } else {
                deltaText = "매출 " + moneyText.format(latest.getTotalRevenue())
                        + " · 영업손익 " + moneyText.format(latest.getOperatingProfit());
            }
            rows.add(Map.of("badge", "최근 결산", "title", "직전 월 정산 결과", "outcome", deltaText));
        }
        if (externalEventResponses != null) {
            var responded = externalEventResponses.stream()
                    .filter(CompanyDepartmentActionService.ExternalEventResponseView::responded)
                    .toList();
            if (!responded.isEmpty()) {
                var ev = responded.get(0);
                String extra = responded.size() > 1 ? " 외 " + (responded.size() - 1) + "건" : "";
                rows.add(Map.of(
                        "badge", "시장 이슈",
                        "title", ev.eventTitle() + " (" + ev.actionTitle() + ")" + extra,
                        "outcome", "지출 " + ev.costText() + " · " + ev.effectSummary() + " · " + ev.remainingText()
                ));
            }
        }
        if (infra != null && infra.reserveRemainingDays() > 0) {
            rows.add(Map.of(
                    "badge", "인프라",
                    "title", "30일 긴급 예비용량 가동 중",
                    "outcome", "지출 " + moneyText.format(company.getReserveComputeCost())
                            + " · +" + String.format("%,d", infra.reserveCapacity()) + " · 남은 " + infra.reserveRemainingDays() + "일"
            ));
        }
        if (company.getLastBoardDigest() != null && !company.getLastBoardDigest().isBlank()) {
            String firstLine = company.getLastBoardDigest().split("\\R")[0].trim();
            if (!firstLine.isBlank()) {
                rows.add(Map.of("badge", "운영 회고", "title", "지난달 맡긴 업무 · 무사고", "outcome", firstLine));
            }
        }
        return rows.size() > 4 ? rows.subList(0, 4) : rows;
    }

    private CompanyProductProjectView productProjectView(PlayerCompany company, CompanyWorkSlotsView workSlots) {
        var active = companyProductProjectService.activeProject(company);
        if (active.isPresent()) {
            var project = active.get();
            int expectedMonths = companyProductProjectService.estimateActiveMonths(
                    company, project.getRemainingWork(), project.getMonthlyAssignedWork());
            return new CompanyProductProjectView(
                    true,
                    project.getImprovementType().getDisplayName(),
                    project.getImprovementType().supportsDevelopmentDirection()
                            ? project.getDevelopmentDirection().getDisplayName()
                            : "",
                    (project.getTotalWork() - project.getRemainingWork()) + " / " + project.getTotalWork(),
                    project.progressPercent(),
                    expectedMonths + "개월 후",
                    List.of(),
                    List.of()
            );
        }

        int monthlyWork = companyProductProjectService.availableMonthlyWork(company);
        String slotShortage = workSlots.blocker(1, "development");
        var directions = java.util.Arrays.stream(CompanyDevelopmentDirection.values())
                .map(direction -> new CompanyProductProjectView.Direction(
                        direction.name(), direction.getDisplayName(), direction.getDescription()))
                .toList();
        return new CompanyProductProjectView(
                false,
                "",
                "",
                "",
                0,
                "",
                java.util.Arrays.stream(CompanyProductImprovementType.values())
                        .map(type -> {
                            var eligibility = companyProductProjectService.eligibility(company, type);
                            int totalWork = companyProductProjectService.effectiveTotalWork(company, type);
                            boolean available = monthlyWork > 0 && eligibility.available() && slotShortage.isEmpty();
                            String reason = !eligibility.available() ? eligibility.reason()
                                    : !slotShortage.isEmpty() ? slotShortage
                                    : monthlyWork <= 0 ? "AI개발팀 업무 여유 부족" : eligibility.reason();
                            int projectedMonths = monthlyWork <= 0
                                    ? 0
                                    : companyProductProjectService.estimateProjectedMonths(company, type, monthlyWork);
                            return new CompanyProductProjectView.Option(
                                    type.name(),
                                    type.getDisplayName(),
                                    "작업량 " + totalWork,
                                    monthlyWork <= 0 ? "시작 불가" : projectedMonths + "개월",
                                    type.getResult(),
                                    type.getRisk(),
                                    type.supportsDevelopmentDirection(),
                                    available,
                                    reason
                            );
                        })
                        .toList(),
                directions
        );
    }

    /** 첫 정산 결과와 첫 분기 보고만 한 번씩 알린다. 나머지 안내는 "대표가 결정할 일"이 맡는다. */
    private String tutorialNotice(PlayerCompany company, long quarterlyReportCount) {
        if (company.getTutorialStage() != CompanyTutorialStage.FIRST_SETTLEMENT) {
            return "";
        }
        if (quarterlyReportCount > 0) {
            return "분기 보고가 나왔습니다. 석 달 동안의 성과를 확인하세요.";
        }
        return company.getMarketMonthsProcessed() == 1
                ? "첫 정산 결과가 나왔습니다. 얼마를 벌고 썼는지 확인하세요." : "";
    }

    private String recentProductResult(PlayerCompany company) {
        return companyProductProjectService.projects(company).stream()
                .filter(project -> project.getStatus()
                        != com.game.buildingstory.domain.CompanyProductProjectStatus.ACTIVE)
                .findFirst()
                .map(project -> project.getImprovementType().getDisplayName() + " · "
                        + switch (project.getStatus()) {
                            case COMPLETED -> "완료 품질 " + project.getCompletionQuality();
                            case CANCELLED -> "취소";
                            case FAILED -> "자금 고갈로 실패";
                            default -> project.getStatus().name();
                        })
                .orElse("");
    }

    private String recentShortTermResult(PlayerCompany company) {
        return companyShortTermProjectService.projects(company).stream()
                .filter(project -> project.getStatus()
                        != com.game.buildingstory.domain.CompanyShortTermProjectStatus.OFFERED)
                .filter(project -> project.getStatus()
                        != com.game.buildingstory.domain.CompanyShortTermProjectStatus.ACTIVE)
                .filter(project -> project.getStatus()
                        != com.game.buildingstory.domain.CompanyShortTermProjectStatus.EARNING)
                .findFirst()
                .map(project -> project.getName() + " · " + switch (project.getStatus()) {
                    case COMPLETED -> "3개월 수익 종료 · 품질 " + project.getCompletionQuality();
                    case CANCELLED -> "수행 중 취소";
                    case FAILED -> "자금 고갈로 실패";
                    case REJECTED -> "제안 거절";
                    case EXPIRED -> "제안 만료";
                    default -> project.getStatus().name();
                })
                .orElse("");
    }

    private String recentContractResult(PlayerCompany company) {
        return companyCustomerContractService.contracts(company).stream()
                .filter(contract -> switch (contract.getStatus()) {
                    case COMPLETED, FAILED, TERMINATED, EXPIRED, REJECTED -> true;
                    default -> false;
                })
                .findFirst()
                .map(contract -> contract.getClientName() + " · " + switch (contract.getStatus()) {
                    case COMPLETED -> "계약 완료";
                    case FAILED -> "구축 실패";
                    case TERMINATED -> "중도 종료";
                    case EXPIRED -> "제안 만료";
                    case REJECTED -> "제안 거절";
                    default -> contract.getStatus().name();
                })
                .orElse("");
    }

    private CompanyShortTermProjectView shortTermProjectView(PlayerCompany company, CompanyWorkSlotsView workSlots) {
        var active = companyShortTermProjectService.activeProject(company);
        if (active.isPresent()) {
            var project = active.get();
            return new CompanyShortTermProjectView(
                    "수행 중",
                    project.getName(),
                    project.progressPercent(),
                    (project.getTotalWork() - project.getRemainingWork()) + " / " + project.getTotalWork(),
                    "이번 달 작업비 -" + moneyText.format(project.currentMonthlyCost()),
                    project.getId(),
                    false,
                    "",
                    "",
                    "",
                    List.of()
            );
        }
        var earning = companyShortTermProjectService.earningProject(company);
        if (earning.isPresent()) {
            var project = earning.get();
            return new CompanyShortTermProjectView(
                    project.isRiskDecisionRequired() ? "대응 결정" : "수익 정산",
                    project.getName(),
                    project.getRevenueMonthsProcessed() * 100 / 3,
                    project.isRiskDecisionRequired()
                            ? "결정 전까지 수익 정산 보류"
                            : (project.getRevenueMonthsProcessed() + 1) + " / 3개월",
                    project.isRiskDecisionRequired()
                            ? "환불 요구 발생"
                            : "이번 달 버는 돈 +" + moneyText.format(project.currentRevenue())
                            + (project.currentMonthlyCost() > 0
                            ? " · 지원비 -" + moneyText.format(project.currentMonthlyCost()) : ""),
                    project.getId(),
                    project.isRiskDecisionRequired(),
                    project.getRisk().getDisplayName(),
                    project.isRiskDecisionRequired()
                            ? "추가 지원은 돈을 내고 수익을 지킵니다. 부분 환불은 남은 수익이 30% 줄어듭니다."
                            : "",
                    moneyText.format(project.extraSupportCost()),
                    List.of()
            );
        }

        boolean available = companyShortTermProjectService.canStartProject(company);
        String slotShortage = workSlots.blocker(1, "sales");
        String reason = available ? "수락 가능"
                : !slotShortage.isEmpty() ? slotShortage : "영업마케팅팀 업무 여유 부족";
        int assignedShortTermWork = companyShortTermProjectService.availableMonthlyWork(company);
        return new CompanyShortTermProjectView(
                "제안 검토",
                "",
                0,
                "",
                "",
                null,
                false,
                "",
                "",
                "",
                companyShortTermProjectService.offeredProjects(company).stream()
                        .map(project -> {
                            int estMonths = companyShortTermProjectService.estimateProjectedMonths(
                                    company, project.getTotalWork(), assignedShortTermWork);
                            long estMonthlyCost = estMonths > 0
                                    ? Math.round(project.getTotalCost() / (double) estMonths)
                                    : project.getTotalCost();
                            String periodText = estMonths > 0 ? "약 " + estMonths + "개월 작업" : "영업팀 여력 부족";
                            return new CompanyShortTermProjectView.Offer(
                                    project.getId(),
                                    project.getName(),
                                    "작업량 " + project.getTotalWork(),
                                    CompanyOutlookView.earning(moneyText, project.getTotalCost(),
                                            companyShortTermProjectService.expectedRevenue(company, project),
                                            estMonths > 0 ? "총 약 " + (estMonths + 3) + "개월 · " + estMonths + "개월 일하고, 끝나면 3개월 동안 들어옵니다"
                                                    : "일이 끝나면 3개월 동안 들어옵니다"),
                                    moneyText.format(project.getTotalCost()),
                                    moneyText.format(estMonthlyCost),
                                    periodText,
                                    Math.max(0, project.getExpiresMarketMonth() - company.getMarketMonthsProcessed()) + "개월 남음",
                                    available,
                                    reason
                            );
                        })
                        .toList()
        );
    }

    private String incidentTitle(com.game.buildingstory.domain.CompanyServiceIncident incident) {
        if (incident.isSecurityIncident()) {
            return "보안사고";
        }
        return incident.isComputeIncident() ? "연산장비 장애" : "서비스 장애";
    }

    /** 구축 중이거나 운영 중인 계약 수와, 본사 보너스까지 더한 한도. */
    private String contractCountText(PlayerCompany company) {
        return "계약 " + companyCustomerContractService.activeContractCount(company)
                + " / " + companyCustomerContractService.contractLimit(company) + "건";
    }

    private CompanyCustomerContractView customerContractView(
            PlayerCompany company,
            CompanyInfrastructureService.InfrastructureSnapshot infrastructure
    ) {
        var contracts = companyCustomerContractService.contracts(company);
        var contractItems = customerContractItems(company, contracts, infrastructure);
        var building = contracts.stream()
                .filter(contract -> contract.getStatus()
                        == CompanyCustomerContractStatus.BUILDING)
                .findFirst();
        if (building.isPresent()) {
            var contract = building.get();
            return new CompanyCustomerContractView(
                    "구축 중",
                    contract.getClientName() + " · " + contract.getProjectName(),
                    contract.buildProgressPercent(),
                    "개발 " + contract.getRemainingDevelopmentWork()
                            + " · 운영 " + contract.getRemainingOperationsWork() + " 작업 남음"
                            + (contract.getContractType().hasRiskRules()
                            ? " · 기한 " + contract.getBuildMonthsProcessed()
                                    + "/" + contract.getBuildDeadlineMonths() + "개월"
                            : ""),
                    "이번 달 작업비 -" + moneyText.format(contract.currentCost()),
                    null,
                    "",
                    customerContractOffers(company, infrastructure),
                    contractItems
            );
        }
        var completionPayment = contracts.stream()
                .filter(contract -> contract.getStatus()
                        == CompanyCustomerContractStatus.COMPLETION_PAYMENT)
                .findFirst();
        if (completionPayment.isPresent()) {
            var contract = completionPayment.get();
            return new CompanyCustomerContractView(
                    "검수 통과",
                    contract.getClientName() + " · " + contract.getProjectName(),
                    100,
                    "다음 월 정산에서 납품 대금을 받고 서비스 시작",
                    "납품 대금 +" + moneyText.format(contract.currentRevenue()),
                    null,
                    "",
                    customerContractOffers(company, infrastructure),
                    contractItems
            );
        }
        var terminalPayment = contracts.stream()
                .filter(contract -> contract.getStatus() == CompanyCustomerContractStatus.CONTRACT_FAILURE_PAYMENT
                        || contract.getStatus() == CompanyCustomerContractStatus.TERMINATION_PAYMENT)
                .findFirst();
        if (terminalPayment.isPresent()) {
            var contract = terminalPayment.get();
            return new CompanyCustomerContractView(
                    contract.getStatus() == CompanyCustomerContractStatus.CONTRACT_FAILURE_PAYMENT
                            ? "구축 실패 정산" : "중도 종료 정산",
                    contract.getClientName() + " · " + contract.getProjectName(),
                    100,
                    "다음 월 정산에서 위약금을 냅니다",
                    "위약금 -" + moneyText.format(contract.currentCost()),
                    null,
                    "",
                    customerContractOffers(company, infrastructure),
                    contractItems
            );
        }
        var renewal = companyCustomerContractService.renewalContracts(company);
        if (!renewal.isEmpty()) {
            var contract = renewal.getFirst();
            long renewalFee = contract.getSlaViolations() == 1
                    ? contract.getMonthlyFee() * 90 / 100 : contract.getMonthlyFee();
            return new CompanyCustomerContractView(
                    "갱신 결정",
                    contract.getClientName() + " · " + contract.getProjectName(),
                    100,
                    "약속 위반 " + contract.getSlaViolations() + "회",
                    "갱신 월 이용료 " + moneyText.format(renewalFee),
                    contract.getId(),
                    contract.getSlaViolations() == 0 ? "기존 조건 정상 갱신" : "월 이용료 10% 인하 조건",
                    customerContractOffers(company, infrastructure),
                    contractItems
            );
        }
        var active = companyCustomerContractService.activeContracts(company);
        if (!active.isEmpty()) {
            var contract = active.getFirst();
            return new CompanyCustomerContractView(
                    "계약 운영",
                    contract.getClientName() + " · " + contract.getProjectName(),
                    contract.getActiveMonthsProcessed() * 100 / contract.getContractDurationMonths(),
                    (contract.getActiveMonthsProcessed() + 1) + " / "
                            + contract.getContractDurationMonths() + "개월"
                            + " · 약속 위반 " + contract.getSlaViolations() + "회",
                    "월 이용료 " + moneyText.format(contract.getMonthlyFee()),
                    null,
                    "",
                    customerContractOffers(company, infrastructure),
                    contractItems
            );
        }

        return new CompanyCustomerContractView(
                "제안 검토",
                "",
                0,
                "",
                "",
                null,
                "",
                customerContractOffers(company, infrastructure),
                contractItems
        );
    }

    private CompanyDashboardView.Metric marketShareMetric(
            PlayerCompany company,
            CompanyMarketService.MarketSnapshot market
    ) {
        long total = market.totalMarketUsers();
        double demandShare = market.playerMarketShare();
        if (total > 0L) {
            double actualShare = company.getPaidUsers() * 100.0 / total;
            long targetDemand = Math.round(total * demandShare / 100.0);
            long unserved = Math.max(0L, targetDemand - company.getPaidUsers());
            if (unserved > 1_000L && demandShare - actualShare >= 0.5) {
                return metric(
                        "실제 이용 점유율",
                        String.format("%.2f%%", actualShare),
                        String.format("가입 희망 %.2f%% · 못 받은 이용자 약 %s", demandShare, formatPeople(unserved)),
                        "warn"
                );
            }
        }
        return metric("실제 이용 점유율", String.format("%.2f%%", demandShare),
                "전체 시장 " + String.format("%,d명", total), "");
    }

    private List<CompanyCustomerContractView.ActiveContract> customerContractItems(
            PlayerCompany company,
            List<com.game.buildingstory.domain.CompanyCustomerContract> contracts,
            CompanyInfrastructureService.InfrastructureSnapshot infrastructure
    ) {
        return contracts.stream()
                .filter(contract -> switch (contract.getStatus()) {
                    case BUILDING, COMPLETION_PAYMENT, ACTIVE, RENEWAL_OFFERED,
                            CONTRACT_FAILURE_PAYMENT, TERMINATION_PAYMENT -> true;
                    default -> false;
                })
                .map(contract -> {
                    String status = switch (contract.getStatus()) {
                        case BUILDING -> "구축 중";
                        case COMPLETION_PAYMENT -> "검수 통과";
                        case ACTIVE -> "운영 중";
                        case RENEWAL_OFFERED -> "갱신 결정";
                        case CONTRACT_FAILURE_PAYMENT -> "구축 실패 정산";
                        case TERMINATION_PAYMENT -> "중도 종료 정산";
                        default -> "";
                    };
                    int progress = switch (contract.getStatus()) {
                        case BUILDING -> contract.buildProgressPercent();
                        case ACTIVE -> contract.getActiveMonthsProcessed() * 100
                                / Math.max(1, contract.getContractDurationMonths());
                        default -> 100;
                    };
                    String detail = switch (contract.getStatus()) {
                        case BUILDING -> "남은 일 개발 " + contract.getRemainingDevelopmentWork()
                                + " · 운영 " + contract.getRemainingOperationsWork()
                                + " · 남은 작업비 " + CompanyOutlookView.brief(moneyText, -contract.getRemainingBuildCost());
                        case ACTIVE -> (contract.getActiveMonthsProcessed() + 1) + " / "
                                + contract.getContractDurationMonths() + "개월 · 약속 위반 "
                                + contract.getSlaViolations() + "회";
                        case RENEWAL_OFFERED -> "약속 위반 " + contract.getSlaViolations() + "회";
                        case COMPLETION_PAYMENT -> "다음 월 정산에서 서비스 시작";
                        default -> "다음 월 정산에서 위약금을 냅니다";
                    };
                    String amount = switch (contract.getStatus()) {
                        case BUILDING -> "이번 달 작업비 -" + moneyText.format(contract.currentCost());
                        case COMPLETION_PAYMENT -> "납품 대금 +" + moneyText.format(contract.currentRevenue());
                        case ACTIVE, RENEWAL_OFFERED -> "월 이용료 +" + moneyText.format(contract.getMonthlyFee());
                        default -> "위약금 -" + moneyText.format(contract.currentCost());
                    };
                    long renewalFee = contract.getSlaViolations() == 1
                            ? contract.getMonthlyFee() * 90 / 100 : contract.getMonthlyFee();
                    return new CompanyCustomerContractView.ActiveContract(
                            contract.getId(), status,
                            contract.getClientName() + " · " + contract.getProjectName(),
                            detail, amount, progress,
                            contract.getStatus() == CompanyCustomerContractStatus.RENEWAL_OFFERED,
                            contract.getStatus() == CompanyCustomerContractStatus.RENEWAL_OFFERED
                                    ? "갱신 월 이용료 " + moneyText.format(renewalFee) : "",
                            contract.getStatus() == CompanyCustomerContractStatus.RENEWAL_OFFERED
                                    ? companyClientBoardAssembler.renewalOutlook(company, contract, renewalFee, infrastructure) : null
                    );
                })
                .toList();
    }

    private List<CompanyCustomerContractView.Offer> customerContractOffers(
            PlayerCompany company,
            CompanyInfrastructureService.InfrastructureSnapshot infrastructure
    ) {
        return companyCustomerContractService.offeredContracts(company).stream()
                .map(contract -> {
                    boolean available = companyCustomerContractService.canAccept(company, contract);
                    String reason = available ? "수락 가능"
                            : company.getActiveMajorWorkCount() + 2
                                    > companyWorkforceService.companyMajorWorkSlotLimit(company)
                            ? "회사 전체 슬롯 2개 필요"
                            : "제품 조건·계약 한도·부서 여유 중 부족";
                    return new CompanyCustomerContractView.Offer(
                            contract.getId(),
                            contract.getContractType().getDisplayName(),
                            contract.getClientName(),
                            contract.getProjectName(),
                            "성능 " + contract.getRequiredBenchmark()
                                    + " · 안정성 " + contract.getRequiredStability()
                                    + " · 보안성 " + contract.getRequiredSecurity(),
                            moneyText.format(contract.getConstructionFee()),
                            moneyText.format(contract.getMonthlyFee()),
                            contract.getContractDurationMonths() + "개월",
                            contract.getContractType().hasRiskRules()
                                    ? "기한 " + contract.getBuildDeadlineMonths() + "개월" : "기한 없음",
                            contract.getContractType().hasRiskRules()
                                    ? "구축 기한 " + contract.getBuildDeadlineMonths() + "개월 · 3개월 늦으면 실패 · 약속 위반 2회면 중도 종료" : "튜토리얼 안전계약",
                            Math.max(0, contract.getExpiresMarketMonth()
                                    - company.getMarketMonthsProcessed()) + "개월 남음",
                            available,
                            reason,
                            companyClientBoardAssembler.capacityWarning(
                                    company, contract.getMonthlyFee(), infrastructure),
                            companyClientBoardAssembler.outlook(company, contract, infrastructure,
                                    available ? companyCustomerContractService.expectedBuildMonths(company, contract) : 0)
                    );
                })
                .toList();
    }

    private String percent(long value, long total) {
        return total == 0 ? "0.0%" : String.format("%.1f%%", value * 100.0 / total);
    }

    private Map<String, CompanyWorkforceView> workforceViews(
            PlayerCompany company,
            List<CompanyDepartment> departments,
            List<CompanyCoreEmployee> coreEmployees
    ) {
        Map<String, CompanyWorkforceView> views = new LinkedHashMap<>();
        boolean hasHrDepartment = departments.stream()
                .anyMatch(d -> d.getDepartmentType() == CompanyDepartmentType.HR_ORGANIZATION);
        int remainingMonthlyHires = companyWorkforceService.remainingMonthlyHireLimit(company);
        int remainingOrgSlots = companyWorkforceService.remainingOrganizationSlots(company);
        int orgLimit = companyWorkforceService.organizationLimit(company);
        int activeCoreCount = (int) coreEmployees.stream().filter(e -> !e.isResigned()).count();
        int globalQuickHireMax = Math.min(remainingMonthlyHires, remainingOrgSlots);
        String hrHiringAdvice = companyWorkforceService.hrHiringAdvice(company);
        for (CompanyDepartment department : departments) {
            int maxApproved = companyWorkforceService.maximumApprovedHeadcount(
                    company, department, activeCoreCount, departments, orgLimit);
            int committed = department.getGeneralEmployeeCount() + department.getPendingHireCount();
            int vacancy = Math.max(0, department.getApprovedHeadcount() - committed);
            int deptQuickHireMax = Math.min(globalQuickHireMax, Math.max(0, maxApproved - committed));
            int availableToHire = Math.min(vacancy, deptQuickHireMax);
            long feeRaw = companyWorkforceService.hiringFeePerPerson(company, department.getDepartmentType(), hasHrDepartment);
            long monthlyCostRaw = companyWorkforceService.effectiveGeneralMonthlyCost(company, department.getDepartmentType());
            long severancePerPerson = Math.multiplyExact(
                    companyWorkforceService.generalMonthlySalary(company, department.getDepartmentType()), 2L);
            var leader = coreEmployees.stream()
                    .filter(e -> e.isActive() && e.isTeamLeader() && e.getDepartmentType() == department.getDepartmentType())
                    .findFirst();
            int recommended = companyWorkforceService.recommendedHireCount(company, department, deptQuickHireMax);
            String unavailableReason = "";
            if (remainingOrgSlots <= 0) {
                unavailableReason = "전사 조직관리 한도(" + orgLimit + "명)에 도달했습니다. 인사조직팀에서 조직관리 시스템을 확장하세요.";
            } else if (remainingMonthlyHires <= 0) {
                unavailableReason = companyWorkforceService.monthlyHireLimit(company) == 0 ? hrHiringAdvice
                        : ("이번 달 채용 가능 한도를 모두 사용했습니다. 다음 월 정산 후 추가 채용할 수 있습니다. "
                        + hrHiringAdvice).strip();
            } else if (deptQuickHireMax <= 0) {
                unavailableReason = "해당 부서의 최대 승인 정원(" + maxApproved + "명)에 도달했습니다.";
            }
            String key = departmentKey(department.getDepartmentType());
            views.put(key, new CompanyWorkforceView(
                    department.getDepartmentType().name(),
                    department.getGeneralEmployeeCount(),
                    department.getAdaptingEmployeeCount(),
                    department.getPendingHireCount(),
                    department.getApprovedHeadcount(),
                    maxApproved,
                    availableToHire,
                    remainingMonthlyHires,
                    remainingOrgSlots,
                    orgLimit,
                    deptQuickHireMax,
                    recommended,
                    moneyText.format(feeRaw),
                    feeRaw,
                    moneyText.format(monthlyCostRaw),
                    monthlyCostRaw,
                    unavailableReason,
                    department.getLastGeneralResignations(),
                    String.format("%.1f%%", department.getLastGeneralResignationRate() * 100),
                    leader.isPresent(),
                    department.getLeaderDirective(),
                    department.getLeaderDirectiveLabel() + leader.filter(e -> !e.isContributing())
                            .map(e -> " · 팀장 연수 " + e.getTrainingMonthsRemaining() + "개월 남음, 끝나면 적용").orElse(""),
                    moneyText.format(severancePerPerson),
                    department.isAutonomousMode()
            ));
        }
        return views;
    }

    private CompanyCashFlowSummaryView buildCashFlowSummary(
            PlayerCompany company,
            List<com.game.buildingstory.domain.CompanyMonthlySettlement> monthlySettlements
    ) {
        var recentTx = CompanyReadCache.forCompany(company.getId(), "recentCashTransactions",
                () -> companyCashLedgerService.recentTransactions(company));
        List<CompanyCashFlowSummaryView.LedgerRow> ledgerRows = recentTx.stream()
                .limit(15)
                .map(tx -> {
                    String flowLabel = tx.getFlowType() == null ? "기타" : switch (tx.getFlowType()) {
                        case OPERATING -> "영업";
                        case INVESTING -> "투자";
                        case FINANCING -> "재무";
                    };
                    boolean inflow = tx.getAmount() >= 0;
                    String amountText = (inflow ? "+" : "-") + moneyText.format(Math.abs(tx.getAmount()));
                    return new CompanyCashFlowSummaryView.LedgerRow(
                            com.game.buildingstory.domain.GameCalendar.dateText(tx.getElapsedDay()),
                            flowLabel,
                            tx.getDescription(),
                            amountText,
                            inflow
                    );
                })
                .toList();

        if (monthlySettlements == null || monthlySettlements.isEmpty()) {
            return new CompanyCashFlowSummaryView(
                    false,
                    "첫 월 정산 대기 중",
                    "-", "-", "-", "", "-", "-", "",
                    List.of(),
                    ledgerRows
            );
        }

        var latest = monthlySettlements.getFirst();
        long totalRev = latest.getTotalRevenue();
        long payroll = latest.getPayrollCost();
        long cloud = latest.getCloudCost();
        long dev = latest.getDevelopmentCost();
        long mkt = latest.getMarketingCost();
        long other = Math.max(0L, latest.getPlatformCost() + latest.getProjectCost()
                + latest.getContractCost() + latest.getIncidentCost());
        long totalExp = Math.max(1L, payroll + cloud + dev + mkt + other);

        List<CompanyCashFlowSummaryView.CostRow> costRows = List.of(
                new CompanyCashFlowSummaryView.CostRow("인건비 (일반+핵심+복리)", moneyText.format(payroll),
                        (int) Math.round(payroll * 100.0 / totalExp), "warn"),
                new CompanyCashFlowSummaryView.CostRow("클라우드·연산 인프라", moneyText.format(cloud),
                        (int) Math.round(cloud * 100.0 / totalExp), "muted"),
                new CompanyCashFlowSummaryView.CostRow("제품 개발비 (R&D)", moneyText.format(dev),
                        (int) Math.round(dev * 100.0 / totalExp), "good"),
                new CompanyCashFlowSummaryView.CostRow("마케팅·홍보비", moneyText.format(mkt),
                        (int) Math.round(mkt * 100.0 / totalExp), "good"),
                new CompanyCashFlowSummaryView.CostRow("플랫폼·사업·장애 기타", moneyText.format(other),
                        (int) Math.round(other * 100.0 / totalExp), "danger")
        );

        long op = latest.getOperatingProfit();
        long ni = latest.getNetIncome();
        String opMargin = totalRev > 0 ? String.format("영업이익률 %.1f%%", op * 100.0 / totalRev) : "매출 집계 전";
        return new CompanyCashFlowSummaryView(
                true,
                latest.getGameYear() + "년 " + latest.getGameMonth() + "월 결산 기준",
                moneyText.format(totalRev),
                moneyText.format(payroll + cloud + dev + mkt + other),
                (op >= 0 ? "+" : "-") + moneyText.format(Math.abs(op)),
                op >= 0 ? "good" : "danger",
                opMargin,
                (ni >= 0 ? "+" : "-") + moneyText.format(Math.abs(ni)),
                ni >= 0 ? "good" : "danger",
                costRows,
                ledgerRows
        );
    }

    private Map<String, CompanyCoreTalentView> coreTalentViews(PlayerCompany company, int elapsedDays) {
        Map<String, CompanyCoreTalentView> views = new LinkedHashMap<>();
        int hrExpertise = companyTutorialService.departments(company).stream()
                .anyMatch(department -> department.getDepartmentType() == CompanyDepartmentType.HR_ORGANIZATION)
                ? companyWorkforceService.departmentExpertise(company, CompanyDepartmentType.HR_ORGANIZATION)
                : -1;
        for (CompanyDepartment department : companyTutorialService.departments(company)) {
            var type = department.getDepartmentType();
            var employees = companyWorkforceService.allEmployees(company, type);
            var deptLoad = companyWorkforceService.departmentLoad(company, department);
            int deptExpertise = companyWorkforceService.departmentExpertise(company, type);
            int capBoostPct = (int) Math.round((deptExpertise / 200.0) / 0.75 * 100.0);
            String expertiseCapacityBonus = deptExpertise == 0
                    ? "핵심인재 미배치 (기본 처리능력 75%)"
                    : "부서 전문성 " + deptExpertise + "점 → 처리능력 +" + capBoostPct + "% 증폭";

            var appointedLeader = employees.stream().filter(CompanyCoreEmployee::isTeamLeader).findFirst();
            boolean leaderAppointed = appointedLeader.isPresent();
            String leaderStatusTitle;
            String leaderStatusReason;
            if (leaderAppointed) {
                var ldr = appointedLeader.get();
                double ldrBonus = 5.0 + ldr.getLeadership() / 10.0;
                if (ldr.isContributing()) {
                    leaderStatusTitle = "팀장 배치 중 · " + ldr.getName() + String.format(" (처리능력 +%.1f%%)", ldrBonus);
                    leaderStatusReason = "리더십 " + ldr.getLeadership() + " 반영 · 팀장 지휘 방침(품질/속도) 활성화됨";
                } else {
                    leaderStatusTitle = "팀장 연수 중 · " + ldr.getName() + " (" + ldr.getTrainingMonthsRemaining() + "개월 남음)";
                    leaderStatusReason = "연수가 끝날 때까지 팀장 보너스와 지휘 방침이 쉽니다. 방침은 미리 골라 둘 수 있습니다.";
                }
            } else {
                leaderStatusTitle = "팀장 미배치";
                var eligible = employees.stream()
                        .filter(e -> e.isActive() && e.getGrade() >= 5 && e.getLeadership() >= 40)
                        .findFirst();
                if (eligible.isPresent()) {
                    leaderStatusReason = eligible.get().getName() + " 님이 임명 조건(5등급·리더십 40+)을 충족했습니다! 아래에서 [팀장 임명]을 눌러주세요.";
                } else if (employees.isEmpty()) {
                    leaderStatusReason = "임명 조건: 5등급 & 리더십 40 이상. 먼저 핵심인재를 채용해 경험치를 쌓아 5등급으로 육성하세요.";
                } else {
                    var best = employees.stream()
                            .max(java.util.Comparator.comparingInt(CompanyCoreEmployee::getGrade)
                                    .thenComparingInt(CompanyCoreEmployee::getLeadership))
                            .orElse(employees.getFirst());
                    String lack = best.getGrade() < 5
                            ? ("현재 최고 " + best.getName() + " " + best.getGrade() + "등급 → 5등급 승급 필요 (연수·프로젝트로 경험치 획득)")
                            : ("현재 최고 " + best.getName() + " 리더십 " + best.getLeadership() + " → 리더십 40 이상 인재 필요");
                    leaderStatusReason = "임명 조건: 5등급 & 리더십 40 이상 · " + lack;
                }
            }

            String key = departmentKey(type);
            views.put(key, new CompanyCoreTalentView(
                    employees.size(),
                    5,
                    deptExpertise,
                    expertiseCapacityBonus,
                    leaderAppointed,
                    leaderStatusTitle,
                    leaderStatusReason,
                    employees.stream().map(employee -> {
                        boolean canLead = employee.isActive() && employee.getGrade() >= 5 && employee.getLeadership() >= 40;
                        String leadBlockReason = !employee.isActive() ? "입사 대기 중"
                                : employee.getGrade() < 5 ? "5등급 필요"
                                : employee.getLeadership() < 40 ? "리더십 40 필요"
                                : "";
                        String riskHint = employee.getResignationRisk() >= 60
                                ? (deptLoad.utilizationPercent() >= 110
                                    ? "부서 과부하 누적 · 인력 증원 권장"
                                    : "처우/적합도 관리 필요 · 80 이상 시 퇴사 협상")
                                : "안정적 · 과부하·연봉 격차 시 위험 상승";
                        int currentMonth = Math.max(1, company.getMarketMonthsProcessed());
                        boolean canInterview = employee.canInterviewAt(currentMonth);
                        int trust = employee.getInterviewTrust();
                        String interviewPersona = switch (type) {
                            case AI_DEVELOPMENT -> employee.isTeamLeader() ? "기술 아키텍트 팀장" : "핵심 AI 연구원";
                            case SALES_MARKETING -> employee.isTeamLeader() ? "그로스 총괄 팀장" : "핵심 사업개발 매니저";
                            case SERVICE_OPERATIONS -> employee.isTeamLeader() ? "SRE 인프라 팀장" : "핵심 운영·보안 엔지니어";
                            case HR_ORGANIZATION -> employee.isTeamLeader() ? "피플·컬처 팀장" : "핵심 HR 파트너";
                            case STRATEGY_FINANCE -> employee.isTeamLeader() ? "전략·IR 팀장" : "핵심 재무 애널리스트";
                        };
                        String interviewPrompt;
                        if (employee.getResignationRisk() >= 60) {
                            interviewPrompt = "대표님, 솔직히 말씀드리겠습니다. 최근 강도와 처우를 두고 타사 제안까지 고민 중입니다. 대표님의 진심을 듣고 싶습니다.";
                        } else if (trust >= 70) {
                            interviewPrompt = "대표님, 지난 면담 이후 신뢰가 깊어졌습니다. 이번 분기에 우리 " + type.displayName() + "이 한 단계 더 도약할 방안을 제안드리고 싶습니다.";
                        } else if (employee.isTeamLeader()) {
                            interviewPrompt = "대표님, " + type.displayName() + " 팀원들의 사기와 다음 로드맵 우선순위에 대해 직접 결단을 여쭙고 싶습니다.";
                        } else {
                            interviewPrompt = switch (type) {
                                case AI_DEVELOPMENT -> "대표님, 모델 성능 개선과 기술부채 정리 사이에서 제가 어떤 역할에 집중하면 좋을지 방향을 듣고 싶습니다.";
                                case SALES_MARKETING -> "대표님, 경쟁사 공세가 만만치 않습니다. 현장에서 더 공격적으로 뛸 수 있는 권한과 전략을 논의하고 싶습니다.";
                                case SERVICE_OPERATIONS -> "대표님, 트래픽이 늘어나는 만큼 안정성과 보안 투자가 절실합니다. 제 커리어와 팀 방향을 상의드리고 싶습니다.";
                                default -> "대표님, 다음 분기 제 역할과 커리어 성장 방향에 대해 직접 조언을 구하고 싶습니다.";
                            };
                        }
                        int contribScore = (int) Math.round(employee.getAbility() * employee.gradeEfficiency()
                                * (0.9 + employee.getOrganizationFit() / 500.0) / 1.35);
                        double leaderBonusPct = 5.0 + employee.getLeadership() / 10.0;
                        String impactSummary = employee.isTeamLeader() && !employee.isContributing()
                                ? String.format("연수 중이라 부서 기여가 없음 · 복귀하면 팀장 보너스 처리능력 +%.1f%%", leaderBonusPct)
                                : employee.isTeamLeader()
                                ? String.format("전문성 기여 약 %d점 · 팀장 보너스 처리능력 +%.1f%% 적용 중", contribScore, leaderBonusPct)
                                : (employee.getLeadership() >= 40
                                    ? String.format("전문성 기여 약 %d점 · 5등급 팀장 임명 시 처리능력 +%.1f%%", contribScore, leaderBonusPct)
                                    : String.format("전문성 기여 약 %d점 · 실무 전문가형 (리더십 %d)", contribScore, employee.getLeadership()));
                        return new CompanyCoreTalentView.Employee(
                                employee.getId(), employee.getName(), employee.getGrade(), employee.getAbility(),
                                employee.getLeadership(), growthSpeedText(employee.getGrowthSpeed(), hrExpertise),
                                employee.getTrainingMonthsRemaining() > 0
                                        ? "전문 연수 " + employee.getTrainingMonthsRemaining() + "개월"
                                        : employee.getResignationNoticeMonths() > 0
                                        ? "퇴사 협상" : (employee.isActive() ? "재직" : "입사 대기"),
                                employee.isTeamLeader(),
                                canLead,
                                leadBlockReason,
                                employee.getResignationRisk(), employee.getResignationNoticeMonths() > 0,
                                moneyText.format(employee.retentionBonusCost()),
                                riskHint,
                                employee.canStartTraining(elapsedDays),
                                moneyText.format(employee.trainingCost()),
                                canInterview,
                                trust,
                                moneyText.format(employee.interviewBonusCost()),
                                interviewPrompt,
                                interviewPersona,
                                impactSummary
                        );
                    }).toList(),
                    companyWorkforceService.availableCandidates(company, type).stream()
                            .map(candidate -> {
                                String preview = candidate.leadership() >= 40
                                        ? String.format("능력 %d(부서 전문성↑) · 리더십 %d(5등급 팀장 시 +%.1f%%)",
                                        candidate.ability(), candidate.leadership(), 5.0 + candidate.leadership() / 10.0)
                                        : String.format("능력 %d(부서 전문성·처리능력 상승) · 실무 집중형", candidate.ability());
                                return new CompanyCoreTalentView.Candidate(
                                        candidate.key(), candidate.name(), candidate.specialty(), candidate.grade(),
                                        candidate.ability(), candidate.leadership(),
                                        growthSpeedText(candidate.growthSpeed(), hrExpertise),
                                        moneyText.format(candidate.annualSalary()),
                                        moneyText.format(candidate.signingBonus()),
                                        preview
                                );
                            }).toList()
            ));
        }
        return views;
    }

    private CompanyGrowthProgressView growthProgress(PlayerCompany company, CompanyGuidance.Flow flow) {
        CompanyGrowthStage current = company.getGrowthStage();
        CompanyGrowthStage[] stages = CompanyGrowthStage.values();
        if (current == CompanyGrowthStage.GLOBAL) {
            return new CompanyGrowthProgressView(
                    current.getDisplayName(), "최고 단계",
                    moneyText.format(company.getMonthlyRecurringRevenue()), "-", "-",
                    100, formatPeople(company.getPaidUsers()), "-", "-",
                    100, 2, "현재값 · 최고 단계", "모든 성장단계 기능 개방", true, "", ""
            );
        }

        CompanyGrowthStage next = stages[current.ordinal() + 1];
        var reports = companySettlementService.quarterlyReports(company);
        long recurringRevenue = reports.isEmpty()
                ? company.getMonthlyRecurringRevenue()
                : reports.getFirst().getRecurringRevenueAtEnd();
        long paidUsers = reports.isEmpty()
                ? company.getPaidUsers()
                : reports.getFirst().getPaidUsersAtEnd();
        int qualifiedQuarters = (int) reports.stream().limit(2)
                .filter(report -> next.qualifies(
                        report.getRecurringRevenueAtEnd(), report.getPaidUsersAtEnd()))
                .count();
        String basisText = reports.isEmpty() ? "현재값 · 첫 분기 확정 전" : "최근 확정 분기말 기준";
        return new CompanyGrowthProgressView(
                current.getDisplayName(),
                next.getDisplayName(),
                moneyText.format(recurringRevenue),
                moneyText.format(next.getRequiredRecurringRevenue()),
                moneyText.format(Math.max(0, next.getRequiredRecurringRevenue() - recurringRevenue)),
                progressPercent(recurringRevenue, next.getRequiredRecurringRevenue()),
                formatPeople(paidUsers),
                formatPeople(next.getRequiredPaidUsers()),
                formatPeople(Math.max(0, next.getRequiredPaidUsers() - paidUsers)),
                progressPercent(paidUsers, next.getRequiredPaidUsers()),
                qualifiedQuarters,
                basisText,
                next.getUnlockSummary(),
                false,
                flow.operationsLimited() ? "운영팀 늘리기" : flow.cloudLimited() ? "클라우드 늘리기" : "영업·마케팅 확인",
                flow.operationsLimited() ? "operations:workforce" : flow.cloudLimited() ? "compute:cloud" : "sales:work"
        );
    }

    private CompanyDashboardView.OperationItem liveDepartment(Player player, PlayerCompany company, CompanyDepartment department,
                                                              CompanyInfrastructureService.InfrastructureSnapshot infrastructure) {
        CompanyDepartmentType type = department.getDepartmentType();
        var employees = companyWorkforceService.employees(company, type);
        int expertise = companyWorkforceService.departmentExpertise(company, type);
        var load = companyWorkforceService.departmentLoad(company, department);
        // 업무량은 적어도 이용자 한도에 막힌 운영팀을 "인력 과잉"으로 보이게 하지 않는다.
        boolean userLimitReached = type == CompanyDepartmentType.SERVICE_OPERATIONS && infrastructure.operationsBottlenecked();
        String loadStatus = userLimitReached ? "이용자 한도" : load.status();
        String loadTone = userLimitReached ? "danger" : load.tone();
        String key = departmentKey(type);
        String description = switch (type) {
            case AI_DEVELOPMENT -> "모델 성능·제품 개발";
            case SALES_MARKETING -> "이용자·기업계약 확보";
            case SERVICE_OPERATIONS -> "서비스 안정성·고객지원";
            case HR_ORGANIZATION -> "채용·교육·조직 효율";
            case STRATEGY_FINANCE -> "예산·분석·계약 검토";
        };
        CompanyDashboardView.Secretary secretary = companySecretary(player, company, type);
        String teamLeader = companyWorkforceService.teamLeader(company, type)
                .map(employee -> employee.getName() + (employee.isContributing() ? "" : " (연수 중)"))
                .orElse("팀장 없음");
        int pendingCoreEmployees = (int) companyWorkforceService.allEmployees(company, type).stream()
                .filter(employee -> !employee.isActive())
                .count();
        int pendingEmployees = Math.addExact(department.getPendingHireCount(), pendingCoreEmployees);
        return operation(key, "부서", type.displayName() + " (전문성 : " + expertise + ")", description, loadStatus, loadTone, teamLeader,
                "핵심 " + employees.size() + " · 일반 " + department.getGeneralEmployeeCount()
                        + (pendingEmployees > 0 ? " (입사대기 " + pendingEmployees + ")" : ""),
                "업무량 " + load.totalWorkload() + " / " + load.capacity(),
                (int) Math.round(load.utilizationPercent()),
                metrics(
                        metric("부서 전문성", String.valueOf(expertise), "핵심인재 가중 합산", expertise >= 50 ? "good" : "warn"),
                        metric("월 처리능력", String.valueOf(load.capacity()), "일반인력·숙련·전문성", ""),
                        metric("현재 업무량", String.valueOf(load.totalWorkload()), "기본 " + load.baseWorkload() + " · 주요 " + load.allocatedMajorWorkload(), ""),
                        metric("부서 가동률", Math.round(load.utilizationPercent()) + "%",
                                userLimitReached ? "업무량 기준 · 이용자 한도와 별개" : load.status(), loadTone),
                        metric("신규 가용능력", String.valueOf(load.availableCapacity()), "처리능력 100% 기준", ""),
                        metric("부서 슬롯", load.usedSlots() + " / " + load.slotLimit(), "남은 " + load.availableSlots() + "개", ""),
                        metric("일반인력", department.getGeneralEmployeeCount() + "명", "승인 정원 " + department.getApprovedHeadcount() + "명", ""),
                        metric("일반 평균숙련", String.valueOf(department.getAverageGeneralSkill()),
                                generalSkillTierLabel(department.getAverageGeneralSkill()), ""),
                        metric("핵심 월급", moneyText.format(companyWorkforceService.allEmployees(company, type).stream()
                                .filter(CompanyCoreEmployee::isActive).mapToLong(CompanyCoreEmployee::monthlySalary).sum()), "연수 중인 사람 포함", "")
                ), secretary);
    }

    private CompanyDashboardView.Secretary companySecretary(
            Player player,
            PlayerCompany company,
            CompanyDepartmentType type
    ) {
        String key = companySecretaryService.secretaryKey(type);
        var owned = gameService.ownedSecretaries(player).stream()
                .filter(secretary -> secretary.getSecretaryKey().equals(key))
                .findFirst();
        var profile = secretaryDisplay.profile(player, key);
        if (owned.isEmpty()) {
            return secretary("미배치", type.displayName(), profile.imagePath(), "미배치", "효과 없음", "담당 비서를 배치하면 부서 고유 효과가 적용됩니다.");
        }
        int effectPercent = companySecretaryService.effectPercent(company, type);
        String effect = switch (type) {
            case AI_DEVELOPMENT -> "제품 개발기간 " + effectPercent + "% 감소";
            case SALES_MARKETING -> "홍보 효과 " + effectPercent + "% 증가";
            case SERVICE_OPERATIONS -> "장애 발생률 " + effectPercent + "% 감소";
            case HR_ORGANIZATION -> "핵심인재 성장속도 " + effectPercent + "% 증가";
            case STRATEGY_FINANCE -> "재무 전망 오차 " + effectPercent + "% 감소 · 법인세 "
                    + companySecretaryService.corporateTaxReductionPercent(company) + "% 감면";
        };
        String shortRole = switch (type) {
            case AI_DEVELOPMENT -> "AI개발";
            case SALES_MARKETING -> "영업마케팅";
            case SERVICE_OPERATIONS -> "서비스운영";
            case HR_ORGANIZATION -> "인사조직";
            case STRATEGY_FINANCE -> "전략재무";
        };
        return secretary(profile.name() + " · " + shortRole, type.displayName(), profile.imagePath(),
                companyProficiencyText(owned.get()), effect, companyProficiencyAdvice(owned.get()));
    }

    private CompanyDelegationView delegation(
            Player player,
            PlayerCompany company,
            List<CompanyDepartment> departments,
            Map<String, List<CompanyDepartmentActionService.DepartmentActionView>> actionsByKey,
            List<CompanyCoreEmployee> coreEmployees,
            Map<String, com.game.buildingstory.domain.OwnedSecretary> secMap,
            boolean unpaid,
            boolean cashReady,
            long essentialMonthlyCost,
            long safetyCash,
            boolean listed,
            String cashText,
            String spendableText
    ) {
        var last = com.game.buildingstory.service.CompanyDelegationResult.decode(company.getLastDelegationResult());
        boolean hasHighRiskCore = coreEmployees.stream()
                .anyMatch(employee -> !employee.isResigned() && employee.getResignationRisk() >= 35);
        var preview = (!unpaid && !company.isOperationsSuspended())
                ? companyDepartmentActionService.previewAutonomousActions(
                        company, departments, secMap, hasHighRiskCore, essentialMonthlyCost, safetyCash, listed)
                : null;
        CompanyDepartmentType priorityDept = company.getDelegationPriorityDepartment();
        int monthSeed = company.getMarketMonthsProcessed() + player.getMonth();

        Map<String, CompanyDelegationView.Row> rows = new LinkedHashMap<>();
        for (CompanyDepartment department : departments) {
            CompanyDepartmentType type = department.getDepartmentType();
            String key = departmentKey(type);
            String secretaryKey = companySecretaryService.secretaryKey(type);
            com.game.buildingstory.domain.OwnedSecretary ownedSec = secMap.get(secretaryKey);
            var profile = secretaryDisplay.profile(player, secretaryKey);
            boolean hasSecretary = ownedSec != null;
            var trustInfo = CompanySecretaryService.trustDiscountInfo(ownedSec);
            var planState = preview == null ? null : preview.states().get(type);
            int plannedOrder = (planState != null && planState.planned()) ? planState.plannedOrder() : 0;
            boolean prioritized = department.isAutonomousMode() && priorityDept == type && hasSecretary && !unpaid;
            boolean canPrioritize = department.isAutonomousMode() && hasSecretary && !unpaid && !company.isOperationsSuspended();

            String speech = "";
            if (hasSecretary) {
                com.game.buildingstory.service.CompanyDelegationLines.SpeechSituation sit;
                if (unpaid) {
                    sit = com.game.buildingstory.service.CompanyDelegationLines.SpeechSituation.UNPAID;
                } else if (!department.isAutonomousMode()) {
                    sit = com.game.buildingstory.service.CompanyDelegationLines.SpeechSituation.MANUAL;
                } else if (prioritized) {
                    sit = com.game.buildingstory.service.CompanyDelegationLines.SpeechSituation.PRIORITIZED;
                } else if (planState != null && planState.holdOutcome() == com.game.buildingstory.service.CompanyDelegationResult.Outcome.CASH) {
                    sit = com.game.buildingstory.service.CompanyDelegationLines.SpeechSituation.CASH_SHORT;
                } else if (planState != null && (planState.holdOutcome() == com.game.buildingstory.service.CompanyDelegationResult.Outcome.MAXED
                        || planState.holdOutcome() == com.game.buildingstory.service.CompanyDelegationResult.Outcome.TRADEOFF)) {
                    sit = com.game.buildingstory.service.CompanyDelegationLines.SpeechSituation.MAXED;
                } else if (planState != null && planState.urgent()) {
                    sit = com.game.buildingstory.service.CompanyDelegationLines.SpeechSituation.URGENT;
                } else {
                    sit = com.game.buildingstory.service.CompanyDelegationLines.SpeechSituation.WAITING;
                }
                String actionKey = planState != null ? planState.actionKey() : "";
                speech = com.game.buildingstory.service.CompanyDelegationLines.speech(
                        type, sit, company, actionKey, hasHighRiskCore, monthSeed + type.ordinal());
            }

            List<String> dutyNames = CompanyDepartmentActionService.autonomousActionKeys(company, type, hasHighRiskCore).stream()
                    .map(k -> com.game.buildingstory.service.CompanyDelegationLines.shortTitleByKey(k, k))
                    .toList();

            rows.put(key, CompanyDelegationView.Row.of(
                    type.name(), type.displayName(),
                    hasSecretary ? profile.name() : "", profile.imagePath(),
                    department.isAutonomousMode(), last, last == null ? null : last.entries().get(type),
                    dutyNames, speech, plannedOrder, prioritized, canPrioritize, trustInfo));
        }
        return CompanyDelegationView.of(rows, last, company.getMarketMonthsProcessed(), unpaid,
                company.isOperationsSuspended(), cashReady, cashText, spendableText, preview, moneyText);
    }

    private CompanyExecutiveOfficeView executiveOffice(
            Player player,
            PlayerCompany company,
            CompanyDashboardView dashboard,
            CompanyFinanceService.FinanceView financeView,
            CompanyIpoOverview ipoOverview
    ) {
        var bottleneck = dashboard.departments().stream()
                .max(java.util.Comparator.comparingInt(CompanyDashboardView.OperationItem::progressPercent));
        int highestUtilization = bottleneck
                .map(CompanyDashboardView.OperationItem::progressPercent)
                .orElse(0);
        int averageUtilization = (int) Math.round(dashboard.departments().stream()
                .mapToInt(CompanyDashboardView.OperationItem::progressPercent)
                .average()
                .orElse(0));
        int effectPercent = companySecretaryService.chiefEffectPercent(company);
        String status = highestUtilization >= 100 ? "조정 필요"
                : highestUtilization >= 85 ? "주의" : "정상";
        String tone = highestUtilization >= 100 ? "danger"
                : highestUtilization >= 85 ? "warn" : "good";
        String advice = bottleneck
                .map(item -> item.name() + " 가동률이 " + item.progressPercent()
                        + "%로 가장 높습니다. "
                        + executiveRecommendation(item.status(), item.progressPercent()))
                .orElse("출범한 부서가 없습니다.");
        CompanyDashboardView.Secretary chiefSecretary =
                chiefSecretary(player, company, effectPercent, advice);
        CompanyDashboardView.OperationItem operation = operation(
                "executive-office",
                "대표실",
                "대표실·총괄",
                "전사 조정·병목 분석·부서 업무 지시",
                status,
                tone,
                "플레이어 / " + chiefSecretary.name(),
                "총괄 비서 1명",
                "전체 처리능력 +" + effectPercent + "%",
                highestUtilization,
                metrics(
                        metric("최고 가동률", highestUtilization + "%",
                                bottleneck.map(CompanyDashboardView.OperationItem::name).orElse("부서 없음"), tone),
                        metric("평균 가동률", averageUtilization + "%",
                                dashboard.departments().size() + "개 부서 기준", ""),
                        metric("전사 처리능력", "+" + effectPercent + "%",
                                "모든 부서 월 처리능력", "good"),
                        metric("핵심인재 성장", "+" + effectPercent + "%",
                                "정상 운영 월 성장속도", "good")
                ),
                chiefSecretary
        );
        List<CompanyExecutiveOfficeView.DepartmentCommand> commands = dashboard.departments().stream()
                .map(item -> new CompanyExecutiveOfficeView.DepartmentCommand(
                        item.name(),
                        executiveCommandTarget(item.key(), item.progressPercent()),
                        item.status(),
                        item.tone(),
                        executiveRecommendation(item.status(), item.progressPercent())
                ))
                .toList();
        return new CompanyExecutiveOfficeView(
                operation,
                commands,
                executiveCompanyProfile(player, company, financeView, ipoOverview));
    }

    private CompanyExecutiveOfficeView.CompanyProfile executiveCompanyProfile(
            Player player,
            PlayerCompany company,
            CompanyFinanceService.FinanceView financeView,
            CompanyIpoOverview ipoOverview
    ) {
        boolean listed = ipoOverview != null && ipoOverview.isListed();
        var quote = listed
                ? gameService.selectedStockQuote(player, CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY)
                : null;
        long enterpriseValue = financeView == null || financeView.valuation() == null
                ? 0
                : financeView.valuation().getEnterpriseValue();
        int establishedMonths = Math.max(1,
                (player.getElapsedDays() - company.getEstablishedElapsedDay()) / 30 + 1);
        return new CompanyExecutiveOfficeView.CompanyProfile(
                company.getGrowthStage().getDisplayName(),
                "설립 " + establishedMonths + "개월차",
                "서울",
                enterpriseValue <= 0 ? "산정 전" : moneyText.format(enterpriseValue),
                listed ? "상장기업" : ipoStatusLabel(ipoOverview),
                listed ? quote.currentPriceText() : "상장 전",
                listed ? quote.marketCapText() : "상장 전",
                shareCountText(company.getIssuedShares()),
                shareCountText(company.getPlayerShares()),
                String.format("%.1f%%", company.getPlayerOwnershipPercent()),
                listed ? quote.listingDateText() : "-",
                listed ? quote.offerPriceText() : "-",
                listed
        );
    }

    private CompanyDashboardView.Secretary chiefSecretary(
            Player player,
            PlayerCompany company,
            int effectPercent,
            String advice
    ) {
        String key = "secretary-6";
        var owned = gameService.ownedSecretaries(player).stream()
                .filter(secretary -> key.equals(secretary.getSecretaryKey()))
                .findFirst();
        var profile = secretaryDisplay.profile(player, key);
        if (owned.isEmpty()) {
            return secretary("미배치", "대표실·총괄", profile.imagePath(), "미배치",
                    "효과 없음", "총괄비서가 기업에 합류하면 전사 조정 효과가 적용됩니다.");
        }
        return secretary(
                profile.name() + " · 총괄",
                "대표실·총괄",
                profile.imagePath(),
                companyProficiencyText(owned.get()),
                "전체 부서 처리능력·핵심인재 성장속도 " + effectPercent + "% 증가",
                companyProficiencyAdvice(owned.get()) + " " + advice
        );
    }

    private String companyProficiencyText(com.game.buildingstory.domain.OwnedSecretary secretary) {
        int level = secretary.getCompanyProficiencyLevel();
        if (level >= 5) {
            return "기업 숙련도 5단계 · 경력 48/48개월";
        }
        return "기업 숙련도 " + level + "단계 · 경력 "
                + secretary.getCompanyCareerMonths() + "/"
                + secretary.getNextCompanyProficiencyCareerMonths() + "개월";
    }

    private String companyProficiencyAdvice(com.game.buildingstory.domain.OwnedSecretary secretary) {
        if (secretary.getCompanyProficiencyLevel() >= 5) {
            return "최대 숙련도입니다.";
        }
        return "다음 단계까지 정상 운영 " + secretary.getCompanyProficiencyMonthsRemaining()
                + "개월이 필요합니다. 정상 운영 월마다 기업 경력이 1개월 누적됩니다.";
    }

    private List<HrBoardRow> buildHrBoard(
            CompanyDashboardView dashboard,
            Map<String, CompanyWorkforceView> workforceByKey
    ) {
        List<HrBoardRow> rows = new java.util.ArrayList<>();
        for (CompanyDashboardView.OperationItem dept : dashboard.departments()) {
            CompanyWorkforceView wf = workforceByKey.get(dept.key());
            if (wf == null) continue;
            rows.add(new HrBoardRow(
                    dept.key(),
                    wf.departmentType(),
                    dept.name(),
                    wf.currentEmployees(),
                    wf.pendingEmployees(),
                    dept.progressPercent(),
                    dept.status(),
                    dept.tone(),
                    wf.recommendedHireCount(),
                    wf.quickHireMax()
            ));
        }
        return rows;
    }

    private List<MilestoneItem> buildMilestones(
            PlayerCompany company,
            boolean hasProfit,
            CompanyIpoOverview ipoOverview
    ) {
        boolean millionUsers = company.getPaidUsers() >= 1_000_000L;
        boolean funded = company.getSeriesFundingRound() > 0;
        boolean listed = ipoOverview != null && ipoOverview.isListed();
        boolean globalStage = company.getGrowthStage() == CompanyGrowthStage.GLOBAL;
        return List.of(
                new MilestoneItem("법인 설립", company.getCompanyName(), true),
                new MilestoneItem("제품 출시", company.getModelVersionLabel(), company.getTutorialStage().isOperational()),
                new MilestoneItem("첫 월 흑자", hasProfit ? "흑자 달성" : "적자 돌파 도전", hasProfit),
                new MilestoneItem("유료 100만", millionUsers ? "100만 돌파" : String.format("%,d명", company.getPaidUsers()), millionUsers),
                new MilestoneItem("외부 투자",
                        funded ? (company.getSeriesFundingRound() == 1 ? "시리즈 A 완료" : "시리즈 A·B 완료") : "시리즈 A 대기",
                        funded),
                new MilestoneItem("IPO 상장", listed ? "코스피 상장 완료" : "상장 준비", listed),
                new MilestoneItem("글로벌 도약", globalStage ? "글로벌 달성" : company.getGrowthStage().getDisplayName(), globalStage)
        );
    }

    public record HrBoardRow(
            String navKey,
            String departmentType,
            String name,
            int currentEmployees,
            int pendingEmployees,
            int utilizationPercent,
            String status,
            String tone,
            int recommendedHireCount,
            int quickHireMax
    ) {}

    private RivalComparisonView buildRivalComparison(
            PlayerCompany company,
            CompanyMarketService.MarketSnapshot market
    ) {
        String rivalName = switch (company.getStrategicPositioning()) {
            case "FOUNDATION_MODEL" -> "프론티어AI";
            case "MASS_PLATFORM" -> "모두AI";
            case "ENTERPRISE_TRUST" -> "트러스트랩";
            default -> "";
        };
        if (rivalName.isEmpty() || market == null) {
            return new RivalComparisonView(false, company.getStrategicPositioning(), company.getStrategicPositioningLabel(),
                    "", 0, 0, "0.0%", "0.0%", false, "전략 노선을 선택하면 전담 라이벌과 1:1 경쟁 지표가 활성화됩니다.");
        }
        var rival = market.competitors().stream()
                .filter(c -> rivalName.equals(c.name()))
                .findFirst()
                .orElse(null);
        if (rival == null) {
            return new RivalComparisonView(false, company.getStrategicPositioning(), company.getStrategicPositioningLabel(),
                    rivalName, company.getPrototypeBenchmark(), 0,
                    String.format("%.1f%%", company.getMarketShare()), "0.0%", false, "라이벌 시장 데이터 초기화 대기 중");
        }
        boolean leading = company.getPrototypeBenchmark() >= rival.benchmark()
                && company.getMarketShare() >= rival.marketShare();
        String summary = leading
                ? rivalName + " 대비 벤치마크와 점유율 모두 우세!"
                : String.format("%s 대비 벤치마크 %+d점 · 점유율 %+.1f%%p",
                        rivalName, company.getPrototypeBenchmark() - rival.benchmark(),
                        company.getMarketShare() - rival.marketShare());
        return new RivalComparisonView(
                true,
                company.getStrategicPositioning(),
                company.getStrategicPositioningLabel(),
                rivalName,
                company.getPrototypeBenchmark(),
                rival.benchmark(),
                String.format("%.1f%%", company.getMarketShare()),
                String.format("%.1f%%", rival.marketShare()),
                leading,
                summary
        );
    }

    public record RivalComparisonView(
            boolean selected,
            String positioningKey,
            String positioningLabel,
            String rivalName,
            int playerBenchmark,
            int rivalBenchmark,
            String playerShareText,
            String rivalShareText,
            boolean leading,
            String summaryText
    ) {}

    public record MilestoneItem(String title, String detail, boolean achieved) {}

    private String executiveCommandTarget(String departmentKey, int utilizationPercent) {
        // 과부하(100%+) 상태라면 사업 화면 대신 즉시 인력 증원이 가능한 해당 부서로 바로 이동시킨다.
        if (utilizationPercent >= 100) {
            return departmentKey;
        }
        return switch (departmentKey) {
            case "development" -> "core-product";
            case "sales" -> "projects";
            case "operations" -> "compute";
            case "hr" -> "hr";
            case "finance" -> "finance";
            default -> departmentKey;
        };
    }

    private String generalSkillTierLabel(int skill) {
        if (skill >= 80) return "베테랑 조직";
        if (skill >= 60) return "숙련 조직";
        if (skill >= 40) return "중급 조직";
        return "초기 조직";
    }

    private String executiveRecommendation(String status, int utilizationPercent) {
        if (status.contains("이용자 한도")) {
            return "이용자 한도가 찼습니다. 서비스운영팀 채용을 먼저 검토하십시오.";
        }
        if (status.contains("인력 과잉")) {
            return "여유 인력을 활용할 신규 업무를 검토하십시오.";
        }
        if (status.contains("위험") || utilizationPercent >= 115) {
            return "과부하 위험 — 즉시 부서 인력 증원을 우선하십시오.";
        }
        if (status.contains("과부하") || utilizationPercent >= 100) {
            return "업무량 조정 또는 부서 인력 증원이 필요합니다.";
        }
        if (utilizationPercent >= 85) {
            return "신규 착수 전에 진행 업무를 확인하십시오.";
        }
        if (utilizationPercent <= 60) {
            return "추가 업무를 배정할 여유가 있습니다.";
        }
        return "현재 운영을 유지할 수 있습니다.";
    }

    private CompanyDashboardView.ReportItem report(String label, long current, long previous) {
        if (previous == 0) {
            return new CompanyDashboardView.ReportItem(label, moneyText.format(current), "-", "첫 확정", "muted");
        }
        double change = (current - previous) * 100.0 / Math.abs(previous);
        return new CompanyDashboardView.ReportItem(label, moneyText.format(current), moneyText.format(previous),
                String.format("%+.2f%%", change), change >= 0 ? "good" : "danger");
    }

    private CompanyPreparationView preparation(Player player) {
        var readiness = foundationEligibilityService.status(player);
        int satisfiedCount = (player.getCash() >= PlayerCompanyService.MINIMUM_INVESTMENT ? 1 : 0)
                + (readiness.secretariesReady() ? 1 : 0)
                + (readiness.propertyHandoverReady() ? 1 : 0);

        return new CompanyPreparationView(
                player.getCash(),
                moneyText.format(player.getCash()),
                PlayerCompanyService.MINIMUM_INVESTMENT,
                PlayerCompanyService.RECOMMENDED_INVESTMENT,
                PlayerCompanyService.AGGRESSIVE_INVESTMENT,
                PlayerCompanyService.SECRETARY_TRAINING_COST,
                PlayerCompanyService.ESTIMATED_MONTHLY_FIXED_COST,
                PlayerCompanyService.ESTIMATED_DEVELOPMENT_MONTHLY_COST,
                CompanyTutorialService.COMMERCIALIZATION_MONTHS,
                readiness.ownedSecretaryCount(),
                readiness.readySecretaryCount(),
                readiness.propertyManagerCount(),
                satisfiedCount,
                3,
                List.of(
                        new CompanyPreparationView.Requirement("설립 자금", moneyText.format(player.getCash()), "최소 1,500억원", player.getCash() >= PlayerCompanyService.MINIMUM_INVESTMENT, true),
                        new CompanyPreparationView.Requirement("비서 성장", readiness.readySecretaryCount() + " / 6명", "전원 숙련도·호감도 30", readiness.secretariesReady(), true),
                        new CompanyPreparationView.Requirement("부동산 인계", readiness.readyPropertyManagerCount() + " / 6명", "6개 도시 정상 근무", readiness.propertyHandoverReady(), true)
                )
        );
    }

    private CompanyDashboardView previewDashboard(Player player) {
        var development = secretaryDisplay.profile(player, "secretary-2");
        var sales = secretaryDisplay.profile(player, "secretary-3");
        var operations = secretaryDisplay.profile(player, "secretary-1");
        var hr = secretaryDisplay.profile(player, "secretary-4");
        var finance = secretaryDisplay.profile(player, "secretary-5");
        var developmentSecretary = secretary(
                development.label(),
                "AI개발팀",
                development.imagePath(),
                "기업 숙련도 1단계",
                "제품·연구 프로젝트 시간 4% 감소",
                "차세대 모델 연구보다 현재 플랫폼의 안정성과 처리효율을 먼저 보완하는 편이 안전합니다."
        );
        var salesSecretary = secretary(
                sales.label(),
                "영업마케팅팀",
                sales.imagePath(),
                "기업 숙련도 1단계",
                "같은 홍보비의 마케팅 효과 5% 증가",
                "프로 요금제 개방 전에는 일반 이용자 유지율과 첫 기업계약 확보가 우선입니다."
        );
        var operationsSecretary = secretary(
                operations.label(),
                "서비스운영팀",
                operations.imagePath(),
                "기업 숙련도 1단계",
                "장애·서비스 결함 발생률 4% 감소",
                "가동률이 80%를 넘었습니다. 다음 이용자 증가 전에 처리용량 확보가 필요합니다."
        );
        var hrSecretary = secretary(
                hr.label(),
                "인사조직팀",
                hr.imagePath(),
                "부서 출범 준비",
                "핵심 직원 성장속도 5% 증가",
                "개발팀의 업무 여유가 낮습니다. 핵심 인재와 일반 실무인력 채용을 함께 검토해야 합니다."
        );
        var financeSecretary = secretary(
                finance.label(),
                "전략재무팀",
                finance.imagePath(),
                "부서 출범 준비",
                "재무 전망의 예측 오차 10% 감소",
                "현재 투자계획을 반영해도 필수 고정비 18개월분을 보유하고 있습니다."
        );

        List<CompanyDashboardView.OperationItem> departments = List.of(
                operation("development", "부서", "AI개발팀", "모델 성능·제품 개발", "우수", "good", "이준호 · " + development.name(), "2,156 / 2,500명", "AI 성능 +18.7%", 78,
                        metrics(metric("부서 전문성", "82", "핵심 인재 4명", "good"), metric("업무 가동률", "78%", "정상 범위", ""), metric("기술부채", "12", "낮음", "good"), metric("진행 업무", "2 / 3", "1개 여유", "")), developmentSecretary),
                operation("sales", "부서", "영업마케팅팀", "이용자·기업계약 확보", "우수", "good", "최민수 · " + sales.name(), "2,340 / 2,800명", "매출 성장 +15.3%", 72,
                        metrics(metric("부서 전문성", "76", "핵심 인재 3명", "good"), metric("업무 가동률", "72%", "정상 범위", ""), metric("브랜드", "68", "상승 중", "good"), metric("계약 파이프라인", "4건", "검토 2건", "")), salesSecretary),
                operation("operations", "부서", "서비스운영팀", "서비스 안정성·고객지원", "양호", "good", "박지은 · " + operations.name(), "2,987 / 3,200명", "서비스 안정성 +12.3%", 81,
                        metrics(metric("부서 전문성", "73", "핵심 인재 3명", ""), metric("업무 가동률", "81%", "증원 검토", "warn"), metric("서비스 안정성", "94", "양호", "good"), metric("미처리 장애", "0건", "정상", "good")), operationsSecretary),
                operation("hr", "부서", "인사조직팀", "채용·성장·조직 관리", "출범 준비", "muted", "정우혁 · " + hr.name(), "1,245 / 1,500명", "조직 효율 +10.4%", 67,
                        metrics(metric("부서 전문성", "58", "출범 준비", "warn"), metric("업무 가동률", "67%", "정상 범위", ""), metric("채용 여력", "255명", "이번 달", ""), metric("이직 위험", "낮음", "핵심 인재 1명 주의", "good")), hrSecretary),
                operation("finance", "부서", "전략재무팀", "재무·법무·경영 분석", "출범 준비", "muted", "강이든 · " + finance.name(), "1,114 / 1,500명", "재무 건전성 +14.2%", 75,
                        metrics(metric("부서 전문성", "64", "출범 준비", ""), metric("업무 가동률", "75%", "정상 범위", ""), metric("현금 소진기간", "18개월", "안정", "good"), metric("예측 신뢰도", "보통", "오차 ±12%", "warn")), financeSecretary)
        );

        List<CompanyDashboardView.OperationItem> businesses = List.of(
                operation("core-product", "사업", "핵심제품", "생성형 AI 플랫폼 · 일반 요금제", "정상 운영", "good", "AI개발팀 · " + development.name(), "상시 배치", "시장점유율 24.7%", 82,
                        metrics(metric("AI 벤치마크", "182점", "경쟁사 평균 176점", "good"), metric("유료 이용자", "186만명", "전월 +4.3%", "good"), metric("매달 구독 매출", "372억원", "일반 요금제", "good"), metric("처리용량", "82.3%", "증설 검토", "warn"), metric("서비스 안정성", "94", "치명 장애 없음", "good"), metric("다음 목표", "프로 요금제", "성장기업에서 개방", "")), developmentSecretary),
                operation("short-project", "사업", "단기프로젝트", "차세대 추론모델 최적화", "진행 중", "warn", "AI개발팀 · " + development.name(), "856 / 1,200명", "개발 진행도 63%", 63,
                        metrics(metric("예상 완료", "2개월 후", "일정 정상", ""), metric("누적 개발비", "46억원", "예산의 58%", ""), metric("예상 품질", "74~82", "현재 조직 기준", "good"), metric("완료 후 수익", "3개월", "월 42~58억원", "good")), developmentSecretary),
                operation("contract", "사업", "기업계약", "엔터프라이즈 지식검색 구축", "협상 중", "warn", "영업마케팅팀 · " + sales.name(), "623 / 800명", "계약 성사율 78.4%", 74,
                        metrics(metric("계약금", "180억원", "체결 시 수령", "good"), metric("월 이용료", "24억원", "계약기간 24개월", "good"), metric("필요 처리용량", "8.4%", "현재 수용 가능", ""), metric("위약 위험", "보통", "납기 지연 주의", "warn")), salesSecretary),
                operation("compute", "설비", "연산센터", "외부 클라우드 · 스타터 계약", "정상", "good", "서비스운영팀 · " + operations.name(), "914 / 1,000명", "인프라 가동률 82%", 82,
                        metrics(metric("처리용량", "200 PFLOPS", "가동률 82.3%", "warn"), metric("월 운영비", "90억원", "외부 클라우드", ""), metric("서비스 안정성", "92", "정상", "good"), metric("자체 연산망", "미보유", "건설 검토 가능", "")), operationsSecretary)
        );

        return new CompanyDashboardView(
                new CompanyDashboardView.Identity("건물주이야기 주식회사", "설립기업", "생성형 AI 플랫폼", "설립 9개월차", "서울", "플레이어"),
                List.of(
                        metric("법인현금", "2,364억 7,890만원", "필수 고정비 18개월", ""),
                        metric("월간매출", "2,147억 8,900만원", "전월 +8.6%", "good"),
                        metric("영업이익", "641억 2,300만원", "영업이익률 29.8%", "good"),
                        metric("전체인력", "12,842명", "승인 정원 15,000명", ""),
                        metric("AI 벤치마크", "182점", "경쟁사 평균 176점", "good"),
                        metric("시장점유율", "24.7%", "시장 2위", "good"),
                        metric("인프라용량", "82.3%", "200 PFLOPS", "warn")
                ),
                "core-product",
                departments,
                businesses,
                List.of(
                        new CompanyDashboardView.WorkItem("높음", "danger", "차세대 모델 연구 인력 충원", "이준호", "D-2", "검토 필요"),
                        new CompanyDashboardView.WorkItem("높음", "danger", "연산센터 증설 투자 검토", "강이든", "D-3", "대기"),
                        new CompanyDashboardView.WorkItem("보통", "warn", "기업계약 최종 조건 승인", "최민수", "D-5", "승인 필요"),
                        new CompanyDashboardView.WorkItem("보통", "warn", "프로 요금제 출시 계획", "박지은", "D-8", "기획 중"),
                        new CompanyDashboardView.WorkItem("낮음", "muted", "사내 교육 프로그램 개편", "정우혁", "D-12", "대기")
                ),
                List.of(),
                List.of(
                        new CompanyDashboardView.NewsItem("05.18", "시장", "생성형 AI 기업용 수요, 전분기 대비 11% 증가", "테크 브리핑"),
                        new CompanyDashboardView.NewsItem("05.17", "기업", "핵심제품 벤치마크 180점 돌파", "사내 소식"),
                        new CompanyDashboardView.NewsItem("05.16", "경쟁", "경쟁사 오로라AI, 프로 요금제 가격 인하 검토", "시장 정보"),
                        new CompanyDashboardView.NewsItem("05.14", "인프라", "클라우드 연산비용 안정세 지속", "디지털 데일리"),
                        new CompanyDashboardView.NewsItem("05.12", "조직", "개발 핵심인재 채용 경쟁 심화", "HR 인사이트")
                ),
                List.of(
                        new CompanyDashboardView.ReportItem("매출", "2,147억 8,900만원", "1,979억 5,600만원", "+8.50%", "good"),
                        new CompanyDashboardView.ReportItem("영업이익", "641억 2,300만원", "570억 9,800만원", "+12.29%", "good"),
                        new CompanyDashboardView.ReportItem("연구개발비", "356억 7,800만원", "312억 4,500만원", "+14.18%", "warn"),
                        new CompanyDashboardView.ReportItem("인건비", "289억 3,000만원", "273억 4,400만원", "+5.81%", "warn"),
                        new CompanyDashboardView.ReportItem("현금흐름", "+728억 9,100만원", "+612억 3,400만원", "+19.05%", "good")
                )
        );
    }

    private CompanyDashboardView.OperationItem operation(
            String key,
            String group,
            String name,
            String description,
            String status,
            String tone,
            String leader,
            String workforce,
            String result,
            int progressPercent,
            List<CompanyDashboardView.Metric> detailMetrics,
            CompanyDashboardView.Secretary secretary
    ) {
        return new CompanyDashboardView.OperationItem(key, group, name, description, status, tone, leader, workforce, result, progressPercent, detailMetrics, secretary);
    }

    private CompanyDashboardView.Secretary secretary(String name, String role, String imagePath, String proficiency, String effect, String advice) {
        return new CompanyDashboardView.Secretary(name, role, imagePath, proficiency, effect, advice);
    }

    private List<CompanyDashboardView.Metric> metrics(CompanyDashboardView.Metric... metrics) {
        return List.of(metrics);
    }

    private CompanyDashboardView.Metric metric(String label, String value, String note, String tone) {
        return new CompanyDashboardView.Metric(label, value, note, tone);
    }
}
