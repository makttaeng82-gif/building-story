package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class StockCompanyNewsOutcomeTests {
    private final Player player = new Player("company-news-outcomes", "hash");
    private final StockCompanyNewsCatalog catalog = new StockCompanyNewsCatalog(new StockCatalog());
    private final StockNewsArticleRepository news = mock(StockNewsArticleRepository.class);
    private final ListedCompanyFinancialService financial = mock(ListedCompanyFinancialService.class);
    private final Random random = mock(Random.class);
    private final StockCompanyNewsService service = new StockCompanyNewsService(catalog, news, financial,
            mock(StockUniverseService.class), mock(ListedCompanyRepository.class), new StockCompanyOverviewCatalog(),
            mock(CompanyStandingService.class), random);

    @Test
    void retiredDefinitionsAreOnlyAvailableForSavedArticles() {
        assertThat(catalog.publishable()).hasSize(227);
        for (String suffix : List.of("finance", "share-buyback", "activist-fund", "policy-subsidy")) {
            String key = "bytecore-" + suffix;
            assertThat(catalog.all()).anyMatch(definition -> definition.key().equals(key));
            assertThatThrownBy(() -> service.publish(player, key, 0)).isInstanceOf(IllegalArgumentException.class);
        }
        verifyNoMoreInteractions(news, financial);
    }

    @Test
    void reducedContractSettlesToFortyPercentOfTheFullMoveWithPositiveRevenueEffect() {
        var rumor = original("bytecore-growth");
        when(random.nextInt(100)).thenReturn(0, 99);
        var followUp = resolve(rumor);
        assertThat(rumor.getRemainingPriceRefreshes()).isZero();
        assertThat(followUp.getDirection()).isEqualTo(StockNewsDirection.NEGATIVE);
        assertThat(rumor.getPriceImpactBasisPoints() + followUp.getPriceImpactBasisPoints()).isEqualTo(full("bytecore-growth") * 40 / 100);
        assertThat(followUp.getFinancialImpactBasisPoints()).isEqualTo(300);
        verify(financial).applyCompanyNews(player, "bytecore", StockCompanyNewsOutcome.REDUCED_CONTRACT.financialEffect());

        ReflectionTestUtils.setField(followUp, "id", 1L);
        when(news.findByIdAndPlayer(1L, player)).thenReturn(Optional.of(followUp));
        var view = new StockNewsFeedService(news).article(player, 1L).orElseThrow();
        assertThat(view.resultText()).isEqualTo("축소 체결");
        assertThat(view.priceWindowText()).isEqualTo("다음 봉에 반영");
        assertThat(view.financialEffectText()).contains("+3.00%p");
        followUp.consumePriceRefresh(player.getElapsedDays() + 5);
        assertThat(new StockNewsFeedService(news).article(player, 1L).orElseThrow().priceWindowText())
                .endsWith("봉에 반영").doesNotStartWith("다음");
    }

    @Test
    void severeIncidentPublishesRecoveryWithoutApplyingSecondFinancialEffect() {
        var rumor = original("bytecore-setback");
        when(random.nextInt(100)).thenReturn(0, 99, 99);
        var severe = resolve(rumor);
        assertThat(severe.getCompanyOutcome()).isEqualTo(StockCompanyNewsOutcome.SEVERE_INCIDENT);
        assertThat(rumor.getPriceImpactBasisPoints() + severe.getPriceImpactBasisPoints()).isEqualTo(full("bytecore-setback") * 150 / 100);
        assertThat(severe.getResolutionElapsedDays()).isEqualTo(player.getElapsedDays() + 15);
        assertThat(severe.isResolved()).isFalse();
        for (int day = 0; day < 15; day++) player.advanceDay();
        when(news.findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(player, player.getElapsedDays()))
                .thenReturn(List.of(severe));
        service.publishDueNews(player);
        var articles = org.mockito.ArgumentCaptor.forClass(StockNewsArticle.class);
        verify(news, times(2)).save(articles.capture());
        var recovery = articles.getAllValues().getLast();
        assertThat(recovery.getCompanyOutcome()).isEqualTo(StockCompanyNewsOutcome.OPERATIONS_RECOVERED);
        assertThat(recovery.getRemainingPriceRefreshes()).isZero();
        assertThat(severe.isResolved()).isTrue();
        verify(financial).applyCompanyNews(player, "bytecore", StockCompanyNewsOutcome.SEVERE_INCIDENT.financialEffect());
        verifyNoMoreInteractions(financial);
    }

    @ParameterizedTest
    @CsvSource({
            "9, FINANCING_PARTIAL, 100, +0.95%, +2.00%",
            "10, FINANCING_SECURED, 25, +3.95%, +4.35%",
            "64, FINANCING_SECURED, 25, +3.95%, +4.35%",
            "65, FINANCING_DEFERRED, 0, '', ''"
    })
    void financingFollowUpSeparatesPriceOutlookFromCashDebtAndInterest(int roll, StockCompanyNewsOutcome outcome,
                                                                      int fullSharePercent, String netCash, String debt) {
        var rumor = original("bytecore-finance");
        when(random.nextInt(100)).thenReturn(roll, 99);
        var followUp = resolve(rumor);
        assertThat(rumor.getRemainingPriceRefreshes()).isZero();
        assertThat(followUp.getCompanyOutcome()).isEqualTo(outcome);
        assertThat(rumor.getPriceImpactBasisPoints() + followUp.getPriceImpactBasisPoints())
                .isEqualTo(full("bytecore-finance") * fullSharePercent / 100);
        ReflectionTestUtils.setField(followUp, "id", 1L);
        when(news.findByIdAndPlayer(1L, player)).thenReturn(Optional.of(followUp));
        var view = new StockNewsFeedService(news).article(player, 1L).orElseThrow();
        assertThat(view.resultText()).isEqualTo(outcome.label());
        assertThat(view.priceWindowText()).contains("반영");
        if (outcome == StockCompanyNewsOutcome.FINANCING_DEFERRED) {
            assertThat(view.financialEffectText()).isEqualTo("추가 재무 반영 없음");
        } else {
            verify(financial).applyCompanyNews(player, "bytecore", outcome.financialEffect());
            assertThat(view.financialEffectText()).contains("현금 " + netCash, "부채 " + debt,
                    "다음 결산부터 추가 이자", "신규 차입금의 분기 1%");
        }
        verifyNoMoreInteractions(financial);
    }

    @Test
    void openingMoveMatchesTheAverageOutcomeSoTheConclusionIsNotPredictable() {
        var contract = IntStream.range(0, 100)
                .mapToObj(roll -> StockCompanyNewsOutcome.resolve(StockCompanyNewsCatalog.CONTRACT_FAMILY, roll, 70)).toList();
        var incident = IntStream.range(0, 100)
                .mapToObj(roll -> StockCompanyNewsOutcome.resolve(StockCompanyNewsCatalog.OPERATIONS_FAMILY, roll, 55)).toList();
        assertThat(contract.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.CONTRACT_CANCELLED).count()).isEqualTo(30L);
        assertThat(incident.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.INCIDENT_CLEARED).count()).isEqualTo(45L);
        assertThat(incident.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.SEVERE_INCIDENT).count()).isEqualTo(5L);
        assertThat(StockCompanyNewsOutcome.expectedSharePercent(StockCompanyNewsCatalog.CONTRACT_FAMILY, 70))
                .isEqualTo((int) contract.stream().mapToInt(StockCompanyNewsOutcome::fullImpactSharePercent).average().orElseThrow());
        assertThat(StockCompanyNewsOutcome.expectedSharePercent(StockCompanyNewsCatalog.OPERATIONS_FAMILY, 55))
                .isEqualTo((int) incident.stream().mapToInt(StockCompanyNewsOutcome::fullImpactSharePercent).average().orElseThrow());
    }

    @Test
    void financingSplitKeepsFinancialEffectsCloseToPreviousPolicy() {
        var financing = IntStream.range(0, 100)
                .mapToObj(roll -> StockCompanyNewsOutcome.resolve(StockCompanyNewsCatalog.FINANCING_FAMILY, roll, 65))
                .toList();
        assertThat(financing.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.FINANCING_PARTIAL).count())
                .isEqualTo(10L);
        assertThat(financing.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.FINANCING_DEFERRED).count())
                .isEqualTo(35L);
        assertThat(financing.stream().map(StockCompanyNewsOutcome::financialEffect)
                .mapToInt(StockCompanyFinancialEffect::debtFinancingBasisPoints).sum()).isEqualTo(25_925);
        assertThat(financing.stream().map(StockCompanyNewsOutcome::financialEffect)
                .mapToInt(StockCompanyFinancialEffect::immediateCashImpactBasisPoints).sum()).isEqualTo(-3_250);
    }

    private int full(String key) {
        return catalog.all().stream().filter(event -> event.key().equals(key)).findFirst().orElseThrow().fullImpactBasisPoints();
    }

    private StockNewsArticle original(String key) {
        var definition = catalog.all().stream().filter(event -> event.key().equals(key)).findFirst().orElseThrow();
        return new StockNewsArticle(player, definition, definition.variants().getFirst(), player.getElapsedDays());
    }

    private StockNewsArticle resolve(StockNewsArticle original) {
        when(news.findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(player, player.getElapsedDays()))
                .thenReturn(List.of(original));
        service.publishDueNews(player);
        var article = org.mockito.ArgumentCaptor.forClass(StockNewsArticle.class);
        verify(news).save(article.capture());
        return article.getValue();
    }
}
