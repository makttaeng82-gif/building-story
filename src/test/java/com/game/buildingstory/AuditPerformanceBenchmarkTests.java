package com.game.buildingstory;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.web.SessionKeys;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:audit-perf-bench;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class AuditPerformanceBenchmarkTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private GameService gameService;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private record Metric(String name, long sqlCount, double p50Ms, double p95Ms, int samples) {}

    @Test
    void measureAuditPerformanceBaseline() throws Exception {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);

        // 1. 해금 전 신규 도시 계정
        Player freshPlayer = createPlayer("perf_fresh_city", false, false, 32_000_000L, 0L);
        MockHttpSession freshSession = sessionFor(freshPlayer);
        // 최초 진입 (정부지원금 및 매물 생성 포함)
        mockMvc.perform(get("/main").session(freshSession)).andExpect(status().isOk());

        Metric cityRevisit = measureRepeated(stats, "신규 도시 재방문 (해금 전)", 3, 15, () ->
                mockMvc.perform(get("/main").session(freshSession)).andExpect(status().isOk()));
        Metric marketRefresh = measureRepeated(stats, "매물만 갱신 (/market/current)", 3, 15, () ->
                mockMvc.perform(get("/market/current").session(freshSession)).andExpect(status().isOk()));

        // 2. 주식 + 기업 해금 계정 (현금 1조원, 예수금 1조원)
        Player richPlayer = createPlayer("perf_rich_stock", true, true, 1_000_000_000_000L, 1_000_000_000_000L);
        MockHttpSession richSession = sessionFor(richPlayer);

        // 주식 최초 진입 (시장 초기화 포함)
        stats.clear();
        long t0 = System.nanoTime();
        mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "bytecore").session(richSession))
                .andExpect(status().isOk());
        double stockInitMs = (System.nanoTime() - t0) / 1_000_000.0;
        long stockInitSql = stats.getPrepareStatementCount();
        Metric stockInit = new Metric("주식 최초 진입 (초기화 포함)", stockInitSql, stockInitMs, stockInitMs, 1);

        // 주식 재방문
        Metric stockRevisit = measureRepeated(stats, "주식 재방문 (bytecore)", 3, 15, () ->
                mockMvc.perform(get("/main").param("view", "stocks").param("stockKey", "bytecore").session(richSession))
                        .andExpect(status().isOk()));

        // 기업 설립 화면 재방문
        Metric companyRevisit = measureRepeated(stats, "기업 설립 화면 재방문", 3, 15, () ->
                mockMvc.perform(get("/main").param("view", "company").session(richSession))
                        .andExpect(status().isOk()));

        // 바이트코어 매수 요청 (주문 경로 별도 측정)
        Metric stockBuy = measureRepeated(stats, "바이트코어 매수 (POST /stocks/bytecore/buy)", 1, 10, () ->
                mockMvc.perform(post("/stocks/bytecore/buy")
                                .param("quantity", "10")
                                .session(richSession))
                        .andExpect(status().is3xxRedirection()));

        // 바이트코어 JSON 주문 요청 (/stocks/bytecore/order)
        Metric stockOrderJson = measureRepeated(stats, "바이트코어 매수 JSON (POST /stocks/bytecore/order)", 1, 10, () ->
                mockMvc.perform(post("/stocks/bytecore/order")
                                .param("side", "buy")
                                .param("quantity", "10")
                                .session(richSession))
                        .andExpect(status().isOk()));

        System.out.println("=== AUDIT PERFORMANCE BENCHMARK ===");
        for (Metric m : List.of(cityRevisit, marketRefresh, stockInit, stockRevisit, companyRevisit, stockBuy, stockOrderJson)) {
            System.out.printf("METRIC | %s | SQL=%d | p50=%.2fms | p95=%.2fms | n=%d%n",
                    m.name(), m.sqlCount(), m.p50Ms(), m.p95Ms(), m.samples());
        }
        System.out.println("=== END AUDIT PERFORMANCE BENCHMARK ===");
    }

    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    private Metric measureRepeated(Statistics stats, String name, int warmup, int iterations, Action action) throws Exception {
        for (int i = 0; i < warmup; i++) {
            action.run();
        }
        List<Double> times = new ArrayList<>(iterations);
        long lastSql = 0;
        for (int i = 0; i < iterations; i++) {
            stats.clear();
            long start = System.nanoTime();
            action.run();
            double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
            lastSql = stats.getPrepareStatementCount();
            times.add(elapsedMs);
        }
        Collections.sort(times);
        double p50 = percentile(times, 0.50);
        double p95 = percentile(times, 0.95);
        return new Metric(name, lastSql, p50, p95, iterations);
    }

    private double percentile(List<Double> sorted, double p) {
        if (sorted.isEmpty()) return 0;
        int idx = (int) Math.ceil(p * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(idx, sorted.size() - 1)));
    }

    private Player createPlayer(String username, boolean unlockStock, boolean unlockCompany, long cash, long securitiesCash) {
        Player player = new Player(username, "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        if (cash > player.getCash()) {
            player.addCash(cash - player.getCash());
        }
        if (securitiesCash > 0) {
            player.addSecuritiesCash(securitiesCash);
        }
        if (unlockStock) {
            player.unlockStockContent();
        }
        if (unlockCompany) {
            player.unlockCompanyContent();
        }
        return playerRepository.save(player);
    }

    private MockHttpSession sessionFor(Player player) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
        return session;
    }
}
