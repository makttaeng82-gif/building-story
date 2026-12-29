package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.domain.StockTradeHistory;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import com.game.buildingstory.repo.StockTradeHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 확정 분기 배당을 개인 증권계좌에 지급하고 같은 날 배당락 가격을 반영한다. */
@Service
@Transactional
public class StockDividendService {
    private final StockCatalog stockCatalog;
    private final OwnedStockRepository ownedStockRepository;
    private final StockPriceHistoryRepository priceHistoryRepository;
    private final StockTradeHistoryRepository tradeHistoryRepository;
    private final StockLiquidityService stockLiquidityService;

    public StockDividendService(
            StockCatalog stockCatalog,
            OwnedStockRepository ownedStockRepository,
            StockPriceHistoryRepository priceHistoryRepository,
            StockTradeHistoryRepository tradeHistoryRepository,
            StockLiquidityService stockLiquidityService
    ) {
        this.stockCatalog = stockCatalog;
        this.ownedStockRepository = ownedStockRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.tradeHistoryRepository = tradeHistoryRepository;
        this.stockLiquidityService = stockLiquidityService;
    }

    public long payPersonalDividend(Player player, ListedCompany company, long dividendPerShare) {
        if (dividendPerShare <= 0) {
            return 0;
        }
        StockSpec stock = stockCatalog.find(company.getStockKey()).orElseThrow();
        StockPriceHistory latestPrice = priceHistoryRepository
                .findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, company.getStockKey())
                .orElse(null);
        // 상장 전 후보 기업도 재무 결산은 수행하지만 아직 거래가격과 개인 보유주식은 존재하지 않는다.
        if (latestPrice == null) {
            return 0;
        }
        latestPrice.applyDividendExDate(dividendPerShare);
        stockLiquidityService.rebase(player, company.getStockKey(), dividendPerShare);

        OwnedStock ownedStock = ownedStockRepository.findByPlayerAndStockKey(player, company.getStockKey()).orElse(null);
        long quantity = ownedStock == null ? 0 : ownedStock.getQuantity();
        if (quantity <= 0) {
            return 0;
        }
        long payment = Math.multiplyExact(dividendPerShare, quantity);
        // 주주총회 투표로 더 받는 몫은 내 배당에만 더한다. 회사 현금과 배당락 가격은 바뀌지 않는다.
        payment += payment * ownedStock.meetingDividendBonusPercent(
                company.getLatestSettledFiscalPeriod(), company.getIssuedShares()) / 100;
        player.addSecuritiesCash(payment);
        tradeHistoryRepository.save(new StockTradeHistory(
                player, stock.key(), stock.name(), "배당", quantity, payment / quantity,
                payment, 0, payment, 0, 0
        ));
        return payment;
    }
}
