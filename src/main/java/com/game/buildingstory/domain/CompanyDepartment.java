package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** 플레이어 법인의 부서별 집계 인력 상태다. */
@Entity
@Table(name = "company_department", uniqueConstraints =
        @UniqueConstraint(name = "uk_company_department_type", columnNames = {"company_id", "department_type"}))
public class CompanyDepartment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PlayerCompany company;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(40)")
    private CompanyDepartmentType departmentType;

    private int generalEmployeeCount;
    private Integer averageGeneralSkill;
    private Integer approvedHeadcount;
    private Integer pendingHireCount;
    private Integer adaptingEmployeeCount;
    private Integer activeMajorWorkCount;
    private Integer allocatedMajorWorkload;
    private Double generalResignationCarry;
    private Integer lastGeneralResignations;
    private Double lastGeneralResignationRate;
    @Column(length = 30)
    private String leaderDirective;
    private Boolean autonomousMode;
    /** 비서가 이 부서의 월간 업무를 마지막으로 한 달. 오래 쉰 부서부터 하게 한다. */
    private Integer lastDelegatedMonth;

    protected CompanyDepartment() {
    }

    public CompanyDepartment(PlayerCompany company, CompanyDepartmentType departmentType) {
        this.company = company;
        this.departmentType = departmentType;
        this.averageGeneralSkill = 50;
    }

    public Long getId() { return id; }
    public PlayerCompany getCompany() { return company; }
    public CompanyDepartmentType getDepartmentType() { return departmentType; }
    public int getGeneralEmployeeCount() { return generalEmployeeCount; }
    public int getAverageGeneralSkill() { return averageGeneralSkill == null ? 50 : averageGeneralSkill; }
    public int getApprovedHeadcount() { return approvedHeadcount == null ? generalEmployeeCount : approvedHeadcount; }
    public int getPendingHireCount() { return pendingHireCount == null ? 0 : pendingHireCount; }
    public int getAdaptingEmployeeCount() { return adaptingEmployeeCount == null ? 0 : adaptingEmployeeCount; }
    public int getActiveMajorWorkCount() { return activeMajorWorkCount == null ? 0 : activeMajorWorkCount; }
    public int getAllocatedMajorWorkload() { return allocatedMajorWorkload == null ? 0 : allocatedMajorWorkload; }
    public int getLastGeneralResignations() { return lastGeneralResignations == null ? 0 : lastGeneralResignations; }
    public double getLastGeneralResignationRate() { return lastGeneralResignationRate == null ? 0.0 : lastGeneralResignationRate; }
    public String getLeaderDirective() {
        return leaderDirective == null || leaderDirective.isBlank() ? "BALANCED" : leaderDirective;
    }

    public void changeLeaderDirective(String directive) {
        if (!"BALANCED".equals(directive)
                && !"QUALITY_FIRST".equals(directive)
                && !"SPEED_FIRST".equals(directive)) {
            throw new IllegalArgumentException("유효하지 않은 팀장 지휘 방침입니다.");
        }
        this.leaderDirective = directive;
    }

    public int getLastDelegatedMonth() { return lastDelegatedMonth == null ? 0 : lastDelegatedMonth; }
    public void recordDelegatedMonth(int month) { lastDelegatedMonth = month; }

    public boolean isAutonomousMode() {
        return Boolean.TRUE.equals(autonomousMode);
    }

    public void toggleAutonomousMode() {
        this.autonomousMode = !isAutonomousMode();
    }

    public String getLeaderDirectiveLabel() {
        return switch (getLeaderDirective()) {
            case "QUALITY_FIRST" -> "품질·안정 우선 (처리 -5% · 안정성/부채 개선)";
            case "SPEED_FIRST" -> "속도·생산성 집중 (처리 +12% · 과부하 주의)";
            default -> "균형 지휘 (표준 운영)";
        };
    }

    /** 부서 간 전배(송출): 최소 1명은 남겨두고 이동하며 승인 정원도 동기화한다. */
    public void transferOutGeneralEmployees(int count) {
        if (count <= 0 || generalEmployeeCount - count < 1) {
            throw new IllegalArgumentException("전배 후에도 부서에는 최소 1명의 일반인력이 남아야 합니다.");
        }
        generalEmployeeCount -= count;
        adaptingEmployeeCount = Math.min(getAdaptingEmployeeCount(), generalEmployeeCount);
        approvedHeadcount = Math.max(generalEmployeeCount + getPendingHireCount(), getApprovedHeadcount() - count);
    }

    /** 부서 간 전배(수신): 수신 인원은 1개월 적응 인력으로 합류하며 승인 정원도 필요 시 자동 확보한다. */
    public void transferInGeneralEmployees(int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("전배 인원은 1명 이상이어야 합니다.");
        }
        generalEmployeeCount = Math.addExact(generalEmployeeCount, count);
        adaptingEmployeeCount = Math.addExact(getAdaptingEmployeeCount(), count);
        approvedHeadcount = Math.max(getApprovedHeadcount(), generalEmployeeCount + getPendingHireCount());
    }

    /** 희망퇴직(구조조정): 일반인력을 감축하고 승인 정원도 함께 조정한다. */
    public void voluntaryRetireGeneralEmployees(int count) {
        if (count <= 0 || generalEmployeeCount - count < 1) {
            throw new IllegalArgumentException("희망퇴직 후에도 부서에는 최소 1명의 일반인력이 남아야 합니다.");
        }
        generalEmployeeCount -= count;
        adaptingEmployeeCount = Math.min(getAdaptingEmployeeCount(), generalEmployeeCount);
        approvedHeadcount = Math.max(generalEmployeeCount + getPendingHireCount(), getApprovedHeadcount() - count);
    }

    public void assignFoundingWorkforce(int count) {
        if (generalEmployeeCount != 0) {
            throw new IllegalStateException("창업 일반인력은 한 번만 배치할 수 있습니다");
        }
        generalEmployeeCount = count;
        approvedHeadcount = count;
        pendingHireCount = 0;
        adaptingEmployeeCount = 0;
        activeMajorWorkCount = 0;
        allocatedMajorWorkload = 0;
    }

    public void changeApprovedHeadcount(int count) {
        if (count < generalEmployeeCount + getPendingHireCount()) {
            throw new IllegalArgumentException("승인 정원은 재직자와 입사 대기 인원보다 적을 수 없습니다");
        }
        approvedHeadcount = count;
    }

    public void requestHires(int count) {
        if (count <= 0 || generalEmployeeCount + getPendingHireCount() + count > getApprovedHeadcount()) {
            throw new IllegalArgumentException("승인 정원 안에서 1명 이상 채용해야 합니다");
        }
        pendingHireCount = Math.addExact(getPendingHireCount(), count);
    }

    /** 지난달 적응 인력은 정상화하고, 대기 중인 채용자는 이번 달 적응 인력으로 입사시킨다. */
    public int advanceHiringMonth() {
        int onboarded = getPendingHireCount();
        adaptingEmployeeCount = onboarded;
        generalEmployeeCount = Math.addExact(generalEmployeeCount, onboarded);
        pendingHireCount = 0;
        return onboarded;
    }

    /** 일반인력을 개인화하지 않고 기대 퇴사 인원을 누적해 정수 인원만 월별로 차감한다. */
    public int applyGeneralAttrition(double monthlyRate) {
        double boundedRate = Math.max(0.001, Math.min(0.02, monthlyRate));
        double expectedResignations = (generalResignationCarry == null ? 0.0 : generalResignationCarry)
                + generalEmployeeCount * boundedRate;
        int resignations = Math.min(generalEmployeeCount, (int) Math.floor(expectedResignations));
        generalResignationCarry = expectedResignations - resignations;
        generalEmployeeCount -= resignations;
        adaptingEmployeeCount = Math.min(getAdaptingEmployeeCount(), generalEmployeeCount);
        lastGeneralResignations = resignations;
        lastGeneralResignationRate = boundedRate;
        return resignations;
    }

    /** 인사조직팀의 교육 효과를 부서 단위 평균숙련에 반영한다. */
    public void improveAverageGeneralSkill(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("숙련도 증가량은 1 이상이어야 합니다");
        }
        averageGeneralSkill = Math.min(100, getAverageGeneralSkill() + amount);
    }

    public void reserveMajorWork(int workload, int slotLimit, int maximumWorkload) {
        if (workload <= 0) {
            throw new IllegalArgumentException("업무량은 1 이상이어야 합니다");
        }
        if (getActiveMajorWorkCount() >= slotLimit) {
            throw new IllegalStateException("부서 슬롯이 부족합니다");
        }
        if (getAllocatedMajorWorkload() + workload > maximumWorkload) {
            throw new IllegalStateException("예상 가동률이 130%를 넘어 신규 업무를 시작할 수 없습니다");
        }
        activeMajorWorkCount = getActiveMajorWorkCount() + 1;
        allocatedMajorWorkload = Math.addExact(getAllocatedMajorWorkload(), workload);
    }

    public void releaseMajorWork(int workload) {
        if (workload <= 0 || getActiveMajorWorkCount() <= 0 || workload > getAllocatedMajorWorkload()) {
            throw new IllegalArgumentException("해제할 주요 업무가 올바르지 않습니다");
        }
        activeMajorWorkCount = getActiveMajorWorkCount() - 1;
        allocatedMajorWorkload = getAllocatedMajorWorkload() - workload;
    }
}
