package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyQuarterlyReport;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.CompanyListingRepository;
import com.game.buildingstory.repo.CompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 최근 재무상태와 상장 경과기간을 종목의 현재 베타와 고유 변동성으로 변환한다. */
@Service
@Transactional(readOnly = true)
public class StockRiskProfileService {
    private static final double MIN_BETA = 0.55;
    private static final double MAX_BETA = 1.85;
    private static final double MIN_VOLATILITY = 0.55;
    private static final double MAX_VOLATILITY = 4.80;

    private final ListedCompanyRepository listedCompanyRepository;
    private final ListedCompanyQuarterlyReportRepository listedReportRepository;
    private final PlayerCompanyRepository playerCompanyRepository;
    private final CompanyQuarterlyReportRepository playerReportRepository;
    private final CompanyListingRepository listingRepository;

    public StockRiskProfileService(
            ListedCompanyRepository listedCompanyRepository,
            ListedCompanyQuarterlyReportRepository listedReportRepository,
            PlayerCompanyRepository playerCompanyRepository,
            CompanyQuarterlyReportRepository playerReportRepository,
            CompanyListingRepository listingRepository
    ) {
        this.listedCompanyRepository = listedCompanyRepository;
        this.listedReportRepository = listedReportRepository;
        this.playerCompanyRepository = playerCompanyRepository;
        this.playerReportRepository = playerReportRepository;
        this.listingRepository = listingRepository;
    }

    public List<StockSpec> currentSpecs(Player player, List<StockSpec> bases) {
        if (bases.isEmpty()) {
            return List.of();
        }
        Map<String, ListedCompany> companiesByKey = listedCompanyRepository.findByPlayer(player).stream()
                .collect(Collectors.toMap(ListedCompany::getStockKey, Function.identity()));
        boolean hasInitializedNpc = companiesByKey.values().stream().anyMatch(ListedCompany::isFinancialInitialized);
        Map<String, List<Long>> recentNetIncomesByKey = new java.util.HashMap<>();
        if (hasInitializedNpc && player.getId() != null) {
            for (Object[] row : listedReportRepository.findRecentNetIncomesByPlayer(player.getId())) {
                recentNetIncomesByKey
                        .computeIfAbsent((String) row[0], ignored -> new java.util.ArrayList<>(3))
                        .add(((Number) row[1]).longValue());
            }
        }
        return bases.stream().map(base -> {
            Adjustment adjustment = new Adjustment();
            if (CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY.equals(base.key())) {
                adjustPlayerCompany(player, adjustment);
            } else {
                ListedCompany company = companiesByKey.get(base.key());
                if (company != null && company.isFinancialInitialized()) {
                    adjustNpcCompanyWithNetIncomes(
                            company, recentNetIncomesByKey.getOrDefault(company.getStockKey(), List.of()), adjustment);
                }
            }
            return new StockSpec(
                    base.key(), base.industry(), base.name(), base.riskType(),
                    clamp(base.beta() + adjustment.beta, MIN_BETA, MAX_BETA),
                    base.industryBeta(),
                    clamp(base.idiosyncraticVolatilityPercent() + adjustment.volatility,
                            MIN_VOLATILITY, MAX_VOLATILITY),
                    base.basePrice(), base.issuedShares(), base.description(), adjustment.reason()
            );
        }).toList();
    }

    public StockSpec currentSpec(Player player, StockSpec base) {
        Adjustment adjustment = new Adjustment();
        if (CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY.equals(base.key())) {
            adjustPlayerCompany(player, adjustment);
        } else {
            adjustNpcCompany(player, base.key(), adjustment);
        }
        return new StockSpec(
                base.key(), base.industry(), base.name(), base.riskType(),
                clamp(base.beta() + adjustment.beta, MIN_BETA, MAX_BETA),
                base.industryBeta(),
                clamp(base.idiosyncraticVolatilityPercent() + adjustment.volatility,
                        MIN_VOLATILITY, MAX_VOLATILITY),
                base.basePrice(), base.issuedShares(), base.description(), adjustment.reason()
        );
    }

    private void adjustNpcCompany(Player player, String stockKey, Adjustment adjustment) {
        ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(player, stockKey).orElse(null);
        if (company == null || !company.isFinancialInitialized()) {
            return;
        }
        List<ListedCompanyQuarterlyReport> reports =
                listedReportRepository.findTop4ByListedCompanyOrderByFiscalPeriodIndexDesc(company);
        adjustNpcCompanyWithReports(company, reports, adjustment);
    }

    private void adjustNpcCompanyWithReports(
            ListedCompany company,
            List<ListedCompanyQuarterlyReport> reports,
            Adjustment adjustment
    ) {
        adjustNpcCompanyWithNetIncomes(
                company,
                reports.stream().limit(3).map(ListedCompanyQuarterlyReport::getNetIncome).toList(),
                adjustment
        );
    }

    private void adjustNpcCompanyWithNetIncomes(
            ListedCompany company,
            List<Long> recentNetIncomes,
            Adjustment adjustment
    ) {
        long assets = Math.max(1, company.getCash() + company.getNonCashAssets());
        double debtRatio = company.getDebt() / (double) assets;
        if (debtRatio >= 0.55) {
            adjustment.add(0.10, 0.40, "높은 부채 부담");
        } else if (debtRatio <= 0.25) {
            adjustment.add(-0.04, -0.15, "낮은 부채 부담");
        }
        if (company.getAnnualGrowthBasisPoints() >= 1_200) {
            adjustment.add(0.08, 0.25, "높은 성장률");
        } else if (company.getAnnualGrowthBasisPoints() <= 400) {
            adjustment.add(-0.04, -0.10, "완만한 성장률");
        }

        if (!recentNetIncomes.isEmpty() && recentNetIncomes.getFirst() < 0) {
            adjustment.add(0.12, 0.50, "최근 분기 적자");
        } else if (recentNetIncomes.size() >= 3 && recentNetIncomes.stream().limit(3)
                .allMatch(netIncome -> netIncome > 0)) {
            adjustment.add(-0.06, -0.25, "3분기 연속 흑자");
        }
    }

    private void adjustPlayerCompany(Player player, Adjustment adjustment) {
        var company = playerCompanyRepository.findByPlayer(player).orElse(null);
        if (company == null) {
            return;
        }
        var listing = listingRepository.findByCompany(company).orElse(null);
        if (listing != null && listing.getListedElapsedDay() != null) {
            int listedMonths = Math.max(0, player.getElapsedDays() - listing.getListedElapsedDay()) / 30;
            if (listedMonths < 3) {
                adjustment.add(0.20, 0.90, "상장 초기");
            } else if (listedMonths < 6) {
                adjustment.add(0.10, 0.45, "상장 초기");
            }
        }
        if (company.isOperationsSuspended()) {
            adjustment.add(0.25, 1.20, "운영 중단");
        }
        if (company.getTechnicalDebt() >= 60) {
            adjustment.add(0.12, 0.55, "높은 기술부채");
        } else if (company.getTechnicalDebt() <= 20) {
            adjustment.add(-0.04, -0.15, "낮은 기술부채");
        }

        List<CompanyQuarterlyReport> reports =
                playerReportRepository.findByCompanyOrderByQuarterSequenceDesc(company);
        if (!reports.isEmpty() && reports.getFirst().getNetIncome() < 0) {
            adjustment.add(0.12, 0.50, "최근 분기 적자");
        } else if (reports.size() >= 3 && reports.stream().limit(3)
                .allMatch(report -> report.getNetIncome() > 0)) {
            adjustment.add(-0.08, -0.35, "3분기 연속 흑자");
        }
        if (reports.size() >= 2) {
            long previousRevenue = Math.max(1, reports.get(1).getRevenue());
            double growth = (reports.getFirst().getRevenue() - previousRevenue) / (double) previousRevenue;
            if (growth >= 0.15) {
                adjustment.add(0.08, 0.25, "최근 분기 매출 급증");
            } else if (growth <= -0.10) {
                adjustment.add(0.10, 0.35, "최근 분기 매출 감소");
            }
        }
    }

    private double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static final class Adjustment {
        private double beta;
        private double volatility;
        private double strongestIncrease;
        private double strongestDecrease;
        private String increaseReason = "";
        private String decreaseReason = "";

        private void add(double betaDelta, double volatilityDelta, String reason) {
            beta += betaDelta;
            volatility += volatilityDelta;
            if (volatilityDelta > strongestIncrease) {
                strongestIncrease = volatilityDelta;
                increaseReason = reason;
            }
            if (volatilityDelta < strongestDecrease) {
                strongestDecrease = volatilityDelta;
                decreaseReason = reason;
            }
        }

        private String reason() {
            if (Math.abs(volatility) < 0.001) return "";
            return volatility > 0 ? increaseReason : decreaseReason;
        }
    }
}
