package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.service.CompanyCustomerContractService.ContractStep;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 급한 문제가 없을 때 바로 할 수 있는 일 하나를 고른다. */
@Service
public class CompanyNextStepService {
    /** 지금 정할 일이 없을 때의 제목. */
    public static final String WAITING = "지금은 기다리면 됩니다";

    private final CompanyProductProjectService productProjectService;
    private final CompanyCustomerContractService contractService;
    private final CompanyShortTermProjectService shortTermProjectService;
    private final CompanyWorkforceService workforceService;

    public CompanyNextStepService(CompanyProductProjectService productProjectService,
                                  CompanyCustomerContractService contractService,
                                  CompanyShortTermProjectService shortTermProjectService,
                                  CompanyWorkforceService workforceService) {
        this.productProjectService = productProjectService;
        this.contractService = contractService;
        this.shortTermProjectService = shortTermProjectService;
        this.workforceService = workforceService;
    }

    @Transactional(readOnly = true)
    public ContractStep nextStep(PlayerCompany company) {
        if (productProjectService.canStart(company)) {
            return new ContractStep("제품 개선 방향을 고르세요",
                    "급한 문제가 없습니다. 제품이 좋아지면 가입하려는 이용자가 늘어납니다. " + productCost(company),
                    "제품 개선 고르기", "core-product:product");
        }
        if (contractService.offeredContracts(company).stream()
                .anyMatch(contract -> contractService.canAccept(company, contract))) {
            return new ContractStep("기업계약 제안이 와 있습니다",
                    "급한 문제가 없습니다. 조건을 보고 수락할지 정하세요.", "제안 보기", "contracts");
        }
        var readyClient = contractService.readyClientName(company);
        if (readyClient.isPresent()) {
            return new ContractStep(readyClient.get() + ", 지금 계약할 수 있습니다",
                    "급한 문제가 없습니다. 조건을 모두 채웠으니 계약하면 바로 구축을 시작합니다.", "계약하러 가기", "contracts");
        }
        if (!shortTermProjectService.offeredProjects(company).isEmpty()
                && shortTermProjectService.canStartProject(company)) {
            return new ContractStep("단기사업 제안이 와 있습니다",
                    "급한 문제가 없습니다. 조건을 보고 수락할지 정하세요.", "제안 보기", "projects");
        }
        if (productProjectService.activeProject(company).isPresent()) {
            return new ContractStep(WAITING,
                    "제품을 개선하는 중입니다. 매달 정산할 때 작업이 진행됩니다.", "진행 상황 보기", "core-product:product");
        }
        boolean shortTermRunning = shortTermProjectService.activeProject(company).isPresent();
        return new ContractStep(WAITING, "진행 중인 일이 끝나면 새 일을 시작할 수 있습니다.",
                shortTermRunning ? "단기사업 보기" : "기업계약 보기", shortTermRunning ? "projects" : "contracts");
    }

    /** 시작하자마자 과부하 경고가 뜨는 경우를 미리 알린다. */
    private String productCost(PlayerCompany company) {
        var load = workforceService.departmentLoad(company, CompanyDepartmentType.AI_DEVELOPMENT);
        long percent = Math.round((load.totalWorkload() + productProjectService.availableMonthlyWork(company))
                * 100.0 / load.capacity());
        return percent < 100 ? "따로 드는 비용은 없습니다."
                : "따로 드는 비용은 없지만 AI개발팀 업무가 " + percent + "%까지 차므로 인력도 함께 늘리세요.";
    }
}
