package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

@Entity
public class Loan {
    /*
     * 건물 대출 한 건이다.
     *
     * principal은 남은 원금이고, monthlyPayment는 매월 내는 이자다.
     * 월초 정산에서 이자를 내고 24개월이 지나면 기간만 다시 24개월로 갱신한다.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @OneToOne(fetch = FetchType.LAZY)
    private OwnedBuilding building;

    public static final int DEFAULT_ANNUAL_INTEREST_BPS = 480;

    private long principal;
    private Long originalPrincipal;
    private long totalRepayment;
    private int remainingMonths;
    private long monthlyPayment;
    private Integer annualInterestBps;
    private Integer delinquentMonths = 0;
    private String soldBuildingName;

    protected Loan() {
    }

    public Loan(Player player, long principal) {
        this(player, null, principal, DEFAULT_ANNUAL_INTEREST_BPS);
    }

    public Loan(Player player, OwnedBuilding building, long principal) {
        this(player, building, principal, DEFAULT_ANNUAL_INTEREST_BPS);
    }

    public Loan(Player player, OwnedBuilding building, long principal, int annualInterestBps) {
        this.player = player;
        this.building = building;
        this.principal = principal;
        this.originalPrincipal = principal;
        this.totalRepayment = principal;
        this.remainingMonths = 24;
        this.annualInterestBps = annualInterestBps > 0 ? annualInterestBps : DEFAULT_ANNUAL_INTEREST_BPS;
        this.monthlyPayment = monthlyInterestFor(principal, this.annualInterestBps);
    }

    public long getPrincipal() {
        return principal;
    }

    public Player getPlayer() {
        return player;
    }

    public OwnedBuilding getBuilding() {
        return building;
    }

    public long getOriginalPrincipal() {
        return originalPrincipal == null ? principal : originalPrincipal;
    }

    public Long getId() {
        return id;
    }

    public long getTotalRepayment() {
        return totalRepayment;
    }

    public int getRemainingMonths() {
        return remainingMonths;
    }

    public long getMonthlyPayment() {
        return monthlyPayment;
    }

    public long remainingRepayment() {
        return principal;
    }

    public String getSoldBuildingName() {
        return soldBuildingName;
    }

    public int getAnnualInterestBps() {
        return annualInterestBps == null || annualInterestBps <= 0
                ? DEFAULT_ANNUAL_INTEREST_BPS
                : annualInterestBps;
    }

    public String rateText() {
        int bps = getAnnualInterestBps();
        return (bps % 10 == 0)
                ? String.format("연 %.1f%%", bps / 100.0)
                : String.format("연 %.2f%%", bps / 100.0);
    }

    public boolean isMortgage() {
        return building != null;
    }

    public void retainAfterSale(long remainingPrincipal) {
        if (building == null || remainingPrincipal <= 0 || remainingPrincipal > principal) {
            throw new IllegalArgumentException("매각 후 남은 담보대출 원금이 올바르지 않습니다.");
        }
        soldBuildingName = building.getName();
        originalPrincipal = getOriginalPrincipal();
        building = null;
        principal = remainingPrincipal;
        totalRepayment = remainingPrincipal;
        monthlyPayment = monthlyInterestFor(remainingPrincipal, getAnnualInterestBps());
    }

    public void repayPartial(long amount) {
        if (amount <= 0L || amount > principal) {
            throw new IllegalArgumentException("부분 상환 금액이 올바르지 않습니다.");
        }
        principal -= amount;
        totalRepayment = principal;
        monthlyPayment = principal == 0L ? 0L : monthlyInterestFor(principal, getAnnualInterestBps());
    }

    public void increasePrincipal(long addedAmount, int newAnnualInterestBps) {
        if (addedAmount <= 0L) {
            throw new IllegalArgumentException("추가 대출 금액은 0보다 커야 합니다.");
        }
        long existingPrincipal = principal;
        int existingBps = getAnnualInterestBps();
        int addedBps = newAnnualInterestBps > 0 ? newAnnualInterestBps : existingBps;
        long total = Math.addExact(existingPrincipal, addedAmount);
        java.math.BigInteger weightedSum = java.math.BigInteger.valueOf(existingPrincipal)
                .multiply(java.math.BigInteger.valueOf(existingBps))
                .add(java.math.BigInteger.valueOf(addedAmount).multiply(java.math.BigInteger.valueOf(addedBps)));
        java.math.BigInteger totalBi = java.math.BigInteger.valueOf(total);
        int blendedBps = weightedSum.add(totalBi.divide(java.math.BigInteger.TWO)).divide(totalBi).intValueExact();
        principal = total;
        originalPrincipal = Math.addExact(getOriginalPrincipal(), addedAmount);
        totalRepayment = principal;
        annualInterestBps = blendedBps;
        monthlyPayment = monthlyInterestFor(principal, annualInterestBps);
    }

    public boolean applyLowerInterestRate(int newAnnualInterestBps) {
        if (newAnnualInterestBps <= 0 || newAnnualInterestBps >= getAnnualInterestBps()) {
            return false;
        }
        annualInterestBps = newAnnualInterestBps;
        monthlyPayment = monthlyInterestFor(principal, annualInterestBps);
        return true;
    }

    public static Loan forUncoveredSaleCosts(Player player, String buildingName, long principal) {
        Loan loan = new Loan(player, principal);
        loan.soldBuildingName = buildingName;
        return loan;
    }

    public void advanceMonth() {
        if (remainingMonths > 0) {
            remainingMonths--;
        }
    }

    public boolean isMatured() {
        return remainingMonths <= 0;
    }

    public void refinance() {
        this.remainingMonths = 24;
    }

    public int getDelinquentMonths() {
        return delinquentMonths == null ? 0 : delinquentMonths;
    }

    public void recordPayment() {
        delinquentMonths = 0;
    }

    public void recordDelinquency() {
        delinquentMonths = getDelinquentMonths() + 1;
    }

    public static long monthlyInterestFor(long amount) {
        return monthlyInterestFor(amount, DEFAULT_ANNUAL_INTEREST_BPS);
    }

    /** 연이율(bps, 예: 320=3.2%, 480=4.8%) 기준 월 이자를 원 단위 올림으로 계산한다. */
    public static long monthlyInterestFor(long amount, int annualInterestBps) {
        if (amount <= 0L) {
            return 0L;
        }
        int bps = annualInterestBps > 0 ? annualInterestBps : DEFAULT_ANNUAL_INTEREST_BPS;
        return java.math.BigInteger.valueOf(amount)
                .multiply(java.math.BigInteger.valueOf(bps))
                .add(java.math.BigInteger.valueOf(119_999L))
                .divide(java.math.BigInteger.valueOf(120_000L))
                .longValueExact();
    }
}
