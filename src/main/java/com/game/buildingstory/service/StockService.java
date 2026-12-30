package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.GameEventStatus;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.NpcCompanyListing;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.GameEventRepository;
import com.game.buildingstory.repo.CompanyListingRepository;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.NpcCompanyListingRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class StockService {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(StockService.class);
    /*
     * StockService는 주식 컨텐츠의 서버 규칙을 담당한다.
     *
     * 주요 책임:
     * 1. 순자산과 평판 조건 달성 후 주식 기능 개방 예약/이벤트 표시
     * 2. 종목별 가격 이력 생성과 5일 주기 가격 갱신
     * 3. 개인 현금과 증권계좌 예수금 사이의 입출금
     * 4. 현재가 기준 즉시 매수/매도
     * 5. 업종 호황/불황 뉴스 효과 적용
     *
     * 예수금은 원 단위지만 개인 현금과 분리한다. 주문은 예수금 안에서만 체결된다.
     */
    public static final String STOCK_UNLOCK_EFFECT = "STOCK_OPEN";
    private static final String STOCK_UNLOCK_IMAGE = "AI 주식 이미지";
    private static final int UPDATE_INTERVAL_DAYS = 5;
    private static final int DEFAULT_CHART_CANDLE_COUNT = 73;
    private static final double INDUSTRY_MOVE_PERCENT = 0.9;
    private static final double TRADE_FEE_RATE = 0.003;
    private static final long STOCK_UNLOCK_NET_WORTH = 3_000_000_000L;
    private static final int STOCK_UNLOCK_REPUTATION = 8_250;

    private Random random = new Random();
    private final StockCatalog stockCatalog;
    private final StockUniverseService stockUniverseService;
    private final StockCompanyOverviewCatalog stockCompanyOverviewCatalog;
    private final ListedCompanyService listedCompanyService;
    private final ListedCompanyFinancialService listedCompanyFinancialService;
    private final StockFinancialDataService stockFinancialDataService;
    private final StockMarketRegimeService stockMarketRegimeService;
    private final StockMarketIndexService stockMarketIndexService;
    private final StockPriceModel stockPriceModel;
    private final CompanyActivityService companyActivityService;
    private final CompanyEventChainService companyEventChainService;
    private final CompanySpecialEventService companySpecialEventService;
    private final CompanyDecisionService companyDecisionService;
    private final CompanyRivalryService companyRivalryService;
    private final CompanyMilestoneService companyMilestoneService;
    private final ProductLifecycleService productLifecycleService;
    private final StockLiquidityService stockLiquidityService;
    private final StockMarketNewsService stockMarketNewsService;
    private final StockIndustryNewsService stockIndustryNewsService;
    private final StockCompanyNewsService stockCompanyNewsService;
    private final StockNewsFeedService stockNewsFeedService;
    private final StockChartDataService stockChartDataService;
    private final GameEventRepository gameEventRepository;
    private final OwnedStockRepository ownedStockRepository;
    private final StockPriceHistoryRepository stockPriceHistoryRepository;
    private final StockTradeHistoryRepository stockTradeHistoryRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final LoanRepository loanRepository;
    private final CityMarketIndexService cityMarketIndexService;
    private final CompanyListingRepository companyListingRepository;
    private final StockLimitOrderRepository stockLimitOrderRepository;
    private final NpcCompanyListingRepository npcCompanyListingRepository;
    private final BigInvestorInterviewService bigInvestorInterviewService;
    private final BigInvestorInterviewModel bigInvestorInterviewModel;

    public StockService(
            StockCatalog stockCatalog,
            StockUniverseService stockUniverseService,
            StockCompanyOverviewCatalog stockCompanyOverviewCatalog,
            ListedCompanyService listedCompanyService,
            ListedCompanyFinancialService listedCompanyFinancialService,
            StockFinancialDataService stockFinancialDataService,
            StockMarketRegimeService stockMarketRegimeService,
            StockMarketIndexService stockMarketIndexService,
            StockPriceModel stockPriceModel,
            CompanyActivityService companyActivityService,
            CompanyEventChainService companyEventChainService,
            CompanySpecialEventService companySpecialEventService,
            CompanyDecisionService companyDecisionService,
            CompanyRivalryService companyRivalryService,
            CompanyMilestoneService companyMilestoneService,
            ProductLifecycleService productLifecycleService,
            StockLiquidityService stockLiquidityService,
            StockMarketNewsService stockMarketNewsService,
            StockIndustryNewsService stockIndustryNewsService,
            StockCompanyNewsService stockCompanyNewsService,
            StockNewsFeedService stockNewsFeedService,
            StockChartDataService stockChartDataService,
            GameEventRepository gameEventRepository,
            OwnedStockRepository ownedStockRepository,
            StockPriceHistoryRepository stockPriceHistoryRepository,
            StockTradeHistoryRepository stockTradeHistoryRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            LoanRepository loanRepository,
            CityMarketIndexService cityMarketIndexService,
            CompanyListingRepository companyListingRepository,
            StockLimitOrderRepository stockLimitOrderRepository,
            NpcCompanyListingRepository npcCompanyListingRepository,
            BigInvestorInterviewService bigInvestorInterviewService,
            BigInvestorInterviewModel bigInvestorInterviewModel
    ) {
        this.stockCatalog = stockCatalog;
        this.stockUniverseService = stockUniverseService;
        this.stockCompanyOverviewCatalog = stockCompanyOverviewCatalog;
        this.listedCompanyService = listedCompanyService;
        this.listedCompanyFinancialService = listedCompanyFinancialService;
        this.stockFinancialDataService = stockFinancialDataService;
        this.stockMarketRegimeService = stockMarketRegimeService;
        this.stockMarketIndexService = stockMarketIndexService;
        this.stockPriceModel = stockPriceModel;
        this.companyActivityService = companyActivityService;
        this.companyEventChainService = companyEventChainService;
        this.companySpecialEventService = companySpecialEventService;
        this.companyDecisionService = companyDecisionService;
        this.companyRivalryService = companyRivalryService;
        this.companyMilestoneService = companyMilestoneService;
        this.productLifecycleService = productLifecycleService;
        this.stockLiquidityService = stockLiquidityService;
        this.stockMarketNewsService = stockMarketNewsService;
        this.stockIndustryNewsService = stockIndustryNewsService;
        this.stockCompanyNewsService = stockCompanyNewsService;
        this.stockNewsFeedService = stockNewsFeedService;
        this.stockChartDataService = stockChartDataService;
        this.gameEventRepository = gameEventRepository;
        this.ownedStockRepository = ownedStockRepository;
        this.stockPriceHistoryRepository = stockPriceHistoryRepository;
        this.stockTradeHistoryRepository = stockTradeHistoryRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.loanRepository = loanRepository;
        this.cityMarketIndexService = cityMarketIndexService;
        this.companyListingRepository = companyListingRepository;
        this.stockLimitOrderRepository = stockLimitOrderRepository;
        this.npcCompanyListingRepository = npcCompanyListingRepository;
        this.bigInvestorInterviewService = bigInvestorInterviewService;
        this.bigInvestorInterviewModel = bigInvestorInterviewModel;
    }

    /** 테스트에서 5일 갱신 난수를 고정해 동일 가격 회귀를 검증한다. */
    void setRandomForTest(Random random) {
        this.random = random;
    }

    @Transactional(readOnly = true)
    public List<StockSpec> stocks() {
        return stockCatalog.initial();
    }

    @Transactional(readOnly = true)
    public List<StockSpec> stocks(Player player) {
        return stockUniverseService.stocks(player);
    }

    public void ensureUnlockSchedule(Player player) {
        // 순자산과 평판 조건을 충족하면 2일 뒤 계좌 개설 이벤트를 예약한다.
        if (player.isStockContentUnlocked() || player.hasStockUnlockSchedule()) {
            return;
        }
        if (player.getReputation() >= STOCK_UNLOCK_REPUTATION && netWorth(player) >= STOCK_UNLOCK_NET_WORTH) {
            player.scheduleStockUnlock(player.getElapsedDays() + 2);
        }
    }

    /** 주식 개방 장면 이벤트인지 판별한다. 개편 전 세이브에 남아 있던 stock_unlock_* 이벤트도 포함한다. */
    public static boolean isStockOpeningEvent(GameEvent event) {
        return event != null && (STOCK_UNLOCK_EFFECT.equals(event.getEffectKey())
                || (event.getEventKey() != null && event.getEventKey().startsWith("stock_unlock_")));
    }

    public boolean activateUnlockNoticeIfDue(Player player) {
        // 개방일이 되었더라도 이미 다른 이벤트 모달이 떠 있으면 새 이벤트를 겹치지 않는다.
        ensureUnlockSchedule(player);
        if (!player.isStockUnlockDue() || player.isStockUnlockNoticeShown()) {
            return false;
        }
        if (gameEventRepository.findFirstByPlayerAndStatus(player, GameEventStatus.ACTIVE).isPresent()) {
            return false;
        }
        player.unlockStockContent();
        PhoneRecords.first(player, PhoneRecords.First.STOCK);
        player.markStockUnlockNoticeShown();
        ensureMarketInitialized(player);
        gameEventRepository.save(new GameEvent(
                player,
                "stock_unlock_" + player.getId(),
                "주식 투자 개방",
                "자산과 신용 기준을 충족해 증권 계좌가 개설되었습니다. 이제 주식 투자를 할 수 있습니다.",
                STOCK_UNLOCK_IMAGE,
                STOCK_UNLOCK_EFFECT,
                "확인"
        ));
        player.pause();
        return true;
    }

    public void processPriceUpdates(Player player) {
        long started = System.nanoTime();
        // 모든 종목의 가격은 같은 날 한 번에 갱신된다. 일부 종목만 갱신되면 차트 기준일이 어긋난다.
        if (!player.isStockContentUnlocked()) {
            return;
        }
        ensureMarketInitialized(player);
        bigInvestorInterviewService.expireIfTimedOut(player);
        if (!isPriceUpdateDue(player)) {
            return;
        }
        long ready = System.nanoTime();
        // 기사를 먼저 정하고 봉을 계산한다. 소식은 나온 봉에서 바로 움직인다.
        stockMarketNewsService.publishDueNews(player);
        stockIndustryNewsService.publishDueNews(player);
        stockCompanyNewsService.publishDueNews(player);
        companyEventChainService.publishDueNews(player);
        companySpecialEventService.publishDueNews(player);
        companyRivalryService.publishDueNews(player);
        companyDecisionService.publishDueNews(player, lastMarketUpdateDay(player));
        Map<String, Double> interviewHeatDeltas = bigInvestorInterviewService.advanceForPriceUpdate(player);
        long published = System.nanoTime();
        StockMarketRegimeService.MarketPulse marketPulse = stockMarketRegimeService.currentPulse(player);
        double marketNewsPercent = stockMarketNewsService.activePriceEffectPercent(player);
        Map<String, ListedCompany> companies = listedCompanyService.companiesByStockKey(player);
        var industryEffects = stockIndustryNewsService.activePriceEffectsByIndustry(player);
        var companyEffects = stockCompanyNewsService.activePriceEffectsByStock(player);
        var marketShares = stockMarketNewsService.unevenPriceBasis(player)
                .map(basis -> marketNewsShares(player, basis, companies)).orElse(Map.of());
        Map<String, Double> industryMoves = new HashMap<>();
        int previousUpdateDay = lastMarketUpdateDay(player);
        Map<String, StockPriceHistory> latestCandlesByKey = stockPriceHistoryRepository
                .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, previousUpdateDay).stream()
                .collect(Collectors.toMap(StockPriceHistory::getStockKey, Function.identity(), (first, ignored) -> first));
        Map<String, Long> latestFairValuesByKey =
                stockFinancialDataService.latestNpcFairValuesByStockKey(player);
        stockUniverseService.stocks(player).forEach(stock -> {
            double industryMove = industryMoves.computeIfAbsent(stock.industry(),
                    industry -> StockPriceModel.heavyTailed(random) * INDUSTRY_MOVE_PERCENT);
            appendNextHistory(player, stock, companies.get(stock.key()), marketPulse, industryMove,
                    new NewsMove(marketNewsPercent * stock.beta() * marketShares.getOrDefault(stock.key(), 1.0),
                            industryEffects.getOrDefault(stock.industry(), 0.0) * stock.industryBeta(),
                            companyEffects.getOrDefault(stock.key(), 0.0)),
                    interviewHeatDeltas.get(stock.key()),
                    latestCandlesByKey.get(stock.key()),
                    latestFairValuesByKey.get(stock.key()));
        });
        long candles = System.nanoTime();
        stockLiquidityService.refreshAll(player, bigInvestorInterviewService.activeSellLimitMultipliers(player));
        bigInvestorInterviewService.startInterviewIfEligible(player);
        stockMarketIndexService.recordCurrent(player);
        stockMarketRegimeService.recordQuarterExposure(player);
        stockMarketRegimeService.advance(player);
        long market = System.nanoTime();
        stockMarketNewsService.afterPriceUpdate(player);
        stockIndustryNewsService.afterPriceUpdate(player);
        stockCompanyNewsService.afterPriceUpdate(player);
        companyActivityService.afterPriceUpdate(player);
        companyMilestoneService.afterPriceUpdate(player);
        productLifecycleService.afterPriceUpdate(player);
        LOG.debug(
                "stock tick day={} setupUs={} newsUs={} candlesUs={} marketUs={} companyUs={}",
                player.getElapsedDays(), (ready - started) / 1000, (published - ready) / 1000, (candles - published) / 1000,
                (market - candles) / 1000, (System.nanoTime() - market) / 1000);
    }

    /** 오늘이 5일마다 돌아오는 시장 갱신일인지 확인한다. 실적도 이날 함께 공개한다. */
    @Transactional(readOnly = true)
    public boolean isPriceUpdateDue(Player player) {
        return player.getElapsedDays() - lastMarketUpdateDay(player) >= UPDATE_INTERVAL_DAYS;
    }

    @Transactional(readOnly = true)
    public StockMarketStatusView marketStatus(Player player) {
        int lastUpdateDay = lastMarketUpdateDay(player);
        int daysSinceUpdate = Math.max(0, player.getElapsedDays() - lastUpdateDay);
        int daysUntilNextUpdate = Math.max(0, UPDATE_INTERVAL_DAYS - daysSinceUpdate);
        int progressPercent = Math.min(100, daysSinceUpdate * 100 / UPDATE_INTERVAL_DAYS);
        StockMarketIndexService.IndexSnapshot index = stockMarketIndexService.current(player);
        return new StockMarketStatusView(
                player.dateTextAfterDays(daysUntilNextUpdate),
                daysUntilNextUpdate,
                GameCalendar.monthIndex(lastUpdateDay) / 3 < GameCalendar.monthIndex(player.getElapsedDays()) / 3
                        ? daysUntilNextUpdate
                        : daysUntilEarnings(player, FiscalQuarter.nextQuarterStartElapsedDay(player)),
                progressPercent,
                stockNewsFeedService.latestIssue(player),
                stockMarketRegimeService.indicatorText(player),
                indexValueText(index.indexBasisPoints()),
                signedPercent(index.changeBasisPoints() / 100.0),
                changeDirection(index.changeBasisPoints()),
                index.constituentCount(),
                stockNewsFeedService.biggestMover(player, stockUniverseService.baseStocks(player), lastUpdateDay)
        );
    }

    public void ensureMarketInitialized(Player player) {
        // 상장기업 소유구조를 먼저 만든 뒤 가격 이력을 만든다. 기존 행은 보존하므로 화면 진입 때마다 초기화되지 않는다.
        listedCompanyService.ensureCompaniesInitialized(player);
        listedCompanyFinancialService.ensureBaselineHistory(player);
        stockMarketRegimeService.ensureInitialized(player);
        var latestPriceOpt = stockPriceHistoryRepository.findFirstByPlayerOrderByElapsedDaysDescIdDesc(player);
        java.util.Set<String> existingPriceKeys = latestPriceOpt
                .map(latest -> stockPriceHistoryRepository
                        .findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(player, List.of(latest.getElapsedDays())).stream()
                        .map(StockPriceHistory::getStockKey)
                        .collect(Collectors.toSet()))
                .orElseGet(java.util.HashSet::new);
        stockUniverseService.baseStocks(player).forEach(stock -> {
            if (!existingPriceKeys.contains(stock.key())
                    && !stockPriceHistoryRepository.existsByPlayerAndStockKey(player, stock.key())) {
                stockPriceHistoryRepository.save(new StockPriceHistory(
                        player,
                        stock.key(),
                        stock.basePrice(),
                        stock.basePrice(),
                        stock.basePrice(),
                        stock.basePrice(),
                        initialVolume(stock)
                ));
            }
        });
        stockChartDataService.ensureInitialHistory(player);
        stockLiquidityService.ensureInitialized(player);
        stockMarketIndexService.ensureInitialized(player);
    }

    /** 목록에서 신규 상장 배지를 즉시 판단한다. 마일스톤 백필을 기다리지 않는다. */
    @Transactional(readOnly = true)
    public java.util.Set<String> newNpcListingKeys(Player player) {
        return stockUniverseService.newNpcListingKeys(player);
    }

    public boolean isNewNpcListing(Player player, String stockKey) {
        if (stockUniverseService.isPlayerCompany(stockKey)) {
            return false;
        }
        int listingDay = stockUniverseService.npcListingDay(player, stockKey);
        return listingDay > 0 && listingDay >= player.getElapsedDays() - 90;
    }

    @Transactional(readOnly = true)
    public List<StockQuoteView> stockQuotes(Player player) {
        Map<String, OwnedStock> ownedStocks = ownedStockRepository.findByPlayer(player).stream()
                .collect(Collectors.toMap(OwnedStock::getStockKey, Function.identity()));
        Map<String, ListedCompany> companies = listedCompanyService.companiesByStockKey(player);
        return stockUniverseService.stocks(player).stream()
                .map(stock -> quote(player, stock, ownedStocks.get(stock.key()), companies.get(stock.key())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StockListQuoteView> stockListQuotes(Player player) {
        Map<String, OwnedStock> ownedStocks = ownedStockRepository.findByPlayer(player).stream()
                .collect(Collectors.toMap(OwnedStock::getStockKey, Function.identity()));
        Map<String, ListedCompany> companies = listedCompanyService.companiesByStockKey(player);
        int firstQuoteDay = lastMarketUpdateDay(player) - UPDATE_INTERVAL_DAYS;
        Map<String, List<StockPriceHistory>> pricesByStock = stockPriceHistoryRepository
                .findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(player, firstQuoteDay)
                .stream()
                .collect(Collectors.groupingBy(StockPriceHistory::getStockKey));
        return stockUniverseService.stocks(player).stream()
                .map(stock -> listQuote(
                        player,
                        stock,
                        ownedStocks.get(stock.key()),
                        companies.get(stock.key()),
                        recentQuotes(player, stock.key(), pricesByStock)
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public long heldMarketValue(Player player) {
        if (!isUnlocked(player)) return 0;
        var holdings = ownedStockRepository.findByPlayer(player).stream()
                .filter(position -> position.getQuantity() > 0)
                .toList();
        if (holdings.isEmpty()) return 0;
        var closes = stockPriceHistoryRepository.latestHeldPrices(player.getId()).stream()
                .collect(Collectors.toMap(StockPriceHistory::getStockKey, StockPriceHistory::getClosePrice));
        long value = 0;
        for (var holding : holdings) {
            Long close = closes.get(holding.getStockKey());
            if (close == null) {
                close = stockUniverseService.find(player, holding.getStockKey()).map(StockSpec::basePrice).orElse(0L);
            }
            value += holding.getQuantity() * close;
        }
        return value;
    }

    /**
     * 공모주 청약으로 예수금에서 빠져 대기 중인 예약금. 수수료는 이미 비용으로 확정됐으므로
     * 환불·배정 대상인 예약금만 자산으로 집계한다. 정산된 청약은 환불/보유주식으로 이미 반영된다.
     */
    @Transactional(readOnly = true)
    public long pendingSubscriptionValue(Player player) {
        if (player == null || !isUnlocked(player)) return 0;
        long total = 0;
        for (NpcCompanyListing listing : npcCompanyListingRepository.findByPlayerOrderByTargetElapsedDayAsc(player)) {
            if (listing.hasSubscription() && !listing.isSubscriptionSettled()) {
                total = Math.addExact(total, listing.getSubscriptionReservedAmount());
            }
        }
        return total;
    }

    private List<StockPriceHistory> recentQuotes(
            Player player, String stockKey, Map<String, List<StockPriceHistory>> pricesByStock
    ) {
        var rows = pricesByStock.getOrDefault(stockKey, List.of());
        return rows.size() >= 2 ? rows : stockPriceHistoryRepository
                .findTop2ByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, stockKey);
    }

    @Transactional(readOnly = true)
    public StockQuoteView selectedStockQuote(Player player, String stockKey) {
        StockSpec stock = stockUniverseService.find(player, stockKey)
                .orElseGet(() -> stockUniverseService.stocks(player).get(0));
        OwnedStock ownedStock = ownedStockRepository.findByPlayerAndStockKey(player, stock.key()).orElse(null);
        ListedCompany company = listedCompanyService.companiesByStockKey(player).get(stock.key());
        return quote(player, stock, ownedStock, company);
    }

    @Transactional(readOnly = true)
    public List<StockTradeHistory> tradeHistories(Player player) {
        return stockTradeHistoryRepository.findByPlayerAndElapsedDaysGreaterThanEqualOrderByElapsedDaysDescIdDesc(
                player,
                Math.max(1, player.getElapsedDays() - 89)
        );
    }

    @Transactional(readOnly = true)
    public List<StockNewsArticleView> newsArticles(Player player) {
        return stockNewsFeedService.latestArticles(player);
    }

    @Transactional(readOnly = true)
    public Optional<StockNewsArticleView> latestDigest(Player player) {
        return stockNewsFeedService.latestDigest(player);
    }

    public boolean hasNewsPublishedToday(Player player) {
        return stockNewsFeedService.hasNewsPublishedToday(player);
    }

    public Optional<StockNewsArticleView> newsArticle(Player player, long articleId) {
        return stockNewsFeedService.article(player, articleId);
    }

    public boolean markNewsRead(Player player, long articleId) {
        return stockNewsFeedService.markRead(player, articleId);
    }

    @Transactional(readOnly = true)
    public StockHoldingSummaryView holdingSummary(Player player) {
        return holdingSummary(player, stockListQuotes(player));
    }

    public StockHoldingSummaryView holdingSummary(Player player, List<StockListQuoteView> stockQuotes) {
        // 보유요약은 현재가 기준 평가금액과 평균단가 기준 원가를 비교해 전체 손익을 계산한다.
        List<StockListQuoteView> ownedQuotes = stockQuotes.stream()
                .filter(quote -> quote.quantity() > 0)
                .toList();
        long totalQuantity = ownedQuotes.stream().mapToLong(StockListQuoteView::quantity).sum();
        long totalCost = ownedQuotes.stream().mapToLong(StockListQuoteView::totalCostBasis).sum();
        long totalValuation = ownedQuotes.stream().mapToLong(quote -> quote.currentPrice() * quote.quantity()).sum();
        long totalProfit = totalValuation - totalCost;
        var tradeSummary = stockTradeHistoryRepository.titleTradeSummary(player);
        long totalRealizedProfit = tradeSummary == null || tradeSummary.getRealizedProfit() == null ? 0L : tradeSummary.getRealizedProfit();
        long totalDividendIncome = tradeSummary == null || tradeSummary.getDividendIncome() == null ? 0L : tradeSummary.getDividendIncome();
        long totalFees = tradeSummary == null || tradeSummary.getTotalFees() == null ? 0L : tradeSummary.getTotalFees();
        return new StockHoldingSummaryView(
                ownedQuotes.size(),
                totalQuantity,
                totalCost,
                totalValuation,
                totalProfit,
                totalRealizedProfit,
                totalDividendIncome,
                totalFees,
                summaryMoneyText(totalCost),
                summaryMoneyText(totalValuation),
                profitText(totalProfit, totalCost),
                changeDirection(totalProfit),
                signedPrice(totalRealizedProfit),
                changeDirection(totalRealizedProfit),
                stockPriceText(totalDividendIncome),
                stockPriceText(totalFees)
        );
    }

    /** 투자현황의 종목별·업종별 누적 값. 화면에서 범위를 바꿔 계산한다. */
    public Map<String, StockPortfolioStat> portfolioStats(Player player) {
        Map<String, StockPortfolioStat> stats = new HashMap<>();
        stockTradeHistoryRepository.cumulativeStatsByStock(player).forEach(row ->
                stats.put(row.getStockKey(), new StockPortfolioStat(
                        row.getRealizedProfit() == null ? 0 : row.getRealizedProfit(),
                        row.getDividendIncome() == null ? 0 : row.getDividendIncome(),
                        row.getFees() == null ? 0 : row.getFees())));
        return stats;
    }

    @Transactional(readOnly = true)
    public StockInvestmentPerformanceView investmentPerformance(Player player) {
        if (player == null) {
            return StockInvestmentPerformanceView.empty();
        }
        List<StockTradeHistory> trades = stockTradeHistoryRepository.findByPlayerOrderByElapsedDaysDescIdDesc(player);
        long realized = 0L;
        long fees = 0L;
        long dividends = 0L;
        long sellCount = 0L;
        long winCount = 0L;
        Map<Integer, long[]> monthlyByIndex = new HashMap<>();
        for (StockTradeHistory trade : trades) {
            fees = Math.addExact(fees, trade.getFee());
            if ("배당".equals(trade.getTradeType())) {
                dividends = Math.addExact(dividends, trade.getNetAmount());
                continue;
            }
            if (!"매도".equals(trade.getTradeType())) {
                continue;
            }
            long profit = trade.getRealizedProfit();
            realized = Math.addExact(realized, profit);
            sellCount++;
            if (profit > 0L) {
                winCount++;
            }
            int monthIndex = GameCalendar.monthIndex(Math.max(1, trade.getElapsedDays()));
            long[] acc = monthlyByIndex.computeIfAbsent(monthIndex, ignored -> new long[4]);
            acc[0] = Math.addExact(acc[0], profit);
            acc[1] = Math.addExact(acc[1], trade.getCostBasis());
            acc[2]++;
            if (profit > 0L) {
                acc[3]++;
            }
        }
        long totalIncome = Math.addExact(realized, dividends);
        int currentMonthIndex = GameCalendar.monthIndex(Math.max(1, player.getElapsedDays()));
        List<StockInvestmentPerformanceView.MonthlyPerformance> monthly = new ArrayList<>();
        for (int offset = 0; offset < 6; offset++) {
            int index = currentMonthIndex - offset;
            if (index < 0) {
                break;
            }
            int year = index / 12 + 1;
            int month = index % 12 + 1;
            long[] acc = monthlyByIndex.getOrDefault(index, new long[4]);
            boolean hasSells = acc[2] > 0L;
            String detail = hasSells
                    ? acc[2] + "건 매도 · " + acc[3] + "승"
                    : "매도 없음";
            String returnText = hasSells && acc[1] > 0L
                    ? signedPercent(acc[0] * 100.0 / acc[1])
                    : "—";
            monthly.add(new StockInvestmentPerformanceView.MonthlyPerformance(
                    year + "년 " + month + "월",
                    detail,
                    returnText,
                    hasSells ? signedPrice(acc[0]) : "—",
                    changeDirection(acc[0])
            ));
        }
        String winRateText = sellCount == 0L
                ? "—"
                : String.format(Locale.ROOT, "%.1f%%", winCount * 100.0 / sellCount);
        String winRateDetail = sellCount == 0L
                ? "매도 이력 없음"
                : winCount + "승 / " + sellCount + "매도";
        return new StockInvestmentPerformanceView(
                realized,
                signedPrice(realized),
                changeDirection(realized),
                sellCount,
                winCount,
                winRateText,
                winRateDetail,
                fees,
                stockPriceText(fees),
                dividends,
                stockPriceText(dividends),
                totalIncome,
                signedPrice(totalIncome),
                changeDirection(totalIncome),
                List.copyOf(monthly)
        );
    }

    public record StockPortfolioStat(long realizedProfit, long dividendIncome, long fees) {
    }

    public String deposit(Player player, long amount) {
        if (amount <= 0 || safeAdd(player.getSecuritiesCash(), amount) == null) {
            return "입금액 오류";
        }
        if (!player.spendCash(amount)) {
            return "현금 부족";
        }
        player.addSecuritiesCash(amount);
        return stockPriceText(amount) + " 입금";
    }

    public String withdraw(Player player, long amount) {
        if (amount <= 0 || safeAdd(player.getCash(), amount) == null) {
            return "출금액 오류";
        }
        if (!player.spendSecuritiesCash(amount)) {
            return "예수금 부족";
        }
        player.addCash(amount);
        return stockPriceText(amount) + " 출금";
    }

    public String buyStock(Player player, String stockKey, long quantity) {
        return buyStockResult(player, stockKey, quantity).message();
    }

    public ActionResult buyStockResult(Player player, String stockKey, long quantity) {
        return buyStockResult(player, stockKey, quantity, 0L, false);
    }

    public ActionResult buyStockResult(Player player, String stockKey, long quantity, long expectedPrice) {
        return buyStockResult(player, stockKey, quantity, expectedPrice, false);
    }

    public ActionResult buyStockFromLimitOrder(Player player, String stockKey, long quantity) {
        return buyStockResult(player, stockKey, quantity, 0L, true);
    }

    private ActionResult buyStockResult(Player player, String stockKey, long quantity, long expectedPrice,
                                        boolean reservedOrder) {
        // 매수는 현재가 시장가 주문으로 처리한다. 지정가 주문이나 주문 대기열은 없다.
        if (quantity <= 0) {
            return ActionResult.failure("매수 수량 오류");
        }
        if (!player.isStockContentUnlocked()) {
            return ActionResult.failure("주식 미개방");
        }
        if (stockUniverseService.isPlayerCompany(stockKey)) {
            return ActionResult.failure("자기 회사 주식은 현재 거래할 수 없습니다.");
        }
        StockSpec stock = stockUniverseService.find(player, stockKey).orElse(null);
        if (stock == null) {
            return ActionResult.failure("현재 거래할 수 없는 종목입니다.");
        }
        if (!stockLiquidityService.hasState(player, stockKey)) {
            ensureMarketInitialized(player);
        }
        if (expectedPrice > 0 && currentPrice(player, stock) != expectedPrice) {
            return ActionResult.failure("시세가 갱신되었습니다 · 현재가 " + stockPriceText(currentPrice(player, stock))
                    + " · 다시 확인 후 주문하세요");
        }
        if (safeMultiply(currentPrice(player, stock), quantity) == null) {
            return ActionResult.failure("매수 수량 오류");
        }
        ListedCompany company = listedCompanyService.requireCompany(player, stockKey);
        OwnedStock ownedStock = ownedStockRepository.findByPlayerAndStockKey(player, stockKey).orElse(null);
        long ownedQuantity = ownedStock == null ? 0 : ownedStock.getQuantity();
        long existingCostBasis = ownedStock == null ? 0 : ownedStock.getTotalCostBasis();
        long remainingMarketQuantity = remainingMarketBuyQuantity(company, ownedQuantity);
        if (quantity > remainingMarketQuantity) {
            return ActionResult.failure("일반시장 매집 한도 초과 · 최대 지분 20%");
        }
        long availableLiquidity = stockLiquidityService.availableBuyQuantity(player, company);
        if (quantity > availableLiquidity) {
            return ActionResult.failure("이번 5일 치 매수 한도 부족 · 현재 체결 가능 " + availableLiquidity + "주");
        }
        StockLiquidityService.Execution execution = stockLiquidityService.preview(player, stockKey, quantity);
        long price = execution.averagePrice();
        Long grossAmount = safeMultiply(price, quantity);
        if (grossAmount == null) {
            return ActionResult.failure("매수 수량 오류");
        }
        long fee = tradeFee(grossAmount);
        Long totalCost = safeAdd(grossAmount, fee);
        if (totalCost == null) {
            return ActionResult.failure("매수 수량 오류");
        }
        if (safeAdd(ownedQuantity, quantity) == null
                || safeAdd(existingCostBasis, totalCost) == null) {
            return ActionResult.failure("매수 수량 오류");
        }
        if (!player.spendSecuritiesCash(totalCost)) {
            return ActionResult.failure("예수금 부족 · 필요 " + stockPriceText(totalCost) + " / 보유 " + stockPriceText(player.getSecuritiesCash()));
        }
        if (ownedStock == null) {
            ownedStock = ownedStockRepository.save(new OwnedStock(player, stockKey));
        }
        if (!company.transferMarketSharesToPlayer(quantity)) {
            throw new IllegalStateException("일반시장 보유량 검증 후 주식 이전에 실패했습니다.");
        }
        ownedStock.buy(quantity, totalCost);
        stockLiquidityService.complete(player, stockKey, quantity, execution);
        stockTradeHistoryRepository.save(new StockTradeHistory(
                player, stock.key(), stock.name(), "매수", quantity, price,
                grossAmount, fee, totalCost, totalCost, 0, execution.averageImpactBasisPoints(), reservedOrder
        ));
        bigInvestorInterviewService.recordBuy(player, stock.key(), quantity, totalCost);
        return ActionResult.success(stock.name() + " " + quantity + "주 매수");
    }

    Optional<ShareholderTier> shareholderTier(Player player, String stockKey) {
        return listedCompanyService.findCompany(player, stockKey)
                .flatMap(company -> ShareholderTier.of(ownedQuantity(player, stockKey), company.getIssuedShares()));
    }

    /** 방금 체결된 주문 한 건. 체결 전표를 그리는 데 필요한 값만 담는다. */
    public record TradeSlip(boolean sell, String name, long quantity, long price, long amount, long profit) {
    }

    TradeSlip latestTradeSlip(Player player) {
        return stockTradeHistoryRepository.findFirstByPlayerOrderByIdDesc(player)
                .map(trade -> new TradeSlip("매도".equals(trade.getTradeType()), trade.getStockName(), trade.getQuantity(),
                        trade.getPrice(), trade.getNetAmount(), trade.getRealizedProfit()))
                .orElse(null);
    }

    public String buyMaxStock(Player player, String stockKey) {
        return buyMaxStockResult(player, stockKey).message();
    }

    public ActionResult buyMaxStockResult(Player player, String stockKey) {
        if (!player.isStockContentUnlocked()) {
            return ActionResult.failure("주식 미개방");
        }
        if (stockUniverseService.isPlayerCompany(stockKey)) {
            return ActionResult.failure("자기 회사 주식은 현재 거래할 수 없습니다.");
        }
        StockSpec stock = stockUniverseService.find(player, stockKey).orElse(null);
        if (stock == null) {
            return ActionResult.failure("현재 거래할 수 없는 종목입니다.");
        }
        if (!stockLiquidityService.hasState(player, stockKey)) {
            ensureMarketInitialized(player);
        }
        long ownedQuantity = ownedStockRepository.findByPlayerAndStockKey(player, stockKey)
                .map(OwnedStock::getQuantity)
                .orElse(0L);
        ListedCompany company = listedCompanyService.requireCompany(player, stockKey);
        long orderLimit = Math.min(
                remainingMarketBuyQuantity(company, ownedQuantity),
                stockLiquidityService.availableBuyQuantity(player, company)
        );
        long quantity = maxAffordableQuantity(player, stockKey, orderLimit);
        if (quantity <= 0) {
            if (remainingMarketBuyQuantity(company, ownedQuantity) == 0) {
                return ActionResult.failure("일반시장 매집 한도 도달 · 최대 지분 20%");
            }
            long price = currentPrice(player, stock);
            long minimumCost = price + tradeFee(price);
            return ActionResult.failure("예수금 부족 · 필요 " + stockPriceText(minimumCost) + " / 보유 " + stockPriceText(player.getSecuritiesCash()));
        }
        return buyStockResult(player, stockKey, quantity);
    }

    public String sellStock(Player player, String stockKey, long quantity) {
        return sellStockResult(player, stockKey, quantity).message();
    }

    public ActionResult sellStockResult(Player player, String stockKey, long quantity) {
        return sellStockResult(player, stockKey, quantity, 0L, false);
    }

    public ActionResult sellStockResult(Player player, String stockKey, long quantity, long expectedPrice) {
        return sellStockResult(player, stockKey, quantity, expectedPrice, false);
    }

    public ActionResult sellStockFromLimitOrder(Player player, String stockKey, long quantity) {
        return sellStockResult(player, stockKey, quantity, 0L, true);
    }

    private ActionResult sellStockResult(Player player, String stockKey, long quantity, long expectedPrice,
                                         boolean reservedOrder) {
        // 매도도 현재가 시장가 주문이다. 공매도/마진이 없으므로 보유 수량보다 많이 팔 수 없다.
        if (quantity <= 0) {
            return ActionResult.failure("매도 수량 오류");
        }
        if (!player.isStockContentUnlocked()) {
            return ActionResult.failure("주식 미개방");
        }
        if (stockUniverseService.isPlayerCompany(stockKey)) {
            return ActionResult.failure("자기 회사 주식은 현재 거래할 수 없습니다.");
        }
        StockSpec stock = stockUniverseService.find(player, stockKey).orElse(null);
        if (stock == null) {
            return ActionResult.failure("현재 거래할 수 없는 종목입니다.");
        }
        if (!stockLiquidityService.hasState(player, stockKey)) {
            ensureMarketInitialized(player);
        }
        if (expectedPrice > 0 && currentPrice(player, stock) != expectedPrice) {
            return ActionResult.failure("시세가 갱신되었습니다 · 현재가 " + stockPriceText(currentPrice(player, stock))
                    + " · 다시 확인 후 주문하세요");
        }
        OwnedStock ownedStock = ownedStockRepository.findByPlayerAndStockKey(player, stockKey).orElse(null);
        if (ownedStock == null || ownedStock.getQuantity() < quantity) {
            long ownedQuantity = ownedStock == null ? 0 : ownedStock.getQuantity();
            return ActionResult.failure("보유 수량 부족 · 보유 " + ownedQuantity + "주 / 매도 요청 " + quantity + "주");
        }
        long availableLiquidity = stockLiquidityService.availableSellQuantity(player, stockKey);
        if (quantity > availableLiquidity) {
            return ActionResult.failure("이번 5일 치 매도 한도 부족 · 현재 체결 가능 " + availableLiquidity + "주");
        }
        StockLiquidityService.Execution execution = stockLiquidityService.preview(player, stockKey, -quantity);
        long price = execution.averagePrice();
        Long grossAmount = safeMultiply(price, quantity);
        if (grossAmount == null) {
            return ActionResult.failure("매도 수량 오류");
        }
        long fee = tradeFee(grossAmount);
        long payout = Math.max(0, grossAmount - fee);
        if (safeAdd(player.getSecuritiesCash(), payout) == null) {
            return ActionResult.failure("매도 수량 오류");
        }
        long soldCostBasis = ownedStock.sell(quantity);
        long realizedProfit = Math.subtractExact(payout, soldCostBasis);
        listedCompanyService.requireCompany(player, stockKey).receivePlayerShares(quantity);
        player.addSecuritiesCash(payout);
        stockLiquidityService.complete(player, stockKey, -quantity, execution);
        stockTradeHistoryRepository.save(new StockTradeHistory(
                player, stock.key(), stock.name(), "매도", quantity, price,
                grossAmount, fee, payout, soldCostBasis, realizedProfit, execution.averageImpactBasisPoints(), reservedOrder
        ));
        bigInvestorInterviewService.recordSale(player, stock.key(), quantity, payout, price);
        PhoneRecords.trade(player, realizedProfit, stock.name(), quantity, player.getElapsedDays());
        String message = stock.name() + " " + quantity + "주 매도";
        if (!reservedOrder) {
            String reservationNotice = reconcileSellReservationsAfterSale(player, stockKey, ownedStock.getQuantity());
            if (!reservationNotice.isBlank()) {
                message += " · " + reservationNotice;
            }
        }
        return ActionResult.success(message);
    }

    /**
     * 수동 매도 뒤 남은 매도 예약(익절·손절)이 실제 보유량을 넘지 않도록 정리한다.
     * 전량 매도면 전부 취소하고, 일부 매도면 오래된 예약부터 남은 수량을 배분해 초과분을 취소/축소한다.
     * 매수 예약은 별개이므로 건드리지 않는다.
     */
    private String reconcileSellReservationsAfterSale(Player player, String stockKey, long ownedAfterSale) {
        List<StockLimitOrder> sellOrders = stockLimitOrderRepository
                .findByPlayerAndStockKeyOrderByIdDesc(player, stockKey).stream()
                .filter(order -> StockLimitOrder.TYPE_TAKE_PROFIT.equals(order.getOrderType())
                        || StockLimitOrder.TYPE_STOP_LOSS.equals(order.getOrderType()))
                .sorted(Comparator.comparing(StockLimitOrder::getId))
                .toList();
        if (sellOrders.isEmpty()) {
            return "";
        }
        long capacity = Math.max(0L, ownedAfterSale);
        int canceled = 0;
        int trimmedOrders = 0;
        long trimmedQuantity = 0L;
        for (StockLimitOrder order : sellOrders) {
            long quantity = order.getQuantity();
            if (capacity <= 0L) {
                stockLimitOrderRepository.delete(order);
                canceled++;
                continue;
            }
            if (quantity > capacity) {
                trimmedQuantity += quantity - capacity;
                order.keepRemainingQuantity(capacity);
                trimmedOrders++;
                capacity = 0L;
            } else {
                capacity -= quantity;
            }
        }
        if (canceled == 0 && trimmedOrders == 0) {
            return "";
        }
        if (ownedAfterSale <= 0L) {
            return "매도 예약 " + canceled + "건 취소(전량 매도)";
        }
        List<String> parts = new ArrayList<>();
        if (canceled > 0) parts.add("취소 " + canceled + "건");
        if (trimmedOrders > 0) parts.add("수량 축소 " + trimmedOrders + "건(" + trimmedQuantity + "주 취소)");
        return "매도 예약 정리(" + String.join(" · ", parts) + ")";
    }

    public String sellAllStock(Player player, String stockKey) {
        return sellAllStockResult(player, stockKey).message();
    }

    public ActionResult sellAllStockResult(Player player, String stockKey) {
        if (!player.isStockContentUnlocked()) {
            return ActionResult.failure("주식 미개방");
        }
        if (stockUniverseService.isPlayerCompany(stockKey)) {
            return ActionResult.failure("자기 회사 주식은 현재 거래할 수 없습니다.");
        }
        if (stockUniverseService.find(player, stockKey).isEmpty()) {
            return ActionResult.failure("현재 거래할 수 없는 종목입니다.");
        }
        OwnedStock ownedStock = ownedStockRepository.findByPlayerAndStockKey(player, stockKey).orElse(null);
        if (ownedStock == null || ownedStock.getQuantity() <= 0) {
            return ActionResult.failure("보유 수량 부족 · 보유 0주 / 매도 요청 1주");
        }
        return sellStockResult(player, stockKey, ownedStock.getQuantity());
    }

    @Transactional(readOnly = true)
    public boolean isUnlocked(Player player) {
        return player.isStockContentUnlocked();
    }

    @Transactional(readOnly = true)
    public String statusText(Player player) {
        if (player.isStockContentUnlocked()) {
            return "개방";
        }
        if (player.hasStockUnlockSchedule()) {
            return "개방 준비중";
        }
        return "순자산 30억원 · 평판 8,250 필요";
    }

    /** 외국계 자금은 시가총액, 배당 세제는 배당성향이 높은 쪽을 더 크게 움직인다. 시장 전체의 평균은 그대로다. */
    private Map<String, Double> marketNewsShares(Player player, NewsDifferencePolicy.PriceBasis basis,
                                                 Map<String, ListedCompany> companies) {
        Map<String, Double> values = new HashMap<>();
        if (basis == NewsDifferencePolicy.PriceBasis.PAYOUT) {
            companies.values().stream().filter(ListedCompany::isFinancialInitialized)
                    .forEach(company -> values.put(company.getStockKey(), (double) company.appliedDividendPayoutBasisPoints()));
        } else {
            stockPriceHistoryRepository.findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(player, List.of(lastMarketUpdateDay(player)))
                    .stream().filter(price -> companies.containsKey(price.getStockKey()))
                    .forEach(price -> values.put(price.getStockKey(),
                            (double) price.getClosePrice() * companies.get(price.getStockKey()).getIssuedShares()));
        }
        CompanyStandings standings = new CompanyStandings(Map.of(CompanyMetric.SIZE, values));
        Map<String, Double> shares = new HashMap<>();
        values.keySet().forEach(key -> shares.put(key,
                1 + NewsDifferencePolicy.UNEVEN_PRICE_SHARE * standings.side(CompanyMetric.SIZE, key)));
        return shares;
    }

    private void appendNextHistory(Player player, StockSpec stock, ListedCompany company,
                                    StockMarketRegimeService.MarketPulse pulse, double industryMovePercent, NewsMove news,
                                    Double interviewHeatDelta, StockPriceHistory preloadedLatest,
                                    Long preloadedFairValue) {
        StockPriceHistory latest = preloadedLatest != null ? preloadedLatest : stockPriceHistoryRepository
                .findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, stock.key())
                .orElseGet(() -> stockPriceHistoryRepository.save(new StockPriceHistory(
                        player,
                        stock.key(),
                        stock.basePrice(),
                        stock.basePrice(),
                        stock.basePrice(),
                        stock.basePrice(),
                        initialVolume(stock)
                )));
        // 신규상장 첫 봉을 같은 시장 갱신일에 만든 경우 두 번째 봉을 중복 생성하지 않는다.
        if (latest.getElapsedDays() >= player.getElapsedDays()) {
            return;
        }
        int momentum = company == null ? 0 : company.getMomentum();
        StockFinancialDataService.PriceSignal signal =
                stockFinancialDataService.consumePriceSignal(player, stock, company, preloadedFairValue);
        // 소식의 오래갈 몫만큼 적정가도 옮긴다. 주가만 움직이면 악재가 난 날 사는 것이 늘 이긴다.
        double valueShiftPercent = company == null ? 0 : company.absorbNewsValue(news.totalPercent());
        StockPriceModel.Result result = stockPriceModel.calculate(new StockPriceModel.Input(
                latest.getClosePrice(),
                Math.round(signal.fairValue() * Math.exp(valueShiftPercent / 100.0)),
                pulse.effectPercent() * stock.beta() + news.marketPercent(),
                industryMovePercent * stock.industryBeta() + news.industryPercent(),
                news.companyPercent(),
                CompanyMomentumPolicy.driftPercent(momentum, stock.riskType()),
                signal.earningsImpactBasisPoints(),
                CompanyMomentumPolicy.volatilityPercent(momentum, stock.riskType(), stock.idiosyncraticVolatilityPercent()),
                stock.riskType()
        ), stockUniverseService.isPlayerCompany(stock.key())
                ? StockPriceModel.playerCompanyParameters(pulse.regime())
                : StockPriceModel.productionParameters(pulse.regime()), random);
        double deltaHeat = interviewHeatDelta == null ? 0.0 : interviewHeatDelta;
        BigInvestorInterviewModel.PriceAdjustment adjusted =
                bigInvestorInterviewModel.applyHeatToPrice(result, deltaHeat);
        StockPriceHistory history = new StockPriceHistory(
                player, stock.key(), result.open(), adjusted.high(), adjusted.low(), adjusted.close(),
                randomVolume(stock, adjusted.totalChangePercent()),
                result.marketImpactBasisPoints(),
                result.industryImpactBasisPoints(),
                result.companyImpactBasisPoints(),
                result.earningsImpactBasisPoints(),
                result.valuationImpactBasisPoints(),
                result.trendImpactBasisPoints(),
                result.idiosyncraticImpactBasisPoints(),
                result.noiseImpactBasisPoints(),
                adjusted.totalPathImpactBasisPoints()
        );
        if (adjusted.interviewImpactBasisPoints() != 0) {
            history.setInterviewImpactBasisPoints(adjusted.interviewImpactBasisPoints());
        }
        stockPriceHistoryRepository.save(history);
        if (interviewHeatDelta != null) {
            bigInvestorInterviewService.recordObservedPrice(player, stock.key(), adjusted.close());
        }
    }

    /** 이번 봉에 반영할 뉴스 효과(%). 시장과 업종은 종목 민감도를 곱한 값이다. */
    private record NewsMove(double marketPercent, double industryPercent, double companyPercent) {
        private double totalPercent() {
            return marketPercent + industryPercent + companyPercent;
        }
    }

    public String chartRevision(Player player, String stockKey) {
        var candle = stockPriceHistoryRepository
                .findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, stockKey).orElse(null);
        if (candle == null) return null;
        var holding = ownedStockRepository.findByPlayerAndStockKey(player, stockKey).orElse(null);
        long average = holding == null ? 0L : holding.getAveragePrice();
        String risk = stockUniverseService.find(player, stockKey)
                .map(stock -> stock.betaText() + ":" + stock.currentVolatilityLabel() + ":" + stock.volatilityReason())
                .orElse("");
        return GameCalendar.monthIndex(player.getElapsedDays()) + ":" + candle.getElapsedDays() + ":" + candle.getOpenPrice() + ":" + candle.getHighPrice()
                + ":" + candle.getLowPrice() + ":" + candle.getClosePrice() + ":" + average + ":" + risk
                + stockChartDataService.dividendRevision(player, stockKey);
    }

    /** 동적 신규상장 캔들이 전체 시장의 공통 5일 갱신 기준일을 바꾸지 않도록 고정 종목을 기준으로 삼는다. */
    public int lastMarketUpdateDay(Player player) {
        String referenceStockKey = stockCatalog.all().getFirst().key();
        return stockPriceHistoryRepository
                .findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, referenceStockKey)
                .map(StockPriceHistory::getElapsedDays)
                .orElse(player.getElapsedDays());
    }

    /** 상장기업 실적은 분기가 바뀐 뒤 첫 시장 갱신일에 나온다. */
    private int daysUntilEarnings(Player player, int quarterStartDay) {
        int lastUpdateDay = lastMarketUpdateDay(player);
        int updates = Math.ceilDiv(Math.max(1, quarterStartDay - lastUpdateDay), UPDATE_INTERVAL_DAYS);
        return Math.max(0, lastUpdateDay + updates * UPDATE_INTERVAL_DAYS - player.getElapsedDays());
    }

    private StockQuoteView quote(Player player, StockSpec stock, OwnedStock ownedStock, ListedCompany company) {
        // 화면에 필요한 주식 정보는 엔티티 그대로 넘기지 않고 View record로 조립한다.
        // 이렇게 하면 템플릿은 계산 없이 표시만 담당하고, 계산 규칙은 서비스에 남는다.
        List<StockChartPoint> chartPoints = stockChartDataService.points(player, stock, company);
        List<StockPriceHistory> history = chartPoints.stream().map(StockChartPoint::price).toList();
        List<StockPriceHistory> latestRows = history.isEmpty()
                ? List.of()
                : history.subList(Math.max(0, history.size() - 2), history.size()).reversed();
        StockPriceHistory current = latestRows.isEmpty()
                ? new StockPriceHistory(player, stock.key(), stock.basePrice(), stock.basePrice(), stock.basePrice(), stock.basePrice(), initialVolume(stock))
                : latestRows.get(0);
        long previousPrice = latestRows.size() > 1 ? latestRows.get(1).getClosePrice() : current.getClosePrice();
        long currentPrice = current.getClosePrice();
        StockListQuoteView listQuote = listQuote(player, stock, ownedStock, company, latestRows);
        StockFinancialSnapshot financial = stockFinancialDataService.snapshot(player, stock, company);
        boolean hasQuarterlyReport = financial.hasReport();
        long displayedRevenue = financial.revenue();
        long displayedNetIncome = financial.netIncome();
        String financialPeriodText = financial.periodText();
        String operatingProfitText = hasQuarterlyReport
                ? financialMoneyText(financial.operatingProfit())
                : "공시 전";
        String earningsSurpriseText = hasQuarterlyReport
                ? signedPercent(financial.performanceBasisPoints() / 100.0)
                : "기준 전망";
        String earningsSurpriseDirection = hasQuarterlyReport
                ? changeDirection(financial.performanceBasisPoints())
                : "flat";
        String dividendPerShareText = !hasQuarterlyReport
                ? "지급 전"
                : financial.dividendPerShare() < 0
                        ? "주당 금액 기록 없음"
                        : financial.dividendPerShare() == 0
                        ? "무배당"
                        : stockPriceText(financial.dividendPerShare());
        int earningsDday = stockUniverseService.isPlayerCompany(stock.key())
                ? Math.max(0, financial.nextEarningsElapsedDay() - player.getElapsedDays())
                : daysUntilEarnings(player, financial.nextEarningsElapsedDay());
        String fairValueRangeText = financial.fairValueBase() <= 0
                ? "산정 전"
                : stockPriceText(financial.fairValueLower()) + " - " + stockPriceText(financial.fairValueUpper());
        String valuationStatusText;
        if (financial.fairValueBase() <= 0) {
            valuationStatusText = "산정 전";
        } else if (currentPrice < financial.fairValueLower()) {
            valuationStatusText = "저평가";
        } else if (currentPrice > financial.fairValueUpper()) {
            valuationStatusText = "고평가";
        } else {
            valuationStatusText = "적정";
        }
        String valuationDirection = "저평가".equals(valuationStatusText) ? "up"
                : "고평가".equals(valuationStatusText) ? "down" : "flat";
        List<StockPriceHistory> defaultHistory = history.subList(
                Math.max(0, history.size() - DEFAULT_CHART_CANDLE_COUNT),
                history.size()
        );
        ChartScale scale = chartScale(defaultHistory, currentPrice);
        StockCompanyDetailView companyDetail = companyDetail(player, stock, company, currentPrice, financial, chartPoints);
        boolean playerCompanyStock = stockUniverseService.isPlayerCompany(stock.key());
        long liquidityBuyQuantity = company == null || playerCompanyStock
                ? 0
                : stockLiquidityService.availableBuyQuantity(player, company);
        long availableBuyQuantity = company == null || playerCompanyStock ? 0 : Math.min(
                listQuote.remainingMarketBuyQuantity(),
                liquidityBuyQuantity
        );
        long liquiditySellQuantity = playerCompanyStock
                ? 0
                : stockLiquidityService.availableSellQuantity(player, stock.key());
        long availableSellQuantity = playerCompanyStock ? 0 : Math.min(
                listQuote.quantity(),
                liquiditySellQuantity
        );
        long maxAffordableBuyQuantity = playerCompanyStock
                ? 0
                : maxAffordableQuantity(player, stock.key(), availableBuyQuantity);
        long cashAffordableBuyQuantity = playerCompanyStock
                ? 0
                : maxCashAffordableQuantity(player.getSecuritiesCash(), currentPrice);
        int daysUntilNextUpdate = Math.max(0, UPDATE_INTERVAL_DAYS - Math.max(0, player.getElapsedDays() - lastMarketUpdateDay(player)));
        StockOrderLimitGuide orderLimitGuide = playerCompanyStock
                ? StockOrderLimitGuide.EMPTY
                : StockOrderLimitGuide.of(
                        currentPrice,
                        listQuote.quantity(),
                        listQuote.remainingMarketBuyQuantity(),
                        liquidityBuyQuantity,
                        availableBuyQuantity,
                        maxAffordableBuyQuantity,
                        liquiditySellQuantity,
                        availableSellQuantity,
                        daysUntilNextUpdate,
                        stockLiquidityService.baseCapacity(player, stock.key()),
                        stockLiquidityService.sellCapacity(player, stock.key())
                );
        long oneSharePrice = availableBuyQuantity > 0
                ? stockLiquidityService.preview(player, stock.key(), 1).averagePrice()
                : 0;
        long displayedPlayerShares = playerCompanyStock && company != null
                ? company.getFounderShares()
                : listQuote.quantity();
        String displayedOwnership = playerCompanyStock && company != null
                ? ownershipPercentText(company.getFounderShares(), company.getIssuedShares())
                : listQuote.ownershipPercentText();
        long dividendEstimatePerShare = playerCompanyStock
                ? expectedDividendPerShare(financial.netIncome(), financial.dividendPayoutBasisPoints(),
                        financial.cash(), stock.issuedShares())
                : projectedNpcDividendPerShare(company);
        long dividendEstimateForHolding = Math.multiplyExact(dividendEstimatePerShare, displayedPlayerShares);
        var listing = playerCompanyStock
                ? companyListingRepository.findByCompany_Player(player).orElse(null)
                : null;
        int listedDay = playerCompanyStock
                ? Optional.ofNullable(listing).map(value -> value.getListedElapsedDay())
                        .orElseGet(() -> history.isEmpty() ? 0 : history.getFirst().getElapsedDays())
                : stockUniverseService.npcListingDay(player, stock.key());
        String listingDateText = listedDay <= 0 ? "-" : GameCalendar.dateText(listedDay);
        String offerPriceText = listing == null ? "-" : stockPriceText(listing.getOfferPrice());
        String founderSharesText = company == null ? "-" : stockQuantityText(company.getFounderShares()) + "주";
        String founderMarketValueText = company == null
                ? "-"
                : financialMoneyText(Math.multiplyExact(currentPrice, company.getFounderShares()));
        return new StockQuoteView(
                stock,
                currentPrice,
                previousPrice,
                listQuote.changeAmount(),
                listQuote.changePercent(),
                listQuote.currentPriceText(),
                stockPriceText(previousPrice),
                listQuote.changePercentText(),
                listQuote.changeAmountText(),
                listQuote.changeDirection(),
                listQuote.quantity(),
                listQuote.averagePrice(),
                listQuote.averagePriceText(),
                listQuote.totalCostBasis(),
                listQuote.valuationProfit(),
                listQuote.valuationProfitText(),
                listQuote.valuationText(),
                listQuote.marketCapText(),
                fairValueRangeText,
                financial.fairValueLower(),
                financial.fairValueUpper(),
                valuationStatusText,
                valuationDirection,
                displayedOwnership,
                stockPriceText(dividendEstimateForHolding),
                dividendEstimatePerShare <= 0 ? "무배당 예상" : stockPriceText(dividendEstimatePerShare),
                financial.hasReport()
                        ? String.format(Locale.ROOT, "%.1f%%", financial.dividendPayoutBasisPoints() / 100.0)
                        : "산정 전",
                listQuote.remainingMarketBuyQuantity(),
                availableBuyQuantity,
                availableSellQuantity,
                maxAffordableBuyQuantity,
                cashAffordableBuyQuantity,
                oneSharePrice,
                stockQuantityText(availableBuyQuantity) + "주",
                hasQuarterlyReport,
                financialPeriodText,
                financialMoneyText(displayedRevenue),
                operatingProfitText,
                financialMoneyText(displayedNetIncome),
                earningsSurpriseText,
                dividendPerShareText,
                changeDirection(displayedNetIncome),
                earningsSurpriseDirection,
                "실적 발표 D-" + earningsDday,
                candleViews(chartPoints, scale, stockUniverseService.isPlayerCompany(stock.key())),
                stockPriceText(scale.minPrice()),
                stockPriceText(scale.maxPrice()),
                String.format(Locale.ROOT, "%.1f", priceY(currentPrice, scale)),
                stockPriceText(currentPrice),
                companyDetail,
                listingDateText,
                offerPriceText,
                founderSharesText,
                founderMarketValueText,
                orderLimitGuide
        );
    }

    private StockCompanyDetailView companyDetail(
            Player player,
            StockSpec stock,
            ListedCompany company,
            long currentPrice,
            StockFinancialSnapshot financial,
            List<StockChartPoint> chartPoints
    ) {
        boolean playerCompany = stockUniverseService.isPlayerCompany(stock.key());
        StockCompanyOverview overview = companyOverview(stock, playerCompany);
        String foundedText;
        if (playerCompany) {
            int establishedDay = stockUniverseService.playerCompanyEstablishedDay(player);
            int age = Math.max(0, player.getElapsedDays() - establishedDay) / GameCalendar.DAYS_PER_YEAR + 1;
            foundedText = age + "년차 · " + GameCalendar.dateText(establishedDay);
        } else {
            foundedText = (overview.startingAgeYears() + player.getYear() - 1) + "년차";
        }
        List<StockQuarterSummaryView> recentQuarters = financial.recentQuarters().stream()
                .map(quarter -> new StockQuarterSummaryView(
                        quarter.periodText(),
                        financialMoneyText(quarter.revenue()),
                        financialMoneyText(quarter.operatingProfit()),
                        financialMoneyText(quarter.netIncome()),
                        signedPercent(quarter.performanceBasisPoints() / 100.0),
                        changeDirection(quarter.performanceBasisPoints()),
                        quarter.industryCostArticleId(),
                        industryCostText("매출원가", quarter.industryCostAdjustment()),
                        quarter.industryOperatingCostArticleId(),
                        industryCostText("영업비용", quarter.industryOperatingCostAdjustment()),
                        StockQuarterFlow.of(quarter, quarter == financial.recentQuarters().getFirst(), chartPoints, stock.name(), this::stockPriceText)
                ))
                .toList();

        // 오늘 발표해 아직 봉이 없으면 지금까지의 소식은 발표한 분기의 줄에 나온다.
        boolean waitingForReaction = !recentQuarters.isEmpty() && recentQuarters.getFirst().flow() != null
                && recentQuarters.getFirst().flow().reactionDay() == 0;

        long cash = financial.cash();
        long debt = financial.debt();
        long netAssets = financial.netAssets();
        double debtRatio = netAssets <= 0 ? 0.0 : debt * 100.0 / netAssets;
        String financialHealth = financialHealth(netAssets, debtRatio);
        String financialHealthDirection = "안정".equals(financialHealth) ? "up"
                : "보통".equals(financialHealth) ? "flat" : "down";
        long earningsPerShare = financial.earningsPerShare();
        long bookValuePerShare = financial.bookValuePerShare();
        var prior = financial.priorBalance();
        Long forecastNetIncome = financial.forecastNetIncome();

        return new StockCompanyDetailView(
                company != null && company.getChiefExecutiveOverride() != null
                        ? company.getChiefExecutiveOverride() : overview.chiefExecutive(),
                foundedText,
                overview.headquarters(),
                stock.description(),
                overview.mainRevenueSource(),
                overview.keyRisk(),
                overview.cyclicality(),
                financialMoneyText(cash),
                financialMoneyText(debt),
                financialMoneyText(netAssets),
                netAssets <= 0 ? "산정 불가" : String.format(Locale.ROOT, "%.1f%%", debtRatio),
                financialHealth,
                financialHealthDirection,
                perShareText(earningsPerShare),
                perShareText(bookValuePerShare),
                ratioText(currentPrice, earningsPerShare),
                ratioText(currentPrice, bookValuePerShare),
                recentQuarters,
                financial.valuationBasisText(),
                prior == null ? "" : prior.periodText().replace(" 확정", ""),
                prior == null ? "" : financialChangeText(cash - prior.cash()),
                prior == null || prior.debt() == null ? "" : financialChangeText(debt - prior.debt()),
                prior == null || prior.netAssets() == null ? "" : financialChangeText(netAssets - prior.netAssets()),
                forecastNetIncome == null ? "" : financialMoneyText(forecastNetIncome),
                forecastNetIncome == null || !financial.hasReport() ? "" : financialChangeText(forecastNetIncome - financial.netIncome()),
                playerCompany || company == null ? null : stockFinancialDataService.npcDividendHistory(
                        company, stockUniverseService.npcListingDay(player, stock.key()), this::stockPriceText),
                playerCompany || company == null ? null : companyDecisionService.view(player, company),
                playerCompany || company == null ? List.of() : confirmedBurdens(company, currentPrice, financial),
                playerCompany ? null : companyRivalryService.rival(player, stock.key()).orElse(null),
                waitingForReaction ? null : StockQuarterFlow.sinceLastReport(chartPoints, stock.name())
        );
    }

    /** 팔지 고민할 때 볼 확인된 사실. 예상이나 권유는 넣지 않는다. */
    private List<String> confirmedBurdens(ListedCompany company, long currentPrice, StockFinancialSnapshot financial) {
        List<String> burdens = new ArrayList<>();
        var quarters = financial.recentQuarters();
        if (quarters.size() >= 4) {
            long recent = quarters.get(0).revenue() + quarters.get(1).revenue();
            long before = quarters.get(2).revenue() + quarters.get(3).revenue();
            if (before > 0 && recent < before - before / 100) {
                burdens.add(String.format(Locale.ROOT, "최근 두 분기 매출이 그 앞 두 분기보다 %.1f%% 줄었다", (before - recent) * 100.0 / before));
            }
        }
        if (company.isRebuilding()) {
            burdens.add("재건 중이라 배당을 멈췄다");
        } else if (quarters.size() >= 2 && quarters.get(1).dividendPerShare() > 0
                && quarters.get(0).dividendPerShare() < quarters.get(1).dividendPerShare() * 4 / 5) {
            burdens.add("최근 분기 주당배당이 " + stockPriceText(quarters.get(1).dividendPerShare()) + "에서 "
                    + stockPriceText(quarters.get(0).dividendPerShare()) + "으로 줄었다");
        }
        long upper = financial.fairValueUpper();
        if (upper > 0 && currentPrice > upper * 6 / 5) {
            burdens.add(String.format(Locale.ROOT, "현재가가 적정가 범위의 위쪽 끝보다 %.0f%% 높다", (currentPrice - upper) * 100.0 / upper));
        }
        return burdens;
    }

    private StockCompanyOverview companyOverview(StockSpec stock, boolean playerCompany) {
        if (!playerCompany) {
            return stockCompanyOverviewCatalog.require(stock.key());
        }
        return new StockCompanyOverview(
                stock.key(),
                "플레이어",
                1,
                "서울",
                "AI 플랫폼 구독·기업계약",
                "기술 경쟁·연산비·서비스 장애",
                "매우 높음"
        );
    }

    private String financialHealth(long netAssets, double debtRatio) {
        if (netAssets <= 0 || debtRatio > 100.0) {
            return "주의";
        }
        if (debtRatio <= 50.0) {
            return "안정";
        }
        return "보통";
    }

    private String perShareText(long amount) {
        if (amount < 0) {
            return "-" + stockPriceText(Math.abs(amount));
        }
        return stockPriceText(amount);
    }

    private String ratioText(long currentPrice, long perShareValue) {
        if (perShareValue <= 0) {
            return "산정 불가";
        }
        return String.format(Locale.ROOT, "%.1f배", currentPrice / (double) perShareValue);
    }

    private StockListQuoteView listQuote(
            Player player,
            StockSpec stock,
            OwnedStock ownedStock,
            ListedCompany company,
            List<StockPriceHistory> latestRows
    ) {
        StockPriceHistory current = latestRows.isEmpty()
                ? new StockPriceHistory(player, stock.key(), stock.basePrice(), stock.basePrice(), stock.basePrice(), stock.basePrice(), initialVolume(stock))
                : latestRows.get(0);
        long previousPrice = latestRows.size() > 1 ? latestRows.get(1).getClosePrice() : current.getClosePrice();
        long currentPrice = current.getClosePrice();
        long changeAmount = currentPrice - previousPrice;
        double changePercent = previousPrice == 0 ? 0.0 : changeAmount * 100.0 / previousPrice;
        long quantity = ownedStock == null ? 0 : ownedStock.getQuantity();
        long averagePrice = ownedStock == null ? 0 : ownedStock.getAveragePrice();
        long totalCostBasis = ownedStock == null ? 0 : ownedStock.getTotalCostBasis();
        long valuationProfit = quantity == 0 ? 0 : currentPrice * quantity - totalCostBasis;
        long issuedShares = company == null ? stock.issuedShares() : company.getIssuedShares();
        long marketParticipantShares = company == null ? issuedShares : company.getMarketParticipantShares();
        Double projectedDividendYield = null;
        if (company != null && !stockUniverseService.isPlayerCompany(stock.key())
                && issuedShares > 0 && currentPrice > 0) {
            long projectedPerShare = projectedNpcDividendPerShare(company);
            projectedDividendYield = projectedPerShare * 100.0 / currentPrice;
        }
        return new StockListQuoteView(
                stock,
                projectedDividendYield,
                currentPrice,
                previousPrice,
                changeAmount,
                changePercent,
                stockPriceText(currentPrice),
                signedPercent(changePercent),
                signedPrice(changeAmount),
                changeDirection(changeAmount),
                quantity,
                averagePrice,
                stockPriceText(averagePrice),
                totalCostBasis,
                valuationProfit,
                profitText(valuationProfit, totalCostBasis),
                summaryMoneyText(currentPrice * quantity),
                marketCapText(currentPrice * issuedShares),
                ownershipPercentText(quantity, issuedShares),
                remainingMarketBuyQuantity(issuedShares, marketParticipantShares, quantity)
        );
    }

    @Transactional(readOnly = true)
    public long currentPriceForKey(Player player, String stockKey) {
        return stockUniverseService.find(player, stockKey)
                .map(stock -> currentPrice(player, stock))
                .orElse(0L);
    }

    @Transactional(readOnly = true)
    public long ownedQuantity(Player player, String stockKey) {
        return ownedStockRepository.findByPlayerAndStockKey(player, stockKey)
                .map(OwnedStock::getQuantity)
                .orElse(0L);
    }

    private long currentPrice(Player player, StockSpec stock) {
        return stockPriceHistoryRepository.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, stock.key())
                .map(StockPriceHistory::getClosePrice)
                .orElse(stock.basePrice());
    }

    private long tradeFee(long grossAmount) {
        return (long) Math.ceil(grossAmount * TRADE_FEE_RATE);
    }

    /** 예약 매수 등록 시점에 예상 비용을 계산할 때 쓴다. */
    public long projectedBuyCost(long price, long quantity) {
        try {
            long gross = Math.multiplyExact(price, quantity);
            return Math.addExact(gross, tradeFee(gross));
        } catch (ArithmeticException exception) {
            return Long.MAX_VALUE;
        }
    }

    /** 현재가와 수수료만 기준으로 예수금으로 살 수 있는 최대 수량. 가격 영향은 별도 실제 주문 가능 수량에 반영된다. */
    private long maxCashAffordableQuantity(long securitiesCash, long currentPrice) {
        if (securitiesCash <= 0L || currentPrice <= 0L) {
            return 0L;
        }
        long low = 0L;
        long high = Math.max(0L, securitiesCash / currentPrice);
        while (low < high) {
            long mid = low + (high - low + 1L) / 2L;
            if (projectedBuyCost(currentPrice, mid) <= securitiesCash) {
                low = mid;
            } else {
                high = mid - 1L;
            }
        }
        return low;
    }

    private long projectedNpcDividendPerShare(ListedCompany company) {
        return company == null ? 0L : NpcDividendPolicy.projectedPerShare(company);
    }

    private long expectedDividendPerShare(long netIncome, int payoutBasisPoints, long cash, long issuedShares) {
        if (netIncome <= 0 || payoutBasisPoints <= 0 || issuedShares <= 0) {
            return 0;
        }
        long desiredDividend = BigInteger.valueOf(netIncome)
                .multiply(BigInteger.valueOf(payoutBasisPoints))
                .divide(BigInteger.valueOf(10_000))
                .longValueExact();
        return Math.min(desiredDividend / issuedShares, cash / issuedShares);
    }

    private String stockQuantityText(long quantity) {
        long eok = quantity / 100_000_000L;
        long man = quantity % 100_000_000L / 10_000L;
        long remainder = quantity % 10_000L;
        StringBuilder builder = new StringBuilder();
        if (eok > 0) builder.append(eok).append("억");
        if (man > 0) builder.append(man).append("만");
        if (remainder > 0 || builder.isEmpty()) builder.append(remainder);
        return builder.toString();
    }

    private Long safeMultiply(long left, long right) {
        // 사용자가 요청 파라미터를 직접 조작하면 일반 곱셈은 long 범위를 넘어 음수로 순환할 수 있다.
        // exact 연산은 범위를 넘을 때 예외를 발생시키며, 서비스는 null을 수량 오류 메시지로 변환한다.
        try {
            return Math.multiplyExact(left, right);
        } catch (ArithmeticException exception) {
            return null;
        }
    }

    private Long safeAdd(long left, long right) {
        // 거래 원금과 수수료 또는 기존 잔액과 지급액을 합칠 때도 같은 방식으로 범위를 검사한다.
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException exception) {
            return null;
        }
    }

    public record StockOrderPreview(
            boolean valid,
            long averagePrice,
            long finalPrice,
            long grossAmount,
            long fee,
            long netAmount,
            int impactBasisPoints,
            long ownedQuantity,
            long ownedTotalCostBasis,
            long postTradeQuantity,
            long postTradeAveragePrice,
            long postTradeTotalCostBasis,
            long postTradeValuationPrice,
            long postTradeValuationProfit,
            long soldCostBasis,
            long realizedProfit
    ) {
        static StockOrderPreview invalid() {
            return new StockOrderPreview(false, 0L, 0L, 0L, 0L, 0L, 0,
                    0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L);
        }
    }

    public record BuyLimitCapacity(
            long remainingMarketQuantity,
            long availableLiquidity,
            long affordableQuantity,
            boolean canAffordOneShare
    ) {
    }

    public StockOrderPreview orderPreview(Player player, String side, String stockKey, long quantity) {
        if (quantity <= 0 || !player.isStockContentUnlocked() || stockKey == null
                || stockUniverseService.isPlayerCompany(stockKey)
                || stockUniverseService.find(player, stockKey).isEmpty()) {
            return StockOrderPreview.invalid();
        }
        boolean isBuy = "buy".equalsIgnoreCase(side);
        boolean isSell = "sell".equalsIgnoreCase(side);
        if (!isBuy && !isSell) {
            return StockOrderPreview.invalid();
        }
        OwnedStock ownedStock = ownedStockRepository.findByPlayerAndStockKey(player, stockKey).orElse(null);
        long ownedQuantity = ownedStock == null ? 0L : ownedStock.getQuantity();
        long ownedCostBasis = ownedStock == null ? 0L : ownedStock.getTotalCostBasis();
        if (isBuy) {
            ListedCompany company = listedCompanyService.requireCompany(player, stockKey);
            long marketLimit = Math.min(remainingMarketBuyQuantity(company, ownedQuantity),
                    stockLiquidityService.availableBuyQuantity(player, company));
            if (quantity > marketLimit) {
                return StockOrderPreview.invalid();
            }
            StockLiquidityService.Execution execution = stockLiquidityService.preview(player, stockKey, quantity);
            Long gross = safeMultiply(execution.averagePrice(), quantity);
            if (gross == null) {
                return StockOrderPreview.invalid();
            }
            long fee = tradeFee(gross);
            Long total = safeAdd(gross, fee);
            if (total == null) {
                return StockOrderPreview.invalid();
            }
            Long postQuantity = safeAdd(ownedQuantity, quantity);
            Long postCostBasis = safeAdd(ownedCostBasis, total);
            Long postValuation = postQuantity == null ? null : safeMultiply(execution.finalPrice(), postQuantity);
            if (postQuantity == null || postCostBasis == null || postValuation == null) {
                return StockOrderPreview.invalid();
            }
            long postAverage = postQuantity > 0 ? postCostBasis / postQuantity : 0L;
            long postProfit = Math.subtractExact(postValuation, postCostBasis);
            return new StockOrderPreview(true, execution.averagePrice(), execution.finalPrice(),
                    gross, fee, total, execution.averageImpactBasisPoints(),
                    ownedQuantity, ownedCostBasis, postQuantity, postAverage, postCostBasis,
                    execution.finalPrice(), postProfit, 0L, 0L);
        }
        long sellLimit = Math.min(ownedQuantity, stockLiquidityService.availableSellQuantity(player, stockKey));
        if (quantity > sellLimit) {
            return StockOrderPreview.invalid();
        }
        StockLiquidityService.Execution execution = stockLiquidityService.preview(player, stockKey, -quantity);
        Long gross = safeMultiply(execution.averagePrice(), quantity);
        if (gross == null) {
            return StockOrderPreview.invalid();
        }
        long fee = tradeFee(gross);
        long net = Math.max(0L, gross - fee);
        long soldCostBasis = BigInteger.valueOf(ownedCostBasis)
                .multiply(BigInteger.valueOf(quantity))
                .divide(BigInteger.valueOf(ownedQuantity))
                .longValueExact();
        long postQuantity = ownedQuantity - quantity;
        long postCostBasis = ownedCostBasis - soldCostBasis;
        long postAverage = postQuantity > 0 ? postCostBasis / postQuantity : 0L;
        Long postValuation = postQuantity <= 0 ? 0L : safeMultiply(execution.finalPrice(), postQuantity);
        if (postValuation == null) {
            return StockOrderPreview.invalid();
        }
        long postProfit = postQuantity <= 0 ? 0L : Math.subtractExact(postValuation, postCostBasis);
        long realizedProfit = Math.subtractExact(net, soldCostBasis);
        return new StockOrderPreview(true, execution.averagePrice(), execution.finalPrice(),
                gross, fee, net, execution.averageImpactBasisPoints(),
                ownedQuantity, ownedCostBasis, postQuantity, postAverage, postCostBasis,
                execution.finalPrice(), postProfit, soldCostBasis, realizedProfit);
    }

    public BuyLimitCapacity buyLimitCapacity(Player player, String stockKey) {
        if (!player.isStockContentUnlocked() || stockKey == null || stockUniverseService.isPlayerCompany(stockKey)
                || stockUniverseService.find(player, stockKey).isEmpty()) {
            return new BuyLimitCapacity(0L, 0L, 0L, false);
        }
        long ownedQuantity = ownedStockRepository.findByPlayerAndStockKey(player, stockKey)
                .map(OwnedStock::getQuantity).orElse(0L);
        ListedCompany company = listedCompanyService.requireCompany(player, stockKey);
        long remainingMarket = remainingMarketBuyQuantity(company, ownedQuantity);
        long availableLiquidity = stockLiquidityService.availableBuyQuantity(player, company);
        long currentPrice = currentPriceForKey(player, stockKey);
        boolean canAffordOne = currentPrice > 0 && projectedBuyCost(currentPrice, 1L) <= player.getSecuritiesCash();
        long orderLimit = Math.min(remainingMarket, availableLiquidity);
        long affordable = orderLimit > 0 ? maxAffordableQuantity(player, stockKey, orderLimit) : 0L;
        return new BuyLimitCapacity(remainingMarket, availableLiquidity, affordable, canAffordOne);
    }

    public long maxAffordableBuyQuantity(Player player, String stockKey) {
        return buyLimitCapacity(player, stockKey).affordableQuantity();
    }

    private long maxAffordableQuantity(Player player, String stockKey, long orderLimit) {
        long low = 0;
        long high = Math.max(0, orderLimit);
        while (low < high) {
            long mid = low + (high - low + 1) / 2;
            StockLiquidityService.Execution execution = stockLiquidityService.preview(player, stockKey, mid);
            Long grossAmount = safeMultiply(execution.averagePrice(), mid);
            Long totalCost = grossAmount == null ? null : safeAdd(grossAmount, tradeFee(grossAmount));
            if (totalCost != null && totalCost <= player.getSecuritiesCash()) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    private long remainingMarketBuyQuantity(ListedCompany company, long ownedQuantity) {
        return remainingMarketBuyQuantity(
                company.getIssuedShares(),
                company.getMarketParticipantShares(),
                ownedQuantity
        );
    }

    private long remainingMarketBuyQuantity(long issuedShares, long marketParticipantShares, long ownedQuantity) {
        long marketHoldingLimit = issuedShares / 5;
        return Math.min(marketParticipantShares, Math.max(0, marketHoldingLimit - ownedQuantity));
    }

    private List<StockCandleView> candleViews(List<StockChartPoint> points, ChartScale scale, boolean playerCompany) {
        // 서버에서 SVG 좌표를 미리 계산한다. 브라우저는 좌표를 받아 그리기만 하므로 JS 차트 라이브러리가 필요 없다.
        if (points.isEmpty()) {
            return List.of();
        }
        int count = points.size();
        int visibleStart = Math.max(0, count - DEFAULT_CHART_CANDLE_COUNT);
        int visibleCount = count - visibleStart;
        List<StockCandleView> candles = new ArrayList<>(count);
        int leftEdgeX = 36;
        int rightEdgeX = 690;
        double candleSpacing = visibleCount <= 1
                ? 0.0
                : Math.min(44.0, (rightEdgeX - leftEdgeX) / (double) (visibleCount - 1));
        double candleSpan = candleSpacing * Math.max(0, visibleCount - 1);
        double startX = leftEdgeX + ((rightEdgeX - leftEdgeX - candleSpan) / 2.0);
        for (int index = 0; index < count; index++) {
            StockChartPoint point = points.get(index);
            StockPriceHistory row = point.price();
            boolean visible = index >= visibleStart;
            int x = visible ? (int) Math.round(startX + ((index - visibleStart) * candleSpacing)) : 0;
            int openY = (int) Math.round(priceY(row.getOpenPrice(), scale));
            int highY = (int) Math.round(priceY(row.getHighPrice(), scale));
            int lowY = (int) Math.round(priceY(row.getLowPrice(), scale));
            int closeY = (int) Math.round(priceY(row.getClosePrice(), scale));
            double changePercent = row.getOpenPrice() == 0
                    ? 0.0
                    : (row.getClosePrice() - row.getOpenPrice()) * 100.0 / row.getOpenPrice();
            candles.add(new StockCandleView(
                    x,
                    openY,
                    highY,
                    lowY,
                    closeY,
                    Math.min(openY, closeY),
                    Math.max(2, Math.abs(openY - closeY)),
                    row.getClosePrice() >= row.getOpenPrice(),
                    row.getShortDateText(),
                    visible,
                    row.getElapsedDays(),
                    row.getOpenPrice(),
                    row.getHighPrice(),
                    row.getLowPrice(),
                    row.getClosePrice(),
                    stockPriceText(row.getOpenPrice()),
                    stockPriceText(row.getHighPrice()),
                    stockPriceText(row.getLowPrice()),
                    stockPriceText(row.getClosePrice()),
                    signedPercent(changePercent),
                    chartFactorText(row),
                    point.marketIndexBasisPoints(),
                    point.news(),
                    earningsText(point.earnings(), playerCompany),
                    point.earnings() == null ? null : changeDirection(point.earnings().performanceBasisPoints()),
                    point.dividend() == null ? null
                            : StockQuarterFlow.dividendText(point.dividend().dividendPerShare(), this::stockPriceText)
            ));
        }
        return candles;
    }

    private String earningsText(StockFinancialSnapshot.Quarter quarter, boolean playerCompany) {
        return quarter == null ? null : quarter.periodText().replace(" 확정", "") + " 실적 · "
                + (playerCompany ? "전분기 대비 " : "예상 대비 ") + signedPercent(quarter.performanceBasisPoints() / 100.0)
                + " · 순이익 " + financialMoneyText(quarter.netIncome());
    }

    String chartFactorText(StockPriceHistory row) {
        int trendAndIdio = (row.getTrendImpactBasisPoints() == 0 && row.getIdiosyncraticImpactBasisPoints() == 0)
                ? row.getNoiseImpactBasisPoints()
                : row.getTrendImpactBasisPoints() + row.getIdiosyncraticImpactBasisPoints();
        int otherImpact = row.getCompanyImpactBasisPoints() + trendAndIdio;
        String listing = row.getListingImpactBasisPoints() == 0
                ? ""
                : "공모 " + signedPercent(row.getListingImpactBasisPoints() / 100.0) + " · ";
        String interview = row.getInterviewImpactBasisPoints() == 0
                ? ""
                : " · 인터뷰 열기 " + signedPercent(row.getInterviewImpactBasisPoints() / 100.0);
        return listing + "시장 " + signedPercent(row.getMarketImpactBasisPoints() / 100.0)
                + " · 업종 " + signedPercent(row.getIndustryImpactBasisPoints() / 100.0)
                + " · 실적 " + signedPercent(row.getEarningsImpactBasisPoints() / 100.0)
                + " · 가치 " + signedPercent(row.getValuationImpactBasisPoints() / 100.0)
                + " · 기타 " + signedPercent(otherImpact / 100.0)
                + interview;
    }

    private ChartScale chartScale(List<StockPriceHistory> history, long fallbackPrice) {
        long min = history.stream().map(StockPriceHistory::getLowPrice).min(Comparator.naturalOrder()).orElse(fallbackPrice);
        long max = history.stream().map(StockPriceHistory::getHighPrice).max(Comparator.naturalOrder()).orElse(fallbackPrice);
        if (min == max) {
            long padding = Math.max(1L, min / 20L);
            min = Math.max(1L, min - padding);
            max += padding;
        }
        return new ChartScale(min, max);
    }

    private double priceY(long price, ChartScale scale) {
        return 24.0 + (scale.maxPrice() - price) * 220.0 / Math.max(1L, scale.maxPrice() - scale.minPrice());
    }

    private double randomChangePercent(double min, double max) {
        return random.nextDouble(min, max);
    }


    private long initialVolume(StockSpec stock) {
        return Math.max(100L, stock.basePrice() / 100L);
    }

    private long randomVolume(StockSpec stock, double changePercent) {
        double multiplier = 0.8 + random.nextDouble(0.0, 1.2) + Math.abs(changePercent) / 10.0;
        return Math.max(100L, Math.round(initialVolume(stock) * multiplier));
    }

    private String changeDirection(long changeAmount) {
        if (changeAmount > 0) {
            return "up";
        }
        if (changeAmount < 0) {
            return "down";
        }
        return "flat";
    }

    private String signedPercent(double percent) {
        String sign = percent > 0 ? "+" : "";
        return sign + String.format(Locale.ROOT, "%.2f%%", percent);
    }

    private String profitText(long profit, long costBasis) {
        String amount = (profit > 0 ? "+" : profit < 0 ? "-" : "") + summaryMoneyText(Math.abs(profit));
        return costBasis <= 0 ? amount : "(" + compactSignedPercent(profit * 100.0 / costBasis) + ") " + amount;
    }

    /** 평가금액처럼 규모만 보는 자리. 1조원이 넘으면 억원 아래를 버린다. 잔액과 안내 문구에는 쓰지 않는다. */
    private String summaryMoneyText(long amount) {
        return amount >= 1_000_000_000_000L ? financialMoneyText(amount) : stockPriceText(amount);
    }

    private String compactSignedPercent(double percent) {
        String sign = percent > 0 ? "+" : "";
        double rounded = Math.round(percent * 10.0) / 10.0;
        if (rounded == Math.rint(rounded)) {
            return sign + String.format(Locale.ROOT, "%.0f%%", rounded);
        }
        return sign + String.format(Locale.ROOT, "%.1f%%", rounded);
    }

    private String ownershipPercentText(long quantity, long issuedShares) {
        if (quantity <= 0 || issuedShares <= 0) {
            return "0.0000%";
        }
        double percent = quantity * 100.0 / issuedShares;
        return percent >= 1.0
                ? String.format(Locale.ROOT, "%.2f%%", percent)
                : String.format(Locale.ROOT, "%.4f%%", percent);
    }

    private String marketCapText(long marketCap) {
        long roundedEok = (marketCap + 50_000_000L) / 100_000_000L;
        if (roundedEok < 10_000L) {
            return String.format("%,d억원", roundedEok);
        }
        long jo = roundedEok / 10_000L;
        long remainingEok = roundedEok % 10_000L;
        if (remainingEok == 0L) {
            return String.format("%,d조원", jo);
        }
        return String.format("%,d조 %,d억원", jo, remainingEok);
    }

    private String indexValueText(long indexBasisPoints) {
        return String.format(Locale.ROOT, "%,.2f", indexBasisPoints / 100.0);
    }

    private String signedPrice(long amount) {
        if (amount == 0) {
            return "0원";
        }
        return (amount > 0 ? "+" : "-") + stockPriceText(Math.abs(amount));
    }

    private String stockPriceText(long amount) {
        if (amount == 0) {
            return "0원";
        }
        long jo = amount / 1_000_000_000_000L;
        amount %= 1_000_000_000_000L;
        long eok = amount / 100_000_000L;
        amount %= 100_000_000L;
        long man = amount / 10_000L;
        long won = amount % 10_000L;
        StringBuilder builder = new StringBuilder();
        if (jo > 0) {
            builder.append(jo).append("조");
        }
        if (eok > 0) {
            builder.append(eok).append("억");
        }
        if (man > 0) {
            builder.append(man).append("만");
        }
        if (won > 0 || builder.isEmpty()) {
            builder.append(won);
        }
        return builder.append("원").toString();
    }

    /** 조 단위가 흔한 기업 실적은 주가 포맷과 분리해 30000억원 대신 3조원으로 표시한다. */
    private String industryCostText(String account, long adjustment) {
        return "업종 뉴스 · " + account + " " + financialMoneyText(Math.abs(adjustment))
                + (adjustment >= 0 ? " 증가" : " 감소");
    }

    private String financialMoneyText(long amount) {
        if (Math.abs(amount) < 100_000_000L) {
            return signedFinancialAmount(amount, stockPriceText(Math.abs(amount)));
        }
        long absolute = Math.abs(amount);
        long jo = absolute / 1_000_000_000_000L;
        long eok = absolute % 1_000_000_000_000L / 100_000_000L;
        StringBuilder builder = new StringBuilder();
        if (jo > 0) {
            builder.append(jo).append("조");
        }
        if (eok > 0) {
            builder.append(eok).append("억");
        }
        return signedFinancialAmount(amount, builder.append("원").toString());
    }

    private String financialChangeText(long amount) {
        if (amount == 0) return "변동 없음";
        return (amount > 0 ? "+" : "") + financialMoneyText(amount);
    }

    private String signedFinancialAmount(long amount, String absoluteText) {
        return amount < 0 ? "-" + absoluteText : absoluteText;
    }

    public String moneyText(long amount) {
        return stockPriceText(amount);
    }

    public String signedMoneyText(long amount) {
        return signedPrice(amount);
    }

    private long netWorth(Player player) {
        var buildings = ownedBuildingRepository.findByPlayerOrderById(player);
        var cityIndexes = buildings.isEmpty() ? java.util.Map.<String, Integer>of() : cityMarketIndexService.indexPointsByCity(player);
        long buildingValue = buildings.stream()
                .mapToLong(building -> cityMarketIndexService.marketValue(building, cityIndexes) - building.getHeldDepositAmount())
                .sum();
        long stockValue = stockListQuotes(player).stream()
                .mapToLong(quote -> quote.currentPrice() * quote.quantity())
                .sum();
        long debt = loanRepository.findByPlayer(player).stream().mapToLong(loan -> loan.getPrincipal()).sum();
        return player.getCash() + player.getSecuritiesCash() + buildingValue + stockValue - debt;
    }

    private record ChartScale(long minPrice, long maxPrice) {
    }


}
