package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContractStatus;
import com.game.buildingstory.domain.CompanyListingStatus;
import com.game.buildingstory.domain.CompanyServiceIncidentStatus;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCustomerContractRepository;
import com.game.buildingstory.repo.CompanyListingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** 회사 주요 업무 슬롯을 지금 어떤 일이 몇 개씩 쓰는지 알려 준다. */
@Service
public class CompanyMajorWorkUsageService {
    private final CompanyProductProjectService productProjectService;
    private final CompanyShortTermProjectService shortTermProjectService;
    private final CompanyServiceIncidentService incidentService;
    private final CompanyComputeConstructionService constructionService;
    private final CompanyCustomerContractRepository contractRepository;
    private final CompanyListingRepository listingRepository;

    public CompanyMajorWorkUsageService(
            CompanyProductProjectService productProjectService,
            CompanyShortTermProjectService shortTermProjectService,
            CompanyServiceIncidentService incidentService,
            CompanyComputeConstructionService constructionService,
            CompanyCustomerContractRepository contractRepository,
            CompanyListingRepository listingRepository
    ) {
        this.productProjectService = productProjectService;
        this.shortTermProjectService = shortTermProjectService;
        this.incidentService = incidentService;
        this.constructionService = constructionService;
        this.contractRepository = contractRepository;
        this.listingRepository = listingRepository;
    }

    /** 예: "제품 개선 「추론 모델 고도화」 1개, 단기사업 「기업 교육용 AI 솔루션」 1개" */
    @Transactional(readOnly = true)
    public String describe(PlayerCompany company) {
        List<String> works = new ArrayList<>();
        productProjectService.activeProject(company).ifPresent(project ->
                works.add("제품 개선 「" + project.getImprovementType().getDisplayName() + "」 1개"));
        shortTermProjectService.activeProject(company).ifPresent(project ->
                works.add("단기사업 「" + project.getName() + "」 1개"));
        CompanyReadCache.forCompany(company.getId(), "contracts",
                        () -> contractRepository.findByCompanyOrderByIdDesc(company)).stream()
                .filter(contract -> contract.getStatus() == CompanyCustomerContractStatus.BUILDING)
                .forEach(contract -> works.add(contract.getClientName() + " 구축 2개"));
        incidentService.activeIncident(company)
                .filter(incident -> incident.getStatus() == CompanyServiceIncidentStatus.RESPONSE_IN_PROGRESS)
                .ifPresent(incident -> works.add("서비스 장애 대응 2개"));
        constructionService.activeConstruction(company).ifPresent(construction ->
                works.add(construction.displayName() + " 1개"));
        int organizationSlots = (company.getOrganizationUpgradeHrAllocation() > 0 ? 1 : 0)
                + (company.getOrganizationUpgradeStrategyAllocation() > 0 ? 1 : 0);
        if (organizationSlots > 0) {
            works.add("조직관리 시스템 구축 " + organizationSlots + "개");
        }
        CompanyReadCache.forCompany(company.getId(), "listing", () -> listingRepository.findByCompany(company))
                .filter(listing -> listing.getStatus() == CompanyListingStatus.PREPARING
                        || listing.getStatus() == CompanyListingStatus.READY)
                .ifPresent(listing -> works.add("상장 준비 1개"));
        return String.join(", ", works);
    }
}
