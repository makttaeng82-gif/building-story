package com.game.buildingstory.repo;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLimitOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockLimitOrderRepository extends JpaRepository<StockLimitOrder, Long> {
    List<StockLimitOrder> findByPlayerOrderByIdDesc(Player player);

    List<StockLimitOrder> findByPlayerAndStockKeyOrderByIdDesc(Player player, String stockKey);

    long countByPlayer(Player player);

    boolean existsByPlayerAndStockKeyAndOrderType(Player player, String stockKey, String orderType);
}
