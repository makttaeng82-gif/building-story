package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Comparator;

@Service
@Transactional
public class StockLimitOrderService {
    private static final int MAX_ORDERS_PER_PLAYER = 15;

    public int maxOrdersPerPlayer() {
        return MAX_ORDERS_PER_PLAYER;
    }

    private final StockLimitOrderRepository limitOrderRepository;
    private final PlayerRepository playerRepository;
    private final StockService stockService;
    private final StockUniverseService stockUniverseService;
    private final StockLiquidityService stockLiquidityService;

    public StockLimitOrderService(
            StockLimitOrderRepository limitOrderRepository,
            PlayerRepository playerRepository,
            StockService stockService,
            StockUniverseService stockUniverseService,
            StockLiquidityService stockLiquidityService
    ) {
        this.limitOrderRepository = limitOrderRepository;
        this.playerRepository = playerRepository;
        this.stockService = stockService;
        this.stockUniverseService = stockUniverseService;
        this.stockLiquidityService = stockLiquidityService;
    }

    @Transactional(readOnly = true)
    public List<StockLimitOrder> ordersForPlayer(Player player) {
        return limitOrderRepository.findByPlayerOrderByIdDesc(player);
    }

    @Transactional(readOnly = true)
    public List<StockLimitOrder> ordersForStock(Player player, String stockKey) {
        return limitOrderRepository.findByPlayerAndStockKeyOrderByIdDesc(player, stockKey);
    }

    public String createOrder(long playerId, String stockKey, String orderType, long targetPrice, long quantity) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        if (!stockService.isUnlocked(player)) {
            return "주식 시장 해금 후 이용 가능";
        }
        if ("player-company".equals(stockKey)) {
            return "내 기업 주식은 예약 주문을 걸 수 없습니다";
        }
        Optional<StockSpec> specOpt = stockUniverseService.find(player, stockKey);
        if (specOpt.isEmpty()) {
            return "존재하지 않는 종목";
        }
        if (!StockLimitOrder.TYPE_BUY_LIMIT.equals(orderType)
                && !StockLimitOrder.TYPE_TAKE_PROFIT.equals(orderType)
                && !StockLimitOrder.TYPE_STOP_LOSS.equals(orderType)) {
            return "지원하지 않는 예약 유형";
        }
        if (targetPrice <= 0L || quantity <= 0L) {
            return "목표가와 수량은 1 이상이어야 합니다";
        }
        long registered = limitOrderRepository.countByPlayer(player);
        if (registered >= MAX_ORDERS_PER_PLAYER) {
            return "예약 주문은 최대 " + MAX_ORDERS_PER_PLAYER + "건까지 등록 가능합니다 · 등록 " + registered
                    + "건, 기존 예약을 취소한 뒤 다시 시도하세요";
        }
        StockSpec spec = specOpt.get();
        if (limitOrderRepository.existsByPlayerAndStockKeyAndOrderType(player, spec.key(), orderType)) {
            return "이미 이 종목에 같은 유형의 예약이 있습니다 · 기존 예약을 취소한 뒤 다시 등록하세요";
        }
        boolean buyLimit = StockLimitOrder.TYPE_BUY_LIMIT.equals(orderType);
        boolean takeProfit = StockLimitOrder.TYPE_TAKE_PROFIT.equals(orderType);
        long ownedQuantity = stockService.ownedQuantity(player, stockKey);
        if (!buyLimit && ownedQuantity <= 0L) {
            return "보유 수량이 있어야 익절/손절 예약을 등록할 수 있습니다";
        }
        if (!buyLimit && quantity > ownedQuantity) {
            return "보유 수량(" + ownedQuantity + "주)보다 많이 예약할 수 없습니다";
        }
        if (!buyLimit) {
            long alreadyReserved = limitOrderRepository.findByPlayerAndStockKeyOrderByIdDesc(player, spec.key()).stream()
                    .filter(order -> StockLimitOrder.TYPE_TAKE_PROFIT.equals(order.getOrderType())
                            || StockLimitOrder.TYPE_STOP_LOSS.equals(order.getOrderType()))
                    .mapToLong(StockLimitOrder::getQuantity)
                    .sum();
            if (alreadyReserved + quantity > ownedQuantity) {
                return "남은 매도 예약 가능 수량을 초과했습니다 · 보유 " + ownedQuantity + "주 / 기존 예약 "
                        + alreadyReserved + "주";
            }
        }
        long currentPrice = stockService.currentPriceForKey(player, stockKey);
        // 반대편 목표가는 다음 날 바로 체결된다. 그런 주문은 예약이 아니라 즉시 주문과 같으므로 막는다.
        if (buyLimit && targetPrice >= currentPrice) {
            return "목표가가 현재가(" + priceText(currentPrice) + ") 이상입니다 · 즉시 체결되는 주문은 예약으로 등록할 수 없습니다";
        }
        if (takeProfit && targetPrice <= currentPrice) {
            return "익절 목표가가 현재가(" + priceText(currentPrice) + ") 이하입니다 · 즉시 체결되는 주문은 예약으로 등록할 수 없습니다";
        }
        if (!buyLimit && !takeProfit && targetPrice >= currentPrice) {
            return "손절 목표가가 현재가(" + priceText(currentPrice) + ") 이상입니다 · 즉시 체결되는 주문은 예약으로 등록할 수 없습니다";
        }
        if (buyLimit) {
            long expectedCost = stockService.projectedBuyCost(currentPrice, quantity);
            if (expectedCost > player.getSecuritiesCash()) {
                return "예수금 부족 · 현재가 기준 필요 " + priceText(expectedCost)
                        + " / 보유 " + priceText(player.getSecuritiesCash());
            }
        }
        StockLimitOrder saved = limitOrderRepository.save(
                new StockLimitOrder(player, spec.key(), spec.name(), orderType, targetPrice, quantity)
        );
        return "예약 등록 · " + saved.getStockName() + " " + saved.typeLabel()
                + " (" + String.format("%,d원", targetPrice) + " · " + quantity + "주)";
    }

    public String cancelOrder(long playerId, long orderId) {
        return cancelOrder(playerId, orderId, false, null);
    }

    /**
     * 예약 주문을 취소한다. linkedOpposite가 true이고 익절·손절 예약이면 같은 종목의 반대 매도 예약도 함께 취소한다.
     * 반대 예약이 화면에서 본 oppositeOrderId와 다르면 다른 창에서 새로 건 예약이므로 아무것도 취소하지 않는다.
     */
    public String cancelOrder(long playerId, long orderId, boolean linkedOpposite, Long oppositeOrderId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<StockLimitOrder> orderOpt = limitOrderRepository.findById(orderId);
        if (orderOpt.isEmpty() || !orderOpt.get().getPlayer().getId().equals(player.getId())) {
            return "취소할 예약 주문이 없습니다";
        }
        StockLimitOrder order = orderOpt.get();
        String name = order.getStockName();
        String label = order.typeLabel();
        if (linkedOpposite
                && (StockLimitOrder.TYPE_TAKE_PROFIT.equals(order.getOrderType())
                || StockLimitOrder.TYPE_STOP_LOSS.equals(order.getOrderType()))) {
            String oppositeType = StockLimitOrder.TYPE_TAKE_PROFIT.equals(order.getOrderType())
                    ? StockLimitOrder.TYPE_STOP_LOSS
                    : StockLimitOrder.TYPE_TAKE_PROFIT;
            Optional<StockLimitOrder> opposite = limitOrderRepository
                    .findByPlayerAndStockKeyOrderByIdDesc(player, order.getStockKey()).stream()
                    .filter(candidate -> oppositeType.equals(candidate.getOrderType()))
                    .findFirst();
            if (opposite.isPresent()) {
                if (!opposite.get().getId().equals(oppositeOrderId)) {
                    return "연동 취소 보류 · 예약이 바뀌었습니다. 목록을 확인해 주세요";
                }
                String oppositeLabel = opposite.get().typeLabel();
                limitOrderRepository.delete(order);
                limitOrderRepository.delete(opposite.get());
                return "예약 연동 취소 · " + name + " " + label + "·" + oppositeLabel + " 2건";
            }
        }
        limitOrderRepository.delete(order);
        return "예약 취소 · " + name + " " + label;
    }

    public String processTriggeredOrders(Player player) {
        if (!stockService.isUnlocked(player)) {
            return "";
        }
        List<StockLimitOrder> orders = limitOrderRepository.findByPlayerOrderByIdDesc(player).reversed();
        if (orders.isEmpty()) {
            return "";
        }
        StringBuilder notices = new StringBuilder();
        for (StockLimitOrder order : orders) {
            if (order.getId() != null) {
                order = limitOrderRepository.findById(order.getId()).orElse(null);
                if (order == null) {
                    continue;
                }
            }
            long currentPrice = stockService.currentPriceForKey(player, order.getStockKey());
            if (!order.isTriggeredBy(currentPrice)) {
                continue;
            }
            if (StockLimitOrder.TYPE_BUY_LIMIT.equals(order.getOrderType())) {
                // 매도와 같이 유동성 소진은 대기하고, 매집 한도 초과·예수금 부족은 취소한다.
                StockService.BuyLimitCapacity capacity = stockService.buyLimitCapacity(player, order.getStockKey());
                if (capacity.remainingMarketQuantity() <= 0) {
                    limitOrderRepository.delete(order);
                    appendNotice(notices, "예약 미체결(취소): " + order.getStockName() + " (일반시장 매집 한도 초과)");
                    continue;
                }
                if (!capacity.canAffordOneShare()) {
                    limitOrderRepository.delete(order);
                    appendNotice(notices, "예약 미체결(취소): " + order.getStockName() + " (예수금 부족)");
                    continue;
                }
                if (capacity.availableLiquidity() <= 0) {
                    continue;
                }
                if (capacity.affordableQuantity() <= 0) {
                    limitOrderRepository.delete(order);
                    appendNotice(notices, "예약 미체결(취소): " + order.getStockName() + " (예수금 부족)");
                    continue;
                }
                long executable = Math.min(order.getQuantity(), capacity.affordableQuantity());
                var previousTier = stockService.shareholderTier(player, order.getStockKey());
                var result = stockService.buyStockFromLimitOrder(player, order.getStockKey(), executable);
                if (!result.succeeded()) {
                    limitOrderRepository.delete(order);
                    appendNotice(notices, "예약 미체결(취소): " + order.getStockName() + " (" + result.message() + ")");
                } else {
                    long remaining = order.getQuantity() - executable;
                    if (remaining > 0) {
                        order.keepRemainingQuantity(remaining);
                        appendNotice(notices, "예약 일부 체결: " + order.getStockName() + " 저점 매수 "
                                + executable + "주 (" + remaining + "주 대기)");
                    } else {
                        limitOrderRepository.delete(order);
                        appendNotice(notices, "예약 체결: " + order.getStockName() + " 저점 매수 " + executable + "주");
                    }
                    var tier = stockService.shareholderTier(player, order.getStockKey());
                    if (!tier.equals(previousTier)) {
                        appendNotice(notices, order.getStockName() + " " + tier.orElseThrow().title() + "가 됐습니다");
                    }
                }
            } else {
                appendNotice(notices, executeSellOrder(player, order));
            }
        }
        return notices.toString();
    }

    private String executeSellOrder(Player player, StockLimitOrder order) {
        String stockKey = order.getStockKey();
        long sellable = Math.min(order.getQuantity(), stockService.ownedQuantity(player, stockKey));
        if (sellable <= 0) {
            limitOrderRepository.delete(order);
            return "예약 미체결(취소): " + order.getStockName() + " (보유 주식 없음)";
        }
        long quantity = Math.min(sellable, stockLiquidityService.availableSellQuantity(player, stockKey));
        if (quantity <= 0) return "";
        var result = stockService.sellStockFromLimitOrder(player, stockKey, quantity);
        if (!result.succeeded()) {
            limitOrderRepository.delete(order);
            return "예약 미체결(취소): " + order.getStockName() + " (" + result.message() + ")";
        }
        long ownedAfterSale = stockService.ownedQuantity(player, stockKey);
        long remaining = Math.min(Math.max(0L, sellable - quantity), ownedAfterSale);
        String reservationNotice = reconcileSellOrdersAfterSale(player, order, remaining, ownedAfterSale);
        String message = remaining > 0
                ? "예약 일부 체결: " + order.getStockName() + " " + order.typeLabel() + " " + quantity + "주 (" + remaining + "주 대기)"
                : "예약 체결: " + order.getStockName() + " " + order.typeLabel() + " " + quantity + "주";
        return reservationNotice.isBlank() ? message : message + " · " + reservationNotice;
    }

    /**
     * 예약 매도 체결 직후 현재 주문의 잔량과 다른 익절·손절 예약을 실제 보유량에 맞춘다.
     * 현재 주문의 잔량을 우선 배정하고 나머지 예약은 오래된 순서로 남은 수량만 유지한다.
     */
    private String reconcileSellOrdersAfterSale(
            Player player,
            StockLimitOrder currentOrder,
            long currentRemaining,
            long ownedAfterSale
    ) {
        List<StockLimitOrder> sellOrders = limitOrderRepository
                .findByPlayerAndStockKeyOrderByIdDesc(player, currentOrder.getStockKey()).stream()
                .filter(order -> StockLimitOrder.TYPE_TAKE_PROFIT.equals(order.getOrderType())
                        || StockLimitOrder.TYPE_STOP_LOSS.equals(order.getOrderType()))
                .sorted(Comparator.comparing(StockLimitOrder::getId))
                .toList();
        long capacity = Math.max(0L, ownedAfterSale);
        long currentKeep = Math.min(Math.max(0L, currentRemaining), capacity);
        if (currentKeep <= 0L) {
            limitOrderRepository.delete(currentOrder);
        } else if (currentOrder.getQuantity() > currentKeep) {
            currentOrder.keepRemainingQuantity(currentKeep);
        }
        capacity -= currentKeep;
        int canceled = 0;
        int trimmedOrders = 0;
        long trimmedQuantity = 0L;
        for (StockLimitOrder order : sellOrders) {
            if (order == currentOrder || (currentOrder.getId() != null && currentOrder.getId().equals(order.getId()))) {
                continue;
            }
            long quantity = order.getQuantity();
            if (capacity <= 0L) {
                limitOrderRepository.delete(order);
                canceled++;
                continue;
            }
            if (quantity > capacity) {
                trimmedQuantity += quantity - capacity;
                order.keepRemainingQuantity(capacity);
                trimmedOrders++;
                capacity = 0L;
            } else {
                capacity -= quantity;
            }
        }
        if (canceled == 0 && trimmedOrders == 0) {
            return "";
        }
        List<String> parts = new java.util.ArrayList<>();
        if (canceled > 0) parts.add("취소 " + canceled + "건");
        if (trimmedOrders > 0) parts.add("수량 축소 " + trimmedOrders + "건(" + trimmedQuantity + "주 취소)");
        return "매도 예약 정리(" + String.join(" · ", parts) + ")";
    }

    private String priceText(long amount) {
        return String.format("%,d원", amount);
    }

    private void appendNotice(StringBuilder sb, String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(" · ");
        }
        sb.append(message);
    }
}
