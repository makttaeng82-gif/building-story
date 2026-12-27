package com.game.buildingstory.desktop;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class SaveBackupTests {

    @TempDir
    Path tempDir;

    @Test
    void firstBackupCopiesSaveBytesExactlyAndSkipsSameDaySameVersion() throws Exception {
        Path save = tempDir.resolve(SaveBackup.SAVE_FILE);
        byte[] content = "h2-save-sample-payload-v1".getBytes(StandardCharsets.UTF_8);
        Files.write(save, content);

        LocalDate day = LocalDate.of(2026, 12, 28);
        boolean created = SaveBackup.backupBeforeOpen(tempDir, "0.6.9", day);
        assertThat(created).isTrue();

        Path expected = tempDir.resolve("backup").resolve("building-story-2026-12-28-v0.6.9.mv.db");
        assertThat(expected).isRegularFile();
        assertThat(Files.readAllBytes(expected)).isEqualTo(content);

        // 망가진 세이브로 같은 날 같은 버전에서 다시 켜도 기존 좋은 백업을 덮어쓰지 않는다.
        Files.writeString(save, "corrupted-content");
        boolean second = SaveBackup.backupBeforeOpen(tempDir, "0.6.9", day);
        assertThat(second).isFalse();
        assertThat(Files.readAllBytes(expected)).isEqualTo(content);
    }

    @Test
    void createsNewBackupWhenVersionChangesOnSameDay() throws Exception {
        Path save = tempDir.resolve(SaveBackup.SAVE_FILE);
        Files.writeString(save, "before-update");
        LocalDate day = LocalDate.of(2026, 12, 28);

        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", day)).isTrue();
        Files.writeString(save, "after-update");
        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.7.0", day)).isTrue();

        Path backupDir = tempDir.resolve("backup");
        assertThat(backupDir.resolve("building-story-2026-12-28-v0.6.9.mv.db")).isRegularFile();
        assertThat(backupDir.resolve("building-story-2026-12-28-v0.7.0.mv.db")).isRegularFile();
    }

    @Test
    void keepsOnlyThreeNewestManagedBackupsAndPreservesUnrelatedFiles() throws Exception {
        Path save = tempDir.resolve(SaveBackup.SAVE_FILE);
        Files.writeString(save, "save-data");
        Path backupDir = tempDir.resolve("backup");
        Files.createDirectories(backupDir);
        Path unrelated = backupDir.resolve("my-manual-note.txt");
        Files.writeString(unrelated, "keep me");
        Path staleTemp = backupDir.resolve("save-backup-crashed.tmp");
        Files.writeString(staleTemp, "incomplete");

        LocalDate d1 = LocalDate.of(2026, 12, 25);
        LocalDate d2 = LocalDate.of(2026, 12, 26);
        LocalDate d3 = LocalDate.of(2026, 12, 27);
        LocalDate d4 = LocalDate.of(2026, 12, 28);
        Instant now = Instant.now();

        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", d1)).isTrue();
        Files.setLastModifiedTime(backupDir.resolve("building-story-2026-12-25-v0.6.9.mv.db"),
                FileTime.from(now.minusSeconds(300)));

        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", d2)).isTrue();
        Files.setLastModifiedTime(backupDir.resolve("building-story-2026-12-26-v0.6.9.mv.db"),
                FileTime.from(now.minusSeconds(200)));

        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", d3)).isTrue();
        Files.setLastModifiedTime(backupDir.resolve("building-story-2026-12-27-v0.6.9.mv.db"),
                FileTime.from(now.minusSeconds(100)));

        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", d4)).isTrue();

        assertThat(backupDir.resolve("building-story-2026-12-25-v0.6.9.mv.db")).doesNotExist();
        assertThat(backupDir.resolve("building-story-2026-12-26-v0.6.9.mv.db")).isRegularFile();
        assertThat(backupDir.resolve("building-story-2026-12-27-v0.6.9.mv.db")).isRegularFile();
        assertThat(backupDir.resolve("building-story-2026-12-28-v0.6.9.mv.db")).isRegularFile();
        assertThat(unrelated).isRegularFile();
        assertThat(staleTemp).doesNotExist();
    }

    /** 예전 백업으로 되살리면 세이브의 수정 시각이 옛날이다. 그래도 방금 만든 백업은 남아야 한다. */
    @Test
    void keepsTheNewBackupEvenWhenTheRestoredSaveIsOlderThanOtherBackups() throws Exception {
        Path save = tempDir.resolve(SaveBackup.SAVE_FILE);
        Files.writeString(save, "broken");
        for (int day = 25; day <= 27; day++) {
            assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", LocalDate.of(2026, 12, day))).isTrue();
        }
        Files.writeString(save, "restored");
        Files.setLastModifiedTime(save, FileTime.from(Instant.now().minusSeconds(864_000)));

        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", LocalDate.of(2026, 12, 28))).isTrue();

        assertThat(tempDir.resolve("backup").resolve("building-story-2026-12-28-v0.6.9.mv.db")).hasContent("restored");
    }

    @Test
    void doesNothingWhenSaveIsMissingOrEmpty() throws Exception {
        LocalDate day = LocalDate.of(2026, 12, 28);
        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", day)).isFalse();
        assertThat(tempDir.resolve("backup")).doesNotExist();

        Files.write(tempDir.resolve(SaveBackup.SAVE_FILE), new byte[0]);
        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", day)).isFalse();
        assertThat(tempDir.resolve("backup")).doesNotExist();
    }

    @Test
    void copyFailureDoesNotThrowLeavesNoTempFilesAndPreservesExistingBackups() throws Exception {
        Path save = tempDir.resolve(SaveBackup.SAVE_FILE);
        Files.writeString(save, "good-save");
        Path backupDir = tempDir.resolve("backup");

        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", LocalDate.of(2026, 12, 25))).isTrue();
        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", LocalDate.of(2026, 12, 26))).isTrue();
        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", LocalDate.of(2026, 12, 27))).isTrue();

        boolean result = SaveBackup.backupBeforeOpen(
                tempDir, "0.6.9", LocalDate.of(2026, 12, 28),
                (src, dst) -> { throw new IOException("disk full"); }
        );
        assertThat(result).isFalse();

        // 기존 3개 백업이 그대로 남아 있고 임시 파일(.tmp)도 남지 않는다.
        try (Stream<Path> stream = Files.list(backupDir)) {
            List<String> names = stream.map(p -> p.getFileName().toString()).sorted().toList();
            assertThat(names).containsExactly(
                    "building-story-2026-12-25-v0.6.9.mv.db",
                    "building-story-2026-12-26-v0.6.9.mv.db",
                    "building-story-2026-12-27-v0.6.9.mv.db"
            );
        }
    }

    @Test
    void recoveryGuideAppearsOnlyWhenBackupExists() throws Exception {
        assertThat(SaveBackup.recoveryGuide(tempDir)).isEmpty();
        Files.writeString(tempDir.resolve(SaveBackup.SAVE_FILE), "save-data");
        assertThat(SaveBackup.backupBeforeOpen(tempDir, "0.6.9", LocalDate.of(2026, 12, 28))).isTrue();

        String guide = SaveBackup.recoveryGuide(tempDir);
        assertThat(guide)
                .contains(tempDir.resolve("backup").toString())
                .contains("building-story.mv.db");
    }

    @Test
    void backedUpH2DatabaseMatchesSourceBytesAndOpensWithSamePlayerCount() throws Exception {
        Path sourceDir = tempDir.resolve("source");
        Files.createDirectories(sourceDir);
        String sourceUrl = "jdbc:h2:file:" + sourceDir.resolve("building-story").toString().replace('\\', '/')
                + ";AUTO_SERVER=FALSE";
        try (Connection conn = DriverManager.getConnection(sourceUrl, "sa", "");
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE players (id BIGINT PRIMARY KEY, username VARCHAR(64))");
            stmt.execute("INSERT INTO players VALUES (1, 'p1'), (2, 'p2'), (3, 'p3')");
        }

        assertThat(SaveBackup.backupBeforeOpen(sourceDir, "0.6.9", LocalDate.of(2026, 12, 28))).isTrue();
        Path backupFile = sourceDir.resolve("backup").resolve("building-story-2026-12-28-v0.6.9.mv.db");
        assertThat(Files.readAllBytes(backupFile))
                .isEqualTo(Files.readAllBytes(sourceDir.resolve(SaveBackup.SAVE_FILE)));

        // 백업 파일을 새 폴더에 building-story.mv.db로 복사해 열면 플레이어 수가 같다.
        Path restoreDir = tempDir.resolve("restore");
        Files.createDirectories(restoreDir);
        Files.copy(backupFile, restoreDir.resolve(SaveBackup.SAVE_FILE));
        String restoreUrl = "jdbc:h2:file:" + restoreDir.resolve("building-story").toString().replace('\\', '/')
                + ";AUTO_SERVER=FALSE";
        try (Connection conn = DriverManager.getConnection(restoreUrl, "sa", "");
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM players")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getInt(1)).isEqualTo(3);
        }
    }
}
