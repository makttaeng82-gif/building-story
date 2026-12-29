package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Arrays;
import java.util.List;

/**
 * 상장기업 신사업·증설(EXPAND) 발표에 대한 주요 주주(1% 이상) 인터뷰 한 건.
 *
 * <p>진행 중에는 신사업 성공 여부를 저장하지 않는다. 결과 날(FINISHED)에만 실제 성공 여부를 기록한다.</p>
 */
@Entity
@Table(
        name = "big_investor_interview",
        uniqueConstraints = @UniqueConstraint(name = "uk_interview_player_decision", columnNames = {"player_id", "decision_id"}),
        indexes = {
                @Index(name = "idx_interview_player_status", columnList = "player_id, status"),
                @Index(name = "idx_interview_player_stock", columnList = "player_id, stock_key, id")
        }
)
public class BigInvestorInterview {
    public enum Status {
        ASKING_FIRST,
        ACTIVE,
        DECLINED,
        FINISHED
    }

    public enum FirstAnswer {
        CONFIDENT,
        WATCH,
        DECLINED
    }

    public enum SecondAnswer {
        STILL_CONFIDENT,
        GOT_AHEAD
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(name = "decision_id", nullable = false)
    private Long decisionId;

    @Column(name = "stock_key", nullable = false, length = 40)
    private String stockKey;

    @Column(nullable = false, length = 80)
    private String stockName;

    @Column(nullable = false, length = 120)
    private String decisionTitle;

    private int decisionDueDay;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Status status;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private FirstAnswer firstAnswer;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private SecondAnswer secondAnswer;

    private int askedDay;
    private Integer firstAnsweredDay;
    private Integer secondQuestionDay;
    private Integer secondAskedDay;
    private Integer secondAnsweredDay;
    private boolean secondEffectApplied;
    private Integer finishedDay;

    private double trustAtStart;
    private double currentHeat;
    private double previousHeat;
    private int updatesApplied;

    private long startOwnedQuantity;
    private long startAveragePrice;
    private long peakPrice;
    /** 발표일(finishedDay) 종가. 기사가 이후 주가 변동에 따라 바뀌지 않도록 고정한다. */
    private Long finishedPrice;

    private long boughtQuantity;
    private long boughtCost;
    private long soldQuantity;
    private long soldProceeds;
    private int sellCount;
    private Integer firstSellDay;
    private long lastSellPrice;

    @Column(length = 400)
    private String sellDaysCsv;

    /** 결과 날(FINISHED)에만 설정된다. 진행 중에는 항상 null이다. */
    private Boolean resultSuccess;

    /** 완료 시점의 믿음 단계(1~5). 이후 인터뷰가 진행돼도 과거 기사가 바뀌지 않도록 저장한다. */
    private Integer trustLevelBefore;
    private Integer trustLevelAfter;

    private boolean articleDismissed;

    protected BigInvestorInterview() {
    }

    public BigInvestorInterview(
            Player player,
            Long decisionId,
            String stockKey,
            String stockName,
            String decisionTitle,
            int decisionDueDay,
            int askedDay,
            double trustAtStart,
            long startOwnedQuantity,
            long startAveragePrice,
            long currentPrice
    ) {
        this.player = player;
        this.decisionId = decisionId;
        this.stockKey = stockKey;
        this.stockName = stockName;
        this.decisionTitle = decisionTitle;
        this.decisionDueDay = decisionDueDay;
        this.status = Status.ASKING_FIRST;
        this.askedDay = askedDay;
        this.trustAtStart = trustAtStart;
        this.currentHeat = 0.0;
        this.previousHeat = 0.0;
        this.updatesApplied = 0;
        this.startOwnedQuantity = Math.max(0L, startOwnedQuantity);
        this.startAveragePrice = Math.max(0L, startAveragePrice);
        this.peakPrice = Math.max(1L, currentPrice);
        this.boughtQuantity = 0L;
        this.boughtCost = 0L;
        this.soldQuantity = 0L;
        this.soldProceeds = 0L;
        this.sellCount = 0;
        this.lastSellPrice = 0L;
        this.sellDaysCsv = "";
    }

    public void answerFirst(
            FirstAnswer answer,
            int answeredDay,
            Integer scheduledSecondQuestionDay,
            double trust,
            long ownedQuantity,
            long averagePrice,
            long currentPrice
    ) {
        if (this.status != Status.ASKING_FIRST) {
            return;
        }
        this.firstAnswer = answer;
        this.firstAnsweredDay = answeredDay;
        if (answer == FirstAnswer.DECLINED) {
            this.status = Status.DECLINED;
            this.finishedDay = answeredDay;
            return;
        }
        this.status = Status.ACTIVE;
        this.trustAtStart = trust;
        this.secondQuestionDay = scheduledSecondQuestionDay;
        this.startOwnedQuantity = Math.max(0L, ownedQuantity);
        this.startAveragePrice = Math.max(0L, averagePrice);
        this.peakPrice = Math.max(1L, currentPrice);
    }

    public void declineByTimeout(int today) {
        if (this.status != Status.ASKING_FIRST) {
            return;
        }
        this.firstAnswer = FirstAnswer.DECLINED;
        this.status = Status.DECLINED;
        this.finishedDay = today;
    }

    public void openSecondQuestion(int today) {
        if (this.status == Status.ACTIVE
                && this.firstAnswer == FirstAnswer.CONFIDENT
                && this.secondAskedDay == null
                && this.secondAnswer == null) {
            this.secondAskedDay = today;
        }
    }

    public void answerSecond(SecondAnswer answer, int today) {
        if (this.status != Status.ACTIVE
                || this.firstAnswer != FirstAnswer.CONFIDENT
                || this.secondAskedDay == null
                || this.secondAnswer != null) {
            return;
        }
        this.secondAnswer = answer;
        this.secondAnsweredDay = today;
    }

    public boolean hasPendingSecondEffect() {
        return this.secondAnswer != null && !this.secondEffectApplied;
    }

    public void recordHeatUpdate(double nextHeat, boolean consumedSecondEffect) {
        this.previousHeat = this.currentHeat;
        this.currentHeat = nextHeat;
        this.updatesApplied++;
        if (consumedSecondEffect) {
            this.secondEffectApplied = true;
        }
    }

    public void recordObservedPrice(long price) {
        if (price > this.peakPrice) {
            this.peakPrice = price;
        }
    }

    public void recordFinishedPrice(long price) {
        if (this.status == Status.FINISHED && price > 0L) {
            this.finishedPrice = price;
            recordObservedPrice(price);
        }
    }

    public void recordBuy(long quantity, long totalCost) {
        if (this.status != Status.ACTIVE || quantity <= 0L) {
            return;
        }
        this.boughtQuantity = Math.addExact(this.boughtQuantity, quantity);
        this.boughtCost = Math.addExact(this.boughtCost, Math.max(0L, totalCost));
    }

    public void recordSale(int today, long quantity, long netProceeds, long averagePrice) {
        if (this.status != Status.ACTIVE || quantity <= 0L) {
            return;
        }
        this.soldQuantity = Math.addExact(this.soldQuantity, quantity);
        this.soldProceeds = Math.addExact(this.soldProceeds, Math.max(0L, netProceeds));
        this.sellCount++;
        if (this.firstSellDay == null) {
            this.firstSellDay = today;
        }
        this.lastSellPrice = Math.max(0L, averagePrice);
        String dayToken = Integer.toString(today);
        if (this.sellDaysCsv == null || this.sellDaysCsv.isBlank()) {
            this.sellDaysCsv = dayToken;
        } else if (!sellDays().contains(today)) {
            String candidate = this.sellDaysCsv + "," + dayToken;
            if (candidate.length() <= 400) {
                this.sellDaysCsv = candidate;
            }
        }
    }

    public void finish(int today, double finalHeat, boolean success) {
        this.previousHeat = this.currentHeat;
        this.currentHeat = finalHeat;
        this.finishedDay = today;
        this.resultSuccess = success;
        this.status = Status.FINISHED;
    }

    public void recordTrustLevels(int beforeLevel, int afterLevel) {
        this.trustLevelBefore = Math.clamp(beforeLevel, 1, 5);
        this.trustLevelAfter = Math.clamp(afterLevel, 1, 5);
    }

    public void dismissArticle() {
        this.articleDismissed = true;
    }

    public List<Integer> sellDays() {
        if (sellDaysCsv == null || sellDaysCsv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(sellDaysCsv.split(","))
                .filter(s -> !s.isBlank())
                .map(Integer::parseInt)
                .toList();
    }

    public boolean isAwaitingFirstAnswer() {
        return status == Status.ASKING_FIRST;
    }

    public boolean isAwaitingSecondAnswer() {
        return status == Status.ACTIVE
                && firstAnswer == FirstAnswer.CONFIDENT
                && secondAskedDay != null
                && secondAnswer == null;
    }

    /** 두 번째 질문도 물어본 날부터 timeoutDays일(10일) 동안만 답할 수 있다. */
    public boolean isAwaitingSecondAnswer(int today, int timeoutDays) {
        return isAwaitingSecondAnswer() && today < secondAskedDay + timeoutDays;
    }

    public int firstAnswerRemainingDays(int today, int timeoutDays) {
        return isAwaitingFirstAnswer() ? Math.max(0, (askedDay + timeoutDays) - today) : 0;
    }

    public int secondAnswerRemainingDays(int today, int timeoutDays) {
        return isAwaitingSecondAnswer(today, timeoutDays) ? Math.max(0, (secondAskedDay + timeoutDays) - today) : 0;
    }

    public boolean isRunning() {
        return status == Status.ASKING_FIRST || status == Status.ACTIVE;
    }

    public Long getId() { return id; }
    public Player getPlayer() { return player; }
    public Long getDecisionId() { return decisionId; }
    public String getStockKey() { return stockKey; }
    public String getStockName() { return stockName; }
    public String getDecisionTitle() { return decisionTitle; }
    public int getDecisionDueDay() { return decisionDueDay; }
    public Status getStatus() { return status; }
    public FirstAnswer getFirstAnswer() { return firstAnswer; }
    public SecondAnswer getSecondAnswer() { return secondAnswer; }
    public int getAskedDay() { return askedDay; }
    public Integer getFirstAnsweredDay() { return firstAnsweredDay; }
    public Integer getSecondQuestionDay() { return secondQuestionDay; }
    public Integer getSecondAskedDay() { return secondAskedDay; }
    public Integer getSecondAnsweredDay() { return secondAnsweredDay; }
    public boolean isSecondEffectApplied() { return secondEffectApplied; }
    public Integer getFinishedDay() { return finishedDay; }
    public double getTrustAtStart() { return trustAtStart; }
    public double getCurrentHeat() { return currentHeat; }
    public double getPreviousHeat() { return previousHeat; }
    public int getUpdatesApplied() { return updatesApplied; }
    public long getStartOwnedQuantity() { return startOwnedQuantity; }
    public long getStartAveragePrice() { return startAveragePrice; }
    public long getPeakPrice() { return peakPrice; }
    public Long getFinishedPrice() { return finishedPrice; }
    public long getBoughtQuantity() { return boughtQuantity; }
    public long getBoughtCost() { return boughtCost; }
    public long getSoldQuantity() { return soldQuantity; }
    public long getSoldProceeds() { return soldProceeds; }
    public int getSellCount() { return sellCount; }
    public Integer getFirstSellDay() { return firstSellDay; }
    public long getLastSellPrice() { return lastSellPrice; }
    public Boolean getResultSuccess() { return resultSuccess; }
    public Integer getTrustLevelBefore() { return trustLevelBefore; }
    public Integer getTrustLevelAfter() { return trustLevelAfter; }
    public boolean isArticleDismissed() { return articleDismissed; }
}
