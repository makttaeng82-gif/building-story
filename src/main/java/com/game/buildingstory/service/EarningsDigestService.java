package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 분기마다 상장사 실적을 기사 한 건으로 모은다. 예상과 가장 달랐던 회사와 내 보유 종목만 추린다. */
@Service
@Transactional
public class EarningsDigestService {
    static final String FAMILY = "실적 한눈에";
    private static final int BIG_NAMES = 3;
    private static final int HELD_NAMES = 6;

    private final ListedCompanyQuarterlyReportRepository reportRepository;
    private final StockNewsArticleRepository articleRepository;
    private final OwnedStockRepository ownedStockRepository;
    private final StockUniverseService stockUniverseService;
    private final StockFinancialDataService financialDataService;

    public EarningsDigestService(ListedCompanyQuarterlyReportRepository reportRepository,
                                 StockNewsArticleRepository articleRepository,
                                 OwnedStockRepository ownedStockRepository,
                                 StockUniverseService stockUniverseService,
                                 StockFinancialDataService financialDataService) {
        this.reportRepository = reportRepository;
        this.articleRepository = articleRepository;
        this.ownedStockRepository = ownedStockRepository;
        this.stockUniverseService = stockUniverseService;
        this.financialDataService = financialDataService;
    }

    /** 방금 끝난 결산을 기사로 낸다. 상장 전 회사는 뺀다. */
    public void publish(Player player) {
        int period = FiscalQuarter.currentPeriodIndex(player) - 1;
        Map<String, StockSpec> stocks = stockUniverseService.baseStocks(player).stream()
                .collect(Collectors.toMap(StockSpec::key, Function.identity()));
        List<Result> results = reportRepository.findByListedCompany_PlayerAndFiscalPeriodIndex(player, period).stream()
                .filter(report -> stocks.containsKey(report.getListedCompany().getStockKey()))
                .map(report -> new Result(report.getListedCompany().getStockKey(),
                        stocks.get(report.getListedCompany().getStockKey()).name(), report.getEarningsSurpriseBasisPoints()))
                .sorted(Comparator.comparingInt(Result::surprise).reversed())
                .toList();
        if (results.isEmpty()) {
            return;
        }
        List<Result> beats = results.stream().filter(result -> result.surprise() > 0).toList();
        List<Result> misses = results.reversed().stream().filter(result -> result.surprise() < 0).toList();
        List<String> facts = new ArrayList<>();
        addRow(facts, "예상 웃돈 곳", beats, BIG_NAMES);
        addRow(facts, "예상 밑돈 곳", misses, BIG_NAMES);
        var held = ownedStockRepository.findByPlayer(player).stream().filter(stock -> stock.getQuantity() > 0)
                .map(OwnedStock::getStockKey).collect(Collectors.toSet());
        addRow(facts, "내 보유 종목", results.stream().filter(result -> held.contains(result.stockKey())).toList(), HELD_NAMES);
        addPlayerCompany(player, stocks, facts);

        String quarter = FiscalQuarter.fiscalYear(period) + "년 " + FiscalQuarter.quarter(period) + "분기";
        var text = new StockMarketNewsDefinition.StockNewsVariant(
                quarter + " 실적 한눈에 · 예상 웃돈 곳 " + beats.size() + " · 밑돈 곳 " + misses.size(),
                "상장사 " + results.size() + "곳 가운데 " + beats.size() + "곳의 순이익이 예상보다 많았다.",
                "차이가 큰 순서로 세 곳씩 추렸다. 회사별 숫자는 종목 상세의 최근 4분기에 있다.");
        var definition = new StockMarketNewsDefinition("market-earnings-" + period, FAMILY, StockNewsDirection.NEUTRAL,
                StockNewsCertainty.CONFIRMED, "거래소 집계", 0, 0, 100, List.of(text, text, text));
        StockNewsArticle article = new StockNewsArticle(player, definition, text, player.getElapsedDays());
        article.endPriceImpact();
        article.showFacts(String.join("\n", facts));
        articleRepository.save(article);
    }

    private void addPlayerCompany(Player player, Map<String, StockSpec> stocks, List<String> facts) {
        StockSpec own = stocks.get(CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY);
        if (own == null) {
            return;
        }
        var quarters = financialDataService.snapshot(player, own, null).recentQuarters();
        if (!quarters.isEmpty()) {
            facts.add(StockNewsArticleView.Fact.line("내 회사", quarters.getFirst().periodText().replace(" 확정", "") + " 영업이익, 전분기 대비 "
                    + percent(quarters.getFirst().performanceBasisPoints())));
        }
    }

    private static void addRow(List<String> facts, String label, List<Result> results, int limit) {
        if (results.isEmpty()) {
            return;
        }
        String names = results.stream().limit(limit).map(result -> result.name() + " " + percent(result.surprise()))
                .collect(Collectors.joining(", "));
        facts.add(StockNewsArticleView.Fact.line(label, names + (results.size() > limit ? " 외 " + (results.size() - limit) + "곳" : "")));
    }

    private static String percent(int basisPoints) {
        return String.format(Locale.ROOT, "%+.1f%%", basisPoints / 100.0);
    }

    private record Result(String stockKey, String name, int surprise) {
    }
}
