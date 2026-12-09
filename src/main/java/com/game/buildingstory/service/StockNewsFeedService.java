package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** 업종·기업 등 서로 다른 뉴스 원인을 하나의 최신 기사 피드로 변환한다. */
@Service
@Transactional(readOnly = true)
public class StockNewsFeedService {
    private final StockNewsArticleRepository articleRepository;

    public StockNewsFeedService(StockNewsArticleRepository articleRepository) {
        this.articleRepository = articleRepository;
    }

    public List<StockNewsArticleView> latestArticles(Player player) {
        return articleRepository.findTop20ByPlayerOrderByPublishedElapsedDaysDescIdDesc(player).stream()
                .map(article -> view(player, article))
                .toList();
    }

    public Optional<StockNewsArticleView> article(Player player, long articleId) {
        return articleRepository.findByIdAndPlayer(articleId, player).map(article -> view(player, article));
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
        int age = Math.max(0, player.getElapsedDays() - article.getPublishedElapsedDays());
        String dateText = age == 0 ? "오늘" : age == 1 ? "어제" : age + "일 전";
        StockNewsCategory category = article.getCategory();
        String scopeText = switch (category) {
            case MARKET -> "종합시장";
            case INDUSTRY -> article.getIndustry() + " 업종";
            case COMPANY, IPO -> article.getCompanyName();
        };
        int remaining = Math.max(0, article.getRemainingPriceRefreshes());
        int priceBp = article.getPriceImpactBasisPoints();
        var outcome = article.getCompanyOutcome();
        boolean active = remaining > 0 && priceBp != 0;
        String directionLabel = switch (article.getDirection()) {
            case POSITIVE -> "▲ 호재";
            case NEGATIVE -> "▼ 악재";
            case NEUTRAL -> "● 중립";
        };
        String impactShortText = priceBp == 0
                ? ""
                : String.format(Locale.ROOT, "모델 %+.1f%%/5일", priceBp / 100.0);
        String activeBadgeText = active ? ("반영 중 · " + remaining + "회") : "";

        String resultText = outcome == null ? article.getCertainty().label() : outcome.label();
        String outlook = outcome != null ? outcome.priceOutlook()
                : switch (Integer.signum(priceBp)) {
                    case 1 -> "매수 압력이 커질 것으로 보입니다.";
                    case -1 -> "매도 압력이 커질 것으로 보입니다.";
                    default -> category == StockNewsCategory.IPO ? "공모주 일정 참고" : "직접적인 단기 가격 효과 없음";
                };
        if (article.getIndustryCostPeriod() != null && article.getParentArticleId() != null && priceBp != 0
                && StockIndustryNewsCatalog.FORECAST_COST_FAMILY.equals(article.getEventFamily())) {
            outlook = priceBp > 0 ? "원가가 직전 예상 중간값보다 낮아 매수세가 들어올 수 있습니다."
                    : "원가가 직전 예상 중간값보다 높아 매도 압력이 커질 수 있습니다.";
        }
        String window = active ? "다음 가격 갱신부터 " + remaining + "회"
                : priceBp == 0 ? "직접 반영 없음" : "단기 반영 종료";
        if (article.getFirstPriceAppliedElapsedDay() != null) {
            window += " · 첫 반영 " + GameCalendar.dateText(article.getFirstPriceAppliedElapsedDay());
        }

        return new StockNewsArticleView(
                article.getId(),
                category.cssClass(),
                category.label(),
                scopeText,
                article.getDirection().cssClass(),
                directionLabel,
                article.getTitle(),
                article.getSource(),
                dateText,
                article.getFirstParagraph(),
                article.getSecondParagraph(),
                article.getCertainty().label(),
                resultText,
                outlook,
                window,
                article.getIndustryCostPeriod() != null ? industryCostText(article)
                        : category == StockNewsCategory.MARKET ? marketFinancialText(article) : financialEffectText(outcome),
                !article.isRead(),
                active,
                activeBadgeText,
                impactShortText,
                article.getStockKey(),
                article.getIndustry()
        );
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
        return "경기국면".equals(article.getEventFamily())
                ? "기사의 추가 재무 효과 없음 · 경기 국면은 별도로 결산에 반영"
                : "시장 심리 반영 · 세율·이자·분기 재무 직접 변경 없음";
    }
    private String financialEffectText(StockCompanyNewsOutcome outcome) {
        if (outcome == null) return "";
        if (outcome == StockCompanyNewsOutcome.OPERATIONS_RECOVERED) return "이미 발생한 손실과 결산 영향은 유지됩니다.";
        var effect = outcome.financialEffect();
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
        return String.join(" · ", text);
    }
}
