package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyListing;
import com.game.buildingstory.domain.CompanyListingStatus;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.CompanyListingRepository;
import com.game.buildingstory.repo.CompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.CompanyValuationSnapshotRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** IPO 신청, 준비 진행과 취소의 상태 변경을 한 트랜잭션 경계에서 처리한다. */
@Service
public class CompanyIpoService {
    /** 상장이 확정됐을 때의 안내 문구는 이 말로 시작한다. */
    public static final String LISTED_NOTICE = "상장 완료";
    private final PlayerRepository playerRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyListingRepository listingRepository;
    private final CompanyIpoQualificationService qualificationService;
    private final CompanyWorkforceService workforceService;
    private final CompanyCashLedgerService cashLedgerService;
    private final CompanyValuationSnapshotRepository valuationRepository;
    private final ListedCompanyRepository listedCompanyRepository;
    private final StockPriceHistoryRepository priceHistoryRepository;
    private final CompanyQuarterlyReportRepository quarterlyReportRepository;
    private final CompanyNewsService companyNewsService;
    private final CompanyDisclosureService disclosureService;

    public CompanyIpoService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyListingRepository listingRepository,
            CompanyIpoQualificationService qualificationService,
            CompanyWorkforceService workforceService,
            CompanyCashLedgerService cashLedgerService,
            CompanyValuationSnapshotRepository valuationRepository,
            ListedCompanyRepository listedCompanyRepository,
            StockPriceHistoryRepository priceHistoryRepository,
            CompanyQuarterlyReportRepository quarterlyReportRepository,
            CompanyNewsService companyNewsService,
            CompanyDisclosureService disclosureService,
            MonthlyRecordRepository monthlyRecordRepository
    ) {
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.listingRepository = listingRepository;
        this.qualificationService = qualificationService;
        this.workforceService = workforceService;
        this.cashLedgerService = cashLedgerService;
        this.valuationRepository = valuationRepository;
        this.listedCompanyRepository = listedCompanyRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.quarterlyReportRepository = quarterlyReportRepository;
        this.companyNewsService = companyNewsService;
        this.disclosureService = disclosureService;
    }

    /**
     * 화면에 필요한 IPO 자격, 현재 진행 상태와 공모비율별 예상 결과를 같은 정책으로 계산한다.
     * 신청 전에는 일반 자격을, 준비가 시작된 뒤에는 기존 신청 자체를 결격으로 보지 않는 최종 자격을 사용한다.
     */
    @Transactional(readOnly = true)
    public CompanyIpoOverview overview(PlayerCompany company) {
        CompanyListing listing = CompanyReadCache.forCompany(company.getId(), "listing",
                () -> listingRepository.findByCompany(company)).orElse(null);
        boolean activeApplication = listing != null
                && listing.getStatus() != CompanyListingStatus.CANCELLED;
        CompanyIpoQualification qualification = activeApplication
                ? qualificationService.evaluateForFinalReview(company)
                : qualificationService.evaluate(company);
        long valuation = CompanyReadCache.forCompany(company.getId(), "latestValuation",
                        () -> valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company))
                .map(snapshot -> snapshot.getEnterpriseValue())
                .orElse(0L);
        List<CompanyIpoOverview.OfferOption> options = valuation <= 0
                ? List.of()
                : CompanyIpoPolicy.OFFER_PERCENT_OPTIONS.stream()
                        .sorted()
                        .map(percent -> offerOption(company, valuation, percent))
                        .toList();
        boolean strategyFinanceAvailable = qualification.checks().stream()
                .filter(check -> check.requirement() == CompanyIpoRequirement.STRATEGY_FINANCE)
                .anyMatch(check -> check.currentValue() > 0);
        boolean workCapacityAvailable = activeApplication
                || (strategyFinanceAvailable && workforceService.canReserveMajorWork(
                        company,
                        CompanyDepartmentType.STRATEGY_FINANCE,
                        CompanyIpoPolicy.STRATEGY_FINANCE_WORKLOAD
                ));
        return new CompanyIpoOverview(
                listing == null ? null : listing.getStatus(),
                qualification,
                valuation,
                listing == null ? 0 : listing.getSelectedOfferPercent(),
                listing == null ? 0 : listing.getPreparationMonthsCompleted(),
                listing == null ? CompanyIpoPolicy.PREPARATION_COST : listing.getPreparationCost(),
                listing == null ? 0 : listing.getOfferPrice(),
                listing == null ? 0 : listing.getNewShares(),
                listing == null ? 0 : listing.getProceeds(),
                listing == null ? null : listing.getListedElapsedDay(),
                workCapacityAvailable,
                options
        );
    }

    public record ListedCapitalActionSnapshot(
            long currentPrice,
            List<BuybackOption> buybacks,
            long blockDeal5Shares,
            long blockDeal5Price,
            long blockDeal5Proceeds,
            double blockDeal5AfterOwnership,
            boolean blockDeal5Available
    ) {
    }

    public record BuybackOption(
            int percent, long shares, long cost, double afterOwnership, String governanceImpact, boolean available, String reason
    ) {
    }

    /** 시장에서 거래되는 주식보다 많이 사들일 수는 없다. */
    private static long buybackQuantity(PlayerCompany company, long marketShares, int percent) {
        return Math.min(company.getIssuedShares() * percent / 100L, marketShares);
    }

    private static BuybackOption buybackOption(PlayerCompany company, long marketShares, long price, int percent) {
        long shares = buybackQuantity(company, marketShares, percent);
        long cost = Math.multiplyExact(shares, price);
        double afterOwnership = company.getPlayerShares() * 100.0 / Math.max(1L, company.getIssuedShares() - shares);
        String reason = company.isOperationsSuspended() ? "운영 재개 뒤 가능"
                : shares <= 0 ? "시장에 남은 주식 없음"
                : company.getCorporateCash() < cost ? "법인 현금 부족" : "";
        return new BuybackOption(percent, shares, cost, afterOwnership,
                CompanyFinanceService.governanceImpactText(afterOwnership), reason.isEmpty(), reason);
    }

    @Transactional(readOnly = true)
    public ListedCapitalActionSnapshot listedCapitalActions(PlayerCompany company) {
        CompanyListing listing = listingRepository.findByCompany(company).orElse(null);
        if (listing == null || listing.getStatus() != CompanyListingStatus.LISTED) {
            return null;
        }
        long currentPrice = currentListedPrice(company.getPlayer(), listing);
        ListedCompany listed = listedCompanyRepository.findByPlayerAndStockKey(company.getPlayer(), listing.getStockKey()).orElse(null);
        long marketShares = listed == null ? Math.max(0L, company.getIssuedShares() - company.getPlayerShares()) : listed.getMarketParticipantShares();

        long blockShares = company.getIssuedShares() * 5L / 100L;
        long dealPrice = Math.max(1_000L, currentPrice * 95L / 100L);
        long blockProceeds = blockShares > 0 ? Math.multiplyExact(blockShares, dealPrice) : 0L;
        long playerAfterBlock = Math.max(0L, company.getPlayerShares() - blockShares);
        double blockAfterOwnership = playerAfterBlock * 100.0 / Math.max(1L, company.getIssuedShares());
        boolean blockAvailable = !company.isOperationsSuspended()
                && blockShares > 0
                && company.getPlayerShares() >= blockShares
                && (listed == null || listed.getFounderShares() >= blockShares)
                && CompanyIpoPolicy.preservesMinimumPlayerOwnership(playerAfterBlock, company.getIssuedShares());

        return new ListedCapitalActionSnapshot(
                currentPrice,
                List.of(buybackOption(company, marketShares, currentPrice, 2),
                        buybackOption(company, marketShares, currentPrice, 5)),
                blockShares,
                dealPrice,
                blockProceeds,
                blockAfterOwnership,
                blockAvailable
        );
    }

    @Transactional
    public String buybackShares(long playerId, int percent) {
        if (percent != 2 && percent != 5) {
            return "자사주 매입 비율은 2% 또는 5%만 가능합니다.";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || company.isOperationsSuspended()) {
            return "정상 운영 중인 상장 기업만 자사주를 매입할 수 있습니다.";
        }
        CompanyListing listing = listingRepository.findByCompany(company).orElse(null);
        if (listing == null || listing.getStatus() != CompanyListingStatus.LISTED) {
            return "상장 완료된 기업만 자사주를 매입할 수 있습니다.";
        }
        ListedCompany listed = listedCompanyRepository.findByPlayerAndStockKey(player, listing.getStockKey()).orElse(null);
        if (listed == null) {
            return "상장 주식 정보를 찾을 수 없습니다.";
        }
        long shares = buybackQuantity(company, listed.getMarketParticipantShares(), percent);
        if (shares <= 0) {
            return "매입 가능한 시장 유통 주식이 없습니다.";
        }
        long currentPrice = currentListedPrice(player, listing);
        long cost = Math.multiplyExact(shares, currentPrice);
        if (!cashLedgerService.withdraw(
                company,
                "ipo-buyback:" + player.getElapsedDays() + ":" + shares + ":" + company.getIssuedShares(),
                CompanyCashFlowType.FINANCING,
                "자사주 매입·소각",
                cost)) {
            return "자사주 매입 법인현금 부족 · 필요 " + String.format("%,d원", cost);
        }
        if (!listed.cancelMarketShares(shares)) {
            throw new IllegalStateException("상장사 시장 유통 주식 소각 실패");
        }
        company.cancelMarketShares(shares);
        disclosureService.sharesCancelled(company, shares, cost);
        return String.format("자사주 %,d주 매입·소각 완료 · 창업자 지분 %.1f%%", shares, company.getPlayerOwnershipPercent());
    }

    @Transactional
    public String sellBlockDeal(long playerId, int percent) {
        if (percent != 5 && percent != 10) {
            return "구주 블록딜 비율은 5% 또는 10%만 가능합니다.";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || company.isOperationsSuspended()) {
            return "정상 운영 중인 상장 기업만 구주 블록딜을 진행할 수 있습니다.";
        }
        CompanyListing listing = listingRepository.findByCompany(company).orElse(null);
        if (listing == null || listing.getStatus() != CompanyListingStatus.LISTED) {
            return "상장 완료된 기업만 구주 블록딜을 진행할 수 있습니다.";
        }
        ListedCompany listed = listedCompanyRepository.findByPlayerAndStockKey(player, listing.getStockKey()).orElse(null);
        if (listed == null) {
            return "상장 주식 정보를 찾을 수 없습니다.";
        }
        long shares = company.getIssuedShares() * percent / 100L;
        if (shares <= 0 || company.getPlayerShares() < shares || listed.getFounderShares() < shares) {
            return "매각할 수 있는 창업자 보유 지분이 부족합니다.";
        }
        long remainingPlayerShares = company.getPlayerShares() - shares;
        if (!CompanyIpoPolicy.preservesMinimumPlayerOwnership(remainingPlayerShares, company.getIssuedShares())) {
            return "구주 매각 후에도 창업자 지분은 20% 이상 유지해야 합니다.";
        }
        long currentPrice = currentListedPrice(player, listing);
        long dealPrice = Math.max(1_000L, currentPrice * 95L / 100L);
        long proceeds = Math.multiplyExact(shares, dealPrice);
        if (!listed.transferFounderSharesToMarket(shares)) {
            throw new IllegalStateException("상장사 창업자 지분 이전 실패");
        }
        company.sellPlayerShares(shares);
        player.addCash(proceeds);
        monthlyRecordRepository.save(new MonthlyRecord(player, RecordType.COMPANY, "내 회사 지분 매각", proceeds, 0, null,
                company.getCompanyName() + String.format(" · %,d주", shares)));
        disclosureService.ownerSharesSold(company, shares, percent, dealPrice);
        return String.format("구주 블록딜 %,d주 매각 완료 · 개인 현금 +%,d원 · 남은 지분 %.1f%%",
                shares, proceeds, company.getPlayerOwnershipPercent());
    }

    private long currentListedPrice(Player player, CompanyListing listing) {
        return priceHistoryRepository
                .findFirstByPlayerAndStockKeyOrderByElapsedDaysDescIdDesc(player, listing.getStockKey())
                .map(StockPriceHistory::getClosePrice)
                .filter(price -> price > 0)
                .orElse(Math.max(1_000L, listing.getOfferPrice()));
    }

    private CompanyIpoOverview.OfferOption offerOption(
            PlayerCompany company,
            long valuation,
            int percent
    ) {
        long newShares = CompanyIpoPolicy.calculateNewShares(company.getIssuedShares(), percent);
        long offerPrice = CompanyIpoPolicy.calculateOfferPrice(valuation, company.getIssuedShares());
        long issuedAfterListing = Math.addExact(company.getIssuedShares(), newShares);
        boolean preservesMinimumOwnership = CompanyIpoPolicy.preservesMinimumPlayerOwnership(
                company.getPlayerShares(), issuedAfterListing);
        return new CompanyIpoOverview.OfferOption(
                percent,
                newShares,
                offerPrice,
                CompanyIpoPolicy.calculateProceeds(newShares, offerPrice),
                company.getPlayerShares() * 100.0 / issuedAfterListing,
                preservesMinimumOwnership
        );
    }

    /**
     * 자격 확인, 업무 슬롯 예약, 준비비 차감과 신청 저장을 함께 처리한다.
     * 중간 단계가 실패하면 트랜잭션이 롤백되어 슬롯이나 현금만 변경된 상태가 남지 않는다.
     */
    @Transactional
    public String apply(long playerId, int offerPercent) {
        if (!CompanyIpoPolicy.isValidOfferPercent(offerPercent)) {
            return "공모비율은 15%, 25%, 35% 중에서 선택해야 합니다.";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        CompanyIpoQualification qualification = qualificationService.evaluate(company);
        if (!qualification.canApply()) {
            return "IPO 신청 조건 미충족 · " + qualification.unmetChecks().size() + "개 조건 확인 필요";
        }
        long requestedNewShares = CompanyIpoPolicy.calculateNewShares(
                company.getIssuedShares(), offerPercent);
        long requestedIssuedShares = Math.addExact(company.getIssuedShares(), requestedNewShares);
        if (!CompanyIpoPolicy.preservesMinimumPlayerOwnership(
                company.getPlayerShares(), requestedIssuedShares)) {
            return "상장 후 플레이어 지분이 20% 미만이 되는 공모는 신청할 수 없습니다.";
        }
        if (company.getCorporateCash() < CompanyIpoPolicy.PREPARATION_COST) {
            return "법인현금 부족 · IPO 준비비 "
                    + CompanyIpoPolicy.PREPARATION_COST / 100_000_000L + "억원 필요";
        }
        if (!workforceService.canReserveMajorWork(
                company,
                CompanyDepartmentType.STRATEGY_FINANCE,
                CompanyIpoPolicy.STRATEGY_FINANCE_WORKLOAD
        )) {
            return "IPO를 시작할 전사·전략재무 업무 여력이 부족합니다.";
        }

        CompanyListing listing = listingRepository.findByCompany(company).orElse(null);
        workforceService.reserveMajorWork(
                company,
                CompanyDepartmentType.STRATEGY_FINANCE,
                CompanyIpoPolicy.STRATEGY_FINANCE_WORKLOAD
        );
        if (listing == null) {
            listing = new CompanyListing(
                    company,
                    CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY,
                    offerPercent,
                    player.getElapsedDays(),
                    CompanyIpoPolicy.PREPARATION_COST
            );
        } else {
            listing.restartApplication(
                    offerPercent,
                    player.getElapsedDays(),
                    CompanyIpoPolicy.PREPARATION_COST
            );
        }
        if (!cashLedgerService.withdraw(
                company,
                "ipo:preparation:" + listing.getApplicationSequence(),
                CompanyCashFlowType.FINANCING,
                "IPO 준비비",
                CompanyIpoPolicy.PREPARATION_COST
        )) {
            throw new IllegalStateException("IPO 준비비 거래를 기록하지 못했습니다.");
        }
        listingRepository.save(listing);
        companyNewsService.recordIpoApplication(company, listing);
        return "IPO 신청 완료 · 공모비율 " + offerPercent + "% · 준비기간 "
                + CompanyIpoPolicy.PREPARATION_MONTHS + "개월";
    }

    /** 정상 월 정산이 끝났을 때 호출되며, 운영중단 월에는 호출되지 않아 준비도 함께 정지한다. */
    @Transactional
    public String processSuccessfulMonth(PlayerCompany company) {
        CompanyListing listing = listingRepository.findByCompany(company).orElse(null);
        if (listing == null || listing.getStatus() != CompanyListingStatus.PREPARING) {
            return "";
        }
        boolean becameReady = listing.advancePreparationMonth(CompanyIpoPolicy.PREPARATION_MONTHS);
        if (!becameReady) {
            return "IPO 준비 " + listing.getPreparationMonthsCompleted()
                    + "/" + CompanyIpoPolicy.PREPARATION_MONTHS + "개월";
        }
        companyNewsService.recordIpoReady(company, listing);
        boolean qualified = qualificationService.evaluateForFinalReview(company).canApply();
        return qualified
                ? "IPO 준비 완료 · 최종 상장 확정 가능"
                : "IPO 준비 완료 · 최종 심사 조건 회복 필요";
    }

    /** 준비비는 환불하지 않고 예약했던 전사·전략재무 업무 슬롯만 반환한다. */
    @Transactional
    public String cancel(long playerId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        CompanyListing listing = listingRepository.findByCompany(company).orElse(null);
        if (listing == null || (listing.getStatus() != CompanyListingStatus.PREPARING
                && listing.getStatus() != CompanyListingStatus.READY)) {
            return "취소할 IPO 신청이 없습니다.";
        }
        workforceService.releaseMajorWork(
                company,
                CompanyDepartmentType.STRATEGY_FINANCE,
                CompanyIpoPolicy.STRATEGY_FINANCE_WORKLOAD
        );
        listing.cancel();
        return "IPO 신청 취소 · 준비비는 반환되지 않음";
    }

    /**
     * 최신 확정 지분가치로 공모조건을 다시 계산하고 신주·공모대금·상장기업·첫 가격을 함께 확정한다.
     * 어느 한 저장이 실패하면 전체가 롤백되어 주식 수와 법인현금이 서로 어긋나지 않는다.
     */
    @Transactional
    public String confirmListing(long playerId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        CompanyListing listing = listingRepository.findByCompany(company).orElse(null);
        if (listing == null || listing.getStatus() != CompanyListingStatus.READY) {
            return "상장 확정 가능한 IPO가 없습니다.";
        }
        CompanyIpoQualification qualification = qualificationService.evaluateForFinalReview(company);
        if (!qualification.canApply()) {
            return "최종 상장 조건 미충족 · " + qualification.unmetChecks().size() + "개 조건 확인 필요";
        }
        if (listedCompanyRepository.findByPlayerAndStockKey(player, listing.getStockKey()).isPresent()
                || priceHistoryRepository.existsByPlayerAndStockKey(player, listing.getStockKey())) {
            throw new IllegalStateException("플레이어 기업 상장 데이터가 이미 존재합니다.");
        }

        long valuation = valuationRepository.findFirstByCompanyOrderByQuarterSequenceDesc(company)
                .orElseThrow(() -> new IllegalStateException("확정 기업가치가 없습니다."))
                .getEnterpriseValue();
        long existingShares = company.getIssuedShares();
        long playerShares = company.getPlayerShares();
        long newShares = CompanyIpoPolicy.calculateNewShares(
                existingShares, listing.getSelectedOfferPercent());
        long issuedSharesAfterListing = Math.addExact(existingShares, newShares);
        if (!CompanyIpoPolicy.preservesMinimumPlayerOwnership(
                playerShares, issuedSharesAfterListing)) {
            return "상장 후 플레이어 지분이 20% 미만이 되는 공모는 진행할 수 없습니다.";
        }
        long offerPrice = CompanyIpoPolicy.calculateOfferPrice(valuation, existingShares);
        long proceeds = CompanyIpoPolicy.calculateProceeds(newShares, offerPrice);
        long existingExternalShares = Math.subtractExact(existingShares, playerShares);
        var reportsAtListing = quarterlyReportRepository
                .findByCompanyOrderByQuarterSequenceDesc(company);
        int latestQuarterSequence = reportsAtListing.stream()
                .findFirst()
                .map(com.game.buildingstory.domain.CompanyQuarterlyReport::getQuarterSequence)
                .orElse(-1);
        int latestDividendQuarterSequence = reportsAtListing.stream()
                .filter(com.game.buildingstory.domain.CompanyQuarterlyReport::isDividendDecided)
                .mapToInt(com.game.buildingstory.domain.CompanyQuarterlyReport::getQuarterSequence)
                .max()
                .orElse(-1);

        company.issueExternalShares(newShares);
        if (!cashLedgerService.deposit(
                company,
                "ipo:proceeds:" + listing.getApplicationSequence(),
                CompanyCashFlowType.FINANCING,
                "IPO 공모대금",
                proceeds
        )) {
            throw new IllegalStateException("IPO 공모대금 거래를 기록하지 못했습니다.");
        }
        listedCompanyRepository.save(new ListedCompany(
                player,
                listing.getStockKey(),
                issuedSharesAfterListing,
                playerShares,
                existingExternalShares,
                newShares,
                0,
                0
        ));
        priceHistoryRepository.save(new StockPriceHistory(
                player,
                listing.getStockKey(),
                offerPrice,
                offerPrice,
                offerPrice,
                offerPrice,
                Math.max(1, newShares / 100)
        ));
        listing.completeListing(
                valuation,
                offerPrice,
                newShares,
                proceeds,
                player.getElapsedDays(),
                latestQuarterSequence,
                latestDividendQuarterSequence
        );
        company.recordListing(player.getElapsedDays());
        PhoneRecords.first(player, PhoneRecords.First.IPO);
        companyNewsService.recordIpoListing(company, listing);
        workforceService.releaseMajorWork(
                company,
                CompanyDepartmentType.STRATEGY_FINANCE,
                CompanyIpoPolicy.STRATEGY_FINANCE_WORKLOAD
        );
        return LISTED_NOTICE + " · 공모가 " + offerPrice + "원 · 법인 조달금 " + proceeds + "원";
    }
}
