package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StockCompanyNewsCatalogTests {
    private final StockCompanyNewsCatalog catalog = new StockCompanyNewsCatalog(new StockCatalog());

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
