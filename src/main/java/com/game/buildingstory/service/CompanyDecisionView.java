package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDecision;

import java.util.List;

/** 종목 상세에 보여주는 경영 성향, 지금 하는 일, 지난 결정. */
public record CompanyDecisionView(String stanceText, Row current, List<Row> past) {
    public record Fact(String label, String value, String tone) {
    }

    public record Row(String title, String detail, String dateText, String goal, String changes, String result,
                      List<Fact> facts) {
        public Row(String title, String detail, String dateText, String goal, String changes, String result) {
            this(title, detail, dateText, goal, changes, result, List.of());
        }
    }

    /**
     * 신사업·증설(EXPAND) 발표 시점에 저장된 판단 근거 3종을 화면 표시용 사실 목록으로 변환한다.
     * 성공 확률·결론·성공 여부는 포함하지 않으며, 단서가 없는 옛 결정은 빈 목록을 반환한다.
     */
    public static List<Fact> expansionFacts(CompanyDecision decision) {
        if (decision == null || decision.getType() != CompanyDecisionType.EXPAND || !decision.hasExpansionClues()) {
            return List.of();
        }
        int surpriseSign = Integer.signum(decision.getClueSurpriseBasisPoints());
        Fact surpriseFact = surpriseSign > 0
                ? new Fact("실적", "예상보다 좋음", "good")
                : surpriseSign < 0
                        ? new Fact("실적", "예상보다 나쁨", "bad")
                        : new Fact("실적", "예상과 비슷", "mid");

        int debt = decision.getClueExpansionDebtPercent();
        Fact debtFact = debt < 50
                ? new Fact("빚", "적음", "good")
                : debt > 90
                        ? new Fact("빚", "많음", "bad")
                        : new Fact("빚", "보통", "mid");

        int growthSign = Integer.signum(decision.getClueProductGrowthBasisPoints());
        Fact productFact = growthSign > 0
                ? new Fact("주력 제품", "성장 중", "good")
                : growthSign < 0
                        ? new Fact("주력 제품", "쇠퇴 중", "bad")
                        : new Fact("주력 제품", "안정적", "mid");

        return List.of(surpriseFact, debtFact, productFact);
    }
}
