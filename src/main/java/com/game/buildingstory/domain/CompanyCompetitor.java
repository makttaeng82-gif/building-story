package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** 완전한 NPC 회사 대신 시장 경쟁에 필요한 제품 지표만 저장한다. */
@Entity
@Table(name = "company_competitor", uniqueConstraints =
        @UniqueConstraint(name = "uk_company_competitor_key", columnNames = {"company_id", "competitor_key"}))
public class CompanyCompetitor {
    private static final double SETBACK_MINIMUM_RATIO = 0.5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PlayerCompany company;

    private String competitorKey;
    private String name;
    private String strategy;
    private int benchmark;
    private int completeness;
    private int stability;
    private int security;
    private double brand;
    private double marketing;
    private double marketShare;
    private Integer headquartersLevel;
    private String openedBranchCodes;
    private Integer lastReactionQuarter;
    /** 이번 기술 세대에서 앞서거나(+) 뒤처지는(-) 정도. 분기 기술 성장에 곱한다. */
    private Integer generationTrendPercent;
    /** 공세나 역공으로 잠시 오르내린 경쟁력. boostUntilMonth까지 작용한다. */
    private Double boostScore;
    private Integer boostUntilMonth;
    private String moveLabel;
    /** 이 움직임이 시작될 때 우리 점유율. 끝나면 결과를 알려 주는 데 쓴다. */
    private Double moveShareBefore;
    private String cardKind;
    private Integer cardOfferedMonth;
    private Integer cardDueMonth;
    /** 정산 때마다 갱신하는 추정 시가총액과 지난달 값, 오르내린 이유. */
    private Long marketValue;
    private Long marketValueBefore;
    @Column(length = 40)
    private String marketValueReason;
    /** 공세나 빈틈을 두고 겨룬 결과. */
    private Integer duelWins;
    private Integer duelLosses;
    @Column(length = 40)
    private String lastDuel;
    /** 기자 인터뷰에서 이 회사에 한 답. */
    @Column(length = 20)
    private String pressStance;
    private Integer pressMonth;

    protected CompanyCompetitor() {
    }

    public CompanyCompetitor(PlayerCompany company, String competitorKey, String name, String strategy,
                             int benchmark, int completeness, int stability, int security,
                             double brand, double marketing, double marketShare) {
        this.company = company;
        this.competitorKey = competitorKey;
        this.name = name;
        this.strategy = strategy;
        this.benchmark = benchmark;
        this.completeness = completeness;
        this.stability = stability;
        this.security = security;
        this.brand = brand;
        this.marketing = marketing;
        this.marketShare = marketShare;
    }

    public Long getId() { return id; }
    public PlayerCompany getCompany() { return company; }
    public String getCompetitorKey() { return competitorKey; }
    public String getName() { return name; }
    public String getStrategy() { return strategy; }
    public int getBenchmark() { return benchmark; }
    public int getCompleteness() { return completeness; }
    public int getStability() { return stability; }
    public int getSecurity() { return security; }
    public double getBrand() { return brand; }
    public double getMarketing() { return marketing; }
    public double getMarketShare() { return marketShare; }
    public int getHeadquartersLevel() { return headquartersLevel == null || headquartersLevel < 1 ? 1 : Math.min(5, headquartersLevel); }
    public String getOpenedBranchCodes() { return openedBranchCodes == null ? "" : openedBranchCodes; }
    public int getLastReactionQuarter() { return lastReactionQuarter == null ? 0 : lastReactionQuarter; }

    public int getGenerationTrendPercent() { return generationTrendPercent == null ? 0 : generationTrendPercent; }
    public Integer getBoostUntilMonth() { return boostUntilMonth; }
    public Double getMoveShareBefore() { return moveShareBefore; }
    public String getCardKind() { return cardKind; }
    public Integer getCardOfferedMonth() { return cardOfferedMonth; }
    public Integer getCardDueMonth() { return cardDueMonth; }

    public Long getMarketValue() { return marketValue; }
    public Long getMarketValueBefore() { return marketValueBefore; }
    public String getMarketValueReason() { return marketValueReason == null ? "" : marketValueReason; }
    public int getDuelWins() { return duelWins == null ? 0 : duelWins; }
    public int getDuelLosses() { return duelLosses == null ? 0 : duelLosses; }
    public String getLastDuel() { return lastDuel == null ? "" : lastDuel; }

    public void changeMarketValue(long value, String reason) {
        marketValueBefore = marketValue;
        marketValue = value;
        marketValueReason = reason;
    }

    public void recordDuel(boolean won, String result) {
        if (won) duelWins = getDuelWins() + 1;
        else duelLosses = getDuelLosses() + 1;
        lastDuel = result;
    }

    public void hearPressAnswer(String stance, int month) {
        pressStance = stance;
        pressMonth = month;
    }

    public String pressStanceWithin(int month, int months) {
        return pressMonth == null || month - pressMonth > months ? null : pressStance;
    }

    /** 그 달의 정산에 실제로 더해지는 경쟁력. */
    public double boostAt(int month) {
        return boostScore == null || boostUntilMonth == null || month > boostUntilMonth ? 0.0 : boostScore;
    }

    public String moveLabelAt(int month) {
        return moveLabel == null || boostUntilMonth == null || month > boostUntilMonth ? "" : moveLabel;
    }

    public void changeGenerationTrend(int percent) {
        generationTrendPercent = percent;
    }

    public void startMove(String label, double score, int untilMonth, double playerShare) {
        moveLabel = label;
        boostScore = score;
        boostUntilMonth = untilMonth;
        moveShareBefore = playerShare;
    }

    public void offerCard(String kind, int month, int dueMonth) {
        cardKind = kind;
        cardOfferedMonth = month;
        cardDueMonth = dueMonth;
    }

    /** 낸 달은 남겨 1년에 몇 번 물었는지 센다. */
    public void closeCard() {
        cardKind = null;
        cardDueMonth = null;
    }

    public boolean hasOpenCard(int month) {
        return cardKind != null && cardDueMonth != null && month < cardDueMonth;
    }

    public boolean hasOpenedRegion(CompanyOverseasRegion region) {
        if (region == null || openedBranchCodes == null || openedBranchCodes.isBlank()) {
            return false;
        }
        for (String code : openedBranchCodes.split(",")) {
            if (region.name().equals(code.trim())) {
                return true;
            }
        }
        return false;
    }

    public boolean openRegion(CompanyOverseasRegion region) {
        if (region == null || hasOpenedRegion(region)) {
            return false;
        }
        String cur = getOpenedBranchCodes();
        this.openedBranchCodes = cur.isBlank() ? region.name() : cur + "," + region.name();
        return true;
    }

    public boolean promoteHeadquarters(int targetLevel) {
        int clamped = Math.max(1, Math.min(5, targetLevel));
        if (clamped <= getHeadquartersLevel()) {
            return false;
        }
        this.headquartersLevel = clamped;
        return true;
    }

    public void markReactedInQuarter(int currentQuarter) {
        this.lastReactionQuarter = Math.max(getLastReactionQuarter(), currentQuarter);
    }

    public void changeMarketShare(double value) {
        marketShare = Math.max(0.0, value);
    }

    public void improveBenchmark(double rate) {
        benchmark = Math.max(1, (int) Math.round(benchmark * (1.0 + rate)));
    }

    public void improveBenchmarkCapped(double rate, int cap) {
        if (benchmark >= cap) {
            return;
        }
        benchmark = Math.min(cap, Math.max(1, (int) Math.round(benchmark * (1.0 + rate))));
    }

    public void improveSecurity(int amount) {
        security = Math.min(100, Math.max(0, security + amount));
    }

    /**
     * 경쟁사는 분기마다 유형에 맞는 집계 지표만 성장시킨다. 기술은 그 분기의 성패(배수)와 세대 흐름을 타고,
     * 나머지 지표는 회사마다 잘하는 만큼만 오른다.
     */
    public void advanceQuarter(double growthMultiplier) {
        double benchmarkRate;
        int benchmarkTarget;
        int completenessGrowth;
        int stabilityGrowth;
        int securityGrowth;
        double brandGrowth;
        double marketingGrowth;
        int completenessCap;
        int stabilityCap;
        int securityCap;
        double brandCap;
        double marketingCap;
        switch (competitorKey) {
            case "frontier" -> {
                benchmarkRate = 0.08;
                benchmarkTarget = 2_600;
                completenessGrowth = 1;
                stabilityGrowth = 1;
                securityGrowth = 1;
                brandGrowth = 0.5;
                marketingGrowth = 1;
                completenessCap = 84;
                stabilityCap = 80;
                securityCap = 78;
                brandCap = 85;
                marketingCap = 72;
            }
            case "popular" -> {
                benchmarkRate = 0.05;
                benchmarkTarget = 2_200;
                completenessGrowth = 3;
                stabilityGrowth = 1;
                securityGrowth = 1;
                brandGrowth = 3;
                marketingGrowth = 6;
                completenessCap = 92;
                stabilityCap = 80;
                securityCap = 74;
                brandCap = 90;
                marketingCap = 94;
            }
            default -> {
                benchmarkRate = 0.06;
                benchmarkTarget = 2_400;
                completenessGrowth = 1;
                stabilityGrowth = 3;
                securityGrowth = 4;
                brandGrowth = 1.5;
                marketingGrowth = 2;
                completenessCap = 82;
                stabilityCap = 94;
                securityCap = 96;
                brandCap = 82;
                marketingCap = 64;
            }
        }
        if (growthMultiplier < 0) {
            // 정점에 가까워도 실패하면 뒤로 밀린다. 성장처럼 남은 거리로만 재면 정점에서는 실패가 사라진다.
            double lossRatio = Math.max(SETBACK_MINIMUM_RATIO, 1 - benchmark / (double) benchmarkTarget);
            benchmark = Math.max(100, benchmark + (int) Math.round(benchmark * benchmarkRate * lossRatio * growthMultiplier));
        } else if (benchmark < benchmarkTarget) {
            double remainingRatio = (benchmarkTarget - benchmark) / (double) benchmarkTarget;
            double trend = 1.0 + getGenerationTrendPercent() / 100.0;
            int growth = Math.max(1, (int) Math.round(benchmark * benchmarkRate * remainingRatio * growthMultiplier * trend));
            benchmark = Math.min(benchmarkTarget, benchmark + growth);
        }
        completeness = (int) approach(completeness, completenessGrowth, completenessCap);
        stability = (int) approach(stability, stabilityGrowth, stabilityCap);
        security = (int) approach(security, securityGrowth, securityCap);
        brand = approach(brand, brandGrowth, brandCap);
        marketing = approach(marketing, marketingGrowth, marketingCap);
    }

    /** 옛 저장에서 한계를 넘은 지표는 한꺼번에 깎지 않고 분기마다 1씩 내려온다. */
    private static double approach(double current, double growth, double cap) {
        return current <= cap ? Math.min(cap, current + growth) : Math.max(cap, current - 1);
    }
}
