package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;

/**
 * 일반 뉴스 상한(4%)과 별도로 적용되는 초대형 이벤트.
 *
 * <p>기업당 2년에 한 번만 나오며, 가격 충격은 최대 10%다. 어닝 시즌에는 어닝 유형이,
 * 그 외에는 제품·사고·오너리스크 유형이 선택된다.</p>
 */
@Component
public class CompanySpecialEventCatalog {
    public enum SpecialType {
        EARNINGS_UP("어닝 서프라이즈"),
        EARNINGS_DOWN("어닝 쇼크"),
        PRODUCT_BOOM("신제품 대호황"),
        DISASTER("대형 설비 사고"),
        OWNER_CRISIS("초대형 오너리스크");

        private final String label;

        SpecialType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private record Definition(
            String title,
            String lead,
            String second,
            StockNewsDirection direction,
            int priceBasisPoints,
            StockCompanyFinancialEffect effect
    ) {
    }

    public StockCompanyNewsDefinition definition(StockSpec spec, SpecialType type, Random random) {
        Definition definition = definition(type);
        String fullTitle = spec.name() + ", " + definition.title();
        List<StockCompanyNewsDefinition.StockNewsVariant> variants = List.of(
                new StockCompanyNewsDefinition.StockNewsVariant(fullTitle, definition.lead(), definition.second()),
                new StockCompanyNewsDefinition.StockNewsVariant("속보 · " + fullTitle, definition.lead(),
                        definition.second() + " 시장 참가자들이 즉시 반응하고 있다."),
                new StockCompanyNewsDefinition.StockNewsVariant(fullTitle + " …", definition.lead(),
                        definition.second() + " 후속 영향을 지켜봐야 한다는 의견도 나온다.")
        );
        return new StockCompanyNewsDefinition(
                spec.key() + "-special-" + type.name().toLowerCase(),
                spec.key(), spec.name(), spec.industry(), "초대형",
                definition.direction(), StockNewsCertainty.CONFIRMED, "회사 공시",
                definition.priceBasisPoints(), 3, 100, definition.effect(), variants
        );
    }

    private Definition definition(SpecialType type) {
        return switch (type) {
            case EARNINGS_UP -> new Definition("어닝 서프라이즈", "분기 순이익이 시장 예상을 크게 웃돌았다.",
                    "일회성 요인을 제외해도 이익 개선 폭이 컸다고 밝혔다.",
                    StockNewsDirection.POSITIVE, 800, new StockCompanyFinancialEffect(600, 0, 300, 0));
            case EARNINGS_DOWN -> new Definition("어닝 쇼크", "분기 순이익이 시장 예상을 크게 밑돌았다.",
                    "원가 상승과 일회성 비용이 겹쳤다고 설명했다.",
                    StockNewsDirection.NEGATIVE, -850, new StockCompanyFinancialEffect(-500, 200, -300, 0));
            case PRODUCT_BOOM -> new Definition("신제품 대호황", "신제품 초기 판매가 예상을 크게 웃돌고 있다.",
                    "주요 채널에서 재고가 빠르게 소진되고 있다고 밝혔다.",
                    StockNewsDirection.POSITIVE, 700, new StockCompanyFinancialEffect(700, 0, 0, 0));
            case DISASTER -> new Definition("대형 설비 사고", "주요 생산설비에서 대형 사고가 발생했다.",
                    "인명 피해는 없었지만 가동 중단과 복구 비용이 불가피해 보인다.",
                    StockNewsDirection.NEGATIVE, -800, new StockCompanyFinancialEffect(-400, 200, -250, 0));
            case OWNER_CRISIS -> new Definition("초대형 오너리스크", "오너 관련 의혹이 사실로 확인되며 파장이 커지고 있다.",
                    "검찰 수사와 거래처 이탈 가능성이 함께 거론되고 있다.",
                    StockNewsDirection.NEGATIVE, -900, new StockCompanyFinancialEffect(-300, 150, -200, 0));
        };
    }
}
