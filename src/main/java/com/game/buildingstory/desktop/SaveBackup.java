package com.game.buildingstory.desktop;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 로컬 실행 시 DB를 열기 전에 세이브 파일(building-story.mv.db)을 data/backup 폴더에 자동 백업한다.
 * 같은 날짜·같은 버전 백업은 하루 한 번만 남기고 최근 3개만 유지하며, 실패해도 게임 시작을 막지 않는다.
 */
public final class SaveBackup {
    private static final Logger log = LoggerFactory.getLogger(SaveBackup.class);

    static final String SAVE_FILE = "building-story.mv.db";
    static final String BACKUP_DIR_NAME = "backup";
    static final int MAX_BACKUPS = 3;
    private static final Pattern BACKUP_NAME_PATTERN =
            Pattern.compile("^building-story-\\d{4}-\\d{2}-\\d{2}-v[A-Za-z0-9._-]+\\.mv\\.db$");

    @FunctionalInterface
    interface FileCopier {
        void copy(Path source, Path target) throws IOException;
    }

    private SaveBackup() {
    }

    public static void backupBeforeOpen(Path dataDirectory, String version) {
        backupBeforeOpen(dataDirectory, version, LocalDate.now(),
                (source, target) -> Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING));
    }

    static boolean backupBeforeOpen(Path dataDirectory, String version, LocalDate today) {
        return backupBeforeOpen(dataDirectory, version, today,
                (source, target) -> Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING));
    }

    static boolean backupBeforeOpen(Path dataDirectory, String version, LocalDate today, FileCopier copier) {
        if (dataDirectory == null) {
            return false;
        }
        Path source = dataDirectory.resolve(SAVE_FILE);
        Path temporary = null;
        try {
            if (!Files.isRegularFile(source) || Files.size(source) <= 0L) {
                return false;
            }
            Path backupDir = dataDirectory.resolve(BACKUP_DIR_NAME);
            Files.createDirectories(backupDir);

            Path target = backupDir.resolve(backupFileName(today, version));
            if (Files.exists(target)) {
                return false;
            }

            temporary = Files.createTempFile(backupDir, "save-backup-", ".tmp");
            copier.copy(source, temporary);
            // 윈도우는 원본의 수정 시각까지 복사한다. 최근 3개를 고르는 기준이므로 백업한 시각으로 맞춘다.
            Files.setLastModifiedTime(temporary, FileTime.from(Instant.now()));
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            temporary = null;
            pruneOldBackups(backupDir);
            return true;
        } catch (Exception exception) {
            log.warn("세이브 자동 백업에 실패했지만 게임을 계속 시작합니다: {}", exception.getMessage());
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // 임시 파일 정리 실패도 게임 시작을 막지 않는다.
                }
            }
        }
    }

    /** 백업 파일이 하나 이상 있을 때만 오류 창에 덧붙일 복구 안내를 돌려준다. */
    public static String recoveryGuide(Path dataDirectory) {
        if (dataDirectory == null) {
            return "";
        }
        Path backupDir = dataDirectory.resolve(BACKUP_DIR_NAME);
        if (!hasBackup(backupDir)) {
            return "";
        }
        return "\n\n세이브 백업 폴더: " + backupDir
                + "\n\n되살리는 방법"
                + "\n1. 게임을 끄고, data 폴더의 " + SAVE_FILE + " 파일을 다른 곳에 옮겨 둡니다."
                + "\n2. 백업 파일을 data 폴더에 복사하고, 이름을 " + SAVE_FILE + "로 바꿉니다."
                + "\n3. 게임을 다시 켭니다.";
    }

    static String backupFileName(LocalDate date, String version) {
        String normalized = normalizeVersion(version);
        return "building-story-" + date + "-v" + normalized + ".mv.db";
    }

    static boolean isManagedBackupFile(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return false;
        }
        Path fileName = path.getFileName();
        return fileName != null && BACKUP_NAME_PATTERN.matcher(fileName.toString()).matches();
    }

    private static String normalizeVersion(String version) {
        if (version == null || version.isBlank()) {
            return "unknown";
        }
        String trimmed = version.trim().replaceFirst("^[vV]", "");
        String safe = trimmed.replaceAll("[^A-Za-z0-9._-]", "_");
        return safe.isEmpty() ? "unknown" : safe;
    }

    private static boolean hasBackup(Path backupDir) {
        if (!Files.isDirectory(backupDir)) {
            return false;
        }
        try (Stream<Path> stream = Files.list(backupDir)) {
            return stream.anyMatch(SaveBackup::isManagedBackupFile);
        } catch (IOException ignored) {
            return false;
        }
    }

    private static void pruneOldBackups(Path backupDir) {
        List<Path> backups;
        List<Path> staleTemps;
        try (Stream<Path> stream = Files.list(backupDir)) {
            List<Path> entries = stream.toList();
            backups = entries.stream()
                    .filter(SaveBackup::isManagedBackupFile)
                    .sorted(Comparator
                            .comparing(SaveBackup::lastModifiedSafe).reversed()
                            .thenComparing(path -> path.getFileName().toString(), Comparator.reverseOrder()))
                    .toList();
            staleTemps = entries.stream()
                    .filter(SaveBackup::isStaleTempFile)
                    .toList();
        } catch (IOException exception) {
            log.warn("오래된 세이브 백업 목록을 읽지 못했습니다: {}", exception.getMessage());
            return;
        }
        for (int i = MAX_BACKUPS; i < backups.size(); i++) {
            try {
                Files.deleteIfExists(backups.get(i));
            } catch (IOException exception) {
                log.warn("오래된 세이브 백업 삭제에 실패했습니다 ({}): {}", backups.get(i).getFileName(), exception.getMessage());
            }
        }
        for (Path stale : staleTemps) {
            try {
                Files.deleteIfExists(stale);
            } catch (IOException exception) {
                log.warn("남은 임시 백업 파일 삭제에 실패했습니다 ({}): {}", stale.getFileName(), exception.getMessage());
            }
        }
    }

    private static boolean isStaleTempFile(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return false;
        }
        Path fileName = path.getFileName();
        if (fileName == null) {
            return false;
        }
        String name = fileName.toString();
        return name.startsWith("save-backup-") && name.endsWith(".tmp");
    }

    private static FileTime lastModifiedSafe(Path path) {
        try {
            return Files.getLastModifiedTime(path);
        } catch (IOException ignored) {
            return FileTime.fromMillis(0L);
        }
    }
}
