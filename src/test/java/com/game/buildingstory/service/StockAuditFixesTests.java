package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyEventChain;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.NpcCompanyListing;
import com.game.buildingstory.domain.NpcCompanyListingStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockMarketIndexHistory;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.CompanyEventChainRepository;
import com.game.buildingstory.repo.NpcCompanyListingRepository;
import com.game.buildingstory.repo.StockMarketIndexHistoryRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StockAuditFixesTests {

    @Test
    void economicIndicatorsUsesProperKoreanParticleForFlatInvestment() {
        var flat = new EconomicIndicators(1, -1, 0).news(4).variants().getFirst();
        assertThat(flat.firstParagraph()).contains("보합으로 집계됐다").doesNotContain("보합로");

        var up = new EconomicIndicators(0, 0, 1).news(4).variants().getFirst();
        assertThat(up.firstParagraph()).contains("증가로 집계됐다");
    }

    @Test
    void confirmedNewsIncludesRealizedMoveInSingleBatchWhileUnconfirmedOmitsIt() {
        Player player = new Player("feed-realized-move", "hash");
        for (int i = 0; i < 10; i++) player.advanceDay();
        StockCatalog catalog = new StockCatalog();
        StockSpec bytecore = catalog.find("bytecore").orElseThrow();

        StockNewsArticle confirmedCompany = new StockNewsArticle(
                player, "c-1", "경영결정", "IT", bytecore.key(), bytecore.name(),
                StockNewsDirection.POSITIVE, "회사 공시", "바이트코어 증설", "본문", "", 200, 1);
        ReflectionTestUtils.setField(confirmedCompany, "id", 1L);
        confirmedCompany.consumePriceRefresh(10);

        StockCompanyNewsDefinition unconfirmedDef = new StockCompanyNewsCatalog(catalog).all().stream()
                .filter(d -> d.certainty() != StockNewsCertainty.CONFIRMED && d.stockKey().equals("bytecore"))
                .findFirst().orElseThrow();
        StockNewsArticle unconfirmedCompany = new StockNewsArticle(player, unconfirmedDef, unconfirmedDef.variants().getFirst(), 20);
        ReflectionTestUtils.setField(unconfirmedCompany, "id", 2L);
        unconfirmedCompany.consumePriceRefresh(10);

        StockMarketNewsDefinition marketDef = new StockMarketNewsCatalog().all().stream()
                .filter(d -> d.certainty() == StockNewsCertainty.CONFIRMED).findFirst().orElseThrow();
        StockNewsArticle confirmedMarket = new StockNewsArticle(player, marketDef, marketDef.variants().getFirst(), 10);
        ReflectionTestUtils.setField(confirmedMarket, "id", 3L);
        confirmedMarket.consumePriceRefresh(10);

        StockNewsArticle digest = new StockNewsArticle(
                player,
                new StockMarketNewsDefinition("market-earnings-1", EarningsDigestService.FAMILY, StockNewsDirection.NEUTRAL,
                        StockNewsCertainty.CONFIRMED, "거래소 집계", 0, 0, 100,
                        List.of(new StockMarketNewsDefinition.StockNewsVariant("1년 1분기 실적 한눈에 · 크게 웃돈 곳 1 · 크게 밑돈 곳 0", "본문", ""),
                                new StockMarketNewsDefinition.StockNewsVariant("t", "b", ""),
                                new StockMarketNewsDefinition.StockNewsVariant("t", "b", ""))),
                new StockMarketNewsDefinition.StockNewsVariant("1년 1분기 실적 한눈에 · 크게 웃돈 곳 1 · 크게 밑돈 곳 0", "본문", ""),
                10);
        ReflectionTestUtils.setField(digest, "id", 4L);
        digest.endPriceImpact();
        digest.showFacts(StockNewsArticleView.Fact.line("예상 웃돈 곳", "바이트코어 +18.6%, 미등록사 +11.0%, 네온소프트 +12.0% 외 3곳"));

        StockNewsArticleRepository articleRepo = mock(StockNewsArticleRepository.class);
        StockPriceHistoryRepository priceRepo = mock(StockPriceHistoryRepository.class);
        StockMarketIndexHistoryRepository indexRepo = mock(StockMarketIndexHistoryRepository.class);
        when(articleRepo.latestFeed(eq(player), any(PageRequest.class)))
                .thenReturn(List.of(confirmedCompany, unconfirmedCompany, confirmedMarket, digest));
        StockPriceHistory candle = new StockPriceHistory(player, "bytecore", 100_000, 105_000, 99_000, 104_500, 100);
        ReflectionTestUtils.setField(candle, "elapsedDays", 10);
        when(priceRepo.findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(eq(player), eq(List.of(10))))
                .thenReturn(List.of(candle));
        when(indexRepo.findByPlayerAndElapsedDaysBetweenOrderByElapsedDaysAscIdAsc(player, 10, 10))
                .thenReturn(List.of(new StockMarketIndexHistory(player, 1, 10, 10, 101_200, 120)));

        StockNewsFeedService feedService = new StockNewsFeedService(articleRepo, priceRepo, indexRepo, catalog);
        List<StockNewsArticleView> views = feedService.latestArticles(player);

        assertThat(views.get(0).priceWindowText()).contains("봉에 반영 · 실제 +4.5%");
        assertThat(views.get(1).priceWindowText()).endsWith("봉에 반영").doesNotContain("실제");
        assertThat(views.get(2).priceWindowText()).contains("봉에 반영 · 종합지수 +1.2%");
        assertThat(views.get(3).facts()).hasSize(1);
        assertThat(views.get(3).facts().getFirst().links())
                .extracting(StockNewsArticleView.Fact.Link::text, StockNewsArticleView.Fact.Link::stockKey)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("바이트코어 +18.6%", "bytecore"),
                        org.assertj.core.groups.Tuple.tuple(", ", null),
                        org.assertj.core.groups.Tuple.tuple("미등록사 +11.0%", null),
                        org.assertj.core.groups.Tuple.tuple(", ", null),
                        org.assertj.core.groups.Tuple.tuple("네온소프트 +12.0%", "neonsoft"),
                        org.assertj.core.groups.Tuple.tuple(" 외 3곳", null)
                );

        verify(priceRepo, times(1)).findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(eq(player), any());
        verify(indexRepo, times(1)).findByPlayerAndElapsedDaysBetweenOrderByElapsedDaysAscIdAsc(eq(player), anyInt(), anyInt());
    }

    @Test
    void ownerChainClosesAtStageTwoAndQuietlyClosesLegacyStageTwoChains() {
        Player player = new Player("owner-two-stage", "hash");
        StockCatalog catalog = new StockCatalog();
        StockSpec bytecore = catalog.find("bytecore").orElseThrow();
        CompanyEventChainRepository chainRepo = mock(CompanyEventChainRepository.class);
        StockNewsArticleRepository articleRepo = mock(StockNewsArticleRepository.class);
        StockUniverseService universe = mock(StockUniverseService.class);
        StockCompanyNewsService newsService = mock(StockCompanyNewsService.class);
        CompanyEventChainCatalog chainCatalog = new CompanyEventChainCatalog();
        CompanyEventChainService service = new CompanyEventChainService(
                chainRepo, articleRepo, universe, newsService, chainCatalog, new CompanySpecialEventCatalog());

        // 1) New OWNER chain closes immediately after stage 2 confirmation
        CompanyEventChain fresh = new CompanyEventChain(player, "bytecore", "OWNER", 1, 1);
        when(universe.baseStocks(player)).thenReturn(List.of(bytecore));
        when(chainRepo.findByPlayerAndActiveTrueOrderById(player)).thenReturn(List.of(fresh));
        when(newsService.plannedConclusion(eq(player), any())).thenReturn(Optional.of(true));

        service.advanceDue(player);

        assertThat(fresh.getStage()).isEqualTo(2);
        assertThat(fresh.isActive()).isFalse();
        verify(newsService, times(1)).resolveOwnerRiskChain(eq(player), any(), any());

        // 2) Legacy saved OWNER chain already at stage 2 closes quietly without publishing stage 3
        CompanyEventChain legacy = new CompanyEventChain(player, "bytecore", "OWNER", 99, 1);
        legacy.advance(2, 99);
        when(chainRepo.findByPlayerAndStockKeyAndActiveTrue(player, "bytecore")).thenReturn(Optional.of(legacy));
        assertThat(service.stageText(player, "bytecore")).isNull();

        when(chainRepo.findByPlayerAndActiveTrueOrderById(player)).thenReturn(List.of(legacy));
        service.advanceDue(player);

        assertThat(legacy.isActive()).isFalse();
        verify(newsService, never()).publishChainStage(eq(player), any());
    }

    @Test
    void unchangedDebtPercentIsOmittedWithoutLeadingSeparator() {
        CompanyDecisionService service = new CompanyDecisionService(
                null, null, null, null, null, null, null, null, null, null, new com.game.buildingstory.web.MoneyText());
        Player player = new Player("debt-text", "hash");
        ListedCompany company = new ListedCompany(player, "bytecore", 100, 60, 20, 20, 0, 0);
        ReflectionTestUtils.setField(company, "cash", 500_000_000_000L);
        ReflectionTestUtils.setField(company, "debt", 400_000_000_000L);
        ReflectionTestUtils.setField(company, "netAssets", 1_500_000_000_000L);
        int sameDebt = company.debtPercent();

        String text = ReflectionTestUtils.invokeMethod(service, "balanceChanges", sameDebt, 600_000_000_000L, company);
        assertThat(text).startsWith("현금 ").doesNotContain("부채비율").doesNotStartWith(" · ");
    }

    @Test
    void npcIpoReviewDelayUsesInjectedRandomAndNeverRerollsOncePostponed() {
        Player player = new Player("ipo-random-delay", "hash");
        for (int i = 0; i < 150; i++) player.advanceDay();
        NpcCompanyListing listing = new NpcCompanyListing(player, "corevision", 180);
        listing.advanceTo(NpcCompanyListingStage.ANNOUNCED);
        listing.advanceTo(NpcCompanyListingStage.INFORMATION_PUBLISHED);

        NpcCompanyListingRepository listingRepo = mock(NpcCompanyListingRepository.class);
        StockNewsArticleRepository newsRepo = mock(StockNewsArticleRepository.class);
        when(listingRepo.findByPlayerOrderByTargetElapsedDayAsc(player)).thenReturn(List.of(listing));

        // Roll < 5 triggers 180-day postponement once; subsequent review returns 0 regardless of roll
        Random postponeRandom = mock(Random.class);
        when(postponeRandom.nextInt(100)).thenReturn(3);
        NpcCompanyListingService service = new NpcCompanyListingService(
                new NpcIpoCandidateCatalog(), new StockCatalog(), listingRepo, null, null, null, null, newsRepo,
                null, null, null, new NpcIpoFirstCandleModel(), null, null, postponeRandom);

        ReflectionTestUtils.invokeMethod(service, "review", player, listing);
        assertThat(listing.getPostponementCount()).isEqualTo(1);
        assertThat(listing.getTargetElapsedDay()).isEqualTo(360);
        assertThat(listing.getStage()).isEqualTo(NpcCompanyListingStage.INFORMATION_PUBLISHED);

        // Next review after postponement must approve without re-rolling postponement
        ReflectionTestUtils.invokeMethod(service, "review", player, listing);
        assertThat(listing.getStage()).isEqualTo(NpcCompanyListingStage.REVIEWED);
        verify(postponeRandom, times(1)).nextInt(100);
    }
}
