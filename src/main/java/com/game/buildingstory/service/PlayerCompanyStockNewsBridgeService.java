package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyListingStatus;
import com.game.buildingstory.domain.CompanyNewsArticle;
import com.game.buildingstory.repo.CompanyListingRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** 상장 후 발생한 실제 기업뉴스만 해당 플레이어의 주식 뉴스로 전달한다. */
@Service
public class PlayerCompanyStockNewsBridgeService {
    private static final String EVENT_PREFIX = "player-company:";

    private final CompanyListingRepository listingRepository;
    private final StockNewsArticleRepository stockNewsRepository;

    public PlayerCompanyStockNewsBridgeService(
            CompanyListingRepository listingRepository,
            StockNewsArticleRepository stockNewsRepository
    ) {
        this.listingRepository = listingRepository;
        this.stockNewsRepository = stockNewsRepository;
    }

    @Transactional
    public void publish(
            CompanyNewsArticle source,
            StockNewsDirection direction,
            int absolutePriceImpactBasisPoints,
            int durationRefreshes
    ) {
        var company = source.getCompany();
        boolean listed = listingRepository.findByCompany(company)
                .filter(listing -> listing.getStatus() == CompanyListingStatus.LISTED)
                .isPresent();
        if (!listed) {
            return;
        }

        String eventKey = EVENT_PREFIX + source.getEventKey();
        if (stockNewsRepository.existsByPlayerAndEventKey(company.getPlayer(), eventKey)) {
            return;
        }

        stockNewsRepository.save(new com.game.buildingstory.domain.StockNewsArticle(
                company.getPlayer(),
                eventKey,
                EVENT_PREFIX + source.getCategory().name().toLowerCase(Locale.ROOT),
                "IT",
                CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY,
                company.getCompanyName(),
                direction,
                source.getSource(),
                source.getTitle(),
                marketBody(source.getBody()),
                "",
                direction.signed(absolutePriceImpactBasisPoints),
                durationRefreshes
        ));
    }

    @Transactional
    public void publishDividendUpdate(CompanyNewsArticle source, int elapsedDay, long priceAdjustment) {
        var company = source.getCompany();
        var player = company.getPlayer();
        String key = EVENT_PREFIX + source.getEventKey();
        var published = stockNewsRepository.findFirstByPlayerAndEventKeyOrderByIdDesc(player, key);
        if (published.isEmpty()) {
            publish(source, StockNewsDirection.NEUTRAL, 0, 0);
            published = stockNewsRepository.findFirstByPlayerAndEventKeyOrderByIdDesc(player, key);
            published.ifPresent(article -> article.restorePublicationDay(source.getOccurredElapsedDay(
                    company.getEstablishedElapsedDay(), player.getElapsedDays(), company.getMarketMonthsProcessed())));
        }
        published.ifPresent(article -> article.recordDividendUpdate(marketBody(source.getBody()), elapsedDay, priceAdjustment));
    }

    /** 회사 화면에만 필요한 능력치 증감과 영향 판정은 주식 기사에서 뺀다. */
    private static String marketBody(String body) {
        return body.split(CompanyExternalEventService.IMPACT_LABEL)[0]
                .replaceAll("\\s*\\([^()]*[+-]\\d[^()]*\\)", "");
    }
}
