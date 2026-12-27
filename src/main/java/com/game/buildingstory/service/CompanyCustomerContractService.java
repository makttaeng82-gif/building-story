package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractStatus;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyShortTermProjectStatus;
import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCustomerContractRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.CompanyShortTermProjectRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 시험·일반 고객 계약의 제안, 구축, 정산, SLA와 갱신을 처리한다.
 *
 * <p>시험계약은 계약 흐름을 익히는 안전계약이고, 성장 조건을 충족한 뒤 열리는
 * 일반계약부터 납기 지연, SLA 위반, 위약금과 갱신 선택을 적용한다.</p>
 */
@Service
public class CompanyCustomerContractService {
    private static final long MINIMUM_BASE_REVENUE = 4_800_000_000L;
    /** 월 이용료 이만큼마다 처리수요 1단위를 쓴다. 작을수록 계약이 기존 이용자를 더 밀어낸다. */
    private static final long FEE_PER_PROCESSING_UNIT = 100_000L;

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyCustomerContractRepository contractRepository;
    private final CompanyShortTermProjectRepository shortTermProjectRepository;
    private final CompanyDepartmentRepository departmentRepository;
    private final CompanyMonthlySettlementRepository settlementRepository;
    private final CompanyWorkforceService workforceService;
    private final CompanyGrowthService growthService;
    private final CompanyExternalEventService externalEventService;
    private final CompanyHeadquartersService headquartersService;
    private final CompanyClientService clientService;
    private final CompanyMajorWorkUsageService majorWorkUsageService;
    private final CompanyDisclosureService disclosureService;

    public CompanyCustomerContractService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyCustomerContractRepository contractRepository,
            CompanyShortTermProjectRepository shortTermProjectRepository,
            CompanyDepartmentRepository departmentRepository,
            CompanyMonthlySettlementRepository settlementRepository,
            CompanyWorkforceService workforceService,
            CompanyGrowthService growthService,
            CompanyExternalEventService externalEventService,
            CompanyHeadquartersService headquartersService,
            CompanyClientService clientService,
            CompanyMajorWorkUsageService majorWorkUsageService,
            CompanyDisclosureService disclosureService
    ) {
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.contractRepository = contractRepository;
        this.shortTermProjectRepository = shortTermProjectRepository;
        this.departmentRepository = departmentRepository;
        this.settlementRepository = settlementRepository;
        this.workforceService = workforceService;
        this.growthService = growthService;
        this.externalEventService = externalEventService;
        this.headquartersService = headquartersService;
        this.clientService = clientService;
        this.majorWorkUsageService = majorWorkUsageService;
        this.disclosureService = disclosureService;
    }

    @Transactional
    public String accept(long playerId, long contractId) {
        var player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (!company.getTutorialStage().isOperational() || company.isOperationsSuspended()) {
            return "기업 정상 운영 중에만 고객 계약을 수락할 수 있음";
        }
        CompanyCustomerContract contract = contractRepository.findById(contractId).orElse(null);
        if (contract == null || !contract.getCompany().getId().equals(company.getId())
                || contract.getStatus() != CompanyCustomerContractStatus.OFFERED) {
            return "수락 가능한 고객 계약이 아님";
        }
        String blocker = blocker(company, contract);
        return blocker.isEmpty() ? start(company, contract) : blocker;
    }

    /** 고른 고객사와 바로 계약하고 구축을 시작한다. */
    @Transactional
    public String negotiate(long playerId, String clientKey) {
        var player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        CompanyClientService.ClientState state = clientService.clientStates(company).stream()
                .filter(item -> item.client().key().equals(clientKey)).findFirst().orElse(null);
        if (!company.getTutorialStage().isOperational() || state == null || !state.selectable()) {
            return "지금은 계약할 수 없는 고객사입니다";
        }
        String blocker = negotiationBlocker(company, state);
        if (!blocker.isEmpty()) {
            return blocker;
        }
        return start(company, saveDeal(company, state));
    }

    /** 고객사와 지금 계약할 수 없는 이유. 바로 계약할 수 있으면 빈 문자열이다. */
    @Transactional(readOnly = true)
    public String negotiationBlocker(PlayerCompany company, CompanyClientService.ClientState state) {
        return completedShortTermBusiness(company)
                ? blocker(company, deal(company, state))
                : "단기사업 1건을 끝내면 고객사와 계약할 수 있습니다.";
    }

    private String blocker(PlayerCompany company, CompanyCustomerContract contract) {
        if (company.isOperationsSuspended()) {
            return "회사 운영이 멈춘 동안에는 계약할 수 없습니다.";
        }
        if (!meetsRequirements(company, contract)) {
            return "제품이 고객사 조건에 아직 못 미칩니다.";
        }
        if (activeContractCount(company) >= contractLimit(company)) {
            return "계약 한도 " + contractLimit(company) + "건이 찼습니다. 진행 중인 계약이 끝나면 계약할 수 있습니다.";
        }
        int slotLimit = workforceService.companyMajorWorkSlotLimit(company);
        int freeSlots = slotLimit - company.getActiveMajorWorkCount();
        if (slotLimit < 2) {
            return "회사 전체 슬롯 한도가 " + slotLimit + "개라 2개를 쓰는 계약 구축은 시작할 수 없습니다. 내 지분을 늘리면 한도가 다시 늘어납니다.";
        }
        if (freeSlots < 2) {
            return "회사 전체 슬롯이 2개 필요한데 " + Math.max(0, freeSlots)
                    + "개 남았습니다. 지금 쓰는 일: " + majorWorkUsageService.describe(company)
                    + ". " + (2 - freeSlots) + "개가 비면 계약할 수 있습니다.";
        }
        for (var type : List.of(CompanyDepartmentType.AI_DEVELOPMENT, CompanyDepartmentType.SERVICE_OPERATIONS)) {
            if (workforceService.departmentLoad(company, type).availableSlots() <= 0
                    || monthlyWork(company, contract, type) <= 0) {
                return type.displayName() + "에 구축을 맡을 여유가 없습니다. 인력을 늘리거나 진행 중인 일이 끝나길 기다리세요.";
            }
        }
        return "";
    }

    private String start(PlayerCompany company, CompanyCustomerContract contract) {
        int developmentWork = monthlyWork(company, contract, CompanyDepartmentType.AI_DEVELOPMENT);
        int operationsWork = monthlyWork(company, contract, CompanyDepartmentType.SERVICE_OPERATIONS);
        int expectedMonths = expectedBuildMonths(company, contract);
        workforceService.reserveMajorWork(company, CompanyDepartmentType.AI_DEVELOPMENT, developmentWork);
        workforceService.reserveMajorWork(company, CompanyDepartmentType.SERVICE_OPERATIONS, operationsWork);
        contract.accept(developmentWork, operationsWork);
        disclosureService.contractWon(company, contract);
        return String.format("%s %s 체결 · 제품 조건 합의 · 월 이용료 %,d원 · 납품 대금 %,d원 · 구축 예상 %d개월",
                contract.getClientName(), contract.getContractType().getDisplayName(),
                contract.getMonthlyFee(), contract.getConstructionFee(), expectedMonths);
    }

    private int monthlyWork(PlayerCompany company, CompanyCustomerContract contract, CompanyDepartmentType type) {
        boolean development = type == CompanyDepartmentType.AI_DEVELOPMENT;
        return availableMonthlyWork(company, type, requiredMonthlyAssignment(
                development ? contract.getRemainingDevelopmentWork() : contract.getRemainingOperationsWork(),
                contract.getBuildDeadlineMonths(), development ? 45 : 25));
    }

    /** 지금 두 부서의 여유로 구축을 끝내는 데 걸리는 달 수. blocker가 없을 때만 부른다. */
    @Transactional(readOnly = true)
    public int expectedBuildMonths(PlayerCompany company, CompanyCustomerContract contract) {
        return Math.max(
                (int) Math.ceil(contract.getRemainingDevelopmentWork()
                        / (double) monthlyWork(company, contract, CompanyDepartmentType.AI_DEVELOPMENT)),
                (int) Math.ceil(contract.getRemainingOperationsWork()
                        / (double) monthlyWork(company, contract, CompanyDepartmentType.SERVICE_OPERATIONS)));
    }

    @Transactional
    public String renew(long playerId, long contractId) {
        var player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (company.isOperationsSuspended()) {
            return "기업 정상 운영 중에만 계약을 갱신할 수 있음";
        }
        CompanyCustomerContract contract = ownedContract(company, contractId);
        if (contract.getStatus() != CompanyCustomerContractStatus.RENEWAL_OFFERED) {
            return "갱신 가능한 계약이 아님";
        }
        contract.renew();
        return contract.getClientName() + " 계약 갱신 완료 · 월 이용료 " + contract.getMonthlyFee() + "원";
    }

    @Transactional
    public String declineRenewal(long playerId, long contractId) {
        var player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        CompanyCustomerContract contract = ownedContract(company, contractId);
        if (contract.getStatus() != CompanyCustomerContractStatus.RENEWAL_OFFERED) {
            return "갱신 대기 계약이 아님";
        }
        contract.declineRenewal();
        disclosureService.contractLost(company, contract, "회사가 갱신하지 않기로 했다.");
        return contract.getClientName() + " 계약 갱신 거절 · 계약 종료";
    }

    @Transactional
    public String rejectOffer(long playerId, long contractId) {
        var player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        CompanyCustomerContract contract = ownedContract(company, contractId);
        if (contract.getStatus() != CompanyCustomerContractStatus.OFFERED) {
            return "거절 가능한 고객 계약 제안이 아님";
        }
        contract.rejectOffer();
        return contract.getClientName() + " 계약 제안 거절";
    }

    @Transactional
    public boolean failActiveBuild(PlayerCompany company) {
        List<CompanyCustomerContract> buildings = buildingContracts(company);
        if (buildings.isEmpty()) {
            return false;
        }
        for (CompanyCustomerContract building : buildings) {
            releaseBuildWork(company, building);
            building.failBuildForCashDepletion();
        }
        return true;
    }

    @Transactional(readOnly = true)
    public MonthlyFinancials monthlyFinancials(PlayerCompany company) {
        long revenue = 0;
        long cost = 0;
        for (CompanyCustomerContract contract : contracts(company)) {
            revenue = Math.addExact(revenue, contract.currentRevenue());
            cost = Math.addExact(cost, contract.currentCost());
        }
        return new MonthlyFinancials(revenue, cost);
    }

    @Transactional
    public ContractMonthResult processSuccessfulMonth(
            PlayerCompany company,
            boolean infrastructureOverCapacity
    ) {
        return processSuccessfulMonth(company, infrastructureOverCapacity, false);
    }

    @Transactional
    public ContractMonthResult processSuccessfulMonth(
            PlayerCompany company,
            boolean infrastructureOverCapacity,
            boolean unresolvedServiceIncident
    ) {
        StringBuilder notice = new StringBuilder();
        for (CompanyCustomerContract contract : contracts(company)) {
            switch (contract.getStatus()) {
                case BUILDING -> {
                    int previousDelayMonths = contract.getDelayMonths();
                    boolean inspectionPassed = contract.getContractType() == CompanyCustomerContractType.TRIAL
                            || (company.getPrototypeBenchmark() >= contract.getRequiredBenchmark()
                                    && keepsQualityPromise(company, contract));
                    int developmentWork = workforceService.effectiveMajorWork(
                            company, CompanyDepartmentType.AI_DEVELOPMENT,
                            contract.getAssignedDevelopmentWork());
                    int operationsWork = workforceService.effectiveMajorWork(
                            company, CompanyDepartmentType.SERVICE_OPERATIONS,
                            contract.getAssignedOperationsWork());
                    boolean completed = contract.advanceBuildMonth(
                            inspectionPassed, developmentWork, operationsWork);
                    if (completed) {
                        releaseBuildWork(company, contract);
                        double experience = switch (contract.getContractType()) {
                            case TRIAL, NORMAL, MIDSIZE -> 3.0;
                            case LARGE, STRATEGIC -> 6.0;
                        };
                        workforceService.grantDepartmentExperience(
                                company, CompanyDepartmentType.AI_DEVELOPMENT, experience);
                        workforceService.grantDepartmentExperience(
                                company, CompanyDepartmentType.SERVICE_OPERATIONS, experience);
                        appendNotice(notice, contract.getClientName() + " 구축 완료 · 검수 통과");
                    } else if (contract.getStatus()
                            == CompanyCustomerContractStatus.CONTRACT_FAILURE_PAYMENT) {
                        releaseBuildWork(company, contract);
                        appendNotice(notice, contract.getClientName() + " 구축 실패 · 다음 달 위약금을 냅니다");
                        disclosureService.contractLost(company, contract, "약속한 기한 안에 구축을 끝내지 못했다.");
                    } else if (contract.getDelayMonths() > previousDelayMonths) {
                        appendNotice(notice, contract.getClientName() + " 구축 기한 지연 "
                                + contract.getDelayMonths() + "개월");
                    } else {
                        appendNotice(notice, contract.getClientName() + " 구축 "
                                + contract.buildProgressPercent() + "%");
                    }
                }
                case COMPLETION_PAYMENT -> {
                    contract.activate();
                    if (contract.getContractType() == CompanyCustomerContractType.LARGE
                            || contract.getContractType() == CompanyCustomerContractType.STRATEGIC) {
                        company.adjustBrandScore(0.5);
                    }
                    appendNotice(notice, contract.getClientName() + " 계약 서비스 시작");
                }
                case ACTIVE -> {
                    int previousViolations = contract.getSlaViolations();
                    boolean slaViolation = contract.getContractType().hasRiskRules()
                            && slaViolation(
                                    company, contract, infrastructureOverCapacity,
                                    unresolvedServiceIncident);
                    contract.advanceActiveMonth(slaViolation);
                    if (contract.getStatus() == CompanyCustomerContractStatus.TERMINATION_PAYMENT) {
                        appendNotice(notice, contract.getClientName() + " 서비스 약속 2회 위반 · 중도 종료");
                        disclosureService.contractLost(company, contract, "약속한 서비스 품질을 두 번 지키지 못했다.");
                    } else if (contract.getStatus() == CompanyCustomerContractStatus.RENEWAL_OFFERED) {
                        appendNotice(notice, contract.getClientName() + " 계약 갱신 결정 필요");
                    } else if (contract.getStatus() == CompanyCustomerContractStatus.COMPLETED) {
                        appendNotice(notice, contract.getClientName() + " 시험계약 종료");
                    } else if (contract.getSlaViolations() > previousViolations) {
                        company.adjustBrandScore(-1.0);
                        appendNotice(notice, contract.getClientName() + " 서비스 약속 위반 · 다음 달 이용료를 못 받습니다");
                    }
                }
                case CONTRACT_FAILURE_PAYMENT, TERMINATION_PAYMENT -> {
                    boolean failed = contract.getStatus()
                            == CompanyCustomerContractStatus.CONTRACT_FAILURE_PAYMENT;
                    contract.settleTerminalPayment();
                    appendNotice(notice, contract.getClientName()
                            + (failed ? " 구축 실패 정산 완료" : " 중도 종료 위약금 정산 완료"));
                }
                default -> {
                }
            }
            contract.expire(company.getMarketMonthsProcessed());
        }

        boolean generated = generateCandidateIfDue(company);
        return new ContractMonthResult(!notice.isEmpty(), generated, notice.toString());
    }

    @Transactional(readOnly = true)
    public List<CompanyCustomerContract> contracts(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "contracts",
                () -> contractRepository.findByCompanyOrderByIdDesc(company));
    }

    @Transactional(readOnly = true)
    public Optional<CompanyCustomerContract> buildingContract(PlayerCompany company) {
        return buildingContracts(company).stream().findFirst();
    }

    @Transactional(readOnly = true)
    public List<CompanyCustomerContract> buildingContracts(PlayerCompany company) {
        return contracts(company).stream()
                .filter(contract -> contract.getStatus() == CompanyCustomerContractStatus.BUILDING)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CompanyCustomerContract> activeContracts(PlayerCompany company) {
        return contracts(company).stream()
                .filter(contract -> contract.getStatus() == CompanyCustomerContractStatus.ACTIVE)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CompanyCustomerContract> offeredContracts(PlayerCompany company) {
        return contracts(company).stream()
                .filter(contract -> contract.getStatus() == CompanyCustomerContractStatus.OFFERED)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CompanyCustomerContract> renewalContracts(PlayerCompany company) {
        return contracts(company).stream()
                .filter(contract -> contract.getStatus()
                        == CompanyCustomerContractStatus.RENEWAL_OFFERED)
                .toList();
    }

    @Transactional(readOnly = true)
    public long activeMonthlyFee(PlayerCompany company) {
        return activeContracts(company).stream()
                .mapToLong(CompanyCustomerContract::getMonthlyFee)
                .sum();
    }

    @Transactional(readOnly = true)
    public long monthlyMaintenanceCost(PlayerCompany company) {
        return activeContracts(company).stream()
                .mapToLong(CompanyCustomerContract::currentCost)
                .sum();
    }

    @Transactional(readOnly = true)
    public long processingDemand(PlayerCompany company) {
        return processingDemand(activeMonthlyFee(company));
    }

    /** 이 월 이용료의 계약이 쓰는 처리수요. */
    public static long processingDemand(long monthlyFee) {
        return monthlyFee / FEE_PER_PROCESSING_UNIT;
    }

    @Transactional(readOnly = true)
    public int availableMonthlyWork(
            PlayerCompany company,
            CompanyDepartmentType type,
            int maximumAssignment
    ) {
        var load = workforceService.departmentLoad(company, type);
        return Math.min(maximumAssignment,
                Math.max(0, (int) Math.floor(load.capacity() * 1.30) - load.totalWorkload()));
    }

    @Transactional(readOnly = true)
    public boolean canAccept(PlayerCompany company, CompanyCustomerContract contract) {
        return blocker(company, contract).isEmpty();
    }

    private boolean generateCandidateIfDue(PlayerCompany company) {
        List<CompanyClientService.ClientState> states = clientService.clientStates(company);
        if (!canReceiveOffer(company)) {
            return false;
        }
        int roll = Math.floorMod((int) (company.getId() * 19 + company.getMarketMonthsProcessed() * 23), 100);
        double marketingMultiplier = 0.75 + company.getMarketingEffect() / 200.0;
        int candidateChance = Math.min(100, (int) Math.round(
                28
                        * externalEventService.contractCandidateChanceMultiplier(company)
                        * marketingMultiplier));
        if (roll >= candidateChance) {
            return false;
        }
        List<CompanyClientService.ClientState> ready = clientService.automatic(states).stream()
                .filter(state -> state.conditions().met()).toList();
        if (ready.isEmpty()) {
            return false;
        }
        CompanyCustomerContractType highest = ready.getLast().client().type();
        List<CompanyClientService.ClientState> candidates = ready.stream()
                .filter(state -> state.client().type() == highest).toList();
        saveDeal(company, candidates.get(Math.floorMod(company.getMarketMonthsProcessed(), candidates.size())));
        return true;
    }

    /** 고르지 않은 고객사가 먼저 제안을 보내는 것은 바쁘지 않을 때뿐이다. */
    private boolean canReceiveOffer(PlayerCompany company) {
        return completedShortTermBusiness(company)
                && contracts(company).stream().noneMatch(contract -> switch (contract.getStatus()) {
                    case OFFERED, BUILDING, COMPLETION_PAYMENT, CONTRACT_FAILURE_PAYMENT, TERMINATION_PAYMENT -> true;
                    default -> false;
                })
                && activeContractCount(company) < contractLimit(company);
    }

    private boolean completedShortTermBusiness(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "shortTermProjects",
                        () -> shortTermProjectRepository.findByCompanyOrderByIdDesc(company)).stream()
                .anyMatch(project -> project.getStatus() == CompanyShortTermProjectStatus.COMPLETED);
    }

    /** 지금 계약하면 받을 월 이용료. */
    @Transactional(readOnly = true)
    public long expectedMonthlyFee(PlayerCompany company, CompanyClientCatalog.Client client) {
        double feeBase = CompanyReadCache.forCompany(company.getId(), "contractFeeBase",
                () -> baseSubscriptionRevenue(company)
                        * externalEventService.contractFeeMultiplier(company)
                        * headquartersService.b2bPriceMultiplier(company));
        return Math.max(1, Math.round(feeBase * client.feePercent() / 100.0));
    }

    private CompanyCustomerContract saveDeal(PlayerCompany company, CompanyClientService.ClientState state) {
        if (state.client().key().equals(company.getTargetClientKey())) {
            company.chooseTargetClient(null);
        }
        return contractRepository.save(deal(company, state));
    }

    /** 지금 조건으로 맺을 계약의 내용. 저장하지 않는다. */
    @Transactional(readOnly = true)
    public CompanyCustomerContract deal(PlayerCompany company, CompanyClientService.ClientState state) {
        CompanyClientCatalog.Client client = state.client();
        CompanyCustomerContractType contractType = client.type();
        long monthlyFee = expectedMonthlyFee(company, client);
        long constructionFee = Math.multiplyExact(
                monthlyFee, contractType.getConstructionFeePercent()) / 100;
        long buildCost = constructionFee * 60 / 100;
        int totalWork = contractType.getTotalWork();
        int developmentWork = totalWork * 70 / 100;
        int operationsWork = totalWork - developmentWork;
        return new CompanyCustomerContract(
                company,
                client.key(),
                client.clientName(),
                client.projectName(),
                contractType,
                company.getMarketMonthsProcessed(),
                state.conditions().requiredBenchmark(),
                state.conditions().requiredStability(),
                state.conditions().requiredSecurity(),
                developmentWork,
                operationsWork,
                constructionFee,
                buildCost,
                monthlyFee,
                contractType.getDurationMonths(),
                contractType.getBuildDeadlineMonths()
        );
    }

    private boolean meetsRequirements(PlayerCompany company, CompanyCustomerContract contract) {
        return company.getPrototypeBenchmark() >= contract.getRequiredBenchmark()
                && company.getProductStability() >= contract.getRequiredStability()
                && company.getProductSecurity() >= contract.getRequiredSecurity();
    }

    /** 계약한 뒤에는 조건보다 조금 낮아져도 약속을 지킨 것으로 본다. */
    private boolean keepsQualityPromise(PlayerCompany company, CompanyCustomerContract contract) {
        return company.getProductStability()
                >= contract.getRequiredStability() - CompanyClientCatalog.CONTRACT_TOLERANCE
                && company.getProductSecurity()
                >= contract.getRequiredSecurity() - CompanyClientCatalog.CONTRACT_TOLERANCE;
    }

    @Transactional(readOnly = true)
    public int activeContractCount(PlayerCompany company) {
        return (int) contracts(company).stream()
                .filter(contract -> contract.getStatus() == CompanyCustomerContractStatus.ACTIVE
                        || contract.getStatus() == CompanyCustomerContractStatus.BUILDING
                        || contract.getStatus() == CompanyCustomerContractStatus.COMPLETION_PAYMENT
                        || contract.getStatus() == CompanyCustomerContractStatus.RENEWAL_OFFERED)
                .count();
    }

    @Transactional(readOnly = true)
    public int contractLimit(PlayerCompany company) {
        return growthService.stage(company).getContractLimit()
                + headquartersService.extraContractLimit(company);
    }

    private int requiredMonthlyAssignment(int remainingWork, int deadlineMonths, int trialMaximum) {
        if (deadlineMonths == Integer.MAX_VALUE) {
            return trialMaximum;
        }
        return Math.max(1, (int) Math.ceil(remainingWork / (double) deadlineMonths));
    }

    private boolean slaViolation(
            PlayerCompany company,
            CompanyCustomerContract contract,
            boolean infrastructureOverCapacity,
            boolean unresolvedServiceIncident
    ) {
        CompanyDepartment operations = departmentRepository
                .findByCompanyAndDepartmentType(company, CompanyDepartmentType.SERVICE_OPERATIONS)
                .orElseThrow();
        return unresolvedServiceIncident
                || infrastructureOverCapacity
                || !keepsQualityPromise(company, contract)
                || workforceService.departmentLoad(company, operations).utilizationPercent() > 115;
    }

    private void releaseBuildWork(PlayerCompany company, CompanyCustomerContract contract) {
        workforceService.releaseMajorWork(
                company, CompanyDepartmentType.AI_DEVELOPMENT,
                contract.getAssignedDevelopmentWork());
        workforceService.releaseMajorWork(
                company, CompanyDepartmentType.SERVICE_OPERATIONS,
                contract.getAssignedOperationsWork());
    }

    private CompanyCustomerContract ownedContract(PlayerCompany company, long contractId) {
        CompanyCustomerContract contract = contractRepository.findById(contractId).orElseThrow();
        if (!contract.getCompany().getId().equals(company.getId())) {
            throw new IllegalArgumentException("다른 기업의 계약에는 접근할 수 없음");
        }
        return contract;
    }

    private long baseSubscriptionRevenue(PlayerCompany company) {
        var settlements = CompanyReadCache.forCompany(company.getId(), "monthlySettlementsTop12",
                        () -> settlementRepository.findTop12ByCompanyOrderByPeriodIndexDesc(company))
                .stream().limit(3).toList();
        if (settlements.isEmpty()) {
            return Math.max(MINIMUM_BASE_REVENUE, company.getMonthlyRecurringRevenue());
        }
        long average = Math.round(settlements.stream()
                .mapToLong(item -> item.getSubscriptionRevenue())
                .average()
                .orElse(MINIMUM_BASE_REVENUE));
        return Math.max(MINIMUM_BASE_REVENUE, average);
    }

    private void appendNotice(StringBuilder notice, String value) {
        if (!notice.isEmpty()) {
            notice.append(" · ");
        }
        notice.append(value);
    }

    public record MonthlyFinancials(long revenue, long cost) {
    }

    /** 지금 단계에서 열린 가장 큰 계약을 받으려면 무엇부터 해야 하는지 알려 준다. */
    @Transactional(readOnly = true)
    public ContractStep nextContractStep(PlayerCompany company) {
        String name = growthService.stage(company).getHighestContractType().getDisplayName();
        List<CompanyCustomerContract> history = contracts(company);
        Optional<CompanyCustomerContract> offer = history.stream()
                .filter(contract -> contract.getContractType() != CompanyCustomerContractType.TRIAL
                        && contract.getStatus() == CompanyCustomerContractStatus.OFFERED)
                .findFirst();
        if (offer.isPresent()) {
            return new ContractStep(offer.get().getContractType().getDisplayName() + " 제안이 와 있습니다", "조건을 보고 수락할지 정하세요.", "제안 보기", "contracts");
        }
        if (activeContractCount(company) >= contractLimit(company)) {
            return new ContractStep("계약 한도가 찼습니다",
                    "진행 중인 계약이 끝나 자리가 나면 새로 계약할 수 있습니다.", "기업계약 보기", "contracts");
        }
        if (!CompanyClientService.trialCompleted(history)) {
            if (activeContractCount(company) > 0) {
                return new ContractStep("진행 중인 시험계약을 마치세요",
                        "계약 기간이 끝나면 " + name + "까지 맺을 수 있습니다.", "기업계약 보기", "contracts");
            }
            return history.isEmpty() && !completedShortTermBusiness(company)
                    ? new ContractStep("단기사업 1건부터 끝내세요",
                            "단기사업과 시험계약을 차례로 마치면 " + name + "까지 맺을 수 있습니다.", "단기사업 보기", "projects")
                    : new ContractStep("시험계약부터 시작하세요",
                            "시험계약 1건을 끝까지 마치면 " + name + "까지 맺을 수 있습니다.", "고객사 보기", "contracts");
        }
        return clientService.target(company, clientService.clientStates(company))
                .map(target -> target.state().conditions().met()
                        ? new ContractStep(target.state().client().clientName() + ", 지금 계약할 수 있습니다",
                                "조건을 모두 채웠습니다. 계약하면 바로 구축을 시작합니다.", "계약하러 가기", "contracts")
                        : new ContractStep(target.state().client().clientName() + "의 조건을 채우세요",
                                "성능·안정성·보안성을 모두 채우면 바로 계약할 수 있습니다.", "조건 보기", "contracts"))
                .orElseGet(() -> new ContractStep("다음 고객사를 고르세요",
                        "거래했던 고객사와도 다시 계약할 수 있습니다.", "고객사 보기", "contracts"));
    }

    /** 다음 고객과 지금 바로 계약할 수 있으면 그 고객사의 이름. */
    @Transactional(readOnly = true)
    public Optional<String> readyClientName(PlayerCompany company) {
        return clientService.target(company, clientService.clientStates(company))
                .map(CompanyClientService.Target::state)
                .filter(state -> state.conditions().met() && negotiationBlocker(company, state).isEmpty())
                .map(state -> state.client().clientName());
    }

    public record ContractStep(String title, String text, String buttonLabel, String target) {
    }

    public record ContractMonthResult(boolean active, boolean candidateGenerated, String notice) {
    }
}
