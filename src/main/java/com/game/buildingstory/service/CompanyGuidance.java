package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 기업 상태 판정의 단일 기준이다. 경영 진단, "대표가 결정할 일", 비서, 스마트폰이 같은 기준과 순서를 쓴다.
 */
public record CompanyGuidance(Flow flow, List<Issue> issues) {
    public static final double CAPACITY_WARNING_PERCENT = 85.0;
    public static final int TECHNICAL_DEBT_WARNING = 12;
    public static final int TECHNICAL_DEBT_DANGER = 41;
    public static final int QUALITY_WARNING = 70;
    public static final int QUALITY_DANGER = 60;
    private static final long CASH_DANGER_MONTHS = 2L;
    private static final long CASH_WARNING_MONTHS = 6L;

    public enum Bottleneck { NONE, CLOUD, OPERATIONS, BOTH }

    /**
     * 이용자 흐름. 모든 값은 현재 요금제 구성을 기준으로 환산한 이용자 수(명)다.
     *
     * @param wantedUsers     가입을 원하는 이용자
     * @param cloudUsers      클라우드·자체망·예비용량이 받을 수 있는 이용자
     * @param operationsUsers 서비스운영팀이 받을 수 있는 이용자
     * @param paidUsers       실제 유료 이용자
     * @param missedUsers     용량 때문에 받지 못한 이용자
     */
    public record Flow(long wantedUsers, long cloudUsers, long operationsUsers, long paidUsers,
                       long missedUsers, Bottleneck bottleneck, double utilizationPercent) {
        public boolean limited() { return bottleneck != Bottleneck.NONE; }
        public boolean cloudLimited() { return bottleneck == Bottleneck.CLOUD || bottleneck == Bottleneck.BOTH; }
        public boolean operationsLimited() { return bottleneck == Bottleneck.OPERATIONS || bottleneck == Bottleneck.BOTH; }
    }

    public enum ActionType { CLOUD, HIRE, NAVIGATE }

    /** NAVIGATE는 target으로 이동하고, CLOUD와 HIRE는 formAction에 params를 전송한다. */
    public record Action(ActionType type, String title, String upfrontCost, String monthlyCost,
                         String timingText, String effectText,
                         String buttonLabel, boolean enabled, String disabledReason,
                         String target, String formAction, Map<String, String> params) {
        static Action navigate(String label, String target) {
            return new Action(ActionType.NAVIGATE, label, "", "", "", "", label, true, "", target, "", Map.of());
        }
    }

    public record Issue(String key, String tone, String title, String reason, String note, List<Action> actions) {
        public String target() { return actions.isEmpty() ? "" : actions.getFirst().target(); }
        Issue withCapacityPlan(String newTone, String newTitle, String newReason, String newNote, List<Action> newActions) {
            return new Issue(key, newTone, newTitle, newReason, newNote, newActions);
        }
    }

    public Issue primary() { return issues.isEmpty() ? null : issues.getFirst(); }
    public List<Issue> others() { return issues.size() < 2 ? List.of() : issues.subList(1, issues.size()); }

    public static boolean capacityTight(double utilizationPercent) {
        return utilizationPercent >= CAPACITY_WARNING_PERCENT;
    }

    /** 이미 계산된 값만으로 판정한다. DB 조회가 없으므로 스마트폰에서도 그대로 쓴다. */
    static List<Issue> judge(
            PlayerCompany company,
            double utilizationPercent,
            boolean operationsFirst,
            long essentialMonthlyCost,
            Map<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> loads,
            boolean activeIncident,
            boolean activeDilemma
    ) {
        if (company.isOperationsSuspended()) {
            return List.of(issue("SUSPENDED", "danger", "기업 운영이 중단됐습니다",
                    "지급하지 못한 비용이 있어 모든 부서가 멈췄습니다. 부족한 금액을 채우면 다시 시작합니다.",
                    "자금 채우기", "finance:finance"));
        }
        List<Issue> result = new ArrayList<>();
        long cashMonths = essentialMonthlyCost > 0L ? company.getCorporateCash() / essentialMonthlyCost : Long.MAX_VALUE;
        Issue cash = cashMonths > CASH_WARNING_MONTHS ? null : issue("CASH",
                cashMonths <= CASH_DANGER_MONTHS ? "danger" : "warn",
                "법인 현금 런웨이 약 " + cashMonths + "개월",
                "매출이 없다고 볼 때 필수 지출을 낼 수 있는 기간입니다. 비용을 줄이거나 자금을 마련하세요.",
                "자금 조달 보기", "finance:finance");
        if (cash != null && "danger".equals(cash.tone())) {
            result.add(cash);
        }
        if (activeIncident) {
            result.add(issue("INCIDENT", "danger", "미해결 서비스 장애 대응 필요",
                    "장애가 남아 있으면 이용자와 고객계약에 피해가 이어집니다.",
                    "장애 대응하기", "core-product:incident"));
        }
        if (capacityTight(utilizationPercent)) {
            result.add(issue("CAPACITY", utilizationPercent > 100.0 ? "danger" : "warn",
                    "인프라 가동률 " + String.format("%.1f%%", utilizationPercent)
                            + (operationsFirst ? " (운영팀 병목)" : " (클라우드 병목)"),
                    operationsFirst
                            ? "서비스운영팀이 받을 수 있는 이용자가 먼저 찼습니다. 클라우드만 늘려도 이용자는 늘지 않습니다."
                            : "클라우드가 받을 수 있는 이용자가 먼저 찼습니다.",
                    operationsFirst ? "운영팀 채용 보기" : "클라우드 보기",
                    operationsFirst ? "operations:workforce" : "compute:cloud"));
        }
        if (activeDilemma) {
            result.add(issue("DILEMMA", "warn", "기한이 있는 결재가 있습니다",
                    "기한이 지나면 직접 고를 수 없습니다.", "결재 안건 열기", "dilemma"));
        }
        if (cash != null && !result.contains(cash)) {
            result.add(cash);
        }
        if (company.getProductStability() < QUALITY_WARNING || company.getProductSecurity() < QUALITY_WARNING) {
            boolean danger = Math.min(company.getProductStability(), company.getProductSecurity()) < QUALITY_DANGER;
            result.add(issue("QUALITY", danger ? "danger" : "warn",
                    "안정성 " + company.getProductStability() + " / 보안성 " + company.getProductSecurity() + " 보강 필요",
                    "낮을수록 서비스 장애와 고객계약 위반 위험이 커집니다.",
                    "장애 모의훈련 보기", "operations:work:incident-drill"));
        }
        if (loads != null) {
            loads.entrySet().stream()
                    .max(Comparator.comparingDouble(entry -> entry.getValue().utilizationPercent()))
                    .filter(entry -> entry.getValue().utilizationPercent() >= 100.0)
                    .ifPresent(entry -> result.add(issue("DEPARTMENT", "warn",
                            entry.getKey().displayName() + " 과부하 "
                                    + Math.round(entry.getValue().utilizationPercent()) + "%",
                            "업무가 처리능력보다 많으면 프로젝트가 느려지고 퇴사가 늘어납니다.",
                            "인력 보기", departmentTarget(entry.getKey()) + ":workforce")));
        }
        if (company.getTechnicalDebt() >= TECHNICAL_DEBT_WARNING) {
            result.add(issue("TECH_DEBT", company.getTechnicalDebt() >= TECHNICAL_DEBT_DANGER ? "danger" : "warn",
                    "기술부채 " + company.getTechnicalDebt() + " 누적 · 정리 권장",
                    "쌓일수록 장애가 잦아지고 개발이 느려집니다.",
                    "기술부채 정리 보기", "development:work:tech-debt"));
        }
        return List.copyOf(result);
    }

    static String departmentTarget(CompanyDepartmentType type) {
        return switch (type) {
            case AI_DEVELOPMENT -> "development";
            case SALES_MARKETING -> "sales";
            case SERVICE_OPERATIONS -> "operations";
            case HR_ORGANIZATION -> "hr";
            case STRATEGY_FINANCE -> "finance";
        };
    }

    private static Issue issue(String key, String tone, String title, String reason, String label, String target) {
        return new Issue(key, tone, title, reason, "", List.of(Action.navigate(label, target)));
    }
}
