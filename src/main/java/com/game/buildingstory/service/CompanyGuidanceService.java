package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.service.CompanyGuidance.Action;
import com.game.buildingstory.service.CompanyGuidance.ActionType;
import com.game.buildingstory.service.CompanyGuidance.Bottleneck;
import com.game.buildingstory.service.CompanyGuidance.Flow;
import com.game.buildingstory.service.CompanyGuidance.Issue;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** "대표가 결정할 일"과 이용자 흐름을 실제 정산 계산으로 만든다. */
@Service
public class CompanyGuidanceService {
    private final CompanyInfrastructureService infrastructureService;
    private final CompanyWorkforceService workforceService;
    private final MoneyText moneyText;

    public CompanyGuidanceService(CompanyInfrastructureService infrastructureService,
                                  CompanyWorkforceService workforceService,
                                  MoneyText moneyText) {
        this.infrastructureService = infrastructureService;
        this.workforceService = workforceService;
        this.moneyText = moneyText;
    }

    public CompanyGuidance guide(
            PlayerCompany company,
            CompanyInfrastructureService.InfrastructureSnapshot infra,
            List<CompanyDepartment> departments,
            Map<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> loads,
            long essentialMonthlyCost,
            boolean activeIncident,
            boolean activeDilemma
    ) {
        UserScale scale = new UserScale(company, infra);
        Flow flow = flow(company, infra, scale);
        List<Issue> issues = CompanyGuidance.judge(company, infra.utilizationPercent(),
                infra.operationsBottlenecked(), essentialMonthlyCost, loads, activeIncident, activeDilemma);
        var operations = departments.stream()
                .filter(department -> department.getDepartmentType() == CompanyDepartmentType.SERVICE_OPERATIONS)
                .findFirst();
        if (flow.limited() && operations.isPresent()) {
            issues = issues.stream()
                    .map(issue -> "CAPACITY".equals(issue.key())
                            ? capacityIssue(issue, company, infra, operations.get(), scale, flow) : issue)
                    // 예약을 마쳐 기다리기만 하면 되는 항목은 다른 할 일 뒤로 보낸다.
                    .sorted(Comparator.comparing(issue -> "CAPACITY".equals(issue.key())
                            && reserved(infra, operations.get())
                            && issue.actions().stream().noneMatch(Action::enabled)))
                    .toList();
        }
        return new CompanyGuidance(flow, issues);
    }

    public Flow flow(PlayerCompany company, CompanyInfrastructureService.InfrastructureSnapshot infra) {
        return flow(company, infra, new UserScale(company, infra));
    }

    /** 처리한도 안에서 받을 수 있는 이용자 수. */
    long usersWithin(PlayerCompany company, CompanyInfrastructureService.InfrastructureSnapshot infra, long capacity) {
        return new UserScale(company, infra).users(capacity);
    }

    double demandPerUser(PlayerCompany company, CompanyInfrastructureService.InfrastructureSnapshot infra) {
        return new UserScale(company, infra).demandPerUser;
    }

    private Flow flow(PlayerCompany company, CompanyInfrastructureService.InfrastructureSnapshot infra, UserScale scale) {
        long paid = company.getPaidUsers();
        long cloudUsers = scale.users(infra.totalCapacity());
        long operationsUsers = scale.users(infra.operationsCapacity());
        // 첫 정산 전에는 점유율만 있고 가입자가 없으므로 놓친 이용자로 세지 않는다.
        long wanted = company.getMarketMonthsProcessed() == 0 ? paid
                : Math.max(paid, Math.round(company.getTotalMarketUsers() * company.getMarketShare() / 100.0));
        Bottleneck bottleneck = Bottleneck.NONE;
        if (CompanyGuidance.capacityTight(infra.utilizationPercent())) {
            boolean both = cloudUsers < wanted && operationsUsers < wanted;
            bottleneck = both ? Bottleneck.BOTH
                    : infra.operationsBottlenecked() ? Bottleneck.OPERATIONS : Bottleneck.CLOUD;
        }
        return new Flow(wanted, cloudUsers, operationsUsers, paid, wanted - paid, bottleneck, infra.utilizationPercent());
    }

    private static boolean reserved(CompanyInfrastructureService.InfrastructureSnapshot infra, CompanyDepartment operations) {
        return infra.pendingPlan() != null || operations.getPendingHireCount() > 0;
    }

    private Issue capacityIssue(Issue base, PlayerCompany company,
                                CompanyInfrastructureService.InfrastructureSnapshot infra,
                                CompanyDepartment operations, UserScale scale, Flow flow) {
        CompanyCloudPlan reservedPlan = infra.pendingPlan() == null ? infra.plan() : infra.pendingPlan();
        // 임시 예비용량은 30일 뒤 사라지므로 증설 계획에서 뺀다.
        long otherCapacity = infra.permanentCapacity() - infra.cloudCapacity();
        long reservedTotal = reservedPlan.getCapacity() + otherCapacity;
        long reservedOperations = infrastructureService.operationsCapacityAfterHiring(company, 0);
        long reservedUsers = scale.users(Math.min(reservedTotal, reservedOperations));
        // 희망자를 모두 받고도 경고선 아래로 내려가는 용량
        long targetCapacity = scale.capacityFor(flow.wantedUsers());

        HireStep hire = hireAction(company, operations, reservedTotal, reservedOperations,
                reservedUsers, targetCapacity, scale, flow);
        // 이번 달 채용을 마쳐도 운영팀 한도가 더 낮으면 클라우드 비용만 늘어난다.
        boolean operationsFirst = reservedTotal < targetCapacity && reservedTotal >= hire.capacity();
        CloudStep cloud = cloudAction(company, infra, reservedPlan, otherCapacity, reservedTotal,
                reservedOperations, reservedUsers, targetCapacity, operationsFirst, scale, flow);

        boolean waiting = reserved(infra, operations) && !cloud.action().enabled() && !hire.action().enabled();
        boolean shortNext = flow.wantedUsers() > reservedUsers;
        String title = waiting && shortNext ? "예약한 증설로도 부족합니다"
                : waiting ? "예약한 증설을 기다리는 중입니다"
                : shortNext ? "이용자를 더 받을 수 없습니다" : "이용자 한도가 거의 찼습니다";
        String reason = switch (flow.bottleneck()) {
            case BOTH -> "클라우드와 서비스운영팀이 모두 부족합니다. 한쪽만 늘리면 다른 쪽에서 막힙니다.";
            case OPERATIONS -> "서비스운영팀이 받을 수 있는 이용자가 " + (shortNext ? "찼습니다." : "거의 찼습니다.")
                    + (reservedTotal >= reservedOperations ? " 클라우드만 늘려도 이용자는 늘지 않습니다." : "");
            case CLOUD -> "클라우드가 받을 수 있는 이용자가 " + (shortNext ? "찼습니다." : "거의 찼습니다.");
            case NONE -> base.reason();
        };
        if (operationsFirst) {
            reason = "서비스운영팀이 받을 수 있는 이용자가 먼저 찹니다. 클라우드는 운영팀을 더 늘린 뒤에 올려도 됩니다.";
        }
        if (waiting && shortNext) {
            reason = "이번 달에 할 수 있는 증설은 마쳤지만 가입 희망자를 모두 받지는 못합니다. 다음 달에 더 늘려야 합니다.";
        }
        String note = "";
        if (waiting && shortNext) {
            note = "예약이 모두 반영되면 최대 " + people(reservedUsers) + "까지 받을 수 있습니다.";
        } else if (waiting) {
            note = "이번 달에 할 수 있는 증설을 마쳤습니다. 모두 반영되면 최대 " + people(reservedUsers) + "까지 받을 수 있습니다.";
        } else if (cloud.action().type() == ActionType.CLOUD && cloud.action().enabled() && hire.action().type() == ActionType.HIRE && hire.action().enabled()) {
            long both = scale.users(Math.min(cloud.capacity(), hire.capacity()));
            note = "둘 다 하면 최대 " + people(both) + "까지 받을 수 있습니다. 비용이 먼저 늘어 한동안 이익이 줄 수 있습니다.";
        } else if (!shortNext && flow.missedUsers() > 0) {
            note = "못 받은 이용자는 다음 정산에 받을 수 있습니다. 더 늘어날 때를 미리 준비하는 단계입니다.";
        }
        if (infra.reserveCapacity() > 0) {
            note = (note + " 임시 예비용량은 " + infra.reserveRemainingDays() + "일 뒤 끝나므로 예상에서 뺐습니다.").strip();
        }
        note = (note + " " + hire.hrAdvice()).strip();
        String tone = waiting ? shortNext ? "warn" : "good" : shortNext ? "danger" : "warn";
        List<Action> actions = infra.operationsBottlenecked() || operationsFirst
                ? List.of(hire.action(), cloud.action()) : List.of(cloud.action(), hire.action());
        return base.withCapacityPlan(tone, title, reason, note, actions);
    }

    private CloudStep cloudAction(PlayerCompany company, CompanyInfrastructureService.InfrastructureSnapshot infra,
                                  CompanyCloudPlan reservedPlan, long otherCapacity, long reservedTotal,
                                  long reservedOperations, long reservedUsers, long targetCapacity,
                                  boolean operationsFirst, UserScale scale, Flow flow) {
        CompanyCloudPlan[] plans = CompanyCloudPlan.values();
        boolean enough = reservedTotal >= targetCapacity;
        boolean reserved = infra.pendingPlan() != null;
        if (!enough && !operationsFirst && reservedPlan.ordinal() + 1 >= plans.length) {
            return new CloudStep(new Action(ActionType.NAVIGATE, "자체 연산망 늘리기", "", "", "",
                    "클라우드는 가장 큰 요금제입니다. 자체 연산망을 완공해야 한도가 더 늘어납니다.",
                    "연산망 보기", true, "", "compute:network", "", Map.of()), reservedTotal);
        }
        if (enough || operationsFirst) {
            String reason = reserved ? "'" + reservedPlan.getDisplayName() + "' 예약됨 · 다음 정산부터 적용"
                    : operationsFirst ? "지금은 올려도 운영팀에서 막힙니다" : "클라우드는 아직 여유가 있습니다";
            return new CloudStep(new Action(ActionType.CLOUD, "클라우드 늘리기", "", "", "", "",
                    reserved ? "예약됨" : "변경 예약", false, reason, "compute:cloud", "", Map.of()), reservedTotal);
        }
        CompanyCloudPlan next = plans[reservedPlan.ordinal() + 1];
        long nextTotal = next.getCapacity() + otherCapacity;
        long costIncrease = infrastructureService.monthlyCloudCost(company, next)
                - infrastructureService.monthlyCloudCost(company, infra.plan());
        return new CloudStep(new Action(ActionType.CLOUD,
                "클라우드 '" + next.getDisplayName() + "' 요금제로 변경",
                "즉시 비용 없음", "월 비용 " + moneyText.format(costIncrease) + " 증가",
                "다음 정산부터 적용" + (reserved ? " · '" + reservedPlan.getDisplayName() + "' 예약을 대신함" : ""),
                effect(reservedUsers, scale.users(Math.min(nextTotal, reservedOperations)), flow),
                "변경 예약", true, "", "compute:cloud", "/companies/infrastructure/cloud-plan",
                Map.of("plan", next.name())), nextTotal);
    }

    private HireStep hireAction(PlayerCompany company, CompanyDepartment operations, long reservedTotal,
                                long reservedOperations, long reservedUsers, long targetCapacity,
                                UserScale scale, Flow flow) {
        CompanyDepartmentType type = CompanyDepartmentType.SERVICE_OPERATIONS;
        int pending = operations.getPendingHireCount();
        String title = "서비스운영팀 채용";
        if (reservedOperations >= targetCapacity) {
            return new HireStep(disabledHire(title, pending > 0
                    ? pending + "명 입사 예정 · 다음 정산에 입사" : "운영팀은 아직 여유가 있습니다",
                    pending > 0 ? "예약됨" : "채용 승인"), reservedOperations);
        }
        int monthlyLimit = workforceService.remainingMonthlyHireLimit(company);
        int slots = workforceService.remainingOrganizationSlots(company);
        long fee = workforceService.hiringFeePerPerson(company, type);
        long affordable = fee <= 0 ? Integer.MAX_VALUE : company.getCorporateCash() / fee;
        int maximum = (int) Math.min(Math.min(monthlyLimit, slots), affordable);
        if (slots <= 0) {
            return new HireStep(new Action(ActionType.NAVIGATE, "전체 인원 한도 늘리기", "", "", "",
                    "회사 인원 한도가 차서 더 채용할 수 없습니다. 인사조직팀에서 조직관리 시스템을 먼저 높여야 합니다.",
                    "인사조직 보기", true, "", "hr:org", "", Map.of()), reservedOperations);
        }
        String hrAdvice = monthlyLimit <= maximum ? workforceService.hrHiringAdvice(company) : "";
        if (maximum <= 0 && pending == 0 && !hrAdvice.isEmpty()) {
            return new HireStep(new Action(ActionType.NAVIGATE, "인사조직팀 늘리기", "", "", "", hrAdvice,
                    "인사조직 보기", true, "", "hr:org", "", Map.of()), reservedOperations, "");
        }
        if (maximum <= 0) {
            String reason = monthlyLimit <= 0 ? (pending > 0 ? pending + "명 입사 예정 · " : "") + "이번 달 채용 한도를 모두 썼습니다"
                    : "채용비를 낼 법인 현금이 부족합니다";
            return new HireStep(disabledHire(title, reason, "채용 승인"), reservedOperations, hrAdvice);
        }
        int count = smallestSufficientHire(company, maximum, targetCapacity);
        long nextOperations = infrastructureService.operationsCapacityAfterHiring(company, count);
        if (nextOperations <= reservedOperations) {
            return new HireStep(new Action(ActionType.NAVIGATE, "조직관리 시스템 높이기", "", "", "",
                    "운영팀은 사람을 더 뽑아도 한도가 늘지 않습니다. 조직관리 시스템을 높여야 합니다.",
                    "인사조직 보기", true, "", "hr:org", "", Map.of()), reservedOperations);
        }
        return new HireStep(new Action(ActionType.HIRE,
                "서비스운영팀 " + count + "명 채용",
                "채용비 " + moneyText.format(fee * count),
                "월 급여 " + moneyText.format(workforceService.generalMonthlySalary(company, type) * count) + " 증가",
                "다음 정산에 입사 · 이용자는 그다음 정산부터 증가",
                effect(reservedUsers, scale.users(Math.min(reservedTotal, nextOperations)), flow),
                "채용 승인", true, "", "operations:workforce", "/companies/workforce/quick-hire",
                Map.of("departmentType", type.name(), "count", String.valueOf(count))), nextOperations,
                nextOperations < targetCapacity ? hrAdvice : "");
    }

    private int smallestSufficientHire(PlayerCompany company, int maximum, long targetCapacity) {
        int low = 1;
        int high = maximum;
        while (low < high) {
            int middle = (low + high) / 2;
            if (infrastructureService.operationsCapacityAfterHiring(company, middle) >= targetCapacity) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        return low;
    }

    private Action disabledHire(String title, String reason, String label) {
        return new Action(ActionType.HIRE, title, "", "", "", "", label, false, reason, "operations:workforce", "", Map.of());
    }

    /** 받지 못하는 이용자가 있으면 늘어나는 이용자, 없으면 늘어나는 한도를 보여준다. */
    private String effect(long before, long after, Flow flow) {
        if (flow.wantedUsers() > before) {
            long gain = Math.min(after, flow.wantedUsers()) - Math.min(before, flow.wantedUsers());
            return gain > 0 ? "이것만 하면 이용자 +" + people(gain) : "이것만 하면 이용자가 늘지 않습니다";
        }
        return after > before ? "이용자 한도 " + people(before) + " → " + people(after)
                : "이것만 하면 한도가 늘지 않습니다";
    }

    static String people(long users) {
        if (users >= 100_000_000L) {
            return String.format("%.1f억명", users / 100_000_000.0);
        }
        return users >= 10_000L ? String.format("%.1f만명", users / 10_000.0) : String.format("%,d명", users);
    }

    private record CloudStep(Action action, long capacity) {}
    /** hrAdvice는 인사조직팀 때문에 필요한 만큼 뽑지 못할 때만 채운다. */
    private record HireStep(Action action, long capacity, String hrAdvice) {
        HireStep(Action action, long capacity) {
            this(action, capacity, "");
        }
    }

    /** 처리용량과 이용자 수를 현재 요금제 구성 비율로 서로 바꾼다. */
    private final class UserScale {
        private final double demandPerUser;
        private final long contractDemand;

        UserScale(PlayerCompany company, CompanyInfrastructureService.InfrastructureSnapshot infra) {
            long subscriberDemand = infrastructureService.subscriberDemand(company);
            demandPerUser = company.getPaidUsers() > 0 && subscriberDemand > 0
                    ? subscriberDemand / (double) company.getPaidUsers()
                    : infrastructureService.demandPerTenThousandUsers(company) / 10_000.0;
            contractDemand = Math.max(0L, infra.demand() - subscriberDemand);
        }

        long users(long capacity) {
            return (long) (Math.max(0L, capacity - contractDemand) / demandPerUser);
        }

        long capacityFor(long users) {
            return (long) Math.ceil((users * demandPerUser + contractDemand) * 100.0
                    / CompanyGuidance.CAPACITY_WARNING_PERCENT);
        }
    }
}
