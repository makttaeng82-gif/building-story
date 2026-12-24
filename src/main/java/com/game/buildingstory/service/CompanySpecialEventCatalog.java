package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;

/**
 * 일반 뉴스 상한과 별도로 적용되는 초대형 이벤트.
 *
 * <p>독립 초대형 이벤트는 제품·사고 유형이며 기업당 2년에 한 번만 나온다.</p>
 */
@Component
public class CompanySpecialEventCatalog {
    static final int SHOCK_BASIS_POINTS = 1_400;

    public enum SpecialType {
        PRODUCT_BOOM("신제품 대호황"),
        DISASTER("대형 설비 사고");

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
                        definition.second() + " 회사는 추가 발표를 예고했다."),
                new StockCompanyNewsDefinition.StockNewsVariant(fullTitle + " …", definition.lead(),
                        definition.second() + " 후속 영향을 지켜봐야 한다는 의견도 나온다.")
        );
        return new StockCompanyNewsDefinition(
                spec.key() + "-special-" + type.name().toLowerCase(),
                spec.key(), spec.name(), spec.industry(), "초대형",
                definition.direction(), StockNewsCertainty.CONFIRMED, "회사 공시",
                definition.priceBasisPoints(), 1, 100, definition.effect(), variants
        );
    }

    private Definition definition(SpecialType type) {
        return switch (type) {
            case PRODUCT_BOOM -> new Definition("신제품 대호황", "신제품 초기 판매가 예상을 크게 웃돌고 있다.",
                    "주요 채널에서 재고가 빠르게 소진되고 있다고 밝혔다.",
                    StockNewsDirection.POSITIVE, SHOCK_BASIS_POINTS, new StockCompanyFinancialEffect(700, 0, 0, 0));
            case DISASTER -> new Definition("대형 설비 사고", "주요 생산설비에서 대형 사고가 발생했다.",
                    "인명 피해는 없었지만 가동 중단과 복구 비용이 불가피해 보인다.",
                    StockNewsDirection.NEGATIVE, SHOCK_BASIS_POINTS, new StockCompanyFinancialEffect(-400, 200, -250, 0));
        };
    }
}
