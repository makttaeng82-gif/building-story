package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Random;

/**
 * 2년에 한 번, 기업 하나에만 초대형 이벤트를 발행한다.
 *
 * <p>일반 뉴스 상한과 분리된 가격 충격을 쓰며, 기업별 2년 쿨다운만 적용한다.
 * 어닝 발표가 가까우면 어닝 유형, 아니면 제품·사고·오너리스크 유형을 고른다.</p>
 */
@Service
@Transactional
public class CompanySpecialEventService {
    private static final int COOLDOWN_DAYS = 730;
    private static final int TRIGGER_CHANCE_PERCENT = 3;
    private static final int EARNINGS_WINDOW_DAYS = 15;

    private final StockUniverseService stockUniverseService;
    private final StockNewsArticleRepository articleRepository;
    private final ListedCompanyRepository listedCompanyRepository;
    private final StockCompanyNewsService newsService;
    private final CompanySpecialEventCatalog catalog;
    private final Random random = new Random();

    public CompanySpecialEventService(
            StockUniverseService stockUniverseService,
            StockNewsArticleRepository articleRepository,
            ListedCompanyRepository listedCompanyRepository,
            StockCompanyNewsService newsService,
            CompanySpecialEventCatalog catalog
    ) {
        this.stockUniverseService = stockUniverseService;
        this.articleRepository = articleRepository;
        this.listedCompanyRepository = listedCompanyRepository;
        this.newsService = newsService;
        this.catalog = catalog;
    }

    public void afterPriceUpdate(Player player) {
        if (random.nextInt(100) >= TRIGGER_CHANCE_PERCENT) {
            return;
        }
        int cutoff = player.getElapsedDays() - COOLDOWN_DAYS;
        List<StockSpec> eligible = stockUniverseService.stocks(player).stream()
                .filter(stock -> !stockUniverseService.isPlayerCompany(stock.key()))
                .filter(stock -> !articleRepository
                        .existsByPlayerAndStockKeyAndSpecialEventTrueAndPublishedElapsedDaysGreaterThanEqual(
                                player, stock.key(), cutoff))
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
        StockSpec spec = stockUniverseService.stocks(player).stream()
                .filter(candidate -> candidate.key().equals(stockKey))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("상장되지 않은 종목입니다: " + stockKey));
        if (articleRepository.existsByPlayerAndStockKeyAndSpecialEventTrueAndPublishedElapsedDaysGreaterThanEqual(
                player, stockKey, player.getElapsedDays() - COOLDOWN_DAYS)) {
            return false;
        }
        newsService.publishSpecial(player, catalog.definition(spec, type, random));
        return true;
    }

    private void publish(Player player, StockSpec stock) {
        boolean earningsWindow = listedCompanyRepository.findByPlayerAndStockKey(player, stock.key())
                .map(ListedCompany::getNextEarningsElapsedDay)
                .map(day -> day - player.getElapsedDays() <= EARNINGS_WINDOW_DAYS)
                .orElse(false);
        CompanySpecialEventCatalog.SpecialType type;
        if (earningsWindow) {
            type = random.nextBoolean()
                    ? CompanySpecialEventCatalog.SpecialType.EARNINGS_UP
                    : CompanySpecialEventCatalog.SpecialType.EARNINGS_DOWN;
        } else {
            CompanySpecialEventCatalog.SpecialType[] types = {
                    CompanySpecialEventCatalog.SpecialType.PRODUCT_BOOM,
                    CompanySpecialEventCatalog.SpecialType.DISASTER,
                    CompanySpecialEventCatalog.SpecialType.OWNER_CRISIS
            };
            type = types[random.nextInt(types.length)];
        }
        newsService.publishSpecial(player, catalog.definition(stock, type, random));
    }
}
