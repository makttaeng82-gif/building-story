package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import com.game.buildingstory.domain.ListedCompanyValuationSnapshot;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.ListedCompanyValuationSnapshotRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.NpcCompanyListingRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StockCompanyNewsBalanceTests {
    private static final int QUARTERS = 8;
    private static final int SEEDS = 24;
    private final StockCatalog stocks = new StockCatalog();
    private final ListedCompanyFinancialCatalog profiles = new ListedCompanyFinancialCatalog();
    private final StockPriceModel priceModel = new StockPriceModel();

    @Test
    void pairedNewsScenariosKeepQuarterlyFinancesBalancedWithoutAmplifyingAverageMoves() {
        var previous = new Metrics();
        var updated = new Metrics();
        var catalog = new StockCompanyNewsCatalog(stocks);
        for (String key : List.of("bytecore", "goldenfood", "hubstore", "motorline", "linktel")) {
            StockSpec stock = stocks.find(key).orElseThrow();
            var events = catalog.all().stream()
                    .filter(event -> event.stockKey().equals(key))
                    .filter(event -> event.family().equals(StockCompanyNewsCatalog.CONTRACT_FAMILY)
                            || event.family().equals(StockCompanyNewsCatalog.OPERATIONS_FAMILY)
                            || event.family().equals(StockCompanyNewsCatalog.FINANCING_FAMILY))
                    .toList();
            assertThat(events).hasSize(3);
            for (long seed = 1; seed <= SEEDS; seed++) {
                simulate(stock, events, seed, false, previous);
                simulate(stock, events, seed, true, updated);
            }
        }
        assertThat(updated.followUps).isEqualTo(previous.followUps).isEqualTo(5 * SEEDS * QUARTERS);
        assertThat(updated.meanMove()).isLessThanOrEqualTo(previous.meanMove() + 0.25);
        previous.print("previous");
        updated.print("updated");
    }

    private void simulate(StockSpec stock, List<StockCompanyNewsDefinition> definitions, long seed,
                          boolean updated, Metrics metrics) {
        var player = new Player("news-balance", "hash");
        ReflectionTestUtils.setField(player, "id", seed);
        player.unlockStockContent();
        var companies = mock(ListedCompanyRepository.class);
        var reports = mock(ListedCompanyQuarterlyReportRepository.class);
        var snapshots = mock(ListedCompanyValuationSnapshotRepository.class);
        var initializer = new ListedCompanyService(stocks, profiles, companies, mock(OwnedStockRepository.class));
        when(companies.save(any(ListedCompany.class))).thenAnswer(call -> call.getArgument(0));
        var company = initializer.createNpcCandidate(player, stock);
        when(companies.findByPlayer(player)).thenReturn(List.of(company));
        when(companies.findByPlayerAndStockKey(player, stock.key())).thenReturn(Optional.of(company));
        var ledger = new ArrayList<ListedCompanyQuarterlyReport>();
        when(reports.save(any(ListedCompanyQuarterlyReport.class))).thenAnswer(call -> {
            ListedCompanyQuarterlyReport report = call.getArgument(0);
            ledger.addFirst(report);
            return report;
        });
        when(reports.findByListedCompanyOrderByFiscalPeriodIndexDesc(company)).thenAnswer(call -> List.copyOf(ledger));
        when(reports.findByListedCompany_PlayerOrderByFiscalPeriodIndexDesc(player)).thenAnswer(call -> List.copyOf(ledger));
        when(reports.findTop4ByListedCompanyOrderByFiscalPeriodIndexDesc(company))
                .thenAnswer(call -> List.copyOf(ledger.subList(0, Math.min(4, ledger.size()))));
        when(reports.findFirstByListedCompanyOrderByFiscalPeriodIndexDesc(company))
                .thenAnswer(call -> ledger.stream().findFirst());
        Map<Integer, ListedCompanyValuationSnapshot> values = new HashMap<>();
        when(snapshots.findByListedCompanyAndFiscalPeriodIndex(eq(company), anyInt()))
                .thenAnswer(call -> Optional.ofNullable(values.get(call.getArgument(1))));
        when(snapshots.save(any(ListedCompanyValuationSnapshot.class))).thenAnswer(call -> {
            ListedCompanyValuationSnapshot value = call.getArgument(0);
            values.put(value.getFiscalPeriodIndex(), value);
            return value;
        });
        var valuation = new ListedCompanyValuationService(reports, snapshots, new ListedCompanyValuationCatalog(), stocks);
        var regime = mock(StockMarketRegimeService.class);
        when(regime.consumeQuarterExposure(player)).thenReturn(new StockMarketRegimeService.RegimeExposure(0, 18, 0));
        var financial = new ListedCompanyFinancialService(mock(ListedCompanyService.class), companies, reports,
                profiles, valuation, stocks, regime, new StockMarketRegimeFinancialPolicy(), mock(StockDividendService.class),
                mock(StockNewsArticleRepository.class), mock(NpcCompanyListingRepository.class),
                mock(CompanyActivityService.class), mock(ProductLifecycleService.class));
        financial.ensureBaselineHistory(player);
        long startingRevenue = company.getQuarterlyRevenue();
        long close = stock.basePrice();
        var events = new Random(seed ^ stock.key().hashCode());
        var market = new Random(seed);

        // One forced publication per quarter isolates the change; this does not model publication frequency.
        for (int quarter = 0; quarter < QUARTERS; quarter++) {
            int start = GameCalendar.elapsedDay(quarter / 4 + 1, quarter % 4 * 3 + 1, 1);
            int end = GameCalendar.elapsedDay((quarter + 1) / 4 + 1, (quarter + 1) % 4 * 3 + 1, 1);
            int publish = start + 10 + Math.floorMod(1 - start, 5);
            int resolve = publish + 5 * events.nextInt(1, 4);
            int roll = events.nextInt(100);
            var event = definitions.get((int) (quarter + seed) % definitions.size());
            boolean confirmed = roll < event.confirmationChancePercent();
            var outcome = StockCompanyNewsOutcome.resolve(event.family(), roll, event.confirmationChancePercent());
            int rumorImpact = event.direction().signed(event.priceImpactBasisPoints());
            int followUp = updated ? outcome.priceImpactBasisPoints()
                    : (confirmed ? 1 : -1) * rumorImpact;
            var effect = updated ? outcome.financialEffect()
                    : confirmed ? event.financialEffect() : StockCompanyFinancialEffect.NONE;
            for (int day = start + 1; day <= end; day++) {
                player.advanceDay();
                long debtBeforeSettlement = company.getDebt();
                financial.settlePreviousQuarterIfDue(player);
                if (day == end && effect.debtFinancingBasisPoints() > 0) {
                    assertThat(ledger.getFirst().getInterestExpense()).isEqualTo(debtBeforeSettlement
                            * ListedCompanyFinancialService.QUARTERLY_INTEREST_BASIS_POINTS / 10_000);
                }
                if ((day - 1) % 5 != 0) continue;
                int rumor = day > publish && day <= publish + 10 && (!updated || day <= resolve)
                        ? rumorImpact : 0;
                int pressure = Math.clamp(rumor + (day == resolve + 5 ? followUp : 0), -400, 400);
                var result = priceModel.calculate(new StockPriceModel.Input(
                        close, values.get(company.getLatestSettledFiscalPeriod()).getFairValueBase(),
                        market.nextDouble(-1.5, 1.5) * stock.beta(),
                        market.nextDouble(-0.5, 0.5) * stock.industryBeta(), pressure / 100.0, 0,
                        company.consumePendingEarningsImpactBasisPoints(), stock.idiosyncraticVolatilityPercent(),
                        stock.riskType()), new Random(seed * 31 + day));
                close = result.close();
                if (day == resolve && !effect.equals(StockCompanyFinancialEffect.NONE)) {
                    long cashBefore = company.getCash();
                    long debtBefore = company.getDebt();
                    financial.applyCompanyNews(player, stock.key(), effect);
                    if (effect.debtFinancingBasisPoints() > 0) {
                        long revenue = company.getQuarterlyRevenue();
                        long borrowing = revenue * effect.debtFinancingBasisPoints() / 10_000;
                        long cashChange = borrowing + revenue * effect.immediateCashImpactBasisPoints() / 10_000;
                        assertThat(company.getCash()).isEqualTo(cashBefore + cashChange);
                        assertThat(company.getDebt()).isEqualTo(debtBefore + borrowing);
                    }
                }
                if (day == resolve + 5) metrics.recordFollowUp(result.totalChangePercent());
            }
            assertThat(company.hasBalancedFinancialPosition()).isTrue();
            if (ledger.getFirst().getNetIncome() < 0) metrics.lossQuarters++;
            if (company.getCash() == 0) metrics.cashDepletedQuarters++;
        }
        assertThat(ledger).hasSize(4 + QUARTERS);
        metrics.scenarios++;
        metrics.cash += (double) company.getCash() / startingRevenue;
        metrics.debt += (double) company.getDebt() / startingRevenue;
        metrics.assets += (double) company.getNetAssets() / startingRevenue;
    }

    private static class Metrics {
        int scenarios, followUps, largeMoves, lossQuarters, cashDepletedQuarters;
        double cash, debt, assets, sumAbsoluteMove, worstMove;

        void recordFollowUp(double move) {
            followUps++;
            sumAbsoluteMove += Math.abs(move);
            worstMove = Math.min(worstMove, move);
            if (Math.abs(move) >= 8) largeMoves++;
        }

        double meanMove() {
            return sumAbsoluteMove / followUps;
        }

        void print(String name) {
            System.out.printf(Locale.ROOT,
                    "%s: abs move %.3f%%, worst %.3f%%, moves >=8%% %d/%d, losses %d, zero cash %d,"
                            + " ending cash/debt/net assets (x starting quarterly revenue) %.3f/%.3f/%.3f%n",
                    name, meanMove(), worstMove, largeMoves, followUps, lossQuarters, cashDepletedQuarters,
                    cash / scenarios, debt / scenarios, assets / scenarios);
        }
    }
}
