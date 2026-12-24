package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** 기사만 보고 따라 사서는 평균적으로 이득이 없어야 한다. */
class PricedStockNewsTests {
    private final List<StockCompanyNewsDefinition> company =
            new StockCompanyNewsCatalog(new StockCatalog()).all();

    @Test
    void confirmedNewsMovesAllAtOnceAndUncertainNewsMovesByItsExpectedOutcome() {
        Stream.of(company, new StockIndustryNewsCatalog().all(), new StockMarketNewsCatalog().all())
                .flatMap(List::stream).map(PricedStockNews.class::cast).forEach(news -> {
                    if (news.certainty() == StockNewsCertainty.CONFIRMED) {
                        assertThat(news.openingImpactBasisPoints()).isEqualTo(news.fullImpactBasisPoints());
                    } else {
                        assertThat(news.openingImpactBasisPoints() * (long) news.fullImpactBasisPoints()).isNotNegative();
                    }
                });
    }

    @Test
    void averageConclusionAfterUncertainCompanyNewsIsNearZero() {
        company.stream().filter(news -> news.certainty() != StockNewsCertainty.CONFIRMED)
                .filter(news -> !StockCompanyNewsCatalog.OWNER_RISK_FAMILY.equals(news.family()))
                .forEach(news -> {
                    double average = IntStream.range(0, 100).map(roll -> {
                        var outcome = StockCompanyNewsOutcome.resolve(news.family(), roll, news.confirmationChancePercent());
                        int share = outcome != null ? outcome.fullImpactSharePercent()
                                : roll < news.confirmationChancePercent() ? 100 : 0;
                        return news.fullImpactBasisPoints() * share / 100 - news.openingImpactBasisPoints();
                    }).average().orElseThrow();
                    assertThat(average).as(news.key()).isBetween(-5.0, 5.0);
                });
    }

    @Test
    void articlesDoNotTellTheReaderWhereThePriceIsGoing() {
        Stream.concat(company.stream().flatMap(news -> news.variants().stream())
                                .flatMap(text -> Stream.of(text.title(), text.firstParagraph(), text.secondParagraph())),
                        new StockMarketNewsCatalog().all().stream().flatMap(news -> news.variants().stream())
                                .flatMap(text -> Stream.of(text.title(), text.firstParagraph(), text.secondParagraph())))
                .filter(java.util.Objects::nonNull)
                .forEach(text -> assertThat(text).doesNotContain("주가 상승", "주가 하락", "매수세", "매도세"));
    }
}
