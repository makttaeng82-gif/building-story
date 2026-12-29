package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyBond;
import com.game.buildingstory.domain.CompanyBondStatus;
import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyComputeConstructionStatus;
import com.game.buildingstory.domain.CompanyCustomerContractStatus;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.CompanyQuarterlyReport;
import com.game.buildingstory.domain.CompanyValuationSnapshot;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.CompanyBondRepository;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.CompanyComputeConstructionRepository;
import com.game.buildingstory.repo.CompanyCustomerContractRepository;
import com.game.buildingstory.repo.CompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.CompanyServiceIncidentRepository;
import com.game.buildingstory.repo.CompanyValuationSnapshotRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class CompanyFinanceService {
    private static final Set<Integer> DIVIDEND_RATES = Set.of(0, 10, 25, 50);
    private static final Set<Integer> BOND_ISSUE_OPTIONS = Set.of(5, 10);
    private static final Set<Integer> BOND_MATURITY_OPTIONS = Set.of(12, 24, 36);

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyQuarterlyReportRepository quarterlyRepository;
    private final CompanyValuationSnapshotRepository valuationRepository;
    private final CompanyBondRepository bondRepository;
    private final CompanyComputeConstructionRepository constructionRepository;
    private final CompanyCompetitorRepository competitorRepository;
    private final CompanyCustomerContractRepository contractRepository;
    private final CompanyServiceIncidentRepository incidentRepository;
    private final CompanyCashLedgerService cashLedgerService;
    private final MonthlyRecordRepository monthlyRecords;
    private final PlayerCompanyStockDividendService stockDividendService;
    private final CompanyNewsService newsService;
    private final CompanyListingBenefitService listingBenefitService;
    private final ListedCompanyRepository listedCompanyRepository;
    private final CompanyHeadquartersService headquartersService;

    public CompanyFinanceService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyQuarterlyReportRepository quarterlyRepository,
            CompanyValuationSnapshotRepository valuationRepository,
            CompanyBondRepository bondRepository,
            CompanyComputeConstructionRepository constructionRepository,
            CompanyCompetitorRepository competitorRepository,
            CompanyCustomerContractRepository contractRepository,
            CompanyServiceIncidentRepository incidentRepository,
            CompanyCashLedgerService cashLedgerService,
            PlayerCompanyStockDividendService stockDividendService,
            CompanyNewsService newsService,
            CompanyListingBenefitService listingBenefitService,
            ListedCompanyRepository listedCompanyRepository,
            MonthlyRecordRepository monthlyRecords,
            CompanyHeadquartersService headquartersService
    ) {
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.quarterlyRepository = quarterlyRepository;
        this.valuationRepository = valuationRepository;
        this.bondRepository = bondRepository;
        this.constructionRepository = constructionRepository;
        this.competitorRepository = competitorRepository;
        this.contractRepository = contractRepository;
        this.incidentRepository = incidentRepository;
        this.cashLedgerService = cashLedgerService;
        this.stockDividendService = stockDividendService;
        this.newsService = newsService;
        this.listingBenefitService = listingBenefitService;
        this.listedCompanyRepository = listedCompanyRepository;
        this.monthlyRecords = monthlyRecords;
        this.headquartersService = headquartersService;
    }

    @Transactional
    public CompanyValuationSnapshot recordQuarterlyValuation(
            PlayerCompany company,
            CompanyQuarterlyReport report,
            List<CompanyMonthlySettlement> recentSettlements,
            long essentialMonthlyCost
    ) {
        var existing = valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company);
        if (existing.isPresent() && existing.get().getQuarterSequence() == report.getQuarterSequence()) {
            return existing.get();
        }

        long unpaidNonPrincipal = Math.addExact(
                company.getUnpaidOperatingAmount(), company.getUnpaidBondInterestAmount());
        long debt = Math.addExact(outstandingPrincipal(company), unpaidNonPrincipal);
        long completedComputeInvestment = constructionRepository.findByCompanyOrderByIdDesc(company).stream()
                .filter(construction -> construction.getStatus() == CompanyComputeConstructionStatus.COMPLETED)
                .mapToLong(construction -> construction.getTotalCost() * 60 / 100)
                .sum();
        long completedProductInvestment = company.getCommercializationAccumulatedCost() * 50 / 100;
        long hqAndBranchAssetValue = headquartersService.valuationAssetContribution(company);
        long assetValue = Math.max(0, company.getCorporateCash()
                + completedComputeInvestment + completedProductInvestment + hqAndBranchAssetValue - debt);

        long annualRecurringRevenue = Math.max(0, report.getRecurringRevenueAtEnd() * 12);
        long annualizedOperatingProfit = annualizedOperatingProfit(recentSettlements);
        int revenueMultiple = revenueMultiple(company, report);
        long salesValue = annualRecurringRevenue * revenueMultiple;
        long profitValue = Math.max(0, annualizedOperatingProfit) * 16;
        long baseBusinessValue = Math.max(salesValue, profitValue);
        int adjustmentBasisPoints = adjustmentBasisPoints(
                company, report, essentialMonthlyCost);
        long adjustedBusinessValue = multiplyBasisPoints(baseBusinessValue, adjustmentBasisPoints);
        long incomeValue = Math.max(0, adjustedBusinessValue + company.getCorporateCash() - debt);
        long enterpriseValue = Math.max(assetValue, incomeValue);
        PhoneRecords.best(company.getPlayer(), PhoneRecords.Kind.VALUE, enterpriseValue,
                company.getPlayer().getElapsedDays(), company.getCompanyName());

        return valuationRepository.save(new CompanyValuationSnapshot(
                company,
                report.getQuarterSequence(),
                assetValue,
                incomeValue,
                enterpriseValue,
                annualRecurringRevenue,
                annualizedOperatingProfit,
                revenueMultiple,
                adjustmentBasisPoints,
                debt
        ));
    }

    @Transactional
    public String decideDividend(long playerId, int rate, long essentialMonthlyCost) {
        if (!DIVIDEND_RATES.contains(rate)) {
            return "배당성향은 0%, 10%, 25%, 50% 중에서 선택해야 합니다.";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        List<CompanyQuarterlyReport> reports =
                quarterlyRepository.findByCompanyOrderByQuarterSequenceDesc(company);
        if (reports.isEmpty()) {
            return "확정된 분기 실적이 없습니다.";
        }
        CompanyQuarterlyReport report = reports.getFirst();
        if (report.isDividendDecided()) {
            return "최근 분기의 배당 결정을 이미 완료했습니다.";
        }
        if (rate == 0) {
            report.decideDividend(0, 0);
            newsService.recordDividendDecision(company, report, 0);
            return "이번 분기는 무배당으로 결정했습니다.";
        }
        if (report.getNetIncome() <= 0 || company.isOperationsSuspended()
                || company.getUnpaidSettlementAmount() > 0 || hasMaturedUnpaidBond(company)) {
            return "적자·운영중단·미지급 채무가 있으면 배당할 수 없습니다.";
        }

        long reserve = Math.addExact(
                upcomingConstructionPayment(company),
                Math.multiplyExact(essentialMonthlyCost, 6));
        long distributableCash = Math.max(0, company.getCorporateCash() - reserve);
        long dividend = Math.min(report.getNetIncome() * rate / 100, distributableCash);
        if (dividend <= 0) {
            return "필수 운영자금과 예정 투자금을 제외하면 배당 가능 금액이 없습니다.";
        }
        long playerReceipt = multiplyRatio(dividend, company.getPlayerShares(), company.getIssuedShares());
        boolean withdrawn = cashLedgerService.withdraw(
                company,
                "dividend:" + report.getQuarterSequence(),
                CompanyCashFlowType.FINANCING,
                FiscalQuarter.periodText(report, player) + " 주주배당",
                dividend
        );
        if (!withdrawn) {
            return "배당금 지급 처리에 실패했습니다. 거래원장을 확인해 주세요.";
        }
        player.addCash(playerReceipt);
        if (playerReceipt > 0) {
            monthlyRecords.save(new MonthlyRecord(
                    player, RecordType.COMPANY_DIVIDEND, "기업 배당 수령",
                    playerReceipt, 0, null, company.getCompanyName()));
        }
        report.decideDividend(rate, dividend);
        long priceAdjustment = stockDividendService.applyExDividend(company, dividend);
        newsService.recordDividendDecision(company, report, priceAdjustment);
        return "배당 완료 · 개인 수령액 " + playerReceipt + "원";
    }

    @Transactional
    public String attractInvestment(long playerId, int targetPercent) {
        return "외부투자는 IPO 기능과 함께 다시 제공될 예정입니다. 현재 자본조달은 회사채만 가능합니다.";
    }

    /** 비상장 스타트업 단계에서 시리즈 A / B 외부 투자를 유치한다 (지분 10% 신주 발행 + VC 성향 시너지). */
    @Transactional
    public String raiseSeriesFunding(long playerId, String investorType) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return "플레이어 정보를 찾을 수 없습니다.";
        }
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return "운영 중인 기업만 외부 투자를 유치할 수 있습니다.";
        }
        if (company.isOperationsSuspended()) {
            return "운영중단 상태에서는 외부 투자를 유치할 수 없습니다.";
        }
        if (listingBenefitService.isListed(company)) {
            return "상장 완료 후에는 시리즈 외부 투자를 유치할 수 없습니다.";
        }
        int round = company.getSeriesFundingRound();
        if (round >= 2) {
            return "시리즈 A·B 외부 투자를 모두 완료했습니다.";
        }
        long valuation = valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company)
                .map(CompanyValuationSnapshot::getEnterpriseValue)
                .filter(v -> v > 0)
                .orElse(Math.max(500_000_000_000L, Math.round(company.getPaidInCapital() * 1.5)));
        long raisedCash = Math.max(50_000_000_000L, Math.round(valuation * 0.10 / 100_000_000.0) * 100_000_000L);
        long newShares = Math.max(1L, Math.round(company.getIssuedShares() / 9.0));
        if (company.getPlayerShares() * 100.0 / (company.getIssuedShares() + newShares) < 51.0) {
            return "투자 유치 후 경영권(51% 이상)을 유지할 수 없어 진행할 수 없습니다.";
        }
        String roundLabel = round == 0 ? "시리즈 A" : "시리즈 B";
        String vcLabel;
        String synergyText;
        switch (investorType) {
            case "TECH_VC" -> {
                vcLabel = "딥테크 전문 VC";
                synergyText = "벤치마크 +10 · 연산효율 +3";
                company.applyDilemmaOutcome(10, 0, 0, 0, 3, 0, 1.5, 0.0);
            }
            case "GROWTH_VC" -> {
                vcLabel = "글로벌 그로스 VC";
                synergyText = "브랜드 +4.0 · 마케팅 +10.0";
                company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 4.0, 10.0);
            }
            case "INFRA_VC" -> {
                vcLabel = "인프라 전략 투자사";
                synergyText = "안정성 +4 · 기술부채 -4";
                company.applyDilemmaOutcome(0, 4, 2, 0, 0, -4, 1.0, 0.0);
            }
            default -> {
                return "유효하지 않은 투자사 성향입니다.";
            }
        }
        if (!cashLedgerService.deposit(
                company,
                "series-funding:r" + (round + 1) + ":" + player.getElapsedDays(),
                CompanyCashFlowType.FINANCING,
                roundLabel + " 외부 투자 유치 (" + vcLabel + ")",
                raisedCash
        )) {
            return "외부 투자 입금 처리에 실패했습니다.";
        }
        company.issueExternalShares(newShares);
        company.advanceSeriesFundingRound();
        newsService.recordCustomCompanyNews(
                company,
                "series-funding-r" + (round + 1),
                com.game.buildingstory.domain.CompanyNewsCategory.FINANCE,
                company.getCompanyName() + ", " + roundLabel + " 투자 유치 성공 (" + vcLabel + ")",
                vcLabel + "로부터 신주 10% 발행 조건으로 법인 자금을 조달했습니다. (" + synergyText + ")",
                "투자 공시",
                StockNewsDirection.POSITIVE,
                100
        );
        return roundLabel + " 투자 유치 완료 · 조달금 +" + String.format("%,d원", raisedCash)
                + " · " + synergyText + " · 플레이어 지분 " + String.format("%.1f%%", company.getPlayerOwnershipPercent());
    }

    @Transactional(readOnly = true)
    public SeriesFundingView seriesFundingView(PlayerCompany company) {
        boolean listed = listingBenefitService.isListed(company);
        int round = company.getSeriesFundingRound();
        long valuation = valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company)
                .map(CompanyValuationSnapshot::getEnterpriseValue)
                .filter(v -> v > 0)
                .orElse(Math.max(500_000_000_000L, Math.round(company.getPaidInCapital() * 1.5)));
        long estimatedCash = Math.max(50_000_000_000L, Math.round(valuation * 0.10 / 100_000_000.0) * 100_000_000L);
        long newShares = Math.max(1L, Math.round(company.getIssuedShares() / 9.0));
        boolean preservesControl = company.getPlayerShares() * 100.0 / (company.getIssuedShares() + newShares) >= 51.0;
        boolean available = !listed && !company.isOperationsSuspended() && round < 2 && preservesControl;
        String roundLabel = round == 0 ? "시리즈 A" : (round == 1 ? "시리즈 B" : "유치 완료");
        return new SeriesFundingView(available, listed, round, roundLabel, estimatedCash);
    }

    public record SeriesFundingView(
            boolean available,
            boolean listed,
            int completedRounds,
            String nextRoundLabel,
            long estimatedRaiseAmount
    ) {}

    public record CreditProfile(String rating, int baseAnnualRateBps, String summary) {}

    public CreditProfile evaluateCreditProfile(
            PlayerCompany company,
            List<CompanyQuarterlyReport> reports,
            long essentialMonthlyCost,
            long enterpriseValue
    ) {
        boolean listed = listingBenefitService.isListed(company);
        boolean profitable = !reports.isEmpty() && reports.getFirst().getNetIncome() > 0;
        long cash = company.getCorporateCash();
        long debt = outstandingPrincipal(company);
        double debtRatio = enterpriseValue > 0 ? (debt * 100.0 / enterpriseValue) : 0.0;
        boolean strongCash = essentialMonthlyCost <= 0 || cash >= Math.multiplyExact(essentialMonthlyCost, 12L);
        boolean fairCash = essentialMonthlyCost <= 0 || cash >= Math.multiplyExact(essentialMonthlyCost, 6L);
        boolean lowCash = essentialMonthlyCost > 0 && cash < Math.multiplyExact(essentialMonthlyCost, 3L);

        if (company.getUnpaidSettlementAmount() > 0 || lowCash) {
            return new CreditProfile("BB", 920, "현금 여력 부족 · 고금리 조달 구간 (연 9.2%)");
        }
        if (listed && profitable && strongCash && debtRatio <= 5.0) {
            return new CreditProfile("AAA", 480, "최우량 상장사 · 최저 금리 조달 (연 4.8%)");
        }
        if ((listed || profitable) && fairCash && debtRatio <= 8.0) {
            return new CreditProfile("AA", 560, "우량 신용등급 · 저금리 회사채 발행 (연 5.6%)");
        }
        if (!profitable && !reports.isEmpty()) {
            return new CreditProfile("BBB", 780, "적자 구간 · 보수적 금리 적용 (연 7.8%)");
        }
        return new CreditProfile("A", 660, "안정 신용등급 · 표준 회사채 금리 (연 6.6%)");
    }

    private int annualRateBpsForMaturity(int baseAnnualRateBps, int maturityMonths) {
        int adj = switch (maturityMonths) {
            case 12 -> -60;
            case 36 -> 60;
            default -> 0;
        };
        return Math.max(350, baseAnnualRateBps + adj);
    }

    private long monthlyInterestForRate(long principal, int annualRateBps) {
        return Math.max(1L, Math.round(principal * (annualRateBps / 10_000.0) / 12.0));
    }

    @Transactional
    public String issueBond(long playerId, int valuationPercent) {
        return issueBond(playerId, valuationPercent, 24, 0L);
    }

    @Transactional
    public String issueBond(long playerId, int valuationPercent, int maturityMonths) {
        return issueBond(playerId, valuationPercent, maturityMonths, 0L);
    }

    @Transactional
    public String issueBond(long playerId, int valuationPercent, int maturityMonths, long essentialMonthlyCost) {
        if (!BOND_ISSUE_OPTIONS.contains(valuationPercent)) {
            return "회사채 발행비율은 5% 또는 10%여야 합니다.";
        }
        if (!BOND_MATURITY_OPTIONS.contains(maturityMonths)) {
            return "회사채 만기는 12개월, 24개월, 36개월 중 선택해야 합니다.";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 채권을 발행할 수 없습니다.";
        }
        var latestValuation = valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company);
        if (latestValuation.isEmpty()) {
            return "첫 분기 기업가치가 확정된 후 채권을 발행할 수 있습니다.";
        }
        CompanyValuationSnapshot valuation = latestValuation.get();
        long issueAmount = valuation.getEnterpriseValue() * valuationPercent / 100;
        long cap = valuation.getEnterpriseValue() * 10 / 100;
        if (issueAmount <= 0 || outstandingPrincipal(company) + issueAmount > cap) {
            return "회사채 원금 합계는 최근 기업가치의 10%를 넘을 수 없습니다.";
        }
        var reports = quarterlyRepository.findByCompanyOrderByQuarterSequenceDesc(company);
        CreditProfile credit = evaluateCreditProfile(company, reports, essentialMonthlyCost, valuation.getEnterpriseValue());
        int annualRateBps = Math.max(150,
                annualRateBpsForMaturity(credit.baseAnnualRateBps(), maturityMonths)
                        - headquartersService.newBondInterestDiscountBps(company));
        int periodIndex = periodIndex(player);
        long monthlyInterest = monthlyInterestForRate(issueAmount, annualRateBps);
        CompanyBond bond = bondRepository.save(new CompanyBond(
                company,
                issueAmount,
                monthlyInterest,
                periodIndex,
                periodIndex + maturityMonths,
                credit.rating(),
                annualRateBps
        ));
        cashLedgerService.deposit(
                company,
                "bond:" + bond.getId() + ":issue",
                CompanyCashFlowType.FINANCING,
                "회사채 발행 (" + credit.rating() + " · " + maturityMonths + "개월)",
                issueAmount
        );
        return String.format("회사채 발행 완료 · 등급 %s · 연 %.1f%% · %d개월 만기 · %d원",
                credit.rating(), annualRateBps / 100.0, maturityMonths, issueAmount);
    }

    @Transactional
    public String repayOrdinaryBond(long playerId, long bondId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 채권을 상환할 수 없습니다.";
        }
        CompanyBond bond = bondRepository.findById(bondId).orElse(null);
        if (bond == null || !bond.getCompany().getId().equals(company.getId())
                || bond.getStatus() != CompanyBondStatus.ACTIVE) {
            return "중도상환 가능한 회사채가 아닙니다.";
        }
        if (!cashLedgerService.withdraw(
                company,
                "bond:" + bond.getId() + ":prepay",
                CompanyCashFlowType.FINANCING,
                "회사채 중도상환",
                bond.getPrincipal()
        )) {
            return "법인 현금이 부족합니다.";
        }
        bond.repay();
        return "회사채 원금 전액 상환 완료";
    }

    /** 활성 회사채 원금의 50%를 조기 상환하고 월 이자 부담을 절반으로 줄인다. */
    @Transactional
    public String partialRepayBond(long playerId, long bondId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 채권을 부분 상환할 수 없습니다.";
        }
        CompanyBond bond = bondRepository.findById(bondId).orElse(null);
        if (bond == null || !bond.getCompany().getId().equals(company.getId())
                || bond.getStatus() != CompanyBondStatus.ACTIVE
                || bond.getPrincipal() < 200_000_000L) {
            return "50% 부분 상환이 가능한 회사채가 아닙니다.";
        }
        long halfPrincipal = bond.getPrincipal() / 2L;
        if (!cashLedgerService.withdraw(
                company,
                "bond:" + bond.getId() + ":partial:" + bond.getPrincipal(),
                CompanyCashFlowType.FINANCING,
                "회사채 50% 부분 조기상환",
                halfPrincipal
        )) {
            return "부분 상환에 필요한 법인 현금이 부족합니다.";
        }
        bond.partialRepay(halfPrincipal);
        return "회사채 50% 부분 상환 완료 · 잔여 원금 " + bond.getPrincipal() + "원 · 월 이자 절감";
    }

    /** 현재 개선된 신용등급 금리로 기존 고금리 회사채를 차환(리파이낸싱)한다. */
    @Transactional
    public String refinanceBond(long playerId, long bondId, int newMaturityMonths) {
        return refinanceBond(playerId, bondId, newMaturityMonths, 0L);
    }

    @Transactional
    public String refinanceBond(long playerId, long bondId, int newMaturityMonths, long essentialMonthlyCost) {
        if (!BOND_MATURITY_OPTIONS.contains(newMaturityMonths)) {
            return "차환 만기는 12개월, 24개월, 36개월 중 선택해야 합니다.";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 회사채를 차환할 수 없습니다.";
        }
        CompanyBond bond = bondRepository.findById(bondId).orElse(null);
        if (bond == null || !bond.getCompany().getId().equals(company.getId())
                || bond.getStatus() != CompanyBondStatus.ACTIVE) {
            return "차환 가능한 활성 회사채가 아닙니다.";
        }
        var valuation = valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company);
        var reports = quarterlyRepository.findByCompanyOrderByQuarterSequenceDesc(company);
        long ev = valuation.map(CompanyValuationSnapshot::getEnterpriseValue).orElse(0L);
        CreditProfile credit = evaluateCreditProfile(company, reports, essentialMonthlyCost, ev);
        int newAnnualRateBps = annualRateBpsForMaturity(credit.baseAnnualRateBps(), newMaturityMonths);
        if (newAnnualRateBps > bond.getAnnualRateBps() - 30) {
            return "현재 신용등급 금리가 기존 채권 대비 0.3%p 이상 낮을 때만 차환할 수 있습니다.";
        }
        long fee = Math.max(10_000_000L, bond.getPrincipal() * 5L / 1000L);
        if (!cashLedgerService.withdraw(
                company,
                "bond:" + bond.getId() + ":refi:" + newAnnualRateBps + ":" + periodIndex(player),
                CompanyCashFlowType.FINANCING,
                "회사채 차환 수수료",
                fee
        )) {
            return "차환 수수료를 지급할 법인 현금이 부족합니다.";
        }
        long oldMonthly = bond.getMonthlyInterest();
        long newMonthly = monthlyInterestForRate(bond.getPrincipal(), newAnnualRateBps);
        bond.refinance(newMonthly, periodIndex(player) + newMaturityMonths, credit.rating(), newAnnualRateBps);
        return String.format("회사채 차환 완료 · 등급 %s · 연 %.1f%% · 월 이자 %d원 절감",
                credit.rating(), newAnnualRateBps / 100.0, Math.max(0L, oldMonthly - newMonthly));
    }

    @Transactional(readOnly = true)
    public BondObligation prepareMonthlyObligation(PlayerCompany company, int currentPeriodIndex) {
        long interest = 0;
        long principal = 0;
        var dueBonds = new java.util.ArrayList<Long>();
        for (CompanyBond bond : outstandingBonds(company)) {
            if (bond.getStatus() != CompanyBondStatus.ACTIVE
                    || currentPeriodIndex <= bond.getIssuedPeriodIndex()) {
                continue;
            }
            interest = Math.addExact(interest, bond.getMonthlyInterest());
            if (currentPeriodIndex >= bond.getMaturityPeriodIndex()) {
                principal = Math.addExact(principal, bond.getPrincipal());
                dueBonds.add(bond.getId());
            }
        }
        return new BondObligation(interest, principal, List.copyOf(dueBonds));
    }

    @Transactional
    public void completeMonthlyObligation(BondObligation obligation, boolean paid) {
        for (Long bondId : obligation.dueBondIds()) {
            CompanyBond bond = bondRepository.findById(bondId).orElseThrow();
            if (paid) {
                bond.repay();
            } else {
                bond.markDefaulted();
            }
        }
    }

    @Transactional
    public void resolveDefaultedBonds(PlayerCompany company) {
        outstandingBonds(company).stream()
                .filter(bond -> bond.getStatus() == CompanyBondStatus.DEFAULTED)
                .forEach(CompanyBond::repay);
    }

    @Transactional(readOnly = true)
    public FinanceView view(PlayerCompany company, long essentialMonthlyCost) {
        PlayerCompany managedCompany = companyRepository.findById(company.getId()).orElseThrow();
        var valuation = CompanyReadCache.forCompany(managedCompany.getId(), "latestValuation",
                () -> valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(managedCompany));
        var reports = CompanyReadCache.forCompany(managedCompany.getId(), "quarterlyReportsAll",
                () -> quarterlyRepository.findByCompanyOrderByQuarterSequenceDesc(managedCompany));
        int currentPeriodIndex = periodIndex(managedCompany.getPlayer());
        long enterpriseValue = valuation.map(CompanyValuationSnapshot::getEnterpriseValue).orElse(0L);
        CreditProfile credit = evaluateCreditProfile(managedCompany, reports, essentialMonthlyCost, enterpriseValue);
        int current24RateBps = Math.max(150,
                annualRateBpsForMaturity(credit.baseAnnualRateBps(), 24)
                        - headquartersService.newBondInterestDiscountBps(managedCompany));
        var allBonds = bondRepository.findByCompanyOrderByIdDesc(managedCompany);
        var visibleBonds = new java.util.ArrayList<CompanyBond>();
        int repaidShown = 0;
        for (CompanyBond b : allBonds) {
            if (b.getStatus() == CompanyBondStatus.ACTIVE || b.getStatus() == CompanyBondStatus.DEFAULTED) {
                visibleBonds.add(b);
            } else if (repaidShown < 10) {
                visibleBonds.add(b);
                repaidShown++;
            }
        }
        var bonds = visibleBonds.stream()
                .map(bond -> {
                    boolean active = bond.getStatus() == CompanyBondStatus.ACTIVE;
                    boolean partialOk = active && bond.getPrincipal() >= 200_000_000L;
                    boolean refiOk = active && current24RateBps <= bond.getAnnualRateBps() - 30;
                    long refiMonthly = monthlyInterestForRate(bond.getPrincipal(), current24RateBps);
                    long refiFee = Math.max(10_000_000L, bond.getPrincipal() * 5L / 1000L);
                    return new BondView(
                            bond.getId(),
                            bondStatusText(bond.getStatus()),
                            bond.getPrincipal(),
                            bond.getMonthlyInterest(),
                            Math.max(0, bond.getMaturityPeriodIndex() - currentPeriodIndex),
                            active,
                            bond.getCreditRating(),
                            String.format("연 %.1f%%", bond.getAnnualRateBps() / 100.0),
                            partialOk,
                            refiOk,
                            refiMonthly,
                            refiFee
                    );
                }).toList();
        DividendPolicy dividendPolicy = dividendPolicy(managedCompany, reports, essentialMonthlyCost);
        long remainingBondCapacity = Math.max(0, enterpriseValue * 10 / 100 - outstandingPrincipal(managedCompany));
        List<BondOption> bondOptions = BOND_ISSUE_OPTIONS.stream().sorted()
                .map(percent -> bondOption(managedCompany, enterpriseValue, remainingBondCapacity, percent, current24RateBps))
                .toList();
        return new FinanceView(
                valuation.orElse(null),
                managedCompany.getPlayerOwnershipPercent(),
                governanceText(managedCompany.getPlayerOwnershipPercent()),
                governanceImpactText(managedCompany.getPlayerOwnershipPercent()),
                governanceWorkSlotPenalty(managedCompany),
                bonds,
                outstandingPrincipal(managedCompany),
                remainingBondCapacity,
                bondOptions,
                listingBenefitService.isListed(managedCompany),
                listingBenefitService.bondMonthlyInterestBasisPoints(managedCompany),
                credit.rating(),
                credit.summary(),
                String.format("연 %.1f%%", credit.baseAnnualRateBps() / 100.0),
                dividendPolicy.decisionPending(),
                dividendPolicy.positiveDividendAvailable(),
                dividendPolicy.period(),
                dividendPolicy.status(),
                dividendPolicy.reason(),
                dividendPolicy.amountLabel(),
                dividendPolicy.maximumDividend(),
                dividendPolicy.options()
        );
    }

    private DividendPolicy dividendPolicy(
            PlayerCompany company,
            List<CompanyQuarterlyReport> reports,
            long essentialMonthlyCost
    ) {
        if (reports.isEmpty()) {
            return new DividendPolicy(false, false, "첫 분기", "결산 대기",
                    "확정된 분기 실적이 없어 배당을 결정할 수 없습니다.",
                    "최대 배당 가능액", 0, List.of());
        }
        CompanyQuarterlyReport report = reports.getFirst();
        String period = FiscalQuarter.periodText(report, company.getPlayer());
        if (report.isDividendDecided()) {
            String status = report.getDividendRate() == 0
                    ? "무배당 결정 완료"
                    : "배당성향 " + report.getDividendRate() + "% 결정 완료";
            return new DividendPolicy(false, false, period, status,
                    "최근 확정 분기의 배당 결정을 완료했습니다.",
                    "확정 총배당금", report.getDividendAmount(), List.of());
        }

        long reserve = Math.addExact(upcomingConstructionPayment(company),
                Math.multiplyExact(essentialMonthlyCost, 6));
        long distributableCash = Math.max(0, company.getCorporateCash() - reserve);
        long maximumDividend = Math.min(Math.max(0, report.getNetIncome() / 2), distributableCash);
        String unavailableReason = null;
        if (report.getNetIncome() <= 0) {
            unavailableReason = "최근 확정 분기가 적자이므로 무배당만 선택할 수 있습니다.";
        } else if (company.isOperationsSuspended()) {
            unavailableReason = "기업 운영이 중단되어 무배당만 선택할 수 있습니다.";
        } else if (company.getUnpaidSettlementAmount() > 0) {
            unavailableReason = "미지급 정산금이 있어 무배당만 선택할 수 있습니다.";
        } else if (hasMaturedUnpaidBond(company)) {
            unavailableReason = "만기 미상환 회사채가 있어 무배당만 선택할 수 있습니다.";
        } else if (maximumDividend <= 0) {
            unavailableReason = "예정 투자금과 필수 운영비 6개월분을 제외하면 배당 재원이 없습니다.";
        }
        boolean positiveAvailable = unavailableReason == null;
        List<DividendOption> options = DIVIDEND_RATES.stream().sorted()
                .map(rate -> new DividendOption(
                        rate,
                        rate == 0 ? 0 : Math.min(report.getNetIncome() * rate / 100, distributableCash),
                        rate == 0 || positiveAvailable
                ))
                .toList();
        return new DividendPolicy(true, positiveAvailable, period,
                positiveAvailable ? "배당 결정 필요" : "배당 제한",
                positiveAvailable
                        ? "순이익과 배당 가능 현금 범위에서 배당성향을 선택할 수 있습니다."
                        : unavailableReason,
                "최대 배당 가능액",
                maximumDividend,
                options);
    }

    /** 개인 추가 자금은 최신 주당 기업가치로 플레이어 신주를 발행하는 유상증자로 처리한다. */
    @Transactional
    public long applyPlayerContribution(PlayerCompany company, long amount) {
        long newShares = amount / contributionPricePerShare(
                company, valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company));
        if (newShares <= 0) {
            return 0;
        }
        company.contributeCapital(amount, newShares);
        listedCompanyRepository.findByPlayerAndStockKey(
                        company.getPlayer(), CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY)
                .ifPresent(listedCompany -> listedCompany.issueFounderShares(newShares));
        return newShares;
    }

    private long contributionPricePerShare(PlayerCompany company, Optional<CompanyValuationSnapshot> valuation) {
        long referenceValue = valuation
                .map(CompanyValuationSnapshot::getEnterpriseValue)
                .orElse(Math.max(company.getPaidInCapital(), company.getCorporateCash()));
        return Math.max(1, referenceValue / Math.max(1, company.getIssuedShares()));
    }

    /** 내 지분 늘리기 칸에서 실행 뒤 지분을 미리 계산할 때 쓰는 값. */
    @Transactional(readOnly = true)
    public OwnershipView ownershipView(PlayerCompany company) {
        return new OwnershipView(
                company.getPlayerOwnershipPercent(), company.getIssuedShares(), company.getPlayerShares(),
                contributionPricePerShare(company, CompanyReadCache.forCompany(company.getId(), "latestValuation",
                        () -> valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company))),
                governanceImpactText(company.getPlayerOwnershipPercent()),
                governanceImpactText(51) + "|" + governanceImpactText(34) + "|" + governanceImpactText(20) + "|" + governanceImpactText(0));
    }

    public record OwnershipView(
            double percent, long issuedShares, long playerShares, long pricePerShare,
            String governanceImpact, String governanceSteps
    ) {
        public boolean whole() {
            return playerShares >= issuedShares;
        }
    }

    public int governanceWorkSlotPenalty(PlayerCompany company) {
        return governanceWorkSlotPenalty(company.getPlayerOwnershipPercent());
    }

    public static int governanceWorkSlotPenalty(double ownership) {
        if (ownership > 50) return 0;
        if (ownership >= 33.4) return 1;
        if (ownership >= 20) return 2;
        return 3;
    }

    private BondOption bondOption(
            PlayerCompany company,
            long enterpriseValue,
            long remainingCapacity,
            int percent,
            int annualRateBps
    ) {
        long principal = enterpriseValue * percent / 100;
        return new BondOption(percent, principal, monthlyInterestForRate(principal, annualRateBps),
                principal > 0 && principal <= remainingCapacity);
    }

    private String bondStatusText(CompanyBondStatus status) {
        return switch (status) {
            case ACTIVE -> "상환 중";
            case REPAID -> "상환 완료";
            case DEFAULTED -> "만기 미상환";
        };
    }

    static String governanceImpactText(double ownershipPercent) {
        if (ownershipPercent > 50) return "경영 제약 없음";
        if (ownershipPercent >= 33.4) return "이사회 승인 절차로 회사 전체 슬롯 1개 감소";
        if (ownershipPercent >= 20) return "강화된 이사회 통제로 회사 전체 슬롯 2개 감소";
        return "경영권 상실 위험으로 회사 전체 슬롯 3개 감소";
    }

    private int revenueMultiple(PlayerCompany company, CompanyQuarterlyReport report) {
        var reports = quarterlyRepository.findByCompanyOrderByQuarterSequenceDesc(company);
        CompanyQuarterlyReport previous = reports.stream()
                .filter(candidate -> candidate.getQuarterSequence() < report.getQuarterSequence())
                .findFirst().orElse(null);
        if (report.getQuarterSequence() == 1 || previous == null
                || previous.getRecurringRevenueAtEnd() <= 0) {
            return 6;
        }
        double growth = (report.getRecurringRevenueAtEnd() - previous.getRecurringRevenueAtEnd())
                * 100.0 / previous.getRecurringRevenueAtEnd();
        if (growth < 0) return 2;
        int growthMultiple = growth < 10 ? 3
                : growth < 25 ? 4
                : growth < 50 ? 5
                : 6;
        return Math.max(growthMultiple, maturityRevenueMultiple(company, report, reports));
    }

    /** 저성장 성숙기업의 가치가 분기 성장률 하나만으로 급락하지 않도록 지속 가능한 품질을 반영한다. */
    private int maturityRevenueMultiple(
            PlayerCompany company,
            CompanyQuarterlyReport report,
            List<CompanyQuarterlyReport> reports
    ) {
        if (company.getGrowthStage().ordinal() < CompanyGrowthStage.GROWTH.ordinal()) {
            return 3;
        }
        int multiple = 4;
        if (company.getPrototypeBenchmark() >= 400) {
            multiple++;
        }
        if (report.getPaidUsersAtEnd() >= 1_000_000L) {
            multiple++;
        }
        List<CompanyQuarterlyReport> recentReports = reports.stream()
                .filter(candidate -> candidate.getQuarterSequence() <= report.getQuarterSequence())
                .limit(2)
                .toList();
        boolean consecutiveProfits = recentReports.size() == 2
                && recentReports.stream().allMatch(candidate -> candidate.getOperatingProfit() > 0);
        if (consecutiveProfits) {
            multiple++;
        }
        return multiple;
    }

    private int adjustmentBasisPoints(
            PlayerCompany company,
            CompanyQuarterlyReport report,
            long essentialMonthlyCost
    ) {
        int adjustment = 10_000;
        int highestCompetitorBenchmark = competitorRepository.findByCompanyOrderById(company).stream()
                .mapToInt(competitor -> competitor.getBenchmark())
                .max().orElse(Integer.MAX_VALUE);
        if (company.getPrototypeBenchmark() >= highestCompetitorBenchmark) {
            adjustment += 1_000;
        }
        var reports = quarterlyRepository.findByCompanyOrderByQuarterSequenceDesc(company);
        CompanyQuarterlyReport previous = reports.stream()
                .filter(candidate -> candidate.getQuarterSequence() < report.getQuarterSequence())
                .findFirst().orElse(null);
        if (previous != null && report.getPaidUsersAtEnd() > previous.getPaidUsersAtEnd()) {
            adjustment += 500;
        }
        long activeIncidentCount = incidentRepository.findByCompanyOrderByIdDesc(company).stream()
                .filter(incident -> incident.hasCustomerImpact())
                .limit(3)
                .count();
        adjustment -= (int) activeIncidentCount * 500;

        List<Long> activeContractFees = contractRepository.findByCompanyOrderByIdDesc(company).stream()
                .filter(contract -> contract.getStatus() == CompanyCustomerContractStatus.ACTIVE
                        || contract.getStatus() == CompanyCustomerContractStatus.RENEWAL_OFFERED)
                .map(contract -> contract.getMonthlyFee())
                .toList();
        long totalContractFees = activeContractFees.stream().mapToLong(Long::longValue).sum();
        long largestContractFee = activeContractFees.stream().mapToLong(Long::longValue).max().orElse(0);
        if (totalContractFees > 0) {
            double concentration = largestContractFee * 100.0 / totalContractFees;
            if (concentration > 50) adjustment -= 1_000;
            else if (concentration > 35) adjustment -= 500;
        }
        if (essentialMonthlyCost > 0) {
            long runwayMonths = company.getCorporateCash() / essentialMonthlyCost;
            if (runwayMonths < 3) adjustment -= 1_500;
            else if (runwayMonths < 6) adjustment -= 800;
        }
        return Math.max(7_000, Math.min(11_500, adjustment));
    }

    private long annualizedOperatingProfit(List<CompanyMonthlySettlement> recentSettlements) {
        List<CompanyMonthlySettlement> months = recentSettlements.stream().limit(3).toList();
        if (months.isEmpty()) {
            return 0;
        }
        long total = months.stream().mapToLong(CompanyMonthlySettlement::getOperatingProfit).sum();
        return total * 12 / months.size();
    }

    private long outstandingPrincipal(PlayerCompany company) {
        return outstandingBonds(company).stream().mapToLong(CompanyBond::getPrincipal).sum();
    }

    private List<CompanyBond> outstandingBonds(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "outstandingBonds",
                () -> bondRepository.findByCompanyAndStatusInOrderByIdAsc(
                        company, List.of(CompanyBondStatus.ACTIVE, CompanyBondStatus.DEFAULTED)));
    }

    private boolean hasMaturedUnpaidBond(PlayerCompany company) {
        return outstandingBonds(company).stream()
                .anyMatch(bond -> bond.getStatus() == CompanyBondStatus.DEFAULTED);
    }

    private long upcomingConstructionPayment(PlayerCompany company) {
        return constructionRepository.findByCompanyOrderByIdDesc(company).stream()
                .filter(construction -> construction.getStatus() == CompanyComputeConstructionStatus.PAYMENT_DUE
                        || (construction.getStatus() == CompanyComputeConstructionStatus.ACTIVE
                        && construction.getTotalMonths() - construction.getElapsedMonths() <= 1))
                .mapToLong(construction -> construction.getCompletionPayment())
                .sum();
    }

    private long multiplyBasisPoints(long amount, int basisPoints) {
        return multiplyRatio(amount, basisPoints, 10_000);
    }

    private long multiplyRatio(long amount, long numerator, long denominator) {
        if (amount == 0 || numerator == 0) {
            return 0;
        }
        return java.math.BigInteger.valueOf(amount)
                .multiply(java.math.BigInteger.valueOf(numerator))
                .divide(java.math.BigInteger.valueOf(denominator))
                .longValueExact();
    }

    private String governanceText(double ownershipPercent) {
        if (ownershipPercent > 50) return "단독 경영";
        if (ownershipPercent >= 33.4) return "주요 결정 이사회 승인";
        if (ownershipPercent >= 20) return "이사회 제한 강화";
        return "경영권 상실 위험";
    }

    private int periodIndex(Player player) {
        return (player.getYear() - 1) * 12 + player.getMonth() - 1;
    }

    public record BondObligation(long interest, long principal, List<Long> dueBondIds) {
        public long totalCashOut() {
            return Math.addExact(interest, principal);
        }
    }

    public record FinanceView(
            CompanyValuationSnapshot valuation,
            double playerOwnershipPercent,
            String governance,
            String governanceImpact,
            int governanceWorkSlotPenalty,
            List<BondView> bonds,
            long outstandingPrincipal,
            long remainingBondCapacity,
            List<BondOption> bondOptions,
            boolean listedBenefitsActive,
            int bondMonthlyInterestBasisPoints,
            String creditRating,
            String creditSummary,
            String baseAnnualRateText,
            boolean dividendPending,
            boolean positiveDividendAvailable,
            String dividendPeriod,
            String dividendStatus,
            String dividendReason,
            String dividendAmountLabel,
            long maximumDividend,
            List<DividendOption> dividendOptions
    ) {
    }

    private record DividendPolicy(
            boolean decisionPending,
            boolean positiveDividendAvailable,
            String period,
            String status,
            String reason,
            String amountLabel,
            long maximumDividend,
            List<DividendOption> options
    ) {
    }

    public record DividendOption(int rate, long expectedAmount, boolean available) {
    }

    public record BondView(
            long id,
            String status,
            long principal,
            long monthlyInterest,
            int remainingMonths,
            boolean repayable,
            String creditRating,
            String annualRateText,
            boolean partialRepayable,
            boolean refinanceable,
            long refinanceNewMonthlyInterest,
            long refinanceFee
    ) {
    }

    public record BondOption(
            int percent,
            long principal,
            long monthlyInterest,
            boolean available
    ) {
    }
}
