package com.game.buildingstory.domain;

/** 해외지사 1단계 현지 정부 협력 협상안 3종. */
public enum CompanyBranchNegotiationType {
    EMPLOYMENT_PACT(
            "고용 확대 협약",
            "토지가 30% 할인 · 협상 2개월 · 개소 후 24개월 현지 고용공약비(할인액÷20/월) + HR 업무량 +6",
            30, 2, 24, 6, 0
    ),
    TECH_COINVEST(
            "기술·인프라 공동협약",
            "토지가 15% 할인 · 협상 2개월 · 기술기금 10% + 공사 중 AI/운영 파견 +8 · 거점 특화 영구 스펙 추가",
            15, 2, 0, 0, 8
    ),
    INDEPENDENT(
            "독자 자유 진출",
            "토지 정가(할인 없음) · 협상 3개월 · 추가 공약비/부서 부담 0 (20개월 이후 누적 비용 최저)",
            0, 3, 0, 0, 0
    );

    private final String displayName;
    private final String summary;
    private final int landDiscountPercent;
    private final int negotiationMonths;
    private final int employmentPactMonths;
    private final int hrWorkloadAdded;
    private final int techDispatchWorkloadAdded;

    CompanyBranchNegotiationType(
            String displayName,
            String summary,
            int landDiscountPercent,
            int negotiationMonths,
            int employmentPactMonths,
            int hrWorkloadAdded,
            int techDispatchWorkloadAdded
    ) {
        this.displayName = displayName;
        this.summary = summary;
        this.landDiscountPercent = landDiscountPercent;
        this.negotiationMonths = negotiationMonths;
        this.employmentPactMonths = employmentPactMonths;
        this.hrWorkloadAdded = hrWorkloadAdded;
        this.techDispatchWorkloadAdded = techDispatchWorkloadAdded;
    }

    public String getDisplayName() { return displayName; }
    public String getSummary() { return summary; }
    public int getLandDiscountPercent() { return landDiscountPercent; }
    public int getNegotiationMonths() { return negotiationMonths; }
    public int getEmploymentPactMonths() { return employmentPactMonths; }
    public int getHrWorkloadAdded() { return hrWorkloadAdded; }
    public int getTechDispatchWorkloadAdded() { return techDispatchWorkloadAdded; }
}
