package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.CompanyMonthlySettlement.Change;
import com.game.buildingstory.domain.CompanyMonthlySettlement.ChangeState;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 가장 최근 월 정산의 결과와 이유. usersFrom은 내 결정이 없었다면 받았을 이용자 수다. */
public record CompanySettlementResultView(
        long key,
        boolean first,
        String period,
        String tone,
        String headline,
        List<Metric> metrics,
        List<Change> applied,
        List<Change> ready,
        List<Change> planned,
        List<Change> automatic,
        long decisionUsers,
        long usersFrom,
        long usersTo
) {
    private static final int MAX_CHANGES = 3;

    public record Metric(String label, String value, String delta, String tone) {}

    static CompanySettlementResultView from(PlayerCompany company, List<CompanyMonthlySettlement> recent,
                                            List<CompanyDepartment> departments, MoneyText moneyText) {
        if (recent.isEmpty()) {
            return null;
        }
        CompanyMonthlySettlement latest = recent.getFirst();
        CompanyMonthlySettlement previous = recent.size() < 2 ? null : recent.get(1);
        long net = latest.getNetIncome();
        List<Metric> metrics = new ArrayList<>();
        Long usersBefore = previous == null ? null : previous.getPaidUsers();
        if (latest.getPaidUsers() != null) {
            metrics.add(metric("유료 이용자", String.format("%,d명", latest.getPaidUsers()),
                    usersBefore == null ? null : latest.getPaidUsers() - usersBefore,
                    previous, value -> String.format("%,d명", value)));
        }
        metrics.add(metric("월 매출", moneyText.format(latest.getTotalRevenue()),
                previous == null ? null : latest.getTotalRevenue() - previous.getTotalRevenue(), previous, moneyText::format));
        Metric profit = metric("순손익", moneyText.format(net),
                previous == null ? null : net - previous.getNetIncome(), previous, moneyText::format);
        metrics.add(previous == null || net >= previous.getNetIncome() ? profit
                : new Metric(profit.label(), profit.value(),
                        profit.delta() + mainCause(latest, previous, moneyText), profit.tone()));
        List<Change> changes = latest.getChanges();
        List<Change> applied = pick(changes, ChangeState.APPLIED);
        List<Change> ready = pick(changes, ChangeState.READY).stream().limit(MAX_CHANGES - applied.size()).toList();
        long usersTo = latest.getPaidUsers() == null ? 0 : latest.getPaidUsers();
        return new CompanySettlementResultView(latest.getId(), previous == null,
                latest.getGameYear() + "년 " + latest.getGameMonth() + "월 정산",
                net >= 0 && latest.getUnpaidAmount() == 0 ? "good" : "danger",
                latest.getUnpaidAmount() > 0 ? "운영중단 · 미지급 " + moneyText.format(latest.getUnpaidAmount())
                        : net >= 0 ? "흑자 " + moneyText.format(net) : "적자 · 흑자까지 월 " + moneyText.format(-net),
                metrics, applied, ready, planned(company, departments), pick(changes, ChangeState.AUTO),
                latest.getDecisionUsers(), usersTo - latest.getDecisionUsers(), usersTo);
    }

    /** 순손익이 나빠진 달에 줄어든 매출과 늘어난 비용 가운데 가장 큰 것을 알려 준다. */
    private static String mainCause(CompanyMonthlySettlement latest, CompanyMonthlySettlement previous,
                                    MoneyText moneyText) {
        long revenueLoss = previous.getTotalRevenue() - latest.getTotalRevenue();
        Map<String, Long> increases = Map.of(
                "급여", latest.getPayrollCost() - previous.getPayrollCost(),
                "클라우드·연산망", latest.getCloudCost() - previous.getCloudCost(),
                "개발비", latest.getDevelopmentCost() - previous.getDevelopmentCost(),
                "마케팅비", latest.getMarketingCost() - previous.getMarketingCost(),
                "플랫폼 운영비", latest.getPlatformCost() - previous.getPlatformCost(),
                "단기사업·계약 비용", latest.getProjectCost() + latest.getContractCost()
                        - previous.getProjectCost() - previous.getContractCost(),
                "장애 대응비", latest.getIncidentCost() - previous.getIncidentCost(),
                "사옥·해외 거점 비용", latest.getGlobalBranchCost() - previous.getGlobalBranchCost(),
                "법인세", latest.getCorporateTax() - previous.getCorporateTax(),
                "회사채 이자", latest.getFinancingCost() - previous.getFinancingCost());
        return increases.entrySet().stream().max(Map.Entry.comparingByValue())
                .filter(entry -> entry.getValue() > Math.max(0, revenueLoss))
                .map(entry -> " · " + entry.getKey() + " +" + moneyText.format(entry.getValue()))
                .orElse(revenueLoss > 0 ? " · 매출 -" + moneyText.format(revenueLoss) : "");
    }

    private static List<Change> pick(List<Change> changes, ChangeState state) {
        return changes.stream().filter(change -> change.state() == state).limit(MAX_CHANGES).toList();
    }

    private static Metric metric(String label, String value, Long delta, CompanyMonthlySettlement previous,
                                 java.util.function.LongFunction<String> format) {
        if (delta == null) {
            return new Metric(label, value, previous == null ? "첫 정산" : "비교 기록 없음", "");
        }
        return new Metric(label, value, delta == 0 ? "변화 없음"
                : "전월보다 " + (delta > 0 ? "+" : "-") + format.apply(Math.abs(delta)),
                delta == 0 ? "" : delta > 0 ? "good" : "danger");
    }

    /** 정산 뒤에 새로 예약한 결정까지 보이도록 현재 상태에서 만든다. */
    private static List<Change> planned(PlayerCompany company, List<CompanyDepartment> departments) {
        List<Change> planned = new ArrayList<>();
        if (company.getPendingCloudPlanType() != null) {
            planned.add(new Change(null, "클라우드 '" + company.getPendingCloudPlanType().getDisplayName() + "' 요금제",
                    "다음 정산부터 적용"));
        }
        departments.stream().filter(department -> department.getPendingHireCount() > 0)
                .map(department -> new Change(null,
                        department.getDepartmentType().displayName() + " " + department.getPendingHireCount() + "명 채용",
                        "다음 정산에 입사"))
                .forEach(planned::add);
        return planned.stream().limit(MAX_CHANGES).toList();
    }
}
