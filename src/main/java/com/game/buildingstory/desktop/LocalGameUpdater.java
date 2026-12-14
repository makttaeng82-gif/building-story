package com.game.buildingstory.desktop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Checks GitHub Releases for newer versions and stages a safe in-place JAR replacement
 * while preserving the local data directory.
 */
public final class LocalGameUpdater {
    private static final String DEFAULT_VERSION = "0.1.0";
    private static final String DEFAULT_REPOSITORY = "makttaeng82-gif/building-story";
    private static final long MIN_VALID_JAR_BYTES = 1_000_000L;
    private static final long CACHE_TTL_MILLIS = 15L * 60L * 1000L;
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final AtomicReference<RuntimeHandle> RUNTIME = new AtomicReference<>();
    private static final AtomicReference<UpdateInfo> CACHED_UPDATE = new AtomicReference<>();
    private static final AtomicReference<UpdateInfo> CACHED_LATEST_RELEASE = new AtomicReference<>();
    private static final AtomicBoolean REFRESHING = new AtomicBoolean(false);
    private static final AtomicBoolean UPDATING = new AtomicBoolean(false);
    private static volatile long lastCheckedAtMillis = 0L;

    private LocalGameUpdater() {
    }

    public static void registerRuntime(Path executable, Path installDirectory, Runnable shutdownCallback) {
        registerRuntime(executable, installDirectory, 0, shutdownCallback);
    }

    public static void registerRuntime(Path executable, Path installDirectory, int port, Runnable shutdownCallback) {
        RUNTIME.set(new RuntimeHandle(executable, installDirectory, port, shutdownCallback));
    }

    public static void clearRuntime() {
        RUNTIME.set(null);
    }

    public static boolean isUpdating() {
        return UPDATING.get();
    }

    public static Optional<UpdateInfo> cachedLatestRelease() {
        long now = System.currentTimeMillis();
        if (now - lastCheckedAtMillis >= CACHE_TTL_MILLIS && REFRESHING.compareAndSet(false, true)) {
            Thread thread = new Thread(() -> {
                try {
                    fetchAndStoreLatestRelease();
                } finally {
                    REFRESHING.set(false);
                }
            }, "buildingstory-update-cache");
            thread.setDaemon(true);
            thread.start();
        }
        return Optional.ofNullable(CACHED_UPDATE.get());
    }

    public static Optional<UpdateInfo> refreshAndCacheLatestRelease() {
        fetchAndStoreLatestRelease();
        return Optional.ofNullable(CACHED_UPDATE.get());
    }

    public static Optional<UpdateInfo> latestReleaseInfo(boolean force) {
        if (force) {
            fetchAndStoreLatestRelease();
        } else {
            cachedLatestRelease();
        }
        return Optional.ofNullable(CACHED_LATEST_RELEASE.get());
    }

    private static void fetchAndStoreLatestRelease() {
        Optional<UpdateInfo> release = fetchLatestReleaseRaw();
        CACHED_LATEST_RELEASE.set(release.orElse(null));
        Optional<UpdateInfo> newer = release.filter(info ->
                compareVersions(info.version(), normalizeVersion(currentVersion())) > 0);
        CACHED_UPDATE.set(newer.orElse(null));
        lastCheckedAtMillis = System.currentTimeMillis();
    }

    public static boolean triggerInGameAutoUpdate() {
        RuntimeHandle runtime = RUNTIME.get();
        UpdateInfo update = CACHED_UPDATE.get();
        if (update == null) {
            update = refreshAndCacheLatestRelease().orElse(null);
        }
        if (runtime == null || update == null || !update.supportsAutoUpdate()) {
            return false;
        }
        if (!UPDATING.compareAndSet(false, true)) {
            return false;
        }
        UpdateInfo targetUpdate = update;
        Thread worker = new Thread(() -> {
            try {
                Path stagedJar = downloadUpdateJar(runtime.installDirectory(), targetUpdate);
                if (runtime.port() > 0) {
                    writeRestartPortMarker(runtime.installDirectory(), runtime.port());
                }
                launchSwapHelper(runtime.executable(), runtime.installDirectory(), stagedJar);
                runtime.shutdownCallback().run();
            } catch (Exception exception) {
                clearRestartPortMarker(runtime.installDirectory());
                appendUpdaterLog(runtime.installDirectory(), "In-game auto-update failed: " + exception.getMessage());
                UPDATING.set(false);
            }
        }, "buildingstory-ingame-update");
        worker.setDaemon(true);
        worker.start();
        return true;
    }

    public static String currentVersion() {
        return loadProperty("version", DEFAULT_VERSION);
    }

    public static String repository() {
        return loadProperty("repository", DEFAULT_REPOSITORY);
    }

    public static Optional<UpdateInfo> checkLatestRelease() {
        String current = normalizeVersion(currentVersion());
        return fetchLatestReleaseRaw()
                .filter(info -> compareVersions(info.version(), current) > 0);
    }

    private static Optional<UpdateInfo> fetchLatestReleaseRaw() {
        String repo = repository();
        String current = currentVersion();
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.github.com/repos/" + repo + "/releases/latest"))
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "BuildingStory-Launcher/" + current)
                .GET()
                .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return Optional.empty();
            }
            JsonNode root = OBJECT_MAPPER.readTree(response.body());
            if (root.path("draft").asBoolean(false) || root.path("prerelease").asBoolean(false)) {
                return Optional.empty();
            }
            String tagName = root.path("tag_name").asText("").trim();
            String latestVersion = normalizeVersion(tagName);
            if (latestVersion.isEmpty()) {
                return Optional.empty();
            }
            String releaseUrl = root.path("html_url").asText("https://github.com/" + repo + "/releases/latest");
            String releaseTitle = root.path("name").asText("").trim();
            if (releaseTitle.isEmpty()) {
                releaseTitle = tagName + " 업데이트";
            }
            String releaseNotes = root.path("body").asText("").trim();
            String jarDownloadUrl = null;
            JsonNode assets = root.path("assets");
            if (assets.isArray()) {
                for (JsonNode asset : assets) {
                    String name = asset.path("name").asText("");
                    if (name.endsWith(".jar") && !name.endsWith("-plain.jar")) {
                        jarDownloadUrl = asset.path("browser_download_url").asText(null);
                        break;
                    }
                }
            }
            return Optional.of(new UpdateInfo(tagName, latestVersion, releaseTitle, releaseNotes, releaseUrl, jarDownloadUrl));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    public static Path downloadUpdateJar(Path installDirectory, UpdateInfo update) throws IOException, InterruptedException {
        if (update.jarDownloadUrl() == null || update.jarDownloadUrl().isBlank()) {
            throw new IOException("릴리스에 JAR 파일이 없습니다.");
        }
        Path appDirectory = installDirectory.resolve("app");
        Path stagedJar = appDirectory.resolve("building-story-update.jar.tmp");
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(update.jarDownloadUrl()))
                .timeout(Duration.ofMinutes(3))
                .header("User-Agent", "BuildingStory-Launcher/" + currentVersion())
                .GET()
                .build();
        HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(stagedJar));
        if (response.statusCode() != 200) {
            Files.deleteIfExists(stagedJar);
            throw new IOException("다운로드 실패 (HTTP " + response.statusCode() + ")");
        }
        long size = Files.size(stagedJar);
        byte[] header = new byte[2];
        try (InputStream in = Files.newInputStream(stagedJar)) {
            if (in.read(header) < 2 || header[0] != 'P' || header[1] != 'K' || size < MIN_VALID_JAR_BYTES) {
                Files.deleteIfExists(stagedJar);
                throw new IOException("다운로드한 업데이트 파일이 올바르지 않습니다.");
            }
        }
        return stagedJar;
    }

    public static void launchSwapHelper(Path executable, Path installDirectory, Path stagedJar) throws IOException {
        Path appDirectory = installDirectory.resolve("app");
        Path dataDirectory = installDirectory.resolve("data");
        Files.createDirectories(dataDirectory);
        Path targetJar = findTargetJar(appDirectory);
        Path backupJar = appDirectory.resolve(targetJar.getFileName().toString() + ".bak");
        Path logFile = dataDirectory.resolve("updater.log");
        long pid = ProcessHandle.current().pid();
        Path helper = Files.createTempFile("buildingstory-updater-", ".ps1");
        String script = "$ErrorActionPreference = 'Continue'\r\n"
                + "$pidToWait = " + pid + "\r\n"
                + "$target = '" + escapePsSingleQuoted(targetJar.toAbsolutePath().toString()) + "'\r\n"
                + "$staged = '" + escapePsSingleQuoted(stagedJar.toAbsolutePath().toString()) + "'\r\n"
                + "$backup = '" + escapePsSingleQuoted(backupJar.toAbsolutePath().toString()) + "'\r\n"
                + "$exe = '" + escapePsSingleQuoted(executable.toAbsolutePath().toString()) + "'\r\n"
                + "$log = '" + escapePsSingleQuoted(logFile.toAbsolutePath().toString()) + "'\r\n"
                + "function Log([string]$msg) { Add-Content -LiteralPath $log -Value ((Get-Date -Format 'yyyy-MM-dd HH:mm:ss') + ' ' + $msg) -Encoding UTF8 }\r\n"
                + "try {\r\n"
                + "  Log \"Updater started (helper PID $PID). Waiting for PID $pidToWait\"\r\n"
                + "  for ($i = 0; $i -lt 30; $i++) {\r\n"
                + "    if (-not (Get-Process -Id $pidToWait -ErrorAction SilentlyContinue)) { break }\r\n"
                + "    Start-Sleep -Milliseconds 500\r\n"
                + "  }\r\n"
                + "  if (Get-Process -Id $pidToWait -ErrorAction SilentlyContinue) {\r\n"
                + "    Log \"PID $pidToWait still running after 15s; stopping process before swap\"\r\n"
                + "    Stop-Process -Id $pidToWait -Force -ErrorAction SilentlyContinue\r\n"
                + "    Start-Sleep -Milliseconds 1000\r\n"
                + "  }\r\n"
                + "  Start-Sleep -Milliseconds 700\r\n"
                + "  $swapped = $false\r\n"
                + "  for ($attempt = 1; $attempt -le 20; $attempt++) {\r\n"
                + "    try {\r\n"
                + "      if (Test-Path -LiteralPath $backup) { Remove-Item -LiteralPath $backup -Force -ErrorAction Stop }\r\n"
                + "      if (Test-Path -LiteralPath $target) { Move-Item -LiteralPath $target -Destination $backup -Force -ErrorAction Stop }\r\n"
                + "      Move-Item -LiteralPath $staged -Destination $target -Force -ErrorAction Stop\r\n"
                + "      if (Test-Path -LiteralPath $backup) { Remove-Item -LiteralPath $backup -Force -ErrorAction SilentlyContinue }\r\n"
                + "      $swapped = $true\r\n"
                + "      Log \"JAR swap succeeded on attempt $attempt\"\r\n"
                + "      break\r\n"
                + "    } catch {\r\n"
                + "      Log \"Attempt $attempt failed: $($_.Exception.Message)\"\r\n"
                + "      if ((-not (Test-Path -LiteralPath $target)) -and (Test-Path -LiteralPath $backup)) {\r\n"
                + "        Move-Item -LiteralPath $backup -Destination $target -Force -ErrorAction SilentlyContinue\r\n"
                + "      }\r\n"
                + "      Start-Sleep -Milliseconds 500\r\n"
                + "    }\r\n"
                + "  }\r\n"
                + "  if ($swapped) {\r\n"
                + "    Log \"Relaunching $exe\"\r\n"
                + "    Start-Process -FilePath $exe -WorkingDirectory (Split-Path -Parent $exe)\r\n"
                + "    Log 'Relaunch invoked'\r\n"
                + "  } else {\r\n"
                + "    Log 'JAR swap failed after 20 attempts.'\r\n"
                + "  }\r\n"
                + "} catch {\r\n"
                + "  Log \"Updater fatal error: $($_.Exception.Message)\"\r\n"
                + "} finally {\r\n"
                + "  Remove-Item -LiteralPath $PSCommandPath -Force -ErrorAction SilentlyContinue\r\n"
                + "}\r\n";
        Files.writeString(helper, "\uFEFF" + script, StandardCharsets.UTF_8);
        String helperPath = escapePsSingleQuoted(helper.toAbsolutePath().toString());
        String detachCommand = "$cmd = 'powershell.exe -NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File \"' + '" + helperPath + "' + '\"'; "
                + "try { "
                + "  $res = Invoke-CimMethod -ClassName Win32_Process -MethodName Create -Arguments @{ CommandLine = $cmd }; "
                + "  if ($res.ReturnValue -ne 0) { throw 'WMI create failed: ' + $res.ReturnValue } "
                + "} catch { "
                + "  Start-Process -FilePath 'powershell.exe' -ArgumentList '-NoProfile','-WindowStyle','Hidden','-ExecutionPolicy','Bypass','-File','" + helperPath + "' -WindowStyle Hidden "
                + "}";
        Process spawner = new ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-WindowStyle", "Hidden",
                "-ExecutionPolicy", "Bypass",
                "-Command", detachCommand
        )
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        try {
            spawner.waitFor(8, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static void writeRestartPortMarker(Path installDirectory, int port) {
        try {
            Path dataDirectory = installDirectory.resolve("data");
            Files.createDirectories(dataDirectory);
            Files.writeString(
                    dataDirectory.resolve(".restarted-from-update"),
                    port + ":" + System.currentTimeMillis(),
                    StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException ignored) {
        }
    }

    private static void clearRestartPortMarker(Path installDirectory) {
        try {
            Files.deleteIfExists(installDirectory.resolve("data").resolve(".restarted-from-update"));
        } catch (IOException ignored) {
        }
    }

    private static void appendUpdaterLog(Path installDirectory, String message) {
        try {
            Path dataDirectory = installDirectory.resolve("data");
            Files.createDirectories(dataDirectory);
            Path logFile = dataDirectory.resolve("updater.log");
            Files.writeString(
                    logFile,
                    java.time.LocalDateTime.now() + " " + message + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND
            );
        } catch (IOException ignored) {
        }
    }

    private static String escapePsSingleQuoted(String value) {
        return value.replace("'", "''");
    }

    private static Path findTargetJar(Path appDirectory) throws IOException {
        Path cfg = appDirectory.resolve("BuildingStory.cfg");
        if (Files.isRegularFile(cfg)) {
            for (String line : Files.readAllLines(cfg, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.startsWith("app.mainjar=")) {
                    String jarName = trimmed.substring("app.mainjar=".length()).trim();
                    if (!jarName.isEmpty()) {
                        Path configuredJar = appDirectory.resolve(jarName);
                        if (Files.isRegularFile(configuredJar)) {
                            return configuredJar;
                        }
                    }
                }
            }
        }
        try (var stream = Files.list(appDirectory)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> {
                        String name = path.getFileName().toString();
                        return name.endsWith(".jar") && !name.endsWith("-plain.jar");
                    })
                    .findFirst()
                    .orElseThrow(() -> new IOException("기존 실행 JAR 파일을 찾을 수 없습니다."));
        }
    }

    static String normalizeVersion(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("v") || trimmed.startsWith("V")) {
            trimmed = trimmed.substring(1);
        }
        int dash = trimmed.indexOf('-');
        return dash >= 0 ? trimmed.substring(0, dash) : trimmed;
    }

    static int compareVersions(String left, String right) {
        String[] leftParts = left.split("\\.");
        String[] rightParts = right.split("\\.");
        int max = Math.max(leftParts.length, rightParts.length);
        for (int i = 0; i < max; i++) {
            int l = i < leftParts.length ? parsePart(leftParts[i]) : 0;
            int r = i < rightParts.length ? parsePart(rightParts[i]) : 0;
            if (l != r) {
                return Integer.compare(l, r);
            }
        }
        return 0;
    }

    private static int parsePart(String part) {
        try {
            return Integer.parseInt(part.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private static String loadProperty(String key, String fallback) {
        try (InputStream in = LocalGameUpdater.class.getResourceAsStream("/game-version.properties")) {
            if (in == null) {
                return fallback;
            }
            String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            if (content.startsWith("\uFEFF")) {
                content = content.substring(1);
            }
            Properties properties = new Properties();
            properties.load(new java.io.StringReader(content));
            String value = properties.getProperty(key);
            return value == null || value.isBlank() ? fallback : value.trim();
        } catch (IOException exception) {
            return fallback;
        }
    }

    private record RuntimeHandle(Path executable, Path installDirectory, int port, Runnable shutdownCallback) {
    }

    public record UpdateInfo(
            String tagName,
            String version,
            String title,
            String releaseNotes,
            String releaseUrl,
            String jarDownloadUrl
    ) {
        public boolean supportsAutoUpdate() {
            return jarDownloadUrl != null && !jarDownloadUrl.isBlank();
        }
    }
}
