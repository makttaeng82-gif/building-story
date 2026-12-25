package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StockCompanyNewsCatalogTests {
    private final StockCompanyNewsCatalog catalog = new StockCompanyNewsCatalog(new StockCatalog());

    @Test
    void ownerRiskAppliesNegativePressureAndCanBeConfirmedOrDenied() {
        var definition = catalog.all().stream().filter(event -> event.key().equals("bytecore-owner-risk"))
                .findFirst().orElseThrow();
        var player = new Player("owner-risk", "hash");
        var original = new StockNewsArticle(player, definition, definition.variants().getFirst(), 6);

        assertThat(definition.certainty()).isEqualTo(StockNewsCertainty.RUMOR);
        assertThat(definition.confirmationChancePercent()).isEqualTo(50);
        assertThat(definition.financialEffect()).isEqualTo(new StockCompanyFinancialEffect(-180, 90, -120, 0));
        assertThat(original.getPriceImpactBasisPoints()).isEqualTo(definition.openingImpactBasisPoints()).isNegative();
        assertThat(original.getRemainingPriceRefreshes()).isEqualTo(1);
        var confirmed = StockNewsArticle.followUp(player, original, true, definition.fullImpactBasisPoints());
        var denied = StockNewsArticle.followUp(player, original, false, definition.fullImpactBasisPoints());
        assertThat(original.getPriceImpactBasisPoints() + confirmed.getPriceImpactBasisPoints()).isEqualTo(-600);
        assertThat(original.getPriceImpactBasisPoints() + denied.getPriceImpactBasisPoints()).isZero();
        assertThat(confirmed.getRemainingPriceRefreshes()).isEqualTo(1);
        assertThat(denied.getRemainingPriceRefreshes()).isEqualTo(1);
        assertThat(denied.getFinancialImpactBasisPoints()).isZero();
    }

    @Test
    void newlyListedCompaniesUseTheirOwnEvents() {
        assertThat(catalog.all().stream()
                .filter(event -> event.stockKey().equals("corevision"))
                .flatMap(event -> event.variants().stream())
                .map(StockCompanyNewsDefinition.StockNewsVariant::title))
                .anyMatch(title -> title.contains("산업안전"));
        assertThat(catalog.all().stream()
                .filter(event -> event.stockKey().equals("auroralabs"))
                .flatMap(event -> event.variants().stream())
                .map(StockCompanyNewsDefinition.StockNewsVariant::title))
                .anyMatch(title -> title.contains("미디어"));
    }

    @Test
    void catalogContainsAtLeastSixDistinctEventsPerCompanyAndThreeVariantsPerEvent() {
        assertThat(catalog.all()).hasSize(351);
        assertThat(catalog.all()).extracting(StockCompanyNewsDefinition::key).doesNotHaveDuplicates();
        assertThat(catalog.all()).allSatisfy(definition -> {
            assertThat(definition.variants()).hasSize(3);
            assertThat(definition.variants())
                    .extracting(StockCompanyNewsDefinition.StockNewsVariant::title)
                    .doesNotHaveDuplicates();
        });
        assertThat(catalog.all().stream().map(StockCompanyNewsDefinition::stockKey).distinct()).hasSize(31);
        catalog.all().stream().map(StockCompanyNewsDefinition::stockKey).distinct().forEach(stockKey ->
                assertThat(catalog.all().stream().filter(event -> event.stockKey().equals(stockKey)).count())
                        .isGreaterThanOrEqualTo(11)
        );
    }
}
