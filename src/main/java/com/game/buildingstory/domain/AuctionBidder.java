package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/**
 * 대화형 경매의 경쟁자 한 명이다.
 *
 * <p>자금력 유형과 상한은 플레이어에게 직접 공개하지 않는다. 상한은 라운드마다 오르는 현재가와
 * 비교해서만 드러나므로, 화면에는 상태 배지와 최근 대사만 내보낸다.</p>
 */
@Entity
public class AuctionBidder {
    public static final String TYPE_RICH = "RICH";
    public static final String TYPE_NORMAL = "NORMAL";
    public static final String TYPE_POOR = "POOR";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AuctionEvent auction;

    @Column(nullable = false, length = 24)
    private String bidderKey;

    @Column(nullable = false, length = 40)
    private String name;

    @Column(nullable = false, length = 12)
    private String type;

    private int ceilingRatePercent;
    private int aggressionPercent;
    private boolean overbidUsed;
    private boolean out;

    @Column(length = 200)
    private String lastLine;

    /** 화면 카드에 보여 주는 한 줄 소개다. 성격·직업 같은 분위기용 정보. */
    @Column(length = 40)
    private String persona;

    protected AuctionBidder() {
    }

    public AuctionBidder(AuctionEvent auction, String bidderKey, String name, String type,
                         int ceilingRatePercent, int aggressionPercent, String persona) {
        this.auction = auction;
        this.bidderKey = bidderKey;
        this.name = name;
        this.type = type;
        this.ceilingRatePercent = ceilingRatePercent;
        this.aggressionPercent = aggressionPercent;
        this.persona = persona;
    }

    public Long getId() {
        return id;
    }

    public AuctionEvent getAuction() {
        return auction;
    }

    public String getBidderKey() {
        return bidderKey;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public int getCeilingRatePercent() {
        return ceilingRatePercent;
    }

    public int getAggressionPercent() {
        return aggressionPercent;
    }

    public boolean isOverbidUsed() {
        return overbidUsed;
    }

    public boolean isOut() {
        return out;
    }

    public String getLastLine() {
        return lastLine;
    }

    public String getPersona() {
        return persona;
    }

    public void setLastLine(String lastLine) {
        this.lastLine = lastLine;
    }

    public boolean canRaiseAbove(int currentRate) {
        return !out && currentRate + aggressionPercent <= ceilingRatePercent;
    }

    public int nextRaiseRate(int currentRate) {
        return Math.min(ceilingRatePercent, currentRate + aggressionPercent);
    }

    public boolean canOverbid(int currentRate) {
        // 상한을 조금 넘겨 부르는 것은 "현재가를 이길 수 있을 때"만 허용한다.
        // 이 조건이 없으면 상한이 낮은 경쟁자가 현재가보다 낮은 값으로 입찰해 가격이 내려간다.
        return !out && !overbidUsed
                && currentRate >= ceilingRatePercent - 1
                && currentRate < ceilingRatePercent + 2;
    }

    public void useOverbid() {
        overbidUsed = true;
    }

    public void markOut() {
        out = true;
    }

    /** 상한 대비 현재가 구간으로 만든 상태 배지다. 상한 수치는 노출하지 않는다. */
    public String stateLabel(int currentRate) {
        if (out) {
            return "포기";
        }
        if (ceilingRatePercent <= 0) {
            return "관망";
        }
        long percentOfCeiling = currentRate * 100L / ceilingRatePercent;
        if (percentOfCeiling >= 98) {
            return "한계";
        }
        if (percentOfCeiling >= 85) {
            return "고민";
        }
        return "여유";
    }

    public String typeLabel() {
        return switch (type) {
            case TYPE_RICH -> "자금력 풍부";
            case TYPE_POOR -> "자금 부족";
            default -> "평범";
        };
    }
}
