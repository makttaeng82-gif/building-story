package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyListing;
import com.game.buildingstory.domain.CompanyListingStatus;
import com.game.buildingstory.domain.CompanyNewsArticle;
import com.game.buildingstory.domain.CompanyNewsCategory;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.CompanyListingRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerCompanyStockNewsBridgeServiceTests {
    @Mock private CompanyListingRepository listingRepository;
    @Mock private StockNewsArticleRepository stockNewsRepository;
    @Mock private PlayerCompany company;
    @Mock private Player player;
    @Mock private CompanyListing listing;

    private PlayerCompanyStockNewsBridgeService service;
    private CompanyNewsArticle source;

    @BeforeEach
    void setUp() {
        service = new PlayerCompanyStockNewsBridgeService(listingRepository, stockNewsRepository);
        when(company.getPlayer()).thenReturn(player);
        source = new CompanyNewsArticle(
                company,
                "product-12-model-upgrade",
                CompanyNewsCategory.PRODUCT,
                "플레이어 AI, 모델 개선 완료",
                "신규 모델이 상용 서비스에 반영됐다.",
                "회사 공시",
                12
        );
    }

    /** 괄호가 겹치면 능력치 증감이 주식 기사에 그대로 남는다. */
    @Test
    void branchAndHeadquartersEffectsHaveNoInnerParentheses() {
        for (var region : com.game.buildingstory.domain.CompanyOverseasRegion.values()) {
            for (int level = 2; level <= 3; level++) {
                assertThat(region.levelEffectSummary(level)).doesNotContain("(");
            }
        }
        for (var tier : com.game.buildingstory.domain.CompanyHeadquartersTier.values()) {
            assertThat(tier.getSummary()).doesNotContain("(");
        }
    }

    @Test
    void unlistedCompanyNewsIsNotPublishedToStockMarket() {
        when(listingRepository.findByCompany(company)).thenReturn(Optional.empty());

        service.publish(source, StockNewsDirection.POSITIVE, 80, 1);

        verify(stockNewsRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void listedCompanyNewsIsPublishedOnceWithPlayerStockKey() {
        when(listingRepository.findByCompany(company)).thenReturn(Optional.of(listing));
        when(listing.getStatus()).thenReturn(CompanyListingStatus.LISTED);
        when(company.getPlayer()).thenReturn(player);
        when(company.getCompanyName()).thenReturn("플레이어 AI");
        when(stockNewsRepository.existsByPlayerAndEventKey(
                player, "player-company:product-12-model-upgrade")).thenReturn(false);

        service.publish(source, StockNewsDirection.POSITIVE, 80, 1);

        ArgumentCaptor<StockNewsArticle> captor = ArgumentCaptor.forClass(StockNewsArticle.class);
        verify(stockNewsRepository).save(captor.capture());
        StockNewsArticle article = captor.getValue();
        assertThat(article.getStockKey()).isEqualTo(CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY);
        assertThat(article.getCategory()).isEqualTo(StockNewsCategory.COMPANY);
        assertThat(article.getDirection()).isEqualTo(StockNewsDirection.POSITIVE);
        assertThat(article.getPriceImpactBasisPoints()).isEqualTo(80);
        assertThat(article.getRemainingPriceRefreshes()).isEqualTo(1);
        assertThat(article.isResolved()).isTrue();
    }

    @Test
    void publishedArticleReceivesDividendUpdateWithoutBeingDuplicated() {
        var article = new StockNewsArticle(player, "player-company:" + source.getEventKey(), "performance", "IT",
                "player-company", "플레이어 AI", StockNewsDirection.NEUTRAL, "회사 공시", source.getTitle(),
                source.getBody(), "", 0, 0);
        article.markRead();
        when(stockNewsRepository.findFirstByPlayerAndEventKeyOrderByIdDesc(
                player, "player-company:" + source.getEventKey())).thenReturn(Optional.of(article));
        source.appendUpdate("주당 배당금 120원으로 확정됐다.");

        service.publishDividendUpdate(source, 17, 120);
        assertThat(article.getFirstParagraph()).contains("주당 배당금 120원");
        assertThat(article.getDividendUpdateElapsedDay()).isEqualTo(17);
        assertThat(article.getDividendPriceAdjustment()).isEqualTo(120L);
        assertThat(article.isRead()).isFalse();
        verify(stockNewsRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void duplicateCompanyEventIsNotPublishedTwice() {
        when(listingRepository.findByCompany(company)).thenReturn(Optional.of(listing));
        when(listing.getStatus()).thenReturn(CompanyListingStatus.LISTED);
        when(company.getPlayer()).thenReturn(player);
        when(stockNewsRepository.existsByPlayerAndEventKey(
                player, "player-company:product-12-model-upgrade")).thenReturn(true);

        service.publish(source, StockNewsDirection.POSITIVE, 80, 1);

        verify(stockNewsRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void stockArticleDropsGameStatsAndImpactVerdict() {
        when(listingRepository.findByCompany(company)).thenReturn(Optional.of(listing));
        when(listing.getStatus()).thenReturn(CompanyListingStatus.LISTED);
        when(company.getCompanyName()).thenReturn("플레이어 AI");
        var stats = new CompanyNewsArticle(company, "a", CompanyNewsCategory.PRODUCT, "제목",
                "개발자 호평이 이어졌다. (브랜드 +1.5 · 마케팅 +4.0)", "회사 공시", 12);
        var external = new CompanyNewsArticle(company, "b", CompanyNewsCategory.INFRASTRUCTURE, "제목",
                "이용료를 올렸다. 경영 영향: 부정적 영향 예상.", "회사 공시", 12);

        service.publish(stats, StockNewsDirection.POSITIVE, 40, 1);
        service.publish(external, StockNewsDirection.NEGATIVE, 60, 1);

        ArgumentCaptor<StockNewsArticle> captor = ArgumentCaptor.forClass(StockNewsArticle.class);
        verify(stockNewsRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(StockNewsArticle::getFirstParagraph)
                .containsExactly("개발자 호평이 이어졌다.", "이용료를 올렸다.");
    }
}
