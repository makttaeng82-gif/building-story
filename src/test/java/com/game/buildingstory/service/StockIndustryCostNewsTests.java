package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StockIndustryCostNewsTests {
    @Test
    void genericFollowUpStopsThePriorPressureAndLeavesRevenueSeparate() {
        var player = new Player("industry-followup", "hash");
        var catalog = new StockIndustryNewsCatalog();
        var definition = catalog.all().stream().filter(event -> event.key().equals("it-data-center"))
                .findFirst().orElseThrow();
        var confirmedReview = new StockNewsArticle(player, definition, definition.variants().getFirst(), 6);
        confirmedReview.consumePriceRefresh(6);
        var followUp = StockNewsArticle.followUp(player, confirmedReview, true, definition.fullImpactBasisPoints());
        assertThat(confirmedReview.getRemainingPriceRefreshes()).isZero();
        assertThat(confirmedReview.getFirstPriceAppliedElapsedDay()).isEqualTo(6);
        assertThat(confirmedReview.getPriceImpactBasisPoints() + followUp.getPriceImpactBasisPoints()).isEqualTo(definition.fullImpactBasisPoints());
        assertThat(followUp.getFinancialImpactBasisPoints()).isEqualTo(240);

        var deniedReview = new StockNewsArticle(player, definition, definition.variants().getFirst(), 6);
        deniedReview.consumePriceRefresh(6);
        var denial = StockNewsArticle.followUp(player, deniedReview, false, definition.fullImpactBasisPoints());
        assertThat(deniedReview.getRemainingPriceRefreshes()).isZero();
        assertThat(deniedReview.getPriceImpactBasisPoints() + denial.getPriceImpactBasisPoints()).isZero();
        assertThat(denial.getFinancialImpactBasisPoints()).isZero();
    }

    @Test
    void reviewSpanningAQuarterBoundaryDoesNotScheduleRetroactiveCosts() {
        var player = new Player("late-industry-cost", "hash");
        while (player.getMonth() != 3 || player.getDay() != 30) player.advanceDay();
        var articles = mock(StockNewsArticleRepository.class);
        when(articles.save(any(StockNewsArticle.class))).thenAnswer(call -> call.getArgument(0));
        var random = mock(Random.class);
        when(random.nextInt(1, 4)).thenReturn(1);
        var service = new StockIndustryNewsService(new StockIndustryNewsCatalog(), articles,
                mock(ListedCompanyFinancialService.class), random);
        var review = service.publish(player, "manufacturing-import-parts-tariff", 0);
        assertThat(review.getIndustryCostPeriod()).isEqualTo(2);
        assertThat(review.getSecondParagraph()).contains("1년 3분기 적용 검토 (7월 1일 시작)");
    }

    @ParameterizedTest
    @CsvSource({
            "manufacturing-import-parts-tariff, 10, 40, -40",
            "manufacturing-import-parts-tariff, 10, 65, -65",
            "manufacturing-import-parts-tariff, 10, 50, -50",
            "manufacturing-import-parts-tariff, 90, , 0",
            "food-ingredient-sourcing, 10, -50, 50"
    })
    void openingAndConclusionTogetherMoveThePriceByTheActualCost(String key, int roll, Integer cost, int totalMove) {
        var player = new Player("industry-cost", "hash");
        var articles = mock(StockNewsArticleRepository.class);
        var financial = mock(ListedCompanyFinancialService.class);
        var random = mock(Random.class);
        var service = new StockIndustryNewsService(new StockIndustryNewsCatalog(), articles, financial, random);
        var saved = new java.util.ArrayList<StockNewsArticle>();
        when(articles.save(any(StockNewsArticle.class))).thenAnswer(call -> {
            StockNewsArticle article = call.getArgument(0);
            ReflectionTestUtils.setField(article, "id", (long) saved.size() + 1);
            saved.add(article);
            return article;
        });
        when(random.nextInt(1, 4)).thenReturn(1);
        var review = service.publish(player, key, 0);
        assertThat(review.getIndustryCostPeriod()).isEqualTo(1);
        assertThat(review.getIndustryCostBasisPoints()).isNull();
        assertThat(review.getSecondParagraph()).contains("1년 2분기 적용 검토", "중간값");
        when(articles.findByIdAndPlayer(1L, player)).thenReturn(Optional.of(review));
        assertThat(new StockNewsFeedService(articles).article(player, 1L).orElseThrow().financialEffectText())
                .contains("실제 매출원가 반영 없음");

        for (int day = 0; day < 5; day++) player.advanceDay();
        when(random.nextInt(100)).thenReturn(roll, 99);
        if (cost != null) {
            if (key.startsWith("food")) when(random.nextInt(-60, -19)).thenReturn(cost);
            else when(random.nextInt(30, 71)).thenReturn(cost);
        }
        when(articles.findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(player, player.getElapsedDays()))
                .thenReturn(List.of(review));
        service.publishDueNews(player);
        var result = saved.getLast();
        assertThat(saved).hasSize(2);
        assertThat(review.getRemainingPriceRefreshes()).isZero();
        assertThat(review.getPriceImpactBasisPoints() + result.getPriceImpactBasisPoints()).isEqualTo(totalMove);
        assertThat(result.getIndustryCostBasisPoints()).isEqualTo(cost);
        assertThat(result.getFirstParagraph()).contains("직전 예상 매출원가율", cost == null ? "미시행" : "확정");
        verifyNoInteractions(financial);
    }
}
