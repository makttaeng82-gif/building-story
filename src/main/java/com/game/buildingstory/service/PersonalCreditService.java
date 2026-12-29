package com.game.buildingstory.service;

import com.game.buildingstory.domain.Loan;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.PersonalCreditGrade;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.LoanRepository;
import com.game.buildingstory.repo.OwnedBuildingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 부동산 단계 개인 신용등급 및 개인 대출 한도(담보 한도 + 임대수익 신용한도) 산출 서비스.
 * NetWorthService -> LoanService 기존 의존 방향과 순환이 생기지 않도록 단방향으로 분리한다.
 */
@Service
public class PersonalCreditService {
    public static final int DELINQUENCY_HISTORY_WINDOW_DAYS = 180;

    private final NetWorthService netWorthService;
    private final CityMarketIndexService cityMarketIndexService;
    private final OwnedBuildingRepository ownedBuildingRepository;
    private final LoanRepository loanRepository;

    public PersonalCreditService(
            NetWorthService netWorthService,
            CityMarketIndexService cityMarketIndexService,
            OwnedBuildingRepository ownedBuildingRepository,
            LoanRepository loanRepository
    ) {
        this.netWorthService = netWorthService;
        this.cityMarketIndexService = cityMarketIndexService;
        this.ownedBuildingRepository = ownedBuildingRepository;
        this.loanRepository = loanRepository;
    }

    public record CreditSnapshot(
            PersonalCreditGrade grade,
            double ltvPercent,
            long netWorthTotal,
            long totalPropertyValue,
            long totalDebt,
            long collateralLimit,
            long rentCreditLimit,
            long totalLimit,
            long availableTotalLimit,
            long totalMonthlyInterest,
            int refinancableLoanCount,
            long refinancableMonthlySavings,
            boolean activeDelinquency,
            boolean recentDelinquency,
            String nextGradeHint
    ) {
        public long additionalLimitForBuilding(long buildingMarketValue, long existingBuildingPrincipal) {
            if (grade == PersonalCreditGrade.B || buildingMarketValue <= 0L) {
                return 0L;
            }
            long buildingLimit = buildingMarketValue * grade.getLtvPercent() / 100L;
            long perBuildingRemaining = Math.max(0L, buildingLimit - Math.max(0L, existingBuildingPrincipal));
            return Math.max(0L, Math.min(perBuildingRemaining, availableTotalLimit));
        }
    }

    @Transactional(readOnly = true)
    public CreditSnapshot evaluate(Player player, long monthlyNetRentIncome) {
        List<OwnedBuilding> buildings = ownedBuildingRepository.findByPlayerOrderById(player);
        List<Loan> loans = loanRepository.findByPlayer(player);
        long netWorthTotal = netWorthService.snapshot(player, buildings).total();
        return evaluate(player, buildings, loans, netWorthTotal, monthlyNetRentIncome);
    }

    /** 요청당 1회 로드된 메모리 데이터만으로 개인 신용등급과 대출 한도를 계산한다 (추가 SQL 0건). */
    public CreditSnapshot evaluate(
            Player player,
            List<OwnedBuilding> buildings,
            List<Loan> loans,
            long netWorthTotal,
            long monthlyNetRentIncome
    ) {
        var cityIndexes = buildings.isEmpty() ? java.util.Map.<String, Integer>of() : cityMarketIndexService.indexPointsByCity(player);
        long[] buildingValues = new long[buildings.size()];
        long totalPropertyValue = 0L;
        for (int i = 0; i < buildings.size(); i++) {
            long marketValue = cityMarketIndexService.marketValue(buildings.get(i), cityIndexes);
            buildingValues[i] = marketValue;
            totalPropertyValue = Math.addExact(totalPropertyValue, marketValue);
        }
        long totalDebt = 0L;
        long totalMonthlyInterest = 0L;
        boolean activeDelinquency = false;
        for (Loan loan : loans) {
            totalDebt = Math.addExact(totalDebt, loan.getPrincipal());
            totalMonthlyInterest = Math.addExact(totalMonthlyInterest, loan.getMonthlyPayment());
            if (loan.getDelinquentMonths() > 0) {
                activeDelinquency = true;
            }
        }
        double ltvPercent;
        if (totalPropertyValue <= 0L) {
            ltvPercent = totalDebt > 0L ? 100.0 : 0.0;
        } else {
            ltvPercent = (totalDebt * 100.0) / totalPropertyValue;
        }
        Integer lastDelinquentDay = player.getLastLoanDelinquentDay();
        boolean recentDelinquency = lastDelinquentDay != null
                && (player.getElapsedDays() - lastDelinquentDay) < DELINQUENCY_HISTORY_WINDOW_DAYS;

        PersonalCreditGrade grade = resolveGrade(
                activeDelinquency, recentDelinquency, netWorthTotal, ltvPercent, player.getReputation());

        long collateralLimit = 0L;
        for (long marketValue : buildingValues) {
            collateralLimit = Math.addExact(collateralLimit, marketValue * grade.getLtvPercent() / 100L);
        }
        long rentCreditLimitRaw = grade.getRentLimitMonths() <= 0
                ? 0L
                : Math.multiplyExact(Math.max(0L, monthlyNetRentIncome), grade.getRentLimitMonths());
        long rentCreditCap = totalPropertyValue * 25L / 100L;
        long rentCreditLimit = Math.min(rentCreditLimitRaw, rentCreditCap);
        long totalLimit = Math.addExact(collateralLimit, rentCreditLimit);
        long availableTotalLimit = grade == PersonalCreditGrade.B ? 0L : Math.max(0L, totalLimit - totalDebt);

        int refinancableCount = 0;
        long refinancableSavings = 0L;
        for (Loan loan : loans) {
            if (loan.getAnnualInterestBps() > grade.getAnnualInterestBps()) {
                long nextPayment = Loan.monthlyInterestFor(loan.getPrincipal(), grade.getAnnualInterestBps());
                refinancableCount++;
                refinancableSavings = Math.addExact(refinancableSavings, Math.max(0L, loan.getMonthlyPayment() - nextPayment));
            }
        }

        return new CreditSnapshot(
                grade,
                ltvPercent,
                netWorthTotal,
                totalPropertyValue,
                totalDebt,
                collateralLimit,
                rentCreditLimit,
                totalLimit,
                availableTotalLimit,
                totalMonthlyInterest,
                refinancableCount,
                refinancableSavings,
                activeDelinquency,
                recentDelinquency,
                buildNextGradeHint(grade, activeDelinquency, recentDelinquency, ltvPercent)
        );
    }

    /** 배타적 우선순위 판정 (B -> BB -> AAA -> AA -> A -> BBB). */
    public static PersonalCreditGrade resolveGrade(
            boolean activeDelinquency,
            boolean recentDelinquency,
            long netWorthTotal,
            double ltvPercent,
            int reputation
    ) {
        if (activeDelinquency) {
            return PersonalCreditGrade.B;
        }
        if (recentDelinquency || ltvPercent > 60.0) {
            return PersonalCreditGrade.BB;
        }
        if (netWorthTotal >= 50_000_000_000L && ltvPercent <= 35.0 && reputation >= 1500) {
            return PersonalCreditGrade.AAA;
        }
        if (netWorthTotal >= 15_000_000_000L && ltvPercent <= 45.0 && reputation >= 700) {
            return PersonalCreditGrade.AA;
        }
        if (netWorthTotal >= 3_000_000_000L && ltvPercent <= 55.0 && reputation >= 200) {
            return PersonalCreditGrade.A;
        }
        return PersonalCreditGrade.BBB;
    }

    /**
     * 신용등급 상승 시 1회 스마트폰 알림을 기록한다.
     * highestNotifiedCreditGrade를 사용해 경계 등락으로 인한 알림 도배를 차단한다.
     */
    public boolean syncGradeUpgradeNotification(Player player, PersonalCreditGrade currentGrade, String leadSecretaryName) {
        return syncGradeUpgradeNotification(player, currentGrade, leadSecretaryName, true);
    }

    /**
     * @param clearIfUnchanged 월초 정산(true)에서는 이전 달 상승 알림을 정리하고,
     *                         즉시 감지(false)에서는 등급이 실제로 하락했을 때만 정리해 미열람 상승 알림을 보존한다.
     */
    public boolean syncGradeUpgradeNotification(
            Player player,
            PersonalCreditGrade currentGrade,
            String leadSecretaryName,
            boolean clearIfUnchanged
    ) {
        if (player == null || currentGrade == null) {
            return false;
        }
        PersonalCreditGrade prevHighest = PersonalCreditGrade.fromName(player.getHighestNotifiedCreditGrade());
        if (prevHighest == null) {
            if (currentGrade.getRank() <= PersonalCreditGrade.BBB.getRank()) {
                player.markCreditGradeNotified(currentGrade.name(), null);
                return false;
            }
        } else if (!currentGrade.isHigherThan(prevHighest)) {
            if (clearIfUnchanged || currentGrade.getRank() < prevHighest.getRank()) {
                player.clearPendingCreditGradeNotice();
            }
            return false;
        }
        String message = (leadSecretaryName != null && !leadSecretaryName.isBlank())
                ? leadSecretaryName + " 비서: 사장님! 개인 신용등급이 " + currentGrade.name() + "등급으로 올랐어요. 적용 금리 "
                  + currentGrade.rateText() + " · 담보 LTV " + currentGrade.getLtvPercent() + "%로 우대됩니다. 은행 탭에서 일괄 갈아타기도 확인해 보세요!"
                : "[은행 안내] 개인 신용등급이 " + currentGrade.name() + "등급으로 상승했습니다. 적용 금리 "
                  + currentGrade.rateText() + " · 담보 LTV " + currentGrade.getLtvPercent() + "%";
        player.markCreditGradeNotified(currentGrade.name(), message);
        return true;
    }

    private String buildNextGradeHint(
            PersonalCreditGrade grade,
            boolean activeDelinquency,
            boolean recentDelinquency,
            double ltvPercent
    ) {
        if (activeDelinquency) {
            return "연체 중인 대출 이자를 정상 납부하면 등급이 회복됩니다.";
        }
        if (recentDelinquency) {
            return "최근 연체 이력(180일) 경과 후 상위 등급으로 복귀합니다.";
        }
        if (ltvPercent > 60.0) {
            return "LTV를 60% 이하로 낮추면 BBB 이상으로 회복됩니다.";
        }
        return switch (grade) {
            case BBB -> "다음 A등급: 순자산 30억 · LTV 55% 이하 · 평판 200";
            case A -> "다음 AA등급: 순자산 150억 · LTV 45% 이하 · 평판 700";
            case AA -> "다음 AAA등급: 순자산 500억 · LTV 35% 이하 · 평판 1,500";
            case AAA -> "최고 개인 신용등급 달성 (연 3.2% · LTV 70%)";
            default -> "안정적인 상환과 자산 성장을 유지하세요.";
        };
    }
}
