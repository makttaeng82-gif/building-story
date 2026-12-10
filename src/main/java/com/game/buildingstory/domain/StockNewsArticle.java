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
@Table(name = "stock_news_article")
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
        this.priceImpactBasisPoints = definition.direction().signed(definition.priceImpactBasisPoints());
        this.financialImpactBasisPoints = definition.direction().signed(definition.financialImpactBasisPoints());
        this.remainingPriceRefreshes = definition.durationRefreshes();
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
        this.priceImpactBasisPoints = definition.direction().signed(definition.priceImpactBasisPoints());
        this.financialImpactBasisPoints = definition.financialEffect().revenueImpactBasisPoints();
        this.remainingPriceRefreshes = definition.durationRefreshes();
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
        this.priceImpactBasisPoints = definition.direction().signed(definition.priceImpactBasisPoints());
        this.financialImpactBasisPoints = 0;
        this.remainingPriceRefreshes = definition.durationRefreshes();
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
        this.priceImpactBasisPoints = signedPriceImpactBasisPoints;
        this.financialImpactBasisPoints = 0;
        this.remainingPriceRefreshes = Math.max(0, durationRefreshes);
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

    public static StockNewsArticle followUp(Player player, StockNewsArticle original, boolean confirmed) {
        original.endPriceImpact();
        String target = switch (original.getCategory()) {
            case MARKET -> "전체 시장";
            case INDUSTRY -> original.industry + " 업종";
            case COMPANY, IPO -> original.companyName;
        };
        if (confirmed) {
            String second = original.direction == StockNewsDirection.POSITIVE
                    ? "불확실성이 걷히면서 " + target + "에 대한 매수세가 유입될 수 있다."
                    : "시장 우려가 현실화되면서 " + target + "에 대한 매도 압력이 커질 수 있다.";
            return new StockNewsArticle(
                    player, original, true,
                      original.priceImpactBasisPoints,
                    original.financialImpactBasisPoints,
                    "[확정] " + original.title,
                    "시장 안팎에서 거론되던 " + target + " 관련 관측이 공식 발표와 공시를 통해 사실로 최종 확인됐다.",
                    second
            );
        }
        String second = original.direction == StockNewsDirection.NEGATIVE
                ? "악재 우려가 해소되면서 " + target + "에 저가 매수세가 유입될 수 있다."
                : "기대감이 낮아지면서 " + target + "에 단기 차익 실현 매물이 나올 수 있다.";
        return new StockNewsArticle(
                player, original, false, opposite(original.direction).signed(Math.max(20, Math.abs(original.priceImpactBasisPoints))), 0,
                "[사실무근] " + original.title,
                "최근 " + target + " 주가를 흔들었던 관련 소문은 관계기관·기업 측 확인 결과 뚜렷한 근거가 없는 해프닝으로 판명됐다.",
                second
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
            Player player, StockNewsArticle original, StockCompanyNewsOutcome outcome
    ) {
        int impact = outcome.priceImpactBasisPoints();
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

    public String activePriceStatus() {
        return remainingPriceRefreshes > 0 && priceImpactBasisPoints != 0
                ? (firstPriceAppliedElapsedDay == null ? "반영 예정" : "반영 중") : "";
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
    public int getFinancialImpactBasisPoints() { return financialImpactBasisPoints; }
    public int getRemainingPriceRefreshes() { return remainingPriceRefreshes; }
    public Integer getResolutionElapsedDays() { return resolutionElapsedDays; }
    public boolean isResolved() { return Boolean.TRUE.equals(resolved); }
    public Long getParentArticleId() { return parentArticleId; }
    public boolean isRead() { return Boolean.TRUE.equals(readByPlayer); }
}
