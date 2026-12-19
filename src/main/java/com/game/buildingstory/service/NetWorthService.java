package com.game.buildingstory.service;

import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NetWorthService {
    private final CityMarketIndexService cityMarket;
    private final StockService stocks;
    private final LoanService loans;

    public NetWorthService(CityMarketIndexService cityMarket, StockService stocks, LoanService loans) {
        this.cityMarket = cityMarket;
        this.stocks = stocks;
        this.loans = loans;
    }

    public Snapshot snapshot(Player player, List<OwnedBuilding> buildings) {
        long property = 0;
        long deposits = 0;
        for (OwnedBuilding building : buildings) {
            property += cityMarket.marketValue(player, building);
            deposits += building.getHeldDepositAmount();
        }
        return new Snapshot(player.getCash(), player.getSecuritiesCash(), property, stocks.heldMarketValue(player),
                loans.remainingPrincipal(player), deposits, stocks.pendingSubscriptionValue(player));
    }

    public record Snapshot(long cash, long securitiesCash, long buildingAssets, long stockAssets, long debt,
                           long depositLiability, long pendingSubscriptionAssets) {
        public long total() {
            return cash + securitiesCash + buildingAssets + stockAssets + pendingSubscriptionAssets
                    - debt - depositLiability;
        }
    }
}
