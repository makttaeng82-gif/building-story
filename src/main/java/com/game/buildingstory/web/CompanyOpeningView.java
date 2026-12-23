package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyHeadquartersTier;
import com.game.buildingstory.domain.CompanyOverseasRegion;
import com.game.buildingstory.domain.PlayerCompany;

/** 완공된 뒤 한 번만 보여 주는 사옥 장면. code는 보여 준 뒤 서버에 돌려줄 값이다. */
public record CompanyOpeningView(
        String code,
        String companyName,
        String name,
        int level,
        String imagePath,
        /* "클라우드 -4% · 업무효율 +5%"처럼 가운뎃점으로 나눈 효과 */
        String effects
) {
    static CompanyOpeningView of(PlayerCompany company) {
        String code = company.firstUnseenOpening();
        if (code == null) {
            return null;
        }
        String[] parts = code.split(":");
        int level = Integer.parseInt(parts[1]);
        if ("HQ".equals(parts[0])) {
            CompanyHeadquartersTier tier = CompanyHeadquartersTier.values()[level - 1];
            return new CompanyOpeningView(code, company.getCompanyName(), tier.getDisplayName(), level,
                    tier.getImagePath(), tier.getSummary());
        }
        CompanyOverseasRegion region = CompanyOverseasRegion.valueOf(parts[0]);
        return new CompanyOpeningView(code, company.getCompanyName(), region.getCityName(), level,
                region.getImagePath(), region.levelEffectSummary(level).replace("Lv.1 효과 + ", ""));
    }
}
