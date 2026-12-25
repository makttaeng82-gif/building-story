package com.game.buildingstory.web;

import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.service.CompanyIpoOverview;

/** 상장 직후 한 번 보여 주는 상장식 장면. */
public record CompanyListingSceneView(String companyName, long offerPrice, long proceeds, long marketValue,
                                      double ownershipBefore, double ownershipAfter) {
    static CompanyListingSceneView of(PlayerCompany company, CompanyIpoOverview listing) {
        return new CompanyListingSceneView(company.getCompanyName(), listing.confirmedOfferPrice(), listing.confirmedProceeds(),
                listing.confirmedOfferPrice() * company.getIssuedShares(),
                company.getPlayerShares() * 100.0 / (company.getIssuedShares() - listing.confirmedNewShares()),
                company.getPlayerOwnershipPercent());
    }
}
