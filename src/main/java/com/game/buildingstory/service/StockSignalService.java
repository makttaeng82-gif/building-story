package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyEventChain;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.CompanyEventChainRepository;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/** 종목 목록에 붙일 짧은 표시를 고른다. 방향을 알려주지 않고 살펴볼 이유만 알린다. */
@Service
@Transactional(readOnly = true)
public class StockSignalService {
    static final String PENDING = "결과 대기";
    static final String BEAT = "예상 상회";
    static final String MISS = "예상 하회";
    static final String NEW_NEWS = "새 소식";
    static final int NEW_NEWS_DAYS = 10;
    static final int EARNINGS_DAYS = 20;
    static final int SURPRISE_BASIS_POINTS = 1_000;
    private static final int LONGEST_RESOLUTION_DAYS = 30;

    private final StockNewsArticleRepository articleRepository;
    private final CompanyEventChainRepository chainRepository;
    private final ListedCompanyQuarterlyReportRepository reportRepository;

    public StockSignalService(StockNewsArticleRepository articleRepository, CompanyEventChainRepository chainRepository,
                              ListedCompanyQuarterlyReportRepository reportRepository) {
        this.articleRepository = articleRepository;
        this.chainRepository = chainRepository;
        this.reportRepository = reportRepository;
    }

    /** 뒤에 넣는 표시가 앞의 표시를 덮는다: 새 소식 → 실적 → 결과 대기. 상장 기사는 NEW 표시가 알리므로, 종목 상세에만 남는 기사는 뉴스에 없으므로 뺀다. */
    public Map<String, String> signals(Player player) {
        int today = player.getElapsedDays();
        var signals = new HashMap<String, String>();
        var articles = articleRepository.findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
                player, today - LONGEST_RESOLUTION_DAYS).stream().filter(article -> article.getStockKey() != null && article.getCategory() != StockNewsCategory.IPO
                        && !article.isDetailOnly()).toList();
        articles.stream().filter(article -> today - article.getPublishedElapsedDays() < NEW_NEWS_DAYS)
                .forEach(article -> signals.put(article.getStockKey(), NEW_NEWS));
        reportRepository.findByListedCompany_PlayerAndPublishedElapsedDayGreaterThan(player, today - EARNINGS_DAYS).stream()
                .filter(report -> !report.isBaselineHistory()
                        && Math.abs(report.getEarningsSurpriseBasisPoints()) >= SURPRISE_BASIS_POINTS)
                .forEach(report -> signals.put(report.getListedCompany().getStockKey(),
                        report.getEarningsSurpriseBasisPoints() > 0 ? BEAT : MISS));
        articles.stream().filter(StockNewsArticle::isAwaitingResult)
                .forEach(article -> signals.put(article.getStockKey(), PENDING));
        chainRepository.findByPlayerAndActiveTrueOrderById(player).stream().map(CompanyEventChain::getStockKey)
                .forEach(key -> signals.put(key, PENDING));
        return signals;
    }
}
