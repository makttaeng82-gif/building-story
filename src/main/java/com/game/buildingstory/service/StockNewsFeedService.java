package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.StockMarketIndexHistory;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.StockMarketIndexHistoryRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/** 업종·기업 등 서로 다른 뉴스 원인을 하나의 최신 기사 피드로 변환한다. */
@Service
@Transactional(readOnly = true)
public class StockNewsFeedService {
    static final int RECENT_NEWS_DAYS = 15;
    private final StockNewsArticleRepository articleRepository;
    private final StockPriceHistoryRepository priceHistoryRepository;
    private final StockMarketIndexHistoryRepository marketIndexHistoryRepository;
    private final StockCatalog stockCatalog;

    @Autowired
    public StockNewsFeedService(
            StockNewsArticleRepository articleRepository,
            StockPriceHistoryRepository priceHistoryRepository,
            StockMarketIndexHistoryRepository marketIndexHistoryRepository,
            StockCatalog stockCatalog
    ) {
        this.articleRepository = articleRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.marketIndexHistoryRepository = marketIndexHistoryRepository;
        this.stockCatalog = stockCatalog;
    }

    StockNewsFeedService(StockNewsArticleRepository articleRepository) {
        this(articleRepository, null, null, null);
    }

    public List<StockNewsArticleView> latestArticles(Player player) {
        List<StockNewsArticle> articles = articleRepository.latestFeed(player, PageRequest.of(0, 20));
        RealizedMoves moves = loadRealizedMoves(player, articles);
        return articles.stream().map(article -> view(player, article, moves)).toList();
    }

    /** 가장 최근 분기의 "실적 한눈에". 첫 결산 전에는 비어 있다. */
    public Optional<StockNewsArticleView> latestDigest(Player player) {
        return articleRepository.findFirstByPlayerAndEventFamilyOrderByIdDesc(player, EarningsDigestService.FAMILY)
                .map(article -> view(player, article, RealizedMoves.EMPTY));
    }

    public Optional<StockNewsArticleView> article(Player player, long articleId) {
        return articleRepository.findByIdAndPlayer(articleId, player)
                .map(article -> view(player, article, loadRealizedMoves(player, List.of(article))));
    }

    /** 시장 요약에 보여줄 가장 최근의 시장·업종 소식. */
    public String latestIssue(Player player) {
        return articleRepository.findFirstByPlayerAndCategoryInAndEventFamilyNotInAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
                        player, List.of(StockNewsCategory.MARKET, StockNewsCategory.INDUSTRY), List.of(EconomicIndicators.FAMILY, EarningsDigestService.FAMILY),
                        player.getElapsedDays() - RECENT_NEWS_DAYS)
                .map(StockNewsArticle::getTitle)
                .orElse("없음");
    }

    /** 마지막 갱신일에 가장 크게 움직인 종목. 움직인 폭의 3분의 1도 설명하지 못하는 소식은 「외 여러 영향」을 붙인다. */
    StockMoverView biggestMover(Player player, List<StockSpec> stocks, int updateDay) {
        Map<String, StockSpec> stocksByKey = stocks.stream().collect(Collectors.toMap(StockSpec::key, stock -> stock));
        StockPriceHistory candle = priceHistoryRepository
                .findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(player, List.of(updateDay)).stream()
                .filter(row -> stocksByKey.containsKey(row.getStockKey()) && row.getOpenPrice() > 0
                        && row.getClosePrice() != row.getOpenPrice())
                .max(Comparator.comparingDouble(row -> Math.abs(changePercent(row)))).orElse(null);
        if (candle == null) return null;
        StockSpec stock = stocksByKey.get(candle.getStockKey());
        double change = changePercent(candle);
        return new StockMoverView(stock.key(), stock.name(), String.format(Locale.ROOT, "%+.2f%%", change),
                change > 0 ? "up" : "down", moveReason(player, stock, candle, change));
    }

    private String moveReason(Player player, StockSpec stock, StockPriceHistory candle, double change) {
        int sign = change > 0 ? 1 : -1;
        int company = candle.getCompanyImpactBasisPoints() * sign;
        int earnings = candle.getEarningsImpactBasisPoints() * sign;
        int market = candle.getMarketImpactBasisPoints() * sign;
        int industry = candle.getIndustryImpactBasisPoints() * sign;
        int largest = Math.max(Math.max(company, earnings), Math.max(market, industry));
        if (candle.getListingImpactBasisPoints() != 0) return "상장 첫 거래";
        if (largest * 3 < Math.abs(change) * 100) {
            if (company == 0 && earnings == 0) return "공시 없음";
            if (Math.max(company, earnings) <= 0) return change > 0 ? "나쁜 소식에도 매수 우세" : "좋은 소식에도 매도 우세";
            return (company >= earnings ? companyHeadline(player, stock, candle, sign) : "실적 발표") + " 외 여러 영향";
        }
        if (largest == company) return companyHeadline(player, stock, candle, sign);
        if (largest == earnings) return "실적 발표";
        return largest == market ? "시장 전체 흐름" : stock.industry() + " 업종 흐름";
    }

    /** 이 캔들에 가장 크게 반영된 같은 방향의 회사 소식. */
    private String companyHeadline(Player player, StockSpec stock, StockPriceHistory candle, int sign) {
        return articleRepository.findTop12ByPlayerAndStockKeyOrderByPublishedElapsedDaysDescIdDesc(player, stock.key()).stream()
                .filter(article -> Objects.equals(article.getFirstPriceAppliedElapsedDay(), candle.getElapsedDays())
                        && article.getPriceImpactBasisPoints() * sign > 0)
                .max(Comparator.comparingInt(article -> article.getPriceImpactBasisPoints() * sign))
                .map(article -> headline(article.getTitle(), stock.name()))
                .orElse("회사 소식");
    }

    /** 회사 이름이 이미 보이는 자리에 쓸 짧은 제목. */
    static String headline(String title, String stockName) {
        return title.replace("속보 · ", "").replace(stockName + ", ", "");
    }

    private static double changePercent(StockPriceHistory candle) {
        return (candle.getClosePrice() - candle.getOpenPrice()) * 100.0 / candle.getOpenPrice();
    }

    public boolean hasNewsPublishedToday(Player player) {
        return articleRepository.hasFeedUpdate(player, player.getElapsedDays());
    }

    @Transactional
    public boolean markRead(Player player, long articleId) {
        return articleRepository.findByIdAndPlayer(articleId, player)
                .map(article -> {
                    article.markRead();
                    return true;
                })
                .orElse(false);
    }

    private StockNewsArticleView view(Player player, StockNewsArticle article, RealizedMoves moves) {
        Integer dividendDay = article.getDividendUpdateElapsedDay();
        int age = Math.max(0, player.getElapsedDays() - (dividendDay == null ? article.getPublishedElapsedDays() : dividendDay));
        String dateText = age == 0 ? "오늘" : age == 1 ? "어제" : age + "일 전";
        StockNewsCategory category = article.getCategory();
        String scopeText = switch (category) {
            case MARKET -> "종합시장";
            case INDUSTRY -> article.getIndustry() + " 업종";
            case COMPANY, IPO -> article.getCompanyName();
        };
        var outcome = article.getCompanyOutcome();
        String resultText = outcome == null ? article.getCertainty().label() : outcome.label();
        String pendingText = pendingText(player, article);
        String facts = article.getSummaryFacts();
        Map<String, String> linkedStockKeys = EarningsDigestService.FAMILY.equals(article.getEventFamily())
                || facts != null && facts.startsWith(CompanyRivalryService.FACT_LABEL) ? stockKeysByName() : Map.of();

        return new StockNewsArticleView(
                article.getId(),
                category.cssClass(),
                category.label(),
                scopeText,
                article.getTitle(),
                article.getSource(),
                dateText,
                GameCalendar.dateText(article.getPublishedElapsedDays()),
                dividendDay == null ? "" : GameCalendar.dateText(dividendDay),
                article.getFirstParagraph(),
                article.getSecondParagraph(),
                article.getCertainty().label(),
                resultText,
                priceWindowText(article, moves),
                financialEffectText(article),
                !article.isRead(),
                pendingText,
                !pendingText.isEmpty() || age <= RECENT_NEWS_DAYS,
                article.getStockKey(),
                article.getIndustry(),
                StockNewsArticleView.Fact.parse(facts, linkedStockKeys)
        );
    }

    private Map<String, String> stockKeysByName() {
        if (stockCatalog == null) return Map.of();
        return stockCatalog.all().stream().collect(Collectors.toMap(StockSpec::name, StockSpec::key, (a, b) -> a));
    }

    /** 결론이 남은 기사에만 예정일을 보여준다. */
    private String pendingText(Player player, StockNewsArticle article) {
        if (!article.isAwaitingResult()) return "";
        int day = article.getResolutionElapsedDays();
        String dateText = GameCalendar.dateText(day);
        return day > player.getElapsedDays() ? dateText.substring(dateText.indexOf(' ') + 1) + " 결론" : "결과 대기";
    }

    private String priceWindowText(StockNewsArticle article, RealizedMoves moves) {
        if (article.getDividendUpdateElapsedDay() != null) {
            long adjustment = article.getDividendPriceAdjustment();
            return adjustment > 0 ? String.format(Locale.ROOT, "배당락 · 기준 주가 %,d원 하향 조정", adjustment)
                    : "배당락 없음 · 기준 주가 조정 없음";
        }
        Integer applied = article.getFirstPriceAppliedElapsedDay();
        if (applied != null) {
            String move = article.getCertainty() == StockNewsCertainty.CONFIRMED ? moves.suffix(article, applied) : "";
            return GameCalendar.dateText(applied) + " 봉에 반영" + move;
        }
        return article.getRemainingPriceRefreshes() > 0 && article.getPriceImpactBasisPoints() != 0
                ? "다음 봉에 반영" : "직접 반영 없음";
    }

    /** 확정 기사에 반영된 봉의 실제 변동 폭을 한 번의 조회로 모은다. 관측·미확인 기사는 제외한다. */
    private RealizedMoves loadRealizedMoves(Player player, List<StockNewsArticle> articles) {
        List<StockNewsArticle> confirmed = articles.stream()
                .filter(article -> article.getCertainty() == StockNewsCertainty.CONFIRMED
                        && article.getDividendUpdateElapsedDay() == null
                        && article.getFirstPriceAppliedElapsedDay() != null)
                .toList();
        if (confirmed.isEmpty()) return RealizedMoves.EMPTY;

        Map<String, Double> stockMoves = new HashMap<>();
        Map<String, Double> industryMoves = new HashMap<>();
        List<Integer> priceDays = confirmed.stream()
                .filter(article -> article.getCategory() != StockNewsCategory.MARKET)
                .map(StockNewsArticle::getFirstPriceAppliedElapsedDay)
                .distinct().toList();
        if (priceHistoryRepository != null && !priceDays.isEmpty()) {
            Map<String, String> industryByStock = stockCatalog == null ? Map.of()
                    : stockCatalog.all().stream().collect(Collectors.toMap(StockSpec::key, StockSpec::industry, (a, b) -> a));
            Map<String, double[]> industrySumCount = new HashMap<>();
            for (StockPriceHistory candle : priceHistoryRepository
                    .findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(player, priceDays)) {
                if (candle.getOpenPrice() <= 0) continue;
                double pct = (candle.getClosePrice() - candle.getOpenPrice()) * 100.0 / candle.getOpenPrice();
                String key = candle.getStockKey() + ":" + candle.getElapsedDays();
                if (stockMoves.putIfAbsent(key, pct) == null) {
                    String industry = industryByStock.get(candle.getStockKey());
                    if (industry != null) {
                        double[] acc = industrySumCount.computeIfAbsent(industry + ":" + candle.getElapsedDays(),
                                unused -> new double[2]);
                        acc[0] += pct;
                        acc[1] += 1;
                    }
                }
            }
            industrySumCount.forEach((k, acc) -> {
                if (acc[1] > 0) industryMoves.put(k, acc[0] / acc[1]);
            });
        }

        Map<Integer, Double> marketMoves = new HashMap<>();
        List<Integer> marketDays = confirmed.stream()
                .filter(article -> article.getCategory() == StockNewsCategory.MARKET)
                .map(StockNewsArticle::getFirstPriceAppliedElapsedDay)
                .distinct().toList();
        if (marketIndexHistoryRepository != null && !marketDays.isEmpty()) {
            int minDay = marketDays.stream().mapToInt(Integer::intValue).min().orElse(0);
            int maxDay = marketDays.stream().mapToInt(Integer::intValue).max().orElse(0);
            for (StockMarketIndexHistory index : marketIndexHistoryRepository
                    .findByPlayerAndElapsedDaysBetweenOrderByElapsedDaysAscIdAsc(player, minDay, maxDay)) {
                marketMoves.put(index.getElapsedDays(), index.getChangeBasisPoints() / 100.0);
            }
        }
        return new RealizedMoves(stockMoves, industryMoves, marketMoves);
    }

    private record RealizedMoves(Map<String, Double> stockMoves, Map<String, Double> industryMoves,
                                 Map<Integer, Double> marketMoves) {
        private static final RealizedMoves EMPTY = new RealizedMoves(Map.of(), Map.of(), Map.of());

        private String suffix(StockNewsArticle article, int appliedDay) {
            return switch (article.getCategory()) {
                case MARKET -> {
                    Double move = marketMoves.get(appliedDay);
                    yield move == null ? "" : String.format(Locale.ROOT, " · 종합지수 %+.1f%%", move);
                }
                case INDUSTRY -> {
                    Double move = article.getIndustry() == null ? null
                            : industryMoves.get(article.getIndustry() + ":" + appliedDay);
                    yield move == null ? "" : String.format(Locale.ROOT, " · 업종 평균 %+.1f%%", move);
                }
                case COMPANY, IPO -> {
                    Double move = article.getStockKey() == null ? null
                            : stockMoves.get(article.getStockKey() + ":" + appliedDay);
                    yield move == null ? "" : String.format(Locale.ROOT, " · 실제 %+.1f%%", move);
                }
            };
        }
    }

    private String industryCostText(StockNewsArticle article) {
        int period = article.getIndustryCostPeriod();
        Integer cost = article.getIndustryCostBasisPoints();
        if (cost == null) {
            return article.getParentArticleId() == null ? "검토 단계 · 실제 매출원가 반영 없음" : "시행하지 않음 · 매출원가 변동 없음";
        }
        String label = article.isIndustryOperatingCost() ? "영업비용률" : "매출원가율";
        String effect = cost > 0 ? "비용 증가" : "비용 감소";
        return String.format(Locale.ROOT, "%d년 %d분기 상장기업 %s %+.2f%%p(%s) · 해당 분기만 적용",
                FiscalQuarter.fiscalYear(period), FiscalQuarter.quarter(period), label, cost / 100.0, effect);
    }

    private String marketFinancialText(StockNewsArticle article) {
        if (EarningsDigestService.FAMILY.equals(article.getEventFamily())) return "";
        if (NewsDifferencePolicy.interestChange(article.getEventKey().replace(":confirmed", "")) != 0) {
            return article.getSummaryFacts() == null ? "" : "다음 결산부터 이자 비용에 반영";
        }
        if (article.getCertainty() == StockNewsCertainty.CONFIRMED
                && NewsDifferencePolicy.industrySide(article.getEventKey().replace(":confirmed", ""), "IT") != 0) {
            return "다음 분기 영업비용에 반영 · 수출 업종(IT·제조)과 내수 업종(식품·유통)이 서로 반대";
        }
        return EconomicIndicators.FAMILY.equals(article.getEventFamily()) || "경기국면".equals(article.getEventFamily())
                ? "지난 분기 집계 · 이미 결산에 반영"
                : "시장 심리 반영";
    }
    private String financialEffectText(StockNewsArticle article) {
        if (article.getIndustryCostPeriod() != null) return industryCostText(article);
        if (article.getCategory() == StockNewsCategory.MARKET) return marketFinancialText(article);
        var outcome = article.getCompanyOutcome();
        if (outcome == StockCompanyNewsOutcome.OPERATIONS_RECOVERED) return "이미 발생한 손실과 결산 영향은 유지됩니다.";
        var effect = article.appliedCompanyEffect();
        if (effect == null && outcome != null) effect = outcome.financialEffect();
        if (effect == null) {
            if (article.getCertainty() != StockNewsCertainty.CONFIRMED || article.getFinancialImpactBasisPoints() == 0) return "";
            String scope = article.getCategory() == StockNewsCategory.INDUSTRY ? "해당 업종 상장사 " : "";
            return String.format(Locale.ROOT, "%s기본 효과: 다음 결산 매출 성장률 %+.2f%%p",
                    scope, article.getFinancialImpactBasisPoints() / 100.0);
        }
        if (StockCompanyFinancialEffect.NONE.equals(effect)) return "추가 재무 반영 없음";
        var text = new java.util.ArrayList<String>(5);
        if (effect.debtFinancingBasisPoints() > 0) {
            text.add(String.format(Locale.ROOT,
                    "즉시: 현금 %+.2f%%(조달 비용 차감 후), 부채 %+.2f%% (둘 다 직전 분기 매출 기준)",
                    (effect.debtFinancingBasisPoints() + effect.immediateCashImpactBasisPoints()) / 100.0,
                    effect.debtFinancingBasisPoints() / 100.0));
            text.add(String.format(Locale.ROOT, "다음 결산부터 추가 이자: 신규 차입금의 분기 %.0f%%",
                    ListedCompanyFinancialService.QUARTERLY_INTEREST_BASIS_POINTS / 100.0));
        } else if (effect.immediateCashImpactBasisPoints() != 0) {
            text.add(String.format(Locale.ROOT, "즉시 손실: 직전 분기 매출의 %.2f%%",
                    -effect.immediateCashImpactBasisPoints() / 100.0));
        }
        if (effect.revenueImpactBasisPoints() != 0) {
            text.add(String.format(Locale.ROOT, "다음 결산 매출 성장률 %+.2f%%p",
                    effect.revenueImpactBasisPoints() / 100.0));
        }
        if (effect.operatingExpenseImpactBasisPoints() != 0) {
            int op = effect.operatingExpenseImpactBasisPoints();
            text.add(String.format(Locale.ROOT, "영업비용률 %+.2f%%p(%s)", op / 100.0, op > 0 ? "비용 증가" : "비용 감소"));
        }
        var cash = article.getAppliedCompanyCashChange();
        if (cash == null) return "기본 효과: " + String.join(" · ", text);
        var debt = article.getAppliedCompanyDebtChange();
        if (cash != 0 || debt != 0) {
            text.set(0, String.format(Locale.ROOT, "즉시: 현금 %+,d원 · 부채 %+,d원", cash, debt));
        }
        return String.join(" · ", text);
    }
}
