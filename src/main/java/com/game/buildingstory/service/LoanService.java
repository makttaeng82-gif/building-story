package com.game.buildingstory.service;

import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.MonthlyRecordRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class LoanService {
    /*
     * 대출 한도와 상환 금액 계산을 담당한다.
     *
     * 건물 구매 서비스는 대출을 만들지만, 총 한도와 남은 원금 계산은 이 서비스에 위임한다.
     */
    private static final int RECORD_RETENTION_DAYS = 62;

    private final PlayerRepository playerRepository;
    private final LoanRepository loanRepository;
    private final MonthlyRecordRepository monthlyRecordRepository;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final CityMarketIndexService cityMarketIndexService;

    public LoanService(
            PlayerRepository playerRepository,
            LoanRepository loanRepository,
            MonthlyRecordRepository monthlyRecordRepository,
            OwnedBuildingRepository ownedBuildingRepository,
            CityMarketIndexService cityMarketIndexService
    ) {
        this.playerRepository = playerRepository;
        this.loanRepository = loanRepository;
        this.monthlyRecordRepository = monthlyRecordRepository;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.cityMarketIndexService = cityMarketIndexService;
    }

    @Transactional(readOnly = true)
    public List<Loan> loans(Player player) {
        return loanRepository.findByPlayer(player);
    }

    @Transactional(readOnly = true)
    public long remainingRepayment(Player player) {
        return loanRepository.findByPlayer(player).stream()
                .mapToLong(Loan::remainingRepayment)
                .sum();
    }

    @Transactional(readOnly = true)
    public long remainingPrincipal(Player player) {
        return loanRepository.findByPlayer(player).stream()
                .mapToLong(Loan::getPrincipal)
                .sum();
    }

    @Transactional(readOnly = true)
    public long availableLoanLimit(Player player) {
        return Math.max(0, loanLimit(player) - remainingPrincipal(player));
    }

    @Transactional(readOnly = true)
    public long loanLimit(Player player) {
        var buildings = ownedBuildingRepository.findByPlayerOrderById(player);
        if (buildings.isEmpty()) {
            return 0L;
        }
        var cityIndexes = cityMarketIndexService.indexPointsByCity(player);
        return buildings.stream()
                .mapToLong(building -> cityMarketIndexService.marketValue(building, cityIndexes) * 60 / 100)
                .sum();
    }

    /** 이 담보대출을 모두 갚았을 때 보여 줄 완납 장면. 건물에 걸리지 않은 대출이면 없다. */
    @Transactional(readOnly = true)
    public Optional<LoanPayoff> payoffOf(long playerId, long loanId) {
        List<Loan> loans = loanRepository.findByPlayer(playerRepository.findById(playerId).orElseThrow());
        return loans.stream()
                .filter(loan -> loan.getId().equals(loanId) && loan.isMortgage())
                .findFirst()
                .map(loan -> {
                    OwnedBuilding building = loan.getBuilding();
                    Integer slot = building.getBuildingSlot();
                    return new LoanPayoff(building.getName(), building.getCity(),
                            BuildingCatalog.imagePath(building.getCity(), slot == null ? 1 : slot),
                            loan.getPrincipal(), loan.getMonthlyPayment(), loans.size() == 1);
                });
    }

    public String repayLoan(long playerId, long loanId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Loan loan = loanRepository.findById(loanId).orElse(null);
        if (loan == null || !loan.getPlayer().getId().equals(player.getId())) {
            return "잘못된 대출";
        }
        return repayLoanPartialInternal(player, loan, loan.getPrincipal());
    }

    /** 개인 대출 부분 상환 (전액 입력 시 완제 삭제, 일부 상환 시 원금·월 이자 즉시 재계산). */
    public String repayLoanPartial(long playerId, long loanId, long amount) {
        if (amount <= 0L) {
            return "상환 금액은 1원 이상이어야 합니다";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Loan loan = loanRepository.findById(loanId).orElse(null);
        if (loan == null || !loan.getPlayer().getId().equals(player.getId())) {
            return "잘못된 대출";
        }
        long payAmount = Math.min(amount, loan.getPrincipal());
        return repayLoanPartialInternal(player, loan, payAmount);
    }

    private String repayLoanPartialInternal(Player player, Loan loan, long payAmount) {
        if (!player.spendCash(payAmount)) {
            return "상환금 부족 · 필요 금액 " + payAmount + "원";
        }
        String bName = buildingName(loan);
        if (payAmount >= loan.getPrincipal()) {
            loanRepository.delete(loan);
            saveRecord(player, RecordType.LOAN_PAYMENT, "대출상환", -payAmount, 0, bName, "전액상환");
            return "대출상환 완료";
        }
        loan.repayPartial(payAmount);
        loanRepository.save(loan);
        saveRecord(player, RecordType.LOAN_PAYMENT, "대출 부분상환", -payAmount, 0, bName,
                "잔여 원금 " + loan.getPrincipal() + "원 · 월 이자 " + loan.getMonthlyPayment() + "원");
        return "대출 부분상환 완료 · 잔여 원금 " + String.format("%,d원", loan.getPrincipal());
    }

    /** 보유 건물 담보 추가대출 (기존 담보대출이 있으면 원금 증액, 없으면 신규 담보대출 생성). */
    public String borrowAgainstBuilding(
            long playerId,
            long buildingId,
            long requestedAmount,
            long maxAllowed,
            int annualInterestBps
    ) {
        if (requestedAmount <= 0L) {
            return "대출 금액은 1원 이상이어야 합니다";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        OwnedBuilding building = ownedBuildingRepository.findById(buildingId).orElse(null);
        if (building == null || !building.getPlayer().getId().equals(player.getId())) {
            return "보유 중인 건물이 아닙니다";
        }
        if (building.isSpecializedBusiness()) {
            return "특화 운영사업 건물은 담보로 설정할 수 없습니다";
        }
        if (maxAllowed <= 0L) {
            return "추가 담보대출 가능 한도가 없습니다";
        }
        long amount = Math.min(requestedAmount, maxAllowed);
        Loan existing = loanRepository.findByPlayer(player).stream()
                .filter(l -> l.getBuilding() != null && l.getBuilding().getId().equals(building.getId()))
                .findFirst()
                .orElse(null);
        if (existing != null) {
            existing.increasePrincipal(amount, annualInterestBps);
            loanRepository.save(existing);
        } else {
            loanRepository.save(new Loan(player, building, amount, annualInterestBps));
        }
        player.addCash(amount);
        saveRecord(player, RecordType.LOAN_PAYMENT, "담보 추가대출", amount, 0, building.getName(),
                String.format("연 %.1f%% · 현금 입금", annualInterestBps / 100.0));
        return building.getName() + " 담보 추가대출 완료 · +" + String.format("%,d원", amount);
    }

    /** 개별 대출 우대금리 갈아타기 (더 낮은 금리일 때만 적용). */
    public String refinanceLoanRate(long playerId, long loanId, int targetAnnualInterestBps) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        Loan loan = loanRepository.findById(loanId).orElse(null);
        if (loan == null || !loan.getPlayer().getId().equals(player.getId())) {
            return "잘못된 대출";
        }
        long beforePayment = loan.getMonthlyPayment();
        if (!loan.applyLowerInterestRate(targetAnnualInterestBps)) {
            return "현재 적용 금리보다 낮은 우대금리가 아닙니다";
        }
        loanRepository.save(loan);
        long saved = Math.max(0L, beforePayment - loan.getMonthlyPayment());
        saveRecord(player, RecordType.LOAN_PAYMENT, "우대금리 갈아타기", 0L, 0, buildingName(loan),
                loan.rateText() + " · 월 이자 -" + String.format("%,d원", saved));
        return "우대금리 갈아타기 완료 (" + loan.rateText() + " · 월 이자 -" + String.format("%,d원", saved) + ")";
    }

    /** 보유 대출 일괄 우대금리 갈아타기 (더 낮은 금리 대상만 일괄 적용). */
    public String refinanceAllLoans(long playerId, int targetAnnualInterestBps) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        List<Loan> loans = loanRepository.findByPlayer(player);
        int updated = 0;
        long totalSaved = 0L;
        for (Loan loan : loans) {
            long before = loan.getMonthlyPayment();
            if (loan.applyLowerInterestRate(targetAnnualInterestBps)) {
                loanRepository.save(loan);
                updated++;
                totalSaved = Math.addExact(totalSaved, Math.max(0L, before - loan.getMonthlyPayment()));
            }
        }
        if (updated == 0) {
            return "갈아타기 가능한 고금리 대출이 없습니다";
        }
        String rateLabel = String.format("연 %.1f%%", targetAnnualInterestBps / 100.0);
        saveRecord(player, RecordType.LOAN_PAYMENT, "일괄 우대금리 갈아타기", 0L, 0, null,
                updated + "건 " + rateLabel + " 적용 · 월 이자 -" + String.format("%,d원", totalSaved));
        return "대출 " + updated + "건 일괄 갈아타기 완료 (" + rateLabel + " · 월 이자 -" + String.format("%,d원", totalSaved) + ")";
    }

    public String processMaturity(Player player) {
        String notice = "";
        for (Loan loan : loanRepository.findByPlayer(player)) {
            long interest = loan.getMonthlyPayment();
            if (!player.payLoanInterest(interest)) {
                loan.recordDelinquency();
                player.recordLoanDelinquencyDay(player.getElapsedDays());
                saveRecord(player, RecordType.LOAN_PAYMENT, "대출이자 연체", null, 0, buildingName(loan), "연체 " + loan.getDelinquentMonths() + "개월");
                notice = appendNotice(notice, "대출이자 연체 " + loan.getDelinquentMonths() + "개월");
                if (loan.getDelinquentMonths() >= 2 && loan.getBuilding() != null) {
                    notice = appendNotice(notice, foreclose(player, loan));
                }
                continue;
            }
            loan.recordPayment();
            loan.advanceMonth();
            saveRecord(player, RecordType.LOAN_PAYMENT, "대출이자", -interest, 0, buildingName(loan), loan.rateText());
            if (loan.isMatured()) {
                loan.refinance();
                notice = appendNotice(notice, loan.getBuilding() == null
                        ? "일반 대출 24개월 자동 갱신" : "담보대출 24개월 자동 재심사 통과");
            }
        }
        return notice;
    }

    public void createEmergencyLoan(Player player, long amount) {
        if (amount <= 0L) {
            return;
        }
        loanRepository.save(new Loan(player, amount));
    }

    private String foreclose(Player player, Loan loan) {
        OwnedBuilding building = loan.getBuilding();
        if (building == null || building.isProtectedTenant()) {
            return "담보 처분 보류";
        }
        long forcedSalePrice = cityMarketIndexService.marketValue(player, building) * 90 / 100;
        long remainingProceeds = Math.max(0L, forcedSalePrice - loan.getPrincipal());
        long deposit = building.getHeldDepositAmount();
        long leasePenalty = building.specialLeaseSalePenalty();
        long payout = Math.max(0L, remainingProceeds - deposit - leasePenalty);
        long shortfall = Math.max(0L, deposit + leasePenalty - remainingProceeds);
        long paidCash = Math.min(Math.max(0L, player.getCash()), shortfall);
        long emergencyPrincipal = shortfall - paidCash;
        if (paidCash > 0 || emergencyPrincipal > 0) {
            player.spendCash(paidCash);
            createEmergencyLoan(player, emergencyPrincipal);
            saveRecord(player, deposit > 0 ? RecordType.TENANT_DEPOSIT : RecordType.BUILDING_SELL,
                    deposit > 0 ? "강제매각 · 보증금 반환" : "강제매각 · 특수임대 위약금", -paidCash, 0,
                    building.getName(), "매각 후 부족분 · 긴급 대출 " + emergencyPrincipal + "원");
        }
        if (payout > 0) {
            player.addCash(payout);
        }
        // P1-05: 강제매각 금액이 대출 원금보다 적을 때 미상환 원금이 소멸되지 않고 무담보 채무로 유지되어야 한다.
        long uncoveredPrincipal = Math.max(0L, loan.getPrincipal() - forcedSalePrice);
        if (uncoveredPrincipal > 0L) {
            loan.retainAfterSale(uncoveredPrincipal);
            loanRepository.save(loan);
        } else {
            loanRepository.delete(loan);
        }
        ownedBuildingRepository.delete(building);
        saveRecord(player, RecordType.BUILDING_SELL, "담보 강제매각", payout, 0, building.getName(),
                "감정가 90% · 대출원금 우선상환"
                        + (uncoveredPrincipal > 0L ? " · 잔여 채무 " + uncoveredPrincipal + "원 유지" : "")
                        + (deposit > 0 ? " · 보증금 정산 " + deposit + "원" : "")
                        + (leasePenalty > 0 ? " · 특수임대 위약금 " + leasePenalty + "원" : ""));
        return building.getName() + " 담보 강제매각"
                + (uncoveredPrincipal > 0L ? " · 잔여 채무 " + String.format("%,d원", uncoveredPrincipal) + " 유지" : "")
                + (deposit > 0 ? " · 보증금 정산" : "")
                + (leasePenalty > 0 ? " · 특수임대 위약금 정산" : "");
    }

    private String buildingName(Loan loan) {
        return loan.getBuilding() == null ? loan.getSoldBuildingName() : loan.getBuilding().getName();
    }

    private String appendNotice(String base, String addition) {
        if (addition == null || addition.isBlank()) {
            return base;
        }
        if (base == null || base.isBlank()) {
            return addition;
        }
        return base + " · " + addition;
    }

    private void saveRecord(Player player, RecordType type, String title, Long amount, int reputationChange, String buildingName, String memo) {
        monthlyRecordRepository.save(new MonthlyRecord(player, type, title, amount, reputationChange, buildingName, memo));
        monthlyRecordRepository.deleteByPlayerAndElapsedDaysLessThan(player, Math.max(1, player.getElapsedDays() - RECORD_RETENTION_DAYS + 1));
    }
}
