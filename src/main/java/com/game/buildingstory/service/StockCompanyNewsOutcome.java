package com.game.buildingstory.service;

/** 확정된 결과와, 그 결과가 주가·재무에 주는 효과를 함께 정의한다. 주가는 사건 전체 폭에 대한 비율이다. */
public enum StockCompanyNewsOutcome {
    FULL_CONTRACT("전량 체결", 100, new StockCompanyFinancialEffect(490, 0, 0, 0),
            "당초 협의한 공급 규모로 정식 계약을 체결했다."),
    REDUCED_CONTRACT("축소 체결", 40, new StockCompanyFinancialEffect(300, 0, 0, 0),
            "정식 계약은 체결됐지만 공급 규모는 당초 협의안보다 줄었다."),
    CONTRACT_CANCELLED("계약 결렬", 0, StockCompanyFinancialEffect.NONE,
            "공급 조건에 합의하지 못해 최종 계약이 체결되지 않았다."),
    INCIDENT_CLEARED("사실무근", 0, StockCompanyFinancialEffect.NONE,
            "현장 점검 결과 제보된 운영 차질은 확인되지 않았다."),
    LIMITED_INCIDENT("제한 조치", 100, new StockCompanyFinancialEffect(-320, 63, -70, 0),
            "운영 차질이 일부 사업에 국한된 것으로 확인됐다. 영향을 받은 고객에 대한 조치를 시작했다."),
    SEVERE_INCIDENT("피해 확대", 150, new StockCompanyFinancialEffect(-650, 140, -180, 0),
            "운영 차질의 피해 범위가 확대됐다. 회사는 복구와 고객 보상에 착수했다."),
    OPERATIONS_RECOVERED("운영 정상화", 0, StockCompanyFinancialEffect.NONE,
            "복구를 마쳐 운영을 재개했다. 이미 발생한 손실과 결산 영향은 그대로 남는다."),
    FINANCING_SECURED("자금 조달 확정", 25, new StockCompanyFinancialEffect(-80, 35, -40, 435),
            "필요한 자금을 확보했다. 조달 비용을 내고 남은 현금은 투자에 사용할 예정이다."),
    FINANCING_PARTIAL("일부 조달", 100, new StockCompanyFinancialEffect(-210, 70, -105, 200),
            "예정된 자금 중 일부만 조달했다. 조달 비용을 지불한 뒤 부족한 자금에 맞춰 투자 일정을 늦췄다."),
    FINANCING_DEFERRED("조달 연기", 0, StockCompanyFinancialEffect.NONE,
            "이번 차입을 연기했다. 조달금은 들어오지 않았고 새로 부담할 부채나 이자도 생기지 않았다.");

    private final String label;
    private final int fullImpactSharePercent;
    private final StockCompanyFinancialEffect financialEffect;
    private final String reportText;

    StockCompanyNewsOutcome(String label, int fullImpactSharePercent, StockCompanyFinancialEffect financialEffect,
                            String reportText) {
        this.label = label;
        this.fullImpactSharePercent = fullImpactSharePercent;
        this.financialEffect = financialEffect;
        this.reportText = reportText;
    }

    static StockCompanyNewsOutcome resolve(String family, int roll, int confirmationChance) {
        return switch (family) {
            case StockCompanyNewsCatalog.CONTRACT_FAMILY -> roll >= confirmationChance ? CONTRACT_CANCELLED
                    : roll < 15 ? REDUCED_CONTRACT : FULL_CONTRACT;
            case StockCompanyNewsCatalog.OPERATIONS_FAMILY -> roll >= confirmationChance ? INCIDENT_CLEARED
                    : roll < 5 ? SEVERE_INCIDENT : LIMITED_INCIDENT;
            case StockCompanyNewsCatalog.FINANCING_FAMILY -> roll >= confirmationChance ? FINANCING_DEFERRED
                    : roll < 10 ? FINANCING_PARTIAL : FINANCING_SECURED;
            default -> null;
        };
    }

    /** 결론 전에 시장이 예상하는 평균 결과. 결과표가 없는 사건은 null이다. */
    static Integer expectedSharePercent(String family, int confirmationChance) {
        if (resolve(family, 0, confirmationChance) == null) return null;
        int total = 0;
        for (int roll = 0; roll < 100; roll++) {
            total += resolve(family, roll, confirmationChance).fullImpactSharePercent;
        }
        return total / 100;
    }

    public String label() { return label; }
    public int fullImpactSharePercent() { return fullImpactSharePercent; }
    public StockCompanyFinancialEffect financialEffect() { return financialEffect; }
    public String reportText() { return reportText; }
}
