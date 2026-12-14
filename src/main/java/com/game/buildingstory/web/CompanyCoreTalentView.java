package com.game.buildingstory.web;

import java.util.List;

/** 부서 상세 화면에 표시할 핵심인재 재직자·채용후보·체감 효과 및 팀장 배치 안내다. */
public record CompanyCoreTalentView(
        int occupiedSlots,
        int maximumSlots,
        int departmentExpertise,
        String expertiseCapacityBonus,
        boolean leaderAppointed,
        String leaderStatusTitle,
        String leaderStatusReason,
        List<Employee> employees,
        List<Candidate> candidates
) {
    public record Employee(long id, String name, int grade, int ability, int leadership, String growthSpeed,
                           String status, boolean teamLeader, boolean canLead, String leadBlockReason,
                           int resignationRisk, boolean resignationWarning, String retentionCost,
                           String riskHint,
                           boolean canTrain, String trainingCost,
                           boolean canInterview, int interviewTrust, String interviewBonusCost,
                           String interviewPrompt, String interviewPersona,
                           String impactSummary) {
    }

    public record Candidate(String key, String name, String specialty, int grade, int ability,
                            int leadership, String growthSpeed, String annualSalary, String signingBonus,
                            String impactPreview) {
    }
}
