package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 플레이어의 시장에 있는 모든 상장기업의 최근 숫자를 모은다. */
@Service
@Transactional(readOnly = true)
public class CompanyStandingService {
    private static final int BASE_UPTURN_PERCENT = 50;
    private static final int PRODUCT_UPTURN_PERCENT = 10;
    private static final int DEBT_UPTURN_PERCENT = 6;

    private final ListedCompanyRepository companyRepository;
    private final ListedCompanyQuarterlyReportRepository reportRepository;
    private final ProductLifecycleService productLifecycleService;
    private final StockUniverseService stockUniverseService;

    public CompanyStandingService(ListedCompanyRepository companyRepository,
                                  ListedCompanyQuarterlyReportRepository reportRepository,
                                  ProductLifecycleService productLifecycleService,
                                  StockUniverseService stockUniverseService) {
        this.companyRepository = companyRepository;
        this.reportRepository = reportRepository;
        this.productLifecycleService = productLifecycleService;
        this.stockUniverseService = stockUniverseService;
    }

    CompanyStandings standings(Player player) {
        // 상장 심사 중인 후보도 재무 기록은 있으므로 상장된 회사만 견준다.
        Set<String> listed = stockUniverseService.baseStocks(player).stream().map(StockSpec::key).collect(Collectors.toSet());
        List<ListedCompany> companies = companyRepository.findByPlayer(player).stream()
                .filter(company -> company.isFinancialInitialized() && listed.contains(company.getStockKey())).toList();
        int period = companies.stream().mapToInt(ListedCompany::getLatestSettledFiscalPeriod).max().orElse(-1);
        Map<String, ListedCompanyQuarterlyReport> reports = reportRepository
                .findByListedCompany_PlayerAndFiscalPeriodIndex(player, period).stream()
                .collect(Collectors.toMap(report -> report.getListedCompany().getStockKey(), Function.identity()));
        Map<CompanyMetric, Map<String, Double>> values = new EnumMap<>(CompanyMetric.class);
        for (ListedCompany company : companies) {
            String key = company.getStockKey();
            put(values, CompanyMetric.DEBT, key, company.getNetAssets() <= 0 ? 999
                    : company.getDebt() * 100.0 / company.getNetAssets());
            put(values, CompanyMetric.PAYOUT, key, company.appliedDividendPayoutBasisPoints() / 100.0);
            ListedCompanyQuarterlyReport report = reports.get(key);
            if (report == null || report.getRevenue() <= 0) {
                continue;
            }
            put(values, CompanyMetric.SURPRISE, key, report.getEarningsSurpriseBasisPoints() / 100.0);
            put(values, CompanyMetric.GROWTH, key, report.getRevenueGrowthBasisPoints() / 100.0);
            put(values, CompanyMetric.MARGIN, key, report.getOperatingProfit() * 100.0 / report.getRevenue());
            put(values, CompanyMetric.CASH, key, company.getCash() * 100.0 / report.getRevenue());
            put(values, CompanyMetric.SIZE, key, (double) report.getRevenue());
        }
        productLifecycleService.mainProductSharePercents(player)
                .forEach((key, share) -> putListed(values, listed, CompanyMetric.MAIN_PRODUCT, key, share));
        productLifecycleService.growthAdjustments(player)
                .forEach((key, growth) -> putListed(values, listed, CompanyMetric.PRODUCT_CYCLE, key, growth / 100.0));
        return new CompanyStandings(values);
    }

    /** 새 기세가 호황일 확률. 제품이 자라는 회사와 빚이 적은 회사가 조금 더 자주 이어 간다. */
    static int upturnPercent(CompanyStandings standings, String stockKey) {
        return BASE_UPTURN_PERCENT + PRODUCT_UPTURN_PERCENT * standings.side(CompanyMetric.PRODUCT_CYCLE, stockKey)
                - DEBT_UPTURN_PERCENT * standings.side(CompanyMetric.DEBT, stockKey);
    }

    private static void putListed(Map<CompanyMetric, Map<String, Double>> values, Set<String> listed,
                                  CompanyMetric metric, String key, double value) {
        if (listed.contains(key)) {
            put(values, metric, key, value);
        }
    }

    private static void put(Map<CompanyMetric, Map<String, Double>> values, CompanyMetric metric, String key, double value) {
        values.computeIfAbsent(metric, unused -> new HashMap<>()).put(key, value);
    }
}
