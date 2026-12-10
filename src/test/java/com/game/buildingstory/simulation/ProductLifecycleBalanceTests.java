package com.game.buildingstory.simulation;

import com.game.buildingstory.service.StockCatalog;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class ProductLifecycleBalanceTests {
    @Test
    void meanAdjustmentAcrossManySeeds() throws Exception {
        var stocks = new StockCatalog().all();
        int seeds = 100;
        int updates = 20 * 73;
        double sum = 0;
        int count = 0;
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int seed = 0; seed < seeds; seed++) {
            Random random = new Random(seed);
            for (var stock : stocks) {
                var process = new ProductLifecycleProcess(stock.key(), random);
                for (int update = 1; update <= updates; update++) {
                    process.advance(update);
                }
                int adjustment = process.adjustmentBasisPoints();
                sum += adjustment;
                count++;
                min = Math.min(min, adjustment);
                max = Math.max(max, adjustment);
            }
        }
        double mean = sum / count;
        String report = "# Product lifecycle adjustment (100 seeds × 20y)\n\n"
                + "- samples: " + count + "\n"
                + "- mean: " + String.format(java.util.Locale.ROOT, "%.1fbp", mean) + "\n"
                + "- min: " + min + "bp\n"
                + "- max: " + max + "bp\n";
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("build", "reports"));
        java.nio.file.Files.writeString(
                java.nio.file.Path.of("build", "reports", "product-lifecycle-adjustment-100seeds.md"),
                report, java.nio.charset.StandardCharsets.UTF_8);
        assertThat(mean).isBetween(0.0, 60.0);
    }
}
