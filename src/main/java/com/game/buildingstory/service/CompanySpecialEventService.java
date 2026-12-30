package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Random;

/**
 * 2년에 한 번, 기업 하나에만 초대형 이벤트를 발행한다.
 *
 * <p>일반 뉴스 상한과 분리된 가격 충격을 쓰며, 기업별 2년 쿨다운만 적용한다.
 * 어닝과 오너리스크는 각각 정산과 오너리스크 확정 경로에서 처리한다.</p>
 */
@Service
@Transactional
public class CompanySpecialEventService {
    private static final int COOLDOWN_DAYS = 730;
    private static final int TRIGGER_CHANCE_PERCENT = 3;

    private final StockUniverseService stockUniverseService;
    private final StockNewsArticleRepository articleRepository;
    private final StockCompanyNewsService newsService;
    private final CompanySpecialEventCatalog catalog;
    private final Random random = new Random();

    public CompanySpecialEventService(
            StockUniverseService stockUniverseService,
            StockNewsArticleRepository articleRepository,
            StockCompanyNewsService newsService,
            CompanySpecialEventCatalog catalog
    ) {
        this.stockUniverseService = stockUniverseService;
        this.articleRepository = articleRepository;
        this.newsService = newsService;
        this.catalog = catalog;
    }

    public void publishDueNews(Player player) {
        if (random.nextInt(100) >= TRIGGER_CHANCE_PERCENT) {
            return;
        }
        int cutoff = player.getElapsedDays() - COOLDOWN_DAYS;
        List<StockSpec> eligible = stockUniverseService.baseStocks(player).stream()
                .filter(stock -> !stockUniverseService.isPlayerCompany(stock.key()))
                .filter(stock -> !articleRepository
                        .existsByPlayerAndStockKeyAndSpecialEventTrueAndEventFamilyNotAndPublishedElapsedDaysGreaterThanEqual(
                                player, stock.key(), StockCompanyNewsCatalog.OWNER_RISK_FAMILY, cutoff))
                .toList();
        if (eligible.isEmpty()) {
            return;
        }
        StockSpec stock = eligible.get(random.nextInt(eligible.size()));
        publish(player, stock);
    }

    /** 테스트·진단용 강제 발행. 쿨다운이 남아 있으면 발행하지 않는다. */
    public boolean trigger(Player player, String stockKey, CompanySpecialEventCatalog.SpecialType type) {
        if (stockUniverseService.isPlayerCompany(stockKey)) {
            return false;
        }
        StockSpec spec = stockUniverseService.baseStocks(player).stream()
                .filter(candidate -> candidate.key().equals(stockKey))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("상장되지 않은 종목입니다: " + stockKey));
        if (articleRepository.existsByPlayerAndStockKeyAndSpecialEventTrueAndEventFamilyNotAndPublishedElapsedDaysGreaterThanEqual(
                player, stockKey, StockCompanyNewsCatalog.OWNER_RISK_FAMILY, player.getElapsedDays() - COOLDOWN_DAYS)) {
            return false;
        }
        newsService.publishSpecial(player, catalog.definition(spec, type, random));
        return true;
    }

    private void publish(Player player, StockSpec stock) {
        var types = CompanySpecialEventCatalog.SpecialType.values();
        CompanySpecialEventCatalog.SpecialType type = types[random.nextInt(types.length)];
        // 대형 사고의 절반쯤은 현장 점검 소문을 거쳐 나온다. 여기서는 예고 없는 사고만 만든다.
        if (type == CompanySpecialEventCatalog.SpecialType.DISASTER && random.nextBoolean()) {
            return;
        }
        newsService.publishSpecial(player, catalog.definition(stock, type, random));
    }
}
