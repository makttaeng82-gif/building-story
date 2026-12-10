package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalDateTime;

@Entity
public class AuctionEvent {
    /*
     * 플레이어에게 열린 경매 한 건이다.
     *
     * 일반 매물과 달리 제한 시간이 있고, 입찰 성공/실패 결과를 화면에 보여줘야 하므로
     * status와 endsAt을 함께 저장한다.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    private String city;
    private String typeName;
    private String name;
    private Integer buildingSlot;
    private long marketPrice;
    private long monthlyRent;
    private Integer tradeCooldownDays;
    private LocalDateTime createdAt;
    /** 경매가 열린 게임 일차. 기록 화면에 날짜를 표시하기 위해 저장한다. */
    private Integer createdElapsedDay;
    private Integer selectedRate;
    private Integer successChance;
    private Boolean successful;
    private String resultMessage;

    @Enumerated(EnumType.STRING)
    private AuctionStatus status;

    /*
     * 대화형 경매 상태다. round가 null이면 예전 3버튼 경매이므로 기존 화면과 계산을 그대로 쓴다.
     */
    private Integer round;
    private Integer currentRatePercent;
    private String topBidderKey;
    private Boolean participationFeePaid;
    private Integer consecutivePasses;
    private Boolean playerOut;

    @Column(length = 8000)
    private String dialogueLog;

    /** 낙찰 후 서명 대기 여부. 상태 값을 늘리지 않으려고 플래그로 둔다. */
    private Boolean signingPending;

    protected AuctionEvent() {
    }

    public AuctionEvent(Player player, BuildingOffer offer) {
        this.player = player;
        this.city = offer.getCity();
        this.typeName = offer.getTypeName();
        this.name = offer.getName();
        this.buildingSlot = offer.getBuildingSlot();
        this.marketPrice = offer.getMarketPrice();
        this.monthlyRent = offer.getMonthlyRent();
        this.tradeCooldownDays = offer.getTradeCooldownDays();
        this.createdAt = LocalDateTime.now();
        this.createdElapsedDay = player.getElapsedDays();
        this.status = AuctionStatus.ACTIVE;
    }

    public AuctionEvent(Player player, String city, String typeName, String name, long marketPrice, long monthlyRent, int tradeCooldownDays) {
        this(player, city, null, typeName, name, marketPrice, monthlyRent, tradeCooldownDays);
    }

    public AuctionEvent(Player player, String city, Integer buildingSlot, String typeName, String name, long marketPrice, long monthlyRent, int tradeCooldownDays) {
        this.player = player;
        this.city = city;
        this.buildingSlot = buildingSlot;
        this.typeName = typeName;
        this.name = name;
        this.marketPrice = marketPrice;
        this.monthlyRent = monthlyRent;
        this.tradeCooldownDays = tradeCooldownDays;
        this.createdAt = LocalDateTime.now();
        this.createdElapsedDay = player.getElapsedDays();
        this.status = AuctionStatus.ACTIVE;
    }

    public Integer getCreatedElapsedDay() {
        return createdElapsedDay;
    }

    public Long getId() {
        return id;
    }

    public Player getPlayer() {
        return player;
    }

    public String getCity() {
        return city;
    }

    public String getTypeName() {
        return typeName;
    }

    public String getName() {
        return name;
    }

    public Integer getBuildingSlot() {
        return buildingSlot;
    }

    public boolean isGovernmentSupportEligible() {
        return isGovernmentSupportEligible(player);
    }

    public boolean isGovernmentSupportEligible(Player supportPlayer) {
        return false;
    }

    public int governmentSupportPercent() {
        return governmentSupportPercent(player);
    }

    public int governmentSupportPercent(Player supportPlayer) {
        return 0;
    }

    public long effectiveBidPrice(int rate) {
        return effectiveBidPrice(rate, player);
    }

    public long effectiveBidPrice(int rate, Player supportPlayer) {
        return bidPrice(rate);
    }

    public long getMarketPrice() {
        return marketPrice;
    }

    public long getMonthlyRent() {
        return monthlyRent;
    }

    public int getTradeCooldownDays() {
        return tradeCooldownDays == null ? 15 : tradeCooldownDays;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public int getSelectedRate() {
        return selectedRate == null ? 0 : selectedRate;
    }

    public int getSuccessChance() {
        return successChance == null ? 0 : successChance;
    }

    public boolean isSuccessful() {
        return Boolean.TRUE.equals(successful);
    }

    public String getResultMessage() {
        return resultMessage;
    }

    public AuctionStatus getStatus() {
        return status;
    }

    public long bidPrice(int rate) {
        return marketPrice * rate / 100;
    }

    public long totalPurchasePrice(int rate) {
        return totalPurchasePrice(rate, player);
    }

    public long totalPurchasePrice(int rate, Player supportPlayer) {
        long price = effectiveBidPrice(rate, supportPlayer);
        return price + EconomyBalanceRules.purchaseFee(price);
    }

    public long remainingSeconds() {
        if (createdAt == null) {
            return 0;
        }
        long elapsed = java.time.Duration.between(createdAt, LocalDateTime.now()).toSeconds();
        return Math.max(0, 20 - elapsed);
    }

    public void resolve(int selectedRate, int successChance, boolean successful, String resultMessage) {
        this.selectedRate = selectedRate;
        this.successChance = successChance;
        this.successful = successful;
        this.resultMessage = resultMessage;
        this.signingPending = false;
        this.status = AuctionStatus.RESULT;
    }

    /** 낙찰가만 확정하고 서명을 기다린다. 서명 전에는 대금도 건물도 넘어가지 않는다. */
    public void beginSigning(int rate) {
        this.selectedRate = rate;
        this.successChance = 0;
        this.signingPending = true;
    }

    public boolean isSigningPending() {
        return Boolean.TRUE.equals(signingPending);
    }

    public boolean isDialogueAuction() {
        return round != null;
    }

    /** 대화형 경매를 시작 상태로 만든다. 시작가는 시장가 대비 퍼센트다. */
    public void beginDialogue(int startRatePercent) {
        this.round = 1;
        this.currentRatePercent = startRatePercent;
        this.topBidderKey = null;
        this.participationFeePaid = false;
        this.consecutivePasses = 0;
        this.playerOut = false;
        this.dialogueLog = "";
    }

    public int getRound() {
        return round == null ? 0 : round;
    }

    public void nextRound() {
        this.round = getRound() + 1;
    }

    public int getCurrentRatePercent() {
        return currentRatePercent == null ? 0 : currentRatePercent;
    }

    public String getTopBidderKey() {
        return topBidderKey;
    }

    public boolean isPlayerTop() {
        return "player".equals(topBidderKey);
    }

    public void raiseTo(int rate, String bidderKey) {
        this.currentRatePercent = rate;
        this.topBidderKey = bidderKey;
    }

    public boolean isParticipationFeePaid() {
        return Boolean.TRUE.equals(participationFeePaid);
    }

    public void markParticipationFeePaid() {
        this.participationFeePaid = true;
    }

    public boolean isPlayerOut() {
        return Boolean.TRUE.equals(playerOut);
    }

    public void markPlayerOut() {
        this.playerOut = true;
        this.consecutivePasses = 0;
    }

    public int getConsecutivePasses() {
        return consecutivePasses == null ? 0 : consecutivePasses;
    }

    public void recordPass() {
        this.consecutivePasses = getConsecutivePasses() + 1;
    }

    public void resetPasses() {
        this.consecutivePasses = 0;
    }

    public void appendDialogue(String line) {
        if (line == null || line.isBlank()) {
            return;
        }
        String current = dialogueLog == null ? "" : dialogueLog;
        this.dialogueLog = current.isBlank() ? line : current + "\n" + line;
    }

    public List<String> dialogueLines() {
        if (dialogueLog == null || dialogueLog.isBlank()) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        for (String line : dialogueLog.split("\n")) {
            if (!line.isBlank()) {
                lines.add(line);
            }
        }
        return lines;
    }

    public void complete() {
        this.status = AuctionStatus.COMPLETED;
    }
}
