package com.game.buildingstory;

import com.game.buildingstory.domain.NpcCompanyListing;
import com.game.buildingstory.domain.NpcCompanyListingStage;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockLimitOrder;
import com.game.buildingstory.repo.NpcCompanyListingRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockLimitOrderRepository;
import com.game.buildingstory.service.ActionResult;
import com.game.buildingstory.service.NetWorthService;
import com.game.buildingstory.service.StockLimitOrderService;
import com.game.buildingstory.service.StockService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:stock-v053-audit;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class StockV053AuditRegressionTests {
    @Autowired private PlayerRepository playerRepository;
    @Autowired private OwnedStockRepository ownedStockRepository;
    @Autowired private StockLimitOrderRepository stockLimitOrderRepository;
    @Autowired private NpcCompanyListingRepository listingRepository;
    @Autowired private StockService stockService;
    @Autowired private StockLimitOrderService stockLimitOrderService;
    @Autowired private NetWorthService netWorthService;

    private Player createPlayer(String username) {
        Player player = new Player(username, "pw-hash");
        player.completeSecretaryProfileSetup();
        player.completeStory();
        player.unlockStockContent();
        player.addSecuritiesCash(1_000_000_000_000L);
        return playerRepository.save(player);
    }

    private OwnedStock giveShares(Player player, long quantity) {
        stockService.ensureMarketInitialized(player);
        long price = stockService.currentPriceForKey(player, "bytecore");
        if (price <= 0) {
            price = 10_000L;
        }
        OwnedStock stock = ownedStockRepository.findByPlayerAndStockKey(player, "bytecore")
                .orElseGet(() -> ownedStockRepository.save(new OwnedStock(player, "bytecore")));
        stock.buy(quantity, Math.multiplyExact(quantity, price));
        return ownedStockRepository.save(stock);
    }

    private StockLimitOrder saveSellOrder(Player player, String type, long quantity) {
        return stockLimitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", type, 1L, quantity));
    }

    @Test
    void manualFullSellCancelsBothSellReservationsAndRebuyDoesNotExecuteOldOrders() {
        Player player = createPlayer("audit053_stale_sell");
        giveShares(player, 100L);
        StockLimitOrder takeProfit = saveSellOrder(player, StockLimitOrder.TYPE_TAKE_PROFIT, 100L);
        StockLimitOrder stopLoss = saveSellOrder(player, StockLimitOrder.TYPE_STOP_LOSS, 50L);

        ActionResult sold = stockService.sellStockResult(player, "bytecore", 100L, 0L);

        assertThat(sold.succeeded()).isTrue();
        assertThat(sold.message()).contains("매도 예약 2건 취소");
        assertThat(stockLimitOrderRepository.findByPlayerAndStockKeyOrderByIdDesc(player, "bytecore")).isEmpty();
        assertThat(stockLimitOrderRepository.findById(takeProfit.getId())).isEmpty();
        assertThat(stockLimitOrderRepository.findById(stopLoss.getId())).isEmpty();

        giveShares(player, 100L);
        assertThat(stockLimitOrderService.processTriggeredOrders(player)).isBlank();
        assertThat(stockService.ownedQuantity(player, "bytecore")).isEqualTo(100L);
    }

    @Test
    void partialSellTrimsSellReservationsByOldestOrderWithoutTouchingBuyLimit() {
        Player player = createPlayer("audit053_partial_sell_trim");
        giveShares(player, 100L);
        StockLimitOrder takeProfit = saveSellOrder(player, StockLimitOrder.TYPE_TAKE_PROFIT, 60L);
        StockLimitOrder stopLoss = saveSellOrder(player, StockLimitOrder.TYPE_STOP_LOSS, 40L);
        StockLimitOrder buyLimit = stockLimitOrderRepository.save(new StockLimitOrder(
                player, "bytecore", "바이트코어", StockLimitOrder.TYPE_BUY_LIMIT, 1L, 30L));

        ActionResult sold = stockService.sellStockResult(player, "bytecore", 20L, 0L);

        assertThat(sold.succeeded()).isTrue();
        assertThat(sold.message()).contains("매도 예약 정리", "수량 축소 1건");
        assertThat(stockLimitOrderRepository.findById(takeProfit.getId()).orElseThrow().getQuantity()).isEqualTo(60L);
        assertThat(stockLimitOrderRepository.findById(stopLoss.getId()).orElseThrow().getQuantity()).isEqualTo(20L);
        assertThat(stockLimitOrderRepository.findById(buyLimit.getId()).orElseThrow().getQuantity()).isEqualTo(30L);
        assertThat(stockService.ownedQuantity(player, "bytecore")).isEqualTo(80L);
    }

    @Test
    void sellingReservationsCannotExceedOwnedQuantityAtRegistration() {
        Player player = createPlayer("audit053_sell_reserve_limit");
        giveShares(player, 100L);
        long price = stockService.currentPriceForKey(player, "bytecore");
        assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore",
                StockLimitOrder.TYPE_TAKE_PROFIT, price + 1_000L, 60L)).contains("예약 등록");
        assertThat(stockLimitOrderService.createOrder(player.getId(), "bytecore",
                StockLimitOrder.TYPE_STOP_LOSS, Math.max(1L, price - 1_000L), 50L))
                .contains("남은 매도 예약 가능 수량");
    }

    @Test
    void orderPreviewUsesExactCostBasisAndPostTradePricesForBuyAndSell() {
        Player player = createPlayer("audit053_preview_cost");
        OwnedStock owned = giveShares(player, 100L);
        stockService.ensureMarketInitialized(player);
        long ownedCost = owned.getTotalCostBasis();

        StockService.StockOrderPreview buyPreview = stockService.orderPreview(player, "buy", "bytecore", 50L);

        assertThat(buyPreview.valid()).isTrue();
        assertThat(buyPreview.ownedQuantity()).isEqualTo(100L);
        assertThat(buyPreview.ownedTotalCostBasis()).isEqualTo(ownedCost);
        assertThat(buyPreview.postTradeQuantity()).isEqualTo(150L);
        assertThat(buyPreview.postTradeTotalCostBasis()).isEqualTo(ownedCost + buyPreview.netAmount());
        assertThat(buyPreview.postTradeAveragePrice()).isEqualTo((ownedCost + buyPreview.netAmount()) / 150L);
        assertThat(buyPreview.postTradeValuationPrice()).isEqualTo(buyPreview.finalPrice());
        assertThat(buyPreview.postTradeValuationProfit())
                .isEqualTo(buyPreview.finalPrice() * 150L - buyPreview.postTradeTotalCostBasis());

        StockService.StockOrderPreview sellPreview = stockService.orderPreview(player, "sell", "bytecore", 50L);
        long expectedSoldCost = BigInteger.valueOf(ownedCost)
                .multiply(BigInteger.valueOf(50L))
                .divide(BigInteger.valueOf(100L))
                .longValueExact();

        assertThat(sellPreview.valid()).isTrue();
        assertThat(sellPreview.soldCostBasis()).isEqualTo(expectedSoldCost);
        assertThat(sellPreview.realizedProfit()).isEqualTo(sellPreview.netAmount() - expectedSoldCost);
        assertThat(sellPreview.postTradeQuantity()).isEqualTo(50L);
        assertThat(sellPreview.postTradeTotalCostBasis()).isEqualTo(ownedCost - expectedSoldCost);
        assertThat(sellPreview.postTradeAveragePrice()).isEqualTo((ownedCost - expectedSoldCost) / 50L);
        assertThat(sellPreview.postTradeValuationPrice()).isEqualTo(sellPreview.finalPrice());
        assertThat(sellPreview.postTradeValuationProfit())
                .isEqualTo(sellPreview.finalPrice() * 50L - (ownedCost - expectedSoldCost));
    }

    @Test
    void pendingIpoSubscriptionIsIncludedInNetWorthUntilSettled() {
        Player player = createPlayer("audit053_ipo_pending");
        NpcCompanyListing listing = new NpcCompanyListing(player, "bytecore", 10);
        listing.advanceTo(NpcCompanyListingStage.ANNOUNCED);
        listing.advanceTo(NpcCompanyListingStage.INFORMATION_PUBLISHED);
        listing.advanceTo(NpcCompanyListingStage.REVIEWED);
        listing.confirmOffer(10_000L, 1_000);
        listing.subscribe(100L, 1_000_000L, 20_000L);
        listing = listingRepository.saveAndFlush(listing);

        NetWorthService.Snapshot pending = netWorthService.snapshot(player, List.of());

        assertThat(pending.pendingSubscriptionAssets()).isEqualTo(1_000_000L);
        assertThat(pending.total()).isEqualTo(player.getCash() + player.getSecuritiesCash() + 1_000_000L);

        listing.settleSubscription(0L, 1_000_000L);
        listingRepository.saveAndFlush(listing);
        NetWorthService.Snapshot settled = netWorthService.snapshot(player, List.of());

        assertThat(settled.pendingSubscriptionAssets()).isZero();
        assertThat(settled.total()).isEqualTo(player.getCash() + player.getSecuritiesCash());
    }
}
