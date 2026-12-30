package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 기업 고유 사건의 발행, 단일 종목 가격 효과, 후속 확인과 재무 반영을 담당한다. */
@Service
@Transactional
public class StockCompanyNewsService {
    private static final int PUBLICATION_CHANCE_PERCENT = 4;
    private static final int EVENT_COOLDOWN_DAYS = 365;
    private static final int FAMILY_COOLDOWN_DAYS = 60;
    private static final int OWNER_RISK_FAMILY_COOLDOWN_DAYS = 120;
    private static final int COMPANY_COOLDOWN_DAYS = 20;
    private static final int MAX_ACTIVE_EVENTS = 3;
    private static final int SEVERE_OWNER_RISK_CHANCE_PERCENT = 15;
    private static final int SEVERE_OWNER_RISK_PRICE_BASIS_POINTS = -900;
    private static final int COMPANY_PRICE_EFFECT_LIMIT_BASIS_POINTS = 800;
    private static final int SPECIAL_PRICE_EFFECT_LIMIT_BASIS_POINTS = 1_500;
    private static final int TOTAL_PRICE_EFFECT_LIMIT_BASIS_POINTS = 1_500;
    private static final StockCompanyFinancialEffect SEVERE_OWNER_RISK_EFFECT =
            new StockCompanyFinancialEffect(-350, 180, -300, 0);
    private static final List<String> EXECUTIVE_SURNAMES =
            List.of("권", "문", "정", "백", "강", "장", "윤", "최", "신");
    private static final List<String> EXECUTIVE_GIVEN_NAMES =
            List.of("재형", "유정", "태준", "미진", "인호", "서경", "우석", "현진");

    private final Random random;
    private final StockCompanyNewsCatalog catalog;
    private final StockNewsArticleRepository articleRepository;
    private final ListedCompanyFinancialService financialService;
    private final StockUniverseService stockUniverseService;
    private final ListedCompanyRepository listedCompanyRepository;
    private final StockCompanyOverviewCatalog overviewCatalog;
    private final CompanyStandingService standingService;

    @Autowired
    public StockCompanyNewsService(
            StockCompanyNewsCatalog catalog,
            StockNewsArticleRepository articleRepository,
            ListedCompanyFinancialService financialService,
            StockUniverseService stockUniverseService,
            ListedCompanyRepository listedCompanyRepository,
            StockCompanyOverviewCatalog overviewCatalog,
            CompanyStandingService standingService
    ) {
        this(catalog, articleRepository, financialService, stockUniverseService,
                listedCompanyRepository, overviewCatalog, standingService, new Random());
    }

    StockCompanyNewsService(
            StockCompanyNewsCatalog catalog,
            StockNewsArticleRepository articleRepository,
            ListedCompanyFinancialService financialService,
            StockUniverseService stockUniverseService,
            ListedCompanyRepository listedCompanyRepository,
            StockCompanyOverviewCatalog overviewCatalog,
            CompanyStandingService standingService,
            Random random
    ) {
        this.catalog = catalog;
        this.articleRepository = articleRepository;
        this.financialService = financialService;
        this.stockUniverseService = stockUniverseService;
        this.listedCompanyRepository = listedCompanyRepository;
        this.overviewCatalog = overviewCatalog;
        this.standingService = standingService;
        this.random = random;
    }

    static int ownerRiskExpectedSharePercent(int confirmationChance, int fullImpactBasisPoints) {
        int average = ((100 - SEVERE_OWNER_RISK_CHANCE_PERCENT) * Math.abs(fullImpactBasisPoints)
                - SEVERE_OWNER_RISK_CHANCE_PERCENT * SEVERE_OWNER_RISK_PRICE_BASIS_POINTS) / 100;
        return confirmationChance * average / Math.max(1, Math.abs(fullImpactBasisPoints));
    }

    /** 이번 봉에 반영한 기사 효과를 비운다. */
    public void afterPriceUpdate(Player player) {
        activeArticles(player).forEach(article -> article.consumePriceRefresh(player.getElapsedDays()));
    }

    /** 봉을 계산하기 전에 결론과 새 기사를 발행해 나온 봉에서 바로 반영되게 한다. */
    public void publishDueNews(Player player) {
        resolveDueArticles(player);
        if (activeNormalArticleCount(player) < MAX_ACTIVE_EVENTS
                && random.nextInt(100) < PUBLICATION_CHANCE_PERCENT) {
            publishRandomArticle(player);
        }
    }

    @Transactional(readOnly = true)
    public double activePriceEffectPercent(Player player, String stockKey) {
        return priceEffectPercent(activeArticles(player).stream()
                .filter(article -> stockKey.equals(article.getStockKey())).toList());
    }

    @Transactional(readOnly = true)
    public Map<String, Double> activePriceEffectsByStock(Player player) {
        return activeArticles(player).stream().filter(article -> article.getStockKey() != null)
                .collect(Collectors.groupingBy(StockNewsArticle::getStockKey,
                        Collectors.collectingAndThen(Collectors.toList(), StockCompanyNewsService::priceEffectPercent)));
    }

    private static double priceEffectPercent(List<StockNewsArticle> active) {
        int normalBasisPoints = active.stream()
                .filter(article -> !article.isSpecialEvent())
                .mapToInt(StockNewsArticle::getPriceImpactBasisPoints)
                .sum();
        int specialBasisPoints = active.stream()
                .filter(StockNewsArticle::isSpecialEvent)
                .mapToInt(StockNewsArticle::getPriceImpactBasisPoints)
                .sum();
        int total = Math.clamp(normalBasisPoints,
                -COMPANY_PRICE_EFFECT_LIMIT_BASIS_POINTS, COMPANY_PRICE_EFFECT_LIMIT_BASIS_POINTS)
                + Math.clamp(specialBasisPoints,
                -SPECIAL_PRICE_EFFECT_LIMIT_BASIS_POINTS, SPECIAL_PRICE_EFFECT_LIMIT_BASIS_POINTS);
        return Math.clamp(total,
                -TOTAL_PRICE_EFFECT_LIMIT_BASIS_POINTS, TOTAL_PRICE_EFFECT_LIMIT_BASIS_POINTS) / 100.0;
    }

    /** 초대형 이벤트를 발행하고 일반 상한과 분리된 표시를 남긴다. */
    public StockNewsArticle publishSpecial(Player player, StockCompanyNewsDefinition definition) {
        StockNewsArticle article = publish(player, definition, random.nextInt(definition.variants().size()));
        article.markSpecial();
        // 큰 사건 뒤의 방향은 사건이 아니라 회사 사정에 달려 있다.
        int upturnPercent = CompanyStandingService.upturnPercent(standingService.standings(player), definition.stockKey());
        listedCompanyRepository.findByPlayerAndStockKey(player, definition.stockKey())
                .ifPresent(company -> company.startMomentum(random.nextInt(100) < upturnPercent ? 1 : -1));
        return article;
    }

    /** 이어지는 사건의 결론. 앞 기사가 이미 움직인 만큼은 뺀다. */
    public void settleChain(Player player, StockCompanyNewsDefinition opening, StockNewsArticle conclusion, boolean happened) {
        articleRepository.findFirstByPlayerAndEventKeyOrderByIdDesc(player, opening.key()).ifPresent(original -> {
            conclusion.settleAgainst(original);
            original.markResolved();
            reviewEvidence(original, conclusion, happened);
        });
    }

    /** 이어지는 사건의 첫 기사를 낼 때 정해 둔 결과. 이전 버전에서 낸 기사는 비어 있다. */
    public Optional<Boolean> plannedConclusion(Player player, StockCompanyNewsDefinition opening) {
        return articleRepository.findFirstByPlayerAndEventKeyOrderByIdDesc(player, opening.key())
                .map(StockNewsArticle::getPlannedToHappen);
    }

    private void reviewEvidence(StockNewsArticle original, StockNewsArticle conclusion, boolean happened) {
        if (original.getEvidencePoints() != null) {
            conclusion.addClosingLine(CompanyNewsEvidence.review(original.getEvidencePoints(), happened));
        }
    }

    /** 사건 체인 단계를 발행한다. 가격·재무 효과는 일반 기사와 같은 경로를 탄다. */
    public StockNewsArticle publishChainStage(Player player, StockCompanyNewsDefinition definition) {
        return publish(player, definition, random.nextInt(definition.variants().size()));
    }

    /** 이어지는 사건의 첫 기사. 화면의 결론 예정일이 다음 단계 날짜와 같아야 한다. */
    public void openChain(Player player, StockCompanyNewsDefinition definition, int conclusionDay) {
        publishChainStage(player, definition).concludeOn(conclusionDay);
    }

    public void resolveOwnerRiskChain(Player player, StockCompanyNewsDefinition opening, StockCompanyNewsDefinition confirmation) {
        articleRepository.findFirstByPlayerAndEventKeyOrderByIdDesc(player, opening.key()).ifPresentOrElse(
                original -> {
                    resolveConfirmedOwnerRisk(player, original, confirmation);
                    original.markResolved();
                }, () -> publishChainStage(player, confirmation));
    }

    public boolean canStartOwnerRisk(Player player, String stockKey) {
        return !articleRepository.existsByPlayerAndStockKeyAndEventFamilyAndPublishedElapsedDaysGreaterThanEqual(
                player, stockKey, StockCompanyNewsCatalog.OWNER_RISK_FAMILY,
                player.getElapsedDays() - OWNER_RISK_FAMILY_COOLDOWN_DAYS);
    }

    /** 새 기사·체인을 시작할 여유가 있는지 판단할 때 쓴다. */
    public int activeArticleCount(Player player) {
        return activeArticles(player).size();
    }

    /** 일반 뉴스 슬롯만 센다. 체인·초대형은 별도 슬롯으로 취급한다. */
    public int activeNormalArticleCount(Player player) {
        return (int) activeArticles(player).stream()
                .filter(article -> !article.isSpecialEvent())
                .filter(article -> !isPlayerCompanyArticle(article))
                .filter(article -> article.getEventKey() == null || !article.getEventKey().contains("-chain-"))
                .count();
    }

    public int maxActiveEvents() {
        return MAX_ACTIVE_EVENTS;
    }

    /** 테스트와 운영 점검에서 확률을 거치지 않고 특정 사건을 발행한다. */
    public StockNewsArticle publish(Player player, String eventKey, int variantIndex) {
        StockCompanyNewsDefinition definition = catalog.publishable().stream()
                .filter(candidate -> candidate.key().equals(eventKey))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("발행할 수 없는 기업 사건입니다: " + eventKey));
        return publish(player, definition, Math.floorMod(variantIndex, definition.variants().size()));
    }

    private void publishRandomArticle(Player player) {
        List<StockNewsArticle> recent = recentCompanyArticles(player);
        Set<String> listedStockKeys = stockUniverseService.baseStocks(player).stream()
                .map(StockSpec::key)
                .collect(Collectors.toSet());
        List<StockCompanyNewsDefinition> candidates = catalog.publishable().stream()
                .filter(definition -> listedStockKeys.contains(definition.stockKey()))
                .filter(definition -> allowed(player, definition, recent))
                .toList();
        if (candidates.isEmpty()) {
            return;
        }
        StockCompanyNewsDefinition definition = candidates.get(random.nextInt(candidates.size()));
        publish(player, definition, random.nextInt(definition.variants().size()));
    }

    private StockNewsArticle publish(Player player, StockCompanyNewsDefinition definition, int variantIndex) {
        int resolutionDelay = 5 * random.nextInt(1, 4);
        StockNewsArticle article = articleRepository.save(new StockNewsArticle(
                player,
                definition,
                definition.variants().get(variantIndex),
                player.getElapsedDays() + resolutionDelay
        ));
        if (CompanyNewsEvidence.covers(definition)) {
            var brief = CompanyNewsEvidence.prepare(definition, standingService.standings(player), random);
            article.attachEvidence(brief.stance(), brief.clueText(), brief.facts(), brief.points(), brief.willHappen());
        }
        if (definition.certainty().financialEffectImmediate()) {
            article.recordAppliedCompanyEffect(financialService.applyCompanyNews(player, definition.stockKey(), definition.financialEffect()));
        }
        return article;
    }

    private boolean allowed(
            Player player,
            StockCompanyNewsDefinition definition,
            List<StockNewsArticle> recent
    ) {
        int currentDay = player.getElapsedDays();
        boolean eventRecentlyUsed = recent.stream().anyMatch(article ->
                article.getEventKey().equals(definition.key())
                        && article.getPublishedElapsedDays() >= currentDay - EVENT_COOLDOWN_DAYS);
        int familyCooldownDays = StockCompanyNewsCatalog.OWNER_RISK_FAMILY.equals(definition.family())
                ? OWNER_RISK_FAMILY_COOLDOWN_DAYS
                : FAMILY_COOLDOWN_DAYS;
        boolean familyRecentlyUsed = recent.stream().anyMatch(article ->
                definition.stockKey().equals(article.getStockKey())
                        && article.getEventFamily().equals(definition.family())
                        && article.getPublishedElapsedDays() >= currentDay - familyCooldownDays);
        boolean companyRecentlyUsed = recent.stream().anyMatch(article ->
                definition.stockKey().equals(article.getStockKey())
                        && article.getPublishedElapsedDays() >= currentDay - COMPANY_COOLDOWN_DAYS);
        if (eventRecentlyUsed || familyRecentlyUsed || companyRecentlyUsed) {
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
                .collect(Collectors.toMap(StockCompanyNewsDefinition::key, Function.identity()));
        for (StockNewsArticle article : articleRepository
                .findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(player, player.getElapsedDays()).stream()
                .filter(candidate -> candidate.getCategory() == StockNewsCategory.COMPANY)
                .toList()) {
            if (article.getCompanyOutcome() == StockCompanyNewsOutcome.SEVERE_INCIDENT) {
                articleRepository.save(StockNewsArticle.companyOutcomeFollowUp(
                        player, article, StockCompanyNewsOutcome.OPERATIONS_RECOVERED, 0));
                article.markResolved();
                continue;
            }
            StockCompanyNewsDefinition definition = definitionsByKey.get(article.getEventKey());
            if (definition == null) {
                article.markResolved();
                continue;
            }
            int roll = conclusionRoll(article, definition.confirmationChancePercent());
            var outcome = StockCompanyNewsOutcome.resolve(definition.family(), roll, definition.confirmationChancePercent());
            boolean confirmed = roll < definition.confirmationChancePercent();
            if (outcome != null) {
                article.endPriceImpact();
                var followUp = StockNewsArticle.companyOutcomeFollowUp(player, article, outcome,
                        definition.fullImpactBasisPoints() * outcome.fullImpactSharePercent() / 100
                                - article.getPriceImpactBasisPoints());
                reviewEvidence(article, followUp, confirmed);
                if (!StockCompanyFinancialEffect.NONE.equals(outcome.financialEffect())) {
                    followUp.recordAppliedCompanyEffect(financialService.applyCompanyNews(player, definition.stockKey(), outcome.financialEffect()));
                }
                articleRepository.save(followUp);
            } else if (confirmed && StockCompanyNewsCatalog.OWNER_RISK_FAMILY.equals(definition.family())) {
                resolveConfirmedOwnerRisk(player, article, definition);
            } else {
                var followUp = StockNewsArticle.followUp(player, article, confirmed,
                        definition.fullImpactBasisPoints());
                CompanyNewsEvidence.closing(definition, confirmed)
                        .ifPresent(closing -> followUp.retell(definition.companyName() + ", " + closing.title(), closing.lead()));
                reviewEvidence(article, followUp, confirmed);
                if (confirmed) {
                    followUp.recordAppliedCompanyEffect(financialService.applyCompanyNews(player, definition.stockKey(), definition.financialEffect()));
                }
                articleRepository.save(followUp);
            }
            article.markResolved();
        }
    }

    /** 사실로 정해 둔 기사는 사실인 결과들 가운데서, 아니면 아닌 쪽에서 고른다. */
    private int conclusionRoll(StockNewsArticle article, int confirmationChance) {
        Boolean planned = article.getPlannedToHappen();
        return planned == null ? random.nextInt(100) : planned ? random.nextInt(confirmationChance) : confirmationChance;
    }

    private void resolveConfirmedOwnerRisk(Player player, StockNewsArticle article, StockCompanyNewsDefinition definition) {
        boolean severe = random.nextInt(100) < SEVERE_OWNER_RISK_CHANCE_PERCENT;
        StockCompanyFinancialEffect effect = severe ? SEVERE_OWNER_RISK_EFFECT : definition.financialEffect();
        int priceImpact = (severe ? SEVERE_OWNER_RISK_PRICE_BASIS_POINTS : definition.fullImpactBasisPoints())
                - article.getPriceImpactBasisPoints();
        String companyName = definition.companyName();
        String officialAnnouncement = companyName + " 공시에 따르면 " + (severe
                ? "특별감사에서 주요 내부거래 위반과 중대한 손실이 확인됐다."
                : "내부 조사에서 오너 일가의 내부거래 관련 위반 사실이 확인됐다.");
        String title = (severe ? "[초대형 오너리스크] " : "[확정] ") + companyName
                + (severe ? " 특별감사서 중대 위반 확인" : " 오너 일가 내부거래 위반 확인");
        if (severe) {
            ListedCompany company = listedCompanyRepository.findByPlayerAndStockKey(player, definition.stockKey()).orElseThrow();
            String previous = company.getChiefExecutiveOverride() == null
                    ? overviewCatalog.require(definition.stockKey()).chiefExecutive() : company.getChiefExecutiveOverride();
            String successor = appointSuccessor(player, company);
            title += " · 대표 교체";
            officialAnnouncement += " 이사회는 기존 대표 " + previous + "의 퇴임과 신임 대표 " + successor + "의 선임을 발표했다.";
        }
        var followUp = StockNewsArticle.confirmedCompanyFollowUp(player, article, priceImpact,
                effect.revenueImpactBasisPoints(), title, officialAnnouncement, "회사는 재발 방지 대책을 마련하겠다고 밝혔다.");
        reviewEvidence(article, followUp, true);
        if (severe) followUp.markSpecial();
        followUp.recordAppliedCompanyEffect(financialService.applyCompanyNews(player, definition.stockKey(), effect));
        articleRepository.save(followUp);
    }

    private String appointSuccessor(Player player, ListedCompany company) {
        Set<String> usedNames = new HashSet<>();
        overviewCatalog.all().forEach(overview -> usedNames.add(overview.chiefExecutive()));
        listedCompanyRepository.findByPlayer(player).forEach(listed -> usedNames.add(listed.getChiefExecutiveOverride()));
        List<String> candidates = new ArrayList<>();
        for (String surname : EXECUTIVE_SURNAMES) {
            for (String givenName : EXECUTIVE_GIVEN_NAMES) {
                String candidate = surname + givenName;
                if (!usedNames.contains(candidate)) candidates.add(candidate);
            }
        }
        String successor = candidates.get(random.nextInt(candidates.size()));
        company.appointChiefExecutive(successor);
        return successor;
    }

    private List<StockNewsArticle> recentCompanyArticles(Player player) {
        return articleRepository
                .findByPlayerAndPublishedElapsedDaysGreaterThanEqualOrderByPublishedElapsedDaysDescIdDesc(
                        player,
                        Math.max(0, player.getElapsedDays() - EVENT_COOLDOWN_DAYS)
                ).stream()
                .filter(article -> article.getCategory() == StockNewsCategory.COMPANY)
                .filter(article -> !NpcDividendPolicy.NEWS_FAMILY.equals(article.getEventFamily()))
                .filter(article -> !CompanyDecisionService.NEWS_FAMILY.equals(article.getEventFamily()))
                .filter(article -> !CompanyRivalryService.NEWS_FAMILY.equals(article.getEventFamily()))
                .filter(article -> !isPlayerCompanyArticle(article))
                .toList();
    }

    private boolean isPlayerCompanyArticle(StockNewsArticle article) {
        return article.getStockKey() != null && stockUniverseService.isPlayerCompany(article.getStockKey());
    }

    private List<StockNewsArticle> activeArticles(Player player) {
        return articleRepository.findByPlayerAndRemainingPriceRefreshesGreaterThan(player, 0).stream()
                .filter(article -> article.getCategory() == StockNewsCategory.COMPANY)
                .sorted(Comparator.comparingInt(StockNewsArticle::getPublishedElapsedDays).reversed()
                        .thenComparing(StockNewsArticle::getId, Comparator.reverseOrder()))
                .toList();
    }
}
