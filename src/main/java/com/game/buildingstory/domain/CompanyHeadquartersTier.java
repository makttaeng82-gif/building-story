package com.game.buildingstory.domain;

/**
 * 기업 본사 사옥(HQ) 업그레이드 단계 정책.
 * 설립 시 Lv.1은 초기 출자금에 포함(추가 비용 0원)되며,
 * Lv.2~5는 착공 40% + 공사 기간 월 분할 60%로 부담을 분산한다.
 * 자체 연산인프라(IDC)와 역할을 분리하기 위해 클라우드 할인은 최대 8%로 억제하고,
 * 플랫폼 수수료 인하·B2B 계약 단가·Pro 전환율(ARPU)·업무효율·이직방어로 수익성을 끌어올린다.
 */
public enum CompanyHeadquartersTier {
    LV1(
            1, "스타트업 본사", "초기 출자금 포함 기본 사옥",
            CompanyGrowthStage.FOUNDED, 0L, 0, 0L,
            0, 0, 20, 0, 0, 0, 0, 0, 0, 0,
            "/assets/hq/hq-lv1.png"
    ),
    LV2(
            2, "테헤란로 독립 사옥", "클라우드 -2% · 사무·복리비 18% · 이직위험 -4%p",
            CompanyGrowthStage.FOUNDED, 15_000_000_000L, 3, 100_000_000L,
            2, 0, 18, 4, 0, 0, 0, 0, 0, 0,
            "/assets/hq/hq-lv2.png"
    ),
    LV3(
            3, "판교 AI 타워", "클라우드 -4% · 플랫폼 -0.5%p · 업무효율 +5% · B2B 단가 +5% · Pro +0.5%p",
            CompanyGrowthStage.GROWTH, 150_000_000_000L, 4, 500_000_000L,
            4, 50, 16, 8, 5, 0, 10, 5, 50, 0,
            "/assets/hq/hq-lv3.png"
    ),
    LV4(
            4, "삼성동 하이테크 사옥", "클라우드 -6% · 플랫폼 -1.0%p · 업무효율 +10% · 계약 +1 · B2B 단가 +10% · Pro +1.0%p",
            CompanyGrowthStage.LARGE, 450_000_000_000L, 6, 2_000_000_000L,
            6, 100, 14, 12, 10, 1, 15, 10, 100, 0,
            "/assets/hq/hq-lv4.png"
    ),
    LV5(
            5, "글로벌 AI 캠퍼스", "클라우드 -8% · 플랫폼 -2.0%p · 업무효율 +15% · 계약 +2 · B2B 단가 +15% · Pro +1.5%p",
            CompanyGrowthStage.LARGE, 1_200_000_000_000L, 8, 5_000_000_000L,
            8, 200, 12, 16, 15, 2, 20, 15, 150, 150,
            "/assets/hq/hq-lv5.png"
    );

    private final int level;
    private final String displayName;
    private final String summary;
    private final CompanyGrowthStage requiredStage;
    private final long upgradeCost;
    private final int constructionMonths;
    private final long monthlyMaintenanceCost;
    private final int cloudDiscountPercent;
    private final int platformDiscountBps;     // 50 = 0.5%p, 100 = 1.0%p, 200 = 2.0%p
    private final int officeBenefitPercent;    // 기본 20% -> 18/16/14/12%
    private final int turnoverReductionPercent;
    private final int efficiencyBonusPercent;
    private final int contractLimitBonus;
    private final int hiringQualityBonusPercent;
    private final int b2bPriceBonusPercent;
    private final int proTargetBonusBps;       // 50 = +0.5%p, 100 = +1.0%p, 150 = +1.5%p
    private final int ipoDisclosureBps;
    private final String imagePath;

    CompanyHeadquartersTier(
            int level,
            String displayName,
            String summary,
            CompanyGrowthStage requiredStage,
            long upgradeCost,
            int constructionMonths,
            long monthlyMaintenanceCost,
            int cloudDiscountPercent,
            int platformDiscountBps,
            int officeBenefitPercent,
            int turnoverReductionPercent,
            int efficiencyBonusPercent,
            int contractLimitBonus,
            int hiringQualityBonusPercent,
            int b2bPriceBonusPercent,
            int proTargetBonusBps,
            int ipoDisclosureBps,
            String imagePath
    ) {
        this.level = level;
        this.displayName = displayName;
        this.summary = summary;
        this.requiredStage = requiredStage;
        this.upgradeCost = upgradeCost;
        this.constructionMonths = constructionMonths;
        this.monthlyMaintenanceCost = monthlyMaintenanceCost;
        this.cloudDiscountPercent = cloudDiscountPercent;
        this.platformDiscountBps = platformDiscountBps;
        this.officeBenefitPercent = officeBenefitPercent;
        this.turnoverReductionPercent = turnoverReductionPercent;
        this.efficiencyBonusPercent = efficiencyBonusPercent;
        this.contractLimitBonus = contractLimitBonus;
        this.hiringQualityBonusPercent = hiringQualityBonusPercent;
        this.b2bPriceBonusPercent = b2bPriceBonusPercent;
        this.proTargetBonusBps = proTargetBonusBps;
        this.ipoDisclosureBps = ipoDisclosureBps;
        this.imagePath = imagePath;
    }

    public int getLevel() { return level; }
    public String getDisplayName() { return displayName; }
    public String getSummary() { return summary; }
    public CompanyGrowthStage getRequiredStage() { return requiredStage; }
    public long getUpgradeCost() { return upgradeCost; }
    public int getConstructionMonths() { return constructionMonths; }
    public long getMonthlyMaintenanceCost() { return monthlyMaintenanceCost; }
    public int getCloudDiscountPercent() { return cloudDiscountPercent; }
    public int getPlatformDiscountBps() { return platformDiscountBps; }
    public int getOfficeBenefitPercent() { return officeBenefitPercent; }
    public int getTurnoverReductionPercent() { return turnoverReductionPercent; }
    public int getEfficiencyBonusPercent() { return efficiencyBonusPercent; }
    public int getContractLimitBonus() { return contractLimitBonus; }
    public int getHiringQualityBonusPercent() { return hiringQualityBonusPercent; }
    public int getB2bPriceBonusPercent() { return b2bPriceBonusPercent; }
    public int getProTargetBonusBps() { return proTargetBonusBps; }
    public int getIpoDisclosureBps() { return ipoDisclosureBps; }
    public String getImagePath() { return imagePath; }

    public long upfrontPayment() {
        return upgradeCost * 40L / 100L;
    }

    public long financedRemainder() {
        return upgradeCost - upfrontPayment();
    }

    public long monthlyInstallment() {
        if (constructionMonths <= 0) {
            return 0L;
        }
        return (financedRemainder() + constructionMonths - 1) / constructionMonths;
    }

    public CompanyHeadquartersTier next() {
        int nextOrdinal = ordinal() + 1;
        return nextOrdinal >= values().length ? null : values()[nextOrdinal];
    }
}
