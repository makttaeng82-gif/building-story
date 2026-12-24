package com.game.buildingstory.service;

import java.util.EnumMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/** 회사 사정과 성향을 보고 어떤 결정을 할지, 성공할 확률이 얼마인지 정한다. */
final class CompanyDecisionPolicy {
    static final int REBUILD_DEBT_PERCENT = 100;
    /** 빚이 이만큼 있는데 큰 결정까지 실패하면 재건에 들어간다. */
    static final int REBUILD_AFTER_FAILURE_DEBT_PERCENT = 80;
    static final int REBUILD_EXIT_DEBT_PERCENT = 65;
    private static final int BASE_CHANCE_PERCENT = 40;
    private static final int LAGGING_CHANCE_PERCENT = 20;
    private static final int LAGGING_PERCENT = -10;

    private CompanyDecisionPolicy() {
    }

    /**
     * 결정에 쓰는 회사 사정. 모두 화면에서 볼 수 있는 값이다.
     *
     * @param relativeReturnPercent 최근 1년 주가가 같은 업종보다 앞선 폭
     * @param expenseGapBasisPoints 영업비용률이 원래 수준보다 높은 폭
     * @param repayable 운영자금을 남기고 갚을 수 있는 돈
     */
    record Situation(CompanyStance stance, int relativeReturnPercent, int debtPercent, long debt, long repayable,
                     boolean canRaiseDividend, int productGrowthBasisPoints, int expenseGapBasisPoints,
                     int recentSurpriseBasisPoints, int expansionDebtPercent, boolean hasRival,
                     int marginLeadBasisPoints) {
        boolean lagging() {
            return relativeReturnPercent <= LAGGING_PERCENT;
        }
    }

    static boolean decidesNow(Situation situation, RandomGenerator random) {
        int chance = BASE_CHANCE_PERCENT + (situation.lagging() ? LAGGING_CHANCE_PERCENT : 0)
                + (situation.relativeReturnPercent() <= 2 * LAGGING_PERCENT ? LAGGING_CHANCE_PERCENT : 0);
        return random.nextInt(100) < chance;
    }

    /** 성향에 따라 먼저 고르는 것이 다르고, 사정이 안 되는 결정은 고르지 않는다. 할 만한 것이 없으면 null이다. */
    static CompanyDecisionType choose(Situation situation, RandomGenerator random) {
        Map<CompanyDecisionType, Integer> weights = new EnumMap<>(CompanyDecisionType.class);
        if (situation.expansionDebtPercent() <= situation.stance().maxDebtPercent()) {
            weights.put(CompanyDecisionType.EXPAND, switch (situation.stance()) {
                case GROWTH -> 60;
                case PROFIT, SHAREHOLDER -> 25;
                case STABLE -> 20;
            } + (situation.productGrowthBasisPoints() < 0 ? 15 : 0));
        }
        weights.put(CompanyDecisionType.COST_CUT, (situation.stance() == CompanyStance.PROFIT ? 45 : 12)
                + (situation.expenseGapBasisPoints() > 0 ? 20 : 0));
        if (situation.hasRival()) {
            weights.put(CompanyDecisionType.PRICE_WAR, situation.stance() == CompanyStance.GROWTH ? 18 : 6);
        }
        if (situation.debtPercent() >= 20 && situation.repayable() >= situation.debt() / 10) {
            weights.put(CompanyDecisionType.REPAY_DEBT, switch (situation.stance()) {
                case STABLE -> 50;
                case GROWTH -> 8;
                case PROFIT, SHAREHOLDER -> 15;
            } + (situation.debtPercent() >= 80 ? 20 : 0));
        }
        if (situation.canRaiseDividend()) {
            weights.put(CompanyDecisionType.RAISE_DIVIDEND, situation.stance() == CompanyStance.SHAREHOLDER ? 55 : 10);
        }
        int roll = random.nextInt(weights.values().stream().mapToInt(Integer::intValue).sum());
        for (var entry : weights.entrySet()) {
            roll -= entry.getValue();
            if (roll < 0) {
                return entry.getKey();
            }
        }
        throw new IllegalStateException("고를 결정이 없습니다.");
    }

    static int successPercent(CompanyDecisionType type, Situation situation) {
        int results = Integer.signum(situation.recentSurpriseBasisPoints()) * 8;
        int percent = switch (type) {
            case EXPAND -> 50 + results
                    + (situation.expansionDebtPercent() < 50 ? 12 : situation.expansionDebtPercent() > 90 ? -15 : 0)
                    + Integer.signum(situation.productGrowthBasisPoints()) * 8;
            case COST_CUT -> 52 + (situation.expenseGapBasisPoints() > 0 ? 18 : 0) + results / 2;
            case PRICE_WAR -> 45 + Integer.signum(situation.marginLeadBasisPoints()) * 15
                    + (situation.debtPercent() < 50 ? 10 : situation.debtPercent() > 90 ? -10 : 0);
            case REPAY_DEBT, RAISE_DIVIDEND, REBUILD -> 100;
        };
        return Math.clamp(percent, 25, 100);
    }

    static String reason(CompanyDecisionType type, Situation situation) {
        return switch (type) {
            case REPAY_DEBT -> situation.debtPercent() >= 60 ? "부채 부담 축소" : "쌓인 현금 활용";
            case RAISE_DIVIDEND -> situation.lagging() ? "주가 부진 만회" : "이익 증가분 환원";
            case COST_CUT -> situation.expenseGapBasisPoints() > 0 ? "늘어난 비용 축소"
                    : situation.lagging() ? "주가 부진 만회" : "이익률 개선";
            case EXPAND -> situation.lagging() ? "주가 부진 만회"
                    : situation.productGrowthBasisPoints() < 0 ? "주력 제품 노후 대비" : "성장 기회 확보";
            case PRICE_WAR -> situation.lagging() ? "주가 부진 만회" : "점유율 확대";
            case REBUILD -> throw new IllegalArgumentException("재건은 고르는 결정이 아닙니다.");
        };
    }
}
