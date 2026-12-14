package com.game.buildingstory.web;

/** 기업 화면에서 부서별 승인 정원, 3중 한도, 인건비 미리보기 및 원클릭 채용 상태를 표시한다. */
public record CompanyWorkforceView(
        String departmentType,
        int currentEmployees,
        int adaptingEmployees,
        int pendingEmployees,
        int approvedHeadcount,
        int maximumApprovedHeadcount,
        int availableToHire,
        int remainingMonthlyHires,
        int remainingOrganizationSlots,
        int organizationLimit,
        int quickHireMax,
        int recommendedHireCount,
        String hiringFeePerPerson,
        long hiringFeeRaw,
        String monthlyCostPerPerson,
        long monthlyCostPerPersonRaw,
        String unavailableReason,
        int lastResignations,
        String lastResignationRate,
        boolean hasTeamLeader,
        String leaderDirective,
        String leaderDirectiveLabel,
        String voluntaryRetireSeverancePerPerson,
        boolean autonomousMode
) {
}
