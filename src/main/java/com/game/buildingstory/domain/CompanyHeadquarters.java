package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** 기업 본사 사옥(HQ) 상태 및 증축 공정·누적 절감 기록. */
@Entity
@Table(name = "company_headquarters")
public class CompanyHeadquarters {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", unique = true)
    private PlayerCompany company;

    @Enumerated(EnumType.STRING)
    private CompanyHeadquartersTier tier;

    @Enumerated(EnumType.STRING)
    private CompanyHeadquartersTier pendingTier;

    private Integer constructionTotalMonths;
    private Integer constructionMonthsRemaining;
    private Long constructionRemainingCost;
    private Long monthlyInstallment;
    private Long completedConstructionCost;
    private Long totalInvestedCost;
    private Long cumulativeDirectSavings;
    private Long lastMonthDirectSavings;
    private String activeEventCode;
    private String activeEventTarget;
    private Integer activeEventMonthsRemaining;
    private Integer activeEventSeq;
    private Integer monthsSinceLastEvent;
    private String lastEventCode;
    private String lastRivalAlertText;
    private Integer lastRivalAlertMonth;

    protected CompanyHeadquarters() {
    }

    public CompanyHeadquarters(PlayerCompany company) {
        this.company = company;
        this.tier = CompanyHeadquartersTier.LV1;
        this.constructionTotalMonths = 0;
        this.constructionMonthsRemaining = 0;
        this.constructionRemainingCost = 0L;
        this.monthlyInstallment = 0L;
        this.completedConstructionCost = 0L;
        this.totalInvestedCost = 0L;
        this.cumulativeDirectSavings = 0L;
        this.lastMonthDirectSavings = 0L;
    }

    public Long getId() { return id; }
    public PlayerCompany getCompany() { return company; }
    public CompanyHeadquartersTier getTier() { return tier == null ? CompanyHeadquartersTier.LV1 : tier; }
    public CompanyHeadquartersTier getPendingTier() { return pendingTier; }
    public int getConstructionTotalMonths() { return constructionTotalMonths == null ? 0 : constructionTotalMonths; }
    public int getConstructionMonthsRemaining() { return constructionMonthsRemaining == null ? 0 : constructionMonthsRemaining; }
    public long getConstructionRemainingCost() { return constructionRemainingCost == null ? 0L : constructionRemainingCost; }
    public long getMonthlyInstallment() { return monthlyInstallment == null ? 0L : monthlyInstallment; }
    public long getCompletedConstructionCost() { return completedConstructionCost == null ? 0L : completedConstructionCost; }
    public long getTotalInvestedCost() { return totalInvestedCost == null ? 0L : totalInvestedCost; }
    public long getCumulativeDirectSavings() { return cumulativeDirectSavings == null ? 0L : cumulativeDirectSavings; }
    public long getLastMonthDirectSavings() { return lastMonthDirectSavings == null ? 0L : lastMonthDirectSavings; }
    public String getActiveEventCode() { return activeEventCode; }
    public String getActiveEventTarget() { return activeEventTarget; }
    public int getActiveEventMonthsRemaining() { return activeEventMonthsRemaining == null ? 0 : activeEventMonthsRemaining; }
    public int getActiveEventSeq() { return activeEventSeq == null ? 0 : activeEventSeq; }
    public int getMonthsSinceLastEvent() { return monthsSinceLastEvent == null ? 0 : monthsSinceLastEvent; }
    public String getLastEventCode() { return lastEventCode; }
    public String getLastRivalAlertText() { return lastRivalAlertText; }
    public int getLastRivalAlertMonth() { return lastRivalAlertMonth == null ? 0 : lastRivalAlertMonth; }

    public void recordRivalAlert(String text, int marketMonth) {
        this.lastRivalAlertText = text;
        this.lastRivalAlertMonth = marketMonth;
    }

    public boolean hasActiveEvent() {
        return activeEventCode != null && !activeEventCode.isBlank() && getActiveEventMonthsRemaining() > 0;
    }

    public void activateEvent(String code, String targetCode, int expiryMonths) {
        this.activeEventCode = code;
        this.activeEventTarget = targetCode;
        this.activeEventMonthsRemaining = Math.max(1, expiryMonths);
        this.activeEventSeq = getActiveEventSeq() + 1;
        this.monthsSinceLastEvent = 0;
        this.lastEventCode = code;
    }

    public void clearActiveEvent() {
        this.activeEventCode = null;
        this.activeEventTarget = null;
        this.activeEventMonthsRemaining = 0;
        this.monthsSinceLastEvent = 0;
    }

    /** 매월 호출: 활성 이벤트 남은 기간 차감(0 도달 시 무페널티 자동 만료), 비활성 시 경과월 누적. */
    public void tickEventMonth() {
        if (hasActiveEvent()) {
            this.activeEventMonthsRemaining = Math.max(0, getActiveEventMonthsRemaining() - 1);
            if (this.activeEventMonthsRemaining == 0) {
                clearActiveEvent();
            }
        } else {
            this.monthsSinceLastEvent = getMonthsSinceLastEvent() + 1;
        }
    }

    public boolean isUnderConstruction() {
        return pendingTier != null && getConstructionMonthsRemaining() > 0;
    }

    public int constructionProgressPercent() {
        int total = getConstructionTotalMonths();
        if (!isUnderConstruction() || total <= 0) {
            return 0;
        }
        int done = Math.max(0, total - getConstructionMonthsRemaining());
        return Math.min(99, (int) Math.round(done * 100.0 / total));
    }

    public void startUpgrade(CompanyHeadquartersTier target, long upfrontPaid) {
        if (target == null || target != getTier().next() || isUnderConstruction()) {
            throw new IllegalStateException("본사 사옥 증축을 시작할 수 없습니다.");
        }
        this.pendingTier = target;
        this.constructionTotalMonths = target.getConstructionMonths();
        this.constructionMonthsRemaining = target.getConstructionMonths();
        this.constructionRemainingCost = Math.max(0L, target.getUpgradeCost() - upfrontPaid);
        this.monthlyInstallment = target.monthlyInstallment();
        this.totalInvestedCost = getTotalInvestedCost() + Math.max(0L, upfrontPaid);
    }

    public long nextMonthInstallmentDue() {
        if (!isUnderConstruction()) {
            return 0L;
        }
        if (getConstructionMonthsRemaining() <= 1) {
            return getConstructionRemainingCost();
        }
        return Math.min(getConstructionRemainingCost(), getMonthlyInstallment());
    }

    /** 월 분납금 지불 후 1개월 공정 전진. 완공 시 true 반환. */
    public boolean advanceConstructionMonth(long paidAmount) {
        if (!isUnderConstruction()) {
            return false;
        }
        long paid = Math.max(0L, paidAmount);
        this.constructionRemainingCost = Math.max(0L, getConstructionRemainingCost() - paid);
        this.totalInvestedCost = getTotalInvestedCost() + paid;
        this.constructionMonthsRemaining = Math.max(0, getConstructionMonthsRemaining() - 1);
        if (this.constructionMonthsRemaining == 0 && this.constructionRemainingCost == 0L) {
            CompanyHeadquartersTier finished = this.pendingTier;
            this.tier = finished;
            this.completedConstructionCost = getCompletedConstructionCost() + finished.getUpgradeCost();
            this.pendingTier = null;
            this.constructionTotalMonths = 0;
            this.monthlyInstallment = 0L;
            return true;
        }
        return false;
    }

    public void recordMonthlyDirectSavings(long netSavings) {
        this.lastMonthDirectSavings = netSavings;
        if (netSavings > 0L) {
            this.cumulativeDirectSavings = getCumulativeDirectSavings() + netSavings;
        }
    }
}
