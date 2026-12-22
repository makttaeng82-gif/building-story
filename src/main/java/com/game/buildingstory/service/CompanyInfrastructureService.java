package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyOrganizationSystem;
import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntFunction;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** 외부 클라우드 계약, 제품 처리수요와 서비스운영팀 처리한도를 계산한다. */
@Service
public class CompanyInfrastructureService {
    private static final long USERS_PER_OPERATIONS_CAPACITY = 5_000L;
    private static final int RESERVE_DURATION_DAYS = 30;
    private static final List<Integer> RESERVE_PERCENTAGES = List.of(10, 25, 50);

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyDepartmentRepository departmentRepository;
    private final CompanyWorkforceService workforceService;
    private final CompanyComputeConstructionService constructionService;
    private final CompanyCustomerContractService customerContractService;
    private final CompanyServiceIncidentService incidentService;
    private final CompanyCashLedgerService cashLedgerService;
    private final CompanyExternalEventService externalEventService;
    private final CompanyHeadquartersService headquartersService;

    public CompanyInfrastructureService(PlayerRepository playerRepository,
                                        PlayerCompanyRepository companyRepository,
                                        CompanyDepartmentRepository departmentRepository,
                                        CompanyWorkforceService workforceService,
                                          CompanyComputeConstructionService constructionService,
                                          CompanyCustomerContractService customerContractService,
                                          CompanyServiceIncidentService incidentService,
                                          CompanyCashLedgerService cashLedgerService,
                                          CompanyExternalEventService externalEventService,
                                          CompanyHeadquartersService headquartersService) {
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.departmentRepository = departmentRepository;
        this.workforceService = workforceService;
        this.constructionService = constructionService;
        this.customerContractService = customerContractService;
        this.incidentService = incidentService;
        this.cashLedgerService = cashLedgerService;
        this.externalEventService = externalEventService;
        this.headquartersService = headquartersService;
    }

    @Transactional
    public String requestCloudPlan(long playerId, CompanyCloudPlan plan) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 계약을 변경할 수 없음";
        }
        try {
            company.requestCloudPlan(plan);
        } catch (IllegalArgumentException exception) {
            return exception.getMessage();
        }
        return plan.getDisplayName() + " 클라우드 변경 예약 · 다음 월 정산부터 적용";
    }

    @Transactional
    public String purchaseReserveCapacity(long playerId, int percentage) {
        if (!RESERVE_PERCENTAGES.contains(percentage)) {
            return "예비용량은 10%·25%·50% 중에서 선택해야 함";
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (!company.getTutorialStage().isOperational()) {
            return "제품 출시 후 예비용량을 구매할 수 있음";
        }
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 예비용량을 구매할 수 없음";
        }
        if (company.getActiveReserveComputeCapacity(player.getElapsedDays()) > 0) {
            return "활성 예비용량이 있어 추가 구매할 수 없음";
        }
        long permanentCapacity = permanentCapacity(company);
        long reserveCapacity = Math.max(1L, Math.multiplyExact(permanentCapacity, percentage) / 100L);
        long cost = reserveCost(reserveCapacity);
        if (!cashLedgerService.withdraw(
                company,
                "reserve-compute:" + player.getElapsedDays(),
                CompanyCashFlowType.OPERATING,
                "예비 연산용량 구매",
                cost)) {
            return "예비용량 구매금액이 부족함";
        }
        company.activateReserveComputeCapacity(
                reserveCapacity,
                cost,
                Math.addExact(player.getElapsedDays(), RESERVE_DURATION_DAYS)
        );
        return "예비용량 " + percentage + "% 구매 · 30일간 " + String.format("%,d", reserveCapacity) + " 추가";
    }

    @Transactional(readOnly = true)
    public InfrastructureSnapshot snapshot(PlayerCompany company) {
        return snapshot(company, company.getPlayer().getElapsedDays());
    }

    public InfrastructureSnapshot snapshot(PlayerCompany company, int currentElapsedDay) {
        CompanyCloudPlan plan = company.getCloudPlanType();
        long cloudCapacity = plan.getCapacity();
        var network = effectiveNetwork(company);
        long permanentCapacity = Math.addExact(cloudCapacity, network.capacity());
        long reserveCapacity = company.getActiveReserveComputeCapacity(currentElapsedDay);
        long totalCapacity = Math.addExact(permanentCapacity, reserveCapacity);
        long operationsCapacity = operationsCapacity(company);
        long usableCapacity = Math.min(totalCapacity, operationsCapacity);
        long demand = Math.addExact(
                processingDemand(company.getNormalSubscribers(), company.getProSubscribers(),
                        company.getMaxSubscribers(), company.getComputeEfficiency()),
                customerContractService.processingDemand(company));
        double utilization = usableCapacity == 0 ? 0.0 : demand * 100.0 / usableCapacity;
        String status = utilization > 100 ? "용량 초과" : CompanyGuidance.capacityTight(utilization) ? "증설 검토" : "정상";
        String tone = utilization > 100 ? "danger" : CompanyGuidance.capacityTight(utilization) ? "warn" : "good";
        return new InfrastructureSnapshot(plan, company.getPendingCloudPlanType(), cloudCapacity,
                network, permanentCapacity, reserveCapacity, totalCapacity,
                company.getReserveComputeRemainingDays(currentElapsedDay),
                operationsCapacity, usableCapacity, demand, utilization, status, tone);
    }

    public SubscriberCapacity applyCapacity(PlayerCompany company, long normal, long pro, long max) {
        var network = effectiveNetwork(company);
        long permanentCapacity = Math.addExact(company.getCloudPlanType().getCapacity(), network.capacity());
        long reserveCapacity = company.getActiveReserveComputeCapacity(company.getPlayer().getElapsedDays());
        return applyCapacity(company, normal, pro, max,
                Math.min(Math.addExact(permanentCapacity, reserveCapacity), operationsCapacity(company)));
    }

    /** 처리한도가 주어진 값일 때 받아들이는 이용자를 구한다. */
    SubscriberCapacity applyCapacity(PlayerCompany company, long normal, long pro, long max, long capacity) {
        long subscriberDemand = processingDemand(normal, pro, max, company.getComputeEfficiency());
        long contractDemand = customerContractService.processingDemand(company);
        long demand = Math.addExact(subscriberDemand, contractDemand);
        if (demand <= capacity || subscriberDemand == 0) {
            return new SubscriberCapacity(normal, pro, max, false);
        }
        long availableForSubscribers = Math.max(0L, capacity - contractDemand);
        if (availableForSubscribers == 0L) {
            return new SubscriberCapacity(0L, 0L, 0L, true);
        }
        int efficiency = company.getComputeEfficiency();
        double ratio = availableForSubscribers / (double) subscriberDemand;
        long acceptedNormal = Math.max(0L, (long) Math.floor(normal * ratio));
        long acceptedPro = Math.max(0L, (long) Math.floor(pro * ratio));
        long acceptedMax = Math.max(0L, (long) Math.floor(max * ratio));
        // 반올림·부동소수점 오차로 가중 수요가 availableForSubscribers를 1단위라도 넘지 않도록 검산한다.
        while (processingDemand(acceptedNormal, acceptedPro, acceptedMax, efficiency) > availableForSubscribers) {
            if (acceptedNormal > 0) {
                acceptedNormal--;
            } else if (acceptedPro > 0) {
                acceptedPro--;
            } else if (acceptedMax > 0) {
                acceptedMax--;
            } else {
                break;
            }
        }
        return new SubscriberCapacity(acceptedNormal, acceptedPro, acceptedMax, true);
    }

    public long rawMonthlyCloudCost(PlayerCompany company) {
        return rawMonthlyCloudCost(company, company.getCloudPlanType());
    }

    public long rawMonthlyCloudCost(PlayerCompany company, CompanyCloudPlan plan) {
        return Math.round(plan.getMonthlyCost() * externalEventService.cloudCostMultiplier(company));
    }

    public long monthlyCloudCost(PlayerCompany company) {
        return monthlyCloudCost(company, company.getCloudPlanType());
    }

    public long monthlyCloudCost(PlayerCompany company, CompanyCloudPlan plan) {
        long raw = rawMonthlyCloudCost(company, plan);
        int discountBps = headquartersService.cloudDiscountBps(company);
        if (discountBps <= 0) {
            return raw;
        }
        return raw * (10_000L - discountBps) / 10_000L;
    }

    public long monthlyInfrastructureCost(PlayerCompany company) {
        return Math.addExact(monthlyCloudCost(company), constructionService.networkState(company).monthlyCost());
    }

    public List<CompanyCloudPlan> plans() {
        return Arrays.asList(CompanyCloudPlan.values());
    }

    @Transactional(readOnly = true)
    public List<ReserveOption> reserveOptions(PlayerCompany company) {
        return reserveOptions(company, company.getPlayer().getElapsedDays());
    }

    public List<ReserveOption> reserveOptions(PlayerCompany company, int currentElapsedDay) {
        long permanentCapacity = permanentCapacity(company);
        long currentReserve = company.getActiveReserveComputeCapacity(currentElapsedDay);
        long currentTotal = Math.addExact(permanentCapacity, currentReserve);
        long opsCapacity = operationsCapacity(company);
        long currentUsable = Math.min(currentTotal, opsCapacity);
        boolean active = currentReserve > 0;
        return RESERVE_PERCENTAGES.stream().map(percentage -> {
            long capacity = Math.max(1L, Math.multiplyExact(permanentCapacity, percentage) / 100L);
            long cost = reserveCost(capacity);
            long nextUsable = Math.min(Math.addExact(currentTotal, capacity), opsCapacity);
            long effectiveIncrease = Math.max(0L, nextUsable - currentUsable);
            boolean opsBottlenecked = Math.addExact(currentTotal, capacity) > opsCapacity;
            boolean available = !active && !company.isOperationsSuspended() && company.getCorporateCash() >= cost;
            String reason = active ? "기존 예비용량 사용 중"
                    : company.isOperationsSuspended() ? "기업 운영중단"
                    : company.getCorporateCash() < cost ? "법인현금 부족"
                    : effectiveIncrease == 0L ? "운영팀 한도 병목 · 즉시 실효 증가 0"
                    : opsBottlenecked ? "운영팀 한도 도달 · 실효 +" + String.format("%,d", effectiveIncrease) + "까지만 반영"
                    : "즉시 구매 가능";
            return new ReserveOption(percentage, capacity, effectiveIncrease, opsBottlenecked, cost, available, reason);
        }).toList();
    }

    private long operationsCapacity(PlayerCompany company) {
        return operationsCapacity(company, department -> workforceService.monthlyCapacity(company, department));
    }

    /** 입사 대기자와 추가 채용자가 들어온 뒤의 서비스운영팀 처리한도. */
    long operationsCapacityAfterHiring(PlayerCompany company, int additionalHires) {
        return operationsCapacity(company,
                department -> workforceService.capacityAfterHiring(company, department, additionalHires));
    }

    /** 현재 구독자가 쓰는 처리수요. 고객계약 수요는 제외한다. */
    long subscriberDemand(PlayerCompany company) {
        return processingDemand(company.getNormalSubscribers(), company.getProSubscribers(),
                company.getMaxSubscribers(), company.getComputeEfficiency());
    }

    /** 일반 구독자 1만 명의 처리수요. 구독자가 없을 때 이용자 환산에 쓴다. */
    long demandPerTenThousandUsers(PlayerCompany company) {
        return processingDemand(10_000L, 0L, 0L, company.getComputeEfficiency());
    }

    private long operationsCapacity(PlayerCompany company, ToIntFunction<CompanyDepartment> monthlyCapacity) {
        long automationMultiplier = operationsAutomationMultiplier(company.getOrganizationSystem());
        return CompanyReadCache.forCompany(company.getId(), "departments",
                        () -> departmentRepository.findByCompanyOrderById(company))
                .stream()
                .filter(d -> d.getDepartmentType() == CompanyDepartmentType.SERVICE_OPERATIONS)
                .findFirst()
                .map(department -> Math.multiplyExact(
                        Math.multiplyExact((long) monthlyCapacity.applyAsInt(department),
                                USERS_PER_OPERATIONS_CAPACITY),
                        automationMultiplier))
                .orElse(0L);
    }

    /** 조직관리 시스템 고도화에 따라 서비스운영팀 1단위당 수용 가능한 자동화 운영 용량이 확장된다. */
    private long operationsAutomationMultiplier(CompanyOrganizationSystem system) {
        if (system == null) {
            return 1L;
        }
        return switch (system) {
            case MANUAL -> 1L;
            case RECRUITING_PAYROLL -> 2L;
            case INTEGRATED_HR -> 6L;
            case ENTERPRISE -> 15L;
            case REGIONAL -> 35L;
            case INTELLIGENT -> 70L;
        };
    }

    private long permanentCapacity(PlayerCompany company) {
        return Math.addExact(
                company.getCloudPlanType().getCapacity(),
                effectiveNetwork(company).capacity()
        );
    }

    private CompanyComputeConstructionService.NetworkState effectiveNetwork(PlayerCompany company) {
        var network = constructionService.networkState(company);
        int capacityPercent = incidentService.computeCapacityPercent(company);
        if (capacityPercent >= 100 || network.capacity() == 0) {
            return network;
        }
        return new CompanyComputeConstructionService.NetworkState(
                network.name() + " · 장애 영향",
                network.capacity() * capacityPercent / 100,
                network.monthlyCost()
        );
    }

    private long reserveCost(long reserveCapacity) {
        CompanyCloudPlan referencePlan = Arrays.stream(CompanyCloudPlan.values())
                .filter(plan -> plan.getCapacity() >= reserveCapacity)
                .findFirst()
                .orElse(CompanyCloudPlan.GLOBAL);
        return BigDecimal.valueOf(reserveCapacity)
                .multiply(BigDecimal.valueOf(referencePlan.getMonthlyCost()))
                .multiply(BigDecimal.valueOf(18))
                .divide(BigDecimal.valueOf(referencePlan.getCapacity() * 10L), 0, RoundingMode.CEILING)
                .longValueExact();
    }

    private long processingDemand(long normal, long pro, long max, int efficiency) {
        long baseDemand = Math.addExact(normal, Math.addExact(Math.multiplyExact(pro, 6L), Math.multiplyExact(max, 20L)));
        double efficiencyFactor = 1.25 - Math.max(0, Math.min(100, efficiency)) / 200.0;
        return Math.max(0, Math.round(baseDemand * efficiencyFactor));
    }

    public record SubscriberCapacity(long normal, long pro, long max, boolean limited) {
        public long total() { return normal + pro + max; }
    }

    public record InfrastructureSnapshot(CompanyCloudPlan plan, CompanyCloudPlan pendingPlan,
                                         long cloudCapacity, CompanyComputeConstructionService.NetworkState network,
                                         long permanentCapacity, long reserveCapacity, long totalCapacity,
                                         int reserveRemainingDays, long operationsCapacity, long usableCapacity,
                                         long demand, double utilizationPercent, String status, String tone) {
        /** 이용량이 한도에 가깝고, 그 한도를 정하는 쪽이 서비스운영팀인 상태. */
        public boolean operationsBottlenecked() {
            return CompanyGuidance.capacityTight(utilizationPercent) && totalCapacity >= operationsCapacity;
        }
    }


    public record ReserveOption(int percentage, long capacity, long effectiveIncrease, boolean operationsBottlenecked,
                                long cost, boolean available, String reason) {
        public ReserveOption(int percentage, long capacity, long cost, boolean available, String reason) {
            this(percentage, capacity, capacity, false, cost, available, reason);
        }
    }
}
