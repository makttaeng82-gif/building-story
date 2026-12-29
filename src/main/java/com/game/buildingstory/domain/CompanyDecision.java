package com.game.buildingstory.domain;

import com.game.buildingstory.service.CompanyDecisionType;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 상장기업이 스스로 내린 경영 결정 한 건.
 *
 * <p>기사는 보관 기간이 지나면 지워지므로, 무엇을 왜 했고 숫자가 어떻게 바뀌었는지를 여기에 남긴다.
 * 성공 여부는 결정할 때 회사 사정으로 정해 두고 끝날 때까지 화면에 보여주지 않는다.</p>
 */
@Entity
@Table(name = "company_decision", indexes =
        @Index(name = "idx_company_decision_player_stock", columnList = "player_id, stock_key, announced_day"))
public class CompanyDecision {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @Column(nullable = false, length = 40)
    private String stockKey;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private CompanyDecisionType type;

    @Column(nullable = false, length = 80)
    private String title;

    @Column(nullable = false, length = 80)
    private String reason;

    @Column(nullable = false, length = 200)
    private String goal;

    /** 결정한 날과 끝난 날에 실제로 바뀐 숫자. */
    @Column(nullable = false, length = 300)
    private String changes;

    @Column(length = 200)
    private String result;

    private int announcedDay;
    private int dueDay;
    private Integer finishedDay;
    private boolean success;
    // 결론이 났을 때와 나지 않았을 때 평균을 맞추도록, 발표한 날 이미 움직인 폭을 기억한다.
    private int openingImpactBasisPoints;
    private boolean inFeed;

    /** EXPAND 발표 시점의 판단 근거 3종(nullable: 옛 결정은 null). */
    private Integer clueSurpriseBasisPoints;
    private Integer clueExpansionDebtPercent;
    private Integer clueProductGrowthBasisPoints;

    protected CompanyDecision() {
    }

    public CompanyDecision(Player player, String stockKey, CompanyDecisionType type, String title, String reason,
                           String goal, String changes, int dueDay, boolean success, int openingImpactBasisPoints,
                           boolean inFeed) {
        this.player = player;
        this.stockKey = stockKey;
        this.type = type;
        this.title = title;
        this.reason = reason;
        this.goal = goal;
        this.changes = changes;
        this.announcedDay = player.getElapsedDays();
        this.dueDay = dueDay;
        this.success = success;
        this.openingImpactBasisPoints = openingImpactBasisPoints;
        this.inFeed = inFeed;
    }

    public void finish(int day, String result, String resultChanges) {
        this.finishedDay = day;
        this.result = result;
        if (!resultChanges.isEmpty()) {
            this.changes = changes.isEmpty() ? resultChanges : changes + " · " + resultChanges;
        }
    }

    public void recordExpansionClues(int recentSurpriseBasisPoints, int expansionDebtPercent, int productGrowthBasisPoints) {
        this.clueSurpriseBasisPoints = recentSurpriseBasisPoints;
        this.clueExpansionDebtPercent = expansionDebtPercent;
        this.clueProductGrowthBasisPoints = productGrowthBasisPoints;
    }

    public boolean hasExpansionClues() {
        return clueSurpriseBasisPoints != null
                && clueExpansionDebtPercent != null
                && clueProductGrowthBasisPoints != null;
    }

    public Long getId() { return id; }
    public String getStockKey() { return stockKey; }
    public CompanyDecisionType getType() { return type; }
    public String getTitle() { return title; }
    public String getReason() { return reason; }
    public String getGoal() { return goal; }
    public String getChanges() { return changes; }
    public String getResult() { return result; }
    public int getAnnouncedDay() { return announcedDay; }
    public int getDueDay() { return dueDay; }
    public Integer getFinishedDay() { return finishedDay; }
    public boolean isActive() { return finishedDay == null; }
    public boolean isSuccess() { return success; }
    public int getOpeningImpactBasisPoints() { return openingImpactBasisPoints; }
    public boolean isInFeed() { return inFeed; }
    public Integer getClueSurpriseBasisPoints() { return clueSurpriseBasisPoints; }
    public Integer getClueExpansionDebtPercent() { return clueExpansionDebtPercent; }
    public Integer getClueProductGrowthBasisPoints() { return clueProductGrowthBasisPoints; }
}
