package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCustomerContractRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyCustomerContractListingBenefitTests {
    @Mock private PlayerRepository playerRepository;
    @Mock private PlayerCompanyRepository companyRepository;
    @Mock private CompanyCustomerContractRepository contractRepository;
    @Mock private OwnedStockRepository ownedStockRepository;
    @Mock private ListedCompanyRepository listedCompanyRepository;
    @Mock private CompanyGrowthService growthService;
    @Mock private CompanyExternalEventService externalEventService;
    @Mock private CompanyListingBenefitService listingBenefitService;
    @Mock private PlayerCompany company;

    @InjectMocks private CompanyClientService service;

    @Test
    void listingAndRegulationChangeTheClientConditions() {
        var none = new CompanyListingBenefitService.ContractRequirementReduction(0, 0, 0);
        when(growthService.stage(company)).thenReturn(CompanyGrowthStage.LARGE);
        when(externalEventService.contractSecurityRequirementBonus(company)).thenReturn(10);
        when(listingBenefitService.contractRequirementReduction(eq(company), any())).thenReturn(none);
        when(listingBenefitService.contractRequirementReduction(company, CompanyCustomerContractType.LARGE))
                .thenReturn(new CompanyListingBenefitService.ContractRequirementReduction(10, 2, 2));

        var states = service.clientStates(company);
        var large = states.stream().filter(state -> state.client().key().equals("marketway-commerce-ai"))
                .findFirst().orElseThrow().conditions();

        assertThat(large.requiredBenchmark()).isEqualTo(990);
        assertThat(large.requiredStability()).isEqualTo(78);
        assertThat(large.requiredSecurity()).isEqualTo(84);
    }
}
