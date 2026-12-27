package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyCustomerContract;
import com.game.buildingstory.domain.CompanyCustomerContractType;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.domain.ShareholderTier;
import com.game.buildingstory.service.CompanyBrandCatalog;
import com.game.buildingstory.service.CompanyClientCatalog;
import com.game.buildingstory.service.CompanyClientCatalog.Client;
import com.game.buildingstory.service.CompanyClientService;
import com.game.buildingstory.service.CompanyClientService.ClientState;
import com.game.buildingstory.service.CompanyCustomerContractService;
import com.game.buildingstory.service.CompanyInfrastructureService;
import com.game.buildingstory.web.CompanyClientBoardView.Check;
import com.game.buildingstory.web.CompanyClientBoardView.Deal;
import com.game.buildingstory.web.CompanyClientBoardView.Group;
import com.game.buildingstory.web.CompanyClientBoardView.Row;
import com.game.buildingstory.web.CompanyClientBoardView.Target;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** 고객사 조건과 계약 상태를 화면 문장으로 바꾼다. */
@Component
public class CompanyClientBoardAssembler {
    /** 서비스운영팀 월간 업무로는 이 값까지만 올릴 수 있다. 그 위로는 제품 개선이 필요하다. */
    private static final int DEPARTMENT_WORK_CEILING = 85;

    private final CompanyClientService clientService;
    private final CompanyCustomerContractService contractService;
    private final CompanyBrandCatalog brandCatalog;
    private final CompanyInfrastructureService infrastructureService;
    private final MoneyText moneyText;

    public CompanyClientBoardAssembler(
            CompanyClientService clientService,
            CompanyCustomerContractService contractService,
            CompanyBrandCatalog brandCatalog,
            CompanyInfrastructureService infrastructureService,
            MoneyText moneyText
    ) {
        this.clientService = clientService;
        this.contractService = contractService;
        this.brandCatalog = brandCatalog;
        this.infrastructureService = infrastructureService;
        this.moneyText = moneyText;
    }

    /** 고를 수 있는 고객사가 없으면 null이다. */
    Target target(PlayerCompany company) {
        return clientService.target(company, clientService.clientStates(company))
                .map(target -> target(company, target)).orElse(null);
    }

    CompanyClientBoardView board(PlayerCompany company) {
        List<ClientState> states = clientService.clientStates(company);
        String targetKey = clientService.target(company, states)
                .map(target -> target.state().client().key()).orElse("");
        List<Group> groups = Arrays.stream(CompanyCustomerContractType.values()).map(type -> {
            List<ClientState> members = states.stream().filter(state -> state.client().type() == type).toList();
            boolean open = members.getFirst().stageOpen();
            return new Group(type.getDisplayName(), stageText(type), open, members.stream()
                    .map(state -> row(company, state, state.client().key().equals(targetKey))).toList());
        }).toList();
        return new CompanyClientBoardView(
                (int) states.stream().filter(ClientState::served).count(), states.size(), groups);
    }

    /** 계약하기 전에 조건과 내용을 확인하는 창. 고를 수 없는 고객사면 비어 있다. */
    Optional<Deal> deal(PlayerCompany company, String clientKey, int elapsedDays) {
        return clientService.clientStates(company).stream()
                .filter(state -> state.client().key().equals(clientKey) && state.selectable()).findFirst()
                .map(state -> {
                    CompanyCustomerContract contract = contractService.deal(company, state);
                    CompanyCustomerContractType type = contract.getContractType();
                    String blocker = contractService.negotiationBlocker(company, state);
                    String build = type.hasRiskRules() ? "기한 " + contract.getBuildDeadlineMonths() + "개월" : "기한 없음";
                    boolean late = false;
                    int months = 0;
                    if (blocker.isEmpty()) {
                        months = contractService.expectedBuildMonths(company, contract);
                        late = type.hasRiskRules() && months > contract.getBuildDeadlineMonths();
                        build = "예상 " + months + "개월 · " + build;
                    }
                    var infrastructure = infrastructureService.snapshot(company, elapsedDays);
                    long displaced = displacement(company, contract.getMonthlyFee(), infrastructure).monthlyRevenue();
                    int duration = contract.getContractDurationMonths();
                    return new Deal(
                            target(company, new CompanyClientService.Target(state, clientKey.equals(company.getTargetClientKey()))),
                            outlook(company, contract, infrastructure, months),
                            "납품 대금 " + moneyText.format(contract.getConstructionFee())
                                    + " + 월 이용료 " + moneyText.format(contract.getMonthlyFee()) + " × " + duration + "개월"
                                    + (displaced > 0 ? " − 밀려나는 이용자 매출 월 " + moneyText.format(displaced) + " × " + duration + "개월" : ""),
                            "작업비 " + moneyText.format(contract.getRemainingBuildCost()) + " + 월 운영비 "
                                    + moneyText.format(CompanyCustomerContract.maintenanceCost(contract.getMonthlyFee())) + " × " + duration + "개월",
                            build,
                            type.hasRiskRules()
                                    ? "구축이 기한보다 3개월 늦으면 계약이 깨지고, 서비스 약속을 2번 어기면 중간에 끝납니다."
                                    : "늦어도 위약금이 없는 연습 계약입니다.",
                            late ? "지금 인력으로는 기한을 넘깁니다. 인력을 늘린 뒤 계약하는 편이 안전합니다." : "",
                            capacityWarning(company, contract.getMonthlyFee(), infrastructure),
                            blocker);
                });
    }

    /** 계약을 끝까지 마쳤을 때 쓰고 벌고 남는 돈. 구축 예상 개월을 아직 모르면 buildMonths에 0을 넣는다. */
    CompanyOutlookView outlook(PlayerCompany company, CompanyCustomerContract contract,
            CompanyInfrastructureService.InfrastructureSnapshot infrastructure, int buildMonths) {
        return outlook(company, infrastructure, contract.getRemainingBuildCost(), contract.getConstructionFee(),
                contract.getMonthlyFee(), contract.getContractDurationMonths(),
                // 구축을 마친 다음 달에 납품 대금을 받고, 그다음 달부터 월 이용료가 들어온다.
                buildMonths > 0 ? "총 약 " + (buildMonths + 1 + contract.getContractDurationMonths()) + "개월 · 구축 " + buildMonths + "개월과 납품 1개월 뒤 " : "구축이 끝나면 ");
    }

    CompanyOutlookView renewalOutlook(PlayerCompany company, CompanyCustomerContract contract, long renewalFee,
            CompanyInfrastructureService.InfrastructureSnapshot infrastructure) {
        return outlook(company, infrastructure, 0, 0, renewalFee, contract.getContractDurationMonths(), "갱신하면 ");
    }

    private CompanyOutlookView outlook(PlayerCompany company, CompanyInfrastructureService.InfrastructureSnapshot infrastructure,
            long buildCost, long constructionFee, long monthlyFee, int months, String start) {
        long maintenance = CompanyCustomerContract.maintenanceCost(monthlyFee);
        long monthlyIncome = monthlyFee - displacement(company, monthlyFee, infrastructure).monthlyRevenue();
        return CompanyOutlookView.earning(moneyText, buildCost + maintenance * months, constructionFee + monthlyIncome * months,
                start + months + "개월 동안 매월 " + CompanyOutlookView.brief(moneyText, monthlyIncome - maintenance));
    }

    /** 이 계약을 맡으면 연산 여유가 모자라 기존 이용자가 밀려나는지 알려 준다. */
    String capacityWarning(
            PlayerCompany company, long monthlyFee, CompanyInfrastructureService.InfrastructureSnapshot infrastructure) {
        Displacement displacement = displacement(company, monthlyFee, infrastructure);
        if (displacement.shortfall() == 0) {
            return "";
        }
        return displacement.users() == 0
                ? String.format("연산 여유가 %,d 모자랍니다.", displacement.shortfall())
                : String.format("연산 여유가 %,d 모자라 기존 유료 약 %,d명이 밀려납니다. 줄어드는 월 매출(%s)은 버는 돈에서 미리 뺐습니다.",
                        displacement.shortfall(), displacement.users(), CompanyOutlookView.brief(moneyText, -displacement.monthlyRevenue()));
    }

    private record Displacement(long shortfall, long users, long monthlyRevenue) {
    }

    private Displacement displacement(
            PlayerCompany company, long monthlyFee, CompanyInfrastructureService.InfrastructureSnapshot infrastructure) {
        if (infrastructure == null) {
            return new Displacement(0, 0, 0);
        }
        long freeCap = Math.max(0L, infrastructure.usableCapacity() - infrastructure.demand());
        long shortfall = Math.max(0L, CompanyCustomerContractService.processingDemand(monthlyFee) - freeCap);
        if (shortfall == 0 || company.getPaidUsers() <= 0L) {
            return new Displacement(shortfall, 0, 0);
        }
        // 프로·맥스 이용자는 한 명이 여러 단위를 쓰므로 이용자들이 실제로 쓰는 처리수요로 환산한다.
        long subscriberDemand = Math.max(1L, infrastructure.demand() - contractService.processingDemand(company));
        long users = Math.min(company.getPaidUsers(),
                Math.round((double) shortfall * company.getPaidUsers() / subscriberDemand));
        return new Displacement(shortfall, users,
                Math.multiplyExact(users, company.getMonthlyRecurringRevenue() / company.getPaidUsers()));
    }

    private Target target(PlayerCompany company, CompanyClientService.Target target) {
        ClientState state = target.state();
        Client client = state.client();
        List<Check> checks = checks(state);
        Check missing = checks.stream().filter(check -> !check.met()).findFirst().orElse(null);
        String guide;
        String actionLabel = "";
        String actionTarget = "";
        boolean ready = false;
        if (missing == null) {
            String blocker = contractService.negotiationBlocker(company, state);
            ready = blocker.isEmpty();
            guide = "조건을 모두 채웠습니다. " + (ready ? "계약하면 바로 구축을 시작합니다." : blocker);
        } else {
            boolean product = missing.label().equals("성능") || missing.required() > DEPARTMENT_WORK_CEILING;
            actionLabel = missing.label() + " 올리러 가기";
            actionTarget = product ? "core-product:product" : "operations:work:incident-drill";
            guide = missing.label().equals("성능")
                    ? "제품 개선에서 추론 모델 고도화를 마치면 성능이 오릅니다."
                    : product ? "제품 개선에서 서비스 안정화를 마치면 안정성과 보안성이 함께 오릅니다."
                    : "서비스운영팀이 장애 모의훈련·보안 점검을 하면 안정성과 보안성이 함께 오릅니다.";
        }
        return new Target(client.key(), target.chosen(), client.clientName(), monogram(client), color(client), client.projectName(),
                client.type().getDisplayName() + " " + client.type().getDurationMonths() + "개월",
                moneyText.format(contractService.expectedMonthlyFee(company, client)),
                checks, missing == null, ready, guide, actionLabel, actionTarget, stockTip(state));
    }

    private List<Check> checks(ClientState state) {
        var conditions = state.conditions();
        return List.of(
                check("성능", conditions.benchmark(), conditions.requiredBenchmark()),
                check("안정성", conditions.stability(), conditions.requiredStability()),
                check("보안성", conditions.security(), conditions.requiredSecurity()));
    }

    private Check check(String label, int current, int required) {
        return new Check(label, current, required, current >= required);
    }

    private String stockTip(ClientState state) {
        if (state.client().stockKey() == null) {
            return "";
        }
        int reduction = CompanyClientCatalog.LARGE_SHAREHOLDER_REDUCTION;
        return state.largeShareholder()
                ? "대주주로서 안정성·보안성 조건이 " + reduction + "씩 낮아졌습니다."
                : state.client().clientName() + " 주식을 " + ShareholderTier.LARGE.percentText()
                        + " 이상 가지면 안정성·보안성 조건이 " + reduction + "씩 낮아집니다.";
    }

    private Row row(PlayerCompany company, ClientState state, boolean target) {
        Client client = state.client();
        var conditions = state.conditions();
        String status;
        String tone = "";
        if (state.liveStatus() != null) {
            tone = "live";
            status = switch (state.liveStatus()) {
                case OFFERED -> "제안이 와 있음";
                case BUILDING -> "구축 중";
                case COMPLETION_PAYMENT -> "곧 서비스 시작";
                case RENEWAL_OFFERED -> "갱신 결정 필요";
                case CONTRACT_FAILURE_PAYMENT, TERMINATION_PAYMENT -> "정산 중";
                default -> "서비스 중";
            };
        } else if (!state.stageOpen()) {
            tone = "locked";
            status = "";
        } else if (!state.trialPassed()) {
            tone = "locked";
            status = "시험계약을 마치면 열림";
        } else {
            Check missing = checks(state).stream().filter(check -> !check.met()).findFirst().orElse(null);
            tone = missing == null ? "met" : "";
            status = missing == null ? "조건 충족" : missing.label() + " " + (missing.required() - missing.current()) + " 부족";
        }
        return new Row(client.key(), client.clientName(), monogram(client), color(client),
                state.served() && state.liveStatus() == null ? status + " · 계약해 봄" : status, tone,
                "성능 " + conditions.requiredBenchmark() + " · 안정성 " + conditions.requiredStability()
                        + " · 보안성 " + conditions.requiredSecurity(),
                "월 " + moneyText.format(contractService.expectedMonthlyFee(company, client)),
                target, state.selectable());
    }

    private String stageText(CompanyCustomerContractType type) {
        return Arrays.stream(CompanyGrowthStage.values())
                .filter(stage -> stage.getHighestContractType() == type)
                .findFirst().orElseThrow().getDisplayName() + "부터";
    }

    private String monogram(Client client) {
        return client.stockKey() == null ? "HU" : brandCatalog.monogram(client.stockKey());
    }

    private String color(Client client) {
        return client.stockKey() == null ? "#94a3b8" : brandCatalog.color(client.stockKey());
    }
}
