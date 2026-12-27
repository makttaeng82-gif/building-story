package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyLaunchDirection;
import com.game.buildingstory.domain.CompanyLaunchEvent;
import com.game.buildingstory.domain.CompanyPrototypeResponse;
import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyDevelopmentBudgetPolicy;
import com.game.buildingstory.domain.CompanyDevelopmentDirection;
import com.game.buildingstory.domain.CompanyMarketingBudgetPolicy;
import com.game.buildingstory.domain.CompanyProductImprovementType;
import com.game.buildingstory.domain.CompanyServiceIncidentResolution;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.CompanyShortTermProjectRiskResolution;
import com.game.buildingstory.service.CompanyComputeConstructionService;
import com.game.buildingstory.service.ActionResult;
import com.game.buildingstory.service.CompanyClientService;
import com.game.buildingstory.service.CompanyCustomerContractService;
import com.game.buildingstory.service.CompanyDepartmentService;
import com.game.buildingstory.service.CompanyFinanceService;
import com.game.buildingstory.service.CompanyGrowthService;
import com.game.buildingstory.service.CompanyInfrastructureService;
import com.game.buildingstory.service.CompanyDepartmentActionService;
import com.game.buildingstory.service.CompanyDilemmaService;
import com.game.buildingstory.service.CompanyRivalCardService;
import com.game.buildingstory.service.CompanyIpoService;
import com.game.buildingstory.service.CompanyNewsService;
import com.game.buildingstory.service.CompanyOrganizationService;
import com.game.buildingstory.service.CompanyProductProjectService;
import com.game.buildingstory.service.CompanyReadCache;
import com.game.buildingstory.service.CompanyReportingService;
import com.game.buildingstory.service.CompanyServiceIncidentService;
import com.game.buildingstory.service.CompanySettlementService;
import com.game.buildingstory.service.CompanyShortTermProjectService;
import com.game.buildingstory.service.CompanyTutorialService;
import com.game.buildingstory.service.CompanyWorkforceService;
import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.PlayerCompanyService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;

@Controller
public class CompanyController {
    private static final String DUPLICATE_COMMAND = "같은 기업 명령의 중복 제출을 차단함";
    private final GameService gameService;
    private final PlayerCompanyService playerCompanyService;
    private final CompanyTutorialService companyTutorialService;
    private final CompanySettlementService companySettlementService;
    private final CompanyWorkforceService companyWorkforceService;
    private final CompanyInfrastructureService companyInfrastructureService;
    private final CompanyProductProjectService companyProductProjectService;
    private final CompanyComputeConstructionService companyComputeConstructionService;
    private final CompanyShortTermProjectService companyShortTermProjectService;
    private final CompanyCustomerContractService companyCustomerContractService;
    private final CompanyClientService companyClientService;
    private final CompanyClientBoardAssembler companyClientBoardAssembler;
    private final CompanyServiceIncidentService companyServiceIncidentService;
    private final CompanyNewsService companyNewsService;
    private final CompanyReportingService companyReportingService;
    private final CompanyGrowthService companyGrowthService;
    private final CompanyDepartmentService companyDepartmentService;
    private final CompanyOrganizationService companyOrganizationService;
    private final CompanyFinanceService companyFinanceService;
    private final CompanyIpoService companyIpoService;
    private final CompanyDilemmaService companyDilemmaService;
    private final CompanyRivalCardService companyRivalCardService;
    private final CompanyDepartmentActionService companyDepartmentActionService;

    public CompanyController(
            GameService gameService,
            PlayerCompanyService playerCompanyService,
            CompanyTutorialService companyTutorialService,
            CompanySettlementService companySettlementService,
            CompanyWorkforceService companyWorkforceService,
            CompanyInfrastructureService companyInfrastructureService,
            CompanyProductProjectService companyProductProjectService,
            CompanyComputeConstructionService companyComputeConstructionService,
            CompanyShortTermProjectService companyShortTermProjectService,
            CompanyCustomerContractService companyCustomerContractService,
            CompanyClientService companyClientService,
            CompanyClientBoardAssembler companyClientBoardAssembler,
            CompanyServiceIncidentService companyServiceIncidentService,
            CompanyNewsService companyNewsService,
            CompanyReportingService companyReportingService,
            CompanyGrowthService companyGrowthService,
            CompanyDepartmentService companyDepartmentService,
            CompanyOrganizationService companyOrganizationService,
            CompanyFinanceService companyFinanceService,
            CompanyIpoService companyIpoService,
            CompanyDilemmaService companyDilemmaService,
            CompanyRivalCardService companyRivalCardService,
            CompanyDepartmentActionService companyDepartmentActionService
    ) {
        this.gameService = gameService;
        this.playerCompanyService = playerCompanyService;
        this.companyTutorialService = companyTutorialService;
        this.companySettlementService = companySettlementService;
        this.companyWorkforceService = companyWorkforceService;
        this.companyInfrastructureService = companyInfrastructureService;
        this.companyProductProjectService = companyProductProjectService;
        this.companyComputeConstructionService = companyComputeConstructionService;
        this.companyShortTermProjectService = companyShortTermProjectService;
        this.companyCustomerContractService = companyCustomerContractService;
        this.companyClientService = companyClientService;
        this.companyClientBoardAssembler = companyClientBoardAssembler;
        this.companyServiceIncidentService = companyServiceIncidentService;
        this.companyNewsService = companyNewsService;
        this.companyReportingService = companyReportingService;
        this.companyGrowthService = companyGrowthService;
        this.companyDepartmentService = companyDepartmentService;
        this.companyOrganizationService = companyOrganizationService;
        this.companyFinanceService = companyFinanceService;
        this.companyIpoService = companyIpoService;
        this.companyDilemmaService = companyDilemmaService;
        this.companyRivalCardService = companyRivalCardService;
        this.companyDepartmentActionService = companyDepartmentActionService;
    }

    @PostMapping("/companies/ipo")
    public String applyCompanyIpo(
            @RequestParam int offerPercent,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "ipo:" + offerPercent, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice", companyIpoService.apply(playerId, offerPercent));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/ipo/cancel")
    public String cancelCompanyIpo(
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "ipo:cancel", redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice", companyIpoService.cancel(playerId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/ipo/confirm")
    public String confirmCompanyIpo(
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "ipo:confirm", redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        String notice = companyIpoService.confirmListing(playerId);
        redirectAttributes.addFlashAttribute("notice", notice);
        redirectAttributes.addFlashAttribute("noticeType", "stock-ipo");
        redirectAttributes.addFlashAttribute("companyListed", notice.startsWith(CompanyIpoService.LISTED_NOTICE));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/ipo/buyback")
    public String buybackCompanyShares(
            @RequestParam(defaultValue = "2") int percent,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "ipo:buyback:" + percent, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice", companyIpoService.buybackShares(playerId, percent));
        redirectAttributes.addFlashAttribute("noticeType", "company-finance");
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/ipo/block-deal")
    public String sellCompanyBlockDeal(
            @RequestParam(defaultValue = "5") int percent,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "ipo:block-deal:" + percent, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice", companyIpoService.sellBlockDeal(playerId, percent));
        redirectAttributes.addFlashAttribute("noticeType", "company-finance");
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/projects/product")
    public String startCompanyProductProject(
            @RequestParam CompanyProductImprovementType type,
            @RequestParam(defaultValue = "BALANCED") CompanyDevelopmentDirection direction,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companyProductProjectService.start(playerId, type, direction));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/projects/product/cancel")
    public String cancelCompanyProductProject(
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companyProductProjectService.cancel(playerId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/projects/short-term")
    public String acceptCompanyShortTermProject(
            @RequestParam long projectId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyShortTermProjectService.accept(playerId, projectId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/projects/short-term/reject")
    public String rejectCompanyShortTermProject(
            @RequestParam long projectId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute(
                "notice", companyShortTermProjectService.reject(playerId, projectId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/projects/short-term/cancel")
    public String cancelCompanyShortTermProject(
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companyShortTermProjectService.cancel(playerId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/projects/short-term/risk")
    public String resolveCompanyShortTermProjectRisk(
            @RequestParam long projectId,
            @RequestParam CompanyShortTermProjectRiskResolution resolution,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyShortTermProjectService.resolveRisk(playerId, projectId, resolution));
        return "redirect:/main?view=company";
    }

    @GetMapping("/companies/clients")
    public String clients(HttpSession session, Model model) {
        PlayerCompany company = operationalCompany(session);
        try (var ignored = CompanyReadCache.openScope(company.getPlayer().getId(), company.getId())) {
            model.addAttribute("board", companyClientBoardAssembler.board(company));
        }
        return "fragments/company-clients :: content";
    }

    @GetMapping("/companies/clients/deal")
    public String clientDeal(@RequestParam String clientKey, HttpSession session, Model model) {
        PlayerCompany company = operationalCompany(session);
        try (var ignored = CompanyReadCache.openScope(company.getPlayer().getId(), company.getId())) {
            model.addAttribute("deal", companyClientBoardAssembler.deal(
                            company, clientKey, gameService.player(company.getPlayer().getId()).getElapsedDays())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        }
        return "fragments/company-clients :: deal";
    }

    private PlayerCompany operationalCompany(HttpSession session) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return playerCompanyService.company(gameService.player(playerId))
                .filter(found -> found.getTutorialStage().isOperational())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/companies/clients/negotiate")
    public String negotiateWithClient(
            @RequestParam String clientKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyCustomerContractService.negotiate(playerId, clientKey));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/clients/target")
    public String chooseTargetClient(
            @RequestParam String clientKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companyClientService.chooseTarget(playerId, clientKey));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/contracts/customer")
    public String acceptCompanyCustomerContract(
            @RequestParam long contractId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyCustomerContractService.accept(playerId, contractId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/contracts/customer/reject")
    public String rejectCompanyCustomerContract(
            @RequestParam long contractId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute(
                "notice", companyCustomerContractService.rejectOffer(playerId, contractId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/budget-policy")
    public String changeCompanyBudgetPolicy(
            @RequestParam CompanyDevelopmentBudgetPolicy developmentPolicy,
            @RequestParam CompanyMarketingBudgetPolicy marketingPolicy,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companySettlementService.changeBudgetPolicies(
                playerId, developmentPolicy, marketingPolicy));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/contracts/customer/renew")
    public String renewCompanyCustomerContract(
            @RequestParam long contractId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyCustomerContractService.renew(playerId, contractId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/contracts/customer/decline-renewal")
    public String declineCompanyCustomerContractRenewal(
            @RequestParam long contractId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyCustomerContractService.declineRenewal(playerId, contractId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/incidents/resolve")
    public String resolveCompanyServiceIncident(
            @RequestParam long incidentId,
            @RequestParam CompanyServiceIncidentResolution resolution,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyServiceIncidentService.resolveMajor(playerId, incidentId, resolution));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/incidents/response")
    public String startCompanyServiceIncidentResponse(
            @RequestParam long incidentId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyServiceIncidentService.startCriticalResponse(playerId, incidentId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/news/{articleId}/read")
    @ResponseBody
    public Map<String, Boolean> readCompanyNews(
            @PathVariable long articleId,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        return Map.of("read", playerId != null && companyNewsService.markRead(playerId, articleId));
    }

    @PostMapping("/companies/reports/{quarterSequence}/read")
    @ResponseBody
    public Map<String, Boolean> readCompanyReport(
            @PathVariable long quarterSequence,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        return Map.of("read", playerId != null
                && companyReportingService.markRead(playerId, quarterSequence));
    }

    @PostMapping("/companies/award/read")
    @ResponseBody
    public Map<String, Boolean> readCompanyAward(HttpSession session) {
        Long playerId = currentPlayerId(session);
        return Map.of("read", playerId != null && companyRivalCardService.markAwardSeen(playerId));
    }

    @PostMapping("/companies/promotion/read")
    @ResponseBody
    public Map<String, Boolean> readCompanyPromotion(HttpSession session) {
        Long playerId = currentPlayerId(session);
        return Map.of("read", playerId != null && companyGrowthService.markPromotionSeen(playerId));
    }

    @PostMapping("/companies/infrastructure/compute-construction")
    public String startCompanyComputeConstruction(HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "compute-construction", redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice", companyComputeConstructionService.startNext(playerId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies")
    public String establishCompany(
            @RequestParam String companyName,
            @RequestParam String serviceName,
            @RequestParam long investment,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute(
                "notice",
                playerCompanyService.establish(playerId, companyName, serviceName, investment)
        );
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/tutorial/team")
    public String confirmCompanyFoundingTeam(
            @RequestParam(required = false) List<String> candidateKeys,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companyTutorialService.confirmFoundingTeam(playerId, candidateKeys));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/tutorial/start")
    public String startCompanyCommercialization(
            @RequestParam(required = false) CompanyLaunchDirection direction,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companyTutorialService.startCommercialization(playerId, direction));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/tutorial/prototype")
    public String answerCompanyPrototypeTest(
            @RequestParam(required = false) CompanyPrototypeResponse response,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companyTutorialService.answerPrototypeTest(playerId, response));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/tutorial/extend")
    public String extendCompanyCommercialization(HttpSession session, RedirectAttributes redirectAttributes) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", companyTutorialService.extendCommercialization(playerId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/tutorial/launch")
    public String launchCompanyProduct(
            @RequestParam(defaultValue = "QUIET") CompanyLaunchEvent event,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyTutorialService.launch(playerId, event);
        if (result.launched()) {
            // 출시 장면이 결과를 보여 주므로 알림은 띄우지 않는다.
            redirectAttributes.addFlashAttribute("companyLaunchEvent", event);
        } else {
            redirectAttributes.addFlashAttribute("notice", result.notice());
        }
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/funding")
    public String fundCompany(
            @RequestParam long amount,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "funding:" + amount, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice", companySettlementService.contributeAndResume(playerId, amount));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/finance/dividend")
    public String decideCompanyDividend(
            @RequestParam int rate,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "dividend:" + rate, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var player = gameService.player(playerId);
        var company = playerCompanyService.company(player).orElseThrow();
        redirectAttributes.addFlashAttribute("notice", companyFinanceService.decideDividend(
                playerId, rate, companySettlementService.essentialMonthlyCost(company, player)));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/finance/investment")
    public String attractCompanyInvestment(
            @RequestParam int targetPercent,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "investment:" + targetPercent, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyFinanceService.attractInvestment(playerId, targetPercent));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/finance/bonds")
    public String issueCompanyBond(
            @RequestParam int valuationPercent,
            @RequestParam(defaultValue = "24") int maturityMonths,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "bond:" + valuationPercent + ":" + maturityMonths, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var player = gameService.player(playerId);
        long essentialMonthlyCost = player == null ? 0L : playerCompanyService.company(player)
                .map(company -> companySettlementService.essentialMonthlyCost(company, player))
                .orElse(0L);
        redirectAttributes.addFlashAttribute("notice",
                companyFinanceService.issueBond(playerId, valuationPercent, maturityMonths, essentialMonthlyCost));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/finance/bonds/{bondId}/repay")
    public String repayCompanyBond(
            @PathVariable long bondId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "bond-repay:" + bondId, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyFinanceService.repayOrdinaryBond(playerId, bondId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/finance/bonds/{bondId}/partial-repay")
    public String partialRepayCompanyBond(
            @PathVariable long bondId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "bond-partial:" + bondId, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyFinanceService.partialRepayBond(playerId, bondId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/finance/bonds/{bondId}/refinance")
    public String refinanceCompanyBond(
            @PathVariable long bondId,
            @RequestParam(defaultValue = "24") int maturityMonths,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "bond-refi:" + bondId + ":" + maturityMonths, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var player = gameService.player(playerId);
        long essentialMonthlyCost = player == null ? 0L : playerCompanyService.company(player)
                .map(company -> companySettlementService.essentialMonthlyCost(company, player))
                .orElse(0L);
        redirectAttributes.addFlashAttribute("notice",
                companyFinanceService.refinanceBond(playerId, bondId, maturityMonths, essentialMonthlyCost));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/headcount")
    public String changeCompanyHeadcount(
            @RequestParam CompanyDepartmentType departmentType,
            @RequestParam int approvedHeadcount,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyWorkforceService.changeApprovedHeadcount(playerId, departmentType, approvedHeadcount));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/departments")
    public String establishCompanyDepartment(
            @RequestParam CompanyDepartmentType departmentType,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyDepartmentService.establish(playerId, departmentType));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/hire")
    public String hireCompanyWorkforce(
            @RequestParam CompanyDepartmentType departmentType,
            @RequestParam int count,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        ActionResult result = isDuplicateCompanyCommand(session, "general-hire:" + departmentType + ":" + count)
                ? ActionResult.failure(DUPLICATE_COMMAND)
                : companyWorkforceService.requestGeneralHiresResult(playerId, departmentType, count);
        InlineActionError.report(session, redirectAttributes, "company", departmentType.name(), "hire", result);
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/organization/upgrade")
    public String upgradeCompanyOrganization(
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyOrganizationService.startNextUpgrade(playerId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/organization/automatic-hiring")
    public String toggleCompanyAutomaticHiring(
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyOrganizationService.toggleAutomaticHiring(playerId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/core-hire")
    public String hireCompanyCoreTalent(
            @RequestParam String candidateKey,
            @RequestParam(required = false) CompanyDepartmentType departmentType,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        ActionResult result = isDuplicateCompanyCommand(session, "core-hire:" + candidateKey)
                ? ActionResult.failure(DUPLICATE_COMMAND)
                : companyWorkforceService.hireCoreTalentResult(playerId, candidateKey);
        InlineActionError.report(session, redirectAttributes, "company",
                departmentType == null ? "" : departmentType.name(), "core", result);
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/team-leader")
    public String appointCompanyTeamLeader(
            @RequestParam long employeeId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyWorkforceService.appointTeamLeader(playerId, employeeId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/training")
    public String trainCompanyCoreTalent(
            @RequestParam long employeeId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "training:" + employeeId, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyWorkforceService.startTraining(playerId, employeeId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/retention")
    public String retainCompanyCoreTalent(
            @RequestParam long employeeId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyWorkforceService.offerRetentionAgreement(playerId, employeeId));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/infrastructure/cloud-plan")
    public String changeCompanyCloudPlan(
            HttpSession session,
            @RequestParam CompanyCloudPlan plan,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyInfrastructureService.requestCloudPlan(playerId, plan));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/infrastructure/reserve-capacity")
    public String purchaseCompanyReserveCapacity(
            HttpSession session,
            @RequestParam int percentage,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(
                session, "reserve-capacity:" + percentage, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice",
                companyInfrastructureService.purchaseReserveCapacity(playerId, percentage));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/quick-hire")
    public String quickHireGeneralEmployees(
            @RequestParam CompanyDepartmentType departmentType,
            @RequestParam int count,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "quick-hire:" + departmentType.name() + ":" + count, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyWorkforceService.quickHireGeneralResult(playerId, departmentType, count);
        if (result.succeeded()) {
            session.removeAttribute("companyActionError");
            redirectAttributes.addFlashAttribute("notice", result.message());
        } else {
            session.setAttribute("companyActionError", Map.of(
                    "target", departmentType.name(),
                    "action", "hire",
                    "message", result.message()
            ));
            redirectAttributes.addFlashAttribute("freshActionError", true);
        }
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/strategic-positioning")
    public String changeCompanyStrategicPositioning(
            @RequestParam String positioning,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", playerCompanyService.changeStrategicPositioning(playerId, positioning));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/interview")
    public String conductCoreEmployeeInterview(
            @RequestParam long employeeId,
            @RequestParam(defaultValue = "CANDID") String toneKey,
            @RequestParam String responseKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "core-interview:" + employeeId + ":" + toneKey + ":" + responseKey, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyWorkforceService.conductCoreInterview(playerId, employeeId, toneKey, responseKey);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/global-branch/expand")
    public String expandCompanyGlobalBranch(
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", "해외 거점 확장은 [사옥] 탭에서 3단계(협상→토지매입→건설)로 진행할 수 있습니다.");
        return "redirect:/main?view=headquarters";
    }

    @PostMapping("/companies/workforce/leader-directive")
    public String changeCompanyLeaderDirective(
            @RequestParam CompanyDepartmentType departmentType,
            @RequestParam String directive,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyWorkforceService.changeLeaderDirective(playerId, departmentType, directive);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/transfer")
    public String transferCompanyGeneralEmployees(
            @RequestParam CompanyDepartmentType fromDepartment,
            @RequestParam CompanyDepartmentType toDepartment,
            @RequestParam int count,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "transfer:" + fromDepartment + ":" + toDepartment + ":" + count, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyWorkforceService.transferGeneralEmployees(playerId, fromDepartment, toDepartment, count);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/voluntary-retire")
    public String voluntaryRetireCompanyGeneralEmployees(
            @RequestParam CompanyDepartmentType departmentType,
            @RequestParam int count,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "voluntary-retire:" + departmentType + ":" + count, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyWorkforceService.voluntaryRetireGeneralEmployees(playerId, departmentType, count);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/workforce/core-retire")
    public String retireCompanyCoreEmployee(
            @RequestParam long employeeId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "core-retire:" + employeeId, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyWorkforceService.retireCoreEmployee(playerId, employeeId);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/ipo/agm/agenda")
    public String submitCompanyAgmAgenda(
            @RequestParam String agendaKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        var result = companyDepartmentActionService.submitAgmAgenda(playerId, agendaKey);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/ipo/agm/conclude")
    public String concludeCompanyInteractiveAgm(
            @RequestParam String r1,
            @RequestParam String r2,
            @RequestParam String r3,
            @RequestParam(required = false) String adoptedAgendaKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "agm-conclude:" + r1 + ":" + r2 + ":" + r3 + ":" + adoptedAgendaKey, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var player = gameService.player(playerId);
        long essentialMonthlyCost = playerCompanyService.company(player)
                .map(company -> companySettlementService.essentialMonthlyCost(company, player))
                .orElse(0L);
        var result = companyDepartmentActionService.concludeInteractiveAgm(
                playerId, r1, r2, r3, adoptedAgendaKey, essentialMonthlyCost);
        redirectAttributes.addFlashAttribute("notice", result.message());
        if (result.succeeded()) {
            String msg = result.message();
            String tone = msg.contains("압도적 가결") ? "landslide" : (msg.contains("부결") ? "fail" : "pass");
            String stampText = switch (tone) {
                case "landslide" -> "압도적 가결";
                case "fail" -> "안건 부결";
                default -> "주주총회 가결";
            };
            String headline = switch (tone) {
                case "landslide" -> "정기 주주총회 압도적 가결!";
                case "fail" -> "정기 주주총회 안건이 부결되었습니다.";
                default -> "정기 주주총회 안건이 가결되었습니다.";
            };
            String subText = switch (tone) {
                case "landslide" -> "주주들의 압도적 지지로 추가 브랜드·주가 호재 보너스와 채택 운영 기조가 즉시 반영되었습니다.";
                case "fail" -> "집행비는 차감되지 않았으나 주주 신뢰 하락(브랜드 -3.0 · 주가 약세)이 반영되었습니다.";
                default -> "결의안 집행과 채택된 회사 운영 방향성 기조가 즉시 반영되었습니다.";
            };
            redirectAttributes.addFlashAttribute("companyAgmResult", java.util.Map.of(
                    "tone", tone,
                    "stampText", stampText,
                    "headline", headline,
                    "detail", msg,
                    "subText", subText
            ));
        }
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/pricing-strategy")
    public String changeCompanyPricingStrategy(
            @RequestParam String strategy,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", playerCompanyService.changePricingStrategy(playerId, strategy));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/finance/series-funding")
    public String raiseCompanySeriesFunding(
            @RequestParam String investorType,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "series-funding:" + investorType, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        redirectAttributes.addFlashAttribute("notice", companyFinanceService.raiseSeriesFunding(playerId, investorType));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/ipo/guidance")
    public String changeCompanyEarningsGuidance(
            @RequestParam String guidance,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        redirectAttributes.addFlashAttribute("notice", playerCompanyService.changeEarningsGuidance(playerId, guidance));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/external-events/{eventId}/respond")
    public String respondToCompanyExternalEvent(
            @PathVariable long eventId,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "ext-resp:" + eventId, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var player = gameService.player(playerId);
        long essentialMonthlyCost = playerCompanyService.company(player)
                .map(company -> companySettlementService.essentialMonthlyCost(company, player))
                .orElse(0L);
        var result = companyDepartmentActionService.respondToExternalEvent(playerId, eventId, essentialMonthlyCost);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/secretary/reply")
    public String replyToCompanySecretaryTalk(
            @RequestParam String secretaryKey,
            @RequestParam String choiceKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "sec-talk:" + secretaryKey + ":" + choiceKey, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyDepartmentActionService.replyToSecretaryTalk(playerId, secretaryKey, choiceKey);
        redirectAttributes.addFlashAttribute("companySecretaryReply", java.util.Map.of(
                "secretaryKey", secretaryKey,
                "message", result.message(),
                "succeeded", result.succeeded()
        ));
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/departments/autonomous")
    public String setCompanyDepartmentAutonomous(
            @RequestParam CompanyDepartmentType departmentType,
            @RequestParam boolean delegated,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "dept-auto:" + departmentType.name() + ":" + delegated, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyDepartmentActionService.setDepartmentAutonomousMode(playerId, departmentType, delegated);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/departments/delegation-priority")
    public String toggleCompanyDelegationPriority(
            @RequestParam CompanyDepartmentType departmentType,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "dept-prio:" + departmentType.name(), redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyDepartmentActionService.toggleDelegationPriority(playerId, departmentType);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/board-digest/mediate")
    public String mediateCompanyCrossDeptConflict(
            @RequestParam String conflictKey,
            @RequestParam String choiceKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "board-mediate:" + conflictKey + ":" + choiceKey, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyDepartmentActionService.mediateCrossDeptConflict(playerId, conflictKey, choiceKey);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/departments/actions")
    public String executeCompanyDepartmentAction(
            @RequestParam String actionKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "dept-action:" + actionKey, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var player = gameService.player(playerId);
        long essentialMonthlyCost = playerCompanyService.company(player)
                .map(company -> companySettlementService.essentialMonthlyCost(company, player))
                .orElse(0L);
        var result = companyDepartmentActionService.execute(playerId, actionKey, essentialMonthlyCost);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/dilemmas/{dilemmaId}/choose")
    public String chooseCompanyDilemma(
            @PathVariable long dilemmaId,
            @RequestParam String optionKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "dilemma:" + dilemmaId + ":" + optionKey, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var player = gameService.player(playerId);
        long essentialMonthlyCost = playerCompanyService.company(player)
                .map(company -> companySettlementService.essentialMonthlyCost(company, player))
                .orElse(0L);
        var result = companyDilemmaService.choose(playerId, dilemmaId, optionKey, essentialMonthlyCost);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/rivals/{rivalId}/respond")
    public String respondToRival(
            @PathVariable long rivalId,
            @RequestParam String optionKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "rival:" + rivalId + ":" + optionKey, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var player = gameService.player(playerId);
        long essentialMonthlyCost = playerCompanyService.company(player)
                .map(company -> companySettlementService.essentialMonthlyCost(company, player))
                .orElse(0L);
        var result = companyRivalCardService.choose(playerId, rivalId, optionKey, essentialMonthlyCost);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    @PostMapping("/companies/phone/press-interview")
    public String answerCompanyPressInterview(
            @RequestParam String stanceKey,
            HttpSession session,
            RedirectAttributes redirectAttributes
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) {
            return "redirect:/login";
        }
        if (rejectDuplicateCompanyCommand(session, "press-interview:" + stanceKey, redirectAttributes)) {
            return "redirect:/main?view=company";
        }
        var result = companyDepartmentActionService.answerPressInterview(playerId, stanceKey);
        redirectAttributes.addFlashAttribute("notice", result.message());
        return "redirect:/main?view=company";
    }

    // ═══ 고빈도 기업 설정/토글 AJAX 소프트 제출 (전체 리로드·427KB 재렌더 제거, 기존 폼 리다이렉트 100% 보존) ═══

    private org.springframework.http.ResponseEntity<java.util.Map<String, Object>> softJson(
            boolean ok,
            String message
    ) {
        return org.springframework.http.ResponseEntity.ok(java.util.Map.of(
                "ok", ok,
                "message", message == null ? "" : message
        ));
    }

    private org.springframework.http.ResponseEntity<java.util.Map<String, Object>> softUnauthorized() {
        return org.springframework.http.ResponseEntity.status(401)
                .body(java.util.Map.of("ok", false, "message", "로그인이 필요합니다."));
    }

    @PostMapping(value = "/companies/pricing-strategy", headers = "X-Requested-With=fetch-company-soft")
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> changeCompanyPricingStrategySoft(
            @RequestParam String strategy,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) return softUnauthorized();
        String msg = playerCompanyService.changePricingStrategy(playerId, strategy);
        return softJson(msg != null && msg.startsWith("요금제 가격 전략 변경 완료"), msg);
    }

    @PostMapping(value = "/companies/ipo/guidance", headers = "X-Requested-With=fetch-company-soft")
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> changeCompanyEarningsGuidanceSoft(
            @RequestParam String guidance,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) return softUnauthorized();
        String msg = playerCompanyService.changeEarningsGuidance(playerId, guidance);
        return softJson(msg != null && msg.startsWith("분기 어닝콜 가이던스 설정 완료"), msg);
    }

    @PostMapping(value = "/companies/strategic-positioning", headers = "X-Requested-With=fetch-company-soft")
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> changeCompanyStrategicPositioningSoft(
            @RequestParam String positioning,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) return softUnauthorized();
        String msg = playerCompanyService.changeStrategicPositioning(playerId, positioning);
        return softJson(msg != null && msg.startsWith("기업 전략 노선 확정"), msg);
    }

    @PostMapping(value = "/companies/workforce/leader-directive", headers = "X-Requested-With=fetch-company-soft")
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> changeCompanyLeaderDirectiveSoft(
            @RequestParam CompanyDepartmentType departmentType,
            @RequestParam String directive,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) return softUnauthorized();
        var result = companyWorkforceService.changeLeaderDirective(playerId, departmentType, directive);
        return softJson(result.succeeded(), result.message());
    }

    @PostMapping(value = "/companies/budget-policy", headers = "X-Requested-With=fetch-company-soft")
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> changeCompanyBudgetPolicySoft(
            @RequestParam CompanyDevelopmentBudgetPolicy developmentPolicy,
            @RequestParam CompanyMarketingBudgetPolicy marketingPolicy,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) return softUnauthorized();
        String msg = companySettlementService.changeBudgetPolicies(playerId, developmentPolicy, marketingPolicy);
        return softJson(msg != null && msg.startsWith("다음 월 비용정책 변경"), msg);
    }

    @PostMapping(value = "/companies/news/{articleId}/read", headers = "X-Requested-With=fetch-company-soft")
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> markCompanyNewsReadSoft(
            @PathVariable long articleId,
            HttpSession session
    ) {
        Long playerId = currentPlayerId(session);
        if (playerId == null) return softUnauthorized();
        boolean ok = companyNewsService.markRead(playerId, articleId);
        return softJson(ok, ok ? "뉴스를 읽음 처리했습니다." : "읽음 처리할 뉴스를 찾을 수 없습니다.");
    }

    private Long currentPlayerId(HttpSession session) {
        return (Long) session.getAttribute(SessionKeys.PLAYER_ID);
    }

    /**
     * 브라우저의 연속 제출로 같은 비용 명령이 두 번 실행되는 것을 막는다.
     *
     * 상태가 유효한 반복 명령만 대상으로 하며, 서로 다른 입력이나 3초 뒤의 의도적인 재시도는 허용한다.
     */
    private boolean rejectDuplicateCompanyCommand(
            HttpSession session,
            String signature,
            RedirectAttributes redirectAttributes
    ) {
        if (!isDuplicateCompanyCommand(session, signature)) return false;
        redirectAttributes.addFlashAttribute("notice", DUPLICATE_COMMAND);
        return true;
    }

    private boolean isDuplicateCompanyCommand(HttpSession session, String signature) {
        long now = System.currentTimeMillis();
        String previousSignature = (String) session.getAttribute("lastCompanyCommandSignature");
        Object previousTimeValue = session.getAttribute("lastCompanyCommandTime");
        long previousTime = previousTimeValue instanceof Long value ? value : 0L;
        if (signature.equals(previousSignature) && now - previousTime < 3_000L) {
            return true;
        }
        session.setAttribute("lastCompanyCommandSignature", signature);
        session.setAttribute("lastCompanyCommandTime", now);
        return false;
    }
}
