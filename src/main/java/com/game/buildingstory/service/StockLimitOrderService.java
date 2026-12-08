package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class StockLimitOrderService {
    private static final int MAX_ORDERS_PER_PLAYER = 15;

    private final StockLimitOrderRepository limitOrderRepository;
    private final PlayerRepository playerRepository;
    private final StockService stockService;
    private final StockUniverseService stockUniverseService;

    public StockLimitOrderService(
            StockLimitOrderRepository limitOrderRepository,
            PlayerRepository playerRepository,
            StockService stockService,
            StockUniverseService stockUniverseService
    ) {
        this.limitOrderRepository = limitOrderRepository;
        this.playerRepository = playerRepository;
        this.stockService = stockService;
        this.stockUniverseService = stockUniverseService;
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
        if (limitOrderRepository.countByPlayer(player) >= MAX_ORDERS_PER_PLAYER) {
            return "예약 주문은 최대 " + MAX_ORDERS_PER_PLAYER + "건까지 등록 가능합니다";
        }
        StockSpec spec = specOpt.get();
        if (!StockLimitOrder.TYPE_BUY_LIMIT.equals(orderType) && stockService.ownedQuantity(player, stockKey) <= 0L) {
            return "보유 수량이 있어야 익절/손절 예약을 등록할 수 있습니다";
        }
        StockLimitOrder saved = limitOrderRepository.save(
                new StockLimitOrder(player, spec.key(), spec.name(), orderType, targetPrice, quantity)
        );
        return "예약 등록 · " + saved.getStockName() + " " + saved.typeLabel()
                + " (" + String.format("%,d원", targetPrice) + " · " + quantity + "주)";
    }

    public String cancelOrder(long playerId, long orderId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Optional<StockLimitOrder> orderOpt = limitOrderRepository.findById(orderId);
        if (orderOpt.isEmpty() || !orderOpt.get().getPlayer().getId().equals(player.getId())) {
            return "취소할 예약 주문이 없습니다";
        }
        StockLimitOrder order = orderOpt.get();
        String name = order.getStockName();
        String label = order.typeLabel();
        limitOrderRepository.delete(order);
        return "예약 취소 · " + name + " " + label;
    }

    public String processTriggeredOrders(Player player) {
        if (!stockService.isUnlocked(player)) {
            return "";
        }
        List<StockLimitOrder> orders = limitOrderRepository.findByPlayerOrderByIdDesc(player);
        if (orders.isEmpty()) {
            return "";
        }
        StringBuilder notices = new StringBuilder();
        for (StockLimitOrder order : orders) {
            long currentPrice = stockService.currentPriceForKey(player, order.getStockKey());
            if (!order.isTriggeredBy(currentPrice)) {
                continue;
            }
            if (StockLimitOrder.TYPE_BUY_LIMIT.equals(order.getOrderType())) {
                var result = stockService.buyStockResult(player, order.getStockKey(), order.getQuantity());
                limitOrderRepository.delete(order);
                appendNotice(notices, result.succeeded()
                        ? "예약 체결 · " + order.getStockName() + " 저점 매수 " + order.getQuantity() + "주"
                        : "예약 미체결(취소) · " + order.getStockName() + " (" + result.message() + ")");
            } else {
                long owned = stockService.ownedQuantity(player, order.getStockKey());
                long sellQty = Math.min(order.getQuantity(), owned);
                limitOrderRepository.delete(order);
                if (sellQty <= 0L) {
                    appendNotice(notices, "예약 미체결(취소) · " + order.getStockName() + " (보유 주식 없음)");
                    continue;
                }
                var result = stockService.sellStockResult(player, order.getStockKey(), sellQty);
                appendNotice(notices, result.succeeded()
                        ? "예약 체결 · " + order.getStockName() + " " + order.typeLabel() + " " + sellQty + "주"
                        : "예약 미체결(취소) · " + order.getStockName() + " (" + result.message() + ")");
            }
        }
        return notices.toString();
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
