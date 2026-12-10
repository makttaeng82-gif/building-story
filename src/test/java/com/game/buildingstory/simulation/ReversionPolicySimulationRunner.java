package com.game.buildingstory.simulation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Runs fixed and regime-linked reversion policies and writes a comparison report. */
public final class ReversionPolicySimulationRunner {
    private ReversionPolicySimulationRunner() {
    }

    public static void main(String[] args) throws IOException {
        int seeds = args.length > 0 ? Integer.parseInt(args[0]) : StockPriceLongTermSimulator.DEFAULT_SEEDS;
        int years = args.length > 1 ? Integer.parseInt(args[1]) : StockPriceLongTermSimulator.DEFAULT_YEARS;
        List<StockPriceLongTermSimulator.ReversionPolicy> policies = List.of(
                StockPriceLongTermSimulator.ReversionPolicy.fixed(0.020),
                StockPriceLongTermSimulator.ReversionPolicy.fixed(0.025),
                StockPriceLongTermSimulator.ReversionPolicy.fixed(0.030),
                StockPriceLongTermSimulator.ReversionPolicy.fixed(0.035),
                StockPriceLongTermSimulator.ReversionPolicy.fixed(0.040),
                StockPriceLongTermSimulator.ReversionPolicy.fixed(0.045),
                StockPriceLongTermSimulator.ReversionPolicy.fixed(0.050),
                new StockPriceLongTermSimulator.ReversionPolicy("regime 25/35/45", 0.025, 0.035, 0.045),
                new StockPriceLongTermSimulator.ReversionPolicy("regime 25/35/40", 0.025, 0.035, 0.040),
                new StockPriceLongTermSimulator.ReversionPolicy("regime 20/35/45", 0.020, 0.035, 0.045),
                new StockPriceLongTermSimulator.ReversionPolicy("regime 30/35/40", 0.030, 0.035, 0.040)
        );
        StockPriceLongTermSimulator.PolicyReport report = new StockPriceLongTermSimulator()
                .simulatePolicies(policies, seeds, years, StockPriceLongTermSimulator.DEFAULT_SEED);
        Path reportPath = Path.of("build", "reports", "reversion-policy-simulation.md");
        Files.createDirectories(reportPath.getParent());
        Files.writeString(reportPath, report.toMarkdown(), StandardCharsets.UTF_8);
        System.out.println(report.toMarkdown());
        System.out.println("Reversion policy report: " + reportPath.toAbsolutePath());
    }
}
