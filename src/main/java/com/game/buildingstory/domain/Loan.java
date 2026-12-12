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

    private long principal;
    private Long originalPrincipal;
    private long totalRepayment;
    private int remainingMonths;
    private long monthlyPayment;
    private Integer delinquentMonths = 0;
    private String soldBuildingName;

    protected Loan() {
    }

    public Loan(Player player, long principal) {
        this(player, null, principal);
    }

    public Loan(Player player, OwnedBuilding building, long principal) {
        this.player = player;
        this.building = building;
        this.principal = principal;
        this.originalPrincipal = principal;
        this.totalRepayment = principal;
        this.remainingMonths = 24;
        this.monthlyPayment = monthlyInterestFor(principal);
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

    public void retainAfterSale(long remainingPrincipal) {
        if (building == null || remainingPrincipal <= 0 || remainingPrincipal > principal) {
            throw new IllegalArgumentException("매각 후 남은 담보대출 원금이 올바르지 않습니다.");
        }
        soldBuildingName = building.getName();
        originalPrincipal = getOriginalPrincipal();
        building = null;
        principal = remainingPrincipal;
        totalRepayment = remainingPrincipal;
        monthlyPayment = monthlyInterestFor(remainingPrincipal);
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

    static long monthlyInterestFor(long amount) {
        long quotient = amount / 250;
        return amount % 250 == 0 ? quotient : quotient + 1;
    }
}
