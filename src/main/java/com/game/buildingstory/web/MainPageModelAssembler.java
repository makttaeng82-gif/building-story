package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.service.GameService;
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
    private final GameService gameService;
    private final CompanyPageModelAssembler companyPageModelAssembler;
    private final ImportantSchedule importantSchedule;
    private final BeginnerGuide beginnerGuide;
    private final com.game.buildingstory.service.StockLimitOrderService stockLimitOrderService;
    private final TitleService titleService;
    private final com.game.buildingstory.service.CompanyActivityService companyActivityService;
    private final com.game.buildingstory.service.CompanyEventChainService companyEventChainService;
    private final com.game.buildingstory.service.CompanyMilestoneService companyMilestoneService;
    private final com.game.buildingstory.service.ProductLifecycleService productLifecycleService;

    public MainPageModelAssembler(GameService gameService, CompanyPageModelAssembler companyPageModelAssembler,
                                  ImportantSchedule importantSchedule, BeginnerGuide beginnerGuide,
                                  com.game.buildingstory.service.StockLimitOrderService stockLimitOrderService,
                                  TitleService titleService,
                                  com.game.buildingstory.service.CompanyActivityService companyActivityService,
                                  com.game.buildingstory.service.CompanyEventChainService companyEventChainService,
                                  com.game.buildingstory.service.CompanyMilestoneService companyMilestoneService,
                                  com.game.buildingstory.service.ProductLifecycleService productLifecycleService) {
        this.gameService = gameService;
        this.companyPageModelAssembler = companyPageModelAssembler;
        this.importantSchedule = importantSchedule;
        this.beginnerGuide = beginnerGuide;
        this.stockLimitOrderService = stockLimitOrderService;
        this.titleService = titleService;
        this.companyActivityService = companyActivityService;
        this.companyEventChainService = companyEventChainService;
        this.companyMilestoneService = companyMilestoneService;
        this.productLifecycleService = productLifecycleService;
    }

    public void addMainPageAttributes(
            long playerId,
            Player player,
            Model model,
            String viewMode,
            String requestedStockKey
    ) {
        // 화면 렌더링 전에 필요한 상태를 먼저 준비한다. 예: 매물이 없으면 생성, 주식 unlock 예약, 비서 이벤트 평가.
        gameService.ensureOffers(player);
        gameService.ensureStockUnlockSchedule(player);
        gameService.ensureCompanyUnlockSchedule(player);
        gameService.evaluateSecretaryTenantEvents(player);
        var loans = gameService.loans(player);
        var buildings = gameService.ownedBuildings(player);
        var allOwnedBuildings = gameService.allOwnedBuildings(player);
        var loanDebtByBuildingId = loans.stream()
                .filter(loan -> loan.getBuilding() != null)
                .collect(java.util.stream.Collectors.toMap(
                        loan -> loan.getBuilding().getId(),
                        Loan::getPrincipal,
                        Long::sum
                ));
        var records = gameService.recentRecords(player);
        var ownedSecretaries = gameService.ownedSecretaries(player);
        var allOffers = gameService.allOffers(player);
        var offers = allOffers.stream().filter(offer -> player.getCurrentCity().equals(offer.getCity())).toList();
        // 아래 attribute 이름은 Thymeleaf 템플릿에서 ${player}, ${offers}처럼 직접 참조된다.
        model.addAttribute("player", player);
        model.addAttribute("titleView", titleService.sync(player));
        model.addAttribute("offers", offers);
        model.addAttribute("buildings", buildings);
        model.addAttribute("allOwnedBuildings", allOwnedBuildings);
        model.addAttribute("loanDebtByBuildingId", loanDebtByBuildingId);
        model.addAttribute("nextCityUnlockSummary", gameService.nextCityUnlockSummary(player));
        model.addAttribute("loans", loans);
        model.addAttribute("records", records);
        model.addAttribute("totalMonthlyRent", gameService.totalMonthlyRent(player));
        model.addAttribute("ownedSecretaries", ownedSecretaries);
        model.addAttribute("assignedSecretary", gameService.assignedSecretary(player, player.getCurrentCity()).orElse(null));
        var propertyManagers = gameService.propertyManagers(player);
        var repairCountsByCity = gameService.repairRequestCountsByCity(player);
        var recentPropertyManagerRepairCountsByCity = gameService.recentPropertyManagerRepairCountsByCity(player);
        var propertyManagersByCity = propertyManagers.stream()
                .collect(java.util.stream.Collectors.toMap(
                        manager -> manager.getCity(),
                        manager -> manager
                ));
        var propertyManager = gameService.propertyManager(player, player.getCurrentCity()).orElse(null);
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
        model.addAttribute("secretarySpecs", gameService.secretarySpecs());
        model.addAttribute("secretaryTenantEvents", gameService.secretaryTenantEvents(player));
        model.addAttribute("secretaryOffer", null);
        model.addAttribute("luxuryItems", gameService.luxuryItems());
        model.addAttribute("giftItems", gameService.giftItems());
        model.addAttribute("stockSpecs", gameService.stockSpecs(player));
        boolean stockUnlocked = gameService.stockContentUnlocked(player);
        boolean companyUnlocked = gameService.companyContentUnlocked(player);
        model.addAttribute("stockContentUnlocked", stockUnlocked);
        model.addAttribute("stockContentStatus", gameService.stockContentStatusText(player));
        model.addAttribute("companyContentUnlocked", companyUnlocked);
        model.addAttribute("companyContentStatus", gameService.companyContentStatusText(player));
        if ("stocks".equals(viewMode)) {
            gameService.ensureStockMarketInitialized(player);
            var stockQuotes = gameService.stockListQuotes(player);
            String selectedStockKey = stockQuotes.stream()
                    .map(quote -> quote.stock().key())
                    .filter(key -> key.equals(requestedStockKey))
                    .findFirst()
                    .orElseGet(() -> stockQuotes.get(0).stock().key());
            var selectedStockQuote = gameService.selectedStockQuote(player, selectedStockKey);
            var stockNewsArticles = gameService.stockNewsArticles(player);
            var selectedStock = selectedStockQuote.stock();
            var selectedStockActiveNews = stockNewsArticles.stream()
                    .filter(com.game.buildingstory.service.StockNewsArticleView::active)
                    .filter(article -> "market".equals(article.category())
                            || ("industry".equals(article.category()) && selectedStock.industry().equals(article.industry()))
                            || (selectedStock.key().equals(article.stockKey())))
                    .limit(3)
                    .toList();
            Set<String> newListingKeys = stockQuotes.stream()
                    .map(quote -> quote.stock().key())
                    .filter(key -> gameService.isNewNpcListing(player, key))
                    .collect(Collectors.toSet());
            model.addAttribute("stockQuotes", stockQuotes);
            model.addAttribute("newListingKeys", newListingKeys);
            model.addAttribute("selectedStockKey", selectedStockKey);
            model.addAttribute("selectedStockQuote", selectedStockQuote);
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
            model.addAttribute("selectedStockActiveNews", selectedStockActiveNews);
            model.addAttribute("stockRisingCount", stockQuotes.stream().filter(quote -> quote.changePercent() > 0).count());
            model.addAttribute("stockFallingCount", stockQuotes.stream().filter(quote -> quote.changePercent() < 0).count());
            model.addAttribute("stockFlatCount", stockQuotes.stream().filter(quote -> quote.changePercent() == 0).count());
            model.addAttribute("stockMarketStatus", gameService.stockMarketStatus(player));
            model.addAttribute("stockNewsArticles", stockNewsArticles);
            model.addAttribute("stockChartMonth", GameCalendar.monthIndex(player.getElapsedDays()));
            model.addAttribute("stockTradeHistories", gameService.stockTradeHistories(player));
            model.addAttribute("stockHoldingSummary", gameService.stockHoldingSummary(player, stockQuotes));
            model.addAttribute("activeNpcIpo", gameService.activeNpcIpoSubscription(player).orElse(null));
            model.addAttribute("stockLimitOrders", stockLimitOrderService.ordersForPlayer(player));
            model.addAttribute("stockLimitOrderLimit", stockLimitOrderService.maxOrdersPerPlayer());
            model.addAttribute("stockPortfolioStats", gameService.stockPortfolioStats(player));
            model.addAttribute("selectedStockLimitOrders", stockLimitOrderService.ordersForStock(player, selectedStockKey));
        } else {
            model.addAttribute("stockQuotes", List.of());
            model.addAttribute("stockLimitOrders", List.of());
            model.addAttribute("stockLimitOrderLimit", stockLimitOrderService.maxOrdersPerPlayer());
            model.addAttribute("stockPortfolioStats", java.util.Map.of());
            model.addAttribute("selectedStockLimitOrders", List.of());
        }
        if ("company".equals(viewMode)) {
            companyPageModelAssembler.addCompanyPageAttributes(player, model);
        }
        var cityUnlocks = gameService.cityUnlocks(player);
        model.addAttribute("importantSchedule",
                importantSchedule.items(player, stockUnlocked, companyUnlocked, allOwnedBuildings, loans, cityUnlocks));
        var specialLeaseOfferCities = allOwnedBuildings.stream()
                .filter(building -> building.hasSpecialLeaseOffer(player.getElapsedDays()))
                .map(com.game.buildingstory.domain.OwnedBuilding::getCity)
                .filter(city -> Boolean.TRUE.equals(cityUnlocks.get(city)))
                .collect(java.util.stream.Collectors.toSet());
        model.addAttribute("cities", gameService.cities());
        model.addAttribute("cityUnlocks", cityUnlocks);
        model.addAttribute("specialLeaseOfferCities", specialLeaseOfferCities);
        model.addAttribute("beginnerGuide", beginnerGuide.summarize(player, buildings, records, ownedSecretaries, cityUnlocks));
        model.addAttribute("repairCountsByCity", repairCountsByCity);
        model.addAttribute("loanPrincipal", loans.stream().mapToLong(Loan::getPrincipal).sum());
        model.addAttribute("loanMonthlyPayment", loans.stream().mapToLong(Loan::getMonthlyPayment).sum());
        model.addAttribute("loanRemainingRepayment", gameService.remainingLoanRepayment(player));
        model.addAttribute("loanLimit", gameService.loanLimit(player));
        model.addAttribute("availableLoanLimit", gameService.availableLoanLimit(player));
        model.addAttribute("activeEvent", gameService.activeEvent(playerId).orElse(null));
        // 주식·기업 화면에서는 도시 이벤트처럼 경매 모달도 미룬다.
        var activeAuction = "city".equals(viewMode) ? gameService.activeAuction(player).orElse(null) : null;
        model.addAttribute("activeAuction", activeAuction);
        model.addAttribute("auctionDialogue",
                activeAuction != null && activeAuction.isDialogueAuction()
                        && activeAuction.getStatus() == com.game.buildingstory.domain.AuctionStatus.ACTIVE
                        ? gameService.auctionDialogue(player, activeAuction) : null);
        var auctionHistory = gameService.auctionHistory(player);
        model.addAttribute("auctionHistory", auctionHistory);
        model.addAttribute("auctionHistorySummary", gameService.auctionHistorySummary(auctionHistory));
        model.addAttribute("pendingNpcIpoResult", gameService.pendingNpcIpoResult(player).orElse(null));
        model.addAttribute("annualReport", gameService.annualReportView(player));
        model.addAttribute("newsTickerItems", buildNewsTickerItems(player, allOffers, allOwnedBuildings, cityUnlocks));
    }

    public record NewsTickerItem(String tag, String text, String tone, String city, String reportUrl) {
        NewsTickerItem(String tag, String text, String tone) { this(tag, text, tone, null, null); }
    }

    private List<NewsTickerItem> buildNewsTickerItems(
            Player player,
            List<com.game.buildingstory.domain.BuildingOffer> offers,
            List<com.game.buildingstory.domain.OwnedBuilding> allOwnedBuildings,
            java.util.Map<String, Boolean> cityUnlocks
    ) {
        List<NewsTickerItem> items = new java.util.ArrayList<>();
        for (var building : allOwnedBuildings) {
            if (building.hasSpecialLeaseOffer(player.getElapsedDays()) && Boolean.TRUE.equals(cityUnlocks.get(building.getCity()))) {
                int days = building.getSpecialLease().getExpiresDay() - player.getElapsedDays();
                items.add(new NewsTickerItem("특수임대 제안", building.getCity() + " " + building.getName() + " · 응답 D-" + days,
                        "bargain", null, "/buildings/" + building.getId() + "/special-lease"));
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
            if (offer.getValuationStatus().isBargain() && Boolean.TRUE.equals(cityUnlocks.get(offer.getCity()))
                    && gameService.isOfferUnlocked(player, offer) && gameService.purchaseCooldownDaysLeft(player, offer) == 0) {
                bargainsByCity.merge(offer.getCity(), 1, Integer::sum);
            }
        }
        bargainsByCity.forEach((city, count) ->
                items.add(new NewsTickerItem("급매 포착", city + " · 85% 급매 " + count + "건", "bargain", city, null)));
        for (var b : allOwnedBuildings) {
            if (b.isReconstructionActive()) {
                int dLeft = b.reconstructionDaysUntilNext(player.getElapsedDays());
                items.add(new NewsTickerItem(
                        "재개발 속보",
                        b.getCity() + " '" + b.getName() + "' " + b.reconstructionBadgeLabel() + " · 다음 발표 D-" + dLeft,
                        b.getReconstructionValueBonusPercent() >= 0 ? "rise" : "fall"
                ));
            }
        }
        for (String city : gameService.cities()) {
            if (!Boolean.TRUE.equals(cityUnlocks.get(city))) {
                continue;
            }
            int pts = gameService.cityMarketIndexPoints(player, city);
            if (pts >= 10_600 || pts <= 9_400) {
                double diff = (pts - 10_000) / 100.0;
                items.add(new NewsTickerItem(
                        "시세 동향",
                        String.format(java.util.Locale.ROOT, "%s 부동산 지수 %.2f (%+.1f%%)", city, pts / 100.0, diff),
                        pts >= 10_600 ? "rise" : "fall"
                ));
            }
        }
        if (gameService.stockContentUnlocked(player)) {
            gameService.activeNpcIpoSubscription(player)
                    .filter(ipo -> !ipo.subscribed())
                    .ifPresent(ipo -> items.add(new NewsTickerItem(
                            "공모주 청약",
                            ipo.companyName() + " 공모 청약 접수 중 · 공모가 " + ipo.offerPriceText(),
                            "bargain"
                    )));
            var quotes = gameService.stockListQuotes(player);
            quotes.stream()
                    .filter(q -> q.quantity() > 0 && Math.abs(q.changePercent()) >= 4.0)
                    .sorted(java.util.Comparator.comparingDouble((com.game.buildingstory.service.StockListQuoteView q) -> Math.abs(q.changePercent())).reversed())
                    .limit(3)
                    .forEach(q -> items.add(new NewsTickerItem(
                            q.changePercent() > 0 ? "보유주 급등" : "보유주 급락",
                            q.stock().name() + " " + q.changePercentText() + " · 현재가 " + q.currentPriceText(),
                            q.changePercent() > 0 ? "rise" : "fall"
                    )));
            var activeOrders = stockLimitOrderService.ordersForPlayer(player);
            if (!activeOrders.isEmpty()) {
                items.add(new NewsTickerItem(
                        "주식 예약",
                        "자동 매수·익절·손절 예약 주문 " + activeOrders.size() + "건 대기 중",
                        "info"
                ));
            }
            gameService.stockNewsArticles(player).stream()
                    .filter(com.game.buildingstory.service.StockNewsArticleView::unread)
                    .limit(2)
                    .forEach(article -> items.add(new NewsTickerItem(
                            "주식 속보",
                            article.title(),
                            "up".equals(article.directionClass()) ? "rise" : ("down".equals(article.directionClass()) ? "fall" : "info")
                    )));
        }
        items.add(new NewsTickerItem(
                "매물 갱신",
                "해금된 도시 매물 갱신 " + player.ddayText(player.offerRefreshDday()),
                "info"
        ));
        if (player.isEmployed() && player.canResign()) {
            items.add(new NewsTickerItem(
                    "커리어",
                    "원할 때 상단 직장 카드에서 언제든 퇴사하고 전업 건물주로 전환할 수 있습니다.",
                    "info"
            ));
        }
        return items;
    }
}
