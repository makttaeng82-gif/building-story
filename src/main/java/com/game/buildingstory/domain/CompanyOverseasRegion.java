package com.game.buildingstory.domain;

/**
 * 글로벌 4대 해외 거점 정책.
 * 자유 순서 진출을 지원하며, Lv.1 월 기본 운영비는 기존 세이브 보호 및 초반 적자 방지를 위해
 * 기존 2/4/6/8억원을 그대로 동결한다.
 * 비용 비율은 실사비 3% + 토지비 40% + 건설비 57%로 통일한다.
 */
public enum CompanyOverseasRegion {
    TOKYO(
            1, "도쿄 지사", "아시아 태평양", "아시아 성장·마케팅 허브",
            CompanyGrowthStage.GROWTH,
            50_000_000_000L, 200_000_000L, 3,
            3, 4, 0, 0, 0, 0, 0, 4.0, 8.0,
            "마케팅 효과 +4 영구 추가",
            "/assets/hq/branch-tokyo.png"
    ),
    SILICON_VALLEY(
            2, "실리콘밸리 지사", "북미", "글로벌 R&D·모델 허브",
            CompanyGrowthStage.GROWTH,
            150_000_000_000L, 400_000_000L, 4,
            5, 3, 12, 0, 0, 0, -4, 4.0, 0.0,
            "벤치마크 +6 영구 추가",
            "/assets/hq/branch-siliconvalley.png"
    ),
    LONDON(
            3, "런던 지사", "유럽", "유럽 금융·IR·신뢰 허브",
            CompanyGrowthStage.MIDSIZE,
            300_000_000_000L, 600_000_000L, 4,
            4, 3, 0, 3, 3, 0, 0, 6.0, 0.0,
            "보안성 +3 · 안정성 +2 영구 추가",
            "/assets/hq/branch-london.png"
    ),
    SINGAPORE(
            4, "싱가포르 허브", "글로벌 총괄", "글로벌 인프라·확장 허브",
            CompanyGrowthStage.LARGE,
            500_000_000_000L, 800_000_000L, 5,
            5, 4, 0, 0, 0, 4, 0, 5.0, 8.0,
            "연산효율 +3 영구 추가",
            "/assets/hq/branch-singapore.png"
    );

    private final int legacyOrder;
    private final String cityName;
    private final String regionLabel;
    private final String specialtyLabel;
    private final CompanyGrowthStage requiredStage;
    private final long standardTotalCost;
    private final long baseMonthlyOperatingCost;
    private final int constructionMonths;
    private final int compBonusPct;
    private final int growthBonusPct;
    private final int benchmarkDelta;
    private final int stabilityDelta;
    private final int securityDelta;
    private final int efficiencyDelta;
    private final int techDebtDelta;
    private final double brandDelta;
    private final double marketingDelta;
    private final String techPactBonusSummary;
    private final String imagePath;

    CompanyOverseasRegion(
            int legacyOrder,
            String cityName,
            String regionLabel,
            String specialtyLabel,
            CompanyGrowthStage requiredStage,
            long standardTotalCost,
            long baseMonthlyOperatingCost,
            int constructionMonths,
            int compBonusPct,
            int growthBonusPct,
            int benchmarkDelta,
            int stabilityDelta,
            int securityDelta,
            int efficiencyDelta,
            int techDebtDelta,
            double brandDelta,
            double marketingDelta,
            String techPactBonusSummary,
            String imagePath
    ) {
        this.legacyOrder = legacyOrder;
        this.cityName = cityName;
        this.regionLabel = regionLabel;
        this.specialtyLabel = specialtyLabel;
        this.requiredStage = requiredStage;
        this.standardTotalCost = standardTotalCost;
        this.baseMonthlyOperatingCost = baseMonthlyOperatingCost;
        this.constructionMonths = constructionMonths;
        this.compBonusPct = compBonusPct;
        this.growthBonusPct = growthBonusPct;
        this.benchmarkDelta = benchmarkDelta;
        this.stabilityDelta = stabilityDelta;
        this.securityDelta = securityDelta;
        this.efficiencyDelta = efficiencyDelta;
        this.techDebtDelta = techDebtDelta;
        this.brandDelta = brandDelta;
        this.marketingDelta = marketingDelta;
        this.techPactBonusSummary = techPactBonusSummary;
        this.imagePath = imagePath;
    }

    public int getLegacyOrder() { return legacyOrder; }
    public String getCityName() { return cityName; }
    public String getRegionLabel() { return regionLabel; }
    public String getSpecialtyLabel() { return specialtyLabel; }
    public CompanyGrowthStage getRequiredStage() { return requiredStage; }
    public long getStandardTotalCost() { return standardTotalCost; }
    public long getBaseMonthlyOperatingCost() { return baseMonthlyOperatingCost; }
    public int getConstructionMonths() { return constructionMonths; }
    public int getCompBonusPct() { return compBonusPct; }
    public int getGrowthBonusPct() { return growthBonusPct; }
    public int getBenchmarkDelta() { return benchmarkDelta; }
    public int getStabilityDelta() { return stabilityDelta; }
    public int getSecurityDelta() { return securityDelta; }
    public int getEfficiencyDelta() { return efficiencyDelta; }
    public int getTechDebtDelta() { return techDebtDelta; }
    public double getBrandDelta() { return brandDelta; }
    public double getMarketingDelta() { return marketingDelta; }
    public String getTechPactBonusSummary() { return techPactBonusSummary; }
    public String getImagePath() { return imagePath; }

    /** 1단계 현지 정부 실사비 (3%). */
    public long dueDiligenceCost() {
        return standardTotalCost * 3L / 100L;
    }

    /** 2단계 표준 부지 기준 토지비 (40%). */
    public long baseLandCost() {
        return standardTotalCost * 40L / 100L;
    }

    /** 3단계 사옥 건설비 (57%). */
    public long constructionCost() {
        return standardTotalCost - dueDiligenceCost() - baseLandCost();
    }

    /** 기술·인프라 공동협약 기술협력 기금 (기준가의 10%). */
    public long techPactGrantCost() {
        return standardTotalCost * 10L / 100L;
    }

    /** 협상안과 부지 크기(표준/대형)에 따른 실제 토지 매입가. */
    public long discountedLandCost(CompanyBranchNegotiationType pact, boolean largePlot) {
        int discountPct = pact == null ? 0 : pact.getLandDiscountPercent();
        long standardDiscounted = baseLandCost() * (100L - discountPct) / 100L;
        return largePlot ? standardDiscounted * 135L / 100L : standardDiscounted;
    }

    /** 고용 확대 협약 시 실제 매입 부지(표준/대형) 할인액 ÷ 20을 월 공약비로 산정 (24개월 = 할인액의 120% -> 20개월 교차). */
    public long employmentPactMonthlyFee(CompanyBranchNegotiationType pact, boolean largePlot) {
        if (pact != CompanyBranchNegotiationType.EMPLOYMENT_PACT) {
            return 0L;
        }
        long baseLand = largePlot ? baseLandCost() * 135L / 100L : baseLandCost();
        long actualDiscount = baseLand * pact.getLandDiscountPercent() / 100L;
        return actualDiscount / 20L;
    }

    /**
     * 표준 부지 -> 대형 복합 부지 차액 확장비 (차액 * 1.10).
     * 고용 확대 협약(EMPLOYMENT_PACT)은 최초 매입 부지 할인액 기준으로 월 공약비가 확정되므로,
     * 사후 부지 확장에는 추가 고용할인을 중복 적용하지 않아 24개월 총비용 역전을 방지한다.
     */
    public long plotExpansionCost(CompanyBranchNegotiationType pact) {
        CompanyBranchNegotiationType effectivePact = pact == CompanyBranchNegotiationType.EMPLOYMENT_PACT ? null : pact;
        long diff = Math.max(0L, discountedLandCost(effectivePact, true) - discountedLandCost(effectivePact, false));
        return diff * 110L / 100L;
    }

    public long plotExpansionCost() {
        return plotExpansionCost(null);
    }

    /** 해외지사 Lv.2(기준가 60%) / Lv.3(기준가 110%) 증축 총 비용. */
    public long upgradeCost(int targetLevel) {
        if (targetLevel == 2) return standardTotalCost * 60L / 100L;
        if (targetLevel == 3) return standardTotalCost * 110L / 100L;
        return 0L;
    }

    public int upgradeMonths(int targetLevel) {
        if (targetLevel == 2) return 3;
        if (targetLevel == 3) return 5;
        return 0;
    }

    public CompanyGrowthStage upgradeRequiredStage(int targetLevel) {
        if (targetLevel == 2) return CompanyGrowthStage.LARGE;
        if (targetLevel == 3) return CompanyGrowthStage.GLOBAL;
        return requiredStage;
    }

    /** Lv.1 기본(100%), Lv.2 +50%(150%), Lv.3 +100%(200%). */
    public long monthlyOperatingCostForLevel(int level) {
        if (level >= 3) return baseMonthlyOperatingCost * 200L / 100L;
        if (level == 2) return baseMonthlyOperatingCost * 150L / 100L;
        return baseMonthlyOperatingCost;
    }

    /** 거점별 누적 최종 효과 요약 (Lv.2 / Lv.3). */
    public String levelEffectSummary(int level) {
        if (level <= 1) {
            return "경쟁력 +" + compBonusPct + "% · 성장률 +" + growthBonusPct + "% (영구) · 상장 뒤 주가 +1.2%";
        }
        return switch (this) {
            case TOKYO -> level == 2
                    ? "Lv.1 효과 + 유료전환 속도 +6%"
                    : "Lv.1 효과 + 유료전환 속도 +12% · B2B 계약 한도 +1";
            case SILICON_VALLEY -> level == 2
                    ? "Lv.1 효과 + AI개발 프로젝트 속도 +6%"
                    : "Lv.1 효과 + AI개발 속도 +12% · 분기 기술부채 자연감소 -1";
            case LONDON -> level == 2
                    ? "Lv.1 효과 + 신규 채권 금리 -0.4%p · 분기 법인세율 -1%p"
                    : "Lv.1 효과 + 신규 채권 금리 -0.8%p · 분기 법인세율 -2%p";
            case SINGAPORE -> level == 2
                    ? "Lv.1 효과 + 클라우드 -1.5% · 전략재무 해외부담 -25%"
                    : "Lv.1 효과 + 클라우드 -3.0%, 합산 상한 11% · 해외부담 -50% · B2B 계약 +1";
        };
    }
}
