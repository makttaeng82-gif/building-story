package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StockMarketNewsCatalogTests {
    private final StockMarketNewsCatalog catalog = new StockMarketNewsCatalog();

    @Test
    void catalogContainsEighteenEventsWithThreeVariants() {
        assertThat(catalog.all()).hasSize(18);
        assertThat(catalog.all()).extracting(StockMarketNewsDefinition::key).doesNotHaveDuplicates();
        assertThat(catalog.all()).allSatisfy(event ->
                assertThat(event.variants()).hasSize(3)
        );
    }
}
