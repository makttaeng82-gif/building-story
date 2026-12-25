package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** 업종·기업 등 서로 다른 뉴스 원인을 하나의 최신 기사 피드로 변환한다. */
@Service
@Transactional(readOnly = true)
public class StockNewsFeedService {
    static final int RECENT_NEWS_DAYS = 15;
    private final StockNewsArticleRepository articleRepository;

    public StockNewsFeedService(StockNewsArticleRepository articleRepository) {
        this.articleRepository = articleRepository;
    }

    public List<StockNewsArticleView> latestArticles(Player player) {
        return articleRepository.latestFeed(player, PageRequest.of(0, 20)).stream()
                .map(article -> view(player, article))
                .toList();
    }

    /** 가장 최근 분기의 "실적 한눈에". 첫 결산 전에는 비어 있다. */
    public Optional<StockNewsArticleView> latestDigest(Player player) {
        return articleRepository.findFirstByPlayerAndEventFamilyOrderByIdDesc(player, EarningsDigestService.FAMILY)
                .map(article -> view(player, article));
    }

    public Optional<StockNewsArticleView> article(Player player, long articleId) {
        return articleRepository.findByIdAndPlayer(articleId, player).map(article -> view(player, article));
    }

    /** 시장 요약에 보여줄 가장 최근의 시장·업종 소식. */
    public String latestIssue(Player player) {
        return articleRepository.findFirstByPlayerAndCategoryInAndEventFamilyNotInAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
                        player, List.of(StockNewsCategory.MARKET, StockNewsCategory.INDUSTRY), List.of(EconomicIndicators.FAMILY, EarningsDigestService.FAMILY),
                        player.getElapsedDays() - RECENT_NEWS_DAYS)
                .map(StockNewsArticle::getTitle)
                .orElse("없음");
    }

    public boolean hasNewsPublishedToday(Player player) {
        return articleRepository.hasFeedUpdate(player, player.getElapsedDays());
    }

    @Transactional
    public boolean markRead(Player player, long articleId) {
        return articleRepository.findByIdAndPlayer(articleId, player)
                .map(article -> {
                    article.markRead();
                    return true;
                })
                .orElse(false);
    }

    private StockNewsArticleView view(Player player, StockNewsArticle article) {
        Integer dividendDay = article.getDividendUpdateElapsedDay();
        int age = Math.max(0, player.getElapsedDays() - (dividendDay == null ? article.getPublishedElapsedDays() : dividendDay));
        String dateText = age == 0 ? "오늘" : age == 1 ? "어제" : age + "일 전";
        StockNewsCategory category = article.getCategory();
        String scopeText = switch (category) {
            case MARKET -> "종합시장";
            case INDUSTRY -> article.getIndustry() + " 업종";
            case COMPANY, IPO -> article.getCompanyName();
        };
        var outcome = article.getCompanyOutcome();
        String resultText = outcome == null ? article.getCertainty().label() : outcome.label();
        String pendingText = pendingText(player, article);

        return new StockNewsArticleView(
                article.getId(),
                category.cssClass(),
                category.label(),
                scopeText,
                article.getTitle(),
                article.getSource(),
                dateText,
                GameCalendar.dateText(article.getPublishedElapsedDays()),
                dividendDay == null ? "" : GameCalendar.dateText(dividendDay),
                article.getFirstParagraph(),
                article.getSecondParagraph(),
                article.getCertainty().label(),
                resultText,
                priceWindowText(article),
                financialEffectText(article),
                !article.isRead(),
                pendingText,
                !pendingText.isEmpty() || age <= RECENT_NEWS_DAYS,
                article.getStockKey(),
                article.getIndustry(),
                StockNewsArticleView.Fact.parse(article.getSummaryFacts())
        );
    }

    /** 결론이 남은 기사에만 예정일을 보여준다. */
    private String pendingText(Player player, StockNewsArticle article) {
        if (!article.isAwaitingResult()) return "";
        int day = article.getResolutionElapsedDays();
        String dateText = GameCalendar.dateText(day);
        return day > player.getElapsedDays() ? dateText.substring(dateText.indexOf(' ') + 1) + " 결론" : "결과 대기";
    }

    private String priceWindowText(StockNewsArticle article) {
        if (article.getDividendUpdateElapsedDay() != null) {
            long adjustment = article.getDividendPriceAdjustment();
            return adjustment > 0 ? String.format(Locale.ROOT, "배당락 · 기준 주가 %,d원 하향 조정", adjustment)
                    : "배당락 없음 · 기준 주가 조정 없음";
        }
        Integer applied = article.getFirstPriceAppliedElapsedDay();
        if (applied != null) return GameCalendar.dateText(applied) + " 봉에 반영";
        return article.getRemainingPriceRefreshes() > 0 && article.getPriceImpactBasisPoints() != 0
                ? "다음 봉에 반영" : "직접 반영 없음";
    }

    private String industryCostText(StockNewsArticle article) {
        int period = article.getIndustryCostPeriod();
        Integer cost = article.getIndustryCostBasisPoints();
        if (cost == null) {
            return article.getParentArticleId() == null ? "검토 단계 · 실제 매출원가 반영 없음" : "시행하지 않음 · 매출원가 변동 없음";
        }
        return String.format(Locale.ROOT, "%d년 %d분기 NPC 상장기업 %s %+.2f%%p · 해당 분기만 적용",
                FiscalQuarter.fiscalYear(period), FiscalQuarter.quarter(period),
                article.isIndustryOperatingCost() ? "영업비용률" : "매출원가율", cost / 100.0);
    }

    private String marketFinancialText(StockNewsArticle article) {
        if (EarningsDigestService.FAMILY.equals(article.getEventFamily())) return "";
        if (NewsDifferencePolicy.interestChange(article.getEventKey().replace(":confirmed", "")) != 0) {
            return article.getSummaryFacts() == null ? "" : "다음 결산부터 이자 비용에 반영";
        }
        return EconomicIndicators.FAMILY.equals(article.getEventFamily()) || "경기국면".equals(article.getEventFamily())
                ? "지난 분기 집계 · 이미 결산에 반영"
                : "시장 심리 반영";
    }
    private String financialEffectText(StockNewsArticle article) {
        if (article.getIndustryCostPeriod() != null) return industryCostText(article);
        if (article.getCategory() == StockNewsCategory.MARKET) return marketFinancialText(article);
        var outcome = article.getCompanyOutcome();
        if (outcome == StockCompanyNewsOutcome.OPERATIONS_RECOVERED) return "이미 발생한 손실과 결산 영향은 유지됩니다.";
        var effect = article.appliedCompanyEffect();
        if (effect == null && outcome != null) effect = outcome.financialEffect();
        if (effect == null) {
            if (article.getCertainty() != StockNewsCertainty.CONFIRMED || article.getFinancialImpactBasisPoints() == 0) return "";
            String scope = article.getCategory() == StockNewsCategory.INDUSTRY ? "해당 업종 NPC 기업 " : "";
            return String.format(Locale.ROOT, "%s기본 효과: 다음 결산 매출 성장률 %+.2f%%p",
                    scope, article.getFinancialImpactBasisPoints() / 100.0);
        }
        if (StockCompanyFinancialEffect.NONE.equals(effect)) return "추가 재무 반영 없음";
        var text = new java.util.ArrayList<String>(5);
        if (effect.debtFinancingBasisPoints() > 0) {
            text.add(String.format(Locale.ROOT,
                    "즉시: 현금 %+.2f%%(조달 비용 차감 후), 부채 %+.2f%% (둘 다 직전 분기 매출 기준)",
                    (effect.debtFinancingBasisPoints() + effect.immediateCashImpactBasisPoints()) / 100.0,
                    effect.debtFinancingBasisPoints() / 100.0));
            text.add(String.format(Locale.ROOT, "다음 결산부터 추가 이자: 신규 차입금의 분기 %.0f%%",
                    ListedCompanyFinancialService.QUARTERLY_INTEREST_BASIS_POINTS / 100.0));
        } else if (effect.immediateCashImpactBasisPoints() != 0) {
            text.add(String.format(Locale.ROOT, "즉시 손실: 직전 분기 매출의 %.2f%%",
                    -effect.immediateCashImpactBasisPoints() / 100.0));
        }
        if (effect.revenueImpactBasisPoints() != 0) {
            text.add(String.format(Locale.ROOT, "다음 결산 매출 성장률 %+.2f%%p",
                    effect.revenueImpactBasisPoints() / 100.0));
        }
        if (effect.operatingExpenseImpactBasisPoints() != 0) {
            text.add(String.format(Locale.ROOT, "영업비용률 %+.2f%%p", effect.operatingExpenseImpactBasisPoints() / 100.0));
        }
        var cash = article.getAppliedCompanyCashChange();
        if (cash == null) return "기본 효과: " + String.join(" · ", text);
        var debt = article.getAppliedCompanyDebtChange();
        if (cash != 0 || debt != 0) {
            text.set(0, String.format(Locale.ROOT, "즉시: 현금 %+,d원 · 부채 %+,d원", cash, debt));
        }
        return String.join(" · ", text);
    }
}
