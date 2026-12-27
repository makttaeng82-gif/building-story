package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractStatus;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyOrganizationSystem;
import com.game.buildingstory.domain.CompanyShortTermProject;
import com.game.buildingstory.domain.CompanyShortTermProjectRisk;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyOutlookViewTests {
    private final MoneyText moneyText = new MoneyText();
    private final PlayerCompany company = new PlayerCompany(new Player("outlook", "hash"), "테스트AI", "AI플랫폼",
            1_000_000_000L, 1_000_000_000L, 10_000_000L, 1);

    @Test
    void netIsTheDifferenceOfTheAmountsOnScreen() {
        assertThat(values(CompanyOutlookView.earning(moneyText, 1_240_000_000L, 5_670_000_000L, "")))
                .containsExactly("-12억원", "+57억원", "+45억원");
        assertThat(values(CompanyOutlookView.earning(moneyText, 30_000_000L, 90_000_000L, "")))
                .containsExactly("-3000만원", "+9000만원", "+6000만원");
        CompanyOutlookView loss = CompanyOutlookView.earning(moneyText, 90_000_000L, 30_000_000L, "");
        assertThat(loss.cells().getLast()).isEqualTo(new CompanyOutlookView.Cell("남는 돈 (세금 전)", "-6000만원", "loss"));
    }

    @Test
    void shortTermRevenueMatchesWhatIsActuallyPaid() {
        CompanyShortTermProject project = new CompanyShortTermProject(
                company, "test", "테스트 사업", 1, 100, 500_000_000L, 1_000_000_000L);
        long expected = project.expectedRevenue(73);
        project.accept(100);
        project.advanceWorkMonth(73);
        project.applyPostCompletionRisk(CompanyShortTermProjectRisk.NONE);
        long paid = 0;
        for (int month = 0; month < 3; month++) {
            paid += project.currentRevenue();
            project.advanceRevenueMonth();
        }
        assertThat(expected).isEqualTo(paid);
    }

    @Test
    void contractOutlookMatchesTheWholeContract() {
        CompanyCustomerContract contract = new CompanyCustomerContract(
                company, "test", "고객사", "구축", CompanyCustomerContractType.NORMAL, 1, 430, 72, 64,
                120, 60, 20_000_000_000L, 12_000_000_000L, 5_000_000_000L, 12, 6);
        CompanyOutlookView view = new CompanyClientBoardAssembler(null, null, null, null, moneyText)
                .outlook(company, contract, null, 3);

        long cost = 0;
        long income = 0;
        int settlements = 0;
        contract.accept(40, 20);
        while (contract.getStatus() != CompanyCustomerContractStatus.RENEWAL_OFFERED) {
            settlements++;
            cost += contract.currentCost();
            income += contract.currentRevenue();
            switch (contract.getStatus()) {
                case BUILDING -> contract.advanceBuildMonth(true);
                case COMPLETION_PAYMENT -> contract.activate();
                default -> contract.advanceActiveMonth(false);
            }
        }
        assertThat(values(view)).containsExactly("-" + moneyText.format(cost), "+" + moneyText.format(income),
                "+" + moneyText.format(income - cost));
        assertThat(settlements).isEqualTo(16);
        assertThat(view.line()).isEqualTo("총 약 16개월 · 구축 3개월과 납품 1개월 뒤 12개월 동안 매월 +43억원");
    }

    @Test
    void organizationUpgradeShowsWhatIsPaidFirstAndEachMonth() {
        CompanyOrganizationSystem next = CompanyOrganizationSystem.values()[1];
        CompanyOutlookView view = CompanyOutlookView.organizationUpgrade(moneyText, CompanyOrganizationSystem.values()[0], next);
        assertThat(view.cells()).extracting(CompanyOutlookView.Cell::label).containsExactly("쓰는 돈", "걸리는 기간", "관리 한도");
        assertThat(view.line()).contains("시작할 때 " + moneyText.format(next.getConstructionCost() * 30 / 100));
    }

    private static List<String> values(CompanyOutlookView view) {
        return view.cells().stream().map(CompanyOutlookView.Cell::value).toList();
    }
}
