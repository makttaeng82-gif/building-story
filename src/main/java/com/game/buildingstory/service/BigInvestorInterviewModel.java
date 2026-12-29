package com.game.buildingstory.service;

import com.game.buildingstory.domain.BigInvestorInterview.FirstAnswer;
import com.game.buildingstory.domain.BigInvestorInterview.SecondAnswer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 큰손 인터뷰의 열기(p), 사람 수(c), 매도 한도 배수, 믿음(T) 변화, 주가 반영을 계산하는 순수 수학 모델.
 *
 * <p>다음 5일 변화량은 현재 사람 수·직전 방향·경과 날짜·신사업 성공 여부와 무관하게 기댓값이 0이다.</p>
 */
@Component
public class BigInvestorInterviewModel {
    public static final double DEFAULT_TRUST = 1.0;
    public static final double MIN_TRUST = 0.5;
    public static final double MAX_TRUST = 1.2;

    public static final double CONFIDENT_INITIAL_B = 0.08;
    public static final double CONFIDENT_BASE_A = 0.06;
    public static final double WATCH_INITIAL_B = 0.03;
    public static final double WATCH_BASE_A = 0.025;

    private static final double STEP_CAP = 0.16;
    private static final double FIRST_DUD_PROB = 0.20;
    private static final double DROP_PROB = 0.25;
    private static final double DROP_MIN = 0.25;
    private static final double DROP_MAX = 0.75;
    private static final double RISE_BASE = (DROP_PROB * ((DROP_MIN + DROP_MAX) / 2.0)) / (1.0 - DROP_PROB);
    private static final double RISE_MIN = 0.20;
    private static final double RISE_MAX = 1.80;

    private static final double CROWD_OFFSET = 0.02;
    private static final double CROWD_SPAN = 0.20;
    private static final double MAX_EXTRA_SELL_MULTIPLIER = 2.0;

    public static double clampTrust(double trust) {
        return Math.max(MIN_TRUST, Math.min(MAX_TRUST, trust));
    }

    /** 사람 수 비율 c = clamp((p + 0.02) / 0.20, 0, 1). */
    public double crowdRatio(double heat) {
        return Math.max(0.0, Math.min(1.0, (heat + CROWD_OFFSET) / CROWD_SPAN));
    }

    /** 진행 중인 종목의 매도 한도 배수 = 1 + 2c (1.0 ~ 3.0). */
    public double sellLimitMultiplier(double heat) {
        return 1.0 + MAX_EXTRA_SELL_MULTIPLIER * crowdRatio(heat);
    }

    /** 답변 뒤 첫 5일 갱신의 열기 p. */
    public double firstUpdateHeat(FirstAnswer answer, double trust, RandomGenerator rng) {
        if (answer == null || answer == FirstAnswer.DECLINED) {
            return 0.0;
        }
        double b = answer == FirstAnswer.CONFIDENT ? CONFIDENT_INITIAL_B : WATCH_INITIAL_B;
        double t = clampTrust(trust);
        if (rng.nextDouble() < FIRST_DUD_PROB) {
            return b * t * uniform(rng, -0.25, 0.15);
        }
        return b * t * uniform(rng, 0.50, 1.95);
    }

    /**
     * 이후 5일 갱신의 열기 p.
     *
     * <p>보통 갱신과 [그렇습니다] 모두 기댓값 변화가 정확히 0이며, [기대가 앞섰네요]만 다음 한 번 40% 식는다.</p>
     */
    public double nextUpdateHeat(
            double currentHeat,
            FirstAnswer firstAnswer,
            double trust,
            SecondAnswer pendingSecondAnswer,
            RandomGenerator rng
    ) {
        if (firstAnswer == null || firstAnswer == FirstAnswer.DECLINED) {
            return 0.0;
        }
        double a = firstAnswer == FirstAnswer.CONFIDENT ? CONFIDENT_BASE_A : WATCH_BASE_A;
        double t = clampTrust(trust);
        double s = Math.max(0.0, Math.min(currentHeat + a * t, STEP_CAP));
        if (pendingSecondAnswer == SecondAnswer.STILL_CONFIDENT) {
            return rng.nextBoolean() ? currentHeat + s * 0.5 : currentHeat - s * 0.5;
        }
        if (pendingSecondAnswer == SecondAnswer.GOT_AHEAD) {
            return currentHeat - s * 0.4;
        }
        if (rng.nextDouble() < DROP_PROB) {
            return currentHeat - s * uniform(rng, DROP_MIN, DROP_MAX);
        }
        return currentHeat + s * RISE_BASE * uniform(rng, RISE_MIN, RISE_MAX);
    }

    /** 결과 날 열기: 성공이면 +25%·max(p,0) 추가 유지, 실패면 양의 열기가 한 번에 사라진다. */
    public double resultDayHeat(double currentHeat, boolean success) {
        if (success) {
            return currentHeat + 0.25 * Math.max(currentHeat, 0.0);
        }
        return Math.min(currentHeat, 0.0);
    }

    /**
     * 결과 날 새 믿음(T)을 계산한다.
     * - 지켜보겠습니다: +0.10, 단 1.0까지만(이미 1.0 이상이면 변화 없음)
     * - 확신(두 번째 질문 없음 또는 그렇습니다) 성공: +0.15 / 기대가 앞섰네요 성공: +0.10
     * - 실패: -0.25 / -0.35 / -0.10, 답하지 않음: 0, 범위 0.5~1.2
     */
    public double nextTrust(double currentTrust, FirstAnswer first, SecondAnswer second, boolean success) {
        double clamped = clampTrust(currentTrust);
        if (first == null || first == FirstAnswer.DECLINED) {
            return clamped;
        }
        if (first == FirstAnswer.WATCH) {
            return clamped < DEFAULT_TRUST ? Math.min(DEFAULT_TRUST, clamped + 0.10) : clamped;
        }
        double delta;
        if (success) {
            delta = second == SecondAnswer.GOT_AHEAD ? 0.10 : 0.15;
        } else if (second == SecondAnswer.STILL_CONFIDENT) {
            delta = -0.35;
        } else if (second == SecondAnswer.GOT_AHEAD) {
            delta = -0.10;
        } else {
            delta = -0.25;
        }
        return clampTrust(clamped + delta);
    }

    /** 믿음 수치를 화면 표시용 1~5 단계로 변환한다(실제 숫자는 화면에 내보내지 않음). */
    public int trustLevel(double trust) {
        double clamped = clampTrust(trust);
        if (clamped < 0.70) return 1;
        if (clamped < 0.85) return 2;
        if (clamped < 1.05) return 3;
        if (clamped < 1.20) return 4;
        return 5;
    }

    /** 믿음 단계(1~5)에 대응하는 이름: 1~2 낮음, 3 보통, 4~5 높음. */
    public String trustLabel(int level) {
        if (level <= 2) return "낮음";
        if (level == 3) return "보통";
        return "높음";
    }

    /**
     * "성공을 확신합니다" 시작 시 결과 35일 전~20일 전 사이의 5일 갱신일 중 하나를 무작위로 고른다.
     * 사람이 줄었을 때가 아니라 처음부터 정해 둔 날에 물어 질문 자체가 힌트가 되지 않게 한다.
     */
    public Integer pickSecondQuestionDay(int lastMarketUpdateDay, int dueDay, int intervalDays, RandomGenerator rng) {
        List<Integer> candidates = new ArrayList<>();
        int step = Math.max(1, intervalDays);
        for (int day = lastMarketUpdateDay + step; day < dueDay; day += step) {
            int remaining = dueDay - day;
            if (remaining >= 20 && remaining <= 35) {
                candidates.add(day);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.get(rng.nextInt(candidates.size()));
    }

    /**
     * 기존 StockPriceModel 결과(15% 제한 후)에 exp(deltaP)를 따로 곱하고 고가·저가·변동 원인을 맞춘다.
     * 변동 원인 합계(기존 pathImpactBasisPoints + interviewImpactBasisPoints)가 실제 종가 변동과 일치한다.
     */
    public PriceAdjustment applyHeatToPrice(StockPriceModel.Result base, double deltaHeat) {
        if (Math.abs(deltaHeat) < 1e-12) {
            return new PriceAdjustment(
                    base.high(),
                    base.low(),
                    base.close(),
                    0,
                    base.pathImpactBasisPoints(),
                    base.totalChangePercent()
            );
        }
        long adjustedClose = Math.max(1L, Math.round(base.close() * Math.exp(deltaHeat)));
        long adjustedHigh = Math.max(base.high(), adjustedClose);
        long adjustedLow = Math.min(base.low(), adjustedClose);
        int totalPathBp = (int) Math.round((adjustedClose - base.open()) * 10_000.0 / base.open());
        int interviewBp = totalPathBp - base.pathImpactBasisPoints();
        double totalChangePercent = (adjustedClose - base.open()) * 100.0 / base.open();
        return new PriceAdjustment(
                adjustedHigh,
                adjustedLow,
                adjustedClose,
                interviewBp,
                totalPathBp,
                totalChangePercent
        );
    }

    private double uniform(RandomGenerator rng, double min, double max) {
        return min + (max - min) * rng.nextDouble();
    }

    public record PriceAdjustment(
            long high,
            long low,
            long close,
            int interviewImpactBasisPoints,
            int totalPathImpactBasisPoints,
            double totalChangePercent
    ) {
    }
}
