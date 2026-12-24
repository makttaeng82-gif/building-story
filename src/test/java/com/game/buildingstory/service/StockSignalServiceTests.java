package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyEventChain;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.CompanyEventChainRepository;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StockSignalServiceTests {
    @Test
    void pendingResultWinsOverEarningsAndEarningsOverNewArticles() {
        var player = mock(Player.class);
        when(player.getElapsedDays()).thenReturn(100);
        var articles = mock(StockNewsArticleRepository.class);
        var chains = mock(CompanyEventChainRepository.class);
        var reports = mock(ListedCompanyQuarterlyReportRepository.class);
        var news = List.of(article("fresh", 95, false), article("old", 85, false),
                article("beat", 95, false), article("waiting", 85, true),
                article("detailOnly", 95, false), article("listed", 95, false));
        when(news.get(4).isDetailOnly()).thenReturn(true);
        when(news.getLast().getCategory()).thenReturn(StockNewsCategory.IPO);
        var filed = List.of(report("beat", 1_200), report("waiting", -1_500), report("asExpected", 300));
        var chain = mock(CompanyEventChain.class);
        when(chain.getStockKey()).thenReturn("chain");
        when(articles.findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
                any(), anyInt())).thenReturn(news);
        when(reports.findByListedCompany_PlayerAndPublishedElapsedDayGreaterThan(any(), anyInt())).thenReturn(filed);
        when(chains.findByPlayerAndActiveTrueOrderById(player)).thenReturn(List.of(chain));

        assertThat(new StockSignalService(articles, chains, reports).signals(player)).containsOnly(
                java.util.Map.entry("fresh", StockSignalService.NEW_NEWS),
                java.util.Map.entry("beat", StockSignalService.BEAT),
                java.util.Map.entry("waiting", StockSignalService.PENDING),
                java.util.Map.entry("chain", StockSignalService.PENDING));
    }

    private StockNewsArticle article(String key, int day, boolean awaiting) {
        var article = mock(StockNewsArticle.class);
        when(article.getStockKey()).thenReturn(key);
        when(article.getPublishedElapsedDays()).thenReturn(day);
        when(article.isAwaitingResult()).thenReturn(awaiting);
        return article;
    }

    private ListedCompanyQuarterlyReport report(String key, int surprise) {
        var company = mock(ListedCompany.class);
        when(company.getStockKey()).thenReturn(key);
        var report = mock(ListedCompanyQuarterlyReport.class);
        when(report.getListedCompany()).thenReturn(company);
        when(report.getEarningsSurpriseBasisPoints()).thenReturn(surprise);
        return report;
    }
}
