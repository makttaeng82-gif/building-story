package com.game.buildingstory.domain;

import com.game.buildingstory.service.StockIndustryNewsDefinition;
import com.game.buildingstory.service.StockCompanyNewsDefinition;
import com.game.buildingstory.service.StockCompanyFinancialEffect;
import com.game.buildingstory.service.StockCompanyNewsOutcome;
import com.game.buildingstory.service.StockMarketNewsDefinition;
import com.game.buildingstory.service.StockNewsCertainty;
import com.game.buildingstory.service.StockNewsCategory;
import com.game.buildingstory.service.StockNewsDirection;
import jakarta.persistence.Entity;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 플레이어의 게임 시간에 실제 발행된 주식 뉴스를 보관한다.
 * 카탈로그 문구를 매번 다시 조립하지 않고 발행 시점의 제목과 본문을 저장하므로,
 * 새로고침하거나 나중에 과거 기사를 열어도 내용이 바뀌지 않는다.
 */
@Entity
@Table(name = "stock_news_article", indexes = {
        @Index(name = "idx_stock_news_player_pub", columnList = "player_id, published_elapsed_days DESC, id DESC"),
        @Index(name = "idx_stock_news_player_resolved", columnList = "player_id, resolved, resolution_elapsed_days")
})
public class StockNewsArticle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    private String eventKey;
    private String eventFamily;
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(32)")
    private StockNewsCategory category;
    private String industry;
    private String stockKey;
    private String companyName;
    @Enumerated(EnumType.STRING)
    private StockNewsDirection direction;
    @Enumerated(EnumType.STRING)
    private StockNewsCertainty certainty;
    private String source;
    private String title;
    @Lob
    private String firstParagraph;
    @Lob
    private String secondParagraph;
    private int publishedMonth;
    private int publishedDay;
    private int publishedElapsedDays;
    private Integer dividendUpdateElapsedDay;
    private Long dividendPriceAdjustment;
    private Integer firstPriceAppliedElapsedDay;
    private int priceImpactBasisPoints;
    // 일반 상한(4%)과 별도로 계산하는 초대형 이벤트 표시. 기존 행은 null이다.
    private Boolean specialEvent;
    // 시장 뉴스에는 올리지 않고 종목 상세와 차트에만 보여주는 기사.
    private Boolean detailOnly;
    private int financialImpactBasisPoints;
    private Integer appliedCompanyOperatingExpenseBasisPoints;
    private Integer appliedCompanyCashBasisPoints;
    private Integer appliedCompanyDebtBasisPoints;
    private Long appliedCompanyCashChange;
    private Long appliedCompanyDebtChange;
    private int remainingPriceRefreshes;
    private Integer resolutionElapsedDays;
    private Integer industryCostPeriod;
    private Integer industryCostBasisPoints;
    private Boolean industryOperatingCost;
    private Boolean resolved = false;
    private Long parentArticleId;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 32)
    private StockCompanyNewsOutcome companyOutcome;
    private Boolean readByPlayer = false;
    // 기사 맨 위의 요약표. 한 줄에 항목 하나이고 이름과 값은 탭으로 나눈다.
    @Column(length = 1000)
    private String summaryFacts;
    // 본문에 실은 근거. 결론 기사에서 어느 것이 맞았는지 알려줄 때 쓴다.
    @Column(length = 1000)
    private String evidencePoints;
    // 기사를 낼 때 정해 둔 결과. 화면에는 내보내지 않는다.
    private Boolean plannedToHappen;

    protected StockNewsArticle() {
    }

    public StockNewsArticle(
            Player player,
            StockIndustryNewsDefinition definition,
            StockIndustryNewsDefinition.StockNewsVariant variant,
            int resolutionElapsedDays
    ) {
        this.player = player;
        this.eventKey = definition.key();
        this.eventFamily = definition.family();
        this.category = StockNewsCategory.INDUSTRY;
        this.industry = definition.industry();
        this.direction = definition.direction();
        this.certainty = definition.certainty();
        this.source = definition.source();
        this.title = variant.title();
        this.firstParagraph = variant.firstParagraph();
        this.secondParagraph = variant.secondParagraph();
        this.publishedMonth = player.getMonth();
        this.publishedDay = player.getDay();
        this.publishedElapsedDays = player.getElapsedDays();
        this.priceImpactBasisPoints = definition.openingImpactBasisPoints();
        this.financialImpactBasisPoints = definition.direction().signed(definition.financialImpactBasisPoints());
        this.remainingPriceRefreshes = 1;
        this.resolutionElapsedDays = definition.certainty() == StockNewsCertainty.CONFIRMED
                ? null : resolutionElapsedDays;
        this.resolved = definition.certainty() == StockNewsCertainty.CONFIRMED;
    }

    public StockNewsArticle(
            Player player,
            StockCompanyNewsDefinition definition,
            StockCompanyNewsDefinition.StockNewsVariant variant,
            int resolutionElapsedDays
    ) {
        this.player = player;
        this.eventKey = definition.key();
        this.eventFamily = definition.family();
        this.category = StockNewsCategory.COMPANY;
        this.industry = definition.industry();
        this.stockKey = definition.stockKey();
        this.companyName = definition.companyName();
        this.direction = definition.direction();
        this.certainty = definition.certainty();
        this.source = definition.source();
        this.title = variant.title();
        this.firstParagraph = variant.firstParagraph();
        this.secondParagraph = variant.secondParagraph();
        this.publishedMonth = player.getMonth();
        this.publishedDay = player.getDay();
        this.publishedElapsedDays = player.getElapsedDays();
        this.priceImpactBasisPoints = definition.openingImpactBasisPoints();
        this.financialImpactBasisPoints = definition.financialEffect().revenueImpactBasisPoints();
        this.remainingPriceRefreshes = 1;
        this.resolutionElapsedDays = definition.certainty() == StockNewsCertainty.CONFIRMED
                ? null : resolutionElapsedDays;
        this.resolved = definition.certainty() == StockNewsCertainty.CONFIRMED;
    }

    public StockNewsArticle(
            Player player,
            StockMarketNewsDefinition definition,
            StockMarketNewsDefinition.StockNewsVariant variant,
            int resolutionElapsedDays
    ) {
        this.player = player;
        this.eventKey = definition.key();
        this.eventFamily = definition.family();
        this.category = StockNewsCategory.MARKET;
        this.direction = definition.direction();
        this.certainty = definition.certainty();
        this.source = definition.source();
        this.title = variant.title();
        this.firstParagraph = variant.firstParagraph();
        this.secondParagraph = variant.secondParagraph();
        this.publishedMonth = player.getMonth();
        this.publishedDay = player.getDay();
        this.publishedElapsedDays = player.getElapsedDays();
        this.priceImpactBasisPoints = definition.openingImpactBasisPoints();
        this.financialImpactBasisPoints = 0;
        this.remainingPriceRefreshes = 1;
        this.resolutionElapsedDays = definition.certainty() == StockNewsCertainty.CONFIRMED
                ? null : resolutionElapsedDays;
        this.resolved = definition.certainty() == StockNewsCertainty.CONFIRMED;
    }

    /** 실제 플레이어 기업 운영에서 확정된 사건을 상장기업 뉴스로 발행한다. */
    public StockNewsArticle(
            Player player,
            String eventKey,
            String eventFamily,
            String industry,
            String stockKey,
            String companyName,
            StockNewsDirection direction,
            String source,
            String title,
            String firstParagraph,
            String secondParagraph,
            int signedPriceImpactBasisPoints,
            int durationRefreshes
    ) {
        this.player = player;
        this.eventKey = eventKey;
        this.eventFamily = eventFamily;
        this.category = StockNewsCategory.COMPANY;
        this.industry = industry;
        this.stockKey = stockKey;
        this.companyName = companyName;
        this.direction = direction;
        this.certainty = StockNewsCertainty.CONFIRMED;
        this.source = source;
        this.title = title;
        this.firstParagraph = firstParagraph;
        this.secondParagraph = secondParagraph;
        this.publishedMonth = player.getMonth();
        this.publishedDay = player.getDay();
        this.publishedElapsedDays = player.getElapsedDays();
        this.priceImpactBasisPoints = signedPriceImpactBasisPoints * Math.max(0, durationRefreshes);
        this.financialImpactBasisPoints = 0;
        this.remainingPriceRefreshes = durationRefreshes > 0 ? 1 : 0;
        this.resolved = true;
    }

    /** 거래 전 후보 단계부터 노출되는 신규상장 전용 기사를 만든다. */
    public static StockNewsArticle ipo(
            Player player,
            String eventKey,
            String industry,
            String stockKey,
            String companyName,
            StockNewsDirection direction,
            String source,
            String title,
            String firstParagraph,
            String secondParagraph
    ) {
        StockNewsArticle article = new StockNewsArticle();
        article.player = player;
        article.eventKey = eventKey;
        article.eventFamily = "npc_ipo:" + stockKey;
        article.category = StockNewsCategory.IPO;
        article.industry = industry;
        article.stockKey = stockKey;
        article.companyName = companyName;
        article.direction = direction;
        article.certainty = StockNewsCertainty.CONFIRMED;
        article.source = source;
        article.title = title;
        article.firstParagraph = firstParagraph;
        article.secondParagraph = secondParagraph;
        article.publishedMonth = player.getMonth();
        article.publishedDay = player.getDay();
        article.publishedElapsedDays = player.getElapsedDays();
        article.priceImpactBasisPoints = 0;
        article.financialImpactBasisPoints = 0;
        article.remainingPriceRefreshes = 0;
        article.resolved = true;
        return article;
    }

    private StockNewsArticle(
            Player player,
            StockNewsArticle original,
            boolean confirmed,
            int priceImpactBasisPoints,
            int financialImpactBasisPoints,
            String title,
            String firstParagraph,
            String secondParagraph
    ) {
        this.player = player;
        this.eventKey = original.eventKey + (confirmed ? ":confirmed" : ":denied");
        this.eventFamily = original.eventFamily;
        this.category = original.getCategory();
        this.industry = original.industry;
        this.stockKey = original.stockKey;
        this.companyName = original.companyName;
        this.direction = confirmed ? original.direction : opposite(original.direction);
        this.certainty = StockNewsCertainty.CONFIRMED;
        this.source = confirmed ? "공식 발표" : "관계기관 확인";
        this.title = title;
        this.firstParagraph = firstParagraph;
        this.secondParagraph = secondParagraph;
        this.publishedMonth = player.getMonth();
        this.publishedDay = player.getDay();
        this.publishedElapsedDays = player.getElapsedDays();
        this.priceImpactBasisPoints = priceImpactBasisPoints;
        this.financialImpactBasisPoints = financialImpactBasisPoints;
        this.remainingPriceRefreshes = 1;
        this.resolved = true;
        this.parentArticleId = original.id;
    }

    /** 결론 기사. 처음 기사에서 이미 움직인 만큼을 뺀 나머지만 주가에 반영한다. */
    public static StockNewsArticle followUp(Player player, StockNewsArticle original, boolean confirmed,
                                            int fullImpactBasisPoints) {
        original.endPriceImpact();
        int priceImpact = (confirmed ? fullImpactBasisPoints : 0) - original.priceImpactBasisPoints;
        String target = switch (original.getCategory()) {
            case MARKET -> "전체 시장";
            case INDUSTRY -> original.industry + " 업종";
            case COMPANY, IPO -> original.companyName;
        };
        if (confirmed) {
            return new StockNewsArticle(
                    player, original, true,
                    priceImpact,
                    original.financialImpactBasisPoints,
                    "[확정] " + original.title,
                    "시장 안팎에서 거론되던 " + target + " 관련 관측이 공식 발표와 공시를 통해 사실로 최종 확인됐다.",
                    "실제 영향의 크기는 다음 실적에서 드러난다."
            );
        }
        return new StockNewsArticle(
                player, original, false, priceImpact, 0,
                "[사실무근] " + original.title,
                "최근 " + target + " 주가를 흔들었던 관련 소문은 관계기관·기업 측 확인 결과 뚜렷한 근거가 없는 해프닝으로 판명됐다.",
                "처음 보도 때 주가에 반영됐던 기대나 우려는 되돌려졌다."
        );
    }

    public void scheduleIndustryCostReview(int period, String forecastText) {
        industryCostPeriod = period;
        secondParagraph = forecastText;
    }

    public static StockNewsArticle industryCostFollowUp(Player player, StockNewsArticle original, boolean confirmed,
                                                       int priceImpact, int costBasisPoints, String title, String text) {
        var article = new StockNewsArticle(player, original, confirmed, priceImpact, 0, title, text, "");
        article.industryCostPeriod = original.industryCostPeriod;
        article.industryCostBasisPoints = confirmed ? costBasisPoints : null;
        article.direction = priceImpact > 0 ? StockNewsDirection.POSITIVE
                : priceImpact < 0 ? StockNewsDirection.NEGATIVE : StockNewsDirection.NEUTRAL;
        if (priceImpact == 0) article.endPriceImpact();
        return article;
    }

    public Integer getIndustryCostPeriod() { return industryCostPeriod; }
    public Integer getIndustryCostBasisPoints() { return industryCostBasisPoints; }
    public boolean isIndustryOperatingCost() { return Boolean.TRUE.equals(industryOperatingCost); }

    public void scheduleConfirmedIndustryCost(int period, int basisPoints, boolean operatingCost) {
        industryCostPeriod = period;
        industryCostBasisPoints = basisPoints;
        industryOperatingCost = operatingCost;
    }

    public static StockNewsArticle confirmedCompanyFollowUp(
            Player player, StockNewsArticle original, int priceImpactBasisPoints, int revenueImpactBasisPoints,
            String title, String firstParagraph, String secondParagraph
    ) {
        original.endPriceImpact();
        return new StockNewsArticle(player, original, true, priceImpactBasisPoints, revenueImpactBasisPoints,
                title, firstParagraph, secondParagraph);
    }

    public static StockNewsArticle companyOutcomeFollowUp(
            Player player, StockNewsArticle original, StockCompanyNewsOutcome outcome, int priceImpactBasisPoints
    ) {
        int impact = priceImpactBasisPoints;
        var article = new StockNewsArticle(player, original, true, impact,
                outcome.financialEffect().revenueImpactBasisPoints(),
                original.companyName + " · " + outcome.label(), outcome.reportText(), "");
        article.companyOutcome = outcome;
        article.direction = impact > 0 ? StockNewsDirection.POSITIVE
                : impact < 0 ? StockNewsDirection.NEGATIVE : StockNewsDirection.NEUTRAL;
        if (impact == 0) article.endPriceImpact();
        if (outcome == StockCompanyNewsOutcome.SEVERE_INCIDENT) {
            article.resolutionElapsedDays = player.getElapsedDays() + 15;
            article.resolved = false;
        }
        return article;
    }

    public StockCompanyNewsOutcome getCompanyOutcome() { return companyOutcome; }

    /** 결론이 나지 않은 기사에 회사 입장, 엇갈리는 근거, 요약표와 숨겨 둔 결과를 붙인다. */
    public void attachEvidence(String stance, String clueText, String facts, String points, boolean willHappen) {
        firstParagraph = firstParagraph + " " + stance;
        secondParagraph = clueText;
        summaryFacts = facts;
        evidencePoints = points;
        plannedToHappen = willHappen;
    }

    /** 결론 기사의 제목과 첫 문장을 사건에 맞는 말로 바꾼다. */
    public void retell(String newTitle, String newLead) {
        title = newTitle;
        firstParagraph = newLead;
    }

    public void showFacts(String facts) { summaryFacts = facts; }

    public void addClosingLine(String text) {
        secondParagraph = secondParagraph == null || secondParagraph.isBlank() ? text : secondParagraph + " " + text;
    }

    public void concludeOn(int elapsedDay) { resolutionElapsedDays = elapsedDay; }

    public String getSummaryFacts() { return summaryFacts; }
    public String getEvidencePoints() { return evidencePoints; }
    public Boolean getPlannedToHappen() { return plannedToHappen; }

    public void recordAppliedCompanyEffect(com.game.buildingstory.service.ListedCompanyFinancialService.AppliedCompanyNews applied) {
        if (applied == null) return;
        var effect = applied.effect();
        financialImpactBasisPoints = effect.revenueImpactBasisPoints();
        appliedCompanyOperatingExpenseBasisPoints = effect.operatingExpenseImpactBasisPoints();
        appliedCompanyCashBasisPoints = effect.immediateCashImpactBasisPoints();
        appliedCompanyDebtBasisPoints = effect.debtFinancingBasisPoints();
        appliedCompanyCashChange = applied.cashChange();
        appliedCompanyDebtChange = applied.debtChange();
    }

    public Long getAppliedCompanyCashChange() { return appliedCompanyCashChange; }
    public Long getAppliedCompanyDebtChange() { return appliedCompanyDebtChange; }

    public StockCompanyFinancialEffect appliedCompanyEffect() {
        return appliedCompanyOperatingExpenseBasisPoints == null ? null : new StockCompanyFinancialEffect(
                financialImpactBasisPoints, appliedCompanyOperatingExpenseBasisPoints,
                appliedCompanyCashBasisPoints, appliedCompanyDebtBasisPoints);
    }

    public void recordDividendUpdate(String body, int elapsedDay, long priceAdjustment) {
        firstParagraph = body;
        dividendUpdateElapsedDay = elapsedDay;
        dividendPriceAdjustment = priceAdjustment;
        readByPlayer = false;
    }

    public Integer getDividendUpdateElapsedDay() { return dividendUpdateElapsedDay; }
    public Long getDividendPriceAdjustment() { return dividendPriceAdjustment; }
    public boolean isDividendOnlyDisclosure() {
        return dividendUpdateElapsedDay != null && eventKey != null && eventKey.startsWith("player-company:dividend-");
    }

    public void restorePublicationDay(int elapsedDay) {
        publishedElapsedDays = elapsedDay;
        publishedMonth = GameCalendar.month(elapsedDay);
        publishedDay = GameCalendar.day(elapsedDay);
    }

    /** 이어지는 사건의 다음 기사에서, 앞 기사가 이미 움직인 만큼을 뺀다. */
    public void settleAgainst(StockNewsArticle opening) {
        opening.endPriceImpact();
        priceImpactBasisPoints -= opening.priceImpactBasisPoints;
        remainingPriceRefreshes = 1;
    }

    public void endPriceImpact() {
        remainingPriceRefreshes = 0;
    }

    public void consumePriceRefresh(int elapsedDay) {
        if (remainingPriceRefreshes > 0) {
            if (firstPriceAppliedElapsedDay == null && priceImpactBasisPoints != 0) {
                firstPriceAppliedElapsedDay = elapsedDay;
            }
            remainingPriceRefreshes--;
        }
    }

    public Integer getFirstPriceAppliedElapsedDay() { return firstPriceAppliedElapsedDay; }

    public void markResolved() {
        resolved = true;
    }

    public void markRead() {
        readByPlayer = true;
    }

    private static StockNewsDirection opposite(StockNewsDirection direction) {
        return switch (direction) {
            case POSITIVE -> StockNewsDirection.NEGATIVE;
            case NEGATIVE -> StockNewsDirection.POSITIVE;
            case NEUTRAL -> StockNewsDirection.NEUTRAL;
        };
    }

    public Long getId() { return id; }
    public Player getPlayer() { return player; }
    public String getEventKey() { return eventKey; }
    public String getEventFamily() { return eventFamily; }
    public StockNewsCategory getCategory() { return category == null ? StockNewsCategory.INDUSTRY : category; }
    public String getIndustry() { return industry; }
    public String getStockKey() { return stockKey; }
    public String getCompanyName() { return companyName; }
    public StockNewsDirection getDirection() { return direction; }
    public StockNewsCertainty getCertainty() { return certainty; }
    public String getSource() { return source; }
    public String getTitle() { return title; }
    public String getFirstParagraph() { return firstParagraph; }
    public String getSecondParagraph() { return secondParagraph; }
    public int getPublishedMonth() { return publishedMonth; }
    public int getPublishedDay() { return publishedDay; }
    public int getPublishedElapsedDays() { return publishedElapsedDays; }
    public int getPriceImpactBasisPoints() { return priceImpactBasisPoints; }
    public boolean isSpecialEvent() { return Boolean.TRUE.equals(specialEvent); }
    public void markSpecial() { specialEvent = true; }
    public boolean isDetailOnly() { return Boolean.TRUE.equals(detailOnly); }
    public void keepOutOfFeed() { detailOnly = true; }
    public int getFinancialImpactBasisPoints() { return financialImpactBasisPoints; }
    public int getRemainingPriceRefreshes() { return remainingPriceRefreshes; }
    public Integer getResolutionElapsedDays() { return resolutionElapsedDays; }
    public boolean isAwaitingResult() { return !isResolved() && resolutionElapsedDays != null; }
    public boolean isResolved() { return Boolean.TRUE.equals(resolved); }
    public Long getParentArticleId() { return parentArticleId; }
    public boolean isRead() { return Boolean.TRUE.equals(readByPlayer); }
}
