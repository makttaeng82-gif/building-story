package com.game.buildingstory.service;

/** 확정된 결과와, 그 결과가 주가·재무에 주는 효과를 함께 정의한다. */
public enum StockCompanyNewsOutcome {
    FULL_CONTRACT("전량 체결", 125, new StockCompanyFinancialEffect(490, 0, 0, 0),
            "당초 협의한 공급 규모로 정식 계약을 체결했다.",
            "공급 규모가 확인되면서 매수세에 힘이 실릴 것으로 보입니다."),
    REDUCED_CONTRACT("축소 체결", -45, new StockCompanyFinancialEffect(300, 0, 0, 0),
            "정식 계약은 체결됐지만 공급 규모는 당초 협의안보다 줄었다.",
            "계약 규모가 기대를 밑돌면서 차익 실현 매물이 나올 수 있습니다."),
    CONTRACT_CANCELLED("계약 결렬", -90, StockCompanyFinancialEffect.NONE,
            "공급 조건에 합의하지 못해 최종 계약이 체결되지 않았다.",
            "수주 기대가 낮아지면서 매도 압력이 커질 것으로 보입니다."),
    INCIDENT_CLEARED("사실무근", 100, StockCompanyFinancialEffect.NONE,
            "현장 점검 결과 제보된 운영 차질은 확인되지 않았다.",
            "운영 차질 우려가 해소되면서 반등 가능성이 있습니다."),
    LIMITED_INCIDENT("제한 조치", -85, new StockCompanyFinancialEffect(-320, 63, -70, 0),
            "운영 차질이 일부 사업에 국한된 것으로 확인됐다. 영향을 받은 고객에 대한 조치를 시작했다.",
            "손실과 고객 대응 비용이 확인되면서 단기 매도 압력이 생길 수 있습니다."),
    SEVERE_INCIDENT("피해 확대", -250, new StockCompanyFinancialEffect(-650, 140, -180, 0),
            "운영 차질의 피해 범위가 확대됐다. 회사는 복구와 고객 보상에 착수했다.",
            "피해가 예상보다 커 실적 전망 하향과 함께 매도 압력이 커질 것으로 보입니다."),
    OPERATIONS_RECOVERED("운영 정상화", 0, StockCompanyFinancialEffect.NONE,
            "복구를 마쳐 운영을 재개했다. 이미 발생한 손실과 결산 영향은 그대로 남는다.",
            "정상화 공시 자체로는 추가 주가 압력이 예상되지 않습니다."),
    FINANCING_SECURED("자금 조달 확정", -35, new StockCompanyFinancialEffect(-80, 35, -40, 435),
            "필요한 자금을 확보했다. 조달 비용을 내고 남은 현금은 투자에 사용할 예정이다.",
            "자금 확보로 불확실성은 줄었지만, 이자 부담이 주가에 소폭 부담이 될 수 있습니다."),
    FINANCING_PARTIAL("일부 조달", -115, new StockCompanyFinancialEffect(-210, 70, -105, 200),
            "예정된 자금 중 일부만 조달했다. 조달 비용을 지불한 뒤 부족한 자금에 맞춰 투자 일정을 늦췄다.",
            "조달 규모가 기대를 밑돌고 투자 일정도 밀려 매도 압력이 커질 수 있습니다."),
    FINANCING_DEFERRED("조달 연기", 25, StockCompanyFinancialEffect.NONE,
            "이번 차입을 연기했다. 조달금은 들어오지 않았고 새로 부담할 부채나 이자도 생기지 않았다.",
            "당장 부채가 늘지 않아 안도 매수가 나올 수 있습니다. 자금 조달 문제는 남아 있습니다.");

    private final String label;
    private final int priceImpactBasisPoints;
    private final StockCompanyFinancialEffect financialEffect;
    private final String reportText;
    private final String priceOutlook;

    StockCompanyNewsOutcome(String label, int priceImpactBasisPoints, StockCompanyFinancialEffect financialEffect,
                            String reportText, String priceOutlook) {
        this.label = label;
        this.priceImpactBasisPoints = priceImpactBasisPoints;
        this.financialEffect = financialEffect;
        this.reportText = reportText;
        this.priceOutlook = priceOutlook;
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

    public String label() { return label; }
    public int priceImpactBasisPoints() { return priceImpactBasisPoints; }
    public StockCompanyFinancialEffect financialEffect() { return financialEffect; }
    public String reportText() { return reportText; }
    public String priceOutlook() { return priceOutlook; }
}
