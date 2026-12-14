package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "company_bond")
public class CompanyBond {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PlayerCompany company;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private CompanyBondStatus status;

    private long principal;
    private long monthlyInterest;
    private int issuedPeriodIndex;
    private int maturityPeriodIndex;
    @jakarta.persistence.Column(length = 10)
    private String creditRating;
    private Integer annualRateBps;

    protected CompanyBond() {
    }

    public CompanyBond(
            PlayerCompany company,
            long principal,
            long monthlyInterest,
            int issuedPeriodIndex,
            int maturityPeriodIndex
    ) {
        this(company, principal, monthlyInterest, issuedPeriodIndex, maturityPeriodIndex, null, null);
    }

    public CompanyBond(
            PlayerCompany company,
            long principal,
            long monthlyInterest,
            int issuedPeriodIndex,
            int maturityPeriodIndex,
            String creditRating,
            Integer annualRateBps
    ) {
        this.company = company;
        this.status = CompanyBondStatus.ACTIVE;
        this.principal = principal;
        this.monthlyInterest = monthlyInterest;
        this.issuedPeriodIndex = issuedPeriodIndex;
        this.maturityPeriodIndex = maturityPeriodIndex;
        this.creditRating = creditRating;
        this.annualRateBps = annualRateBps;
    }

    public Long getId() { return id; }
    public PlayerCompany getCompany() { return company; }
    public CompanyBondStatus getStatus() { return status; }
    public long getPrincipal() { return principal; }
    public long getMonthlyInterest() { return monthlyInterest; }
    public int getIssuedPeriodIndex() { return issuedPeriodIndex; }
    public int getMaturityPeriodIndex() { return maturityPeriodIndex; }
    public String getCreditRating() { return creditRating == null || creditRating.isBlank() ? "A" : creditRating; }
    public int getAnnualRateBps() {
        if (annualRateBps != null && annualRateBps > 0) return annualRateBps;
        if (principal <= 0) return 600;
        return (int) Math.round(monthlyInterest * 12.0 * 10_000.0 / principal);
    }

    public boolean isOutstanding() {
        return status == CompanyBondStatus.ACTIVE || status == CompanyBondStatus.DEFAULTED;
    }

    public void repay() {
        status = CompanyBondStatus.REPAID;
    }

    /** 부분 조기상환: 원금을 감축하고 월 이자도 동일 비율로 절감한다. */
    public void partialRepay(long repayAmount) {
        if (status != CompanyBondStatus.ACTIVE || repayAmount <= 0 || repayAmount >= principal) {
            throw new IllegalArgumentException("부분 상환 금액이 올바르지 않습니다.");
        }
        long remaining = principal - repayAmount;
        this.monthlyInterest = Math.max(1L, Math.round(monthlyInterest * (remaining / (double) principal)));
        this.principal = remaining;
    }

    /** 회사채 차환(리파이낸싱): 현재 신용등급 금리로 이자를 낮추고 만기를 연장한다. */
    public void refinance(long newMonthlyInterest, int newMaturityPeriodIndex, String newRating, int newAnnualRateBps) {
        if (status != CompanyBondStatus.ACTIVE) {
            throw new IllegalStateException("활성 회사채만 차환할 수 있습니다.");
        }
        this.monthlyInterest = Math.max(1L, newMonthlyInterest);
        this.maturityPeriodIndex = newMaturityPeriodIndex;
        this.creditRating = newRating;
        this.annualRateBps = newAnnualRateBps;
    }

    public void markDefaulted() {
        status = CompanyBondStatus.DEFAULTED;
    }
}
