package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyNewsCategory;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 분기 실적을 기다리지 않고 바로 알려야 하는 회사의 큰일을 공시한다. 상장한 뒤에는 주가에도 이어진다. */
@Service
@Transactional
public class CompanyDisclosureService {
    private static final String SOURCE = "회사 공시";
    private static final int CONTRACT_MINIMUM_BASIS_POINTS = 20;
    private static final int CONTRACT_MAXIMUM_BASIS_POINTS = 200;

    private final CompanyNewsService newsService;
    private final MoneyText moneyText;

    public CompanyDisclosureService(CompanyNewsService newsService, MoneyText moneyText) {
        this.newsService = newsService;
        this.moneyText = moneyText;
    }

    public void contractWon(PlayerCompany company, CompanyCustomerContract contract) {
        if (contract.getContractType() == CompanyCustomerContractType.TRIAL) {
            return;
        }
        publish(company, "contract-won-" + contract.getId(), CompanyNewsCategory.ENTERPRISE_DEMAND,
                NpcCompanyListingService.withJosa(contract.getClientName(), "과 ", "와 ") + contract.getContractType().getDisplayName() + " 체결",
                "월 이용료는 " + moneyText.format(contract.getMonthlyFee()) + "으로 " + feeShareText(company, contract)
                        + " 구축을 마친 뒤부터 이용료가 들어온다.",
                contractBasisPoints(company, contract));
    }

    public void contractLost(PlayerCompany company, CompanyCustomerContract contract, String reason) {
        if (contract.getContractType() == CompanyCustomerContractType.TRIAL) {
            return;
        }
        publish(company, "contract-lost-" + contract.getId(), CompanyNewsCategory.ENTERPRISE_DEMAND,
                contract.getClientName() + " " + contract.getContractType().getDisplayName() + " 종료",
                reason + " 월 이용료는 " + moneyText.format(contract.getMonthlyFee()) + "이었고 "
                        + feeShareText(company, contract),
                -contractBasisPoints(company, contract) * 3 / 2);
    }

    public void promoted(PlayerCompany company, long recurringRevenue) {
        publish(company, "promoted-" + company.getGrowthStage().name(), CompanyNewsCategory.MARKET,
                company.getGrowthStage().getDisplayName() + "으로 도약",
                "매달 구독 매출 " + moneyText.format(recurringRevenue) + ", 유료 이용자 "
                        + String.format("%,d명", company.getPaidUsers()) + "으로 새 성장단계의 기준을 넘었다.",
                150);
    }

    public void suspended(PlayerCompany company) {
        long principal = company.getUnpaidBondPrincipalAmount();
        publish(company, "suspended-" + company.getPlayer().getElapsedDays(), CompanyNewsCategory.FINANCE,
                principal > 0 ? "회사채 상환 실패로 운영 중단" : "자금난으로 운영 중단",
                "법인 현금이 바닥나 " + moneyText.format(company.getUnpaidSettlementAmount()) + "을 지급하지 못했다."
                        + (principal > 0 ? " 이 가운데 " + moneyText.format(principal) + "은 만기가 된 회사채 원금이다." : "")
                        + " 진행하던 구축과 개발도 멈췄다.",
                -800);
    }

    public void resumed(PlayerCompany company, long contribution) {
        publish(company, "resumed-" + company.getPlayer().getElapsedDays(), CompanyNewsCategory.FINANCE,
                "대표이사 출자로 운영 재개",
                "대표이사가 " + moneyText.format(contribution) + "을 출자해 밀린 대금을 갚고 서비스를 다시 열었다.",
                300);
    }

    public void sharesCancelled(PlayerCompany company, long shares, long cost) {
        // 시장 유통 주식이 모자라면 고른 비율보다 적게 소각된다.
        double percent = shares * 100.0 / (company.getIssuedShares() + shares);
        publish(company, "buyback-" + company.getPlayer().getElapsedDays() + "-" + company.getIssuedShares(),
                CompanyNewsCategory.FINANCE,
                String.format("자사주 %.1f%% 매입·소각", percent),
                String.format("시장에서 %,d주를 ", shares) + moneyText.format(cost) + "에 사들여 없앴다.",
                Math.max(1, (int) Math.round(percent * 30)));
    }

    public void ownerSharesSold(PlayerCompany company, long shares, int percent, long price) {
        publish(company, "owner-sale-" + company.getPlayer().getElapsedDays() + "-" + company.getPlayerShares(),
                CompanyNewsCategory.FINANCE,
                "대표이사 지분 " + percent + "% 매각",
                String.format("대표이사가 %,d주를 주당 %,d원에 팔았다. 남은 지분은 %.1f%%다.",
                        shares, price, company.getPlayerOwnershipPercent()),
                -percent * 30);
    }

    /** 구독 매출에 견준 이용료 크기가 곧 주가에 주는 크기다. 10%짜리 계약이면 1%다. */
    private int contractBasisPoints(PlayerCompany company, CompanyCustomerContract contract) {
        return Math.clamp(Math.round(feeSharePercent(company, contract) * 10),
                CONTRACT_MINIMUM_BASIS_POINTS, CONTRACT_MAXIMUM_BASIS_POINTS);
    }

    private double feeSharePercent(PlayerCompany company, CompanyCustomerContract contract) {
        return contract.getMonthlyFee() * 100.0 / Math.max(1, company.getMonthlyRecurringRevenue());
    }

    private String feeShareText(PlayerCompany company, CompanyCustomerContract contract) {
        return String.format("월 구독 매출의 %.1f%%에 해당한다.", feeSharePercent(company, contract));
    }

    private void publish(PlayerCompany company, String key, CompanyNewsCategory category, String title, String body,
                         int signedBasisPoints) {
        newsService.recordCustomCompanyNews(company, key, category, company.getCompanyName() + ", " + title, body, SOURCE,
                signedBasisPoints > 0 ? StockNewsDirection.POSITIVE : StockNewsDirection.NEGATIVE, signedBasisPoints);
    }
}
