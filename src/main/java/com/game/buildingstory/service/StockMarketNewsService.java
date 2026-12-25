package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 전체 시장 사건의 발행, 가격 효과와 후속 진위 보도를 담당한다. */
@Service
@Transactional
public class StockMarketNewsService {
    private static final int PUBLICATION_CHANCE_PERCENT = 4;
    private static final int EVENT_COOLDOWN_DAYS = 365;
    private static final int FAMILY_COOLDOWN_DAYS = 60;
    private static final int MAX_ACTIVE_EVENTS = 1;

    private final Random random = new Random();
    private final StockMarketNewsCatalog catalog;
    private final StockNewsArticleRepository articleRepository;
    private final ListedCompanyFinancialService financialService;

    public StockMarketNewsService(
            StockMarketNewsCatalog catalog,
            StockNewsArticleRepository articleRepository,
            ListedCompanyFinancialService financialService
    ) {
        this.catalog = catalog;
        this.articleRepository = articleRepository;
        this.financialService = financialService;
    }

    /** 이번 봉에 반영한 기사 효과를 비운다. */
    public void afterPriceUpdate(Player player) {
        activeArticles(player).forEach(article -> article.consumePriceRefresh(player.getElapsedDays()));
    }

    /** 봉을 계산하기 전에 결론과 새 기사를 발행해 나온 봉에서 바로 반영되게 한다. */
    public void publishDueNews(Player player) {
        resolveDueArticles(player);
        if (activeArticles(player).size() < MAX_ACTIVE_EVENTS
                && random.nextInt(100) < PUBLICATION_CHANCE_PERCENT) {
            publishRandomArticle(player);
        }
    }

    @Transactional(readOnly = true)
    public double activePriceEffectPercent(Player player) {
        int totalBasisPoints = activeArticles(player).stream()
                .mapToInt(StockNewsArticle::getPriceImpactBasisPoints)
                .sum();
        return Math.max(-5.0, Math.min(5.0, totalBasisPoints / 100.0));
    }

    /** 테스트와 운영 점검에서 확률을 거치지 않고 특정 시장 사건을 발행한다. */
    public StockNewsArticle publish(Player player, String eventKey, int variantIndex) {
        StockMarketNewsDefinition definition = catalog.require(eventKey);
        return publish(player, definition, Math.floorMod(variantIndex, definition.variants().size()));
    }

    private void publishRandomArticle(Player player) {
        List<StockNewsArticle> recent = recentMarketArticles(player);
        List<StockMarketNewsDefinition> candidates = catalog.all().stream()
                .filter(definition -> allowed(player, definition, recent))
                .toList();
        if (candidates.isEmpty()) {
            return;
        }
        StockMarketNewsDefinition definition = candidates.get(random.nextInt(candidates.size()));
        publish(player, definition, random.nextInt(definition.variants().size()));
    }

    private StockNewsArticle publish(Player player, StockMarketNewsDefinition definition, int variantIndex) {
        int resolutionDelay = 5 * random.nextInt(1, 4);
        StockNewsArticle article = articleRepository.save(new StockNewsArticle(
                player,
                definition,
                definition.variants().get(variantIndex),
                player.getElapsedDays() + resolutionDelay
        ));
        if (definition.certainty() == StockNewsCertainty.CONFIRMED) {
            applyToCompanies(player, definition, article);
        } else {
            financialService.interestChangeText(player, definition.key())
                    .ifPresent(change -> article.showFacts(StockNewsArticleView.Fact.line("결정되면", "분기 이자율 " + change)));
        }
        return article;
    }

    private void applyToCompanies(Player player, StockMarketNewsDefinition definition, StockNewsArticle article) {
        financialService.applyMarketNews(player, definition.key())
                .ifPresent(change -> article.showFacts(StockNewsArticleView.Fact.line("분기 이자율", change)));
    }

    /** 이번 봉의 시장 소식이 대형주나 고배당주를 더 크게 움직이는 소식이면 그 기준을 알려준다. */
    @Transactional(readOnly = true)
    public Optional<NewsDifferencePolicy.PriceBasis> unevenPriceBasis(Player player) {
        return activeArticles(player).stream().map(article -> NewsDifferencePolicy.priceBasis(article.getEventKey()))
                .filter(Objects::nonNull).findFirst();
    }

    private boolean allowed(
            Player player,
            StockMarketNewsDefinition definition,
            List<StockNewsArticle> recent
    ) {
        int currentDay = player.getElapsedDays();
        boolean eventRecentlyUsed = recent.stream().anyMatch(article ->
                article.getEventKey().equals(definition.key())
                        && article.getPublishedElapsedDays() >= currentDay - EVENT_COOLDOWN_DAYS);
        boolean familyRecentlyUsed = recent.stream().anyMatch(article ->
                article.getEventFamily().equals(definition.family())
                        && article.getPublishedElapsedDays() >= currentDay - FAMILY_COOLDOWN_DAYS);
        if (eventRecentlyUsed || familyRecentlyUsed) {
            return false;
        }

        List<StockNewsArticle> latest = recent.stream()
                .filter(article -> article.getParentArticleId() == null)
                .sorted(Comparator.comparingInt(StockNewsArticle::getPublishedElapsedDays).reversed()
                        .thenComparing(StockNewsArticle::getId, Comparator.reverseOrder()))
                .limit(2)
                .toList();
        return latest.size() < 2
                || latest.stream().anyMatch(article -> article.getDirection() != definition.direction());
    }

    private void resolveDueArticles(Player player) {
        var definitionsByKey = catalog.all().stream()
                .collect(Collectors.toMap(StockMarketNewsDefinition::key, Function.identity()));
        for (StockNewsArticle article : articleRepository
                .findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(player, player.getElapsedDays()).stream()
                .filter(candidate -> candidate.getCategory() == StockNewsCategory.MARKET)
                .toList()) {
            StockMarketNewsDefinition definition = definitionsByKey.get(article.getEventKey());
            if (definition == null) {
                article.markResolved();
                continue;
            }
            boolean confirmed = random.nextInt(100) < definition.confirmationChancePercent();
            StockNewsArticle followUp = articleRepository.save(StockNewsArticle.followUp(player, article, confirmed,
                    definition.fullImpactBasisPoints()));
            if (confirmed) {
                applyToCompanies(player, definition, followUp);
            }
            article.markResolved();
        }
    }

    private List<StockNewsArticle> recentMarketArticles(Player player) {
        return articleRepository
                .findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
                        player,
                        Math.max(0, player.getElapsedDays() - EVENT_COOLDOWN_DAYS)
                ).stream()
                .filter(article -> article.getCategory() == StockNewsCategory.MARKET
                        && !EarningsDigestService.FAMILY.equals(article.getEventFamily()))
                .toList();
    }

    private List<StockNewsArticle> activeArticles(Player player) {
        return articleRepository.findByPlayerAndRemainingPriceRefreshesGreaterThan(player, 0).stream()
                .filter(article -> article.getCategory() == StockNewsCategory.MARKET)
                .sorted(Comparator.comparingInt(StockNewsArticle::getPublishedElapsedDays).reversed()
                        .thenComparing(StockNewsArticle::getId, Comparator.reverseOrder()))
                .toList();
    }
}
