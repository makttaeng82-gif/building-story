package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCoreEmployee;
import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyOrganizationSystem;
import com.game.buildingstory.domain.CompanyTutorialStage;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCoreEmployeeRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

/** 핵심인재 성장과 부서 전문성·처리능력·인건비를 한 곳에서 계산한다. */
@Service
public class CompanyWorkforceService {
    private static final double[] EXPERTISE_WEIGHTS = {0.40, 0.25, 0.15, 0.12, 0.08};
    public static final int EXTERNAL_RECRUITER_ORGANIZATION_LIMIT = 80;
    public static final int HR_ORGANIZATION_LIMIT = 100;
    public static final int EXTERNAL_RECRUITER_MONTHLY_HIRE_LIMIT = 10;
    private static final int EXTERNAL_RECRUITER_FEE_PERCENT = 20;
    private static final int INTERNAL_RECRUITER_FEE_PERCENT = 5;
    private static final double ADAPTING_CAPACITY_RATE = 0.70;

    private final CompanyCoreEmployeeRepository employeeRepository;
    private final CompanyDepartmentRepository departmentRepository;
    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyTalentCatalog talentCatalog;
    private final CompanyMonthlySettlementRepository monthlySettlementRepository;
    private final CompanyGrowthService growthService;
    private final CompanyCashLedgerService cashLedgerService;
    private final CompanySecretaryService secretaryService;
    private final CompanyHeadquartersService headquartersService;

    public CompanyWorkforceService(
            CompanyCoreEmployeeRepository employeeRepository,
            CompanyDepartmentRepository departmentRepository,
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyTalentCatalog talentCatalog,
            CompanyMonthlySettlementRepository monthlySettlementRepository,
            CompanyGrowthService growthService,
            CompanyCashLedgerService cashLedgerService,
            CompanySecretaryService secretaryService,
            CompanyHeadquartersService headquartersService
    ) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.talentCatalog = talentCatalog;
        this.monthlySettlementRepository = monthlySettlementRepository;
        this.growthService = growthService;
        this.cashLedgerService = cashLedgerService;
        this.secretaryService = secretaryService;
        this.headquartersService = headquartersService;
    }

    @Transactional
    public int processNormalWorkMonth(PlayerCompany company) {
        int promotions = 0;
        double growthMultiplier = secretaryService.employeeGrowthMultiplier(company);
        for (CompanyCoreEmployee employee : employeeRepository.findByCompanyOrderById(company)) {
            employee.applyAnnualSalaryReview(company.getMarketMonthsProcessed() / 12);
            boolean promoted = employee.getTrainingMonthsRemaining() > 0
                    ? employee.advanceTrainingMonth(growthMultiplier)
                    : employee.addNormalWorkExperience(growthMultiplier);
            if (promoted) {
                promotions++;
            }
        }
        return promotions;
    }

    @Transactional
    public String startTraining(long playerId, long employeeId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = launchedCompany(player);
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 전문 연수를 시작할 수 없음";
        }
        CompanyCoreEmployee employee = employeeRepository.findById(employeeId).orElse(null);
        if (employee == null || !employee.getCompany().getId().equals(company.getId())
                || !employee.canStartTraining(player.getElapsedDays())) {
            return "현재 전문 연수를 시작할 수 없는 핵심인재";
        }
        long cost = employee.trainingCost();
        if (!cashLedgerService.withdraw(
                company,
                "core-training:" + employeeId + ":" + player.getElapsedDays(),
                CompanyCashFlowType.OPERATING,
                "핵심인재 전문 연수",
                cost)) {
            return "전문 연수비를 지불할 법인 현금이 부족함";
        }
        employee.startTraining(player.getElapsedDays());
        return employee.getName() + " 전문 연수 시작 · 3개월 · 비용 " + cost + "원";
    }

    /**
     * 프로젝트를 실제로 마친 부서의 재직 핵심인재에게 완료 경험치를 지급한다.
     * 연수 중인 직원은 프로젝트에 기여하지 않으므로 경험치 대상에서도 제외한다.
     */
    @Transactional
    public int grantDepartmentExperience(
            PlayerCompany company,
            CompanyDepartmentType type,
            double baseExperience
    ) {
        int promotions = 0;
        double growthMultiplier = secretaryService.employeeGrowthMultiplier(company);
        for (CompanyCoreEmployee employee : employees(company, type)) {
            if (employee.addWorkExperience(baseExperience, growthMultiplier)) {
                promotions++;
            }
        }
        return promotions;
    }

    @Transactional
    public WorkforceMonthResult processWorkforceMonth(PlayerCompany company) {
        int onboardedCoreEmployees = employeeRepository.findByCompanyOrderById(company).stream()
                .mapToInt(employee -> employee.advanceHiringMonth() ? 1 : 0)
                .sum();
        int onboarded = departmentRepository.findByCompanyOrderById(company).stream()
                .mapToInt(CompanyDepartment::advanceHiringMonth)
                .sum();
        int promotions = processNormalWorkMonth(company);
        int resignedGeneralEmployees = 0;
        int hrExpertise = hrExpertise(company);
        for (CompanyDepartment department : departmentRepository.findByCompanyOrderById(company)) {
            var load = departmentLoad(company, department);
            var deptEmployees = employees(company, department.getDepartmentType());
            deptEmployees.forEach(employee -> employee.updateOverloadMonths(load.utilizationPercent()));
            boolean hasLeader = deptEmployees.stream().anyMatch(CompanyCoreEmployee::isTeamLeader);
            if (hasLeader && "QUALITY_FIRST".equals(department.getLeaderDirective())) {
                switch (department.getDepartmentType()) {
                    case AI_DEVELOPMENT -> company.applyDilemmaOutcome(0, 0, 0, 0, 0, -1, 0.0, 0.0);
                    case SERVICE_OPERATIONS -> company.applyDilemmaOutcome(0, 1, 0, 0, 0, 0, 0.0, 0.0);
                    case SALES_MARKETING -> company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 0.4, 0.0);
                    default -> {}
                }
            } else if (hasLeader && "SPEED_FIRST".equals(department.getLeaderDirective())
                    && department.getDepartmentType() == CompanyDepartmentType.AI_DEVELOPMENT) {
                company.applyDilemmaOutcome(0, 0, 0, 0, 0, 1, 0.0, 0.0);
            }
            double attritionRate = 0.003
                    + (load.utilizationPercent() > 100 ? 0.004 : 0.0)
                    + (hasLeader && "SPEED_FIRST".equals(department.getLeaderDirective()) ? 0.002 : 0.0)
                    - hrExpertise * 0.00002;
            resignedGeneralEmployees += department.applyGeneralAttrition(attritionRate);
        }
        applyGeneralWorkforceEducation(company, hrExpertise);

        int resignationWarnings = 0;
        int resignedCoreEmployees = 0;
        boolean quarterlyEvaluation = company.getMarketMonthsProcessed() > 0
                && company.getMarketMonthsProcessed() % 3 == 0;
        for (CompanyCoreEmployee employee : employeeRepository.findByCompanyOrderById(company)) {
            if (!employee.isActive()) {
                continue;
            }
            int risk = calculateResignationRisk(company, employee);
            employee.updateResignationRisk(risk);
            employee.advanceResignationRiskAdjustment();
            if (employee.advanceResignationNotice()) {
                if (risk >= 60) {
                    employee.resign(company.getPlayer().getElapsedDays());
                    resignedCoreEmployees++;
                    continue;
                }
            }
            if (quarterlyEvaluation && employee.beginResignationNotice()) {
                resignationWarnings++;
            }
        }
        return new WorkforceMonthResult(
                onboarded,
                onboardedCoreEmployees,
                promotions,
                resignedGeneralEmployees,
                resignedCoreEmployees,
                resignationWarnings
        );
    }

    @Transactional
    public String offerRetentionAgreement(long playerId, long employeeId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = launchedCompany(player);
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 잔류 협상을 진행할 수 없음";
        }
        CompanyCoreEmployee employee = employeeRepository.findById(employeeId).orElse(null);
        if (employee == null || !employee.getCompany().getId().equals(company.getId()) || employee.getResignationNoticeMonths() <= 0) {
            return "퇴사 협상 대상이 아님";
        }
        long bonus = employee.retentionBonusCost();
        if (!cashLedgerService.withdraw(
                company, "retention:" + employeeId + ":" + player.getElapsedDays(),
                CompanyCashFlowType.OPERATING, "핵심인재 잔류 보너스", bonus)) {
            return "잔류보너스를 지급할 법인 현금이 부족함";
        }
        employee.acceptRetentionAgreement(player.getElapsedDays());
        employee.updateResignationRisk(calculateResignationRisk(company, employee));
        return employee.getName() + " 잔류 합의 · 연봉 15% 인상 · 보너스 지급";
    }

    @Transactional
    public String hireCoreTalent(long playerId, String candidateKey) {
        return hireCoreTalentResult(playerId, candidateKey).message();
    }

    @Transactional
    public ActionResult hireCoreTalentResult(long playerId, String candidateKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = launchedCompany(player);
        if (company.isOperationsSuspended()) {
            return ActionResult.failure("기업 운영중단 중에는 채용할 수 없음");
        }
        var candidate = talentCatalog.find(candidateKey).orElseThrow();
        var growthStage = growthService.stage(company);
        if (!talentCatalog.isAvailableAt(candidateKey, growthStage)) {
            return ActionResult.failure(talentCatalog.requiredStage(candidateKey).getDisplayName() + " 단계부터 지원 가능한 후보");
        }
        if (departmentRepository.findByCompanyAndDepartmentType(
                company, candidate.departmentType()).isEmpty()) {
            return ActionResult.failure(candidate.departmentType().displayName() + " 출범 후 채용 가능");
        }
        List<CompanyCoreEmployee> allEmployees = employeeRepository.findByCompanyOrderById(company).stream()
                .filter(employee -> !employee.isResigned())
                .toList();
        if (allEmployees.stream().anyMatch(employee -> employee.getCandidateKey().equals(candidateKey))) {
            return ActionResult.failure("이미 채용했거나 입사 대기 중인 핵심인재");
        }
        long departmentCount = allEmployees.stream()
                .filter(employee -> employee.getDepartmentType() == candidate.departmentType())
                .count();
        if (departmentCount >= 5) {
            return ActionResult.failure(candidate.departmentType().displayName() + " 핵심인재 정원은 5명");
        }
        int organizationLimit = organizationLimit(company);
        if (committedGeneralEmployeeCount(company) + allEmployees.size() + 1 > organizationLimit) {
            return ActionResult.failure("조직관리 한도는 총 " + organizationLimit + "명");
        }
        if (!cashLedgerService.withdraw(
                company, "core-hire:" + candidateKey + ":" + player.getElapsedDays(),
                CompanyCashFlowType.OPERATING, "핵심인재 계약금", candidate.signingBonus())) {
            return ActionResult.failure("계약금을 지불할 법인 현금이 부족함");
        }
        employeeRepository.save(new CompanyCoreEmployee(company, candidate, true));
        return ActionResult.success(candidate.name() + " 채용 승인 · 다음 월 정산 입사");
    }

    @Transactional
    public String appointTeamLeader(long playerId, long employeeId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = launchedCompany(player);
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 팀장을 임명할 수 없음";
        }
        CompanyCoreEmployee target = employeeRepository.findById(employeeId).orElse(null);
        if (target == null || !target.getCompany().getId().equals(company.getId())) {
            return "다른 기업의 직원은 임명할 수 없음";
        }
        if (!target.isActive() || target.getGrade() < 5 || target.getLeadership() < 40) {
            return "5등급이며 리더십 40 이상인 재직자만 팀장 임명 가능";
        }
        employeeRepository.findByCompanyOrderById(company).stream()
                .filter(employee -> employee.getDepartmentType() == target.getDepartmentType())
                .forEach(CompanyCoreEmployee::removeTeamLeader);
        target.appointTeamLeader();
        return target.getDepartmentType().displayName() + " 팀장으로 " + target.getName() + " 임명";
    }

    /** 팀장이 임명된 부서의 지휘 방침(균형/품질·안정/속도·생산성)을 변경한다. */
    @Transactional
    public ActionResult changeLeaderDirective(long playerId, CompanyDepartmentType type, String directive) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return ActionResult.failure("플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return ActionResult.failure("운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return ActionResult.failure("기업 운영중단 중에는 지휘 방침을 변경할 수 없습니다.");
        }
        CompanyDepartment dept = departmentRepository.findByCompanyAndDepartmentType(company, type).orElse(null);
        if (dept == null) {
            return ActionResult.failure("존재하지 않는 부서입니다.");
        }
        CompanyCoreEmployee leader = teamLeader(company, type).orElse(null);
        if (leader == null) {
            return ActionResult.failure(type.displayName() + "에 임명된 팀장이 없어 지휘 방침을 설정할 수 없습니다.");
        }
        try {
            dept.changeLeaderDirective(directive);
        } catch (IllegalArgumentException e) {
            return ActionResult.failure(e.getMessage());
        }
        return ActionResult.success(type.displayName() + " 팀장 지휘 방침 변경 · " + dept.getLeaderDirectiveLabel()
                + (leader.isContributing() ? "" : " · 팀장 연수가 끝나면 적용"));
    }

    /** 인사조직팀 전용: 여유 부서의 일반인력을 과부하 부서로 채용수수료 없이 전배한다. */
    @Transactional
    public ActionResult transferGeneralEmployees(
            long playerId,
            CompanyDepartmentType fromType,
            CompanyDepartmentType toType,
            int count
    ) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return ActionResult.failure("플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return ActionResult.failure("운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return ActionResult.failure("기업 운영중단 중에는 인력을 전배할 수 없습니다.");
        }
        if (departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.HR_ORGANIZATION).isEmpty()) {
            return ActionResult.failure("인사조직팀 출범 후 부서 간 인력 전배를 사용할 수 있습니다.");
        }
        if (fromType == null || toType == null || fromType == toType) {
            return ActionResult.failure("서로 다른 송출 부서와 수신 부서를 선택해 주세요.");
        }
        if (count < 1 || count > 10) {
            return ActionResult.failure("1회 전배 인원은 1명에서 10명 사이여야 합니다.");
        }
        CompanyDepartment fromDept = departmentRepository.findByCompanyAndDepartmentType(company, fromType).orElse(null);
        CompanyDepartment toDept = departmentRepository.findByCompanyAndDepartmentType(company, toType).orElse(null);
        if (fromDept == null || toDept == null) {
            return ActionResult.failure("선택한 부서가 아직 출범하지 않았습니다.");
        }
        if (fromDept.getGeneralEmployeeCount() - count < 1) {
            return ActionResult.failure(fromType.displayName() + "에는 최소 1명의 일반인력이 남아야 합니다.");
        }
        fromDept.transferOutGeneralEmployees(count);
        toDept.transferInGeneralEmployees(count);
        return ActionResult.success(fromType.displayName() + " → " + toType.displayName()
                + " 일반인력 " + count + "명 전배 완료 (채용수수료 0원 · 1개월 적응)");
    }

    /** 일반인력 희망퇴직(구조조정): 법정 퇴직금+위로금(월급 2개월분)을 지급하고 고정 인건비를 절감한다. */
    @Transactional
    public ActionResult voluntaryRetireGeneralEmployees(
            long playerId,
            CompanyDepartmentType type,
            int count
    ) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return ActionResult.failure("플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return ActionResult.failure("운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return ActionResult.failure("기업 운영중단 중에는 희망퇴직을 진행할 수 없습니다.");
        }
        if (count < 1 || count > 20) {
            return ActionResult.failure("1회 희망퇴직 인원은 1명에서 20명 사이여야 합니다.");
        }
        CompanyDepartment dept = departmentRepository.findByCompanyAndDepartmentType(company, type).orElse(null);
        if (dept == null) {
            return ActionResult.failure("존재하지 않는 부서입니다.");
        }
        if (dept.getGeneralEmployeeCount() - count < 1) {
            return ActionResult.failure(type.displayName() + "에는 최소 1명의 일반인력이 남아야 합니다.");
        }
        long severancePerPerson = Math.multiplyExact(generalMonthlySalary(company, type), 2L);
        long totalSeverance = Math.multiplyExact(severancePerPerson, count);
        if (!cashLedgerService.withdraw(
                company,
                "voluntary-retire:" + type.name() + ":" + player.getElapsedDays() + ":" + dept.getGeneralEmployeeCount(),
                CompanyCashFlowType.OPERATING,
                "일반인력 희망퇴직 퇴직금 · " + type.displayName(),
                totalSeverance
        )) {
            return ActionResult.failure("희망퇴직 퇴직금을 지급할 법인 현금이 부족합니다.");
        }
        dept.voluntaryRetireGeneralEmployees(count);
        return ActionResult.success(type.displayName() + " 일반인력 " + count + "명 희망퇴직 완료 · 퇴직금 "
                + totalSeverance + "원 지급 · 고정 인건비 절감");
    }

    /** 핵심인재 명예 퇴직(권고사직): 연봉 25%(최소 3천만원) 퇴직금 지급 후 퇴직 처리한다. */
    @Transactional
    public ActionResult retireCoreEmployee(long playerId, long employeeId) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return ActionResult.failure("플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return ActionResult.failure("운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return ActionResult.failure("기업 운영중단 중에는 퇴직 처리를 진행할 수 없습니다.");
        }
        CompanyCoreEmployee employee = employeeRepository.findById(employeeId).orElse(null);
        if (employee == null || !employee.getCompany().getId().equals(company.getId()) || !employee.isActive()) {
            return ActionResult.failure("퇴직 처리할 수 있는 재직 핵심인재가 아닙니다.");
        }
        long severance = Math.max(30_000_000L, Math.multiplyExact(employee.getAnnualSalary(), 25L) / 100L);
        if (!cashLedgerService.withdraw(
                company,
                "core-retire:" + employeeId + ":" + player.getElapsedDays(),
                CompanyCashFlowType.OPERATING,
                "핵심인재 명예 퇴직금 · " + employee.getName(),
                severance
        )) {
            return ActionResult.failure("명예 퇴직금을 지급할 법인 현금이 부족합니다.");
        }
        employee.resign(player.getElapsedDays());
        return ActionResult.success(employee.getName() + " 님 명예 퇴직 처리 완료 · 퇴직금 " + severance + "원 지급");
    }

    @Transactional
    public String changeApprovedHeadcount(long playerId, CompanyDepartmentType type, int count) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = launchedCompany(player);
        if (company.isOperationsSuspended()) {
            return "기업 운영중단 중에는 승인 정원을 변경할 수 없음";
        }
        CompanyDepartment target = department(company, type);
        int otherCommittedGeneralEmployees = departmentRepository.findByCompanyOrderById(company).stream()
                .filter(department -> department.getDepartmentType() != type)
                .mapToInt(department -> department.getGeneralEmployeeCount() + department.getPendingHireCount())
                .sum();
        int coreEmployees = (int) employeeRepository.findByCompanyOrderById(company).stream()
                .filter(employee -> !employee.isResigned())
                .count();
        if (count < target.getGeneralEmployeeCount() + target.getPendingHireCount()) {
            return "승인 정원은 재직자와 입사 대기 인원보다 적을 수 없음";
        }
        int organizationLimit = organizationLimit(company);
        if (coreEmployees + otherCommittedGeneralEmployees + count > organizationLimit) {
            return "조직관리 한도는 총 " + organizationLimit + "명";
        }
        target.changeApprovedHeadcount(count);
        return type.displayName() + " 승인 정원 " + count + "명으로 변경";
    }

    @Transactional
    public String requestGeneralHires(long playerId, CompanyDepartmentType type, int count) {
        return requestGeneralHiresResult(playerId, type, count).message();
    }

    @Transactional
    public ActionResult requestGeneralHiresResult(long playerId, CompanyDepartmentType type, int count) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PlayerCompany company = launchedCompany(player);
        if (company.isOperationsSuspended()) {
            return ActionResult.failure("기업 운영중단 중에는 채용할 수 없음");
        }
        CompanyDepartment target = department(company, type);
        int pendingThisMonth = departmentRepository.findByCompanyOrderById(company).stream()
                .mapToInt(CompanyDepartment::getPendingHireCount)
                .sum();
        int remainingHireLimit = remainingMonthlyHireLimit(company);
        if (count <= 0 || count > remainingHireLimit) {
            return ActionResult.failure("월간 채용 가능 인원은 " + remainingHireLimit + "명입니다.");
        }
        if (target.getGeneralEmployeeCount() + target.getPendingHireCount() + count > target.getApprovedHeadcount()) {
            return ActionResult.failure("부서 승인 정원이 부족함");
        }
        int coreEmployees = (int) employeeRepository.findByCompanyOrderById(company).stream()
                .filter(employee -> !employee.isResigned())
                .count();
        if (coreEmployees + committedGeneralEmployeeCount(company) + count > organizationLimit(company)) {
            return ActionResult.failure("조직관리 한도는 총 " + organizationLimit(company) + "명");
        }
        long fee = Math.multiplyExact(hiringFeePerPerson(company, type), count);
        if (!cashLedgerService.withdraw(
                company,
                "general-hire:" + type.name() + ":" + player.getElapsedDays() + ":" + pendingThisMonth,
                CompanyCashFlowType.OPERATING,
                "일반인력 채용비",
                fee)) {
            return ActionResult.failure("채용비를 지불할 법인 현금이 부족함");
        }
        target.requestHires(count);
        return ActionResult.success(type.displayName() + " " + count + "명 채용 승인 · 다음 월 정산 입사");
    }

    /**
     * 정원이 부족하면 조직 한도 범위 안에서 승인 정원을 자동 증원한 뒤 즉시 일반인력 채용을 승인한다.
     * 기존 2단계(정원 변경 → 채용 승인) 수동 절차를 원클릭으로 통합해 편의성을 높인다.
     */
    @Transactional
    public ActionResult quickHireGeneralResult(long playerId, CompanyDepartmentType type, int count) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return ActionResult.failure("플레이어 정보를 찾을 수 없음");
        }
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return ActionResult.failure("제품 출시 후 조직을 관리할 수 있습니다");
        }
        if (company.isOperationsSuspended()) {
            return ActionResult.failure("기업 운영중단 중에는 채용할 수 없음");
        }
        CompanyDepartment target = departmentRepository.findByCompanyAndDepartmentType(company, type).orElse(null);
        if (target == null) {
            return ActionResult.failure("아직 출범하지 않은 부서입니다");
        }
        int remainingHireLimit = remainingMonthlyHireLimit(company);
        if (count <= 0 || count > remainingHireLimit) {
            return ActionResult.failure("이번 달 채용 가능 인원은 최대 " + remainingHireLimit + "명입니다.");
        }
        int remainingOrg = remainingOrganizationSlots(company);
        if (count > remainingOrg) {
            return ActionResult.failure("전사 조직관리 한도(" + organizationLimit(company) + "명) 잔여가 " + remainingOrg + "명입니다.");
        }
        int neededHeadcount = target.getGeneralEmployeeCount() + target.getPendingHireCount() + count;
        int maxApproved = maximumApprovedHeadcount(company, target);
        if (neededHeadcount > maxApproved) {
            return ActionResult.failure("조직관리 한도 내에서 최대 " + maxApproved + "명까지 정원을 설정할 수 있습니다.");
        }
        boolean autoExpanded = false;
        if (neededHeadcount > target.getApprovedHeadcount()) {
            target.changeApprovedHeadcount(neededHeadcount);
            autoExpanded = true;
        }
        int pendingThisMonth = departmentRepository.findByCompanyOrderById(company).stream()
                .mapToInt(CompanyDepartment::getPendingHireCount)
                .sum();
        long fee = Math.multiplyExact(hiringFeePerPerson(company, type), count);
        if (!cashLedgerService.withdraw(
                company,
                "quick-hire:" + type.name() + ":" + player.getElapsedDays() + ":" + pendingThisMonth + ":" + count,
                CompanyCashFlowType.OPERATING,
                "일반인력 즉시 채용비",
                fee)) {
            return ActionResult.failure("채용비를 지불할 법인 현금이 부족함");
        }
        target.requestHires(count);
        String expandedText = autoExpanded ? " (정원 " + neededHeadcount + "명 자동 조정)" : "";
        return ActionResult.success(type.displayName() + " " + count + "명 채용 승인" + expandedText + " · 다음 월 정산 입사");
    }

    /** 핵심인재와의 1:1 대화형 면담 결과를 반영한다 (인재당 2개월 쿨다운). */
    @Transactional
    public ActionResult conductCoreInterview(long playerId, long employeeId, String responseKey) {
        return conductCoreInterview(playerId, employeeId, "CANDID", responseKey);
    }

    /** 핵심인재와의 2라운드 대화형 1:1 면담 (1R 태도 + 2R 합의안 + 누적 신뢰도 기억). */
    @Transactional
    public ActionResult conductCoreInterview(long playerId, long employeeId, String toneKey, String responseKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return ActionResult.failure("플레이어 정보를 찾을 수 없습니다.");
        }
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return ActionResult.failure("운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return ActionResult.failure("운영중단 상태에서는 면담을 진행할 수 없습니다.");
        }
        CompanyCoreEmployee employee = employeeRepository.findById(employeeId).orElse(null);
        if (employee == null || !employee.getCompany().getId().equals(company.getId()) || !employee.isActive()) {
            return ActionResult.failure("면담 가능한 재직 핵심인재가 아닙니다.");
        }
        int currentMonth = Math.max(1, company.getMarketMonthsProcessed());
        if (!employee.canInterviewAt(currentMonth)) {
            return ActionResult.failure(employee.getName() + " 님은 최근 면담을 마쳐 2개월 후 다시 면담할 수 있습니다.");
        }
        String normalizedTone = (toneKey == null || toneKey.isBlank()) ? "CANDID" : toneKey;
        int toneRiskDelta;
        int toneTrustDelta;
        switch (normalizedTone) {
            case "EMPATHY" -> {
                toneRiskDelta = -6;
                toneTrustDelta = 12;
            }
            case "CANDID" -> {
                toneRiskDelta = -2;
                toneTrustDelta = 6;
            }
            case "TOUGH" -> {
                toneRiskDelta = 4;
                toneTrustDelta = -5;
            }
            default -> {
                return ActionResult.failure("유효하지 않은 면담 대화 태도입니다.");
            }
        }
        if (responseKey == null) {
            return ActionResult.failure("유효하지 않은 면담 답변입니다.");
        }
        switch (responseKey) {
            case "BONUS_AND_RAISE" -> {
                long bonus = employee.interviewBonusCost();
                if (!cashLedgerService.withdraw(
                        company,
                        "core-interview:" + employee.getId() + ":" + currentMonth,
                        CompanyCashFlowType.OPERATING,
                        "핵심인재 1:1 면담 격려금 · " + employee.getName(),
                        bonus
                )) {
                    return ActionResult.failure("격려금 지급에 필요한 법인 현금이 부족합니다.");
                }
                if ("TOUGH".equals(normalizedTone)) {
                    company.applyDilemmaOutcome(0, 0, 0, 1, 0, 0, 0.0, 0.0);
                }
                int totalRisk = -35 + toneRiskDelta;
                employee.adjustResignationRisk(totalRisk);
                employee.addWorkExperience(8.0, 1.0);
                employee.addInterviewTrust(toneTrustDelta + 10);
                employee.recordInterview(currentMonth);
                return ActionResult.success(employee.getName() + " 님 1:1 면담 완료 · 특별 격려금 지급 · 퇴사위험 "
                        + totalRisk + " · 경험치 +8 · 신뢰 " + employee.getInterviewTrust());
            }
            case "EMPOWER_VISION" -> {
                if ("TOUGH".equals(normalizedTone)) {
                    company.applyDilemmaOutcome(0, 0, 0, 1, 0, 0, 0.0, 0.0);
                }
                int totalRisk = -18 + toneRiskDelta;
                employee.adjustResignationRisk(totalRisk);
                employee.addWorkExperience(4.0, 1.0);
                employee.addInterviewTrust(toneTrustDelta + 6);
                employee.recordInterview(currentMonth);
                return ActionResult.success(employee.getName() + " 님 1:1 면담 완료 · 권한 위임 및 비전 공유 · 퇴사위험 "
                        + totalRisk + " · 경험치 +4 · 신뢰 " + employee.getInterviewTrust());
            }
            case "STRICT_EXPECTATION" -> {
                if ("TOUGH".equals(normalizedTone)) {
                    company.applyDilemmaOutcome(0, 0, 0, 1, 0, 0, 0.0, 0.0);
                }
                int totalRisk = 8 + toneRiskDelta;
                employee.adjustResignationRisk(totalRisk);
                company.applyDilemmaOutcome(0, 1, 0, 1, 0, 0, 0.0, 0.0);
                employee.addInterviewTrust(toneTrustDelta - 4);
                employee.recordInterview(currentMonth);
                return ActionResult.success(employee.getName() + " 님 1:1 면담 완료 · 성과 독려 · 완성도 +1 · 안정성 +1 (퇴사위험 +"
                        + Math.max(0, totalRisk) + ")");
            }
            default -> {
                return ActionResult.failure("유효하지 않은 면담 답변입니다.");
            }
        }
    }

    /** 복리후생·사무실 부대비용(+20%)을 포함한 일반인력 1인 실제 월 인건비. */
    public long effectiveGeneralMonthlyCost(PlayerCompany company, CompanyDepartmentType type) {
        long base = generalMonthlySalary(company, type);
        return Math.round(base * 1.20);
    }

    /** 전사 조직관리 한도에서 재직·입사대기 전 인원을 제외한 남은 수용 가능 인원. */
    @Transactional(readOnly = true)
    public int remainingOrganizationSlots(PlayerCompany company) {
        int coreEmployees = (int) cachedCompanyEmployees(company).stream()
                .filter(employee -> !employee.isResigned())
                .count();
        return Math.max(0, organizationLimit(company) - coreEmployees - committedGeneralEmployeeCount(company));
    }

    /**
     * 현재 가동률이 90% 초과인 부서에 대해 목표 가동률(85% 이하) 해소에 필요한 권장 채용 인원을 계산한다.
     * 이번 달 채용 한도와 조직관리 잔여 한도 범위로 제한한다.
     */
    @Transactional(readOnly = true)
    public int recommendedHireCount(PlayerCompany company, CompanyDepartment department) {
        int maxPossible = Math.min(remainingMonthlyHireLimit(company), remainingOrganizationSlots(company));
        return recommendedHireCount(company, department, maxPossible);
    }

    /** 이미 산출된 최대 채용 가능 인원(maxPossible)을 재사용해 중복 DB 조회 없이 권장 인원을 계산한다. */
    @Transactional(readOnly = true)
    public int recommendedHireCount(PlayerCompany company, CompanyDepartment department, int maxPossible) {
        if (maxPossible <= 0) {
            return 0;
        }
        DepartmentLoad load = departmentLoad(company, department);
        if (load.utilizationPercent() <= 90) {
            return 0;
        }
        int currentCap = Math.max(1, load.capacity());
        double neededRatio = (load.totalWorkload() / 0.85) / currentCap;
        if (neededRatio <= 1.0) {
            return 1;
        }
        int baseline = baselineGeneralEmployees(department.getDepartmentType());
        double effectiveNow = Math.max(1.0, department.getGeneralEmployeeCount() + department.getPendingHireCount());
        double currentLog = Math.log(1.0 + effectiveNow / baseline) / Math.log(2.0);
        double targetLog = currentLog * neededRatio;
        double targetEmployees = baseline * (Math.pow(2.0, Math.min(targetLog, 10.0)) - 1.0);
        int needed = Math.max(1, (int) Math.ceil(targetEmployees - effectiveNow));
        return Math.min(needed, maxPossible);
    }

    private List<CompanyCoreEmployee> cachedCompanyEmployees(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "coreEmployees",
                () -> employeeRepository.findByCompanyOrderById(company));
    }

    private List<CompanyDepartment> cachedCompanyDepartments(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "departments",
                () -> departmentRepository.findByCompanyOrderById(company));
    }

    @Transactional(readOnly = true)
    public List<CompanyCoreEmployee> employees(PlayerCompany company, CompanyDepartmentType type) {
        return cachedCompanyEmployees(company).stream()
                .filter(employee -> employee.getDepartmentType() == type && employee.isContributing())
                .toList();
    }

    /** 부서에 임명된 팀장. 전문 연수로 자리를 비운 동안에도 팀장은 그대로다. */
    @Transactional(readOnly = true)
    public Optional<CompanyCoreEmployee> teamLeader(PlayerCompany company, CompanyDepartmentType type) {
        return allEmployees(company, type).stream().filter(CompanyCoreEmployee::isTeamLeader).findFirst();
    }

    @Transactional(readOnly = true)
    public List<CompanyCoreEmployee> allEmployees(PlayerCompany company, CompanyDepartmentType type) {
        return cachedCompanyEmployees(company).stream()
                .filter(employee -> employee.getDepartmentType() == type && !employee.isResigned())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CompanyCoreEmployee> resignationWarnings(PlayerCompany company) {
        return cachedCompanyEmployees(company).stream()
                .filter(employee -> employee.isActive() && employee.getResignationNoticeMonths() > 0)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<com.game.buildingstory.domain.CompanyTalentCandidate> availableCandidates(
            PlayerCompany company,
            CompanyDepartmentType type
    ) {
        var hiredKeys = new HashSet<>(cachedCompanyEmployees(company).stream()
                .map(CompanyCoreEmployee::getCandidateKey)
                .toList());
        var growthStage = growthService.stage(company);
        return talentCatalog.all().stream()
                .filter(candidate -> candidate.departmentType() == type
                        && talentCatalog.isAvailableAt(candidate.key(), growthStage)
                        && !hiredKeys.contains(candidate.key()))
                .toList();
    }

    @Transactional(readOnly = true)
    public int departmentExpertise(PlayerCompany company, CompanyDepartmentType type) {
        List<Double> contributions = employees(company, type).stream()
                .map(employee -> employee.getAbility()
                        * employee.gradeEfficiency()
                        * (0.9 + employee.getOrganizationFit() / 500.0))
                .sorted(Comparator.reverseOrder())
                .limit(EXPERTISE_WEIGHTS.length)
                .toList();
        double weighted = 0;
        for (int index = 0; index < contributions.size(); index++) {
            weighted += contributions.get(index) * EXPERTISE_WEIGHTS[index];
        }
        return (int) Math.round(Math.max(0, Math.min(100, weighted / 1.35)));
    }

    @Transactional(readOnly = true)
    public int monthlyCapacity(PlayerCompany company, CompanyDepartment department) {
        return monthlyCapacity(company, department, department.getGeneralEmployeeCount()
                - department.getAdaptingEmployeeCount()
                + department.getAdaptingEmployeeCount() * ADAPTING_CAPACITY_RATE);
    }

    /** 입사 대기자와 추가 채용자가 들어온 첫 달의 처리능력이다. 퇴사는 예측하지 않는다. */
    public int capacityAfterHiring(PlayerCompany company, CompanyDepartment department, int additionalHires) {
        return monthlyCapacity(company, department, department.getGeneralEmployeeCount()
                + (department.getPendingHireCount() + additionalHires) * ADAPTING_CAPACITY_RATE);
    }

    private int monthlyCapacity(PlayerCompany company, CompanyDepartment department, double effectiveEmployees) {
        int baseline = baselineGeneralEmployees(department.getDepartmentType());
        double organizationCapacity = Math.min(1000,
                100 * (Math.log(1 + effectiveEmployees / baseline) / Math.log(2)));
        double skillFactor = 0.8 + department.getAverageGeneralSkill() / 250.0;
        double expertiseFactor = 0.75 + departmentExpertise(company, department.getDepartmentType()) / 200.0;
        var leader = employees(company, department.getDepartmentType()).stream()
                .filter(CompanyCoreEmployee::isTeamLeader)
                .findFirst();
        double leaderFactor = leader
                .map(employee -> 1 + (5 + employee.getLeadership() / 10.0) / 100.0)
                .orElse(1.0);
        double directiveFactor = leader.isEmpty() ? 1.0 : switch (department.getLeaderDirective()) {
            case "SPEED_FIRST" -> 1.12;
            case "QUALITY_FIRST" -> 0.95;
            default -> 1.0;
        };
        return (int) Math.round(organizationCapacity * skillFactor * expertiseFactor * leaderFactor * directiveFactor
                * secretaryService.chiefEfficiencyMultiplier(company)
                * company.getOrganizationSystem().getCapacityMultiplier()
                * headquartersService.departmentEfficiencyMultiplier(company));
    }

    @Transactional(readOnly = true)
    public DepartmentLoad departmentLoad(PlayerCompany company, CompanyDepartment department) {
        return CompanyReadCache.forCompany(company.getId(), "deptLoad:" + department.getDepartmentType().name(), () -> {
            int capacity = monthlyCapacity(company, department);
            int baseWorkload = baseWorkload(company, department.getDepartmentType());
            int totalWorkload = Math.addExact(baseWorkload, department.getAllocatedMajorWorkload());
            double utilization = capacity == 0 ? 0 : totalWorkload * 100.0 / capacity;
            int slotLimit = capacity == 0 ? 0 : majorWorkSlotLimit(capacity);
            return new DepartmentLoad(
                    capacity,
                    baseWorkload,
                    department.getAllocatedMajorWorkload(),
                    totalWorkload,
                    utilization,
                    capacity == 0 ? "운영 불가" : utilizationStatus(utilization),
                    capacity == 0 ? "danger" : utilizationTone(utilization),
                    slotLimit,
                    department.getActiveMajorWorkCount(),
                    Math.max(0, slotLimit - department.getActiveMajorWorkCount()),
                    Math.max(0, capacity - totalWorkload)
            );
        });
    }

    @Transactional(readOnly = true)
    public DepartmentLoad departmentLoad(PlayerCompany company, CompanyDepartmentType type) {
        return departmentLoad(company, department(company, type));
    }

    /** 현재 처리능력에서 기본업무를 제외한 여력을 진행 중인 주요 업무에 비례 배분한다. */
    @Transactional(readOnly = true)
    public int effectiveMajorWork(
            PlayerCompany company,
            CompanyDepartmentType type,
            int reservedWork
    ) {
        return effectiveMajorWork(company, type, reservedWork, 0);
    }

    /** 신규 주요 업무 착수 전(예약 전) 시점에서 해당 업무량 예약 후 예상 실효 처리량을 계산한다. */
    @Transactional(readOnly = true)
    public int projectedEffectiveMajorWork(
            PlayerCompany company,
            CompanyDepartmentType type,
            int additionalReservedWork
    ) {
        return effectiveMajorWork(company, type, additionalReservedWork, additionalReservedWork);
    }

    private int effectiveMajorWork(
            PlayerCompany company,
            CompanyDepartmentType type,
            int reservedWork,
            int additionalAllocated
    ) {
        if (reservedWork <= 0) {
            return 0;
        }
        CompanyDepartment department = department(company, type);
        DepartmentLoad load = departmentLoad(company, department);
        int availableForMajorWork = Math.max(0, load.capacity() - load.baseWorkload());
        int allocated = department.getAllocatedMajorWorkload() + Math.max(0, additionalAllocated);
        if (availableForMajorWork == 0 || allocated == 0) {
            return 0;
        }
        double allocationRatio = Math.min(1.0, availableForMajorWork / (double) allocated);
        return Math.max(1, (int) Math.floor(reservedWork * allocationRatio));
    }

    @Transactional
    public void reserveMajorWork(PlayerCompany company, CompanyDepartmentType type, int workload) {
        company.reserveMajorWork(companyMajorWorkSlotLimit(company));
        CompanyDepartment department = department(company, type);
        DepartmentLoad load = departmentLoad(company, department);
        int maximumAllocatedWorkload = Math.max(0,
                (int) Math.floor(load.capacity() * 1.30) - load.baseWorkload());
        try {
            department.reserveMajorWork(workload, load.slotLimit(), maximumAllocatedWorkload);
        } catch (RuntimeException exception) {
            company.releaseMajorWork();
            throw exception;
        }
    }

    /** 명령 화면이 실제 예약과 같은 슬롯·가동률 조건으로 실행 가능 여부를 안내할 때 사용한다. */
    @Transactional(readOnly = true)
    public boolean canReserveMajorWork(
            PlayerCompany company,
            CompanyDepartmentType type,
            int workload
    ) {
        if (workload <= 0 || company.getActiveMajorWorkCount() >= companyMajorWorkSlotLimit(company)) {
            return false;
        }
        CompanyDepartment department = department(company, type);
        DepartmentLoad load = departmentLoad(company, department);
        int maximumAllocatedWorkload = Math.max(0,
                (int) Math.floor(load.capacity() * 1.30) - load.baseWorkload());
        return load.availableSlots() > 0
                && department.getAllocatedMajorWorkload() + workload <= maximumAllocatedWorkload;
    }

    @Transactional
    public void releaseMajorWork(PlayerCompany company, CompanyDepartmentType type, int workload) {
        department(company, type).releaseMajorWork(workload);
        company.releaseMajorWork();
    }

    @Transactional(readOnly = true)
    public long rawEmployeePayroll(PlayerCompany company) {
        long corePayroll = cachedCompanyEmployees(company).stream()
                .filter(CompanyCoreEmployee::isActive)
                .mapToLong(CompanyCoreEmployee::monthlySalary)
                .sum();
        long generalPayroll = cachedCompanyDepartments(company).stream()
                .mapToLong(department -> (long) department.getGeneralEmployeeCount()
                        * generalMonthlySalary(company, department.getDepartmentType()))
                .sum();
        return Math.addExact(corePayroll, generalPayroll);
    }

    @Transactional(readOnly = true)
    public long monthlyPayroll(PlayerCompany company) {
        long employeePayroll = rawEmployeePayroll(company);
        long officePct = headquartersService.officeBenefitPercent(company);
        long benefitsAndOfficeCost = Math.multiplyExact(employeePayroll, officePct) / 100L;
        return Math.addExact(employeePayroll, benefitsAndOfficeCost);
    }

    public long generalMonthlySalary(CompanyDepartmentType type) {
        return switch (type) {
            case AI_DEVELOPMENT -> 3_300_000L;
            case SALES_MARKETING -> 3_000_000L;
            case SERVICE_OPERATIONS -> 2_800_000L;
            case HR_ORGANIZATION -> 3_000_000L;
            case STRATEGY_FINANCE -> 3_300_000L;
        };
    }

    public long generalMonthlySalary(PlayerCompany company, CompanyDepartmentType type) {
        double annualRaiseMultiplier = Math.pow(1.02, company.getMarketMonthsProcessed() / 12);
        double multiplier = annualRaiseMultiplier * company.generalSalaryStageMultiplier();
        return Math.round(generalMonthlySalary(type) * multiplier);
    }

    public long hiringFeePerPerson(CompanyDepartmentType type) {
        return Math.multiplyExact(generalMonthlySalary(type), 12) * EXTERNAL_RECRUITER_FEE_PERCENT / 100;
    }

    public long hiringFeePerPerson(PlayerCompany company, CompanyDepartmentType type) {
        boolean hasHr = cachedCompanyDepartments(company).stream()
                .anyMatch(d -> d.getDepartmentType() == CompanyDepartmentType.HR_ORGANIZATION);
        return hiringFeePerPerson(company, type, hasHr);
    }

    /** 인사조직팀 보유 여부를 외부에서 전달받아 부서 루프 내 중복 DB 조회를 방지한다. */
    public long hiringFeePerPerson(PlayerCompany company, CompanyDepartmentType type, boolean hasHrDepartment) {
        int feePercent = hasHrDepartment ? INTERNAL_RECRUITER_FEE_PERCENT : EXTERNAL_RECRUITER_FEE_PERCENT;
        return Math.multiplyExact(generalMonthlySalary(company, type), 12) * feePercent / 100;
    }

    @Transactional(readOnly = true)
    public int remainingMonthlyHireLimit(PlayerCompany company) {
        int pending = cachedCompanyDepartments(company).stream()
                .mapToInt(CompanyDepartment::getPendingHireCount)
                .sum();
        return Math.max(0, monthlyHireLimit(company) - pending);
    }

    /** 한 달에 실제로 뽑을 수 있는 인원. 조직관리 시스템 한도와 인사조직팀의 남는 처리능력 중 작은 쪽이다. */
    public int monthlyHireLimit(PlayerCompany company) {
        int systemLimit = systemHireLimit(company);
        return cachedCompanyDepartments(company).stream()
                .filter(d -> d.getDepartmentType() == CompanyDepartmentType.HR_ORGANIZATION)
                .findFirst()
                .map(department -> Math.min(systemLimit, departmentLoad(company, department).availableCapacity()))
                .orElse(systemLimit);
    }

    int systemHireLimit(PlayerCompany company) {
        return company.getOrganizationSystem().monthlyHireLimit(totalGeneralEmployees(company));
    }

    /** 채용을 늦추는 것이 시스템 한도가 아니라 인사조직팀일 때, 무엇을 하면 되는지 알려 준다. 아니면 빈 문자열이다. */
    @Transactional(readOnly = true)
    public String hrHiringAdvice(PlayerCompany company) {
        int limit = monthlyHireLimit(company);
        if (limit >= systemHireLimit(company)) {
            return "";
        }
        return limit == 0
                ? "인사조직팀 업무가 꽉 차 아무도 뽑을 수 없습니다. 다른 부서 직원을 인사조직팀으로 옮기세요."
                : "인사조직팀 일손이 모자라 한 달에 " + limit + "명까지만 뽑을 수 있습니다. 인사조직팀을 늘리면 더 빨리 뽑습니다.";
    }

    @Transactional(readOnly = true)
    public int maximumApprovedHeadcount(PlayerCompany company, CompanyDepartment target) {
        int coreCount = (int) cachedCompanyEmployees(company).stream()
                .filter(employee -> !employee.isResigned())
                .count();
        List<CompanyDepartment> allDepartments = cachedCompanyDepartments(company);
        return maximumApprovedHeadcount(company, target, coreCount, allDepartments, organizationLimit(company));
    }

    /** 사전 로드된 인원·부서 목록을 재사용해 부서 루프 내 중복 DB 조회 없이 승인 정원 상한을 계산한다. */
    public int maximumApprovedHeadcount(
            PlayerCompany company,
            CompanyDepartment target,
            int activeCoreCount,
            List<CompanyDepartment> allDepartments,
            int orgLimit
    ) {
        int otherDepartmentsCommitted = allDepartments.stream()
                .filter(department -> department.getDepartmentType() != target.getDepartmentType())
                .mapToInt(department -> department.getGeneralEmployeeCount() + department.getPendingHireCount())
                .sum();
        return Math.max(0, orgLimit - activeCoreCount - otherDepartmentsCommitted);
    }

    @Transactional(readOnly = true)
    public int activeCoreEmployeeCount(PlayerCompany company) {
        return (int) cachedCompanyEmployees(company).stream()
                .filter(employee -> !employee.isResigned())
                .count();
    }

    /**
     * 조직 한도는 실제 재직자와 입사 승인이 끝난 대기자만 소비한다.
     * 승인 정원은 향후 채용 계획이므로 이 값에 포함하지 않는다.
     */
    private int committedGeneralEmployeeCount(PlayerCompany company) {
        return cachedCompanyDepartments(company).stream()
                .mapToInt(department -> department.getGeneralEmployeeCount() + department.getPendingHireCount())
                .sum();
    }

    public int organizationLimit(PlayerCompany company) {
        if (company.getOrganizationSystem() == CompanyOrganizationSystem.MANUAL
                && cachedCompanyDepartments(company).stream()
                .noneMatch(d -> d.getDepartmentType() == CompanyDepartmentType.HR_ORGANIZATION)) {
            return 80;
        }
        return company.getOrganizationSystem().getEmployeeLimit();
    }

    @Transactional(readOnly = true)
    public int totalGeneralEmployees(PlayerCompany company) {
        return cachedCompanyDepartments(company).stream()
                .mapToInt(CompanyDepartment::getGeneralEmployeeCount)
                .sum();
    }

    @Transactional(readOnly = true)
    public int totalEmployees(PlayerCompany company) {
        int core = (int) cachedCompanyEmployees(company).stream()
                .filter(employee -> !employee.isResigned())
                .count();
        return Math.addExact(core, totalGeneralEmployees(company));
    }

    private PlayerCompany launchedCompany(Player player) {
        PlayerCompany company = companyRepository.findByPlayer(player).orElseThrow();
        if (!company.getTutorialStage().isOperational()) {
            throw new IllegalStateException("제품 출시 후 조직을 관리할 수 있습니다");
        }
        return company;
    }

    private CompanyDepartment department(PlayerCompany company, CompanyDepartmentType type) {
        return cachedCompanyDepartments(company).stream()
                .filter(d -> d.getDepartmentType() == type)
                .findFirst()
                .orElseThrow();
    }

    private int baselineGeneralEmployees(CompanyDepartmentType type) {
        return switch (type) {
            case AI_DEVELOPMENT -> 10;
            case SALES_MARKETING -> 3;
            case SERVICE_OPERATIONS -> 5;
            case HR_ORGANIZATION, STRATEGY_FINANCE -> 5;
        };
    }

    private int baseWorkload(PlayerCompany company, CompanyDepartmentType type) {
        return switch (type) {
            case AI_DEVELOPMENT -> 50 + company.getTechnicalDebt()
                    + headquartersService.extraTechDispatchWorkload(company) / 2;
            case SALES_MARKETING -> 65 + (int) Math.min(35, company.getPaidUsers() / 20_000);
            case SERVICE_OPERATIONS -> 55 + (int) Math.min(45, company.getPaidUsers() / 8_000)
                    + headquartersService.extraTechDispatchWorkload(company) / 2;
            case HR_ORGANIZATION -> 35 + Math.min(80, Math.max(0, totalGeneralEmployees(company) - 100) / 8)
                    + headquartersService.extraHrWorkload(company);
            case STRATEGY_FINANCE -> 30 + headquartersService.extraStrategyFinanceWorkload(company)
                    + company.getSeriesFundingRound() * 8
                    + (int) Math.min(50, company.getPaidUsers() / 50_000);
        };
    }

    private int majorWorkSlotLimit(int capacity) {
        if (capacity < 180) return 1;
        if (capacity < 350) return 2;
        if (capacity < 650) return 3;
        return 4;
    }

    public int companyMajorWorkSlotLimit(PlayerCompany company) {
        int baseLimit = growthService.stage(company).getMajorWorkSlotLimit();
        return Math.max(1, baseLimit - CompanyFinanceService.governanceWorkSlotPenalty(
                company.getPlayerOwnershipPercent()));
    }

    private int calculateResignationRisk(PlayerCompany company, CompanyCoreEmployee employee) {
        int risk = 0;
        double salaryRatio = employee.getExpectedAnnualSalary() == 0
                ? 1.0
                : employee.getAnnualSalary() / (double) employee.getExpectedAnnualSalary();
        if (salaryRatio < 0.90) risk += 25;
        else if (salaryRatio < 1.0) risk += 10;
        else if (salaryRatio >= 1.10) risk -= 10;

        CompanyDepartment department = department(company, employee.getDepartmentType());
        double utilization = departmentLoad(company, department).utilizationPercent();
        if (employee.getConsecutiveOverloadMonths() >= 2) risk += 15;
        if (utilization > 120) risk += 25;
        if (employee.getOrganizationFit() < 50) risk += 15;
        else if (employee.getOrganizationFit() >= 75) risk -= 10;
        if (employee.getGrade() >= 5 && employee.prefersManagement() && !employee.isTeamLeader()) risk += 10;
        if (cashRunwayBelowThreeMonths(company)) risk += 20;
        if (profitableAndGrowing(company)) risk -= 10;
        if (employee.hasActiveRetentionAgreement(company.getPlayer().getElapsedDays())) risk -= 35;
        risk -= hrExpertise(company) / 10;
        risk -= headquartersService.turnoverReductionPercent(company);
        risk += employee.getResignationRiskAdjustment();
        return Math.max(0, Math.min(100, risk));
    }

    private int hrExpertise(PlayerCompany company) {
        return departmentRepository.findByCompanyAndDepartmentType(
                        company, CompanyDepartmentType.HR_ORGANIZATION)
                .map(ignored -> departmentExpertise(company, CompanyDepartmentType.HR_ORGANIZATION))
                .orElse(0);
    }

    /** 인사 전문성이 높을수록 일반인력 평균숙련이 더 짧은 주기로 상승한다. */
    private void applyGeneralWorkforceEducation(PlayerCompany company, int hrExpertise) {
        int interval = hrExpertise >= 80 ? 3 : hrExpertise >= 60 ? 6 : hrExpertise >= 40 ? 12 : 0;
        int completedMonths = company.getMarketMonthsProcessed() + 1;
        if (interval == 0 || completedMonths % interval != 0) {
            return;
        }
        departmentRepository.findByCompanyOrderById(company).stream()
                .filter(department -> department.getGeneralEmployeeCount() > 0)
                .forEach(department -> department.improveAverageGeneralSkill(1));
    }

    private boolean cashRunwayBelowThreeMonths(PlayerCompany company) {
        var settlements = monthlySettlementRepository.findByCompanyOrderByPeriodIndexDesc(company);
        if (settlements.isEmpty()) {
            return false;
        }
        var latest = settlements.getFirst();
        long monthlyCost = Math.addExact(
                Math.addExact(latest.getPayrollCost(), latest.getCloudCost()),
                Math.addExact(
                        Math.addExact(
                                Math.addExact(latest.getDevelopmentCost(), latest.getMarketingCost()),
                                latest.getPlatformCost()),
                        latest.getIncidentCost())
        );
        return monthlyCost > 0 && company.getCorporateCash() < Math.multiplyExact(monthlyCost, 3L);
    }

    private boolean profitableAndGrowing(PlayerCompany company) {
        var settlements = monthlySettlementRepository.findByCompanyOrderByPeriodIndexDesc(company);
        return settlements.size() >= 2
                && settlements.getFirst().getOperatingProfit() > 0
                && settlements.getFirst().getSubscriptionRevenue() > settlements.get(1).getSubscriptionRevenue();
    }

    private String utilizationStatus(double utilization) {
        if (utilization < 70) return "인력 과잉";
        if (utilization < 90) return "여유";
        if (utilization <= 110) return "정상";
        if (utilization <= 130) return "과부하";
        return "위험";
    }

    private String utilizationTone(double utilization) {
        if (utilization < 70) return "muted";
        if (utilization < 90) return "good";
        if (utilization <= 110) return "";
        if (utilization <= 130) return "warn";
        return "danger";
    }

    public record WorkforceMonthResult(
            int onboardedEmployees,
            int onboardedCoreEmployees,
            int promotedCoreEmployees,
            int resignedGeneralEmployees,
            int resignedCoreEmployees,
            int resignationWarnings
    ) {
    }

    public record DepartmentLoad(
            int capacity,
            int baseWorkload,
            int allocatedMajorWorkload,
            int totalWorkload,
            double utilizationPercent,
            String status,
            String tone,
            int slotLimit,
            int usedSlots,
            int availableSlots,
            int availableCapacity
    ) {
    }
}
