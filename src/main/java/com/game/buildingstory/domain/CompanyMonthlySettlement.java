package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** 한 번 확정된 플레이어 기업의 월 손익과 현금 변화를 보존한다. */
@Entity
@Table(name = "company_monthly_settlement", uniqueConstraints =
        @UniqueConstraint(name = "uk_company_monthly_period", columnNames = {"company_id", "period_index"}))
public class CompanyMonthlySettlement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PlayerCompany company;

    private int periodIndex;
    private int gameYear;
    private int gameMonth;
    private long subscriptionRevenue;
    private Long projectRevenue;
    private Long contractRevenue;
    private long payrollCost;
    private long cloudCost;
    private long developmentCost;
    private long marketingCost;
    private Long platformCost;
    private Long projectCost;
    private Long contractCost;
    private Long incidentCost;
    private Long globalBranchCost;
    private long operatingProfit;
    private long corporateTax;
    private Long financingCost;
    private Long debtPrincipalPayment;
    private long netIncome;
    private long openingCash;
    private long closingCash;
    private long unpaidAmount;
    // 아래 값은 정산 비교 기능을 넣기 전의 기록에는 없다.
    private Long paidUsers;
    private Long wantedUsers;
    private Long usableCapacity;
    private Long decisionUsers;
    private Long settlementStartTxId;
    private Long settlementEndTxId;
    private Long postMonthlyCash;
    @Column(length = 2000)
    private String changeNotes;

    protected CompanyMonthlySettlement() {
    }

    public CompanyMonthlySettlement(
            PlayerCompany company,
            int periodIndex,
            int gameYear,
            int gameMonth,
            long subscriptionRevenue,
            long projectRevenue,
            long contractRevenue,
            long payrollCost,
            long cloudCost,
            long developmentCost,
            long marketingCost,
            long platformCost,
            long projectCost,
            long contractCost,
            long incidentCost,
            long operatingProfit,
            long corporateTax,
            long netIncome,
            long openingCash,
            long closingCash,
            long unpaidAmount
    ) {
        this(company, periodIndex, gameYear, gameMonth, subscriptionRevenue, projectRevenue,
                contractRevenue, payrollCost, cloudCost, developmentCost, marketingCost,
                platformCost, projectCost, contractCost, incidentCost, operatingProfit, corporateTax,
                0, 0, netIncome, openingCash, closingCash, unpaidAmount);
    }

    public CompanyMonthlySettlement(
            PlayerCompany company,
            int periodIndex,
            int gameYear,
            int gameMonth,
            long subscriptionRevenue,
            long projectRevenue,
            long contractRevenue,
            long payrollCost,
            long cloudCost,
            long developmentCost,
            long marketingCost,
            long platformCost,
            long projectCost,
            long contractCost,
            long incidentCost,
            long operatingProfit,
            long corporateTax,
            long financingCost,
            long debtPrincipalPayment,
            long netIncome,
            long openingCash,
            long closingCash,
            long unpaidAmount
    ) {
        this.company = company;
        this.periodIndex = periodIndex;
        this.gameYear = gameYear;
        this.gameMonth = gameMonth;
        this.subscriptionRevenue = subscriptionRevenue;
        this.projectRevenue = projectRevenue;
        this.contractRevenue = contractRevenue;
        this.payrollCost = payrollCost;
        this.cloudCost = cloudCost;
        this.developmentCost = developmentCost;
        this.marketingCost = marketingCost;
        this.platformCost = platformCost;
        this.projectCost = projectCost;
        this.contractCost = contractCost;
        this.incidentCost = incidentCost;
        this.operatingProfit = operatingProfit;
        this.corporateTax = corporateTax;
        this.financingCost = financingCost;
        this.debtPrincipalPayment = debtPrincipalPayment;
        this.netIncome = netIncome;
        this.openingCash = openingCash;
        this.closingCash = closingCash;
        this.unpaidAmount = unpaidAmount;
    }

    public Long getId() { return id; }
    public PlayerCompany getCompany() { return company; }
    public int getPeriodIndex() { return periodIndex; }
    public int getGameYear() { return gameYear; }
    public int getGameMonth() { return gameMonth; }
    public long getSubscriptionRevenue() { return subscriptionRevenue; }
    public long getProjectRevenue() { return projectRevenue == null ? 0 : projectRevenue; }
    public long getContractRevenue() { return contractRevenue == null ? 0 : contractRevenue; }
    public long getTotalRevenue() {
        return Math.addExact(Math.addExact(subscriptionRevenue, getProjectRevenue()), getContractRevenue());
    }
    public long getPayrollCost() { return payrollCost; }
    public long getCloudCost() { return cloudCost; }
    public long getDevelopmentCost() { return developmentCost; }
    public long getMarketingCost() { return marketingCost; }
    public long getPlatformCost() { return platformCost == null ? 0 : platformCost; }
    public long getProjectCost() { return projectCost == null ? 0 : projectCost; }
    public long getContractCost() { return contractCost == null ? 0 : contractCost; }
    public long getIncidentCost() { return incidentCost == null ? 0 : incidentCost; }
    public long getGlobalBranchCost() { return globalBranchCost == null ? 0 : globalBranchCost; }
    public void recordGlobalBranchCost(long amount) { this.globalBranchCost = Math.max(0L, amount); }
    public long getOperatingProfit() { return operatingProfit; }
    public long getCorporateTax() { return corporateTax; }
    public long getFinancingCost() { return financingCost == null ? 0 : financingCost; }
    public long getDebtPrincipalPayment() {
        return debtPrincipalPayment == null ? 0 : debtPrincipalPayment;
    }
    public long getNetIncome() { return netIncome; }
    public long getOpeningCash() { return openingCash; }
    public long getClosingCash() { return closingCash; }
    public long getUnpaidAmount() { return unpaidAmount; }
    public Long getPaidUsers() { return paidUsers; }
    public Long getWantedUsers() { return wantedUsers; }
    public Long getUsableCapacity() { return usableCapacity; }
    /** 처리한도를 바꾼 결정 덕분에 더 받은 이용자. 시장 변화는 넣지 않는다. */
    public long getDecisionUsers() { return decisionUsers == null ? 0 : decisionUsers; }
    public Long getSettlementStartTxId() { return settlementStartTxId; }
    public Long getSettlementEndTxId() { return settlementEndTxId; }
    public Long getPostMonthlyCash() { return postMonthlyCash; }

    public void recordLedgerTxRange(long startExclusiveId, long endInclusiveId, long postMonthlyCash) {
        this.settlementStartTxId = startExclusiveId;
        this.settlementEndTxId = endInclusiveId;
        this.postMonthlyCash = postMonthlyCash;
    }

    public void recordUsers(long paidUsers, long wantedUsers, long usableCapacity, long decisionUsers) {
        this.paidUsers = paidUsers;
        this.wantedUsers = wantedUsers;
        this.usableCapacity = usableCapacity;
        this.decisionUsers = decisionUsers;
    }

    public void recordChanges(List<Change> changes) {
        changeNotes = changes.stream().map(change -> change.state() + "\t" + change.label() + "\t" + change.detail())
                .collect(Collectors.joining("\n"));
    }

    public List<Change> getChanges() {
        if (changeNotes == null || changeNotes.isBlank()) {
            return List.of();
        }
        return Arrays.stream(changeNotes.split("\n")).map(line -> line.split("\t", -1))
                .map(part -> new Change(ChangeState.valueOf(part[0]), part[1], part[2])).toList();
    }

    /** APPLIED는 이번 정산에 반영됨, READY는 다음 정산부터 쓸 준비가 됨, AUTO는 내 결정이 아닌 변화다. */
    public enum ChangeState { APPLIED, READY, AUTO }

    public record Change(ChangeState state, String label, String detail) {}
}
