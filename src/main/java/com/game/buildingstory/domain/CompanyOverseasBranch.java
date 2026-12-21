package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 해외지사 사옥 엔티티 (SSOT).
 * 1단계 정부 협상 -> 2단계 우대 토지 매입 -> 3단계 분할 사옥 건설 -> 운영 중 상태를 관리한다.
 */
@Entity
@Table(name = "company_overseas_branch", uniqueConstraints =
        @UniqueConstraint(name = "uk_company_overseas_branch_region", columnNames = {"company_id", "region"}))
public class CompanyOverseasBranch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private PlayerCompany company;

    @Enumerated(EnumType.STRING)
    private CompanyOverseasRegion region;

    @Enumerated(EnumType.STRING)
    private CompanyBranchStatus status;

    private Integer branchLevel;

    @Enumerated(EnumType.STRING)
    private CompanyBranchNegotiationType negotiationType;

    private Integer negotiationTotalMonths;
    private Integer negotiationMonthsRemaining;
    private Boolean largePlot;
    private Long landPaidCost;
    private Integer constructionTotalMonths;
    private Integer constructionMonthsRemaining;
    private Long constructionRemainingCost;
    private Long monthlyInstallment;
    private Long completedConstructionCost;
    private Integer employmentPactMonthsRemaining;
    private Long monthlyEmploymentPactFee;
    private Boolean openingBonusApplied;
    private Boolean migratedLegacy;

    protected CompanyOverseasBranch() {
    }

    /** 신규 1단계 현지 정부 협상 시작용 생성자. */
    public static CompanyOverseasBranch startNegotiation(
            PlayerCompany company,
            CompanyOverseasRegion region,
            CompanyBranchNegotiationType pact
    ) {
        CompanyOverseasBranch b = new CompanyOverseasBranch();
        b.company = company;
        b.region = region;
        b.status = CompanyBranchStatus.NEGOTIATING;
        b.branchLevel = 0;
        b.negotiationType = pact;
        b.negotiationTotalMonths = pact.getNegotiationMonths();
        b.negotiationMonthsRemaining = pact.getNegotiationMonths();
        b.largePlot = false;
        b.landPaidCost = 0L;
        b.constructionTotalMonths = 0;
        b.constructionMonthsRemaining = 0;
        b.constructionRemainingCost = 0L;
        b.monthlyInstallment = 0L;
        b.completedConstructionCost = 0L;
        b.employmentPactMonthsRemaining = 0;
        b.monthlyEmploymentPactFee = 0L;
        b.openingBonusApplied = false;
        b.migratedLegacy = false;
        return b;
    }

    /** 기존 세이브 globalBranchCount=1~4 무손실 이관용 (대형 부지 Lv.1, 보너스 중복 방지, EV 소급 미가산). */
    public static CompanyOverseasBranch migratedOperating(PlayerCompany company, CompanyOverseasRegion region) {
        CompanyOverseasBranch b = new CompanyOverseasBranch();
        b.company = company;
        b.region = region;
        b.status = CompanyBranchStatus.OPERATING;
        b.branchLevel = 1;
        b.negotiationType = CompanyBranchNegotiationType.INDEPENDENT;
        b.negotiationTotalMonths = 0;
        b.negotiationMonthsRemaining = 0;
        b.largePlot = true;
        b.landPaidCost = 0L;
        b.constructionTotalMonths = 0;
        b.constructionMonthsRemaining = 0;
        b.constructionRemainingCost = 0L;
        b.monthlyInstallment = 0L;
        b.completedConstructionCost = 0L;
        b.employmentPactMonthsRemaining = 0;
        b.monthlyEmploymentPactFee = 0L;
        b.openingBonusApplied = true;
        b.migratedLegacy = true;
        return b;
    }

    public Long getId() { return id; }
    public PlayerCompany getCompany() { return company; }
    public CompanyOverseasRegion getRegion() { return region; }
    public CompanyBranchStatus getStatus() { return status; }
    public int getBranchLevel() { return branchLevel == null ? 0 : branchLevel; }
    public CompanyBranchNegotiationType getNegotiationType() { return negotiationType; }
    public int getNegotiationTotalMonths() { return negotiationTotalMonths == null ? 0 : negotiationTotalMonths; }
    public int getNegotiationMonthsRemaining() { return negotiationMonthsRemaining == null ? 0 : negotiationMonthsRemaining; }
    public boolean isLargePlot() { return Boolean.TRUE.equals(largePlot); }
    public long getLandPaidCost() { return landPaidCost == null ? 0L : landPaidCost; }
    public int getConstructionTotalMonths() { return constructionTotalMonths == null ? 0 : constructionTotalMonths; }
    public int getConstructionMonthsRemaining() { return constructionMonthsRemaining == null ? 0 : constructionMonthsRemaining; }
    public long getConstructionRemainingCost() { return constructionRemainingCost == null ? 0L : constructionRemainingCost; }
    public long getMonthlyInstallment() { return monthlyInstallment == null ? 0L : monthlyInstallment; }
    public long getCompletedConstructionCost() { return completedConstructionCost == null ? 0L : completedConstructionCost; }
    public int getEmploymentPactMonthsRemaining() { return employmentPactMonthsRemaining == null ? 0 : employmentPactMonthsRemaining; }
    public long getMonthlyEmploymentPactFee() { return monthlyEmploymentPactFee == null ? 0L : monthlyEmploymentPactFee; }
    public boolean isOpeningBonusApplied() { return Boolean.TRUE.equals(openingBonusApplied); }
    public boolean isMigratedLegacy() { return Boolean.TRUE.equals(migratedLegacy); }

    public boolean isOperating() {
        return status == CompanyBranchStatus.OPERATING && getBranchLevel() >= 1;
    }

    public boolean isInProgress() {
        return status == CompanyBranchStatus.NEGOTIATING || status == CompanyBranchStatus.CONSTRUCTING;
    }

    /** 1단계 협상 1개월 진행. 완료 시 LAND_READY 전환 후 true 반환. */
    public boolean advanceNegotiationMonth() {
        if (status != CompanyBranchStatus.NEGOTIATING) {
            return false;
        }
        this.negotiationMonthsRemaining = Math.max(0, getNegotiationMonthsRemaining() - 1);
        if (this.negotiationMonthsRemaining == 0) {
            this.status = CompanyBranchStatus.LAND_READY;
            return true;
        }
        return false;
    }

    /** 2단계 토지 매입 + 3단계 사옥 착공(착공금 40%, 잔금 월분할 60%). */
    public void purchaseLandAndStartConstruction(boolean largePlot, long landPaid, long upfrontConstructionPaid) {
        if (status != CompanyBranchStatus.LAND_READY) {
            throw new IllegalStateException("토지 매입 가능 상태가 아닙니다.");
        }
        long totalConstruction = region.constructionCost();
        int months = region.getConstructionMonths();
        long remaining = Math.max(0L, totalConstruction - upfrontConstructionPaid);
        this.largePlot = largePlot;
        this.landPaidCost = Math.max(0L, landPaid);
        this.status = CompanyBranchStatus.CONSTRUCTING;
        this.constructionTotalMonths = months;
        this.constructionMonthsRemaining = months;
        this.constructionRemainingCost = remaining;
        this.monthlyInstallment = months <= 0 ? 0L : (remaining + months - 1) / months;
    }

    public long nextMonthInstallmentDue() {
        if (status != CompanyBranchStatus.CONSTRUCTING || getConstructionMonthsRemaining() <= 0) {
            return 0L;
        }
        if (getConstructionMonthsRemaining() <= 1) {
            return getConstructionRemainingCost();
        }
        return Math.min(getConstructionRemainingCost(), getMonthlyInstallment());
    }

    /** 3단계 사옥 건설 1개월 진행. 완공 시 OPERATING 전환 후 true 반환. */
    public boolean advanceConstructionMonth(long paidAmount) {
        if (status != CompanyBranchStatus.CONSTRUCTING) {
            return false;
        }
        long paid = Math.max(0L, paidAmount);
        this.constructionRemainingCost = Math.max(0L, getConstructionRemainingCost() - paid);
        this.constructionMonthsRemaining = Math.max(0, getConstructionMonthsRemaining() - 1);
        if (this.constructionMonthsRemaining == 0 && this.constructionRemainingCost == 0L) {
            this.status = CompanyBranchStatus.OPERATING;
            this.branchLevel = Math.max(1, getBranchLevel());
            this.completedConstructionCost = getCompletedConstructionCost() + region.constructionCost();
            this.constructionTotalMonths = 0;
            this.monthlyInstallment = 0L;
            if (this.negotiationType == CompanyBranchNegotiationType.EMPLOYMENT_PACT) {
                this.employmentPactMonthsRemaining = this.negotiationType.getEmploymentPactMonths();
                this.monthlyEmploymentPactFee = region.employmentPactMonthlyFee(this.negotiationType, isLargePlot());
            }
            return true;
        }
        return false;
    }

    public void markOpeningBonusApplied() {
        this.openingBonusApplied = true;
    }

    /** 운영 중 고용공약 1개월 차감. */
    public long consumeMonthlyEmploymentPactFee() {
        if (!isOperating() || getEmploymentPactMonthsRemaining() <= 0) {
            return 0L;
        }
        long fee = getMonthlyEmploymentPactFee();
        this.employmentPactMonthsRemaining = Math.max(0, getEmploymentPactMonthsRemaining() - 1);
        if (this.employmentPactMonthsRemaining == 0) {
            this.monthlyEmploymentPactFee = 0L;
        }
        return fee;
    }

    public long currentMonthlyEmploymentPactFee() {
        return isOperating() && getEmploymentPactMonthsRemaining() > 0 ? getMonthlyEmploymentPactFee() : 0L;
    }

    public long currentMonthlyOperatingCost() {
        return isOperating() ? region.getBaseMonthlyOperatingCost() : 0L;
    }

    /** EV 반영용 자산가치 (기존 세이브 마이그레이션분은 소급 미가산; 신규 매입 토지 70% + 완공 건설 60%). */
    public long valuationAssetContribution() {
        if (isMigratedLegacy()) {
            return 0L;
        }
        long landVal = getLandPaidCost() * 70L / 100L;
        long buildingVal = isOperating() ? (getCompletedConstructionCost() * 60L / 100L) : 0L;
        return landVal + buildingVal;
    }

    public int progressPercent() {
        if (status == CompanyBranchStatus.NEGOTIATING && getNegotiationTotalMonths() > 0) {
            int done = Math.max(0, getNegotiationTotalMonths() - getNegotiationMonthsRemaining());
            return Math.min(99, (int) Math.round(done * 100.0 / getNegotiationTotalMonths()));
        }
        if (status == CompanyBranchStatus.CONSTRUCTING && getConstructionTotalMonths() > 0) {
            int done = Math.max(0, getConstructionTotalMonths() - getConstructionMonthsRemaining());
            return Math.min(99, (int) Math.round(done * 100.0 / getConstructionTotalMonths()));
        }
        return status == CompanyBranchStatus.OPERATING ? 100 : 0;
    }
}
