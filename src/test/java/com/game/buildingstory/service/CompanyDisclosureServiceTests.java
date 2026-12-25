package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.web.MoneyText;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CompanyDisclosureServiceTests {
    @Mock private CompanyNewsService newsService;
    @Mock private PlayerCompany company;
    @Mock private Player player;
    @Mock private CompanyCustomerContract contract;

    private CompanyDisclosureService service;

    @BeforeEach
    void setUp() {
        service = new CompanyDisclosureService(newsService, new MoneyText());
        when(company.getPlayer()).thenReturn(player);
        when(player.getElapsedDays()).thenReturn(700);
        when(company.getCompanyName()).thenReturn("플레이어AI");
        when(company.getMonthlyRecurringRevenue()).thenReturn(100_000_000_000L);
        when(contract.getId()).thenReturn(7L);
        when(contract.getClientName()).thenReturn("한빛은행");
        when(contract.getContractType()).thenReturn(CompanyCustomerContractType.LARGE);
        when(contract.getMonthlyFee()).thenReturn(10_000_000_000L);
    }

    @Test
    void contractMovesThePriceByItsShareOfRecurringRevenue() {
        service.contractWon(company, contract);
        assertPublished("contract-won-7", StockNewsDirection.POSITIVE, 100, "한빛은행과 대형계약 체결", "10.0%");
    }

    @Test
    void losingAContractHurtsMoreThanWinningIt() {
        service.contractLost(company, contract, "약속한 서비스 품질을 두 번 지키지 못했다.");
        assertPublished("contract-lost-7", StockNewsDirection.NEGATIVE, -150, "한빛은행 대형계약 종료", "두 번 지키지 못했다");
    }

    @Test
    void hugeAndTinyContractsStayWithinBounds() {
        when(contract.getMonthlyFee()).thenReturn(90_000_000_000L);
        service.contractWon(company, contract);
        assertPublished("contract-won-7", StockNewsDirection.POSITIVE, 200, "체결", "90.0%");
        org.mockito.Mockito.clearInvocations(newsService);
        when(contract.getMonthlyFee()).thenReturn(10_000_000L);
        service.contractWon(company, contract);
        assertPublished("contract-won-7", StockNewsDirection.POSITIVE, 20, "체결", "0.0%");
    }

    @Test
    void trialContractIsNotDisclosed() {
        when(contract.getContractType()).thenReturn(CompanyCustomerContractType.TRIAL);
        service.contractWon(company, contract);
        service.contractLost(company, contract, "");
        verifyNoInteractions(newsService);
    }

    @Test
    void suspensionNamesTheUnpaidBond() {
        when(company.getUnpaidSettlementAmount()).thenReturn(30_000_000_000L);
        when(company.getUnpaidBondPrincipalAmount()).thenReturn(20_000_000_000L);
        service.suspended(company);
        assertPublished("suspended-700", StockNewsDirection.NEGATIVE, -800, "회사채 상환 실패로 운영 중단", "200억");
    }

    /** 시장 유통 주식이 모자라 적게 소각되면 실제로 없앤 만큼만 알린다. */
    @Test
    void buybackReportsTheShareActuallyCancelled() {
        when(company.getIssuedShares()).thenReturn(995_000L);
        service.sharesCancelled(company, 5_000, 1_000_000_000L);
        assertPublished("buyback-700-995000", StockNewsDirection.POSITIVE, 15, "자사주 0.5% 매입·소각", "5,000주");
    }

    @Test
    void promotionShowsTheRevenueThatMetTheRequirement() {
        when(company.getGrowthStage()).thenReturn(CompanyGrowthStage.LARGE);
        service.promoted(company, 160_000_000_000L);
        assertPublished("promoted-LARGE", StockNewsDirection.POSITIVE, 150, "대기업으로 도약", "1600억");
    }

    private void assertPublished(String key, StockNewsDirection direction, int basisPoints, String title, String body) {
        var titles = ArgumentCaptor.forClass(String.class);
        var bodies = ArgumentCaptor.forClass(String.class);
        verify(newsService).recordCustomCompanyNews(eq(company), eq(key), any(), titles.capture(), bodies.capture(),
                any(), eq(direction), eq(basisPoints));
        assertThat(titles.getValue()).startsWith("플레이어AI, ").contains(title);
        assertThat(bodies.getValue()).contains(body);
    }
}
