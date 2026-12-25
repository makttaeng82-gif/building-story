package com.game.buildingstory.service;

import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StockOwnerRiskResolutionTests {
    @ParameterizedTest
    @CsvSource({
            "99, 99,    0,    0, false",
            " 0, 15, -600, -180, false",
            " 0, 14, -900, -350, true"
    })
    void resolvesOwnerRiskWithoutChangingUnrelatedCompanies(
            int confirmationRoll, int severityRoll, int totalPriceImpact, int revenueImpact,
            boolean replacesChiefExecutive
    ) {
        var player = new Player("owner-risk-resolution", "hash");
        var catalog = new StockCompanyNewsCatalog(new StockCatalog());
        var definition = catalog.all().stream().filter(event -> event.key().equals("bytecore-owner-risk"))
                .findFirst().orElseThrow();
        var article = new StockNewsArticle(player, definition, definition.variants().getFirst(), player.getElapsedDays());
        var news = mock(StockNewsArticleRepository.class);
        var finances = mock(ListedCompanyFinancialService.class);
        var listedCompanies = mock(ListedCompanyRepository.class);
        var company = new ListedCompany(player, "bytecore", 100, 60, 20, 20, 0, 0);
        var other = new ListedCompany(player, "neonsoft", 100, 60, 20, 20, 0, 0);
        var random = mock(Random.class);
        when(random.nextInt(100)).thenReturn(confirmationRoll, severityRoll, 10);
        when(news.findByPlayerAndResolvedFalseAndResolutionElapsedDaysLessThanEqual(player, player.getElapsedDays()))
                .thenReturn(List.of(article));
        when(listedCompanies.findByPlayerAndStockKey(player, "bytecore")).thenReturn(Optional.of(company));
        when(listedCompanies.findByPlayer(player)).thenReturn(List.of(company, other));
        var service = new StockCompanyNewsService(catalog, news, finances, mock(StockUniverseService.class),
                listedCompanies, new StockCompanyOverviewCatalog(), mock(CompanyStandingService.class), random);

        service.publishDueNews(player);

        var followUp = ArgumentCaptor.forClass(StockNewsArticle.class);
        verify(news).save(followUp.capture());
        assertThat(article.isResolved()).isTrue();
        assertThat(followUp.getValue().getPriceImpactBasisPoints()).isEqualTo(totalPriceImpact - article.getPriceImpactBasisPoints());
        assertThat(followUp.getValue().getFinancialImpactBasisPoints()).isEqualTo(revenueImpact);
        assertThat(followUp.getValue().getRemainingPriceRefreshes()).isEqualTo(1);
        assertThat(followUp.getValue().isSpecialEvent()).isEqualTo(replacesChiefExecutive);
        if (replacesChiefExecutive) {
            assertThat(company.getChiefExecutiveOverride()).isNotBlank().isNotEqualTo("한도윤");
            assertThat(followUp.getValue().getFirstParagraph()).contains("한도윤", company.getChiefExecutiveOverride());
        } else {
            assertThat(company.getChiefExecutiveOverride()).isNull();
        }
        assertThat(other.getChiefExecutiveOverride()).isNull();
        if (revenueImpact == 0) {
            verifyNoInteractions(finances);
        } else {
            verify(finances).applyCompanyNews(player, "bytecore", revenueImpact == -350
                    ? new StockCompanyFinancialEffect(-350, 180, -300, 0) : definition.financialEffect());
        }
    }
}
