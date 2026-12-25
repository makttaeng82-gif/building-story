package com.game.buildingstory.service;

import com.game.buildingstory.domain.AuctionEvent;
import com.game.buildingstory.domain.BuildingOffer;
import com.game.buildingstory.domain.EconomyBalanceRules;
import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedPropertyManager;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.SecretaryTenantEvent;
import com.game.buildingstory.domain.SecretaryTenantEventStatus;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.SecretaryTenantEventRepository;
import com.game.buildingstory.service.time.DailyGameOrchestrator;
import com.game.buildingstory.service.time.DailyProcessResult;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class GameService {
    /*
     * GameService는 "게임 전체 진행 순서"를 조립하는 파사드 서비스다.
     *
     * 컨트롤러가 여러 세부 서비스를 직접 호출하면 화면 요청마다 규칙 순서가 달라질 수 있다.
     * 그래서 날짜 진행, 이벤트 처리, 구매/판매 같은 외부 진입점은 대부분 이 클래스에 모아두고,
     * 실제 세부 계산은 BuildingTradeService, SettlementService, StockService 같은 전용 서비스에 위임한다.
     */
    private static final int RECORD_RETENTION_DAYS = 62;
    private final PlayerRepository playerRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final SecretaryTenantEventRepository secretaryTenantEventRepository;
    private final BuildingCatalog buildingCatalog;
    private final ReputationCatalog reputationCatalog;
    private final SecretaryCatalog secretaryCatalog;
    private final SecretaryTenantEventService secretaryTenantEventService;
    private final ShopService shopService;
    private final AuctionService auctionService;
    private final BuildingTradeService buildingTradeService;
    private final LoanService loanService;
    private final SecretaryOperationsService secretaryOperationsService;
    private final PropertyManagementService propertyManagementService;
    private final SettlementService settlementService;
    private final EventFlowService eventFlowService;
    private final StockService stockService;
    private final NpcIpoSubscriptionService npcIpoSubscriptionService;
    private final CompanyAccessService companyAccessService;
    private final CityMarketIndexService cityMarketIndexService;
    private final NetWorthService netWorthService;
    private final DailyGameOrchestrator dailyGameOrchestrator;
    private final PersonalCreditService personalCreditService;
    private final SpecializedBusinessService specializedBusinessService;
    private final CompanyFoundationStoryService companyFoundationStoryService;
    private final MoneyText moneyText;

    public GameService(
            PlayerRepository playerRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            SecretaryTenantEventRepository secretaryTenantEventRepository,
            BuildingCatalog buildingCatalog,
            ReputationCatalog reputationCatalog,
            SecretaryCatalog secretaryCatalog,
            SecretaryTenantEventService secretaryTenantEventService,
            ShopService shopService,
            AuctionService auctionService,
            BuildingTradeService buildingTradeService,
            LoanService loanService,
            SecretaryOperationsService secretaryOperationsService,
            PropertyManagementService propertyManagementService,
            SettlementService settlementService,
            EventFlowService eventFlowService,
            StockService stockService,
            NpcIpoSubscriptionService npcIpoSubscriptionService,
            CompanyAccessService companyAccessService,
            CityMarketIndexService cityMarketIndexService,
            NetWorthService netWorthService,
            DailyGameOrchestrator dailyGameOrchestrator,
            PersonalCreditService personalCreditService,
            SpecializedBusinessService specializedBusinessService,
            CompanyFoundationStoryService companyFoundationStoryService,
            MoneyText moneyText
    ) {
        this.playerRepository = playerRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.secretaryTenantEventRepository = secretaryTenantEventRepository;
        this.buildingCatalog = buildingCatalog;
        this.reputationCatalog = reputationCatalog;
        this.secretaryCatalog = secretaryCatalog;
        this.secretaryTenantEventService = secretaryTenantEventService;
        this.shopService = shopService;
        this.auctionService = auctionService;
        this.buildingTradeService = buildingTradeService;
        this.loanService = loanService;
        this.secretaryOperationsService = secretaryOperationsService;
        this.propertyManagementService = propertyManagementService;
        this.settlementService = settlementService;
        this.eventFlowService = eventFlowService;
        this.stockService = stockService;
        this.npcIpoSubscriptionService = npcIpoSubscriptionService;
        this.companyAccessService = companyAccessService;
        this.cityMarketIndexService = cityMarketIndexService;
        this.netWorthService = netWorthService;
        this.dailyGameOrchestrator = dailyGameOrchestrator;
        this.personalCreditService = personalCreditService;
        this.specializedBusinessService = specializedBusinessService;
        this.companyFoundationStoryService = companyFoundationStoryService;
        this.moneyText = moneyText;
    }

    @Transactional(readOnly = true)
    public Player player(long playerId) {
        return playerRepository.findById(playerId).orElseThrow();
    }

    @Transactional
    public void completeStory(long playerId) {
        Player player = playerRepository.findById(playerId).orElseThrow();
        if (!player.isStorySeen()) {
            // 스토리 완료는 메인 게임 최초 진입점이다.
            // 플레이어 상태 초기화, 첫 건물 지급, 첫 매물 생성이 한 트랜잭션에서 끝나야 중간 저장 오류가 없다.
            player.completeStory();
            playerRepository.save(player);
            BuildingSpec starter = buildingCatalog.firstCheongjuRoom().orElseThrow();
            ownedBuildingRepository.save(new OwnedBuilding(player, starter.city(), starter.slot(), starter.typeName(), starter.name(), starter.marketPrice(), 0L, starter.monthlyRent(), starter.tradeCooldownDays()));
            buildingTradeService.refreshOffers(player);
        }
    }

    @Transactional
    public String tick(long playerId) {
        return tick(playerId, false);
    }

    @Transactional
    public String tick(long playerId, boolean deferCityEvents) {
        Player player = playerRepository.findById(playerId).orElseThrow();
        return processTick(player, deferCityEvents).legacyMessage();
    }

    @Transactional
    public String tick(long playerId, boolean deferCityEvents, int expectedElapsedDays) {
        return tickWithNotices(playerId, deferCityEvents, expectedElapsedDays).legacyMessage();
    }

    @Transactional
    public DailyProcessResult tickWithNotices(long playerId, boolean deferCityEvents, int expectedElapsedDays) {
        // 화면이 렌더링될 때 본 elapsedDays와 DB의 최신 값을 비교한다.
        // 다른 탭이 이미 하루를 진행했다면 값이 달라지므로 같은 화면에서 온 오래된 요청은 아무 작업도 하지 않는다.
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        if (player.getElapsedDays() != expectedElapsedDays) {
            return DailyProcessResult.continueWithoutNotice();
        }
        return processTick(player, deferCityEvents);
    }

    private DailyProcessResult processTick(Player player, boolean deferCityEvents) {
        if (player.isPaused()) {
            return DailyProcessResult.continueWithoutNotice();
        }
        /*
         * tick은 브라우저의 자동 시간 루프가 호출하는 "하루 진행" 함수다.
         *
         * deferCityEvents=true는 주식 화면에서 온 tick을 의미한다.
         * 주식 화면에서도 날짜, 월세, 주가 갱신은 진행되어야 하지만, 도시 이벤트 모달이
         * 주식 화면을 덮어버리면 사용자가 주식 흐름을 잃는다. 그래서 도시 이벤트는 생성만 해두고
         * 응답 신호는 보내지 않는다. 사용자가 도시 화면으로 돌아오면 이미 생성된 이벤트가 표시된다.
         */
        Optional<AuctionEvent> existingAuction = deferCityEvents ? Optional.empty() : activeAuction(player);
        if (existingAuction.isPresent()) {
            return DailyProcessResult.stop("AUCTION:" + existingAuction.get().getId());
        }
        // 날짜 증가는 이 진입점에서만 수행한다. 각 콘텐츠 프로세서는 이미 증가한 날짜를 읽기만 한다.
        player.advanceDay();
        DailyProcessResult result = dailyGameOrchestrator.process(player, deferCityEvents);
        if (player.getDay() != 1 && player.getDay() != 15) return result;

        List<MonthlyRecord> payroll = monthlyRecordRepository.findByPlayerAndElapsedDaysAndType(
                player, player.getElapsedDays(), RecordType.SECRETARY_SALARY);
        long paid = payroll.stream().filter(record -> record.getAmount() != null).count();
        long unpaid = payroll.stream().filter(record -> "비서 월급 미지급".equals(record.getTitle())).count();
        if (paid == 0 && unpaid == 0) return result;

        String notice = paid > 0 ? "비서 급여 지급 " + paid + "명" : "";
        if (unpaid > 0) notice += (notice.isEmpty() ? "" : " · ") + "비서 급여 미지급 " + unpaid + "명";
        return new DailyProcessResult(result.notice(), result.terminalSignal(), notice);
    }

    @Transactional(readOnly = true)
    public Optional<GameEvent> activeEvent(Player player) {
        return eventFlowService.activeEvent(player);
    }

    @Transactional(readOnly = true)
    public Optional<GameEvent> activeEvent(long playerId) {
        return eventFlowService.activeEvent(playerId);
    }

    @Transactional
    public void evaluateSecretaryTenantEvents(Player player) {
        secretaryTenantEventService.evaluate(player, activeAuction(player).isPresent());
    }

    @Transactional
    public void evaluateFoundationStoryOnSeoulEntry(Player player) {
        companyFoundationStoryService.evaluateOnSeoulEntry(player);
    }

    @Transactional
    public Optional<AuctionEvent> activeAuction(Player player) {
        return auctionService.activeAuction(player);
    }

    @Transactional
    public void completeEvent(long playerId, long eventId) {
        eventFlowService.completeEvent(playerId, eventId);
    }

    @Transactional
    public void cancelEvent(long playerId, long eventId) {
        eventFlowService.cancelEvent(playerId, eventId);
    }

    @Transactional
    public BuildingDeal.Result buyOffer(long playerId, long offerId, boolean loanPurchase) {
        long monthlyNetRent = 0L;
        if (loanPurchase) {
            Player player = playerRepository.findById(playerId).orElseThrow();
            monthlyNetRent = settlementService.currentRentEstimate(player).net();
        }
        BuildingDeal.Result result = buildingTradeService.buyOffer(playerId, offerId, loanPurchase, monthlyNetRent);
        if (result.deal() != null) {
            syncPersonalCreditUpgradeIfNeeded(playerId);
        }
        return result;
    }

    @Transactional
    public String bidAuction(long playerId, long auctionId, int rate) {
        return auctionService.bid(playerId, auctionId, rate);
    }

    @Transactional
    public String cancelAuction(long playerId, long auctionId) {
        return auctionService.cancel(playerId, auctionId);
    }

    @Transactional
    public void completeAuctionResult(long playerId, long auctionId) {
        auctionService.completeResult(playerId, auctionId);
    }

    @Transactional
    public String raiseAuctionBid(long playerId, long auctionId, int increment) {
        return auctionService.raiseBid(playerId, auctionId, increment);
    }

    @Transactional
    public String raiseAuctionBid(long playerId, long auctionId, int increment, Integer expectedRate, Integer expectedTurn) {
        return auctionService.raiseBid(playerId, auctionId, increment, expectedRate, expectedTurn);
    }

    @Transactional
    public String passAuctionTurn(long playerId, long auctionId) {
        return auctionService.passTurn(playerId, auctionId);
    }

    @Transactional
    public String withdrawAuction(long playerId, long auctionId) {
        return auctionService.withdraw(playerId, auctionId);
    }

    @Transactional
    public BuildingDeal.Result signAuction(long playerId, long auctionId, boolean signed) {
        return auctionService.sign(playerId, auctionId, signed);
    }

    @Transactional(readOnly = true)
    public AuctionService.AuctionDialogueView auctionDialogue(Player player, AuctionEvent auction) {
        return auctionService.dialogueView(player, auction);
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, StockService.StockPortfolioStat> stockPortfolioStats(Player player) {
        return stockService.portfolioStats(player);
    }

    @Transactional(readOnly = true)
    public StockInvestmentPerformanceView stockInvestmentPerformance(Player player) {
        return stockService.investmentPerformance(player);
    }

    @Transactional(readOnly = true)
    public java.util.List<AuctionService.AuctionHistoryView> auctionHistory(Player player) {
        return auctionService.history(player);
    }

    public AuctionService.AuctionHistorySummary auctionHistorySummary(java.util.List<AuctionService.AuctionHistoryView> history) {
        return auctionService.summarize(history);
    }

    @Transactional
    public String resign(long playerId) {
        return eventFlowService.resign(playerId);
    }

    @Transactional
    public BuildingDeal.Result sellBuilding(long playerId, long buildingId) {
        return buildingTradeService.sellBuilding(playerId, buildingId);
    }

    @Transactional(readOnly = true)
    public Optional<BuildingTradeService.SalePreview> buildingSalePreview(Player player, long buildingId) {
        return buildingTradeService.salePreview(player, buildingId);
    }

    @Transactional
    public String repairBuilding(long playerId, long buildingId) {
        return buildingTradeService.repairBuilding(playerId, buildingId);
    }

    @Transactional
    public String adjustBuildingRent(long playerId, long buildingId, int percent) {
        return buildingTradeService.adjustBuildingRent(playerId, buildingId, percent);
    }

    @Transactional
    public String toggleBuildingDepositMode(long playerId, long buildingId, boolean depositMode) {
        return buildingTradeService.toggleBuildingDepositMode(playerId, buildingId, depositMode);
    }

    @Transactional
    public BuildingRemodel.Result remodelBuilding(long playerId, long buildingId) {
        return buildingTradeService.remodelBuilding(playerId, buildingId, this::effectiveMonthlyRent);
    }

    @Transactional(readOnly = true)
    public long remodelCost(Player player, OwnedBuilding building) {
        return buildingTradeService.remodelCost(player, building);
    }

    @Transactional
    public String hireFirstSecretary(long playerId) {
        return secretaryOperationsService.hireFirstSecretary(playerId);
    }

    @Transactional(readOnly = true)
    public List<BuildingOffer> offers(Player player) {
        return buildingTradeService.offers(player);
    }

    @Transactional(readOnly = true)
    public List<OwnedBuilding> ownedBuildings(Player player) {
        return buildingTradeService.ownedBuildings(player);
    }

    @Transactional(readOnly = true)
    public List<Loan> loans(Player player) {
        return loanService.loans(player);
    }

    @Transactional(readOnly = true)
    public long remainingLoanRepayment(Player player) {
        return loanService.remainingRepayment(player);
    }

    @Transactional(readOnly = true)
    public long remainingLoanPrincipal(Player player) {
        return loanService.remainingPrincipal(player);
    }

    @Transactional(readOnly = true)
    public long availableLoanLimit(Player player) {
        return loanService.availableLoanLimit(player);
    }

    @Transactional(readOnly = true)
    public int purchaseCooldownDaysLeft(Player player, BuildingOffer offer) {
        return buildingTradeService.purchaseCooldownDaysLeft(player, offer);
    }

    @Transactional(readOnly = true)
    public List<MonthlyRecord> recentRecords(Player player) {
        return monthlyRecordRepository.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(
                player,
                Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1)
        );
    }

    @Transactional(readOnly = true)
    public long loanLimit(Player player) {
        return loanService.loanLimit(player);
    }

    @Transactional(readOnly = true)
    public long totalMonthlyRent(Player player) {
        return settlementService.totalMonthlyRent(player);
    }

    @Transactional(readOnly = true)
    public SettlementService.MonthlyRentEstimate currentRentEstimate(Player player) {
        return settlementService.currentRentEstimate(player);
    }

    public SettlementService.BuildingRentComparison buildingRentComparison(Player player, OwnedBuilding building,
                                                                           long marketValue, long remodelCost) {
        return settlementService.buildingRentComparison(player, building, marketValue, remodelCost);
    }

    @Transactional(readOnly = true)
    public long personalSecretaryPayroll(Player player) {
        return secretaryOperationsService.personalMonthlyPayroll(player);
    }

    @Transactional(readOnly = true)
    public long effectiveMonthlyRent(Player player, OwnedBuilding building) {
        if (secretaryTenantEventService.isRentWaived(player, building)) {
            return 0;
        }
        return settlementService.effectiveMonthlyRent(player, building);
    }

    @Transactional(readOnly = true)
    public int daysUntilSellable(Player player, OwnedBuilding building) {
        return buildingTradeService.daysUntilSellable(player, building);
    }

    @Transactional(readOnly = true)
    public boolean canSell(Player player, OwnedBuilding building) {
        return buildingTradeService.canSell(player, building);
    }

    @Transactional(readOnly = true)
    public String sellAvailabilityText(Player player, OwnedBuilding building) {
        return buildingTradeService.sellAvailabilityText(player, building);
    }

    @Transactional(readOnly = true)
    public String buildingImagePath(BuildingOffer offer) {
        return buildingTradeService.buildingImagePath(offer);
    }

    @Transactional(readOnly = true)
    public String buildingImagePath(OwnedBuilding building) {
        return buildingTradeService.buildingImagePath(building);
    }

    @Transactional(readOnly = true)
    public String buildingImagePath(AuctionEvent auction) {
        return buildingTradeService.buildingImagePath(auction);
    }

    @Transactional(readOnly = true)
    public String auctionDisplayName(AuctionEvent auction) {
        return buildingTradeService.auctionDisplayName(auction);
    }

    @Transactional(readOnly = true)
    public String auctionDisplayTypeName(AuctionEvent auction) {
        return buildingTradeService.auctionDisplayTypeName(auction);
    }

    @Transactional(readOnly = true)
    public String secretaryTenantStatusText(OwnedBuilding building) {
        return secretaryTenantEventService.statusText(building);
    }

    /** 일반 세입자의 이름과 지금 하는 말. 일반 세입자가 없으면 null. */
    public TenantStory tenantStory(Player player, OwnedBuilding building) {
        return TenantStory.of(building, player.getElapsedDays()).orElse(null);
    }

    @Transactional(readOnly = true)
    public boolean rentWaivedBySecretaryEvent(Player player, OwnedBuilding building) {
        return secretaryTenantEventService.isRentWaived(player, building);
    }

    @Transactional(readOnly = true)
    public String effectiveMoveInChancePercentText(Player player, String city) {
        return formatPercent(settlementService.moveInChancePercent(player, city));
    }

    @Transactional(readOnly = true)
    public String effectiveMoveOutChancePercentText(Player player, String city) {
        return formatPercent(settlementService.moveOutChancePercent(player, city));
    }

    @Transactional(readOnly = true)
    public String effectiveRepairRequestChancePercentText(Player player, String city) {
        return formatPercent(settlementService.repairRequestChancePercent(player, city));
    }

    @Transactional(readOnly = true)
    public int baseMoveInChancePercent(Player player) {
        return player.getMoveInChancePercent();
    }

    @Transactional(readOnly = true)
    public int baseMoveOutChancePercent(Player player) {
        return player.getMoveOutChancePercent();
    }

    @Transactional(readOnly = true)
    public int baseRepairRequestChancePercent(Player player) {
        return player.getRepairRequestChancePercent();
    }

    @Transactional(readOnly = true)
    public double rentBonusPercent(Player player, String city) {
        return secretaryOperationsService.rentBonusPercent(player, city);
    }

    @Transactional(readOnly = true)
    public String rentBonusPercentText(Player player, String city) {
        return formatPercent(rentBonusPercent(player, city));
    }

    @Transactional(readOnly = true)
    public double buildingWaitReductionPercent(Player player, String city) {
        return buildingTradeService.buildingWaitReductionPercent(player, city);
    }

    @Transactional(readOnly = true)
    public String buildingWaitReductionPercentText(Player player, String city) {
        return formatPercent(buildingWaitReductionPercent(player, city));
    }

    @Transactional(readOnly = true)
    public String marketNewsStatusText(Player player, String city) {
        if (!player.hasActiveMarketNewsForCity(city)) {
            return "";
        }
        String trendLabel = SettlementService.MARKET_NEWS_RISE.equals(player.getActiveMarketNewsTrend()) ? "폭등" : "폭락";
        return "부동산 " + trendLabel + " · 매물갱신 " + player.getActiveMarketNewsRefreshesLeft() + "회";
    }

    @Transactional(readOnly = true)
    public long currentBuildingValue(Player player, OwnedBuilding building) {
        return cityMarketIndexService.marketValue(player, building);
    }

    @Transactional(readOnly = true)
    public long buildingValuationProfit(Player player, OwnedBuilding building) {
        return cityMarketIndexService.valuationProfit(player, building);
    }

    @Transactional(readOnly = true)
    public String cityMarketIndexText(Player player, String city) {
        return cityMarketIndexService.indexText(player, city);
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Integer> cityMarketIndexPointsByCity(Player player) {
        return cityMarketIndexService.indexPointsByCity(player);
    }

    @Transactional(readOnly = true)
    public int cityMarketIndexPoints(Player player, String city) {
        return cityMarketIndexService.indexPoints(player, city);
    }

    @Transactional(readOnly = true)
    public AssetMixView assetMix(Player player) {
        long cash = Math.max(0L, player.getCash());
        var buildings = ownedBuildingRepository.findByPlayerOrderById(player);
        long realEstate = buildings.stream()
                .mapToLong(b -> cityMarketIndexService.marketValue(player, b))
                .sum();
        long depositLiability = buildings.stream()
                .mapToLong(OwnedBuilding::getHeldDepositAmount)
                .sum();
        long stocks = Math.max(0L, player.getSecuritiesCash());
        if (stockContentUnlocked(player)) {
            var quotes = stockListQuotes(player);
            stocks += stockHoldingSummary(player, quotes).totalValuation();
            stocks += stockService.pendingSubscriptionValue(player);
        }
        long debt = loanService.remainingPrincipal(player) + depositLiability;
        long totalAssets = cash + realEstate + stocks;
        double denom = Math.max(1.0, totalAssets);
        double cashPct = (cash * 100.0) / denom;
        double realEstatePct = (realEstate * 100.0) / denom;
        double stocksPct = (stocks * 100.0) / denom;
        double debtRatioPct = (debt * 100.0) / denom;

        double circumference = 2.0 * Math.PI * 42.0; // 263.89
        double cashLen = circumference * (cashPct / 100.0);
        double realEstateLen = circumference * (realEstatePct / 100.0);
        double stocksLen = circumference * (stocksPct / 100.0);

        return new AssetMixView(
                cash, realEstate, stocks, debt, totalAssets,
                String.format(java.util.Locale.ROOT, "%.1f%%", cashPct),
                String.format(java.util.Locale.ROOT, "%.1f%%", realEstatePct),
                String.format(java.util.Locale.ROOT, "%.1f%%", stocksPct),
                String.format(java.util.Locale.ROOT, "%.1f%%", debtRatioPct),
                String.format(java.util.Locale.ROOT, "%.2f %.2f", cashLen, circumference),
                "0",
                String.format(java.util.Locale.ROOT, "%.2f %.2f", realEstateLen, circumference),
                String.format(java.util.Locale.ROOT, "%.2f", -cashLen),
                String.format(java.util.Locale.ROOT, "%.2f %.2f", stocksLen, circumference),
                String.format(java.util.Locale.ROOT, "%.2f", -(cashLen + realEstateLen))
        );
    }

    public record AssetMixView(
            long cash,
            long realEstate,
            long stocks,
            long debt,
            long totalAssets,
            String cashPctText,
            String realEstatePctText,
            String stocksPctText,
            String debtRatioPctText,
            String cashDashArray,
            String cashDashOffset,
            String realEstateDashArray,
            String realEstateDashOffset,
            String stocksDashArray,
            String stocksDashOffset
    ) {
    }

    @Transactional(readOnly = true)
    public String appliedSecretarySpecialEffectSummary(OwnedSecretary secretary) {
        return secretaryOperationsService.appliedSpecialEffectSummary(secretary);
    }

    @Transactional(readOnly = true)
    public List<String> activeSecretaryAbilitySummaries(OwnedSecretary secretary) {
        return secretaryOperationsService.activeAbilitySummaries(secretary);
    }

    @Transactional(readOnly = true)
    public List<String> cities() {
        return buildingCatalog.cities();
    }

    @Transactional(readOnly = true)
    public String cityBackgroundClass(String city) {
        return switch (city) {
            case "청주" -> "cheongju";
            case "세종" -> "sejong";
            case "대전" -> "daejeon";
            case "부산" -> "busan";
            case "인천" -> "incheon";
            case "서울" -> "seoul";
            default -> "default";
        };
    }

    @Transactional(readOnly = true)
    public List<BuildingSpec> buildingSpecs() {
        return buildingCatalog.all();
    }

    public String reputationText(long amount) {
        return GameTextFormatter.reputationText(amount);
    }

    public String secretaryMoveInConditionText(SecretarySpec secretary) {
        return SecretaryTenantScenarioCatalog.moveInConditionText(secretary.key());
    }

    public String secretaryHireConditionText(SecretarySpec secretary) {
        return SecretaryTenantScenarioCatalog.hireConditionText(secretary, reputationText(secretary.requiredReputation()));
    }

    @Transactional(readOnly = true)
    public List<SecretarySpec> secretarySpecs() {
        return secretaryCatalog.all();
    }

    @Transactional(readOnly = true)
    public List<LuxuryItemSpec> luxuryItems() {
        return shopService.luxuryItems();
    }

    @Transactional(readOnly = true)
    public List<GiftItemSpec> giftItems() {
        return shopService.giftItems();
    }

    @Transactional(readOnly = true)
    public List<StockSpec> stockSpecs(Player player) {
        return stockService.stocks(player);
    }

    @Transactional
    public void ensureStockMarketInitialized(Player player) {
        if (stockService.isUnlocked(player)) {
            stockService.ensureMarketInitialized(player);
        }
    }

    @Transactional(readOnly = true)
    public List<StockQuoteView> stockQuotes(Player player) {
        return stockService.stockQuotes(player);
    }

    @Transactional(readOnly = true)
    public List<StockListQuoteView> stockListQuotes(Player player) {
        return stockService.stockListQuotes(player);
    }

    @Transactional(readOnly = true)
    public boolean hasStockNewsPublishedToday(Player player) {
        return stockService.hasNewsPublishedToday(player);
    }

    @Transactional(readOnly = true)
    public java.util.Set<String> newNpcListingKeys(Player player) {
        return stockService.newNpcListingKeys(player);
    }

    public boolean isNewNpcListing(Player player, String stockKey) {
        return stockService.isNewNpcListing(player, stockKey);
    }

    public StockQuoteView selectedStockQuote(Player player, String stockKey) {
        return stockService.selectedStockQuote(player, stockKey);
    }

    @Transactional(readOnly = true)
    public StockMarketStatusView stockMarketStatus(Player player) {
        return stockService.marketStatus(player);
    }

    @Transactional(readOnly = true)
    public int lastStockMarketUpdateDay(Player player) {
        return stockService.lastMarketUpdateDay(player);
    }

    @Transactional(readOnly = true)
    public String stockChartRevision(Player player, String stockKey) {
        return stockService.chartRevision(player, stockKey);
    }

    @Transactional(readOnly = true)
    public List<StockTradeHistory> stockTradeHistories(Player player) {
        return stockService.tradeHistories(player);
    }

    @Transactional(readOnly = true)
    public List<StockNewsArticleView> stockNewsArticles(Player player) {
        return stockService.newsArticles(player);
    }

    @Transactional(readOnly = true)
    public Optional<StockNewsArticleView> latestStockDigest(Player player) {
        return stockService.latestDigest(player);
    }

    @Transactional(readOnly = true)
    public Optional<StockNewsArticleView> stockNewsArticle(Player player, long articleId) {
        return stockService.newsArticle(player, articleId);
    }

    @Transactional(readOnly = true)
    public Optional<NpcIpoSubscriptionView> activeNpcIpoSubscription(Player player) {
        return npcIpoSubscriptionService.active(player);
    }

    @Transactional(readOnly = true)
    public long npcIpoRequestLimit(Player player, String stockKey) {
        return npcIpoSubscriptionService.requestLimit(player, stockKey);
    }

    @Transactional(readOnly = true)
    public Optional<NpcIpoAllocationResultView> pendingNpcIpoResult(Player player) {
        return npcIpoSubscriptionService.pendingResult(player);
    }

    @Transactional
    public String subscribeNpcIpo(long playerId, String stockKey, long quantity) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return npcIpoSubscriptionService.subscribe(player, stockKey, quantity);
    }

    @Transactional
    public boolean acknowledgeNpcIpoResult(long playerId, String stockKey) {
        Player player = playerRepository.findById(playerId).orElseThrow();
        return npcIpoSubscriptionService.acknowledgeResult(player, stockKey);
    }

    @Transactional
    public boolean markStockNewsRead(long playerId, long articleId) {
        Player player = playerRepository.findById(playerId).orElseThrow();
        return stockService.markNewsRead(player, articleId);
    }

    @Transactional(readOnly = true)
    public StockHoldingSummaryView stockHoldingSummary(Player player) {
        return stockService.holdingSummary(player);
    }

    @Transactional(readOnly = true)
    public StockHoldingSummaryView stockHoldingSummary(Player player, List<StockListQuoteView> stockQuotes) {
        return stockService.holdingSummary(player, stockQuotes);
    }

    @Transactional
    public String depositSecuritiesCash(long playerId, long amount) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return stockService.deposit(player, amount);
    }

    @Transactional
    public String withdrawSecuritiesCash(long playerId, long amount) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return stockService.withdraw(player, amount);
    }

    @Transactional(readOnly = true)
    public long stockBuyLimit(Player player, String stockKey) {
        return stockService.maxAffordableBuyQuantity(player, stockKey);
    }

    @Transactional
    public String buyStock(long playerId, String stockKey, long quantity) {
        return buyStockResult(playerId, stockKey, quantity).message();
    }

    @Transactional
    public ActionResult buyStockResult(long playerId, String stockKey, long quantity) {
        return buyStockResult(playerId, stockKey, quantity, 0L);
    }

    @Transactional
    public ActionResult buyStockResult(long playerId, String stockKey, long quantity, long expectedPrice) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return stockService.buyStockResult(player, stockKey, quantity, expectedPrice);
    }

    @Transactional
    public String buyMaxStock(long playerId, String stockKey) {
        return buyMaxStockResult(playerId, stockKey).message();
    }

    @Transactional
    public ActionResult buyMaxStockResult(long playerId, String stockKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return stockService.buyMaxStockResult(player, stockKey);
    }

    @Transactional
    public String sellStock(long playerId, String stockKey, long quantity) {
        return sellStockResult(playerId, stockKey, quantity).message();
    }

    @Transactional
    public ActionResult sellStockResult(long playerId, String stockKey, long quantity) {
        return sellStockResult(playerId, stockKey, quantity, 0L);
    }

    @Transactional(readOnly = true)
    public StockService.StockOrderPreview stockOrderPreview(Player player, String side, String stockKey, long quantity) {
        return stockService.orderPreview(player, side, stockKey, quantity);
    }

    @Transactional
    public StockOrderResult orderStock(long playerId, String side, String stockKey, long quantity,
                                       long expectedPrice) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        if (!player.isStockContentUnlocked()) {
            return stockOrderFailure("주식 미개방", expectedPrice, quantity);
        }
        long currentPrice = stockService.currentPriceForKey(player, stockKey);
        if (currentPrice <= 0) {
            stockService.ensureMarketInitialized(player);
            currentPrice = stockService.currentPriceForKey(player, stockKey);
        }
        if (currentPrice <= 0) {
            return stockOrderFailure("현재 거래할 수 없는 종목입니다.", expectedPrice, quantity);
        }
        if (expectedPrice > 0 && currentPrice != expectedPrice) {
            return new StockOrderResult("PRICE_CHANGED", "가격이 갱신되었습니다.",
                    currentPrice, stockMoneyText(currentPrice), expectedPrice, quantity, null, null);
        }
        var previousTier = stockService.shareholderTier(player, stockKey);
        ActionResult result;
        if ("buy".equalsIgnoreCase(side)) {
            result = stockService.buyStockResult(player, stockKey, quantity, currentPrice);
        } else if ("sell".equalsIgnoreCase(side)) {
            result = stockService.sellStockResult(player, stockKey, quantity, currentPrice);
        } else {
            return stockOrderFailure("지원하지 않는 주문 유형입니다.", expectedPrice, quantity);
        }
        var trade = result.succeeded() ? stockService.latestTradeSlip(player) : null;
        return new StockOrderResult(result.succeeded() ? "SUCCESS" : "FAILED", result.message(),
                currentPrice, stockMoneyText(currentPrice), expectedPrice, quantity,
                trade,
                stockService.shareholderTier(player, stockKey)
                        .filter(tier -> previousTier.isEmpty() || tier.compareTo(previousTier.get()) > 0)
                        .map(tier -> new ShareholderPromotion(trade.name(),
                                previousTier.map(ShareholderTier::title).orElse(null), tier.title()))
                        .orElse(null));
    }

    private StockOrderResult stockOrderFailure(String message, long expectedPrice, long quantity) {
        return new StockOrderResult("FAILED", message, 0L, "", expectedPrice, quantity, null, null);
    }

    public record StockOrderResult(
            String status,
            String message,
            long currentPrice,
            String currentPriceText,
            long expectedPrice,
            long quantity,
            /* 체결됐을 때만 채운다. */
            StockService.TradeSlip trade,
            /* 이번 주문으로 주주 등급이 올랐을 때만 채운다. */
            ShareholderPromotion promotion
    ) {
    }

    /** from은 처음 주주가 됐으면 null이다. */
    public record ShareholderPromotion(String company, String from, String to) {
    }

    @Transactional
    public ActionResult sellStockResult(long playerId, String stockKey, long quantity, long expectedPrice) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return stockService.sellStockResult(player, stockKey, quantity, expectedPrice);
    }

    @Transactional
    public String sellAllStock(long playerId, String stockKey) {
        return sellAllStockResult(playerId, stockKey).message();
    }

    @Transactional
    public ActionResult sellAllStockResult(long playerId, String stockKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return stockService.sellAllStockResult(player, stockKey);
    }

    public String stockMoneyText(long amount) {
        return stockService.moneyText(amount);
    }

    public String stockSignedMoneyText(long amount) {
        return stockService.signedMoneyText(amount);
    }

    @Transactional
    public void ensureStockUnlockSchedule(Player player) {
        if (player == null || player.isStockContentUnlocked() || player.hasStockUnlockSchedule()) {
            return;
        }
        if (player.getId() != null) {
            Player managed = playerRepository.findById(player.getId()).orElse(null);
            if (managed != null) {
                stockService.ensureUnlockSchedule(managed);
                if (managed.hasStockUnlockSchedule()) {
                    playerRepository.save(managed);
                    player.scheduleStockUnlock(managed.getStockUnlockAvailableDay());
                }
                return;
            }
        }
        stockService.ensureUnlockSchedule(player);
    }

    @Transactional(readOnly = true)
    public boolean stockContentUnlocked(Player player) {
        return stockService.isUnlocked(player);
    }

    @Transactional(readOnly = true)
    public String stockContentStatusText(Player player) {
        return stockService.statusText(player);
    }

    @Transactional
    public void ensureCompanyUnlockSchedule(Player player) {
        companyAccessService.ensureUnlockSchedule(player);
    }

    @Transactional(readOnly = true)
    public boolean companyContentUnlocked(Player player) {
        return companyAccessService.isUnlocked(player);
    }

    @Transactional(readOnly = true)
    public String companyContentStatusText(Player player) {
        return companyAccessService.statusText(player);
    }

    @Transactional(readOnly = true)
    public int ownedGiftQuantity(Player player, GiftItemSpec gift) {
        return shopService.ownedGiftQuantity(player, gift);
    }

    @Transactional(readOnly = true)
    public int maxGiftQuantityForSecretary(Player player, OwnedSecretary secretary, GiftItemSpec gift) {
        return shopService.maxGiftQuantityForSecretary(player, secretary, gift);
    }

    @Transactional(readOnly = true)
    public boolean isLuxuryItemOwned(Player player, LuxuryItemSpec item) {
        return shopService.isLuxuryItemOwned(player, item);
    }

    @Transactional(readOnly = true)
    public SecretarySpec secretarySpec(String key) {
        return secretaryCatalog.find(key).orElseThrow();
    }

    @Transactional(readOnly = true)
    public boolean canHireSecretary(Player player, SecretarySpec spec) {
        return secretaryOperationsService.canHireSecretary(player, spec);
    }

    @Transactional(readOnly = true)
    public boolean isSecretaryOwned(Player player, SecretarySpec spec) {
        return secretaryOperationsService.isSecretaryOwned(player, spec);
    }

    @Transactional(readOnly = true)
    public Optional<OwnedSecretary> ownedSecretary(Player player, SecretarySpec spec) {
        return secretaryOperationsService.ownedSecretary(player, spec);
    }

    @Transactional(readOnly = true)
    public Optional<SecretarySpec> availableSecretaryOffer(Player player) {
        return secretaryOperationsService.availableSecretaryOffer(player);
    }

    @Transactional(readOnly = true)
    public List<OwnedSecretary> ownedSecretaries(Player player) {
        return secretaryOperationsService.ownedSecretaries(player);
    }

    @Transactional(readOnly = true)
    public Optional<OwnedSecretary> assignedSecretary(Player player, String city) {
        return secretaryOperationsService.assignedSecretary(player, city);
    }

    @Transactional(readOnly = true)
    public boolean isSecretaryAssignedToCompany(Player player, OwnedSecretary secretary) {
        return secretaryOperationsService.isAssignedToCompany(player, secretary);
    }

    @Transactional(readOnly = true)
    public long secretaryTrainingCost(OwnedSecretary secretary) {
        return secretaryOperationsService.trainingCost(secretary);
    }

    public String trainSecretary(long playerId, long ownedSecretaryId) {
        return secretaryOperationsService.trainSecretary(playerId, ownedSecretaryId);
    }

    @Transactional(readOnly = true)
    public long totalSecretaryMonthlySalary(Player player) {
        return secretaryOperationsService.totalMonthlySalary(player);
    }

    @Transactional(readOnly = true)
    public int readySecretaryCount(Player player) {
        return secretaryOperationsService.readySecretaryCount(player);
    }

    @Transactional(readOnly = true)
    public Optional<OwnedPropertyManager> propertyManager(Player player, String city) {
        return propertyManagementService.manager(player, city);
    }

    @Transactional(readOnly = true)
    public List<OwnedPropertyManager> propertyManagers(Player player) {
        return propertyManagementService.managers(player);
    }

    @Transactional(readOnly = true)
    public long propertyManagerSalaryDue(OwnedPropertyManager manager) {
        return propertyManagementService.salaryDue(manager);
    }

    public long propertyManagerMonthlySalary() {
        return PropertyManagementService.MONTHLY_SALARY;
    }

    @Transactional(readOnly = true)
    public boolean propertyManagerFeatureVisible(Player player) {
        return propertyManagementService.isFeatureVisible(player);
    }

    @Transactional(readOnly = true)
    public boolean propertyManagerHandoffReady(Player player, String city) {
        return propertyManagementService.isHandoffReady(player, city);
    }

    @Transactional(readOnly = true)
    public String propertyManagerHandoffStatusText(Player player, String city) {
        return propertyManagementService.handoffStatusText(player, city);
    }

    @Transactional(readOnly = true)
    public boolean canAssignSecretaryToCity(Player player, OwnedSecretary targetSecretary, String city) {
        return secretaryOperationsService.canAssignSecretaryToCity(player, targetSecretary, city);
    }

    @Transactional(readOnly = true)
    public Map<String, Boolean> cityUnlocks(Player player) {
        return buildingCatalog.cities().stream()
                .collect(Collectors.toMap(
                        city -> city,
                        city -> reputationCatalog.isCityUnlocked(city, player.getReputation(), !player.isEmployed())
                ));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> repairRequestCountsByCity(Player player) {
        return ownedBuildingRepository.findByPlayerOrderById(player).stream()
                .filter(OwnedBuilding::isRepairRequested)
                .collect(Collectors.groupingBy(OwnedBuilding::getCity, Collectors.counting()));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> recentPropertyManagerRepairCountsByCity(Player player) {
        return propertyManagementService.recentRepairCountsByCity(player);
    }

    @Transactional(readOnly = true)
    public List<SecretaryTenantEvent> secretaryTenantEvents(Player player) {
        return secretaryTenantEventRepository.findByPlayerAndStatusNot(player, SecretaryTenantEventStatus.COMPLETED);
    }

    @Transactional
    public void dismissSecretaryOffer(long playerId, String secretaryKey) {
        Player player = playerRepository.findById(playerId).orElseThrow();
        player.dismissSecretaryOffer(secretaryKey);
    }

    @Transactional(readOnly = true)
    public java.util.Set<String> ownedLuxuryItemKeys(Player player) {
        return shopService.ownedLuxuryItemKeys(player);
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Integer> ownedGiftQuantitiesByKey(Player player) {
        return shopService.ownedGiftQuantitiesByKey(player);
    }

    @Transactional(readOnly = true)
    public java.util.Map<String, Integer> purchaseCooldownDaysLeftByKey(Player player) {
        return buildingTradeService.purchaseCooldownDaysLeftByKey(player);
    }

    @Transactional
    public String donate(long playerId, int multiplier) {
        return shopService.donate(playerId, multiplier);
    }

    @Transactional
    public String buyLuxuryItem(long playerId, String itemKey) {
        return shopService.buyLuxuryItem(playerId, itemKey);
    }

    @Transactional
    public String buyGiftItem(long playerId, String giftKey, int quantity) {
        return shopService.buyGiftItem(playerId, giftKey, quantity);
    }

    @Transactional
    public String giveGiftToSecretary(long playerId, long ownedSecretaryId, String giftKey, int quantity) {
        return shopService.giveGiftToSecretary(playerId, ownedSecretaryId, giftKey, quantity);
    }

    @Transactional
    public String togglePause(long playerId) {
        Player player = playerRepository.findById(playerId).orElseThrow();
        player.togglePause();
        return player.isPaused() ? "시간 일시정지" : "시간 진행";
    }

    @Transactional
    public String hireSecretary(long playerId, String secretaryKey) {
        return secretaryOperationsService.hireSecretary(playerId, secretaryKey);
    }

    @Transactional
    public String hirePropertyManager(long playerId, String city) {
        return propertyManagementService.hire(playerId, city);
    }

    @Transactional
    public String assignSecretary(long playerId, long ownedSecretaryId, String city) {
        return secretaryOperationsService.assignSecretary(playerId, ownedSecretaryId, city);
    }

    @Transactional
    public String repayLoan(long playerId, long loanId) {
        String result = loanService.repayLoan(playerId, loanId);
        if (result != null && result.contains("완료")) {
            syncPersonalCreditUpgradeIfNeeded(playerId);
        }
        return result;
    }

    @Transactional
    public String repayLoanPartial(long playerId, long loanId, long amount) {
        String result = loanService.repayLoanPartial(playerId, loanId, amount);
        if (result != null && result.contains("완료")) {
            syncPersonalCreditUpgradeIfNeeded(playerId);
        }
        return result;
    }

    private void syncPersonalCreditUpgradeIfNeeded(long playerId) {
        Player player = playerRepository.findById(playerId).orElse(null);
        if (player == null) {
            return;
        }
        List<OwnedBuilding> allBuildings = ownedBuildingRepository.findByPlayerOrderById(player);
        List<Loan> loans = loanService.loans(player);
        long netRent = settlementService.currentRentEstimate(player, allBuildings).net();
        long netWorthTotal = netWorthService.snapshot(player, allBuildings).total();
        var snap = personalCreditService.evaluate(player, allBuildings, loans, netWorthTotal, netRent);
        String leadSecName = secretaryOperationsService.ownedSecretaries(player).stream()
                .findFirst()
                .flatMap(sec -> secretaryCatalog.find(sec.getSecretaryKey()))
                .map(SecretarySpec::name)
                .orElse(null);
        personalCreditService.syncGradeUpgradeNotification(player, snap.grade(), leadSecName, false);
    }

    @Transactional(readOnly = true)
    public PersonalCreditService.CreditSnapshot personalCreditSnapshot(Player player) {
        List<OwnedBuilding> allBuildings = ownedBuildingRepository.findByPlayerOrderById(player);
        List<Loan> loans = loanService.loans(player);
        long netRent = settlementService.currentRentEstimate(player).net();
        return personalCreditSnapshot(player, allBuildings, loans, netRent);
    }

    @Transactional(readOnly = true)
    public PersonalCreditService.CreditSnapshot personalCreditSnapshot(
            Player player,
            List<OwnedBuilding> allBuildings,
            List<Loan> loans,
            long monthlyNetRentIncome
    ) {
        long netWorthTotal = netWorthService.snapshot(player, allBuildings).total();
        return personalCreditService.evaluate(player, allBuildings, loans, netWorthTotal, monthlyNetRentIncome);
    }

    @Transactional(readOnly = true)
    public SpecializedBusinessService.SlotSummary specializedBusinessSlots(List<OwnedBuilding> allBuildings) {
        return specializedBusinessService.summarize(allBuildings);
    }

    @Transactional(readOnly = true)
    public boolean isSpecializedBusinessUnlocked(Player player, com.game.buildingstory.domain.SpecializedBusinessType type) {
        return specializedBusinessService.isTypeUnlocked(player, type);
    }

    @Transactional(readOnly = true)
    public String specializedBusinessBlockReason(Player player, OwnedBuilding building) {
        return specializedBusinessService.conversionBlockReason(player, building);
    }

    @Transactional
    public String borrowAgainstBuilding(long playerId, long buildingId, long requestedAmount) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        List<OwnedBuilding> allBuildings = ownedBuildingRepository.findByPlayerOrderById(player);
        OwnedBuilding building = allBuildings.stream()
                .filter(b -> b.getId().equals(buildingId))
                .findFirst().orElse(null);
        if (building == null) {
            return "보유 중인 건물이 아닙니다";
        }
        if (building.isSpecializedBusiness()) {
            return "특화 운영사업 건물은 담보로 설정할 수 없습니다";
        }
        List<Loan> loans = loanService.loans(player);
        long netRent = settlementService.currentRentEstimate(player, allBuildings).net();
        long netWorthTotal = netWorthService.snapshot(player, allBuildings).total();
        var credit = personalCreditService.evaluate(player, allBuildings, loans, netWorthTotal, netRent);
        long marketVal = cityMarketIndexService.marketValue(player, building);
        long existingPrincipal = loans.stream()
                .filter(l -> l.getBuilding() != null && l.getBuilding().getId().equals(buildingId))
                .mapToLong(Loan::getPrincipal)
                .sum();
        long maxAllowed = credit.additionalLimitForBuilding(marketVal, existingPrincipal);
        return loanService.borrowAgainstBuilding(
                playerId, buildingId, requestedAmount, maxAllowed, credit.grade().getAnnualInterestBps());
    }

    @Transactional
    public String refinanceLoanRate(long playerId, long loanId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        List<OwnedBuilding> allBuildings = ownedBuildingRepository.findByPlayerOrderById(player);
        List<Loan> loans = loanService.loans(player);
        long netRent = settlementService.currentRentEstimate(player, allBuildings).net();
        long netWorthTotal = netWorthService.snapshot(player, allBuildings).total();
        var credit = personalCreditService.evaluate(player, allBuildings, loans, netWorthTotal, netRent);
        return loanService.refinanceLoanRate(playerId, loanId, credit.grade().getAnnualInterestBps());
    }

    @Transactional
    public String refinanceAllLoans(long playerId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        List<OwnedBuilding> allBuildings = ownedBuildingRepository.findByPlayerOrderById(player);
        List<Loan> loans = loanService.loans(player);
        long netRent = settlementService.currentRentEstimate(player, allBuildings).net();
        long netWorthTotal = netWorthService.snapshot(player, allBuildings).total();
        var credit = personalCreditService.evaluate(player, allBuildings, loans, netWorthTotal, netRent);
        return loanService.refinanceAllLoans(playerId, credit.grade().getAnnualInterestBps());
    }

    @Transactional
    public SpecializedBusinessService.ConversionResult convertToSpecializedBusiness(
            long playerId,
            long buildingId,
            com.game.buildingstory.domain.SpecializedBusinessType type
    ) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return specializedBusinessService.convertBuilding(
                playerId,
                buildingId,
                type,
                b -> settlementService.effectiveNetMonthlyIncome(player, b, ownedBuildingRepository.findByPlayerOrderById(player)),
                b -> settlementService.effectiveNetMonthlyIncome(player, b, ownedBuildingRepository.findByPlayerOrderById(player))
        );
    }

    @Transactional
    public String revertToGeneralLease(long playerId, long buildingId) {
        return specializedBusinessService.revertToGeneralLease(playerId, buildingId);
    }

    @Transactional(readOnly = true)
    public long expectedSpecializedNetMonthly(Player player, OwnedBuilding building, com.game.buildingstory.domain.SpecializedBusinessType type, boolean willHaveCitySynergy) {
        long specializedBase = type.applyRentMultiplier(building.getMonthlyRent());
        double cityBonus = secretaryOperationsService.rentBonusPercent(player, building.getCity());
        int synergyPct = willHaveCitySynergy ? com.game.buildingstory.domain.SpecializedBusinessType.CITY_SYNERGY_BONUS_PERCENT : 0;
        long gross = OwnedBuilding.roundRent(Math.round(specializedBase * (100.0 + cityBonus + synergyPct) / 100.0));
        return gross - com.game.buildingstory.domain.EconomyBalanceRules.rentOperatingCost(gross);
    }

    @Transactional
    public String unassignSecretary(long playerId, long ownedSecretaryId) {
        return secretaryOperationsService.unassignSecretary(playerId, ownedSecretaryId);
    }

    @Transactional(readOnly = true)
    public boolean isOfferUnlocked(Player player, BuildingOffer offer) {
        return buildingTradeService.isOfferUnlocked(player, offer);
    }

    @Transactional(readOnly = true)
    public String offerUnlockHint(Player player, BuildingOffer offer) {
        if (isOfferUnlocked(player, offer)) {
            return "";
        }
        return reputationCatalog.unlockTierForBuilding(offer.getCity(), offer.getBuildingSlot())
                .map(tier -> {
                    int remaining = Math.max(0, tier.requiredReputation() - player.getReputation());
                    String requiredText = String.format("%,d", tier.requiredReputation());
                    String remainingText = String.format("%,d", remaining);
                    boolean needsResignation = tier.requiresResignation() && player.isEmployed();
                    if (needsResignation && remaining > 0) {
                        return "평판 " + requiredText + " 달성 + 퇴사 필요 (남은 평판 " + remainingText + ")";
                    }
                    if (needsResignation) {
                        return "직장 퇴사 후 해금 (평판 " + requiredText + " 충족)";
                    }
                    return "평판 " + requiredText + " 달성 시 해금 (남은 평판 " + remainingText + ")";
                })
                .orElse("평판을 올려 해금하세요");
    }

    @Transactional
    public String changeCity(long playerId, String city) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        if (!buildingCatalog.cities().contains(city)) {
            return "존재하지 않는 도시";
        }
        if (!reputationCatalog.isCityUnlocked(city, player.getReputation(), !player.isEmployed())) {
            return "아직 해금되지 않은 도시";
        }
        player.changeCity(city);
        buildingTradeService.ensureOffers(player);
        return grantGovernmentCityEntrySupport(player);
    }

    /**
     * 도시 화면을 처음 열었을 때 해당 도시의 정착 지원금을 한 번만 지급한다.
     * 시작 도시인 청주는 도시 이동 요청이 없으므로 화면 진입용 메서드가 별도로 필요하다.
     */
    @Transactional
    public String enterCurrentCityScreen(long playerId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        return grantGovernmentCityEntrySupport(player);
    }

    private String grantGovernmentCityEntrySupport(Player player) {
        String city = player.getCurrentCity();
        long amount = EconomyBalanceRules.governmentCityEntryGrant(city);
        if (amount == 0L || !player.claimGovernmentCityGrant(city)) {
            return "";
        }
        player.addCash(amount);
        monthlyRecordRepository.save(new MonthlyRecord(
                player,
                RecordType.GOVERNMENT_SUPPORT,
                "정부 정착지원금",
                amount,
                0,
                null,
                city + " 첫 진입 지원"
        ));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(
                player,
                Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1)
        );
        return city + " 정부지원금 " + String.format("%,d원", amount) + " 지급";
    }

    @Transactional
    public void ensureOffers(Player player) {
        buildingTradeService.ensureOffers(player);
    }

    public List<BuildingOffer> allOffers(Player player) {
        return buildingTradeService.allOffers(player);
    }

    @Transactional(readOnly = true)
    public NetWorthTrendView netWorthTrend(Player player) {
        var snapshot = netWorthService.snapshot(player, ownedBuildingRepository.findByPlayerOrderById(player));
        long currentNetWorth = snapshot.total();

        record RawPoint(String label, long value) {}
        java.util.List<RawPoint> rawPoints = new java.util.ArrayList<>();
        String history = player.getNetWorthHistory();
        if (history != null && !history.isBlank()) {
            for (String token : history.split("\\|")) {
                int idx = token.lastIndexOf(':');
                if (idx > 0) {
                    try {
                        rawPoints.add(new RawPoint(token.substring(0, idx), Long.parseLong(token.substring(idx + 1).trim())));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        if (rawPoints.isEmpty()) {
            rawPoints.add(new RawPoint("시작", currentNetWorth));
        }
        rawPoints.add(new RawPoint("현재", currentNetWorth));
        while (rawPoints.size() > 13) {
            rawPoints.remove(0);
        }

        long min = rawPoints.stream().mapToLong(RawPoint::value).min().orElse(currentNetWorth);
        long max = rawPoints.stream().mapToLong(RawPoint::value).max().orElse(currentNetWorth);
        long first = rawPoints.get(0).value();
        long delta = currentNetWorth - first;
        String direction = delta > 0 ? "up" : (delta < 0 ? "down" : "flat");
        String deltaPercentText = first > 0
                ? String.format(java.util.Locale.ROOT, "%+.1f%%", (delta * 100.0) / first)
                : "0.0%";

        double width = 360.0;
        double height = 96.0;
        double padX = 12.0;
        double padY = 12.0;
        double innerW = width - padX * 2;
        double innerH = height - padY * 2;
        double span = Math.max(1.0, (double) (max - min));

        StringBuilder line = new StringBuilder();
        StringBuilder area = new StringBuilder();
        java.util.List<NetWorthDot> dots = new java.util.ArrayList<>();
        for (int i = 0; i < rawPoints.size(); i++) {
            RawPoint p = rawPoints.get(i);
            double x = padX + (rawPoints.size() == 1 ? innerW / 2.0 : (innerW * i) / (rawPoints.size() - 1));
            double y = max == min
                    ? padY + innerH / 2.0
                    : padY + innerH - ((p.value() - min) / span) * innerH;
            String coord = String.format(java.util.Locale.ROOT, "%.1f,%.1f", x, y);
            if (i > 0) line.append(' ');
            line.append(coord);
            if (i == 0) {
                area.append(String.format(java.util.Locale.ROOT, "%.1f,%.1f ", x, height - 2.0));
            }
            area.append(coord).append(' ');
            if (i == rawPoints.size() - 1) {
                area.append(String.format(java.util.Locale.ROOT, "%.1f,%.1f", x, height - 2.0));
            }
            dots.add(new NetWorthDot(
                    String.format(java.util.Locale.ROOT, "%.1f", x),
                    String.format(java.util.Locale.ROOT, "%.1f", y),
                    p.label(),
                    stockMoneyText(p.value())
            ));
        }

        return new NetWorthTrendView(
                currentNetWorth,
                delta,
                deltaPercentText,
                direction,
                line.toString(),
                area.toString(),
                dots,
                rawPoints.get(0).label(),
                rawPoints.get(rawPoints.size() - 1).label(),
                stockMoneyText(min),
                stockMoneyText(max),
                snapshot.buildingAssets(),
                snapshot.stockAssets(),
                snapshot.debt(),
                snapshot.depositLiability()
        );
    }

    public record NetWorthDot(String cx, String cy, String label, String valueText) {
    }

    public record NetWorthTrendView(
            long currentNetWorth,
            long deltaAmount,
            String deltaPercentText,
            String direction,
            String polylinePoints,
            String areaPoints,
            java.util.List<NetWorthDot> dots,
            String startLabel,
            String endLabel,
            String minText,
            String maxText,
            long buildingAssets,
            long stockAssets,
            long totalDebt,
            long depositLiability
    ) {
    }

    @Transactional(readOnly = true)
    public CityMarketIndexService.SparklineView cityMarketIndexSparkline(Player player, String city) {
        return cityMarketIndexService.sparkline(player, city);
    }

    @Transactional(readOnly = true)
    public List<OwnedBuilding> allOwnedBuildings(Player player) {
        return ownedBuildingRepository.findByPlayerOrderById(player);
    }

    @Transactional(readOnly = true)
    public String cityUnlockHint(Player player, String city) {
        if (reputationCatalog.isCityUnlocked(city, player.getReputation(), !player.isEmployed())) {
            return "";
        }
        return reputationCatalog.all().stream()
                .filter(tier -> city.equals(tier.unlockCity()) && tier.unlockBuildingSlot() == 1)
                .findFirst()
                .map(tier -> {
                    int remaining = Math.max(0, tier.requiredReputation() - player.getReputation());
                    if (remaining > 0) {
                        return "평판 " + String.format("%,d", remaining) + " 남음";
                    }
                    if (tier.requiresResignation() && player.isEmployed()) {
                        return "퇴사 필요";
                    }
                    return "잠김";
                })
                .orElse("잠김");
    }

    @Transactional(readOnly = true)
    public String nextCityUnlockSummary(Player player) {
        for (String city : buildingCatalog.cities()) {
            if (!reputationCatalog.isCityUnlocked(city, player.getReputation(), !player.isEmployed())) {
                String hint = cityUnlockHint(player, city);
                if (!hint.isBlank()) {
                    return city + "까지 " + hint;
                }
            }
        }
        return "";
    }

    @Transactional(readOnly = true)
    public String buildingValuationProfitPercentText(Player player, OwnedBuilding building) {
        long purchasePrice = building.getPurchasePrice();
        if (purchasePrice <= 0L) {
            return "0.0%";
        }
        long profit = cityMarketIndexService.valuationProfit(player, building);
        if (profit == 0L) {
            return "0.0%";
        }
        double percent = (profit * 100.0) / purchasePrice;
        return String.format(java.util.Locale.ROOT, "%+.1f%%", percent);
    }

    @Transactional(readOnly = true)
    public AnnualReportView annualReportView(Player player) {
        return parseAnnualReport(player.getPendingAnnualReport());
    }

    @Transactional(readOnly = true)
    public List<AnnualReportView> annualReportHistory(Player player) {
        String rawHistory = player.getAnnualReportHistory();
        if (rawHistory == null || rawHistory.isBlank()) {
            return List.of();
        }
        List<AnnualReportView> list = new java.util.ArrayList<>();
        for (String line : rawHistory.split("\\R")) {
            AnnualReportView view = parseAnnualReport(line);
            if (view != null) {
                list.add(view);
            }
        }
        java.util.Collections.reverse(list);
        return list;
    }

    private AnnualReportView parseAnnualReport(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String[] parts = raw.split("\\|", -1);
        if (parts.length < 9) {
            return null;
        }
        try {
            int year = Integer.parseInt(parts[0]);
            String grade = parts[1];
            long netWorth = Long.parseLong(parts[2]);
            long growthAmount = Long.parseLong(parts[3]);
            long growthPct10 = Long.parseLong(parts[4]);
            int buildingCount = Integer.parseInt(parts[5]);
            long monthlyRent = Long.parseLong(parts[6]);
            String topBuildingName = parts[7].isBlank() ? "없음" : parts[7];
            long topBuildingRent = Long.parseLong(parts[8]);
            String gradeLabel = switch (grade) {
                case "S" -> "최우수 경영";
                case "A" -> "우수 성장";
                case "B" -> "안정 운영";
                default -> "재정비 필요";
            };
            String comment = switch (grade) {
                case "S" -> "눈부신 자산 증식을 기록한 최고의 한 해였습니다! 다음 해에도 주도권을 이어가세요.";
                case "A" -> "탄탄한 임대 수익과 자산 성장이 돋보인 성공적인 한 해였습니다.";
                case "B" -> "큰 흔들림 없이 안정적으로 포트폴리오를 지켜낸 한 해였습니다.";
                default -> "시장 변동성이 컸던 한 해였습니다. 올해는 현금흐름과 급매 기회를 노려보세요.";
            };
            double pct = growthPct10 / 10.0;
            String growthPctText = String.format(java.util.Locale.ROOT, "%+.1f%%", pct);
            String growthAmountText = (growthAmount >= 0 ? "+" : "-") + stockMoneyText(Math.abs(growthAmount));
            return new AnnualReportView(
                    year,
                    grade,
                    gradeLabel,
                    netWorth,
                    stockMoneyText(netWorth),
                    growthAmount,
                    growthAmountText,
                    growthPctText,
                    growthAmount >= 0L,
                    buildingCount,
                    stockMoneyText(monthlyRent),
                    topBuildingName,
                    topBuildingRent > 0L ? stockMoneyText(topBuildingRent) : "-",
                    comment,
                    annualCompanyView(CompanyAnnualResult.parse(parts))
            );
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    @Transactional
    public void dismissAnnualReport(long playerId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        player.clearPendingAnnualReport();
    }

    public record AnnualReportView(
            int year,
            String grade,
            String gradeLabel,
            long netWorth,
            String netWorthText,
            long growthAmount,
            String growthAmountText,
            String growthPctText,
            boolean growthPositive,
            int buildingCount,
            String monthlyRentText,
            String topBuildingName,
            String topBuildingRentText,
            String comment,
            AnnualCompanyView company
    ) {}

    /** 회사가 없던 해와 예전 결산 기록에는 null이다. */
    private AnnualCompanyView annualCompanyView(CompanyAnnualResult result) {
        if (result == null) {
            return null;
        }
        String period = result.months() < 12 ? " (" + result.months() + "개월)" : "";
        Long previous = result.previousPaidUsers();
        long change = previous == null ? 0L : result.paidUsers() - previous;
        return new AnnualCompanyView(
                result.stageName(),
                result.promoted(),
                result.gradeRaised(),
                "연 매출" + period,
                annualCompanyMoney(result.revenue()),
                "연 영업이익" + period,
                (result.operatingProfit() > 0L ? "+" : "") + annualCompanyMoney(result.operatingProfit()),
                result.operatingProfit() >= 0L,
                CompanyGuidanceService.people(result.paidUsers()),
                previous == null ? "" : "작년보다 " + (change >= 0L ? "+" : "-")
                        + CompanyGuidanceService.people(Math.abs(change)),
                result.enterpriseValue() > 0L ? annualCompanyMoney(result.enterpriseValue()) : "산정 전"
        );
    }

    /** 회사 금액은 커서 억 원 아래를 버리고 읽기 쉽게 보여 준다. */
    private String annualCompanyMoney(long amount) {
        long eok = 100_000_000L;
        return moneyText.format(Math.abs(amount) >= eok ? amount / eok * eok : amount);
    }

    public record AnnualCompanyView(
            String stageName,
            boolean promoted,
            boolean gradeRaised,
            String revenueLabel,
            String revenueText,
            String profitLabel,
            String profitText,
            boolean profitPositive,
            String usersText,
            String usersChangeText,
            String valueText
    ) {}

    private String formatPercent(double value) {
        return GameTextFormatter.percent(value);
    }
}
