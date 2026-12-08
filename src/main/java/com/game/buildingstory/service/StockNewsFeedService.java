package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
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
        int finBp = article.getFinancialImpactBasisPoints();
        boolean active = remaining > 0 && priceBp != 0;
        String directionLabel = switch (article.getDirection()) {
            case POSITIVE -> "▲ 호재";
            case NEGATIVE -> "▼ 악재";
            case NEUTRAL -> "● 중립";
        };
        String impactShortText = priceBp == 0
                ? ""
                : String.format(java.util.Locale.ROOT, "%+.1f%%/5일", priceBp / 100.0);
        String activeBadgeText = active ? ("반영 중 · " + remaining + "회") : "";

        String effectText;
        if (category == StockNewsCategory.IPO) {
            effectText = "공모주 일정 안내 (청약·상장 참고)";
        } else if (active) {
            String dirWord = priceBp > 0 ? "▲ 상승 압력" : "▼ 하락 압력";
            StringBuilder sb = new StringBuilder();
            sb.append(dirWord).append(" (5일마다 ").append(String.format(java.util.Locale.ROOT, "%+.1f%%", priceBp / 100.0))
                    .append(" · 앞으로 ").append(remaining).append("회 남음)");
            if (article.getCertainty() == StockNewsCertainty.CONFIRMED && finBp != 0) {
                sb.append(" · 실적에도 반영");
            } else if (!article.isResolved()) {
                sb.append(" · 5~15일 뒤 진위 후속 보도 예정");
            }
            effectText = sb.toString();
        } else if (priceBp != 0) {
            if (article.getCertainty() == StockNewsCertainty.CONFIRMED && finBp != 0) {
                effectText = "주가 반영 완료 (이미 시세 반영 · 향후 실적에 유지)";
            } else if (!article.isResolved()) {
                effectText = "단기 반영 완료 · 5~15일 뒤 진위 후속 보도 예정";
            } else {
                effectText = "주가 반영 완료 (이미 시세에 반영됨)";
            }
        } else {
            effectText = "시장 경기 흐름 참고 기사 (직접 단기 충격 없음)";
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
                effectText,
                !article.isRead(),
                active,
                activeBadgeText,
                impactShortText,
                article.getStockKey(),
                article.getIndustry()
        );
    }
}
