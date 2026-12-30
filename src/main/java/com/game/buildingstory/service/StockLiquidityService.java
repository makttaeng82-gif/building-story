package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLiquidityState;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.StockLiquidityStateRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;

/** 시점별 거래 가능 물량을 관리하고 시장가 주문의 평균 체결가와 최종 호가를 계산한다. */
@Service
@Transactional
public class StockLiquidityService {
    private final StockUniverseService stockUniverseService;
    private final StockLiquidityPolicy policy;
    private final StockLiquidityStateRepository stateRepository;
    private final StockPriceHistoryRepository priceRepository;
    private final ListedCompanyRepository listedCompanyRepository;

    public StockLiquidityService(
            StockUniverseService stockUniverseService,
            StockLiquidityPolicy policy,
            StockLiquidityStateRepository stateRepository,
            StockPriceHistoryRepository priceRepository,
            ListedCompanyRepository listedCompanyRepository
    ) {
        this.stockUniverseService = stockUniverseService;
        this.policy = policy;
        this.stateRepository = stateRepository;
        this.priceRepository = priceRepository;
        this.listedCompanyRepository = listedCompanyRepository;
    }

    @Transactional(readOnly = true)
    public boolean hasState(Player player, String stockKey) {
        return stateRepository.findByPlayerAndStockKey(player, stockKey).isPresent();
    }

    public void ensureInitialized(Player player) {
        java.util.Map<String, ListedCompany> companiesByKey = listedCompanyRepository.findByPlayer(player).stream()
                .collect(java.util.stream.Collectors.toMap(ListedCompany::getStockKey, java.util.function.Function.identity()));
        java.util.Map<String, StockLiquidityState> statesByKey = stateRepository.findByPlayer(player).stream()
                .collect(java.util.stream.Collectors.toMap(StockLiquidityState::getStockKey, java.util.function.Function.identity()));
        for (StockSpec stock : stockUniverseService.baseStocks(player)) {
            ListedCompany company = companiesByKey.get(stock.key());
            long tradableShares = company != null
                    ? Math.max(1L, company.getIssuedShares() - company.getFounderShares())
                    : stock.issuedShares();
            long currentCapacity = policy.capacity(stock, tradableShares);
            StockLiquidityState existing = statesByKey.get(stock.key());
            if (existing != null) {
                existing.updateCapacity(currentCapacity);
            } else {
                stateRepository.save(new StockLiquidityState(
                        player, stock.key(), currentCapacity, currentPrice(player, stock)
                ));
            }
        }
    }

    /** 모든 종목의 새 5일 캔들이 생성된 직후 유동성과 주문 충격 기준가를 초기화한다. */
    public void refreshAll(Player player) {
        refreshAll(player, java.util.Map.of());
    }

    /** 모든 종목의 새 5일 캔들이 생성된 직후 유동성과 주문 충격 기준가를 초기화한다. 인터뷰 종목만 매도 한도를 넓힌다. */
    public void refreshAll(Player player, java.util.Map<String, Double> sellLimitMultipliers) {
        java.util.List<StockSpec> baseStocks = stockUniverseService.baseStocks(player);
        java.util.Map<String, StockSpec> stocksByKey = baseStocks.stream()
                .collect(java.util.stream.Collectors.toMap(StockSpec::key, java.util.function.Function.identity()));
        java.util.Map<String, ListedCompany> companiesByKey = listedCompanyRepository.findByPlayer(player).stream()
                .collect(java.util.stream.Collectors.toMap(ListedCompany::getStockKey, java.util.function.Function.identity()));
        java.util.Map<String, StockLiquidityState> statesByKey = stateRepository.findByPlayer(player).stream()
                .collect(java.util.stream.Collectors.toMap(StockLiquidityState::getStockKey, java.util.function.Function.identity()));
        java.util.Map<String, Long> todayPrices = priceRepository
                .findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(player, java.util.List.of(player.getElapsedDays())).stream()
                .collect(java.util.stream.Collectors.toMap(
                        StockPriceHistory::getStockKey,
                        StockPriceHistory::getClosePrice,
                        (first, ignored) -> first
                ));
        for (StockSpec stock : baseStocks) {
            if (!statesByKey.containsKey(stock.key())) {
                long cap = capacityFromCompany(stock, companiesByKey.get(stock.key()));
                long price = todayPrices.containsKey(stock.key()) ? todayPrices.get(stock.key()) : currentPrice(player, stock);
                StockLiquidityState saved = stateRepository.save(new StockLiquidityState(player, stock.key(), cap, price));
                statesByKey.put(stock.key(), saved);
            }
        }
        for (StockLiquidityState state : statesByKey.values()) {
            StockSpec stock = stocksByKey.get(state.getStockKey());
            if (stock == null) {
                stock = stockUniverseService.find(player, state.getStockKey()).orElseThrow();
            }
            long baseCapacity = capacityFromCompany(stock, companiesByKey.get(stock.key()));
            double multiplier = sellLimitMultipliers == null
                    ? 1.0
                    : Math.max(1.0, sellLimitMultipliers.getOrDefault(state.getStockKey(), 1.0));
            long sellCapacity = Math.max(baseCapacity, Math.round(baseCapacity * multiplier));
            long price = todayPrices.containsKey(stock.key()) ? todayPrices.get(stock.key()) : currentPrice(player, stock);
            state.refresh(baseCapacity, sellCapacity, price, player.getElapsedDays());
        }
    }

    private long capacityFromCompany(StockSpec stock, ListedCompany company) {
        long tradableShares = company != null
                ? Math.max(1L, company.getIssuedShares() - company.getFounderShares())
                : stock.issuedShares();
        return policy.capacity(stock, tradableShares);
    }

    /** 배당락 시 기준가만 배당만큼 낮추고 누적 주문량과 한도는 유지한다. 상태가 아직 없으면 이미 배당락이 반영된 현재가로 초기화한다. */
    public void rebase(Player player, String stockKey, long dividendPerShare) {
        stateRepository.findByPlayerAndStockKey(player, stockKey).ifPresentOrElse(
                state -> state.rebaseReferencePrice(dividendPerShare),
                () -> requireState(player, stockKey)
        );
    }

    public long availableBuyQuantity(Player player, ListedCompany company) {
        StockLiquidityState state = requireState(player, company.getStockKey());
        long remainingFlow = state.getCapacity() - Math.max(0, state.getNetPlayerBuyQuantity());
        return Math.min(company.getMarketParticipantShares(), remainingFlow);
    }

    public long availableSellQuantity(Player player, String stockKey) {
        StockLiquidityState state = requireState(player, stockKey);
        return Math.max(0L, state.getSellCapacity() - Math.max(0, -state.getNetPlayerBuyQuantity()));
    }

    @Transactional(readOnly = true)
    public long baseCapacity(Player player, String stockKey) {
        return stateRepository.findByPlayerAndStockKey(player, stockKey)
                .map(StockLiquidityState::getCapacity)
                .orElseGet(() -> stockUniverseService.find(player, stockKey)
                        .map(stock -> capacity(player, stock))
                        .orElse(0L));
    }

    @Transactional(readOnly = true)
    public long sellCapacity(Player player, String stockKey) {
        return stateRepository.findByPlayerAndStockKey(player, stockKey)
                .map(StockLiquidityState::getSellCapacity)
                .orElseGet(() -> baseCapacity(player, stockKey));
    }

    public Execution preview(Player player, String stockKey, long signedQuantity) {
        StockLiquidityState state = requireState(player, stockKey);
        StockLiquidityPolicy.PriceImpact impact = policy.priceImpact(
                state.getCapacity(), state.getSellCapacity(), state.getNetPlayerBuyQuantity(), signedQuantity
        );
        long averagePrice = applyBasisPoints(state.getReferencePrice(), impact.averageBasisPoints());
        long finalPrice = applyBasisPoints(state.getReferencePrice(), impact.finalBasisPoints());
        return new Execution(Math.max(1L, averagePrice), Math.max(1L, finalPrice), impact.averageBasisPoints());
    }

    public void complete(Player player, String stockKey, long signedQuantity, Execution execution) {
        StockLiquidityState state = requireState(player, stockKey);
        state.applyNetBuyChange(signedQuantity);
        StockPriceHistory latest = priceRepository
                .findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, stockKey)
                .orElseThrow();
        latest.applyTradePrice(execution.finalPrice());
    }

    private StockLiquidityState requireState(Player player, String stockKey) {
        return stateRepository.findByPlayerAndStockKey(player, stockKey).orElseGet(() -> {
            StockSpec stock = stockUniverseService.find(player, stockKey).orElseThrow();
            return stateRepository.save(new StockLiquidityState(
                    player, stockKey, capacity(player, stock), currentPrice(player, stock)
            ));
        });
    }

    private long capacity(Player player, StockSpec stock) {
        long tradableShares = listedCompanyRepository.findByPlayerAndStockKey(player, stock.key())
                .map(company -> Math.max(1L, company.getIssuedShares() - company.getFounderShares()))
                .orElse(stock.issuedShares());
        return policy.capacity(stock, tradableShares);
    }

    private long currentPrice(Player player, StockSpec stock) {
        return priceRepository.findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, stock.key())
                .map(StockPriceHistory::getClosePrice)
                .orElse(stock.basePrice());
    }

    private long applyBasisPoints(long amount, int basisPoints) {
        return BigInteger.valueOf(amount)
                .multiply(BigInteger.valueOf(10_000L + basisPoints))
                .divide(BigInteger.valueOf(10_000L))
                .longValueExact();
    }

    public record Execution(long averagePrice, long finalPrice, int averageImpactBasisPoints) {
    }
}
