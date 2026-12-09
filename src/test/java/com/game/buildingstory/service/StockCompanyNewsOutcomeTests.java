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
            mock(StockUniverseService.class), mock(ListedCompanyRepository.class), new StockCompanyOverviewCatalog(), random);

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
    void reducedContractEndsPriorPressureAndReportsLowerPriceOutlookWithPositiveRevenueEffect() {
        var rumor = original("bytecore-growth");
        when(random.nextInt(100)).thenReturn(0, 99);
        var followUp = resolve(rumor);
        assertThat(rumor.getRemainingPriceRefreshes()).isZero();
        assertThat(followUp.getDirection()).isEqualTo(StockNewsDirection.NEGATIVE);
        assertThat(followUp.getPriceImpactBasisPoints()).isEqualTo(-45);
        assertThat(followUp.getFinancialImpactBasisPoints()).isEqualTo(300);
        verify(financial).applyCompanyNews(player, "bytecore", StockCompanyNewsOutcome.REDUCED_CONTRACT.financialEffect());

        ReflectionTestUtils.setField(followUp, "id", 1L);
        when(news.findByIdAndPlayer(1L, player)).thenReturn(Optional.of(followUp));
        var view = new StockNewsFeedService(news).article(player, 1L).orElseThrow();
        assertThat(view.resultText()).isEqualTo("축소 체결");
        assertThat(view.priceOutlookText()).contains("나올 수");
        assertThat(view.priceWindowText()).contains("1회");
        assertThat(view.financialEffectText()).contains("+3.00%p");
        followUp.consumePriceRefresh(player.getElapsedDays() + 5);
        assertThat(new StockNewsFeedService(news).article(player, 1L).orElseThrow().priceWindowText())
                .startsWith("단기 반영 종료 · 첫 반영");
    }

    @Test
    void severeIncidentPublishesRecoveryWithoutApplyingSecondFinancialEffect() {
        var rumor = original("bytecore-setback");
        when(random.nextInt(100)).thenReturn(0, 99, 99);
        var severe = resolve(rumor);
        assertThat(severe.getCompanyOutcome()).isEqualTo(StockCompanyNewsOutcome.SEVERE_INCIDENT);
        assertThat(severe.getPriceImpactBasisPoints()).isEqualTo(-250);
        assertThat(severe.getResolutionElapsedDays()).isEqualTo(player.getElapsedDays() + 15);
        assertThat(severe.isResolved()).isFalse();
        for (int day = 0; day < 15; day++) player.advanceDay();
        when(news.findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(player, player.getElapsedDays()))
                .thenReturn(List.of(severe));
        service.afterPriceUpdate(player);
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
            "9, FINANCING_PARTIAL, -115, +0.95%, +2.00%",
            "10, FINANCING_SECURED, -35, +3.95%, +4.35%",
            "64, FINANCING_SECURED, -35, +3.95%, +4.35%",
            "65, FINANCING_DEFERRED, 25, '', ''"
    })
    void financingFollowUpSeparatesPriceOutlookFromCashDebtAndInterest(int roll, StockCompanyNewsOutcome outcome,
                                                                      int price, String netCash, String debt) {
        var rumor = original("bytecore-finance");
        when(random.nextInt(100)).thenReturn(roll, 99);
        var followUp = resolve(rumor);
        assertThat(rumor.getRemainingPriceRefreshes()).isZero();
        assertThat(followUp.getCompanyOutcome()).isEqualTo(outcome);
        assertThat(followUp.getPriceImpactBasisPoints()).isEqualTo(price);
        ReflectionTestUtils.setField(followUp, "id", 1L);
        when(news.findByIdAndPlayer(1L, player)).thenReturn(Optional.of(followUp));
        var view = new StockNewsFeedService(news).article(player, 1L).orElseThrow();
        assertThat(view.resultText()).isEqualTo(outcome.label());
        assertThat(view.priceOutlookText()).contains("수 있습니다");
        assertThat(view.priceWindowText()).contains("1회");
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
    void outcomeSplitKeepsConfirmationRatesAndAverageFollowUpPricePressureClose() {
        var contract = IntStream.range(0, 100)
                .mapToObj(roll -> StockCompanyNewsOutcome.resolve(StockCompanyNewsCatalog.CONTRACT_FAMILY, roll, 70)).toList();
        var incident = IntStream.range(0, 100)
                .mapToObj(roll -> StockCompanyNewsOutcome.resolve(StockCompanyNewsCatalog.OPERATIONS_FAMILY, roll, 55)).toList();
        assertThat(contract.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.CONTRACT_CANCELLED).count()).isEqualTo(30L);
        assertThat(incident.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.INCIDENT_CLEARED).count()).isEqualTo(45L);
        assertThat(incident.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.SEVERE_INCIDENT).count()).isEqualTo(5L);
        assertThat(contract.stream().mapToInt(StockCompanyNewsOutcome::priceImpactBasisPoints).sum()).isEqualTo(3_500);
        assertThat(incident.stream().mapToInt(StockCompanyNewsOutcome::priceImpactBasisPoints).sum()).isEqualTo(-1_000);
    }

    @Test
    void financingSplitKeepsAveragePriceAndFinancialEffectsCloseToPreviousPolicy() {
        var financing = IntStream.range(0, 100)
                .mapToObj(roll -> StockCompanyNewsOutcome.resolve(StockCompanyNewsCatalog.FINANCING_FAMILY, roll, 65))
                .toList();
        assertThat(financing.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.FINANCING_PARTIAL).count())
                .isEqualTo(10L);
        assertThat(financing.stream().filter(outcome -> outcome == StockCompanyNewsOutcome.FINANCING_DEFERRED).count())
                .isEqualTo(35L);
        assertThat(financing.stream().mapToInt(StockCompanyNewsOutcome::priceImpactBasisPoints).sum()).isEqualTo(-2_200);
        assertThat(financing.stream().map(StockCompanyNewsOutcome::financialEffect)
                .mapToInt(StockCompanyFinancialEffect::debtFinancingBasisPoints).sum()).isEqualTo(25_925);
        assertThat(financing.stream().map(StockCompanyNewsOutcome::financialEffect)
                .mapToInt(StockCompanyFinancialEffect::immediateCashImpactBasisPoints).sum()).isEqualTo(-3_250);
    }

    private StockNewsArticle original(String key) {
        var definition = catalog.all().stream().filter(event -> event.key().equals(key)).findFirst().orElseThrow();
        return new StockNewsArticle(player, definition, definition.variants().getFirst(), player.getElapsedDays());
    }

    private StockNewsArticle resolve(StockNewsArticle original) {
        when(news.findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(player, player.getElapsedDays()))
                .thenReturn(List.of(original));
        service.afterPriceUpdate(player);
        var article = org.mockito.ArgumentCaptor.forClass(StockNewsArticle.class);
        verify(news).save(article.capture());
        return article.getValue();
    }
}
