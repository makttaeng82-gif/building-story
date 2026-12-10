package com.game.buildingstory.simulation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Runs the current regime-linked reversion policy and reports per-company stock outcomes. */
public final class PerStockSimulationRunner {
    private PerStockSimulationRunner() {
    }

    public static void main(String[] args) throws IOException {
        int seeds = args.length > 0 ? Integer.parseInt(args[0]) : StockPriceLongTermSimulator.DEFAULT_SEEDS;
        int years = args.length > 1 ? Integer.parseInt(args[1]) : StockPriceLongTermSimulator.DEFAULT_YEARS;
        var policy = new StockPriceLongTermSimulator.ReversionPolicy(
                "regime 20/35/45", 0.020, 0.035, 0.045);
        var report = new StockPriceLongTermSimulator()
                .simulatePerStock(policy, seeds, years, StockPriceLongTermSimulator.DEFAULT_SEED);
        Path reportPath = Path.of("build", "reports", "per-stock-20y.md");
        Files.createDirectories(reportPath.getParent());
        Files.writeString(reportPath, report.toMarkdown(), StandardCharsets.UTF_8);
        System.out.println(report.toMarkdown());
        System.out.println("Per-stock report: " + reportPath.toAbsolutePath());
    }
}
