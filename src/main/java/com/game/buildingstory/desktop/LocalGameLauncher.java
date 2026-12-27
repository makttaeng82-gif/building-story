package com.game.buildingstory.desktop;

import com.game.buildingstory.BuildingStoryApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.CountDownLatch;

/** Owns the local server and save-directory lock until the desktop window closes. */
public final class LocalGameLauncher {
    private static final String SAVE_FILE = "building-story.mv.db";
    private static final String RESTART_PORT_MARKER = ".restarted-from-update";
    private static final int PREFERRED_LOCAL_PORT = 18080;
    private static final Color BG_TOP = new Color(0x141B29);
    private static final Color BG_BOTTOM = new Color(0x0C1018);
    private static final Color INK = new Color(0xF8FAFC);
    private static final Color GOLD_LIGHT = new Color(0xDFB158);
    private static final Color GOLD_DARK = new Color(0xB57E27);
    private static final Color EMERALD = new Color(0x34D399);
    private static final Color MUTED = new Color(0x94A3B8);
    private static final Color SURFACE = new Color(0x1E2636);
    private static final Color SURFACE_HOVER = new Color(0x283246);
    private static final Color BORDER = new Color(0x334155);

    private LocalGameLauncher() {
    }

    public static void launch() {
        Path directory = null;
        try {
            Path executable = Path.of(ProcessHandle.current().info().command().orElseThrow());
            Path installDirectory = executable.getParent();
            if (!Files.isDirectory(installDirectory.resolve("app"))) {
                showError("배포 폴더의 BuildingStory.exe로 실행하세요.");
                return;
            }
            directory = installDirectory.resolve("data");
            Files.createDirectories(directory);
            try (var channel = FileChannel.open(directory.resolve("game.lock"),
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var lock = channel.tryLock()) {
                if (lock == null) {
                    showError("게임이 이미 실행 중입니다.");
                    return;
                }
                importPreviousSave(directory);
                SaveBackup.backupBeforeOpen(directory, LocalGameUpdater.currentVersion());
                runGame(executable, installDirectory, directory);
            }
            // Spring Context, H2 DB, game.lock이 모두 정리된 뒤 비데몬 스레드(HttpClient/AWT 등)로
            // 프로세스가 남아 JAR 교체를 막는 현상을 방지하기 위해 명시적으로 종료한다.
            System.exit(0);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            showError("게임을 시작할 수 없습니다.\n" + exception.getMessage()
                    + (directory == null ? "" : "\n" + directory)
                    + SaveBackup.recoveryGuide(directory));
        }
    }

    private static void importPreviousSave(Path directory) throws IOException {
        String localAppData = System.getenv("LOCALAPPDATA");
        Path target = directory.resolve(SAVE_FILE);
        if (localAppData == null || Files.exists(target)) {
            return;
        }
        Path previous = Path.of(localAppData, "BuildingStory");
        Path source = previous.resolve(SAVE_FILE);
        if (!Files.isRegularFile(source)) {
            return;
        }
        try (var channel = FileChannel.open(previous.resolve("game.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.tryLock()) {
            if (lock == null) {
                throw new IOException("이전 버전의 게임을 종료한 뒤 다시 실행하세요.");
            }
            Path temporary = Files.createTempFile(directory, "save-import-", ".tmp");
            try {
                Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temporary, target);
            } finally {
                Files.deleteIfExists(temporary);
            }
        }
    }

    private static void runGame(Path executable, Path installDirectory, Path directory) throws Exception {
        String database = directory.resolve("building-story").toString().replace('\\', '/');
        int requestedPort = chooseLocalPort();
        int previousRestartPort = consumeRestartedPort(directory);
        try (var context = new SpringApplicationBuilder(BuildingStoryApplication.class)
                .headless(false)
                .profiles("local-game")
                .run("--server.address=127.0.0.1", "--server.port=" + requestedPort,
                        "--spring.datasource.url=jdbc:h2:file:" + database,
                        "--logging.file.name=" + directory.resolve("game.log"))) {
            int port = ((ServletWebServerApplicationContext) context).getWebServer().getPort();
            URI address = URI.create("http://127.0.0.1:" + port + "/");
            boolean skipInitialBrowserOpen = previousRestartPort > 0 && previousRestartPort == port;
            CountDownLatch closed = new CountDownLatch(1);
            SwingUtilities.invokeAndWait(() -> showWindow(executable, installDirectory, address, port, skipInitialBrowserOpen, closed));
            closed.await();
        }
    }

    private static int chooseLocalPort() {
        try (var socket = new java.net.ServerSocket(PREFERRED_LOCAL_PORT, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            socket.setReuseAddress(true);
            return PREFERRED_LOCAL_PORT;
        } catch (IOException ignored) {
            return 0;
        }
    }

    private static int consumeRestartedPort(Path dataDirectory) {
        Path marker = dataDirectory.resolve(RESTART_PORT_MARKER);
        if (!Files.isRegularFile(marker)) {
            return 0;
        }
        try {
            String raw = Files.readString(marker, java.nio.charset.StandardCharsets.UTF_8).trim();
            Files.deleteIfExists(marker);
            String[] parts = raw.split(":");
            int port = Integer.parseInt(parts[0].trim());
            if (parts.length >= 2) {
                long createdAt = Long.parseLong(parts[1].trim());
                if (System.currentTimeMillis() - createdAt > 120_000L) {
                    return 0;
                }
            }
            return port;
        } catch (Exception ignored) {
            try { Files.deleteIfExists(marker); } catch (IOException ignored2) {}
            return 0;
        }
    }

    private static void showWindow(
            Path executable,
            Path installDirectory,
            URI address,
            int port,
            boolean skipInitialBrowserOpen,
            CountDownLatch closed
    ) {
        JFrame frame = new JFrame("건물주이야기");
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        Runnable exit = () -> {
            LocalGameUpdater.clearRuntime();
            frame.dispose();
            closed.countDown();
        };
        LocalGameUpdater.registerRuntime(executable, installDirectory, port, () -> SwingUtilities.invokeLater(exit));
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exit.run();
            }
        });
        BufferedImage icon = gameIcon();
        frame.setIconImage(icon);
        JLabel status = new JLabel("● 게임 실행 중 · v" + LocalGameUpdater.currentVersion());
        status.setForeground(EMERALD);
        status.setFont(new Font("Malgun Gothic", Font.BOLD, 12));
        JButton open = launcherButton("브라우저 다시 열기", true, () -> openBrowser(frame, address));
        JButton quit = launcherButton("게임 종료", false, exit);
        JButton updateButton = launcherButton("새 버전 업데이트", false, () -> {});
        updateButton.setVisible(false);
        frame.setContentPane(launcherPanel(icon, status, open, quit, updateButton));
        frame.getRootPane().setDefaultButton(open);
        frame.setResizable(false);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        if (!skipInitialBrowserOpen) {
            openBrowser(frame, address);
        }
        checkForUpdatesAsync(frame, executable, installDirectory, status, updateButton, exit);
    }

    private static void checkForUpdatesAsync(
            JFrame frame,
            Path executable,
            Path installDirectory,
            JLabel status,
            JButton updateButton,
            Runnable exit
    ) {
        Thread checker = new Thread(() -> LocalGameUpdater.refreshAndCacheLatestRelease().ifPresent(update ->
                SwingUtilities.invokeLater(() -> {
                    status.setText("● 새 버전 " + update.tagName() + " 있음 (현재 v" + LocalGameUpdater.currentVersion() + ")");
                    status.setForeground(GOLD_LIGHT);
                    updateButton.setText(update.supportsAutoUpdate()
                            ? update.tagName() + " 자동 업데이트"
                            : update.tagName() + " 다운로드 열기");
                    for (var listener : updateButton.getActionListeners()) {
                        updateButton.removeActionListener(listener);
                    }
                    updateButton.addActionListener(event ->
                            applyUpdate(frame, executable, installDirectory, status, updateButton, update, exit));
                    updateButton.setVisible(true);
                    frame.pack();
                })), "buildingstory-update-check");
        checker.setDaemon(true);
        checker.start();
    }

    private static void applyUpdate(
            JFrame frame,
            Path executable,
            Path installDirectory,
            JLabel status,
            JButton updateButton,
            LocalGameUpdater.UpdateInfo update,
            Runnable exit
    ) {
        if (!update.supportsAutoUpdate()) {
            openBrowser(frame, URI.create(update.releaseUrl()));
            return;
        }
        int choice = JOptionPane.showConfirmDialog(
                frame,
                "새 버전(" + update.tagName() + ")으로 업데이트합니다.\n"
                        + "저장 데이터(data 폴더)는 그대로 유지되며, 업데이트 후 게임이 자동으로 다시 열립니다.\n"
                        + "지금 진행할까요?",
                "자동 업데이트",
                JOptionPane.YES_NO_OPTION
        );
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        updateButton.setEnabled(false);
        status.setText("업데이트 다운로드 중... (" + update.tagName() + ")");
        Thread downloader = new Thread(() -> {
            try {
                Path stagedJar = LocalGameUpdater.downloadUpdateJar(installDirectory, update);
                LocalGameUpdater.launchSwapHelper(executable, installDirectory, stagedJar);
                SwingUtilities.invokeLater(exit);
            } catch (Exception exception) {
                SwingUtilities.invokeLater(() -> {
                    updateButton.setEnabled(true);
                    status.setText("업데이트 실패 · 다시 시도하거나 직접 다운로드하세요");
                    JOptionPane.showMessageDialog(
                            frame,
                            "자동 업데이트 중 오류가 발생했습니다.\n" + exception.getMessage(),
                            "업데이트 오류",
                            JOptionPane.ERROR_MESSAGE
                    );
                });
            }
        }, "buildingstory-update-download");
        downloader.setDaemon(true);
        downloader.start();
    }

    private static JPanel launcherPanel(BufferedImage icon, JLabel status, JButton open, JButton quit, JButton updateButton) {
        JLabel kicker = new JLabel("BUILDING STORY LAUNCHER");
        kicker.setForeground(GOLD_LIGHT);
        kicker.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));

        JLabel title = new JLabel("건물주이야기");
        title.setForeground(INK);
        title.setFont(new Font("Malgun Gothic", Font.BOLD, 22));

        JPanel identity = new JPanel();
        identity.setOpaque(false);
        identity.setLayout(new BoxLayout(identity, BoxLayout.Y_AXIS));
        identity.add(kicker);
        identity.add(Box.createVerticalStrut(2));
        identity.add(title);
        identity.add(Box.createVerticalStrut(4));
        identity.add(status);

        JPanel header = new JPanel(new BorderLayout(14, 0));
        header.setOpaque(false);
        header.add(new JLabel(new ImageIcon(icon)), BorderLayout.WEST);
        header.add(identity, BorderLayout.CENTER);

        JLabel location = new JLabel("저장 위치: 게임 폴더의 data · 자동 저장");
        location.setForeground(MUTED);
        location.setFont(new Font("Malgun Gothic", Font.PLAIN, 11));

        JLabel hint = new JLabel("브라우저를 닫아도 이 창에서 안전하게 게임을 종료할 수 있습니다.");
        hint.setForeground(new Color(0x64748B));
        hint.setFont(new Font("Malgun Gothic", Font.PLAIN, 11));

        JPanel footerInfo = new JPanel();
        footerInfo.setOpaque(false);
        footerInfo.setLayout(new BoxLayout(footerInfo, BoxLayout.Y_AXIS));
        footerInfo.add(location);
        footerInfo.add(Box.createVerticalStrut(3));
        footerInfo.add(hint);

        JPanel controls = new JPanel(new GridLayout(1, 2, 10, 0));
        controls.setOpaque(false);
        controls.add(open);
        controls.add(quit);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        actions.add(controls);
        updateButton.setAlignmentX(JButton.CENTER_ALIGNMENT);
        updateButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        actions.add(Box.createVerticalStrut(10));
        actions.add(updateButton);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(actions, BorderLayout.NORTH);
        body.add(footerInfo, BorderLayout.SOUTH);

        JPanel panel = new JPanel(new BorderLayout(0, 22)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setPaint(new GradientPaint(0, 0, BG_TOP, 0, getHeight(), BG_BOTTOM));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.setPaint(new GradientPaint(0, 0, GOLD_LIGHT, getWidth(), 0, GOLD_DARK));
                    g2.fillRect(0, 0, getWidth(), 3);
                } finally {
                    g2.dispose();
                }
            }
        };
        panel.setBorder(BorderFactory.createEmptyBorder(24, 24, 18, 24));
        panel.add(header, BorderLayout.NORTH);
        panel.add(body, BorderLayout.SOUTH);
        return panel;
    }

    private static JButton launcherButton(String text, boolean primary, Runnable action) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int w = getWidth();
                    int h = getHeight();
                    boolean hovered = getModel().isRollover() || getModel().isPressed();
                    if (primary) {
                        Color c1 = hovered ? new Color(0xECC169) : GOLD_LIGHT;
                        Color c2 = hovered ? new Color(0xC68C30) : GOLD_DARK;
                        g2.setPaint(new GradientPaint(0, 0, c1, w, h, c2));
                        g2.fillRoundRect(0, 0, w, h, 10, 10);
                    } else {
                        g2.setColor(hovered ? SURFACE_HOVER : SURFACE);
                        g2.fillRoundRect(0, 0, w, h, 10, 10);
                        g2.setColor(hovered ? new Color(0x64748B) : BORDER);
                        g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
                    }
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        button.setUI(new BasicButtonUI());
        button.setFont(new Font("Malgun Gothic", Font.BOLD, 13));
        button.setForeground(primary ? new Color(0x0F172A) : INK);
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(164, 40));
        button.setRolloverEnabled(true);
        button.addActionListener(event -> action.run());
        return button;
    }

    private static BufferedImage gameIcon() {
        BufferedImage canvas = new BufferedImage(56, 56, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = canvas.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            try (InputStream stream = LocalGameLauncher.class.getResourceAsStream("/static/assets/building-story-emblem.png")) {
                if (stream != null) {
                    BufferedImage loaded = ImageIO.read(stream);
                    if (loaded != null) {
                        g2.setClip(new RoundRectangle2D.Double(0, 0, 56, 56, 14, 14));
                        g2.drawImage(loaded, 0, 0, 56, 56, null);
                        g2.setClip(null);
                        g2.setColor(new Color(216, 166, 76, 150));
                        g2.drawRoundRect(0, 0, 55, 55, 14, 14);
                        return canvas;
                    }
                }
            } catch (IOException ignored) {
            }
            g2.setPaint(new GradientPaint(0, 0, GOLD_LIGHT, 56, 56, GOLD_DARK));
            g2.fillRoundRect(0, 0, 56, 56, 14, 14);
            g2.setColor(new Color(0x0F172A));
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
            var metrics = g2.getFontMetrics();
            g2.drawString("B", (56 - metrics.stringWidth("B")) / 2,
                    (56 - metrics.getHeight()) / 2 + metrics.getAscent());
        } finally {
            g2.dispose();
        }
        return canvas;
    }

    private static void openBrowser(JFrame frame, URI address) {
        try {
            Desktop.getDesktop().browse(address);
        } catch (IOException | UnsupportedOperationException exception) {
            JOptionPane.showMessageDialog(frame, "브라우저에서 주소를 직접 여세요.\n" + address);
        }
    }

    private static void showError(String message) {
        JOptionPane.showMessageDialog(null, message, "건물주이야기", JOptionPane.ERROR_MESSAGE);
    }
}
