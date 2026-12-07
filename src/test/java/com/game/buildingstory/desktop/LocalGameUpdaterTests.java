package com.game.buildingstory.desktop;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LocalGameUpdaterTests {
    @Test
    void comparesSemanticVersionsWithPrefixAndSuffix() {
        assertThat(LocalGameUpdater.normalizeVersion("v0.1.2")).isEqualTo("0.1.2");
        assertThat(LocalGameUpdater.normalizeVersion("0.2.0-SNAPSHOT")).isEqualTo("0.2.0");
        assertThat(LocalGameUpdater.compareVersions("0.1.1", "0.1.0")).isPositive();
        assertThat(LocalGameUpdater.compareVersions("0.10.0", "0.2.9")).isPositive();
        assertThat(LocalGameUpdater.compareVersions("0.1.0", "0.1.0")).isZero();
        assertThat(LocalGameUpdater.compareVersions("0.1.0", "0.1.2")).isNegative();
    }

    @Test
    void loadsCurrentVersionFromPropertiesWithoutBomFallback() {
        assertThat(LocalGameUpdater.currentVersion()).isNotEqualTo("0.1.0");
        assertThat(LocalGameUpdater.currentVersion()).matches("\\d+\\.\\d+\\.\\d+");
    }

    @Test
    void discardOutputRedirectsDoNotThrowOnProcessBuilder() {
        ProcessBuilder builder = new ProcessBuilder("cmd.exe", "/c", "exit", "0")
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        assertThat(builder.redirectOutput()).isEqualTo(ProcessBuilder.Redirect.DISCARD);
        assertThat(builder.redirectError()).isEqualTo(ProcessBuilder.Redirect.DISCARD);
    }
}
