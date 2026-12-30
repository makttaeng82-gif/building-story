package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyEventChain;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.CompanyEventChainRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Random;

/**
 * 기업 사건 체인을 시작하고 다음 단계로 진행한다.
 *
 * <p>기업당 활성 체인은 1개, 전체 활성 체인은 2개로 제한한다. 각 단계는 기존 기사 파이프라인으로
 * 발행되므로 가격·재무 효과와 타임라인 기록이 자동으로 남는다.</p>
 */
@Service
@Transactional
public class CompanyEventChainService {
    private static final int MAX_ACTIVE_CHAINS = 2;
    private static final int START_CHANCE_PERCENT = 5;
    private static final int RECENT_NEWS_DAYS = 30;

    private final CompanyEventChainRepository chainRepository;
    private final StockNewsArticleRepository articleRepository;
    private final StockUniverseService stockUniverseService;
    private final StockCompanyNewsService newsService;
    private final CompanyEventChainCatalog catalog;
    private final CompanySpecialEventCatalog specialCatalog;
    private final Random random = new Random();

    public CompanyEventChainService(
            CompanyEventChainRepository chainRepository,
            StockNewsArticleRepository articleRepository,
            StockUniverseService stockUniverseService,
            StockCompanyNewsService newsService,
            CompanyEventChainCatalog catalog,
            CompanySpecialEventCatalog specialCatalog
    ) {
        this.chainRepository = chainRepository;
        this.articleRepository = articleRepository;
        this.stockUniverseService = stockUniverseService;
        this.newsService = newsService;
        this.catalog = catalog;
        this.specialCatalog = specialCatalog;
    }

    public void publishDueNews(Player player) {
        advanceDue(player);
        startRandom(player);
    }

    /** 테스트와 진단에서 확률을 거치지 않고 다음 단계를 진행한다. */
    public void advanceDue(Player player) {
        List<StockSpec> stocks = stockUniverseService.baseStocks(player);
        for (CompanyEventChain chain : chainRepository.findByPlayerAndActiveTrueOrderById(player)) {
            CompanyEventChainCatalog.ChainType type =
                    CompanyEventChainCatalog.ChainType.valueOf(chain.getChainType());
            if (chain.getStage() >= type.finalStage()) {
                chain.close();
                continue;
            }
            if (chain.getNextStageDay() > player.getElapsedDays()) {
                continue;
            }
            if (stockUniverseService.isPlayerCompany(chain.getStockKey())) {
                chain.close();
                continue;
            }
            StockSpec spec = stocks.stream()
                    .filter(candidate -> candidate.key().equals(chain.getStockKey()))
                    .findFirst()
                    .orElse(null);
            if (spec == null) {
                chain.close();
                continue;
            }
            int nextStage = chain.getStage() + 1;
            var opening = catalog.definition(spec, type, 1, true);
            if (nextStage == 2 && !newsService.plannedConclusion(player, opening)
                    .orElseGet(() -> random.nextInt(100) < type.confirmationChancePercent())) {
                newsService.settleChain(player, opening,
                        newsService.publishChainStage(player, catalog.cancelledDefinition(spec, type)), false);
                chain.close();
                continue;
            }
            if (nextStage == 2 && type == CompanyEventChainCatalog.ChainType.OPERATIONS
                    && random.nextInt(100) < CompanyEventChainCatalog.DISASTER_AFTER_INSPECTION_CHANCE_PERCENT) {
                newsService.settleChain(player, opening, newsService.publishSpecial(player,
                        specialCatalog.definition(spec, CompanySpecialEventCatalog.SpecialType.DISASTER, random)), true);
                chain.close();
                continue;
            }
            boolean positive = random.nextInt(100) < 50;
            CompanyEventChainCatalog.Stage stage = catalog.stage(type, nextStage, positive);
            var definition = catalog.definition(spec, type, nextStage, positive);
            if (type == CompanyEventChainCatalog.ChainType.OWNER && nextStage == 2) {
                newsService.resolveOwnerRiskChain(player, opening, definition);
            } else {
                StockNewsArticle article = newsService.publishChainStage(player, definition);
                if (nextStage == 2) {
                    newsService.settleChain(player, opening, article, true);
                }
            }
            chain.advance(nextStage, player.getElapsedDays() + stage.delayDays());
            if (nextStage >= type.finalStage()) {
                chain.close();
            }
        }
    }

    /** 테스트·진단용 시작. 이미 활성 체인이 있으면 그 체인을 돌려준다. */
    public CompanyEventChain start(Player player, String stockKey, CompanyEventChainCatalog.ChainType type) {
        if (stockUniverseService.isPlayerCompany(stockKey)) {
            throw new IllegalArgumentException("내 기업은 NPC 사건 체인 대상이 아닙니다: " + stockKey);
        }
        return chainRepository.findByPlayerAndStockKeyAndActiveTrue(player, stockKey)
                .orElseGet(() -> {
                    StockSpec spec = stockUniverseService.baseStocks(player).stream()
                            .filter(candidate -> candidate.key().equals(stockKey))
                            .findFirst()
                            .orElseThrow(() -> new IllegalArgumentException("상장되지 않은 종목입니다: " + stockKey));
                    return create(player, spec, type);
                });
    }

    @Transactional(readOnly = true)
    public String stageText(Player player, String stockKey) {
        return chainRepository.findByPlayerAndStockKeyAndActiveTrue(player, stockKey)
                .filter(chain -> chain.getStage() < CompanyEventChainCatalog.ChainType.valueOf(chain.getChainType()).finalStage())
                .map(chain -> CompanyEventChainCatalog.ChainType.valueOf(chain.getChainType()).label() + " 결론 대기")
                .orElse(null);
    }

    private void startRandom(Player player) {
        if (chainRepository.countByPlayerAndActiveTrue(player) >= MAX_ACTIVE_CHAINS) {
            return;
        }
        if (random.nextInt(100) >= START_CHANCE_PERCENT) {
            return;
        }
        int cutoff = player.getElapsedDays() - RECENT_NEWS_DAYS;
        var type = catalog.randomType(random);
        List<StockSpec> eligible = stockUniverseService.baseStocks(player).stream()
                .filter(stock -> !stockUniverseService.isPlayerCompany(stock.key()))
                .filter(stock -> !chainRepository.existsByPlayerAndStockKeyAndActiveTrue(player, stock.key()))
                .filter(stock -> type != CompanyEventChainCatalog.ChainType.OWNER || newsService.canStartOwnerRisk(player, stock.key()))
                .filter(stock -> !articleRepository
                        .existsByPlayerAndStockKeyAndPublishedElapsedDaysGreaterThanEqual(player, stock.key(), cutoff))
                .toList();
        if (eligible.isEmpty()) {
            return;
        }
        StockSpec stock = eligible.get(random.nextInt(eligible.size()));
        create(player, stock, type);
    }

    private CompanyEventChain create(Player player, StockSpec spec, CompanyEventChainCatalog.ChainType type) {
        CompanyEventChainCatalog.Stage first = catalog.stage(type, 1, true);
        newsService.openChain(player, catalog.definition(spec, type, 1, true), player.getElapsedDays() + first.delayDays());
        return chainRepository.save(new CompanyEventChain(
                player, spec.key(), type.name(), player.getElapsedDays() + first.delayDays(), player.getElapsedDays()));
    }
}
