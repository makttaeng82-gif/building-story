package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;

/** 수주·운영위험·오너리스크 사건을 3단계 기사로 만든다. */
@Component
public class CompanyEventChainCatalog {
    static final String KEY_MARK = "-chain-";
    static final int FULL_IMPACT_REFRESHES = 3;
    private static final int STAGE_BASIS_POINTS = 200;
    private static final StockCompanyFinancialEffect CONTRACT_EFFECT = new StockCompanyFinancialEffect(450, 0, 0, 0);
    private static final StockCompanyFinancialEffect HALT_EFFECT = new StockCompanyFinancialEffect(-180, 90, 0, 0);
    private static final StockCompanyFinancialEffect OWNER_EFFECT = new StockCompanyFinancialEffect(-180, 90, -120, 0);

    public enum ChainType {
        CONTRACT("수주", 60),
        OPERATIONS("운영위험", 55),
        OWNER("오너리스크", 60);

        private final String label;
        private final int confirmationChancePercent;

        ChainType(String label, int confirmationChancePercent) {
            this.label = label;
            this.confirmationChancePercent = confirmationChancePercent;
        }

        /** 첫 보도가 사실로 확인될 확률. */
        public int confirmationChancePercent() {
            return confirmationChancePercent;
        }

        public String label() {
            return label;
        }
    }

    public record Stage(
            String title,
            String lead,
            String second,
            StockNewsDirection direction,
            StockNewsCertainty certainty,
            int priceBasisPoints,
            int delayDays,
            StockCompanyFinancialEffect effect
    ) {
    }

    /** 점검설은 가동 중단뿐 아니라 대형 사고로 번질 가능성까지 담는다. 전체 폭 평균에 해당한다. */
    static final int DISASTER_AFTER_INSPECTION_CHANCE_PERCENT = 35;
    private static final int DISASTER_AWARE_BASIS_POINTS =
            -(STAGE_BASIS_POINTS * FULL_IMPACT_REFRESHES * (100 - DISASTER_AFTER_INSPECTION_CHANCE_PERCENT)
                    + CompanySpecialEventCatalog.SHOCK_BASIS_POINTS * DISASTER_AFTER_INSPECTION_CHANCE_PERCENT)
                    / 100 / FULL_IMPACT_REFRESHES;
    private static final StockCompanyFinancialEffect NONE = new StockCompanyFinancialEffect(0, 0, 0, 0);

    public ChainType randomType(Random random) {
        ChainType[] types = ChainType.values();
        return types[random.nextInt(types.length)];
    }

    public Stage stage(ChainType type, int stage, boolean positive) {
        return switch (type) {
            case CONTRACT -> switch (stage) {
                case 1 -> new Stage("공급 계약 협의설", "대형 고객과 공급 계약을 협의 중이라는 소식이 나왔다.",
                        "확정 전이라 규모와 시점은 공개되지 않았다.",
                        StockNewsDirection.POSITIVE, StockNewsCertainty.OUTLOOK, STAGE_BASIS_POINTS, 5, CONTRACT_EFFECT);
                case 2 -> new Stage("공급 계약 확정", "공급 계약을 확정했다고 공시했다.",
                        "계약 규모는 다음 분기 매출에 반영될 예정이다.",
                        StockNewsDirection.POSITIVE, StockNewsCertainty.CONFIRMED, STAGE_BASIS_POINTS, 10,
                        CONTRACT_EFFECT);
                default -> positive
                        ? new Stage("납품 일정 순항", "초기 납품이 예정대로 진행되고 있다고 밝혔다.",
                        "후속 물량 협의도 이어지고 있다.", StockNewsDirection.POSITIVE,
                        StockNewsCertainty.CONFIRMED, 70, 5, NONE)
                        : new Stage("납품 일정 차질", "초기 납품 일정이 조정되고 있다고 밝혔다.",
                        "고객사 요청에 따른 일정 변경이라는 설명이다.", StockNewsDirection.NEGATIVE,
                        StockNewsCertainty.CONFIRMED, -70, 5, NONE);
            };
            case OPERATIONS -> switch (stage) {
                case 1 -> new Stage("현장 점검설", "주요 생산시설 점검에 들어갔다는 제보가 나왔다.",
                        "회사는 정기 점검이며 가동에는 문제가 없다고 설명했다.",
                        StockNewsDirection.NEGATIVE, StockNewsCertainty.OUTLOOK, DISASTER_AWARE_BASIS_POINTS, 5, HALT_EFFECT);
                case 2 -> new Stage("일부 라인 가동 중단", "일부 생산라인의 가동을 중단했다고 공시했다.",
                        "안전 점검과 설비 보수 때문이라고 밝혔다.",
                        StockNewsDirection.NEGATIVE, StockNewsCertainty.CONFIRMED, -STAGE_BASIS_POINTS, 10,
                        HALT_EFFECT);
                default -> positive
                        ? new Stage("가동 정상화", "점검을 마치고 생산라인 가동을 재개했다.",
                        "공급 일정은 예정대로 유지된다고 밝혔다.", StockNewsDirection.POSITIVE,
                        StockNewsCertainty.CONFIRMED, 70, 5, NONE)
                        : new Stage("복구 비용 확대", "설비 보수 범위가 늘어 복구 비용이 증가하고 있다.",
                        "가동 재개 시점은 아직 정해지지 않았다.", StockNewsDirection.NEGATIVE,
                        StockNewsCertainty.CONFIRMED, -70, 5, NONE);
            };
            case OWNER -> switch (stage) {
                case 1 -> new Stage("오너 관련 의혹", "오너와 관련된 의혹이 제기됐다.",
                        "회사는 확인 중이며 사실관계를 파악하고 있다고 밝혔다.",
                        StockNewsDirection.NEGATIVE, StockNewsCertainty.OUTLOOK, -STAGE_BASIS_POINTS, 5, OWNER_EFFECT);
                case 2 -> new Stage("의혹 확인", "제기된 의혹이 확인됐다고 공시했다.",
                        "회사는 재발 방지 대책을 마련하겠다고 밝혔다.",
                        StockNewsDirection.NEGATIVE, StockNewsCertainty.CONFIRMED, -STAGE_BASIS_POINTS, 10,
                        OWNER_EFFECT);
                default -> positive
                        ? new Stage("해명 자료 공개", "의혹과 관련한 해명 자료를 공개했다.",
                        "의혹을 제기한 쪽은 아직 답하지 않았다.", StockNewsDirection.POSITIVE,
                        StockNewsCertainty.CONFIRMED, 80, 5, NONE)
                        : new Stage("소송 확대", "관련 소송이 확대되고 있다는 보도가 나왔다.",
                        "회사는 법적 대응을 준비하고 있다고 밝혔다.", StockNewsDirection.NEGATIVE,
                        StockNewsCertainty.CONFIRMED, -80, 5, NONE);
            };
        };
    }

    public StockCompanyNewsDefinition definition(
            StockSpec spec, ChainType type, int stage, boolean positive
    ) {
        return definition(spec, type, stage(type, stage, positive), stage,
                "-" + stage + (stage == 3 ? (positive ? "-up" : "-down") : ""));
    }

    /** 첫 보도가 사실이 아니었던 결론. 사건은 여기서 끝난다. */
    public StockCompanyNewsDefinition cancelledDefinition(StockSpec spec, ChainType type) {
        Stage cancelled = switch (type) {
            case CONTRACT -> new Stage("공급 계약 협의 결렬", "공급 조건에 합의하지 못해 협의를 끝냈다고 공시했다.",
                    "다른 고객과의 거래에는 변화가 없다고 덧붙였다.",
                    StockNewsDirection.NEGATIVE, StockNewsCertainty.CONFIRMED, 0, 0, NONE);
            case OPERATIONS -> new Stage("점검 결과 이상 없음", "생산시설 점검에서 문제가 발견되지 않았다고 공시했다.",
                    "가동은 중단 없이 이어지고 있다.",
                    StockNewsDirection.POSITIVE, StockNewsCertainty.CONFIRMED, 0, 0, NONE);
            case OWNER -> new Stage("의혹 사실무근", "외부 조사에서 오너 관련 의혹의 근거가 확인되지 않았다고 공시했다.",
                    "조사 결과 전문은 회사 누리집에 공개됐다.",
                    StockNewsDirection.POSITIVE, StockNewsCertainty.CONFIRMED, 0, 0, NONE);
        };
        return definition(spec, type, cancelled, 2, "-2-cancelled");
    }

    private StockCompanyNewsDefinition definition(
            StockSpec spec, ChainType type, Stage stageDefinition, int stage, String suffixTail
    ) {
        String suffix = type.name().toLowerCase() + suffixTail;
        String key = spec.key() + KEY_MARK + suffix;
        String fullTitle = spec.name() + ", " + stageDefinition.title();
        var plain = new StockCompanyNewsDefinition.StockNewsVariant(
                fullTitle, stageDefinition.lead(), stageDefinition.second());
        var breaking = new StockCompanyNewsDefinition.StockNewsVariant(
                "속보 · " + fullTitle, stageDefinition.lead(), stageDefinition.second());
        var variants = List.of(plain, breaking, plain);
        return new StockCompanyNewsDefinition(
                key, spec.key(), spec.name(), spec.industry(), type.label(),
                stageDefinition.direction(), stageDefinition.certainty(),
                stage == 1 ? "업계 관계자" : "회사 공시",
                stageDefinition.priceBasisPoints(), FULL_IMPACT_REFRESHES,
                stage == 1 ? type.confirmationChancePercent() : 100,
                stageDefinition.effect(), variants
        );
    }
}
