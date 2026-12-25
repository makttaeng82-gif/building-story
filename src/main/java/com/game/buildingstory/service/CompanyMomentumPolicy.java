package com.game.buildingstory.service;

import java.util.random.RandomGenerator;

/**
 * 회사의 기세(호황 1, 보통 0, 부진 -1)가 바뀌는 규칙과 그 효과를 정한다.
 *
 * <p>기세는 실적과 제품 같은 원인이 있을 때만 시작한다. 새 원인이 없으면 두 분기 이상, 길어도 네 분기 이어진다.
 * 원인의 방향이 기세의 방향을 정하지는 않는다. 좋은 소식 뒤에 늘 호황이 오면 소식만 보고 사는 것이 정답이 된다.
 * 어느 쪽으로 갈지는 회사 사정(제품 성장세와 빚)이 조금 기울인다.</p>
 */
final class CompanyMomentumPolicy {
    private static final int MIN_QUARTERS = 2;
    private static final int MAX_QUARTERS = 4;
    private static final int KEEP_CHANCE_PERCENT = 45;
    private static final int UPTURN_GROWTH_BASIS_POINTS = 2_600;
    private static final int DOWNTURN_GROWTH_BASIS_POINTS = -2_000;

    private CompanyMomentumPolicy() {
    }

    /** 분기 실적이 나온 뒤의 기세. quarters는 지금 기세로 지낸 분기 수, upturnPercent는 새 기세가 호황일 확률이다. */
    static int afterEarnings(int current, int quarters, int surpriseBasisPoints, int productGrowthBasisPoints,
                             int upturnPercent, RandomGenerator random) {
        double cause = Math.max(-1.5, Math.min(1.5, surpriseBasisPoints / 700.0))
                + productGrowthBasisPoints / 850.0 + random.nextGaussian() * 0.45;
        int next = current;
        if (Math.abs(cause) > 0.65) {
            next = random.nextInt(100) < upturnPercent ? 1 : -1;
        } else if (current != 0 && quarters >= MIN_QUARTERS && random.nextInt(100) >= KEEP_CHANCE_PERCENT) {
            next = 0;
        }
        return next != 0 && next == current && quarters >= MAX_QUARTERS ? 0 : next;
    }

    /** 같은 폭으로 오르내리면 곱셈이라 조금씩 줄어든다. 길게 보면 성장하도록 호황 쪽을 더 크게 잡는다. */
    static int annualGrowthBasisPoints(int momentum) {
        return momentum > 0 ? UPTURN_GROWTH_BASIS_POINTS : momentum < 0 ? DOWNTURN_GROWTH_BASIS_POINTS : 0;
    }

    /** 5일봉 하나를 미는 힘(%). */
    static double driftPercent(int momentum, StockRiskType riskType) {
        return momentum * switch (riskType) {
            case SAFE -> 0.40;
            case NORMAL -> 0.50;
            case AGGRESSIVE -> 0.65;
        };
    }

    /** 호황이나 부진일 때는 평소보다 더 출렁인다. */
    static double volatilityPercent(int momentum, StockRiskType riskType, double baseVolatilityPercent) {
        double scale = switch (riskType) {
            case SAFE -> 1.3;
            case NORMAL -> 0.95;
            case AGGRESSIVE -> 0.72;
        };
        return baseVolatilityPercent * scale * (momentum == 0 ? 0.92 : 1.12);
    }
}
