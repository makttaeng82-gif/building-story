package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.service.AnnualReviewService;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.SecretaryChatService;
import com.game.buildingstory.service.StockDividendSlipView;
import com.game.buildingstory.service.StockQuoteView;
import com.game.buildingstory.service.TitleService;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class MainPageModelAssembler {
    /*
     * 메인 화면은 표시할 데이터가 많다.
     * 컨트롤러에 이 코드를 모두 두면 URL 처리와 화면 데이터 조립이 섞여 읽기 어려워진다.
     * 그래서 이 조립 전용 컴포넌트가 Model에 필요한 값을 한 곳에서 채운다.
     */
    private final AnnualReviewService annualReviews;
    private final GameService gameService;
    private final CompanyPageModelAssembler companyPageModelAssembler;
    private final ImportantSchedule importantSchedule;
    private final BeginnerGuide beginnerGuide;
    private final NextGoal nextGoal;
    private final com.game.buildingstory.service.StockLimitOrderService stockLimitOrderService;
    private final TitleService titleService;
    private final com.game.buildingstory.service.CompanyActivityService companyActivityService;
    private final com.game.buildingstory.service.CompanyEventChainService companyEventChainService;
    private final com.game.buildingstory.service.CompanyMilestoneService companyMilestoneService;
    private final com.game.buildingstory.service.StockShareholderService stockShareholderService;
    private final com.game.buildingstory.service.ProductLifecycleService productLifecycleService;
    private final com.game.buildingstory.service.CompanyPhoneService companyPhoneService;
    private final com.game.buildingstory.service.CompanySettlementService companySettlementService;
    private final com.game.buildingstory.service.StockSignalService stockSignalService;
    private final com.game.buildingstory.service.JobWorkService jobWorkService;
    private final SecretaryDisplay secretaryDisplay;
    private final SecretaryChatService secretaryChatService;
    private final com.game.buildingstory.service.BuildingCatalog buildingCatalog;
    private final com.game.buildingstory.service.StockCatalog stockCatalog;
    private final com.game.buildingstory.service.BigInvestorInterviewService bigInvestorInterviewService;

    public MainPageModelAssembler(GameService gameService, AnnualReviewService annualReviews, CompanyPageModelAssembler companyPageModelAssembler,
                                  ImportantSchedule importantSchedule, BeginnerGuide beginnerGuide, NextGoal nextGoal,
                                  com.game.buildingstory.service.StockLimitOrderService stockLimitOrderService,
                                  TitleService titleService,
                                  com.game.buildingstory.service.CompanyActivityService companyActivityService,
                                  com.game.buildingstory.service.CompanyEventChainService companyEventChainService,
                                  com.game.buildingstory.service.CompanyMilestoneService companyMilestoneService,
                                  com.game.buildingstory.service.StockShareholderService stockShareholderService,
                                  com.game.buildingstory.service.ProductLifecycleService productLifecycleService,
                                  com.game.buildingstory.service.CompanyPhoneService companyPhoneService,
                                  com.game.buildingstory.service.CompanySettlementService companySettlementService,
                                  com.game.buildingstory.service.StockSignalService stockSignalService,
                                  com.game.buildingstory.service.JobWorkService jobWorkService,
                                  SecretaryDisplay secretaryDisplay,
                                  SecretaryChatService secretaryChatService,
                                  com.game.buildingstory.service.BuildingCatalog buildingCatalog,
                                  com.game.buildingstory.service.StockCatalog stockCatalog,
                                  com.game.buildingstory.service.BigInvestorInterviewService bigInvestorInterviewService) {
        this.annualReviews = annualReviews;
        this.gameService = gameService;
        this.companyPageModelAssembler = companyPageModelAssembler;
        this.importantSchedule = importantSchedule;
        this.beginnerGuide = beginnerGuide;
        this.nextGoal = nextGoal;
        this.stockLimitOrderService = stockLimitOrderService;
        this.titleService = titleService;
        this.companyActivityService = companyActivityService;
        this.companyEventChainService = companyEventChainService;
        this.companyMilestoneService = companyMilestoneService;
        this.stockShareholderService = stockShareholderService;
        this.productLifecycleService = productLifecycleService;
        this.companyPhoneService = companyPhoneService;
        this.companySettlementService = companySettlementService;
        this.stockSignalService = stockSignalService;
        this.jobWorkService = jobWorkService;
        this.secretaryDisplay = secretaryDisplay;
        this.secretaryChatService = secretaryChatService;
        this.buildingCatalog = buildingCatalog;
        this.stockCatalog = stockCatalog;
        this.bigInvestorInterviewService = bigInvestorInterviewService;
    }

    void addStockNews(Player player, StockQuoteView quote, Model model) {
        var articles = gameService.stockNewsArticles(player);
        var activeNpcIpo = gameService.activeNpcIpoSubscription(player).orElse(null);
        addStockNews(quote, articles, gameService.latestStockDigest(player).orElse(null), activeNpcIpo, model);
    }

    private void addStockNews(
            StockQuoteView quote,
            List<com.game.buildingstory.service.StockNewsArticleView> articles,
            com.game.buildingstory.service.StockNewsArticleView digest,
            com.game.buildingstory.service.NpcIpoSubscriptionView activeNpcIpo,
            Model model
    ) {
        var stock = quote.stock();
        model.addAttribute("stockNewsArticles", articles);
        model.addAttribute("stockDigest", digest);
        // 목록에서 밀려난 뒤에도 상단 버튼으로 열 수 있어야 한다.
        model.addAttribute("stockNewsDetails", digest == null || articles.stream().anyMatch(article -> article.id() == digest.id())
                ? articles : java.util.stream.Stream.concat(articles.stream(), java.util.stream.Stream.of(digest)).toList());
        model.addAttribute("selectedStockActiveNews", articles.stream()
                .filter(article -> article.recent() && ("market".equals(article.category())
                        || ("industry".equals(article.category()) && stock.industry().equals(article.industry()))
                        || stock.key().equals(article.stockKey())))
                .limit(3).toList());
        model.addAttribute("activeNpcIpo", activeNpcIpo);
    }

    public void addMainPageAttributes(
            long playerId,
            Player player,
            Model model,
            String viewMode,
            String requestedStockKey
    ) {
        // 화면 렌더링 전에 필요한 상태를 먼저 준비한다. 예: 매물이 없으면 생성, 주식 unlock 예약, 비서 이벤트 평가.
        boolean cityView = "city".equals(viewMode);
        boolean stockView = "stocks".equals(viewMode);
        boolean companyView = "company".equals(viewMode);
        boolean headquartersView = "headquarters".equals(viewMode);
        gameService.ensureOffers(player);
        gameService.ensureStockUnlockSchedule(player);
        gameService.ensureCompanyUnlockSchedule(player);
        if (cityView) {
            gameService.evaluateSecretaryMeetings(player);
            if ("서울".equals(player.getCurrentCity())) {
                gameService.evaluateFoundationStoryOnSeoulEntry(player);
            }
        }
        try (var ignoredReadScope = com.game.buildingstory.service.CompanyReadCache.openScope(playerId, null)) {
        var loans = gameService.loans(player);
        var allOwnedBuildings = gameService.allOwnedBuildings(player);
        var buildings = allOwnedBuildings.stream()
                .filter(building -> player.getCurrentCity().equals(building.getCity()))
                .toList();
        var loanDebtByBuildingId = loans.stream()
                .filter(loan -> loan.getBuilding() != null)
                .collect(java.util.stream.Collectors.toMap(
                        loan -> loan.getBuilding().getId(),
                        Loan::getPrincipal,
                        Long::sum
                ));
        var cityUnlocks = gameService.cityUnlocks(player);
        var records = (cityView || !Boolean.TRUE.equals(cityUnlocks.get("세종")))
                ? gameService.recentRecords(player) : List.<com.game.buildingstory.domain.MonthlyRecord>of();
        var ownedSecretaries = gameService.ownedSecretaries(player);
        var allOffers = gameService.allOffers(player);
        var offers = allOffers.stream().filter(offer -> player.getCurrentCity().equals(offer.getCity())).toList();
        var purchaseCooldownsByKey = gameService.purchaseCooldownDaysLeftByKey(player);
        // 아래 attribute 이름은 Thymeleaf 템플릿에서 ${player}, ${offers}처럼 직접 참조된다.
        model.addAttribute("player", player);
        model.addAttribute("jobWorkSummary", jobWorkService.summary(player));
        long ownedCityCount = allOwnedBuildings.stream()
                .map(com.game.buildingstory.domain.OwnedBuilding::getCity)
                .distinct()
                .count();
        model.addAttribute("titleView", titleService.sync(player, allOwnedBuildings.size(), ownedCityCount, ownedSecretaries.size()));
        model.addAttribute("offers", offers);
        model.addAttribute("purchaseCooldownsByKey", purchaseCooldownsByKey);
        model.addAttribute("buildings", buildings);
        // 도시 그림의 불빛(0~8단계)도 이 수를 따른다.
        model.addAttribute("occupiedBuildingCount", buildings.stream()
                .filter(building -> building.isOccupied() || building.isSpecializedBusiness() || building.isSecretaryResident()).count());
        model.addAttribute("allOwnedBuildings", allOwnedBuildings);
        model.addAttribute("rentPaidCities", allOwnedBuildings.stream()
                .filter(building -> building.rentPaidToday(player) > 0L)
                .map(com.game.buildingstory.domain.OwnedBuilding::getCity)
                .collect(java.util.stream.Collectors.toSet()));
        model.addAttribute("loanDebtByBuildingId", loanDebtByBuildingId);
        model.addAttribute("nextCityUnlockSummary", gameService.nextCityUnlockSummary(player));
        model.addAttribute("loans", loans);
        model.addAttribute("records", records);
        model.addAttribute("totalMonthlyRent", (!companyView && !headquartersView) ? gameService.totalMonthlyRent(player) : 0L);
        model.addAttribute("ownedSecretaries", ownedSecretaries);
        var assignedSecretary = ownedSecretaries.stream()
                .filter(secretary -> player.getCurrentCity().equals(secretary.getAssignedCity()))
                .findFirst()
                .orElse(null);
        model.addAttribute("assignedSecretary", assignedSecretary);
        var repairCountsByCity = allOwnedBuildings.stream()
                .filter(com.game.buildingstory.domain.OwnedBuilding::isRepairRequested)
                .collect(java.util.stream.Collectors.groupingBy(
                        com.game.buildingstory.domain.OwnedBuilding::getCity,
                        java.util.stream.Collectors.counting()
                ));
        if (cityView) {
            var propertyManagers = gameService.propertyManagers(player);
            var recentPropertyManagerRepairCountsByCity = gameService.recentPropertyManagerRepairCountsByCity(player);
            var propertyManagersByCity = propertyManagers.stream()
                    .collect(java.util.stream.Collectors.toMap(
                            manager -> manager.getCity(),
                            manager -> manager,
                            (first, second) -> first
                    ));
            var propertyManager = propertyManagersByCity.get(player.getCurrentCity());
            model.addAttribute("propertyManager", propertyManager);
            model.addAttribute("propertyManagers", propertyManagers);
            model.addAttribute("propertyManagersByCity", propertyManagersByCity);
            model.addAttribute("recentPropertyManagerRepairCountsByCity", recentPropertyManagerRepairCountsByCity);
            model.addAttribute("activePropertyManagerCount", propertyManagers.stream().filter(manager -> manager.isActive()).count());
            model.addAttribute("propertyManagerTotalSalaryDue", propertyManagers.stream()
                    .mapToLong(gameService::propertyManagerSalaryDue)
                    .sum());
            model.addAttribute("propertyManagerMonthlySalary", gameService.propertyManagerMonthlySalary());
            model.addAttribute("propertyManagerSalaryDue", propertyManager == null ? 0L : gameService.propertyManagerSalaryDue(propertyManager));
            model.addAttribute("propertyManagerFeatureVisible", gameService.propertyManagerFeatureVisible(player));
            model.addAttribute("propertyManagerHandoffReady", gameService.propertyManagerHandoffReady(player, player.getCurrentCity()));
            model.addAttribute("propertyManagerHandoffStatus", gameService.propertyManagerHandoffStatusText(player, player.getCurrentCity()));
            model.addAttribute("ownedLuxuryKeys", gameService.ownedLuxuryItemKeys(player));
        } else {
            model.addAttribute("propertyManager", null);
            model.addAttribute("propertyManagers", List.of());
            model.addAttribute("propertyManagersByCity", java.util.Map.of());
            model.addAttribute("recentPropertyManagerRepairCountsByCity", java.util.Map.of());
            model.addAttribute("activePropertyManagerCount", 0L);
            model.addAttribute("propertyManagerTotalSalaryDue", 0L);
            model.addAttribute("propertyManagerMonthlySalary", gameService.propertyManagerMonthlySalary());
            model.addAttribute("propertyManagerSalaryDue", 0L);
            model.addAttribute("propertyManagerFeatureVisible", false);
            model.addAttribute("propertyManagerHandoffReady", false);
            model.addAttribute("propertyManagerHandoffStatus", "");
            model.addAttribute("ownedLuxuryKeys", Set.of());
        }
        var secretaryBonds = cityView ? gameService.secretaryBonds(player) : java.util.Map.<String, com.game.buildingstory.domain.SecretaryBond>of();
        model.addAttribute("secretarySpecs", gameService.secretarySpecs());
        model.addAttribute("secretaryBonds", secretaryBonds);
        model.addAttribute("luxuryItems", gameService.luxuryItems());
        boolean stockUnlocked = gameService.stockContentUnlocked(player);
        boolean companyUnlocked = gameService.companyContentUnlocked(player);
        model.addAttribute("stockContentUnlocked", stockUnlocked);
        model.addAttribute("stockContentStatus", gameService.stockContentStatusText(player));
        model.addAttribute("companyContentUnlocked", companyUnlocked);
        model.addAttribute("companyContentStatus", gameService.companyContentStatusText(player));
        var stockData = addStockAttributes(player, model, stockView, requestedStockKey);
        if (companyView) {
            companyPageModelAssembler.addCompanyPageAttributes(player, model);
        } else if (headquartersView) {
            companyPageModelAssembler.addHeadquartersPageAttributes(player, model);
        }
        boolean hqUnlocked = companyUnlocked && (model.getAttribute("playerCompany") != null
                || companyPageModelAssembler.hasEstablishedCompany(player));
        model.addAttribute("headquartersUnlocked", hqUnlocked);
        var importantScheduleItems = importantSchedule.items(
                player, stockUnlocked, companyUnlocked, allOwnedBuildings, loans, cityUnlocks);
        model.addAttribute("importantSchedule", importantScheduleItems);
        var specialLeaseOfferCities = allOwnedBuildings.stream()
                .filter(building -> building.hasSpecialLeaseOffer(player.getElapsedDays()))
                .map(com.game.buildingstory.domain.OwnedBuilding::getCity)
                .filter(city -> Boolean.TRUE.equals(cityUnlocks.get(city)))
                .collect(java.util.stream.Collectors.toSet());
        model.addAttribute("cities", gameService.cities());
        model.addAttribute("cityUnlocks", cityUnlocks);
        model.addAttribute("specialLeaseOfferCities", specialLeaseOfferCities);
        var guide = beginnerGuide.summarize(player, buildings, records, ownedSecretaries, cityUnlocks);
        model.addAttribute("beginnerGuide", guide);
        model.addAttribute("nextGoal", cityView && !guide.active() && !hqUnlocked
                ? nextGoal.of(player, allOwnedBuildings, secretaryBonds, cityUnlocks) : null);
        model.addAttribute("repairCountsByCity", repairCountsByCity);
        model.addAttribute("loanPrincipal", loans.stream().mapToLong(Loan::getPrincipal).sum());
        model.addAttribute("loanMonthlyPayment", loans.stream().mapToLong(Loan::getMonthlyPayment).sum());
        model.addAttribute("loanRemainingRepayment", loans.stream().mapToLong(Loan::remainingRepayment).sum());
        var specializedSlots = gameService.specializedBusinessSlots(allOwnedBuildings);
        model.addAttribute("specializedSlots", specializedSlots);
        model.addAttribute("specializedTypes", com.game.buildingstory.domain.SpecializedBusinessType.values());
        model.addAttribute("cityHasSpecializedSynergy", specializedSlots.hasCitySynergy(player.getCurrentCity()));
        model.addAttribute("mortgageLoans", loans.stream().filter(Loan::isMortgage).toList());
        model.addAttribute("generalLoans", loans.stream().filter(l -> !l.isMortgage()).toList());

        long phoneMonthlyRentVal = model.getAttribute("totalMonthlyRent") instanceof Long v ? v : 0L;
        if (cityView) {
            long estNetRent = Math.max(0L, phoneMonthlyRentVal - com.game.buildingstory.domain.EconomyBalanceRules.rentOperatingCost(phoneMonthlyRentVal));
            var personalCredit = gameService.personalCreditSnapshot(player, allOwnedBuildings, loans, estNetRent);
            model.addAttribute("personalCredit", personalCredit);
            model.addAttribute("loanLimit", personalCredit.totalLimit());
            model.addAttribute("availableLoanLimit", personalCredit.availableTotalLimit());
            java.util.Map<Long, Long> addMortgageByBuildingId = new java.util.HashMap<>();
            java.util.Map<Long, BuildingCardMetrics> buildingMetricsById = new java.util.HashMap<>();
            for (var b : buildings) {
                long mv = gameService.currentBuildingValue(player, b);
                long profit = mv - b.getPurchasePrice();
                String profitPct = gameService.buildingValuationProfitPercentText(player, b);
                long effRent = gameService.effectiveMonthlyRent(player, b);
                boolean sellable = gameService.canSell(player, b);
                String sellText = gameService.sellAvailabilityText(player, b);
                buildingMetricsById.put(b.getId(), new BuildingCardMetrics(mv, profit, profitPct, effRent, sellable, sellText));
                if (b.isSpecializedBusiness()) {
                    addMortgageByBuildingId.put(b.getId(), 0L);
                    continue;
                }
                long existing = loanDebtByBuildingId.getOrDefault(b.getId(), 0L);
                addMortgageByBuildingId.put(b.getId(), personalCredit.additionalLimitForBuilding(mv, existing));
            }
            model.addAttribute("buildingMetricsById", buildingMetricsById);
            model.addAttribute("additionalMortgageLimitByBuildingId", addMortgageByBuildingId);
        } else {
            model.addAttribute("buildingMetricsById", java.util.Map.of());
            model.addAttribute("personalCredit", null);
            model.addAttribute("loanLimit", 0L);
            model.addAttribute("availableLoanLimit", 0L);
            model.addAttribute("additionalMortgageLimitByBuildingId", java.util.Map.of());
        }
        var resolvedActiveEvent = cityView
                ? gameService.activeEvent(playerId).orElse(null)
                : (companyView
                    ? gameService.activeEvent(playerId)
                        .filter(ev -> com.game.buildingstory.service.CompanyFoundationStoryService.EFFECT_COMPANY_LAUNCH_COMIC.equals(ev.getEffectKey()))
                        .orElse(null)
                    : null);
        model.addAttribute("activeEvent", resolvedActiveEvent);
        model.addAttribute("foundingMembers", gameService.foundingMembers(player, resolvedActiveEvent));
        model.addAttribute("cityOpening", CityOpeningView.of(resolvedActiveEvent, buildingCatalog));
        model.addAttribute("stockOpening", StockOpeningView.of(resolvedActiveEvent, stockCatalog));
        model.addAttribute("redevelopmentScene", RedevelopmentSceneView.of(resolvedActiveEvent, allOwnedBuildings));
        model.addAttribute("chiefResidenceScene", ChiefResidenceSceneView.of(resolvedActiveEvent, player, secretaryDisplay));
        model.addAttribute("foundingStoryScene", FoundingStorySceneView.of(resolvedActiveEvent));
        model.addAttribute("resignScene", ResignSceneView.of(resolvedActiveEvent, player));
        // 주식·기업 화면에서는 도시 이벤트처럼 경매 모달도 미룬다.
        var activeAuction = cityView ? gameService.activeAuction(player).orElse(null) : null;
        model.addAttribute("activeAuction", activeAuction);
        model.addAttribute("auctionDialogue",
                activeAuction != null && activeAuction.isDialogueAuction()
                        && activeAuction.getStatus() == com.game.buildingstory.domain.AuctionStatus.ACTIVE
                        ? gameService.auctionDialogue(player, activeAuction) : null);
        if (cityView) {
            var auctionHistory = gameService.auctionHistory(player);
            model.addAttribute("auctionHistory", auctionHistory);
            model.addAttribute("auctionHistorySummary", gameService.auctionHistorySummary(auctionHistory));
        } else {
            model.addAttribute("auctionHistory", List.of());
            model.addAttribute("auctionHistorySummary", null);
        }
        model.addAttribute("pendingNpcIpoResult", stockUnlocked ? gameService.pendingNpcIpoResult(player).orElse(null) : null);
        var annualReport = gameService.annualReportView(player);
        model.addAttribute("annualReport", annualReport);
        model.addAttribute("annualReview", annualReport == null ? null :
                annualReviews.find(player, annualReport.year(), annualReport));
        var tickerItems = buildNewsTickerItems(
                player, stockUnlocked, allOffers, purchaseCooldownsByKey, allOwnedBuildings, cityUnlocks,
                stockData.sharedStockQuotes(), stockData.sharedStockNews(), stockData.sharedActiveNpcIpo(), stockData.sharedLimitOrders());
        model.addAttribute("newsTickerItems", tickerItems);

        // 부동산·주식·기업 전 화면 공통 스마트폰 데이터 조립
        var phoneCompanyCtx = (com.game.buildingstory.service.CompanySecretaryAdvisorService.Context) model.getAttribute("_phoneCompanyCtx");
        Integer phoneMaxHireAttr = (Integer) model.getAttribute("_phoneCompanyMaxHire");
        int phoneMaxHire = phoneMaxHireAttr == null ? 0 : phoneMaxHireAttr;
        if (phoneCompanyCtx == null && companyUnlocked) {
            var bundle = companyPageModelAssembler.lightweightPhoneBundle(player);
            if (bundle != null) {
                phoneCompanyCtx = bundle.ctx();
                phoneMaxHire = bundle.maxHire();
            }
        }
        model.addAttribute("headquartersHasEvent",
                phoneCompanyCtx != null && companyPageModelAssembler.hasActiveHqEvent(phoneCompanyCtx.company()));
        java.util.Map<String, String> avatarBySecKey = new java.util.LinkedHashMap<>();
        java.util.Map<String, String> nameBySecKey = new java.util.LinkedHashMap<>();
        for (var pres : secretaryDisplay.all(player)) {
            avatarBySecKey.put(pres.key(), pres.imagePath());
            nameBySecKey.put(pres.key(), pres.name());
        }
        long phoneMonthlyRent = model.getAttribute("totalMonthlyRent") instanceof Long v ? v : 0L;
        var phonePersonalCredit = (com.game.buildingstory.service.PersonalCreditService.CreditSnapshot) model.getAttribute("personalCredit");
        if (phonePersonalCredit == null && !companyView) {
            long estNet = Math.max(0L, phoneMonthlyRent - com.game.buildingstory.domain.EconomyBalanceRules.rentOperatingCost(phoneMonthlyRent));
            phonePersonalCredit = gameService.personalCreditSnapshot(player, allOwnedBuildings, loans, estNet);
        }
        var gamePhone = companyPhoneService.buildUniversalPhoneView(
                new com.game.buildingstory.service.CompanyPhoneService.UniversalInput(
                        player,
                        viewMode,
                        stockUnlocked,
                        companyUnlocked,
                        allOwnedBuildings,
                        loans,
                        phoneMonthlyRent,
                        ownedSecretaries,
                        tickerItems,
                        importantScheduleItems,
                        phoneCompanyCtx,
                        phoneMaxHire,
                        avatarBySecKey,
                        nameBySecKey,
                        phonePersonalCredit
                ));
        model.addAttribute("gamePhone", gamePhone);
        // 회사를 세우려면 여섯 명이 모두 합류해야 하므로, 회사가 있으면 합류 전인 사람이 없다.
        model.addAttribute("phoneContacts", phoneCompanyCtx == null
                ? secretaryChatService.contacts(player, ownedSecretaries) : List.of());
        model.addAttribute("phonePreviews", phoneCompanyCtx == null
                ? secretaryChatService.previews(player, ownedSecretaries) : java.util.Map.of());
        model.addAttribute("phoneWelcomes", phoneCompanyCtx == null
                ? secretaryChatService.welcomes(player, ownedSecretaries) : List.of());
        model.addAttribute("phoneCelebrations", companyUnlocked ? secretaryChatService.celebrations(
                player, phoneCompanyCtx == null ? null : phoneCompanyCtx.company(), ownedSecretaries) : java.util.Map.of());
        }
    }

    public record NewsTickerItem(
            String tag,
            String text,
            String tone,
            String city,
            String reportUrl,
            String countdownKind,
            String countdownPrefix,
            Integer countdownTargetDay
    ) {
        NewsTickerItem(String tag, String text, String tone) {
            this(tag, text, tone, null, null, null, null, null);
        }

        NewsTickerItem(String tag, String text, String tone, String reportUrl) {
            this(tag, text, tone, null, reportUrl, null, null, null);
        }

        NewsTickerItem(String tag, String text, String tone, String city, String reportUrl) {
            this(tag, text, tone, city, reportUrl, null, null, null);
        }

        /** 임대 협상 창으로 여는 항목인지. 나머지 주소는 화면 이동 링크다. */
        public boolean leaseReport() {
            return reportUrl != null && reportUrl.endsWith("/special-lease");
        }
    }

    private List<NewsTickerItem> buildNewsTickerItems(
            Player player,
            boolean stockUnlocked,
            List<com.game.buildingstory.domain.BuildingOffer> offers,
            java.util.Map<String, Integer> purchaseCooldownsByKey,
            List<com.game.buildingstory.domain.OwnedBuilding> allOwnedBuildings,
            java.util.Map<String, Boolean> cityUnlocks,
            List<com.game.buildingstory.service.StockListQuoteView> sharedStockQuotes,
            List<com.game.buildingstory.service.StockNewsArticleView> sharedStockNews,
            com.game.buildingstory.service.NpcIpoSubscriptionView sharedActiveNpcIpo,
            List<com.game.buildingstory.domain.StockLimitOrder> sharedLimitOrders
    ) {
        List<NewsTickerItem> items = new java.util.ArrayList<>();
        for (var building : allOwnedBuildings) {
            if (building.hasSpecialLeaseOffer(player.getElapsedDays()) && Boolean.TRUE.equals(cityUnlocks.get(building.getCity()))) {
                int expiresDay = building.getSpecialLease().getExpiresDay();
                int days = expiresDay - player.getElapsedDays();
                String prefix = building.getCity() + " " + building.getName() + " · 응답 ";
                items.add(new NewsTickerItem("특수임대 제안", prefix + "D-" + days,
                        "bargain", null, "/buildings/" + building.getId() + "/special-lease",
                        "day", prefix, expiresDay));
            }
        }
        String newsCity = player.getActiveMarketNewsCity();
        if (newsCity != null && Boolean.TRUE.equals(cityUnlocks.get(newsCity)) && player.getActiveMarketNewsRefreshesLeft() > 0) {
            boolean rise = "RISE".equals(player.getActiveMarketNewsTrend());
            String idx = gameService.cityMarketIndexText(player, newsCity);
            items.add(new NewsTickerItem(
                    rise ? "폭등 속보" : "폭락 속보",
                    rise
                            ? newsCity + " 부동산 폭등장 진행 중 · 지수 " + idx + " (매물 갱신 " + player.getActiveMarketNewsRefreshesLeft() + "회 남음)"
                            : newsCity + " 부동산 폭락장 진행 중 · 지수 " + idx + " · 급매/저평가 매수 기회!",
                    rise ? "rise" : "fall"
            ));
        }
        var bargainsByCity = new java.util.LinkedHashMap<String, Integer>();
        for (var offer : offers) {
            int cooldownDays = purchaseCooldownsByKey.getOrDefault(offer.getCity() + ":" + offer.getBuildingSlot(), 0);
            if (offer.getValuationStatus().isBargain() && Boolean.TRUE.equals(cityUnlocks.get(offer.getCity()))
                    && gameService.isOfferUnlocked(player, offer) && cooldownDays == 0) {
                bargainsByCity.merge(offer.getCity(), 1, Integer::sum);
            }
        }
        bargainsByCity.forEach((city, count) ->
                items.add(new NewsTickerItem("급매 포착", city + " · 85% 급매 " + count + "건", "bargain", city, null)));
        for (var b : allOwnedBuildings) {
            if (b.isReconstructionActive()) {
                int dLeft = b.reconstructionDaysUntilNext(player.getElapsedDays());
                String prefix = b.getCity() + " '" + b.getName() + "' " + b.reconstructionBadgeLabel() + " · 다음 발표 ";
                items.add(new NewsTickerItem(
                        "재개발 속보",
                        prefix + "D-" + dLeft,
                        b.getReconstructionValueBonusPercent() >= 0 ? "rise" : "fall",
                        null,
                        null,
                        "day",
                        prefix,
                        player.getElapsedDays() + dLeft
                ));
            }
        }
        var cityIndexPointsByCity = gameService.cityMarketIndexPointsByCity(player);
        for (String city : gameService.cities()) {
            if (!Boolean.TRUE.equals(cityUnlocks.get(city))) {
                continue;
            }
            int pts = cityIndexPointsByCity.getOrDefault(city, com.game.buildingstory.domain.CityMarketIndex.BASE_INDEX);
            if (pts >= 10_600 || pts <= 9_400) {
                double diff = (pts - 10_000) / 100.0;
                items.add(new NewsTickerItem(
                        "시세 동향",
                        String.format(java.util.Locale.ROOT, "%s 부동산 지수 %.2f (%+.1f%%)", city, pts / 100.0, diff),
                        pts >= 10_600 ? "rise" : "fall"
                ));
            }
        }
        if (stockUnlocked) {
            var quotes = sharedStockQuotes != null ? sharedStockQuotes : gameService.stockListQuotes(player);
            var activeIpo = sharedStockQuotes != null
                    ? java.util.Optional.ofNullable(sharedActiveNpcIpo)
                    : gameService.activeNpcIpoSubscription(player);
            activeIpo
                    .filter(ipo -> !ipo.subscribed())
                    .ifPresent(ipo -> {
                        String ipoStockUrl = quotes.stream()
                                .anyMatch(q -> q.stock().key().equals(ipo.stockKey()))
                                ? stockDetailLink(ipo.stockKey()) : null;
                        items.add(new NewsTickerItem(
                                "공모주 청약",
                                ipo.companyName() + " 공모 청약 접수 중 · 공모가 " + ipo.offerPriceText(),
                                "bargain",
                                ipoStockUrl
                        ));
                    });
            quotes.stream()
                    .filter(q -> q.quantity() > 0 && Math.abs(q.changePercent()) >= 4.0)
                    .sorted(java.util.Comparator.comparingDouble((com.game.buildingstory.service.StockListQuoteView q) -> Math.abs(q.changePercent())).reversed())
                    .limit(3)
                    .forEach(q -> items.add(new NewsTickerItem(
                            q.changePercent() > 0 ? "보유주 급등" : "보유주 급락",
                            q.stock().name() + " " + q.changePercentText() + " · 현재가 " + q.currentPriceText(),
                            q.changePercent() > 0 ? "rise" : "fall",
                            stockDetailLink(q.stock().key())
                    )));
            var activeOrders = sharedLimitOrders != null ? sharedLimitOrders : stockLimitOrderService.ordersForPlayer(player);
            if (!activeOrders.isEmpty()) {
                long distinctStocks = activeOrders.stream()
                        .map(com.game.buildingstory.domain.StockLimitOrder::getStockKey)
                        .distinct().count();
                String orderStockUrl = distinctStocks == 1L
                        ? stockDetailLink(activeOrders.get(0).getStockKey()) : null;
                items.add(new NewsTickerItem(
                        "주식 예약",
                        "자동 매수·익절·손절 예약 주문 " + activeOrders.size() + "건 대기 중",
                        "info",
                        orderStockUrl
                ));
            }
            var articles = sharedStockNews != null ? sharedStockNews : gameService.stockNewsArticles(player);
            articles.stream()
                    .filter(com.game.buildingstory.service.StockNewsArticleView::unread)
                    .limit(2)
                    .forEach(article -> {
                        String articleUrl = article.stockKey() != null
                                && quotes.stream().anyMatch(q -> q.stock().key().equals(article.stockKey()))
                                ? stockDetailLink(article.stockKey()) : null;
                        items.add(new NewsTickerItem(
                                "주식 속보",
                                article.title(),
                                "info",
                                articleUrl
                        ));
                    });
        }
        items.add(new NewsTickerItem(
                "매물 갱신",
                "해금된 도시 매물 갱신 " + player.ddayText(player.offerRefreshDday()),
                "info",
                null,
                null,
                "market",
                "해금된 도시 매물 갱신 ",
                null
        ));
        if (player.isEmployed() && player.canResign()) {
            items.add(new NewsTickerItem(
                    "커리어",
                    "상단 직장 카드에서 언제든 퇴사할 수 있습니다. 세종 2호부터는 퇴사해야 살 수 있습니다.",
                    "info"
            ));
        }
        return items;
    }

    private String stockDetailLink(String stockKey) {
        if (stockKey == null || stockKey.isBlank()) {
            return null;
        }
        return "/main?view=stocks&stockKey=" + stockKey;
    }

    record StockData(
        List<com.game.buildingstory.service.StockListQuoteView> sharedStockQuotes,
        List<com.game.buildingstory.service.StockNewsArticleView> sharedStockNews,
        com.game.buildingstory.service.NpcIpoSubscriptionView sharedActiveNpcIpo,
        List<com.game.buildingstory.domain.StockLimitOrder> sharedLimitOrders) {}

    StockData addStockAttributes(Player player, Model model, boolean stockView, String requestedStockKey) {
        List<com.game.buildingstory.service.StockListQuoteView> sharedStockQuotes = null;
        List<com.game.buildingstory.service.StockNewsArticleView> sharedStockNews = null;
        com.game.buildingstory.service.NpcIpoSubscriptionView sharedActiveNpcIpo = null;
        List<com.game.buildingstory.domain.StockLimitOrder> sharedLimitOrders = null;
        if (stockView) {
            gameService.ensureStockMarketInitialized(player);
            var stockQuotes = gameService.stockListQuotes(player);
            sharedStockQuotes = stockQuotes;
            String selectedStockKey = stockQuotes.stream()
                    .map(quote -> quote.stock().key())
                    .filter(key -> key.equals(requestedStockKey))
                    .findFirst()
                    .orElseGet(() -> stockQuotes.get(0).stock().key());
            var selectedStockQuote = gameService.selectedStockQuote(player, selectedStockKey);
            sharedStockNews = gameService.stockNewsArticles(player);
            sharedActiveNpcIpo = gameService.activeNpcIpoSubscription(player).orElse(null);
            addStockNews(selectedStockQuote, sharedStockNews, gameService.latestStockDigest(player).orElse(null), sharedActiveNpcIpo, model);
            Set<String> newListingKeys = gameService.newNpcListingKeys(player);
            model.addAttribute("stockSpecs", sharedStockQuotes.stream().map(com.game.buildingstory.service.StockListQuoteView::stock).toList());
            model.addAttribute("stockQuotes", sharedStockQuotes);
            model.addAttribute("newListingKeys", newListingKeys);
            model.addAttribute("stockSignals", stockSignalService.signals(player));
            model.addAttribute("selectedStockKey", selectedStockKey);
            model.addAttribute("selectedStockQuote", selectedStockQuote);
            model.addAttribute("selectedStockInterview", bigInvestorInterviewService.viewForStock(player, selectedStockKey));
            model.addAttribute("interviewListTags", bigInvestorInterviewService.listTagsByStock(player));
            model.addAttribute("shareholderStanding", com.game.buildingstory.service.StockShareholderService.standing(
                    selectedStockQuote.quantity(), selectedStockQuote.stock().issuedShares()));
            model.addAttribute("openMeetingCount", stockShareholderService.openMeetingNames(player).size());
            companyMilestoneService.ensureHistory(player, selectedStockKey);
            model.addAttribute("companyActivities", companyActivityService.recent(player, selectedStockKey));
            model.addAttribute("companyTimeline", companyActivityService.timeline(player, selectedStockKey));
            String companyChainStage = companyEventChainService.stageText(player, selectedStockKey);
            var companyProducts = productLifecycleService.products(player, selectedStockKey);
            long growthProducts = companyProducts.stream().filter(product -> "성장".equals(product.stageLabel())).count();
            long matureProducts = companyProducts.stream().filter(product -> "성숙".equals(product.stageLabel())).count();
            long decliningProducts = companyProducts.stream().filter(product -> "단종 수순".equals(product.stageLabel())).count();
            String productSummary = companyProducts.isEmpty()
                    ? "제품 없음"
                    : "제품 " + companyProducts.size() + " · 성장 " + growthProducts + " · 성숙 " + matureProducts
                    + (decliningProducts > 0 ? " · 단종 " + decliningProducts : "");
            if (companyChainStage != null) {
                productSummary += " · 사건 " + companyChainStage;
            }
            model.addAttribute("companyChainStage", companyChainStage);
            model.addAttribute("companyListingNew", companyMilestoneService.isNewListing(player, selectedStockKey));
            model.addAttribute("companyProducts", companyProducts);
            model.addAttribute("companyProductSummary", productSummary);
            model.addAttribute("stockRisingCount", sharedStockQuotes.stream().filter(quote -> quote.changePercent() > 0).count());
            model.addAttribute("stockFallingCount", sharedStockQuotes.stream().filter(quote -> quote.changePercent() < 0).count());
            model.addAttribute("stockFlatCount", sharedStockQuotes.stream().filter(quote -> quote.changePercent() == 0).count());
            model.addAttribute("stockMarketStatus", gameService.stockMarketStatus(player));
            model.addAttribute("stockChartMonth", GameCalendar.monthIndex(player.getElapsedDays()));
            var stockTradeHistories = gameService.stockTradeHistories(player);
            model.addAttribute("stockTradeHistories", stockTradeHistories);
            StockDividendSlipView.fromHistories(stockTradeHistories, player.getId())
                    .ifPresent(slip -> model.addAttribute("stockDividendSlipJson", slip.toJson()));
            model.addAttribute("stockHoldingSummary", gameService.stockHoldingSummary(player, sharedStockQuotes));
            sharedLimitOrders = stockLimitOrderService.ordersForPlayer(player);
            model.addAttribute("stockLimitOrders", sharedLimitOrders);
            model.addAttribute("stockSellReservedQuantityByKey", sharedLimitOrders.stream()
                    .filter(order -> !StockLimitOrder.TYPE_BUY_LIMIT.equals(order.getOrderType()))
                    .collect(Collectors.groupingBy(StockLimitOrder::getStockKey,
                            Collectors.summingLong(StockLimitOrder::getQuantity))));
            model.addAttribute("stockLimitOrderLimit", stockLimitOrderService.maxOrdersPerPlayer());
            model.addAttribute("stockPortfolioStats", gameService.stockPortfolioStats(player));
            model.addAttribute("stockInvestmentPerformance", gameService.stockInvestmentPerformance(player));
            java.util.Set<String> linkedSellOrderIds = new java.util.HashSet<>();
            java.util.Map<Long, Long> oppositeOrderIds = new java.util.HashMap<>();
            sharedLimitOrders.stream()
                    .filter(order -> StockLimitOrder.TYPE_TAKE_PROFIT.equals(order.getOrderType())
                            || StockLimitOrder.TYPE_STOP_LOSS.equals(order.getOrderType()))
                    .collect(Collectors.groupingBy(StockLimitOrder::getStockKey))
                    .values().forEach(orders -> {
                        boolean hasTakeProfit = orders.stream()
                                .anyMatch(order -> StockLimitOrder.TYPE_TAKE_PROFIT.equals(order.getOrderType()));
                        boolean hasStopLoss = orders.stream()
                                .anyMatch(order -> StockLimitOrder.TYPE_STOP_LOSS.equals(order.getOrderType()));
                        if (hasTakeProfit && hasStopLoss && orders.stream().allMatch(order -> order.getId() != null)) {
                            orders.forEach(order -> {
                                linkedSellOrderIds.add(String.valueOf(order.getId()));
                                orders.stream().filter(other -> !other.getOrderType().equals(order.getOrderType()))
                                        .findFirst()
                                        .ifPresent(other -> oppositeOrderIds.put(order.getId(), other.getId()));
                            });
                        }
                    });
            model.addAttribute("stockLimitLinkedOrderIds", linkedSellOrderIds);
            model.addAttribute("stockLimitOppositeOrderIds", oppositeOrderIds);
            model.addAttribute("selectedStockLimitOrders", sharedLimitOrders.stream()
                    .filter(order -> selectedStockKey.equals(order.getStockKey()))
                    .toList());
        } else {
            model.addAttribute("stockSpecs", List.of());
            model.addAttribute("stockQuotes", List.of());
            model.addAttribute("stockLimitOrders", List.of());
            model.addAttribute("stockSellReservedQuantityByKey", java.util.Map.of());
            model.addAttribute("stockLimitOrderLimit", stockLimitOrderService.maxOrdersPerPlayer());
            model.addAttribute("stockPortfolioStats", java.util.Map.of());
            model.addAttribute("stockInvestmentPerformance",
                    com.game.buildingstory.service.StockInvestmentPerformanceView.empty());
            model.addAttribute("stockLimitLinkedOrderIds", java.util.Set.of());
            model.addAttribute("selectedStockLimitOrders", List.of());
        }
        return new StockData(sharedStockQuotes, sharedStockNews, sharedActiveNpcIpo, sharedLimitOrders);
    }
}
