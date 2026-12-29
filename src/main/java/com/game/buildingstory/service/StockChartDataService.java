package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.StockMarketIndexHistoryRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** 주식 차트의 과거 시세를 준비하고 가격 지점에 뉴스·실적·종합지수를 연결한다. */
@Service
@Transactional
public class StockChartDataService {
    public static final int INITIAL_HISTORY_CANDLES = 146;
    private static final int UPDATE_INTERVAL_DAYS = 5;
    private static final int MAX_RECONSTRUCTED_INDEX_CACHE = 8_192;
    private static final int[] DAYS_IN_MONTH = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
    private final ConcurrentHashMap<String, Long> reconstructedIndexCache = new ConcurrentHashMap<>();

    private final StockCatalog stockCatalog;
    private final StockMarketIndexCalculator marketIndexCalculator;
    private final StockPriceHistoryRepository priceRepository;
    private final StockMarketIndexHistoryRepository indexRepository;
    private final StockNewsArticleRepository newsRepository;
    private final StockFinancialDataService financialDataService;

    public StockChartDataService(
            StockCatalog stockCatalog,
            StockMarketIndexCalculator marketIndexCalculator,
            StockPriceHistoryRepository priceRepository,
            StockMarketIndexHistoryRepository indexRepository,
            StockNewsArticleRepository newsRepository,
            StockFinancialDataService financialDataService
    ) {
        this.stockCatalog = stockCatalog;
        this.marketIndexCalculator = marketIndexCalculator;
        this.priceRepository = priceRepository;
        this.indexRepository = indexRepository;
        this.newsRepository = newsRepository;
        this.financialDataService = financialDataService;
    }

    /** 기존 현재가를 앵커로 보존하면서 그 앞에 약 2년의 5일봉을 채운다. */
    public void ensureInitialHistory(Player player) {
        Map<String, Long> countsByStockKey = new java.util.HashMap<>();
        for (Object[] row : priceRepository.countByPlayerGroupedByStockKey(player)) {
            countsByStockKey.put((String) row[0], ((Number) row[1]).longValue());
        }
        for (StockSpec stock : stockCatalog.initial()) {
            long existingCount = countsByStockKey.getOrDefault(stock.key(), 0L);
            if (existingCount >= INITIAL_HISTORY_CANDLES) {
                continue;
            }
            StockPriceHistory anchor = priceRepository
                    .findFirstByPlayerAndStockKeyOrderByElapsedDaysAscIdAsc(player, stock.key())
                    .orElseThrow(() -> new IllegalStateException("과거 시세의 기준 가격이 없습니다."));
            int missingCount = Math.toIntExact(INITIAL_HISTORY_CANDLES - existingCount);
            priceRepository.saveAll(historicalCandles(player, stock, anchor, missingCount));
        }
    }

    @Transactional(readOnly = true)
    public List<StockChartPoint> points(Player player, StockSpec stock, ListedCompany company) {
        List<StockPriceHistory> selectedHistory = priceRepository
                .findByPlayerAndStockKeyOrderByElapsedDaysAscIdAsc(player, stock.key());
        Map<Integer, Long> indexByDay = marketIndexByDay(player, selectedHistory);
        int firstChartDay = selectedHistory.isEmpty()
                ? player.getElapsedDays()
                : selectedHistory.getFirst().getElapsedDays();
        List<StockNewsArticle> relevantNews = newsRepository
                .findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
                        player, firstChartDay).stream()
                .filter(article -> appliesTo(article, stock))
                .toList();
        var dividendNews = new ArrayList<StockNewsArticle>();
        if (CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY.equals(stock.key())) {
            relevantNews.stream().filter(article -> article.getDividendUpdateElapsedDay() != null).forEach(dividendNews::add);
            dividendNews.addAll(newsRepository.earlierArticlesWithDividendUpdate(player, firstChartDay));
        }
        List<StockFinancialSnapshot.Quarter> reports = financialDataService
                .reportEvents(player, stock, company).stream()
                .filter(report -> report.publishedElapsedDay() > 0 || report.dividendElapsedDay() > 0)
                .sorted(Comparator.comparingInt(StockFinancialSnapshot.Quarter::publishedElapsedDay))
                .toList();

        List<StockChartPoint> result = new ArrayList<>(selectedHistory.size());
        int previousDay = Integer.MIN_VALUE;
        for (StockPriceHistory price : selectedHistory) {
            int startDay = previousDay;
            List<StockChartPoint.News> candleNews = new ArrayList<>(relevantNews.stream()
                    .filter(article -> !article.isDividendOnlyDisclosure())
                    .filter(article -> chartNewsDay(article) > startDay && chartNewsDay(article) <= price.getElapsedDays())
                    .map(article -> new StockChartPoint.News(article.getId(), article.getTitle(), article.getCategory(),
                            article.getPublishedMonth() + "/" + article.getPublishedDay(),
                            article.getPriceImpactBasisPoints() == 0 ? "" :
                                    GameCalendar.month(price.getElapsedDays()) + "/" + GameCalendar.day(price.getElapsedDays()),
                            false, article.getPriceImpactBasisPoints()))
                    .toList());
            int dividendEndDay = price == selectedHistory.getLast()
                    ? Math.max(player.getElapsedDays(), price.getElapsedDays()) : price.getElapsedDays();
            for (var article : dividendNews) {
                int day = article.getDividendUpdateElapsedDay();
                if (day <= startDay || day > dividendEndDay) continue;
                // 무배당 결정은 배당 표시를 달지 않는다. 무배당인 것은 실적 줄에서 보여준다.
                if (reports.stream().anyMatch(report -> report.dividendElapsedDay() == day && report.dividendPerShare() == 0)) continue;
                candleNews.add(new StockChartPoint.News(article.getId(), article.getCompanyName() + " 배당 확정",
                        article.getCategory(), GameCalendar.dateText(day), "", true, 0));
            }
            List<StockFinancialSnapshot.Quarter> candleReports = reports.stream()
                    .filter(report -> report.publishedElapsedDay() > startDay
                            && report.publishedElapsedDay() <= price.getElapsedDays())
                    .toList();
            List<StockFinancialSnapshot.Quarter> candleDividends = reports.stream()
                    .filter(report -> report.dividendPerShare() != 0
                            && report.dividendElapsedDay() > startDay
                            && report.dividendElapsedDay() <= dividendEndDay)
                    .toList();
            result.add(new StockChartPoint(
                    price,
                    indexByDay.getOrDefault(price.getElapsedDays(), StockMarketIndexCalculator.BASE_INDEX_BASIS_POINTS),
                    candleNews,
                    candleReports.isEmpty() ? null : candleReports.getLast(),
                    candleDividends.isEmpty() ? null : candleDividends.getLast()
            ));
            previousDay = price.getElapsedDays();
        }
        return result;
    }

    @Transactional(readOnly = true)
    public String dividendRevision(Player player, String stockKey) {
        if (!CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY.equals(stockKey)) return "";
        return newsRepository.findFirstByPlayerAndDividendUpdateElapsedDayIsNotNullOrderByDividendUpdateElapsedDayDescIdDesc(player)
                .map(article -> ":" + article.getId() + ":" + article.getDividendUpdateElapsedDay())
                .orElse("");
    }

    private List<StockPriceHistory> historicalCandles(
            Player player,
            StockSpec stock,
            StockPriceHistory anchor,
            int count
    ) {
        if (count <= 0) {
            return List.of();
        }
        SplittableRandom random = new SplittableRandom(31L * stock.key().hashCode() + anchor.getElapsedDays());
        double[] levels = new double[count + 1];
        int[] marketImpacts = new int[count];
        int[] industryImpacts = new int[count];
        int[] companyImpacts = new int[count];
        for (int index = 0; index < count; index++) {
            double marketReturn = 0.0004 + gaussian(random) * 0.010;
            double industryReturn = gaussian(random) * 0.006;
            double companyReturn = gaussian(random) * stock.idiosyncraticVolatilityPercent() / 100.0;
            marketImpacts[index] = (int) Math.round(marketReturn * stock.beta() * 10_000);
            industryImpacts[index] = (int) Math.round(industryReturn * stock.industryBeta() * 10_000);
            companyImpacts[index] = (int) Math.round(companyReturn * 10_000);
            levels[index + 1] = levels[index]
                    + (marketImpacts[index] + industryImpacts[index] + companyImpacts[index]) / 10_000.0;
        }

        double bridgePerCandle = -levels[count] / count;
        List<StockPriceHistory> result = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            double openLevel = levels[index] + bridgePerCandle * index;
            double closeLevel = levels[index + 1] + bridgePerCandle * (index + 1);
            long open = scaledPrice(anchor.getOpenPrice(), openLevel);
            long close = index == count - 1 ? anchor.getOpenPrice() : scaledPrice(anchor.getOpenPrice(), closeLevel);
            double wick = stock.riskType().pathNoise() * (0.35 + random.nextDouble() * 0.65);
            long high = Math.max(open, close) + Math.max(1L, Math.round(Math.max(open, close) * wick));
            long low = Math.max(1L, Math.min(open, close) - Math.max(1L, Math.round(Math.min(open, close) * wick)));
            int noiseImpact = (int) Math.round(bridgePerCandle * 10_000);
            int pathImpact = marketImpacts[index] + industryImpacts[index] + companyImpacts[index] + noiseImpact;
            int daysBeforeAnchor = (count - index) * UPDATE_INTERVAL_DAYS;
            MonthDay date = dateBefore(anchor.getMonth(), anchor.getDay(), daysBeforeAnchor);
            result.add(StockPriceHistory.historical(
                    player,
                    stock.key(),
                    date.month(),
                    date.day(),
                    anchor.getElapsedDays() - daysBeforeAnchor,
                    open,
                    high,
                    low,
                    close,
                    Math.max(100L, stock.basePrice() / 100L),
                    marketImpacts[index],
                    industryImpacts[index],
                    companyImpacts[index],
                    noiseImpact,
                    pathImpact
            ));
        }
        return result;
    }

    private Map<Integer, Long> marketIndexByDay(Player player, List<StockPriceHistory> selectedHistory) {
        Map<Integer, Long> result = new HashMap<>();
        if (selectedHistory.isEmpty()) {
            return result;
        }
        indexRepository.findByPlayerAndElapsedDaysBetweenOrderByElapsedDaysAscIdAsc(
                        player, selectedHistory.getFirst().getElapsedDays(), selectedHistory.getLast().getElapsedDays())
                .forEach(history -> result.put(history.getElapsedDays(), history.getIndexBasisPoints()));
        int today = player.getElapsedDays();
        Long playerId = player.getId();
        List<Integer> missingDays = new ArrayList<>();
        java.util.Set<Integer> missingSet = new java.util.HashSet<>();
        for (StockPriceHistory item : selectedHistory) {
            int day = item.getElapsedDays();
            if (result.containsKey(day)) {
                continue;
            }
            if (playerId != null && day < today) {
                Long cached = reconstructedIndexCache.get(playerId + ":" + day);
                if (cached != null) {
                    result.put(day, cached);
                    continue;
                }
            }
            if (missingSet.add(day)) {
                missingDays.add(day);
            }
        }
        if (missingDays.isEmpty()) {
            return result;
        }
        // Only synthetic or legacy dates without a recorded index need reconstruction.
        var initialStocks = stockCatalog.initial();
        var initialKeys = initialStocks.stream().map(StockSpec::key).toList();
        Map<Integer, Map<String, Long>> pricesByDay = priceRepository
                .findByPlayerAndStockKeyInAndElapsedDaysInOrderByElapsedDaysAscIdAsc(player, initialKeys, missingDays).stream()
                .collect(Collectors.groupingBy(
                        StockPriceHistory::getElapsedDays,
                        LinkedHashMap::new,
                        Collectors.toMap(
                                StockPriceHistory::getStockKey,
                                StockPriceHistory::getClosePrice,
                                (first, ignored) -> first,
                                HashMap::new
                        )
                ));
        if (reconstructedIndexCache.size() > MAX_RECONSTRUCTED_INDEX_CACHE) {
            reconstructedIndexCache.clear();
        }
        pricesByDay.forEach((day, prices) -> {
            long value = marketIndexCalculator.calculate(initialStocks, prices);
            result.put(day, value);
            if (playerId != null && day < today) {
                reconstructedIndexCache.put(playerId + ":" + day, value);
            }
        });
        return result;
    }

    private boolean appliesTo(StockNewsArticle article, StockSpec stock) {
        return switch (article.getCategory()) {
            case MARKET -> true;
            case INDUSTRY -> stock.industry().equals(article.getIndustry());
            case COMPANY, IPO -> stock.key().equals(article.getStockKey());
        };
    }

    private int chartNewsDay(StockNewsArticle article) {
        Integer applied = article.getFirstPriceAppliedElapsedDay();
        if (applied != null && applied >= article.getPublishedElapsedDays()) return applied;
        // Older articles did not store a first-use date. Automatic pressure starts after publication.
        return article.getPublishedElapsedDays() + (article.getPriceImpactBasisPoints() != 0
                && !CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY.equals(article.getStockKey()) ? 1 : 0);
    }

    private long scaledPrice(long anchorPrice, double logLevel) {
        return Math.max(1L, Math.round(anchorPrice * Math.exp(logLevel)));
    }

    private double gaussian(SplittableRandom random) {
        double first = Math.max(1.0e-12, random.nextDouble());
        return Math.sqrt(-2.0 * Math.log(first)) * Math.cos(2.0 * Math.PI * random.nextDouble());
    }

    private MonthDay dateBefore(int month, int day, int daysBefore) {
        int dayOfYear = day;
        for (int index = 0; index < month - 1; index++) {
            dayOfYear += DAYS_IN_MONTH[index];
        }
        int target = Math.floorMod(dayOfYear - 1 - daysBefore, 365) + 1;
        int targetMonth = 1;
        while (target > DAYS_IN_MONTH[targetMonth - 1]) {
            target -= DAYS_IN_MONTH[targetMonth - 1];
            targetMonth++;
        }
        return new MonthDay(targetMonth, target);
    }

    private record MonthDay(int month, int day) {
    }
}
