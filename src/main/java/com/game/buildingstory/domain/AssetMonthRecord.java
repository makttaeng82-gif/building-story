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

/**
 * 매월 1일 정산 직후의 순자산과, 지난 1일 정산 직후부터 그때까지 순자산이 변한 원인.
 *
 * <p>원인을 모두 더하면 순자산 증감과 같다. 설명하지 못한 차이는 other에 남긴다.
 * 처음 남긴 기록은 앞선 기준일이 없어 compared가 false이고 원인은 모두 0이다.</p>
 */
@Entity
@Table(name = "asset_month_record", uniqueConstraints =
        @UniqueConstraint(name = "uk_asset_month_period", columnNames = {"player_id", "period_index"}))
public class AssetMonthRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(name = "period_index")
    private int periodIndex;
    private int elapsedDays;
    /** 이 번호까지의 기록은 이번 달에 셌다. 같은 날 뒤에 생긴 기록은 다음 달 몫이다. */
    private long lastRecordId;
    private long lastTradeId;

    private long netWorth;
    /** 건물 시세에서 대출 원금과 반환 보증금을 뺀 값. */
    private long buildingEquity;
    /** 보유 주식 시세에서 매입원가를 뺀 값. */
    private long stockUnrealized;

    private boolean compared;
    private long rent;
    private long buildingValue;
    private long stockProfit;
    private long companyDividend;
    private long otherIncome;
    private long upkeep;
    private long remodel;
    private long buildingCost;
    private long interest;
    private long living;
    private long companyOut;
    private long companyIn;
    private long other;

    /** 그달의 큰일 하나. "중요도|몇 월|문구" 모양이고 없으면 null이다. */
    @Column(length = 200)
    private String moment;

    protected AssetMonthRecord() {
    }

    public AssetMonthRecord(Player player, int periodIndex, long netWorth, long buildingEquity, long stockUnrealized,
                            long lastRecordId, long lastTradeId) {
        this.player = player;
        this.periodIndex = periodIndex;
        this.elapsedDays = player.getElapsedDays();
        this.netWorth = netWorth;
        this.buildingEquity = buildingEquity;
        this.stockUnrealized = stockUnrealized;
        this.lastRecordId = lastRecordId;
        this.lastTradeId = lastTradeId;
    }

    public void explain(AssetMonthRecord before, Causes causes, String moment) {
        this.compared = true;
        this.rent = causes.rent();
        this.buildingValue = causes.buildingValue();
        this.stockProfit = causes.stockProfit();
        this.companyDividend = causes.companyDividend();
        this.otherIncome = causes.otherIncome();
        this.upkeep = causes.upkeep();
        this.remodel = causes.remodel();
        this.buildingCost = causes.buildingCost();
        this.interest = causes.interest();
        this.living = causes.living();
        this.companyOut = causes.companyOut();
        this.companyIn = causes.companyIn();
        this.other = netWorth - before.netWorth - causes.sum();
        this.moment = moment;
    }

    /** 나간 돈은 음수다. */
    public record Causes(long rent, long buildingValue, long stockProfit, long companyDividend, long otherIncome,
                         long upkeep, long remodel, long buildingCost, long interest, long living, long companyOut, long companyIn) {
        long sum() {
            return rent + buildingValue + stockProfit + companyDividend + otherIncome
                    + upkeep + remodel + buildingCost + interest + living + companyOut + companyIn;
        }
    }

    /** 회사와 오간 돈을 뺀 한 달 손익. */
    public long result() {
        return rent + buildingValue + stockProfit + companyDividend + otherIncome
                + upkeep + remodel + buildingCost + interest + living + other;
    }

    public int getPeriodIndex() { return periodIndex; }
    public int getElapsedDays() { return elapsedDays; }
    public long getLastRecordId() { return lastRecordId; }
    public long getLastTradeId() { return lastTradeId; }
    public long getNetWorth() { return netWorth; }
    public long getBuildingEquity() { return buildingEquity; }
    public long getStockUnrealized() { return stockUnrealized; }
    public boolean isCompared() { return compared; }
    public long getRent() { return rent; }
    public long getBuildingValue() { return buildingValue; }
    public long getStockProfit() { return stockProfit; }
    public long getCompanyDividend() { return companyDividend; }
    public long getOtherIncome() { return otherIncome; }
    public long getUpkeep() { return upkeep; }
    public long getRemodel() { return remodel; }
    public long getBuildingCost() { return buildingCost; }
    public long getInterest() { return interest; }
    public long getLiving() { return living; }
    public long getCompanyOut() { return companyOut; }
    public long getCompanyIn() { return companyIn; }
    public long getOther() { return other; }
    public String getMoment() { return moment; }
}
