package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import com.game.buildingstory.domain.NpcCompanyListingStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.NpcCompanyListingRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.Random;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

/** 상장기업의 분기 손익과 재무상태를 계산하고 확정 이력으로 저장한다. */
@Service
@Transactional
public class ListedCompanyFinancialService {
    static final int QUARTERLY_INTEREST_BASIS_POINTS = 100;
    private static final int CORPORATE_TAX_BASIS_POINTS = 2_200;
    private static final int REBUILD_INVESTMENT_PERCENT = 30;
    private static final int REBUILD_ASSET_SALE_BASIS_POINTS = 400;
    private static final int REBUILD_REVENUE_LOSS_BASIS_POINTS = 500;

    private final ListedCompanyService listedCompanyService;
    private final ListedCompanyRepository listedCompanyRepository;
    private final ListedCompanyQuarterlyReportRepository reportRepository;
    private final ListedCompanyFinancialCatalog financialCatalog;
    private final ListedCompanyValuationService valuationService;
    private final StockCatalog stockCatalog;
    private final StockMarketRegimeService marketRegimeService;
    private final StockMarketRegimeFinancialPolicy marketRegimeFinancialPolicy;
    private final StockDividendService stockDividendService;
    private final StockNewsArticleRepository newsRepository;
    private final NpcCompanyListingRepository npcListingRepository;
    private final CompanyActivityService companyActivityService;
    private final ProductLifecycleService productLifecycleService;
    private final CompanyStandingService standingService;
    private final Random random = new Random();
    private boolean oneTimeEarningsShockEnabled = true;

    public ListedCompanyFinancialService(
            ListedCompanyService listedCompanyService,
            ListedCompanyRepository listedCompanyRepository,
            ListedCompanyQuarterlyReportRepository reportRepository,
            ListedCompanyFinancialCatalog financialCatalog,
            ListedCompanyValuationService valuationService,
            StockCatalog stockCatalog,
            StockMarketRegimeService marketRegimeService,
            StockMarketRegimeFinancialPolicy marketRegimeFinancialPolicy,
            StockDividendService stockDividendService,
            StockNewsArticleRepository newsRepository,
            NpcCompanyListingRepository npcListingRepository,
            CompanyActivityService companyActivityService,
            ProductLifecycleService productLifecycleService,
            CompanyStandingService standingService
    ) {
        this.listedCompanyService = listedCompanyService;
        this.listedCompanyRepository = listedCompanyRepository;
        this.reportRepository = reportRepository;
        this.financialCatalog = financialCatalog;
        this.valuationService = valuationService;
        this.stockCatalog = stockCatalog;
        this.marketRegimeService = marketRegimeService;
        this.marketRegimeFinancialPolicy = marketRegimeFinancialPolicy;
        this.stockDividendService = stockDividendService;
        this.newsRepository = newsRepository;
        this.npcListingRepository = npcListingRepository;
        this.companyActivityService = companyActivityService;
        this.productLifecycleService = productLifecycleService;
        this.standingService = standingService;
    }

    /**
     * 확정된 업종 사건을 해당 업종의 모든 기업 전망과 다음 실제 결산에 반영한다.
     * 전망과 실제값을 함께 움직여 뉴스가 단순한 주가 보정치로 끝나지 않게 한다.
     */
    public void applyIndustryNews(Player player, String industry, int revenueImpactBasisPoints) {
        if (revenueImpactBasisPoints == 0) {
            return;
        }
        var targetKeys = stockCatalog.all().stream()
                .filter(stock -> stock.industry().equals(industry))
                .map(StockSpec::key)
                .collect(java.util.stream.Collectors.toSet());
        var costs = industryCosts(player, FiscalQuarter.currentPeriodIndex(player)).getOrDefault(industry, IndustryCosts.NONE);
        for (ListedCompany company : listedCompanyRepository.findByPlayer(player)) {
            if (!targetKeys.contains(company.getStockKey())) {
                continue;
            }
            company.registerIndustryRevenueImpact(revenueImpactBasisPoints);
            long currentExpectation = Math.max(1, company.getExpectedRevenue());
            long revisedRevenue = Math.max(1, scale(currentExpectation, 10_000 + revenueImpactBasisPoints));
            company.reviseExpectedResults(
                    revisedRevenue,
                    expectedNetIncome(revisedRevenue, company, company.getDebt(),
                            company.getPendingCompanyOperatingExpenseImpactBasisPoints(), costs)
            );
        }
    }

    /** 확정 기업 사건을 대상 기업 한 곳의 전망, 다음 결산과 현재 재무상태에 반영한다. */
    public AppliedCompanyNews applyCompanyNews(Player player, String stockKey, StockCompanyFinancialEffect effect) {
        ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(player, stockKey).orElseThrow();
        int previousRevenueImpact = company.getPendingCompanyRevenueImpactBasisPoints();
        int previousExpenseImpact = company.getPendingCompanyOperatingExpenseImpactBasisPoints();
        long previousCash = company.getCash();
        long previousDebt = company.getDebt();
        company.registerCompanyOperatingImpact(
                effect.revenueImpactBasisPoints(),
                effect.operatingExpenseImpactBasisPoints()
        );

        long revenueBase = Math.max(1, company.getQuarterlyRevenue());
        company.applyDebtFinancing(scale(revenueBase, Math.max(0, effect.debtFinancingBasisPoints())));
        company.applyImmediateProfitOrLoss(scale(revenueBase, effect.immediateCashImpactBasisPoints()));

        long revisedRevenue = Math.max(1, scale(
                Math.max(1, company.getExpectedRevenue()),
                10_000 + effect.revenueImpactBasisPoints()
        ));
        String industry = stockCatalog.find(stockKey).orElseThrow().industry();
        var costs = industryCosts(player, FiscalQuarter.currentPeriodIndex(player)).getOrDefault(industry, IndustryCosts.NONE);
        company.reviseExpectedResults(
                revisedRevenue,
                expectedNetIncome(
                        revisedRevenue,
                        company,
                        company.getDebt(),
                        company.getPendingCompanyOperatingExpenseImpactBasisPoints(),
                        costs
                )
        );
        if (!company.hasBalancedFinancialPosition()) {
            throw new IllegalStateException("기업 사건 반영 후 재무상태표가 일치하지 않습니다.");
        }
        return new AppliedCompanyNews(new StockCompanyFinancialEffect(
                company.getPendingCompanyRevenueImpactBasisPoints() - previousRevenueImpact,
                company.getPendingCompanyOperatingExpenseImpactBasisPoints() - previousExpenseImpact,
                effect.immediateCashImpactBasisPoints(), effect.debtFinancingBasisPoints()),
                company.getCash() - previousCash, company.getDebt() - previousDebt);
    }

    /**
     * 확정된 시장 소식을 회사 재무에 잇는다. 실적 전망은 고치지 않아서 차이는 다음 실적 발표에서 드러난다.
     * 금리가 바뀌면 기사에 적을 이자율 변화를 돌려준다.
     */
    public Optional<String> applyMarketNews(Player player, String eventKey) {
        List<ListedCompany> companies = listedCompanyRepository.findByPlayer(player);
        for (ListedCompany company : companies) {
            stockCatalog.find(company.getStockKey()).ifPresent(stock ->
                    favor(company, NewsDifferencePolicy.industrySide(eventKey, stock.industry())));
        }
        Optional<String> change = interestChangeText(player, eventKey);
        change.ifPresent(text -> {
            int after = marketRegimeService.changeInterest(player, NewsDifferencePolicy.interestChange(eventKey));
            companies.forEach(company -> company.changeInterest(after));
        });
        return change;
    }

    /** 이 소식이 확정되면 상장기업의 분기 이자율이 어떻게 바뀌는지 보여준다. 금리 소식이 아니면 비어 있다. */
    @Transactional(readOnly = true)
    public Optional<String> interestChangeText(Player player, String eventKey) {
        int change = NewsDifferencePolicy.interestChange(eventKey);
        if (change == 0) {
            return Optional.empty();
        }
        int before = marketRegimeService.interestBasisPoints(player);
        int after = NewsDifferencePolicy.changedInterest(before, change);
        return Optional.of(before == after ? String.format(Locale.ROOT, "%.2f%% 유지", before / 100.0)
                : String.format(Locale.ROOT, "%.2f%% → %.2f%%", before / 100.0, after / 100.0));
    }

    /** 확정된 업종 소식을 같은 업종 회사들이 얼마나 잘 견디는지 나눈다. */
    public void applyIndustryDifference(Player player, StockIndustryNewsDefinition definition) {
        List<ListedCompany> companies = listedCompanyRepository.findByPlayer(player).stream()
                .filter(company -> stockCatalog.find(company.getStockKey())
                        .filter(stock -> stock.industry().equals(definition.industry())).isPresent())
                .toList();
        CompanyStandings standings = standingService.standings(player)
                .among(companies.stream().map(ListedCompany::getStockKey).toList());
        CompanyMetric metric = NewsDifferencePolicy.industryMetric(definition);
        companies.forEach(company -> favor(company,
                NewsDifferencePolicy.industrySideSign(definition) * standings.side(metric, company.getStockKey())));
    }

    private void favor(ListedCompany company, int side) {
        if (side != 0 && company.isFinancialInitialized()) {
            company.registerCompanyOperatingImpact(0, -side * NewsDifferencePolicy.OPERATING_EXPENSE_BASIS_POINTS);
        }
    }

    public record AppliedCompanyNews(StockCompanyFinancialEffect effect, long cashChange, long debtChange) {}

    void refreshIndustryCostForecast(Player player, String industry) {
        var costs = industryCosts(player, FiscalQuarter.currentPeriodIndex(player)).getOrDefault(industry, IndustryCosts.NONE);
        for (ListedCompany company : listedCompanyRepository.findByPlayer(player)) {
            if (stockCatalog.find(company.getStockKey()).filter(stock -> stock.industry().equals(industry)).isEmpty()) {
                continue;
            }
            long revenue = company.getExpectedRevenue();
            company.reviseExpectedResults(revenue, expectedNetIncome(revenue, company, company.getDebt(),
                    company.getPendingCompanyOperatingExpenseImpactBasisPoints(), costs));
        }
    }

    /** 경영 결정으로 회사의 비용률·성장률·부채가 바뀐 뒤, 다음 실적 전망을 새 숫자로 맞춘다. */
    void reforecast(Player player, ListedCompany company, int annualGrowthChange) {
        String industry = stockCatalog.find(company.getStockKey()).orElseThrow().industry();
        var costs = industryCosts(player, FiscalQuarter.currentPeriodIndex(player)).getOrDefault(industry, IndustryCosts.NONE);
        long revenue = Math.max(1, scale(Math.max(1, company.getExpectedRevenue()), 10_000 + annualGrowthChange / 4));
        company.reviseExpectedResults(revenue, expectedNetIncome(revenue, company, company.getDebt(),
                company.getPendingCompanyOperatingExpenseImpactBasisPoints(), costs));
        if (!company.hasBalancedFinancialPosition()) {
            throw new IllegalStateException("경영 결정 반영 후 재무상태표가 일치하지 않습니다.");
        }
    }

    /**
     * 분기가 바뀐 뒤 첫 시장 갱신일에 직전 분기를 한 번만 결산한다.
     * 실적 공개와 주가 반영이 같은 날이어야 공개된 실적을 보고 먼저 사 두는 허점이 없다.
     * 조회할 때 계산하지 않으므로 새로고침이나 화면 이동으로 실적이 달라지지 않는다.
     */
    public int settlePreviousQuarterIfDue(Player player) {
        if (!player.isStockContentUnlocked()) {
            return 0;
        }
        int fiscalPeriodIndex = FiscalQuarter.currentPeriodIndex(player) - 1;
        listedCompanyService.ensureCompaniesInitialized(player);
        List<ListedCompany> companies = listedCompanyRepository.findByPlayer(player);
        if (companies.stream().allMatch(company -> !financialCatalog.supports(company.getStockKey())
                || company.getLatestSettledFiscalPeriod() >= fiscalPeriodIndex)) {
            return 0;
        }
        ensureBaselineHistory(player);
        List<ListedCompany> companiesToSettle = companies.stream()
                .filter(company -> financialCatalog.supports(company.getStockKey()))
                .filter(company -> company.getLatestSettledFiscalPeriod() < fiscalPeriodIndex)
                .filter(company -> !reportRepository.existsByListedCompanyAndFiscalPeriodIndex(company, fiscalPeriodIndex))
                .toList();
        if (companiesToSettle.isEmpty()) {
            return 0;
        }
        StockMarketRegimeService.RegimeExposure regimeExposure = marketRegimeService.consumeQuarterExposure(player);
        publishIndicators(player, regimeExposure, fiscalPeriodIndex);
        var settledCosts = industryCosts(player, fiscalPeriodIndex);
        var nextCosts = industryCosts(player, fiscalPeriodIndex + 1);
        Map<String, Integer> listingDays = new HashMap<>();
        if (FiscalQuarter.quarter(fiscalPeriodIndex) == 4) {
            stockCatalog.initial().forEach(stock -> listingDays.put(stock.key(), 0));
            npcListingRepository.findByPlayerAndStage(player, NpcCompanyListingStage.LISTED)
                    .forEach(listing -> listingDays.put(listing.getStockKey(), listing.getListedElapsedDay()));
        }
        int settledCount = 0;
        CompanyStandings standings = standingService.standings(player);
        int interest = marketRegimeService.interestBasisPoints(player);
        for (ListedCompany company : companiesToSettle) {
            String industry = stockCatalog.find(company.getStockKey()).orElseThrow().industry();
            company.changeInterest(interest);
            StockMarketRegimeFinancialPolicy.FinancialImpact regimeImpact =
                    marketRegimeFinancialPolicy.impact(regimeExposure, industry);
            settleCompany(player, company, fiscalPeriodIndex, regimeImpact,
                    settledCosts.getOrDefault(industry, IndustryCosts.NONE), nextCosts.getOrDefault(industry, IndustryCosts.NONE),
                    listingDays.get(company.getStockKey()),
                    CompanyStandingService.upturnPercent(standings, company.getStockKey()));
            settledCount++;
        }
        return settledCount;
    }

    private void publishIndicators(Player player, StockMarketRegimeService.RegimeExposure exposure, int fiscalPeriodIndex) {
        if (exposure.totalUpdates() == 0) {
            return;
        }
        var indicators = EconomicIndicators.from(exposure, new Random());
        var definition = indicators.news(fiscalPeriodIndex);
        newsRepository.save(new StockNewsArticle(player, definition, definition.variants().getFirst(), player.getElapsedDays()));
        marketRegimeService.recordIndicators(player, indicators.summary());
    }

    @Transactional(readOnly = true)
    public Optional<ListedCompanyQuarterlyReport> latestReport(ListedCompany company) {
        return reportRepository.findFirstByListedCompanyOrderByFiscalPeriodIndexDesc(company);
    }

    @Transactional(readOnly = true)
    public List<ListedCompanyQuarterlyReport> recentReports(ListedCompany company) {
        return reportRepository.findTop4ByListedCompanyOrderByFiscalPeriodIndexDesc(company);
    }

    @Transactional(readOnly = true)
    public List<ListedCompanyQuarterlyReport> dividendReports(ListedCompany company, int listingDay) {
        return reportRepository.findByListedCompanyAndPublishedElapsedDayGreaterThanOrderByFiscalPeriodIndexDesc(
                company, listingDay).stream().filter(report -> !report.isBaselineHistory()).toList();
    }

    /**
     * 주식 개방 시점에도 TTM 지표를 계산할 수 있도록 게임 시작 이전 4개 분기를 만든다.
     * 기준 실적은 재무 이벤트나 배당을 발생시키지 않고, 실제 발표가 쌓이면 최근 4분기에서 자연스럽게 밀려난다.
     */
    public void ensureBaselineHistory(Player player) {
        List<ListedCompany> companies = listedCompanyRepository.findByPlayer(player);
        Map<String, Long> reportCounts = new HashMap<>();
        Map<String, Integer> latestReportPeriod = new HashMap<>();
        for (Object[] row : reportRepository.summarizeByPlayer(player)) {
            String key = (String) row[0];
            reportCounts.put(key, ((Number) row[1]).longValue());
            latestReportPeriod.put(key, ((Number) row[2]).intValue());
        }
        Map<String, Integer> latestValuationPeriod = new HashMap<>();
        for (Object[] row : valuationService.latestFiscalPeriodByPlayer(player)) {
            latestValuationPeriod.put((String) row[0], ((Number) row[1]).intValue());
        }
        for (ListedCompany company : companies) {
            // 플레이어 기업 등 동적 종목은 실제 기업 분기보고서를 사용하므로 NPC 기준실적을 만들지 않는다.
            if (!financialCatalog.supports(company.getStockKey())) {
                continue;
            }
            long count = reportCounts.getOrDefault(company.getStockKey(), 0L);
            Integer reportPeriod = latestReportPeriod.get(company.getStockKey());
            Integer valuationPeriod = latestValuationPeriod.get(company.getStockKey());
            if (count >= 4 && reportPeriod != null && reportPeriod.equals(valuationPeriod)) {
                continue;
            }
            List<ListedCompanyQuarterlyReport> reports = reportRepository
                    .findByListedCompanyOrderByFiscalPeriodIndexDesc(company);
            boolean created = false;
            if (reports.size() < 4) {
                created = true;
                if (reports.isEmpty()) {
                    createBaselineHistory(
                            player, company, 4, company.getLatestSettledFiscalPeriod(), company.getQuarterlyRevenue(),
                            company.getCash(), company.getNonCashAssets(), company.getDebt(),
                            company.getOtherLiabilities(), company.getNetAssets()
                    );
                } else {
                    ListedCompanyQuarterlyReport earliest = reports.getLast();
                    long previousNetAssets = earliest.getEndingNetAssets()
                            - earliest.getNetIncome() + earliest.getTotalDividend();
                    long previousNonCashAssets = earliest.getEndingNonCashAssets()
                            - earliest.getCapitalExpenditure() + earliest.getDepreciation();
                    long previousCash = earliest.getEndingDebt() + earliest.getEndingOtherLiabilities()
                            + previousNetAssets - previousNonCashAssets;
                    long previousRevenue = Math.max(1, earliest.getExpectedRevenue());
                    createBaselineHistory(
                            player, company, 4 - reports.size(), earliest.getFiscalPeriodIndex() - 1, previousRevenue,
                            previousCash, previousNonCashAssets, earliest.getEndingDebt(),
                            earliest.getEndingOtherLiabilities(), previousNetAssets
                    );
                }
            }
            ListedCompanyQuarterlyReport latest = created
                    ? reportRepository.findFirstByListedCompanyOrderByFiscalPeriodIndexDesc(company).orElseThrow()
                    : reports.getFirst();
            if (created || valuationPeriod == null || !valuationPeriod.equals(latest.getFiscalPeriodIndex())) {
                valuationService.refresh(player, company, latest.getFiscalPeriodIndex(), latest.isBaselineHistory());
            }
        }
    }

    private void settleCompany(
            Player player,
            ListedCompany company,
            int fiscalPeriodIndex,
            StockMarketRegimeFinancialPolicy.FinancialImpact regimeImpact,
            IndustryCosts costs,
            IndustryCosts nextCosts,
            Integer listingDayForPolicyReview,
            int upturnPercent
    ) {
        ListedCompanyFinancialProfile profile = financialCatalog.require(company.getStockKey());
        int productGrowth = productLifecycleService.growthAdjustmentBasisPoints(player, company.getStockKey());
        int annualGrowth = company.getAnnualGrowthBasisPoints() + productGrowth
                + CompanyMomentumPolicy.annualGrowthBasisPoints(company.getMomentum());
        int noise = random.nextInt(-profile.quarterlyNoiseBasisPoints(), profile.quarterlyNoiseBasisPoints() + 1);
        int industryImpact = company.consumeIndustryRevenueImpactBasisPoints();
        int companyRevenueImpact = company.consumeCompanyRevenueImpactBasisPoints();
        int companyExpenseImpact = company.consumeCompanyOperatingExpenseImpactBasisPoints();
        // 아주 드물게 일회성 대형 손익이 발생해 예상과 크게 다른 분기가 만들어진다.
        int oneTimeShockBasisPoints = oneTimeEarningsShockEnabled && random.nextInt(1_000) < 50
                ? (random.nextBoolean() ? 1 : -1) * random.nextInt(1_000, 2_501)
                : 0;
        int revenueGrowthBasisPoints = Math.max(
                -9_000,
                annualGrowth / 4 + noise + industryImpact + companyRevenueImpact
                        + regimeImpact.revenueBasisPoints() + oneTimeShockBasisPoints
        );
        long baseRevenue = scale(company.getQuarterlyRevenue(), 10_000 + revenueGrowthBasisPoints - oneTimeShockBasisPoints);
        long revenue = scale(baseRevenue, 10_000 + oneTimeShockBasisPoints);
        long costAdjustment = scale(revenue, costs.revenueCostBasisPoints());
        long grossProfit = scale(revenue, company.getGrossMarginBasisPoints()) - costAdjustment;
        long costOfRevenue = revenue - grossProfit;
        int operatingRate = Math.max(0, company.getOperatingExpenseBasisPoints() + companyExpenseImpact
                + regimeImpact.operatingExpenseBasisPoints());
        long operatingCostAdjustment = scale(revenue, Math.max(-operatingRate, costs.operatingCostBasisPoints()));
        long operatingExpenses = scale(revenue, operatingRate) + operatingCostAdjustment;
        long operatingProfit = grossProfit - operatingExpenses;
        long interestExpense = scale(company.getDebt(), company.getInterestBasisPoints());
        long pretaxIncome = operatingProfit - interestExpense;
        long taxExpense = pretaxIncome > 0 ? scale(pretaxIncome, CORPORATE_TAX_BASIS_POINTS) : 0;
        long netIncome = pretaxIncome - taxExpense;

        // 영업비용에 포함된 감가상각은 현금 유출이 아니므로 현금흐름에서 다시 더한다.
        long depreciation = scale(company.getNonCashAssets(), company.getAnnualDepreciationBasisPoints() / 4);
        long capitalExpenditure = scale(revenue, company.getCapitalExpenditureBasisPoints()
                * (company.isRebuilding() ? REBUILD_INVESTMENT_PERCENT : 100) / 100);
        long endingCash = company.getCash() + netIncome + depreciation - capitalExpenditure;
        long additionalDebt = 0;
        if (endingCash < 0) {
            additionalDebt = -endingCash;
            endingCash = 0;
        }
        long endingNonCashAssets = company.getNonCashAssets() + capitalExpenditure - depreciation;
        long endingDebt = company.getDebt() + additionalDebt;
        long endingOtherLiabilities = company.getOtherLiabilities();
        long endingNetAssets = company.getNetAssets() + netIncome;
        int appliedPayout = company.appliedDividendPayoutBasisPoints();
        long reserve = NpcDividendPolicy.operatingReserve(costOfRevenue, operatingExpenses, interestExpense);
        var payout = NpcDividendPolicy.payment(netIncome, appliedPayout, endingCash, reserve, company.getIssuedShares());
        long dividendPerShare = payout.perShare();
        long totalDividend = Math.multiplyExact(dividendPerShare, company.getIssuedShares());
        endingCash -= totalDividend;
        endingNetAssets -= totalDividend;
        if (company.isRebuilding()) {
            long sold = scale(endingNonCashAssets, REBUILD_ASSET_SALE_BASIS_POINTS);
            long repaid = Math.min(endingDebt, sold + Math.max(0, endingCash - reserve));
            endingNonCashAssets -= sold;
            endingCash += sold - repaid;
            endingDebt -= repaid;
        }
        long earningsPerShare = netIncome / company.getIssuedShares();
        int earningsSurpriseBasisPoints = ratioBasisPoints(netIncome - company.getExpectedNetIncome(), Math.abs(company.getExpectedNetIncome()));

        company.easeToward(profile.annualGrowthBasisPoints(), profile.operatingExpenseBasisPoints());
        // 재건하며 판 자산에서 나오던 매출은 다음 분기부터 사라진다.
        int keptRevenue = 10_000 - (company.isRebuilding() ? REBUILD_REVENUE_LOSS_BASIS_POINTS : 0);
        long nextExpectedRevenue = scale(scale(baseRevenue, keptRevenue), 10_000 + (company.getAnnualGrowthBasisPoints()
                + productGrowth + CompanyMomentumPolicy.annualGrowthBasisPoints(company.getMomentum())) / 4);
        long nextExpectedNetIncome = expectedNetIncome(nextExpectedRevenue, company, endingDebt, 0, nextCosts);
        int nextEarningsElapsedDay = FiscalQuarter.nextQuarterStartElapsedDay(player);

        var report = new ListedCompanyQuarterlyReport(
                company,
                fiscalPeriodIndex,
                FiscalQuarter.fiscalYear(fiscalPeriodIndex),
                FiscalQuarter.quarter(fiscalPeriodIndex),
                player.getElapsedDays(),
                company.getExpectedRevenue(),
                company.getExpectedNetIncome(),
                revenue,
                costOfRevenue,
                operatingExpenses,
                operatingProfit,
                interestExpense,
                taxExpense,
                netIncome,
                capitalExpenditure,
                depreciation,
                endingCash,
                endingNonCashAssets,
                endingDebt,
                endingOtherLiabilities,
                endingNetAssets,
                earningsPerShare,
                revenueGrowthBasisPoints,
                earningsSurpriseBasisPoints,
                totalDividend,
                dividendPerShare,
                false
        );
        if (costAdjustment != 0) {
            report.recordIndustryCost(costs.revenueCostArticleId(), costAdjustment);
        }
        if (operatingCostAdjustment != 0) {
            report.recordIndustryOperatingCost(costs.operatingCostArticleId(), operatingCostAdjustment);
        }
        report.recordAppliedDividendPolicy(appliedPayout, payout.cashLimited());
        reportRepository.save(report);
        long reportedExpectedRevenue = company.getExpectedRevenue();
        long reportedExpectedNetIncome = company.getExpectedNetIncome();
        company.applyQuarterlySettlement(
                fiscalPeriodIndex,
                scale(revenue, keptRevenue),
                nextExpectedRevenue,
                nextExpectedNetIncome,
                endingCash,
                endingNonCashAssets,
                endingDebt,
                endingOtherLiabilities,
                endingNetAssets,
                nextEarningsElapsedDay
        );
        valuationService.refresh(player, company, fiscalPeriodIndex, false);
        company.registerEarningsImpact(fiscalPeriodIndex, earningsSurpriseBasisPoints);
        company.passMomentumQuarter();
        company.startMomentum(CompanyMomentumPolicy.afterEarnings(company.getMomentum(), company.getMomentumQuarters(),
                earningsSurpriseBasisPoints, productGrowth, upturnPercent, random));
        stockDividendService.payPersonalDividend(player, company, dividendPerShare);
        if (listingDayForPolicyReview != null && !company.isRebuilding()) {
            reviewDividendPolicy(player, company, report, profile.dividendPayoutBasisPoints(), listingDayForPolicyReview);
        }
        recordEarningsActivity(player, company, fiscalPeriodIndex, revenue, operatingProfit, netIncome,
                reportedExpectedRevenue, reportedExpectedNetIncome,
                earningsSurpriseBasisPoints, nextExpectedRevenue, nextExpectedNetIncome);
    }

    /** 테스트에서 일회성 충격을 배제해 재무 모델 자체를 검증할 때 사용한다. */
    public void setOneTimeEarningsShockEnabled(boolean enabled) {
        this.oneTimeEarningsShockEnabled = enabled;
    }

    private void recordEarningsActivity(
            Player player, ListedCompany company, int fiscalPeriodIndex,
            long revenue, long operatingProfit, long netIncome,
            long expectedRevenue, long expectedNetIncome,
            int surpriseBasisPoints, long nextExpectedRevenue, long nextExpectedNetIncome
    ) {
        String period = FiscalQuarter.fiscalYear(fiscalPeriodIndex) + "년 "
                + FiscalQuarter.quarter(fiscalPeriodIndex) + "분기";
        boolean big = Math.abs(surpriseBasisPoints) >= 2_500;
        String title = big
                ? (surpriseBasisPoints > 0 ? "어닝 서프라이즈" : "어닝 쇼크")
                : "분기 실적 발표";
        String body = period + " · 매출 " + won(revenue) + " · 영업이익 " + won(operatingProfit)
                + " · 순이익 " + won(netIncome)
                + " · 예상 대비 " + signedPercent(surpriseBasisPoints)
                + " / 다음 분기 가이던스 매출 " + won(nextExpectedRevenue)
                + " · 순이익 " + won(nextExpectedNetIncome);
        companyActivityService.record(player, company.getStockKey(), "실적", title, body, player.getElapsedDays());
    }

    private String won(long value) {
        return String.format("%,d원", value);
    }

    private String signedPercent(int basisPoints) {
        return String.format("%+.1f%%", basisPoints / 100.0);
    }

    private void reviewDividendPolicy(Player player, ListedCompany company, ListedCompanyQuarterlyReport report,
                                      int basePayout, int listingDay) {
        var year = recentReports(company).stream().filter(quarter -> quarter.getPublishedElapsedDay() > listingDay).toList();
        int old = company.getDividendPayoutBasisPoints();
        NpcDividendPolicy.review(basePayout, old, year).ifPresent(decision -> {
            company.reviseDividendPayout(decision.basisPoints());
            report.recordDividendPolicyChange(decision.basisPoints(), decision.reason(), player.getElapsedDays());
            StockSpec stock = stockCatalog.find(company.getStockKey()).orElseThrow();
            boolean raised = decision.basisPoints() > old;
            String change = NpcDividendPolicy.rateText(old) + " → " + NpcDividendPolicy.rateText(decision.basisPoints());
            newsRepository.save(new StockNewsArticle(player,
                    "npc-dividend-policy:" + stock.key() + ":" + report.getFiscalPeriodIndex(),
                    NpcDividendPolicy.NEWS_FAMILY, stock.industry(), stock.key(), stock.name(),
                    StockNewsDirection.NEUTRAL, "회사 공시",
                    stock.name() + ", 배당성향 " + (raised ? "인상" : "인하") + " · " + change,
                    "배당성향을 조정했다. 사유: " + decision.reason() + ".",
                    (report.getFiscalYear() + 1) + "년 1분기 실적 배당부터 적용된다. 직전 분기 배당은 기존 정책에 따랐다.",
                    0, 0));
        });
    }

    private void createBaselineHistory(
            Player player,
            ListedCompany company,
            int count,
            int lastPeriod,
            long latestRevenue,
            long latestCash,
            long latestNonCashAssets,
            long latestDebt,
            long latestOtherLiabilities,
            long latestNetAssets
    ) {
        ListedCompanyFinancialProfile profile = financialCatalog.require(company.getStockKey());
        List<Long> revenues = new ArrayList<>();
        long revenue = latestRevenue;
        revenues.add(revenue);
        for (int index = 0; index < count - 1; index++) {
            Random random = new Random(financialSeed(player, company, lastPeriod - index));
            int noise = random.nextInt(-profile.quarterlyNoiseBasisPoints(), profile.quarterlyNoiseBasisPoints() + 1);
            int growth = Math.max(-9_000, company.getAnnualGrowthBasisPoints() / 4 + noise);
            revenue = Math.max(1, scale(revenue, 10_000) * 10_000 / Math.max(1, 10_000 + growth));
            revenues.add(revenue);
        }
        Collections.reverse(revenues);

        List<BaselineResult> reversed = new ArrayList<>();
        long endingCash = latestCash;
        long endingNonCash = latestNonCashAssets;
        long endingDebt = latestDebt;
        long endingOtherLiabilities = latestOtherLiabilities;
        long endingNetAssets = latestNetAssets;
        for (int index = count - 1; index >= 0; index--) {
            long periodRevenue = revenues.get(index);
            long grossProfit = scale(periodRevenue, company.getGrossMarginBasisPoints());
            long costOfRevenue = periodRevenue - grossProfit;
            long operatingExpenses = scale(periodRevenue, company.getOperatingExpenseBasisPoints());
            long operatingProfit = grossProfit - operatingExpenses;
            long interestExpense = scale(endingDebt, QUARTERLY_INTEREST_BASIS_POINTS);
            long pretaxIncome = operatingProfit - interestExpense;
            long taxExpense = pretaxIncome > 0 ? scale(pretaxIncome, CORPORATE_TAX_BASIS_POINTS) : 0;
            long netIncome = pretaxIncome - taxExpense;
            long depreciation = scale(endingNonCash, company.getAnnualDepreciationBasisPoints() / 4);
            long capitalExpenditure = scale(periodRevenue, company.getCapitalExpenditureBasisPoints());

            reversed.add(new BaselineResult(
                    lastPeriod - (count - 1 - index), periodRevenue, costOfRevenue, operatingExpenses,
                    operatingProfit, interestExpense, taxExpense, netIncome, capitalExpenditure,
                    depreciation, endingCash, endingNonCash, endingDebt, endingOtherLiabilities,
                    endingNetAssets
            ));
            endingNetAssets -= netIncome;
            endingNonCash = endingNonCash - capitalExpenditure + depreciation;
            endingCash = endingDebt + endingOtherLiabilities + endingNetAssets - endingNonCash;
        }
        Collections.reverse(reversed);

        long previousRevenue = reversed.get(0).revenue();
        for (BaselineResult result : reversed) {
            long expectedRevenue = result == reversed.get(0)
                    ? result.revenue()
                    : scale(previousRevenue, 10_000 + company.getAnnualGrowthBasisPoints() / 4);
            long expectedNetIncome = expectedNetIncome(expectedRevenue, company, result.endingDebt());
            int revenueGrowth = ratioBasisPoints(result.revenue() - previousRevenue, previousRevenue);
            int surprise = ratioBasisPoints(result.netIncome() - expectedNetIncome, Math.abs(expectedNetIncome));
            reportRepository.save(new ListedCompanyQuarterlyReport(
                    company,
                    result.period(),
                    FiscalQuarter.fiscalYear(result.period()),
                    FiscalQuarter.quarter(result.period()),
                    0,
                    expectedRevenue,
                    expectedNetIncome,
                    result.revenue(),
                    result.costOfRevenue(),
                    result.operatingExpenses(),
                    result.operatingProfit(),
                    result.interestExpense(),
                    result.taxExpense(),
                    result.netIncome(),
                    result.capitalExpenditure(),
                    result.depreciation(),
                    result.endingCash(),
                    result.endingNonCashAssets(),
                    result.endingDebt(),
                    result.endingOtherLiabilities(),
                    result.endingNetAssets(),
                    result.netIncome() / company.getIssuedShares(),
                    revenueGrowth,
                    surprise,
                    0,
                    0,
                    true
            ));
            previousRevenue = result.revenue();
        }
    }

    private long expectedNetIncome(long revenue, ListedCompany company, long debt) {
        return expectedNetIncome(revenue, company, debt, 0, IndustryCosts.NONE);
    }

    private long expectedNetIncome(long revenue, ListedCompany company, long debt, int operatingExpenseImpactBasisPoints,
                                   IndustryCosts costs) {
        long grossProfit = scale(revenue, company.getGrossMarginBasisPoints()) - scale(revenue, costs.revenueCostBasisPoints());
        int operatingRate = Math.max(0, company.getOperatingExpenseBasisPoints() + operatingExpenseImpactBasisPoints);
        long operatingExpenses = scale(revenue, operatingRate)
                + scale(revenue, Math.max(-operatingRate, costs.operatingCostBasisPoints()));
        long operatingProfit = grossProfit - operatingExpenses;
        long interestExpense = scale(debt, company.getInterestBasisPoints());
        long pretaxIncome = operatingProfit - interestExpense;
        long taxExpense = pretaxIncome > 0 ? scale(pretaxIncome, CORPORATE_TAX_BASIS_POINTS) : 0;
        return pretaxIncome - taxExpense;
    }

    private Map<String, IndustryCosts> industryCosts(Player player, int period) {
        Map<String, IndustryCosts> costs = new HashMap<>();
        for (var article : newsRepository
                .findByPlayerAndIndustryCostPeriodAndIndustryCostBasisPointsIsNotNullOrderByIdDesc(player, period)) {
            costs.compute(article.getIndustry(), (industry, existing) ->
                    (existing == null ? IndustryCosts.NONE : existing).include(article));
        }
        return costs;
    }

    private record IndustryCosts(int revenueCostBasisPoints, Long revenueCostArticleId,
                                 int operatingCostBasisPoints, Long operatingCostArticleId) {
        private static final IndustryCosts NONE = new IndustryCosts(0, null, 0, null);

        IndustryCosts include(StockNewsArticle article) {
            int bp = article.getIndustryCostBasisPoints();
            return article.isIndustryOperatingCost()
                    ? new IndustryCosts(revenueCostBasisPoints, revenueCostArticleId, operatingCostBasisPoints + bp,
                            operatingCostArticleId == null ? article.getId() : operatingCostArticleId)
                    : new IndustryCosts(revenueCostBasisPoints + bp, revenueCostArticleId == null ? article.getId() : revenueCostArticleId,
                            operatingCostBasisPoints, operatingCostArticleId);
        }
    }

    private long financialSeed(Player player, ListedCompany company, int fiscalPeriodIndex) {
        long seed = player.getId() == null ? 0 : player.getId();
        seed = seed * 31 + company.getStockKey().hashCode();
        return seed * 31 + fiscalPeriodIndex;
    }

    private long scale(long amount, int basisPoints) {
        return BigInteger.valueOf(amount)
                .multiply(BigInteger.valueOf(basisPoints))
                .divide(BigInteger.valueOf(10_000))
                .longValueExact();
    }

    private int ratioBasisPoints(long numerator, long denominator) {
        if (denominator == 0) {
            return numerator == 0 ? 0 : numerator > 0 ? 10_000 : -10_000;
        }
        long ratio = BigInteger.valueOf(numerator)
                .multiply(BigInteger.valueOf(10_000))
                .divide(BigInteger.valueOf(denominator))
                .longValue();
        return (int) Math.max(-100_000, Math.min(100_000, ratio));
    }

    private record BaselineResult(
            int period,
            long revenue,
            long costOfRevenue,
            long operatingExpenses,
            long operatingProfit,
            long interestExpense,
            long taxExpense,
            long netIncome,
            long capitalExpenditure,
            long depreciation,
            long endingCash,
            long endingNonCashAssets,
            long endingDebt,
            long endingOtherLiabilities,
            long endingNetAssets
    ) {
    }
}
