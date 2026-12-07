package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class SpecialLease {
    public static final String TENANT_NAME = "한빛 업무지원";
    public static final String TYPE_ENTERPRISE = "ENTERPRISE";
    public static final String TYPE_CONSULTING = "CONSULTING";
    public static final String TYPE_STARTUP = "STARTUP";
    public static final int MAX_NEGOTIATION_ROUNDS = 3;

    @Column(name = "special_lease_expires_day")
    private Integer expiresDay;
    @Column(name = "special_lease_normal_rent")
    private Long normalRent;
    @Column(name = "special_lease_term_months")
    private Integer termMonths;
    @Column(name = "special_lease_remaining_payments")
    private Integer remainingPayments;
    @Column(name = "special_lease_tenant_type")
    private String tenantType;
    @Column(name = "special_lease_rent_rate_percent")
    private Integer rentRatePercent;
    @Column(name = "special_lease_initial_rent_rate")
    private Integer initialRentRatePercent;
    @Column(name = "special_lease_initial_term_months")
    private Integer initialTermMonths;
    @Column(name = "special_lease_upfront_months")
    private Integer upfrontMonths;
    @Column(name = "special_lease_prepaid_remaining")
    private Integer prepaidMonthsRemaining;
    @Column(name = "special_lease_negotiation_rounds")
    private Integer negotiationRounds;
    @Column(name = "special_lease_mood_level")
    private Integer moodLevel;
    @Column(name = "special_lease_renewal_offer")
    private Boolean renewalOffer;
    @Column(name = "special_lease_negotiation_agreed")
    private Boolean negotiationAgreed;
    @Column(name = "special_lease_last_proposed_rate")
    private Integer lastProposedRentRate;
    @Column(name = "special_lease_max_acceptable_rate")
    private Integer maxAcceptableRate;
    @Column(name = "special_lease_red_line_declared")
    private Boolean redLineDeclared;
    @Column(name = "special_lease_countered_by_tenant")
    private Boolean counteredByTenant;

    protected SpecialLease() {}

    public SpecialLease(int expiresDay, long normalRent, int termMonths) {
        this(expiresDay, normalRent, termMonths, TYPE_ENTERPRISE, 80, 0, false);
    }

    public SpecialLease(int expiresDay, long normalRent, int termMonths, String tenantType,
                        int rentRatePercent, int upfrontMonths, boolean renewalOffer) {
        this.expiresDay = expiresDay;
        this.normalRent = normalRent;
        this.termMonths = Math.max(3, Math.min(24, termMonths));
        this.tenantType = tenantType == null ? TYPE_ENTERPRISE : tenantType;
        this.rentRatePercent = Math.max(60, Math.min(130, rentRatePercent));
        this.initialRentRatePercent = this.rentRatePercent;
        this.initialTermMonths = this.termMonths;
        this.upfrontMonths = Math.max(0, Math.min(2, upfrontMonths));
        this.prepaidMonthsRemaining = 0;
        this.negotiationRounds = 0;
        this.moodLevel = 0;
        this.renewalOffer = renewalOffer;
        this.negotiationAgreed = false;
        this.lastProposedRentRate = this.rentRatePercent;
        this.maxAcceptableRate = computeInitialMaxRate(this.tenantType, this.rentRatePercent);
        this.redLineDeclared = false;
        this.counteredByTenant = false;
    }

    private static int computeInitialMaxRate(String type, int initialRate) {
        int headroom = switch (type == null ? TYPE_ENTERPRISE : type) {
            case TYPE_ENTERPRISE -> 5 + Math.abs(initialRate * 7) % 4;   // +5 ~ +8%
            case TYPE_CONSULTING -> 4 + Math.abs(initialRate * 5) % 4;   // +4 ~ +7%
            default -> 3 + Math.abs(initialRate * 3) % 4;                // +3 ~ +6%
        };
        return Math.min(130, initialRate + headroom);
    }

    public boolean offeredOn(int day) {
        return !active() && expiresDay != null && day < expiresDay;
    }

    public boolean active() { return remainingPayments != null; }
    public int getExpiresDay() { return expiresDay; }
    public int getTermMonths() { return termMonths == null ? 6 : termMonths; }
    public long getNormalRent() { return normalRent == null ? 0L : normalRent; }
    public int getRemainingPayments() { return remainingPayments == null ? 0 : remainingPayments; }
    public String getTenantType() { return tenantType == null ? TYPE_ENTERPRISE : tenantType; }
    public int getRentRatePercent() { return rentRatePercent == null ? 80 : rentRatePercent; }
    public int getInitialRentRatePercent() { return initialRentRatePercent == null ? getRentRatePercent() : initialRentRatePercent; }
    public int getInitialTermMonths() { return initialTermMonths == null ? getTermMonths() : initialTermMonths; }
    public int getUpfrontMonths() { return upfrontMonths == null ? 0 : upfrontMonths; }
    public int getPrepaidMonthsRemaining() { return prepaidMonthsRemaining == null ? 0 : prepaidMonthsRemaining; }
    public int getNegotiationRounds() { return negotiationRounds == null ? 0 : negotiationRounds; }
    public int getRemainingNegotiationRounds() { return Math.max(0, MAX_NEGOTIATION_ROUNDS - getNegotiationRounds()); }
    public int getMoodLevel() { return moodLevel == null ? 0 : moodLevel; }
    public boolean isRenewalOffer() { return Boolean.TRUE.equals(renewalOffer); }
    public boolean isNegotiationAgreed() { return Boolean.TRUE.equals(negotiationAgreed); }
    public int getLastProposedRentRate() { return lastProposedRentRate == null ? getRentRatePercent() : lastProposedRentRate; }
    public int getMaxAcceptableRate() {
        return maxAcceptableRate == null ? computeInitialMaxRate(getTenantType(), getInitialRentRatePercent()) : maxAcceptableRate;
    }
    public boolean isRedLineDeclared() { return Boolean.TRUE.equals(redLineDeclared); }
    public boolean isCounteredByTenant() { return Boolean.TRUE.equals(counteredByTenant); }

    public long getMonthlyRent() {
        return Math.round(getNormalRent() * getRentRatePercent() / 100.0);
    }

    public long getUpfrontGrossAmount() {
        return Math.multiplyExact(getMonthlyRent(), getUpfrontMonths());
    }

    public String getTenantName() {
        return switch (getTenantType()) {
            case TYPE_CONSULTING -> "에이펙스 파트너스";
            case TYPE_STARTUP -> "넥스트웨이브 랩스";
            default -> "태성그룹 임원지원팀";
        };
    }

    public String getTenantCategoryLabel() {
        return switch (getTenantType()) {
            case TYPE_CONSULTING -> "글로벌 컨설팅 파견";
            case TYPE_STARTUP -> "성장 스타트업 합숙";
            default -> "대기업 임원 숙소";
        };
    }

    public String getRepresentativeLabel() {
        return switch (getTenantType()) {
            case TYPE_CONSULTING -> "제시카 한 이사";
            case TYPE_STARTUP -> "강도현 대표";
            default -> "박성훈 부장";
        };
    }

    public String getSealText() {
        return switch (getTenantType()) {
            case TYPE_CONSULTING -> "에이펙스";
            case TYPE_STARTUP -> "넥스트웨이브";
            default -> "태성그룹";
        };
    }

    public boolean isRepairExempt() { return TYPE_ENTERPRISE.equals(getTenantType()); }
    public boolean isDoubleRepairRisk() { return TYPE_STARTUP.equals(getTenantType()); }
    public int getAcceleratedAgingDays() {
        return switch (getTenantType()) {
            case TYPE_STARTUP -> 180;
            case TYPE_CONSULTING -> 90;
            default -> 0;
        };
    }
    public boolean isAcceleratedAging() { return getAcceleratedAgingDays() > 0; }

    public int getSigningReputationBonus() {
        return switch (getTenantType()) {
            case TYPE_ENTERPRISE -> 20 + Math.min(15, getTermMonths());
            case TYPE_CONSULTING -> 12 + Math.min(10, getTermMonths());
            case TYPE_STARTUP -> 8;
            default -> 12;
        };
    }

    public String getMoodLabel() {
        return switch (getMoodLevel()) {
            case 0 -> "우호적";
            case 1 -> "고민 중";
            default -> "불쾌";
        };
    }

    public void applyNegotiatedTerms(int nextRentRatePercent, int nextTermMonths, int moodDelta,
                                     int proposedRate, boolean declareRedLine) {
        this.rentRatePercent = Math.max(60, Math.min(130, nextRentRatePercent));
        this.termMonths = Math.max(3, Math.min(24, nextTermMonths));
        this.negotiationRounds = getNegotiationRounds() + 1;
        this.moodLevel = Math.max(0, Math.min(2, getMoodLevel() + moodDelta));
        this.lastProposedRentRate = Math.max(60, Math.min(130, proposedRate));
        this.counteredByTenant = true;
        if (declareRedLine) {
            this.redLineDeclared = true;
        }
    }

    public void applyAcceptedTerms(int nextRentRatePercent, int nextTermMonths, int moodDelta) {
        this.rentRatePercent = Math.max(60, Math.min(130, nextRentRatePercent));
        this.termMonths = Math.max(3, Math.min(24, nextTermMonths));
        this.negotiationRounds = MAX_NEGOTIATION_ROUNDS;
        this.moodLevel = Math.max(0, Math.min(2, getMoodLevel() + moodDelta));
        this.negotiationAgreed = true;
        this.lastProposedRentRate = this.rentRatePercent;
    }

    public void recordWarningRound(int proposedRate, boolean declareRedLine) {
        this.negotiationRounds = getNegotiationRounds() + 1;
        this.moodLevel = 2;
        this.lastProposedRentRate = Math.max(60, Math.min(130, proposedRate));
        if (declareRedLine) {
            this.redLineDeclared = true;
        }
    }

    void accept() {
        this.remainingPayments = getTermMonths();
        this.prepaidMonthsRemaining = Math.min(getTermMonths(), getUpfrontMonths());
    }

    /** 월세 지급 1회를 차감한다. 선지급 월에 해당하면 false(이번 달 현금 수령 없음)를 반환한다. */
    public boolean recordPayment() {
        if (!active() || getRemainingPayments() <= 0) {
            return false;
        }
        remainingPayments = getRemainingPayments() - 1;
        if (getPrepaidMonthsRemaining() > 0) {
            prepaidMonthsRemaining = getPrepaidMonthsRemaining() - 1;
            return false;
        }
        return true;
    }

    public long salePenalty() {
        if (!active()) return 0;
        return Math.max(getMonthlyRent(), Math.ceilDiv(getMonthlyRent() * getRemainingPayments(), 2));
    }
}
