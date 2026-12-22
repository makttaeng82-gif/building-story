package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCloudPlan;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.CompanyMonthlySettlement.Change;
import com.game.buildingstory.domain.CompanyMonthlySettlement.ChangeState;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyMonthlySettlementRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** 월 정산에서 내 결정으로 바뀐 이용자와 다음 정산에 쓸 준비를 기록한다. */
@Service
public class CompanySettlementReportService {
    private static final String RESERVE_LABEL = "임시 예비용량";
    // 요금제별 반올림으로 날 수 있는 이용자 수 차이
    private static final int ROUNDING_USERS = 3;

    private final CompanyInfrastructureService infrastructureService;
    private final CompanyGuidanceService guidanceService;
    private final CompanyDepartmentRepository departmentRepository;
    private final CompanyMonthlySettlementRepository monthlyRepository;

    public CompanySettlementReportService(CompanyInfrastructureService infrastructureService,
                                          CompanyGuidanceService guidanceService,
                                          CompanyDepartmentRepository departmentRepository,
                                          CompanyMonthlySettlementRepository monthlyRepository) {
        this.infrastructureService = infrastructureService;
        this.guidanceService = guidanceService;
        this.departmentRepository = departmentRepository;
        this.monthlyRepository = monthlyRepository;
    }

    /** 예약한 클라우드를 적용하기 전에 불러야 이전 한도를 알 수 있다. */
    Baseline begin(PlayerCompany company) {
        var infra = infrastructureService.snapshot(company);
        CompanyMonthlySettlement previous = monthlyRepository.findTop2ByCompanyOrderByPeriodIndexDesc(company)
                .stream().findFirst().orElse(null);
        // 기록이 없으면 지금 한도로 대신한다. 이번 달에 산 임시 예비용량은 이전 한도가 아니므로 뺀다.
        long capacity = previous == null || previous.getUsableCapacity() == null
                ? Math.min(infra.permanentCapacity(), infra.operationsCapacity()) : previous.getUsableCapacity();
        List<String> readyLabels = previous == null ? List.of() : previous.getChanges().stream()
                .filter(change -> change.state() == ChangeState.READY).map(Change::label).toList();
        boolean reserveEnded = infra.reserveCapacity() == 0 && previous != null && previous.getChanges().stream()
                .anyMatch(change -> change.state() == ChangeState.APPLIED && change.label().contains(RESERVE_LABEL));
        return new Baseline(infra.pendingPlan(), capacity, company.getPaidUsers(),
                company.getMarketMonthsProcessed() > 0, readyLabels, reserveEnded,
                guidanceService.demandPerUser(company, infra));
    }

    /** 이용자 계산이 끝난 직후의 결과다. 이번 정산에 실제로 쓴 한도를 남긴다. */
    MarketEffect afterMarket(PlayerCompany company, Baseline before) {
        var infra = infrastructureService.snapshot(company);
        long paid = company.getPaidUsers();
        long wanted = Math.max(paid, Math.round(company.getTotalMarketUsers() * company.getMarketShare() / 100.0));
        List<String> labels = new ArrayList<>();
        if (before.pendingPlan() != null) {
            labels.add("클라우드 '" + before.pendingPlan().getDisplayName() + "' 요금제");
        }
        labels.addAll(before.readyLabels());
        if (infra.reserveCapacity() > 0) {
            labels.add(RESERVE_LABEL);
        } else if (before.reserveEnded()) {
            labels.add(RESERVE_LABEL + " 종료");
        }
        List<Change> changes = new ArrayList<>();
        long effect = 0;
        if (!labels.isEmpty()) {
            effect = paid - acceptedWith(company, wanted, before.capacity());
            changes.add(new Change(ChangeState.APPLIED, String.join(" · ", labels),
                    effect != 0 ? "이용자 " + signedPeople(effect) : noEffectReason(infra, paid, wanted)));
        }
        long rest = paid - before.paidUsers() - effect;
        if (before.hasMarketHistory() && Math.abs(rest) > ROUNDING_USERS) {
            changes.add(new Change(ChangeState.AUTO, "시장·점유율·요금제 변화", "이용자 " + signedPeople(rest)));
        }
        if (wanted > paid && guidanceService.demandPerUser(company, infra) > before.demandPerUser() * 1.01) {
            changes.add(new Change(ChangeState.AUTO, "상위 요금제 이용자 증가",
                    "처리용량을 더 써서 받을 수 있는 이용자는 줄지만, 한 사람이 내는 요금은 더 큽니다"));
        }
        return new MarketEffect(paid, wanted, infra.usableCapacity(), effect, changes);
    }

    int adaptingOperations(PlayerCompany company) {
        return operations(company).getAdaptingEmployeeCount();
    }

    /** 입사와 완공까지 끝난 뒤 다음 정산에 더 받을 수 있는 이용자를 구한다. */
    List<Change> ready(PlayerCompany company, MarketEffect market, int adaptedBefore,
                       boolean networkCompleted, boolean organizationUpgraded) {
        List<String> labels = new ArrayList<>();
        int onboarded = operations(company).getAdaptingEmployeeCount();
        if (onboarded > 0) {
            labels.add("서비스운영팀 " + onboarded + "명 입사");
        }
        if (adaptedBefore > 0) {
            labels.add("운영팀 신입 적응 완료");
        }
        if (networkCompleted) {
            labels.add("자체 연산망 완공");
        }
        if (organizationUpgraded) {
            labels.add("조직관리 시스템 구축");
        }
        if (labels.isEmpty()) {
            return List.of();
        }
        var infra = infrastructureService.snapshot(company);
        long gain = guidanceService.usersWithin(company, infra, infra.usableCapacity())
                - guidanceService.usersWithin(company, infra, market.usableCapacity());
        String detail = gain > 0 ? "다음 정산부터 이용자를 최대 " + CompanyGuidanceService.people(gain) + " 더 받을 수 있음"
                : infra.usableCapacity() < market.usableCapacity() ? "퇴사 등으로 받을 수 있는 이용자는 늘지 않음"
                : infra.totalCapacity() < infra.operationsCapacity() ? "클라우드가 먼저 막혀 아직 더 받을 수 없음"
                : "운영팀이 먼저 막혀 아직 더 받을 수 없음";
        return List.of(new Change(ChangeState.READY, String.join(" · ", labels), detail));
    }

    private CompanyDepartment operations(PlayerCompany company) {
        return departmentRepository.findByCompanyAndDepartmentType(company, CompanyDepartmentType.SERVICE_OPERATIONS)
                .orElseThrow();
    }

    /** 이번 달과 같은 가입 희망자, 같은 요금제 비율을 이전 한도에 넣어 본다. */
    private long acceptedWith(PlayerCompany company, long wanted, long capacity) {
        long paid = company.getPaidUsers();
        if (paid == 0) {
            return 0;
        }
        long pro = Math.round(wanted * (company.getProSubscribers() / (double) paid));
        long max = Math.round(wanted * (company.getMaxSubscribers() / (double) paid));
        // 정산과 같은 반올림을 거친 값이라, 한도가 같으면 차이가 없어야 한다.
        long reference = infrastructureService.applyCapacity(company, wanted - pro - max, pro, max,
                infrastructureService.snapshot(company).usableCapacity()).total();
        long previous = infrastructureService.applyCapacity(company, wanted - pro - max, pro, max, capacity).total();
        return paid - (reference - previous);
    }

    private String noEffectReason(CompanyInfrastructureService.InfrastructureSnapshot infra, long paid, long wanted) {
        if (wanted - paid <= ROUNDING_USERS) {
            return "한도에 여유가 있어 이용자 변화 없음";
        }
        return infra.totalCapacity() < infra.operationsCapacity()
                ? "클라우드가 먼저 막혀 이용자 변화 없음" : "운영팀이 먼저 막혀 이용자 변화 없음";
    }

    private static String signedPeople(long users) {
        return (users > 0 ? "+" : "-") + CompanyGuidanceService.people(Math.abs(users));
    }

    record Baseline(CompanyCloudPlan pendingPlan, long capacity, long paidUsers, boolean hasMarketHistory,
                    List<String> readyLabels, boolean reserveEnded, double demandPerUser) {}

    record MarketEffect(long paidUsers, long wantedUsers, long usableCapacity, long decisionUsers, List<Change> changes) {}
}
