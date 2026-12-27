package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyCashTransaction;
import com.game.buildingstory.domain.CompanyCoreEmployee;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.CompanyExternalEvent;
import com.game.buildingstory.domain.CompanyExternalEventCategory;
import com.game.buildingstory.domain.CompanyGrowthStage;
import com.game.buildingstory.domain.CompanyListingStatus;
import com.game.buildingstory.domain.CompanyNewsCategory;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCashTransactionRepository;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.CompanyCoreEmployeeRepository;
import com.game.buildingstory.repo.CompanyDepartmentRepository;
import com.game.buildingstory.repo.CompanyExternalEventRepository;
import com.game.buildingstory.repo.CompanyListingRepository;
import com.game.buildingstory.repo.OwnedSecretaryRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 영업마케팅·인사조직·전략재무팀의 고유 월간 능동 경영 업무를 제공한다.
 * 별도 테이블을 추가하지 않고 CompanyCashTransaction의 eventKey 멱등성을 재사용해 월 1회 실행을 보장한다.
 */
@Service
public class CompanyDepartmentActionService {
    private static final long HUNDRED_MILLION = 100_000_000L;

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyDepartmentRepository departmentRepository;
    private final CompanyCoreEmployeeRepository coreEmployeeRepository;
    private final CompanyCashTransactionRepository cashTransactionRepository;
    private final CompanyCashLedgerService cashLedgerService;
    private final CompanyListingRepository listingRepository;
    private final CompanyExternalEventService externalEventService;
    private final CompanyExternalEventRepository externalEventRepository;
    private final CompanyNewsService newsService;
    private final OwnedSecretaryRepository ownedSecretaryRepository;
    private final CompanyCompetitorRepository competitorRepository;
    private final MoneyText moneyText;

    public CompanyDepartmentActionService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyDepartmentRepository departmentRepository,
            CompanyCoreEmployeeRepository coreEmployeeRepository,
            CompanyCashTransactionRepository cashTransactionRepository,
            CompanyCashLedgerService cashLedgerService,
            CompanyListingRepository listingRepository,
            CompanyExternalEventService externalEventService,
            CompanyExternalEventRepository externalEventRepository,
            CompanyNewsService newsService,
            OwnedSecretaryRepository ownedSecretaryRepository,
            CompanyCompetitorRepository competitorRepository,
            MoneyText moneyText
    ) {
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.departmentRepository = departmentRepository;
        this.coreEmployeeRepository = coreEmployeeRepository;
        this.cashTransactionRepository = cashTransactionRepository;
        this.cashLedgerService = cashLedgerService;
        this.listingRepository = listingRepository;
        this.externalEventService = externalEventService;
        this.externalEventRepository = externalEventRepository;
        this.newsService = newsService;
        this.ownedSecretaryRepository = ownedSecretaryRepository;
        this.competitorRepository = competitorRepository;
        this.moneyText = moneyText;
    }

    /** 부서 화면 키("sales", "hr", "finance")별 이번 달 실행 가능한 고유 업무 뷰를 단 1회 SQL로 조립한다. */
    @Transactional(readOnly = true)
    public Map<String, List<DepartmentActionView>> viewsByDepartmentKey(
            PlayerCompany company,
            long essentialMonthlyCost,
            boolean listed
    ) {
        if (company == null || !company.getTutorialStage().isOperational()) {
            return Map.of();
        }
        int month = company.getMarketMonthsProcessed();
        String prefix = "dept-action:" + month + ":";
        Set<String> executedKeys = cashTransactionRepository
                .findByCompanyAndEventKeyStartingWith(company, prefix)
                .stream()
                .map(CompanyCashTransaction::getEventKey)
                .collect(Collectors.toSet());

        Set<CompanyDepartmentType> launchedDepartments = CompanyReadCache.forCompany(company.getId(), "departments",
                        () -> departmentRepository.findByCompanyOrderById(company))
                .stream()
                .map(d -> d.getDepartmentType())
                .collect(Collectors.toSet());
        List<ActionSpec> specs = catalog(company, essentialMonthlyCost, listed);
        Set<CompanyDepartmentType> executedDepts = specs.stream()
                .filter(s -> executedKeys.contains(prefix + s.key()))
                .map(ActionSpec::departmentType)
                .collect(Collectors.toSet());
        Map<String, List<DepartmentActionView>> result = new LinkedHashMap<>();
        for (ActionSpec spec : specs) {
            if (!launchedDepartments.contains(spec.departmentType())) {
                continue;
            }
            String eventKey = prefix + spec.key();
            boolean done = executedKeys.contains(eventKey);
            boolean deptDone = executedDepts.contains(spec.departmentType());
            boolean affordable = company.getCorporateCash() >= spec.cost();
            boolean hasGain = hasEffectiveGain(company, spec);
            String blockReason = tradeoffBlockReason(company, spec);
            boolean available = !company.isOperationsSuspended() && !deptDone && affordable && hasGain
                    && blockReason == null;
            String statusText = company.isOperationsSuspended() ? "운영중단"
                    : done ? "이번 달 완료"
                    : deptDone ? "이번 달 부서 업무 완료"
                    : !hasGain ? "이미 최대치"
                    : blockReason != null ? "실행 불가"
                    : !affordable ? "법인 현금 부족"
                    : "실행 가능";
            List<ActionChange> gains = gains(company, spec);
            List<ActionChange> losses = losses(company, spec);
            result.computeIfAbsent(spec.deptKey(), k -> new ArrayList<>())
                    .add(new DepartmentActionView(
                            spec.key(),
                            spec.title(),
                            spec.description(),
                            moneyText.format(spec.cost()),
                            gains,
                            losses,
                            "얻는 것: " + summary(gains) + (losses.isEmpty() ? "" : "\n잃는 것: " + summary(losses)),
                            available,
                            done,
                            statusText,
                            "실행 불가".equals(statusText) ? blockReason : null
                    ));
        }
        return result;
    }

    @Transactional
    public ActionResult execute(long playerId, String actionKey, long essentialMonthlyCost) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        }
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 부서 업무를 실행할 수 없습니다.");
        }
        boolean listed = listingRepository.findByCompany(company)
                .map(l -> l.getStatus() == CompanyListingStatus.LISTED)
                .orElse(false);
        List<ActionSpec> allSpecs = catalog(company, essentialMonthlyCost, listed);
        ActionSpec spec = allSpecs.stream()
                .filter(s -> s.key().equals(actionKey))
                .findFirst()
                .orElse(null);
        if (spec == null) {
            return new ActionResult(false, "유효하지 않은 부서 업무입니다.");
        }
        if (departmentRepository.findByCompanyAndDepartmentType(company, spec.departmentType()).isEmpty()) {
            return new ActionResult(false, spec.departmentType().displayName() + " 출범 후 실행할 수 있습니다.");
        }
        String monthPrefix = "dept-action:" + company.getMarketMonthsProcessed() + ":";
        String eventKey = monthPrefix + spec.key();
        Set<String> monthExecutedKeys = cashTransactionRepository
                .findByCompanyAndEventKeyStartingWith(company, monthPrefix)
                .stream()
                .map(CompanyCashTransaction::getEventKey)
                .collect(Collectors.toSet());
        if (monthExecutedKeys.contains(eventKey)) {
            return new ActionResult(false, "이번 달에 이미 실행한 부서 업무입니다.");
        }
        boolean deptAlreadyExecuted = allSpecs.stream()
                .filter(s -> s.departmentType() == spec.departmentType())
                .anyMatch(s -> monthExecutedKeys.contains(monthPrefix + s.key()));
        if (deptAlreadyExecuted) {
            return new ActionResult(false, NpcCompanyListingService.withJosa(spec.departmentType().displayName(), "은", "는") + " 이번 달 고유 업무를 이미 완료했습니다. (부서당 월 1회)");
        }
        if (!hasEffectiveGain(company, spec)) {
            return new ActionResult(false, "관련 지표가 이미 최대치에 도달해 실행 효과가 없습니다. (비용 미차감)");
        }
        String blockReason = tradeoffBlockReason(company, spec);
        if (blockReason != null) {
            return new ActionResult(false, blockReason);
        }
        if (company.getCorporateCash() < spec.cost()) {
            return new ActionResult(false, "법인 현금이 부족합니다. 필요 금액 " + moneyText.format(spec.cost()));
        }
        if (!cashLedgerService.withdraw(
                company,
                eventKey,
                CompanyCashFlowType.OPERATING,
                spec.departmentType().displayName() + " · " + spec.title(),
                spec.cost()
        )) {
            return new ActionResult(false, "법인 현금 출금에 실패했습니다.");
        }
        String appliedSummary = summary(Stream.concat(
                gains(company, spec).stream(), losses(company, spec).stream()).toList());
        int effStab = softCappedInt(company.getProductStability(), spec.stabilityDelta());
        int effSec = softCappedInt(company.getProductSecurity(), spec.securityDelta());
        int effComp = softCappedInt(company.getProductCompleteness(), spec.completenessDelta());
        int effCompute = softCappedInt(company.getComputeEfficiency(), spec.efficiencyDelta());
        double effBrand = softCappedDouble(company.getBrandScore(), spec.brandDelta());
        double effMarketing = softCappedDouble(company.getMarketingEffect(), spec.marketingDelta());
        company.applyDilemmaOutcome(
                spec.benchmarkDelta(),
                effStab,
                effSec,
                effComp,
                effCompute,
                spec.techDebtDelta(),
                effBrand,
                effMarketing
        );
        if (spec.riskReduction() > 0) {
            for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                if (!emp.isResigned()) {
                    emp.adjustResignationRisk(-spec.riskReduction());
                }
            }
        }
        companyRepository.save(company);
        return new ActionResult(true, spec.title() + " 완료 · " + appliedSummary);
    }

    private static final int DEPT_ACTION_SOFT_CEILING = 85;
    /** 부서 업무의 대가로 수치를 이보다 낮출 수 없다. */
    private static final int TRADEOFF_FLOOR = 30;
    /** 부서 업무의 대가로 기술부채를 이보다 늘릴 수 없다. 차세대 모델 착수 조건과 같다. */
    private static final int TRADEOFF_DEBT_LIMIT = 40;

    /** 부서 업무가 현재 지표 기준으로 실질 변화(85 이하 성장) 또는 상위 유지보수 방어 쉴드(6개월차+)를 제공하는지 판정. */
    private boolean hasEffectiveGain(PlayerCompany c, ActionSpec s) {
        if (s.benchmarkDelta() > 0) return true;
        if (s.riskReduction() > 0) {
            boolean hasRiskyCore = CompanyReadCache.forCompany(c.getId(), "coreEmployees",
                            () -> coreEmployeeRepository.findByCompanyOrderById(c))
                    .stream()
                    .anyMatch(e -> !e.isResigned() && e.getResignationRisk() > 0);
            if (hasRiskyCore) return true;
        }
        if (s.stabilityDelta() > 0 && c.getProductStability() < DEPT_ACTION_SOFT_CEILING) return true;
        if (s.securityDelta() > 0 && c.getProductSecurity() < DEPT_ACTION_SOFT_CEILING) return true;
        if (s.completenessDelta() > 0 && c.getProductCompleteness() < DEPT_ACTION_SOFT_CEILING) return true;
        if (s.efficiencyDelta() > 0 && c.getComputeEfficiency() < DEPT_ACTION_SOFT_CEILING) return true;
        if (s.techDebtDelta() < 0 && c.getTechnicalDebt() > 0) return true;
        if (s.brandDelta() > 0 && c.getBrandScore() < DEPT_ACTION_SOFT_CEILING) return true;
        if (s.marketingDelta() > 0 && c.getMarketingEffect() < DEPT_ACTION_SOFT_CEILING) return true;
        return providesMaintenanceShield(c, s);
    }

    /** 6개월차 이후 자연 유지보수 감소 대상 구간(75/70 초과)에 있는 지표를 방어(감소 면제)하는지 판정. */
    private boolean providesMaintenanceShield(PlayerCompany c, ActionSpec s) {
        if (c.getMarketMonthsProcessed() < 6) return false;
        if (s.stabilityDelta() > 0 && c.getProductStability() > 75) return true;
        if (s.securityDelta() > 0 && c.getProductSecurity() > 70) return true;
        if (s.completenessDelta() > 0 && c.getProductCompleteness() > 70) return true;
        if (s.efficiencyDelta() > 0 && c.getComputeEfficiency() > 70) return true;
        return s.techDebtDelta() < 0 && c.getTechnicalDebt() < 15;
    }

    /** 지정한 시장 월(정산 직전 월)에 실행된 부서 고유업무의 ActionSpec delta에서 유지보수 방어 쉴드 지표를 자동 도출한다. */
    @Transactional(readOnly = true)
    public Set<String> monthlyMaintenanceShields(PlayerCompany company, int actionMarketMonth) {
        if (company == null || company.getMarketMonthsProcessed() < 6) return Set.of();
        String prefix = "dept-action:" + actionMarketMonth + ":";
        Set<String> keys = cashTransactionRepository
                .findByCompanyAndEventKeyStartingWith(company, prefix)
                .stream()
                .map(tx -> tx.getEventKey().substring(prefix.length()))
                .collect(Collectors.toSet());
        if (keys.isEmpty()) return Set.of();
        Set<String> shields = new java.util.HashSet<>();
        for (ActionSpec spec : catalog(company, 10_000_000_000L, false)) {
            if (!keys.contains(spec.key())) continue;
            if (spec.stabilityDelta() > 0) shields.add("stability");
            if (spec.securityDelta() > 0) shields.add("security");
            if (spec.completenessDelta() > 0) shields.add("completeness");
            if (spec.efficiencyDelta() > 0) shields.add("efficiency");
            if (spec.techDebtDelta() < 0) shields.add("techDebt");
        }
        return shields;
    }

    /** 대가로 낼 수치가 하한에 걸리면 이유와 회복 방법을 돌려준다. 실행할 수 있으면 null. */
    private String tradeoffBlockReason(PlayerCompany c, ActionSpec s) {
        if (belowFloor(c.getProductStability(), s.stabilityDelta())) {
            return floorReason("안정성이", "서비스운영팀의 장애 모의훈련·보안 점검으로");
        }
        if (belowFloor(c.getProductSecurity(), s.securityDelta())) {
            return floorReason("보안성이", "서비스운영팀의 장애 모의훈련·보안 점검으로");
        }
        if (belowFloor(c.getBrandScore(), s.brandDelta())) {
            return floorReason("브랜드가", "영업마케팅팀의 브랜드 캠페인으로");
        }
        if (s.techDebtDelta() > 0 && c.getTechnicalDebt() + s.techDebtDelta() > TRADEOFF_DEBT_LIMIT) {
            return "기술부채가 " + TRADEOFF_DEBT_LIMIT + "을 넘어 실행할 수 없습니다. AI개발팀의 기술부채 리팩토링으로 먼저 줄이세요.";
        }
        return null;
    }

    private boolean belowFloor(double current, double delta) {
        return delta < 0 && current + delta < TRADEOFF_FLOOR;
    }

    private String floorReason(String metric, String recovery) {
        return metric + " " + TRADEOFF_FLOOR + " 아래로 내려가 실행할 수 없습니다. " + recovery + " 먼저 올리세요.";
    }

    private List<ActionChange> gains(PlayerCompany c, ActionSpec s) {
        List<ActionChange> gains = new ArrayList<>();
        if (s.benchmarkDelta() > 0) gains.add(change("벤치마크", c.getPrototypeBenchmark(), s.benchmarkDelta()));
        if (s.techDebtDelta() < 0) {
            gains.add(change("기술부채", c.getTechnicalDebt(), -Math.min(c.getTechnicalDebt(), -s.techDebtDelta())));
        }
        if (s.stabilityDelta() > 0) gains.add(cappedChange("안정성", c.getProductStability(), s.stabilityDelta()));
        if (s.securityDelta() > 0) gains.add(cappedChange("보안성", c.getProductSecurity(), s.securityDelta()));
        if (s.completenessDelta() > 0) gains.add(cappedChange("완성도", c.getProductCompleteness(), s.completenessDelta()));
        if (s.efficiencyDelta() > 0) gains.add(cappedChange("연산효율", c.getComputeEfficiency(), s.efficiencyDelta()));
        if (s.brandDelta() > 0) gains.add(change("브랜드", c.getBrandScore(), softCappedDouble(c.getBrandScore(), s.brandDelta())));
        if (s.marketingDelta() > 0) {
            gains.add(change("마케팅효과", c.getMarketingEffect(), softCappedDouble(c.getMarketingEffect(), s.marketingDelta())));
        }
        if (s.riskReduction() > 0) {
            gains.add(new ActionChange("퇴사위험", "-" + s.riskReduction() + " (3개월)", "퇴사위험 -" + s.riskReduction()));
        }
        if (providesMaintenanceShield(c, s)) gains.add(new ActionChange("자연 감소", "이번 달 막음", "이번 달 자연 감소 막음"));
        gains.removeIf(Objects::isNull);
        return gains;
    }

    private List<ActionChange> losses(PlayerCompany c, ActionSpec s) {
        List<ActionChange> losses = new ArrayList<>();
        if (s.techDebtDelta() > 0) losses.add(change("기술부채", c.getTechnicalDebt(), s.techDebtDelta()));
        if (s.stabilityDelta() < 0) losses.add(change("안정성", c.getProductStability(), s.stabilityDelta()));
        if (s.securityDelta() < 0) losses.add(change("보안성", c.getProductSecurity(), s.securityDelta()));
        if (s.brandDelta() < 0) losses.add(change("브랜드", c.getBrandScore(), s.brandDelta()));
        if (s.marketingDelta() < 0) {
            losses.add(change("마케팅효과", c.getMarketingEffect(), Math.max(-c.getMarketingEffect(), s.marketingDelta())));
        }
        losses.removeIf(Objects::isNull);
        return losses;
    }

    private ActionChange cappedChange(String label, int current, int rawDelta) {
        return change(label, current, softCappedInt(current, rawDelta));
    }

    /** 상한에 닿아 바뀌지 않는 수치는 null이다. */
    private ActionChange change(String label, double current, double delta) {
        if (delta == 0) return null;
        return new ActionChange(label, point(current) + " → " + point(current + delta),
                label + (delta < 0 ? " -" : " +") + point(Math.abs(delta)));
    }

    private String point(double value) {
        double rounded = Math.round(value * 10.0) / 10.0;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }

    private String summary(List<ActionChange> changes) {
        return changes.isEmpty() ? "없음"
                : changes.stream().map(ActionChange::summary).collect(Collectors.joining(" · "));
    }

    /** 부서업무 85 실무 상한: 70 미만 100%, 70~84 구간 50%(최소 +1), 85 이상 0 (85+는 프로젝트·주총·전략으로 돌파, 부서업무는 유지보수 방어 역할) */
    private int softCappedInt(int current, int rawDelta) {
        if (rawDelta <= 0) return rawDelta;
        if (current >= DEPT_ACTION_SOFT_CEILING) return 0;
        if (current >= 70) return Math.min(DEPT_ACTION_SOFT_CEILING - current, Math.max(1, (int) Math.round(rawDelta * 0.5)));
        return Math.min(DEPT_ACTION_SOFT_CEILING - current, rawDelta);
    }

    private double softCappedDouble(double current, double rawDelta) {
        if (rawDelta <= 0.0) return rawDelta;
        if (current >= DEPT_ACTION_SOFT_CEILING) return 0.0;
        double scaled = current >= 70.0 ? Math.max(0.5, Math.round(rawDelta * 5.0) / 10.0) : rawDelta;
        return Math.min(DEPT_ACTION_SOFT_CEILING - current, scaled);
    }

    private List<ActionSpec> catalog(PlayerCompany company, long essentialMonthlyCost, boolean listed) {
        long base = Math.max(10_000_000_000L, essentialMonthlyCost);
        long devSprintCost = scaled(base, 0.05, 100_000_000L, 2_500_000_000L);
        long devHackathonCost = scaled(base, 0.07, 200_000_000L, 3_500_000_000L);
        long opsDrillCost = scaled(base, 0.05, 100_000_000L, 2_500_000_000L);
        long opsTuningCost = scaled(base, 0.06, 200_000_000L, 3_000_000_000L);
        long brandCampaignCost = scaled(base, 0.10, 300_000_000L, 5_000_000_000L);
        long conversionCost = scaled(base, 0.06, 200_000_000L, 3_000_000_000L);
        long workshopCost = scaled(base, 0.08, 200_000_000L, 4_000_000_000L);
        long retentionCost = scaled(base, 0.05, 100_000_000L, 2_500_000_000L);
        long costAuditCost = scaled(base, 0.04, 100_000_000L, 2_000_000_000L);
        long irBriefingCost = scaled(base, 0.06, 200_000_000L, 3_000_000_000L);
        double irBrandGain = listed ? 2.0 : 1.5;

        return List.of(
                new ActionSpec("DEV_TECH_DEBT_SPRINT", "development", CompanyDepartmentType.AI_DEVELOPMENT,
                        "기술부채 집중 리팩토링 스프린트", "누적된 기술부채와 코드 병목을 집중 정리합니다. 새 기능 소식이 없어 시장의 관심이 줄어듭니다.",
                        devSprintCost, 0, 2, 0, 0, 0, -8, 0.0, -4.0, 0),
                new ActionSpec("DEV_MODEL_HACKATHON", "development", CompanyDepartmentType.AI_DEVELOPMENT,
                        "사내 AI 모델 성능 해커톤", "단기 집중 실험으로 벤치마크와 완성도를 끌어올립니다. 급하게 붙인 코드가 부채로 남습니다.",
                        devHackathonCost, 6, -1, 0, 2, 0, 5, 0.0, 0.0, 0),
                new ActionSpec("OPS_CHAOS_DRILL", "operations", CompanyDepartmentType.SERVICE_OPERATIONS,
                        "무중단 장애 모의훈련·보안 점검", "장애 상황을 미리 겪어 보고 보안을 점검합니다. 점검하는 동안 신규 홍보를 멈춥니다.",
                        opsDrillCost, 0, 3, 3, 0, 0, 0, 0.0, -3.0, 0),
                new ActionSpec("OPS_INFERENCE_TUNING", "operations", CompanyDepartmentType.SERVICE_OPERATIONS,
                        "추론 파이프라인·캐시 최적화", "서빙 병목과 캐시 적중률을 개선합니다. 구성을 크게 바꾸는 동안 서비스가 불안정해집니다.",
                        opsTuningCost, 0, -1, 0, 0, 3, -2, 0.0, 0.0, 0),
                new ActionSpec("SALES_BRAND_CAMPAIGN", "sales", CompanyDepartmentType.SALES_MARKETING,
                        "대규모 브랜드 캠페인", "외부 채널에 집중 노출합니다. 접속이 한꺼번에 몰려 서비스가 흔들립니다.",
                        brandCampaignCost, 0, -1, 0, 0, 0, 0, 2.5, 4.0, 0),
                new ActionSpec("SALES_CONVERSION_DRIVE", "sales", CompanyDepartmentType.SALES_MARKETING,
                        "유료전환 집중 프로모션", "무료 이용자에게 유료 체험을 권합니다. 잦은 광고에 평판이 깎입니다.",
                        conversionCost, 0, 0, 0, 0, 0, 0, -1.0, 7.0, 0),
                new ActionSpec("SALES_COMPETITOR_SWITCH", "sales", CompanyDepartmentType.SALES_MARKETING,
                        "경쟁사 이탈 고객 스위칭 프로모션", "경쟁 AI 서비스 이용자의 데이터를 옮겨 받습니다. 그만큼 보안 부담이 커집니다.",
                        brandCampaignCost, 0, 0, -2, 1, 0, 0, 1.0, 5.0, 0),
                new ActionSpec("HR_SKILL_WORKSHOP", "hr", CompanyDepartmentType.HR_ORGANIZATION,
                        "전사 역량 강화 워크숍", "부서 간 기술 교류로 완성도와 효율을 높입니다. 전 직원이 참여해 영업 활동이 줄어듭니다.",
                        workshopCost, 0, 0, 0, 2, 1, -2, 0.0, -3.0, 10),
                new ActionSpec("HR_RETENTION_PROGRAM", "hr", CompanyDepartmentType.HR_ORGANIZATION,
                        "핵심인재 처우·문화 리프레시", "근무환경과 복리후생을 개선해 핵심인재 이탈을 막습니다. 그동안 대외 홍보가 줄어듭니다.",
                        retentionCost, 0, 2, 0, 0, 0, 0, 0.0, -4.0, 18),
                new ActionSpec("FINANCE_COST_AUDIT", "finance", CompanyDepartmentType.STRATEGY_FINANCE,
                        "전사 비용·인프라 효율 감사", "중복 리소스와 비효율 구조를 정리합니다. 고객 지원까지 줄어 평판이 깎입니다.",
                        costAuditCost, 0, 0, 0, 0, 2, -2, -1.0, 0.0, 0),
                new ActionSpec("FINANCE_IR_BRIEFING", "finance", CompanyDepartmentType.STRATEGY_FINANCE,
                        listed ? "상장사 IR·실적 가이던스 브리핑" : "투자자·시장 신뢰 브리핑",
                        listed ? "기관·개인 주주 대상 분기 가이던스 발표로 시장 신뢰를 강화합니다. 약속한 실적을 맞추느라 코드 정리가 밀립니다."
                                : "주요 실적과 보안 체계를 대외 공개해 기업 신뢰도를 높입니다. 약속한 실적을 맞추느라 코드 정리가 밀립니다.",
                        irBriefingCost, 0, 0, 1, 0, 0, 2, irBrandGain, 0.0, 0)
        );
    }

    private long scaled(long base, double ratio, long min, long max) {
        long clamped = Math.max(min, Math.min(max, Math.round(base * ratio)));
        long rounded = Math.round(clamped / (double) HUNDRED_MILLION) * HUNDRED_MILLION;
        return Math.max(HUNDRED_MILLION, rounded);
    }

    /** 현재 활성 외부 시장 이슈에 대한 대표실 긴급 대응 카드 목록을 조립한다. */
    @Transactional(readOnly = true)
    public List<ExternalEventResponseView> activeExternalEventResponses(
            PlayerCompany company,
            long essentialMonthlyCost
    ) {
        if (company == null || !company.getTutorialStage().isOperational()) {
            return List.of();
        }
        List<CompanyExternalEvent> active = externalEventService.activeEvents(company);
        if (active.isEmpty()) {
            return List.of();
        }
        Set<String> respondedKeys = cashTransactionRepository
                .findByCompanyAndEventKeyStartingWith(company, "ext-resp:")
                .stream()
                .map(CompanyCashTransaction::getEventKey)
                .collect(Collectors.toSet());
        int currentMonth = Math.max(1, company.getMarketMonthsProcessed());
        List<ExternalEventResponseView> views = new ArrayList<>();
        for (CompanyExternalEvent event : active) {
            ResponsePlan plan = responsePlanFor(event.getCategory(), essentialMonthlyCost);
            boolean responded = respondedKeys.contains("ext-resp:" + event.getId());
            boolean hasGain = hasEffectiveExternalGain(company, plan);
            boolean affordable = company.getCorporateCash() >= plan.cost();
            boolean available = !company.isOperationsSuspended() && !responded && hasGain && affordable;
            int remainingMonths = Math.max(1, event.getEndMarketMonth() - currentMonth + 1);
            String statusText = company.isOperationsSuspended() ? "운영중단"
                    : responded ? "대응 완료"
                    : !hasGain ? "관련 지표 85 상한 도달"
                    : !affordable ? "법인 현금 부족"
                    : "긴급 대응 실행";
            views.add(new ExternalEventResponseView(
                    event.getId(),
                    categoryLabel(event.getCategory()),
                    externalEventService.title(event.getCatalogKey()),
                    remainingMonths + "개월 지속",
                    plan.actionTitle(),
                    moneyText.format(plan.cost()),
                    plan.effectSummary(),
                    available,
                    responded,
                    statusText
            ));
        }
        return views;
    }

    /** 활성 외부 시장 이슈에 대해 이벤트당 1회 대표실 긴급 대응을 실행한다. */
    @Transactional
    public ActionResult respondToExternalEvent(long playerId, long eventId, long essentialMonthlyCost) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        }
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 외부 이슈에 대응할 수 없습니다.");
        }
        CompanyExternalEvent event = externalEventRepository.findById(eventId).orElse(null);
        if (event == null || !event.getCompany().getId().equals(company.getId())) {
            return new ActionResult(false, "유효하지 않은 외부 시장 이슈입니다.");
        }
        int currentMonth = Math.max(1, company.getMarketMonthsProcessed());
        if (!event.isActiveAt(currentMonth)) {
            return new ActionResult(false, "이미 종료된 시장 이슈입니다.");
        }
        String eventKey = "ext-resp:" + event.getId();
        if (cashTransactionRepository.findByCompanyAndEventKey(company, eventKey).isPresent()) {
            return new ActionResult(false, "이미 대응을 완료한 시장 이슈입니다.");
        }
        ResponsePlan plan = responsePlanFor(event.getCategory(), essentialMonthlyCost);
        if (!hasEffectiveExternalGain(company, plan)) {
            return new ActionResult(false, "관련 지표가 이미 실무 상한(85)에 도달해 실행 효과가 없습니다. (비용 미차감)");
        }
        if (company.getCorporateCash() < plan.cost()) {
            return new ActionResult(false, "법인 현금이 부족합니다. 필요 금액 " + moneyText.format(plan.cost()));
        }
        if (!cashLedgerService.withdraw(
                company,
                eventKey,
                CompanyCashFlowType.OPERATING,
                "시장 이슈 대응 · " + plan.actionTitle(),
                plan.cost()
        )) {
            return new ActionResult(false, "법인 현금 출금에 실패했습니다.");
        }
        company.applyDilemmaOutcome(
                plan.benchmarkDelta(),
                softCappedInt(company.getProductStability(), plan.stabilityDelta()),
                softCappedInt(company.getProductSecurity(), plan.securityDelta()),
                softCappedInt(company.getProductCompleteness(), plan.completenessDelta()),
                softCappedInt(company.getComputeEfficiency(), plan.efficiencyDelta()),
                plan.techDebtDelta(),
                softCappedDouble(company.getBrandScore(), plan.brandDelta()),
                softCappedDouble(company.getMarketingEffect(), plan.marketingDelta())
        );
        companyRepository.save(company);
        return new ActionResult(true, plan.actionTitle() + " 완료 · " + plan.effectSummary());
    }

    private boolean hasEffectiveExternalGain(PlayerCompany c, ResponsePlan p) {
        if (p.benchmarkDelta() > 0) return true;
        if (p.techDebtDelta() < 0 && c.getTechnicalDebt() > 0) return true;
        if (softCappedInt(c.getProductStability(), p.stabilityDelta()) > 0) return true;
        if (softCappedInt(c.getProductSecurity(), p.securityDelta()) > 0) return true;
        if (softCappedInt(c.getProductCompleteness(), p.completenessDelta()) > 0) return true;
        if (softCappedInt(c.getComputeEfficiency(), p.efficiencyDelta()) > 0) return true;
        if (softCappedDouble(c.getBrandScore(), p.brandDelta()) > 0.05) return true;
        return softCappedDouble(c.getMarketingEffect(), p.marketingDelta()) > 0.05;
    }

    private ResponsePlan responsePlanFor(CompanyExternalEventCategory category, long essentialMonthlyCost) {
        long base = Math.max(10_000_000_000L, essentialMonthlyCost);
        long cost = scaled(base, 0.06, 200_000_000L, 3_500_000_000L);
        return switch (category) {
            case AI_MARKET -> new ResponsePlan("기회 포착 긴급 프로모션", cost,
                    0, 0, 0, 0, 0, 0, 1.5, 5.0, "브랜드 +1.5 · 마케팅효과 +5.0 (85 상한)");
            case COMPETITOR -> new ResponsePlan("경쟁 대응 포지셔닝 캠페인", cost,
                    4, 0, 0, 1, 0, 0, 1.5, 0.0, "벤치마크 +4 · 완성도 +1 · 브랜드 +1.5 (85 상한)");
            case INFRASTRUCTURE -> new ResponsePlan("긴급 추론·인프라 최적화", cost,
                    0, 1, 0, 0, 3, -2, 0.0, 0.0, "연산효율 +3 · 안정성 +1 · 기술부채 -2 (85 상한)");
            case REGULATION -> new ResponsePlan("선제적 보안·컴플라이언스 인증", cost,
                    0, 1, 3, 0, 0, 0, 1.2, 0.0, "보안성 +3 · 안정성 +1 · 브랜드 +1.2 (85 상한)");
            case ENTERPRISE_DEMAND -> new ResponsePlan("B2B 영업 태스크포스 가동", cost,
                    0, 0, 0, 1, 0, 0, 1.2, 4.0, "완성도 +1 · 브랜드 +1.2 · 마케팅효과 +4.0 (85 상한)");
        };
    }

    private String categoryLabel(CompanyExternalEventCategory category) {
        return switch (category) {
            case AI_MARKET -> "AI 시장";
            case COMPETITOR -> "경쟁사";
            case INFRASTRUCTURE -> "인프라";
            case REGULATION -> "규제·보안";
            case ENTERPRISE_DEMAND -> "기업 수요";
        };
    }

    private record ResponsePlan(
            String actionTitle,
            long cost,
            int benchmarkDelta,
            int stabilityDelta,
            int securityDelta,
            int completenessDelta,
            int efficiencyDelta,
            int techDebtDelta,
            double brandDelta,
            double marketingDelta,
            String effectSummary
    ) {}

    public record ExternalEventResponseView(
            long eventId,
            String categoryLabel,
            String eventTitle,
            String remainingText,
            String actionTitle,
            String costText,
            String effectSummary,
            boolean available,
            boolean responded,
            String statusText
    ) {}

    private record ActionSpec(
            String key,
            String deptKey,
            CompanyDepartmentType departmentType,
            String title,
            String description,
            long cost,
            int benchmarkDelta,
            int stabilityDelta,
            int securityDelta,
            int completenessDelta,
            int efficiencyDelta,
            int techDebtDelta,
            double brandDelta,
            double marketingDelta,
            int riskReduction
    ) {}

    /** 실행하면 바뀌는 수치 하나. value는 화면의 "74 → 77", summary는 결과 문구의 "안정성 +3"이다. */
    public record ActionChange(String label, String value, String summary) {}

    public record DepartmentActionView(
            String key,
            String title,
            String description,
            String costText,
            List<ActionChange> gains,
            List<ActionChange> losses,
            String effectSummary,
            boolean available,
            boolean completedThisMonth,
            String statusText,
            String blockReason
    ) {}

    public record ActionResult(boolean succeeded, String message) {}

    // ── 글로벌 해외 거점 요약 뷰 (실제 개설/관리는 CompanyHeadquartersService가 SSOT로 전담) ──
    public record GlobalExpansionView(
            int openedCount,
            int maxCount,
            List<String> openedNames,
            String bonusSummary,
            String monthlyOperatingCostText
    ) {}

    // ── 상장사 연간 주주총회 (설립일 기념 매년 개회 · D-60 예고 · 4종 테마 · 지분율 연동 3라운드 대화형) ──
    public record AgmChoiceView(
            String key,
            String label,
            String speech,
            int approvalDelta,
            long costRaw,
            String costText,
            String effectSummary
    ) {}

    public record AgmRoundView(
            int roundNumber,
            String speakerRole,
            String question,
            List<AgmChoiceView> choices
    ) {}

    public record AgmOptionView(String key, String title, String costText, String effectSummary, boolean available) {}

    public record AgmAgendaOption(
            String key,
            String proposer,
            String title,
            String effectSummary,
            boolean playerSubmitted
    ) {}

    public record AgmSchedule(
            int fiscalYear,
            int daysUntilOpen,
            boolean windowOpen,
            boolean upcomingWithin60Days,
            boolean heldThisYear,
            String scheduleLabel
    ) {}

    public record AgmView(
            int fiscalYear,
            boolean heldThisYear,
            boolean windowOpen,
            int daysUntilOpen,
            String scheduleLabel,
            String themeKey,
            String themeTitle,
            String themeSubtitle,
            double playerOwnershipPercent,
            int initialApprovalPercent,
            long corporateCash,
            String submittedAgendaKey,
            String submittedAgendaLabel,
            String activeMandateLabel,
            List<AgmAgendaOption> ballotAgendas,
            List<AgmRoundView> rounds,
            List<AgmOptionView> options
    ) {}

    /**
     * 회사 설립일(establishedElapsedDay) 기준 매년(360일 주기) 정기 주주총회 일정을 계산한다.
     * - 설립 기념일 기준 D-15 ~ D+30 구간에서 개회 가능 (단, 상장 직후 첫 기수는 즉시 개회 허용).
     * - 개회 예정일 60일(2달) 전부터 업무 현황에 D-day 카운트다운 표시.
     */
    @Transactional(readOnly = true)
    public AgmSchedule agmSchedule(PlayerCompany company, int currentElapsedDays, boolean listed) {
        if (!listed || company == null || !company.getTutorialStage().isOperational()) {
            return new AgmSchedule(1, 360, false, false, false, "상장 후 개회 가능");
        }
        int sinceEstablished = Math.max(0, currentElapsedDays - company.getEstablishedElapsedDay());
        int completedYears = sinceEstablished / 360;
        int dayInYear = sinceEstablished % 360;

        int fiscalYear;
        int daysUntil;
        boolean windowOpen;
        if (completedYears == 0) {
            // 설립 1년차 내 상장(또는 테스트) 시: 1기 주총은 기념일 D-15부터 또는 300일 이후 개회, 그 외에도 상장 직후 D-day 안내
            fiscalYear = 1;
            daysUntil = Math.max(0, 360 - dayInYear);
            // 설립 1년 미만 상장 시에도 상장 직후 첫 기수 개회 테스트·체험이 막히지 않도록 D-15~360 또는 시장개월 0일 때 개회 허용
            windowOpen = dayInYear >= 345 || company.getMarketMonthsProcessed() == 0;
        } else if (dayInYear <= 30) {
            // 기념일 직후 D+0 ~ D+30 구간: 해당 연차(completedYears) 기수 개회 창
            fiscalYear = completedYears;
            daysUntil = 0;
            windowOpen = true;
        } else if (dayInYear >= 345) {
            // 다음 기념일 D-15 ~ D-1 구간: 다음 기수(completedYears + 1) 개회 창
            fiscalYear = completedYears + 1;
            daysUntil = 0;
            windowOpen = true;
        } else {
            // 다음 기념일까지 대기 구간 (dayInYear 31..344 → 남은 일수 329..16)
            fiscalYear = completedYears + 1;
            daysUntil = 360 - dayInYear;
            windowOpen = false;
        }

        boolean held = !cashTransactionRepository
                .findByCompanyAndEventKeyStartingWith(company, "agm:y" + fiscalYear + ":")
                .isEmpty();
        if (held) {
            windowOpen = false;
        }
        boolean upcoming = !held && (windowOpen || daysUntil <= 60);
        String label = held
                ? "제" + fiscalYear + "기 정기 주주총회 완료"
                : windowOpen
                ? "제" + fiscalYear + "기 정기 주주총회 개회 가능 (설립 기념일 시즌)"
                : "제" + fiscalYear + "기 정기 주주총회 D-" + daysUntil + "일 (설립일 기념)";
        return new AgmSchedule(fiscalYear, daysUntil, windowOpen, upcoming, held, label);
    }

    public int initialAgmApprovalPercent(PlayerCompany company) {
        return (int) Math.round(Math.max(30.0, Math.min(80.0, 25.0 + company.getPlayerOwnershipPercent() * 0.65)));
    }

    private String selectAgmThemeKey(PlayerCompany company, int fiscalYear) {
        String pos = company.getStrategicPositioning();
        if ("FOUNDATION_MODEL".equals(pos) && fiscalYear % 2 == 1) {
            return "TECH_SUPREMACY_AGM";
        }
        if (("MASS_PLATFORM".equals(pos) || company.getGlobalBranchCount() > 0) && fiscalYear % 2 == 0) {
            return "GLOBAL_EXPANSION_AGM";
        }
        if ("ENTERPRISE_TRUST".equals(pos) && fiscalYear % 2 == 1) {
            return "TURNAROUND_TRUST_AGM";
        }
        return switch (Math.floorMod(fiscalYear + Long.hashCode(company.getId() == null ? 1L : company.getId()), 4)) {
            case 0 -> "SHAREHOLDER_RETURN_AGM";
            case 1 -> "TECH_SUPREMACY_AGM";
            case 2 -> "GLOBAL_EXPANSION_AGM";
            default -> "TURNAROUND_TRUST_AGM";
        };
    }

    private String agmThemeTitle(String themeKey) {
        return switch (themeKey) {
            case "TECH_SUPREMACY_AGM" -> "초격차 AI 기술 · R&D 집중 총회";
            case "GLOBAL_EXPANSION_AGM" -> "글로벌 영토 확장 · 시장 쟁탈 총회";
            case "TURNAROUND_TRUST_AGM" -> "경영 쇄신 · 신뢰 회복 총회";
            default -> "주주가치 제고 · 자본 환원 총회";
        };
    }

    private String agmThemeSubtitle(String themeKey) {
        return switch (themeKey) {
            case "TECH_SUPREMACY_AGM" -> "차세대 모델 투자와 기술 해자 구축을 두고 딥테크 투자자들과 격론을 벌입니다.";
            case "GLOBAL_EXPANSION_AGM" -> "해외 시장 공략과 공격적 마케팅 지출의 정당성을 주주들에게 설득합니다.";
            case "TURNAROUND_TRUST_AGM" -> "행동주의 펀드와 보수적 주주들의 날카로운 감사 질의에 정면으로 답합니다.";
            default -> "배당·자사주 환원과 재투자 균형을 놓고 기관·소액주주와 치열하게 협상합니다.";
        };
    }

    private List<AgmRoundView> buildAgmRounds(String themeKey, long essentialMonthlyCost) {
        long base = Math.max(10_000_000_000L, essentialMonthlyCost);
        long midCost = scaled(base, 0.06, 300_000_000L, 6_000_000_000L);
        long lowCost = scaled(base, 0.02, 100_000_000L, 2_000_000_000L);

        return switch (themeKey) {
            case "TECH_SUPREMACY_AGM" -> List.of(
                    new AgmRoundView(1, "딥테크 수석 애널리스트",
                            "경쟁사들이 차세대 모델을 쏟아내고 있습니다. 올해 R&D 예산과 연산 투자를 어떻게 돌파하실 겁니까?",
                            List.of(
                                    new AgmChoiceView("DIVIDEND_FOCUS", "성과 연동 특별 배당 + 연구 성과 공개",
                                            "기술 로드맵을 투명하게 공개하고 주주님들과 성과를 나누겠습니다.",
                                            14, midCost, moneyText.format(midCost), "찬성률 +14% · 브랜드 +3.0"),
                                    new AgmChoiceView("BALANCED_CAPITAL", "효율적 추론 최적화 중심 균형 투자",
                                            "무모한 출혈 대신 추론 효율과 안정성을 동시에 끌어올리겠습니다.",
                                            7, lowCost, moneyText.format(lowCost), "찬성률 +7% · 안정성 +2"),
                                    new AgmChoiceView("AGGRESSIVE_CAPEX", "전액 차세대 파운데이션 모델 올인",
                                            "단기 환원보다 압도적 벤치마크 격차로 시장을 평정하겠습니다!",
                                            -6, 0L, "비용 없음", "찬성률 -6% · 벤치마크 +14")
                            )),
                    new AgmRoundView(2, "테크 개인투자자 연대",
                            "모델 성능은 좋은데 주가에 제대로 반영이 안 됩니다! 대중 인지도와 주가 부양책이 있습니까?",
                            List.of(
                                    new AgmChoiceView("BUYBACK_PROMISE", "글로벌 기술 쇼케이스 · IR 로드쇼 개최",
                                            "전 세계 개발자와 투자자 앞에 우리 AI의 실력을 직접 시연하겠습니다.",
                                            15, midCost, moneyText.format(midCost), "찬성률 +15% · 브랜드 +3.0 · 마케팅 +5.0"),
                                    new AgmChoiceView("TRANSPARENT_IR", "분기별 기술 벤치마크·보안 리포트 공시",
                                            "매 분기 객관적 성능·보안 데이터를 투명하게 공개하겠습니다.",
                                            8, lowCost, moneyText.format(lowCost), "찬성률 +8% · 보안성 +3"),
                                    new AgmChoiceView("LONG_TERM_TRUST", "기술력이 곧 주가 — 묵묵히 개발 집중",
                                            "화려한 쇼보다 코드와 기술부채 정리에 집중하겠습니다.",
                                            -5, 0L, "비용 없음", "찬성률 -5% · 기술부채 -3")
                            )),
                    new AgmRoundView(3, "AI 연구자문위원장",
                            "핵심 연구원들이 경쟁사 스카우트 표적이 되고 있습니다. 연구 조직을 어떻게 지키시겠습니까?",
                            List.of(
                                    new AgmChoiceView("ESOP_AND_RD", "핵심 연구진 스톡옵션(ESOP) 파격 부여",
                                            "회사의 성장을 함께 누릴 수 있도록 파격적 스톡옵션을 승인해 주십시오.",
                                            12, midCost, moneyText.format(midCost), "찬성률 +12% · 퇴사위험 -25 · 연산효율 +4"),
                                    new AgmChoiceView("TECH_FOCUS", "최신 연산 클러스터·연구 환경 업그레이드",
                                            "연구원들이 마음껏 실험할 수 있는 최고 인프라를 지원하겠습니다.",
                                            6, lowCost, moneyText.format(lowCost), "찬성률 +6% · 벤치마크 +10 · 연산효율 +3"),
                                    new AgmChoiceView("COST_DISCIPLINE", "조직 기강 확립 및 비용 효율화 우선",
                                            "고비용 보상 경쟁 대신 탄탄한 프로세스로 조직을 다지겠습니다.",
                                            -4, 0L, "비용 없음", "찬성률 -4% · 기술부채 -4 · 안정성 +2")
                            ))
            );
            case "GLOBAL_EXPANSION_AGM" -> List.of(
                    new AgmRoundView(1, "글로벌 연기금 CIO",
                            "해외 시장 진출 비용이 적지 않습니다. 글로벌 확장이 실제 주주 이익으로 돌아온다는 확신을 주십시오.",
                            List.of(
                                    new AgmChoiceView("DIVIDEND_FOCUS", "글로벌 매출 연동 주주환원 정책 공표",
                                            "해외 성장의 과실을 주주환원으로 직결시키는 원칙을 세우겠습니다.",
                                            14, midCost, moneyText.format(midCost), "찬성률 +14% · 브랜드 +3.0"),
                                    new AgmChoiceView("BALANCED_CAPITAL", "단계별 현지화·안정적 흑자 확장",
                                            "무리한 출혈 없이 검증된 거점부터 수익성을 확인하며 넓히겠습니다.",
                                            7, lowCost, moneyText.format(lowCost), "찬성률 +7% · 안정성 +2"),
                                    new AgmChoiceView("AGGRESSIVE_CAPEX", "점유율 선점이 최우선 — 공격적 확장",
                                            "AI 시장은 승자독식입니다. 지금 멈추면 영원히 추격자가 됩니다!",
                                            -6, 0L, "비용 없음", "찬성률 -6% · 벤치마크 +14")
                            )),
                    new AgmRoundView(2, "해외 성장주 소액주주 대표",
                            "글로벌 경쟁사들의 견제가 거셉니다. 우리 서비스만의 강력한 마케팅·브랜드 승부수가 뭡니까?",
                            List.of(
                                    new AgmChoiceView("BUYBACK_PROMISE", "글로벌 대규모 브랜드·스위칭 캠페인",
                                            "전면적인 글로벌 브랜드 캠페인으로 시장의 판을 뒤집겠습니다!",
                                            15, midCost, moneyText.format(midCost), "찬성률 +15% · 브랜드 +3.0 · 마케팅 +5.0"),
                                    new AgmChoiceView("TRANSPARENT_IR", "글로벌 보안 인증·현지 규제 선제 대응",
                                            "각국 보안·프라이버시 인증을 먼저 통과해 신뢰를 얻겠습니다.",
                                            8, lowCost, moneyText.format(lowCost), "찬성률 +8% · 보안성 +3"),
                                    new AgmChoiceView("LONG_TERM_TRUST", "제품 완성도 중심의 자연 확산 전략",
                                            "과도한 광고비 대신 제품 자체의 입소문으로 승부하겠습니다.",
                                            -5, 0L, "비용 없음", "찬성률 -5% · 기술부채 -3")
                            )),
                    new AgmRoundView(3, "글로벌 사업 사외이사",
                            "급격한 외형 성장 속에 서비스 장애와 인력 피로가 우려됩니다. 대책은 있습니까?",
                            List.of(
                                    new AgmChoiceView("ESOP_AND_RD", "전사 임직원 스톡옵션·복지 대폭 강화",
                                            "글로벌 확장의 주역인 임직원들에게 확실한 보상을 약속합니다.",
                                            12, midCost, moneyText.format(midCost), "찬성률 +12% · 퇴사위험 -25 · 연산효율 +4"),
                                    new AgmChoiceView("TECH_FOCUS", "글로벌 멀티리전 추론 최적화 집중",
                                            "전 세계 어디서나 빠른 응답을 내도록 추론 엔진을 고도화하겠습니다.",
                                            6, lowCost, moneyText.format(lowCost), "찬성률 +6% · 벤치마크 +10 · 연산효율 +3"),
                                    new AgmChoiceView("COST_DISCIPLINE", "비효율 사업 정리 및 내실 다지기",
                                            "확장 속도를 조절하고 내부 안정성과 코드 품질부터 잡겠습니다.",
                                            -4, 0L, "비용 없음", "찬성률 -4% · 기술부채 -4 · 안정성 +2")
                            ))
            );
            case "TURNAROUND_TRUST_AGM" -> List.of(
                    new AgmRoundView(1, "행동주의 펀드 대표",
                            "대표님, 시장의 눈초리가 매섭습니다! 방만한 지출을 줄이고 주주 신뢰를 되찾을 즉각적 카드를 내놓으십시오.",
                            List.of(
                                    new AgmChoiceView("DIVIDEND_FOCUS", "강력한 주주친화 환원 패키지 선언",
                                            "주주님들의 신뢰 회복이 최우선입니다. 확실한 환원으로 답하겠습니다.",
                                            14, midCost, moneyText.format(midCost), "찬성률 +14% · 브랜드 +3.0"),
                                    new AgmChoiceView("BALANCED_CAPITAL", "재무 건전성·안정 운영 로드맵 제출",
                                            "모든 비용을 재점검하고 안정적 흑자 체질로 전환하겠습니다.",
                                            7, lowCost, moneyText.format(lowCost), "찬성률 +7% · 안정성 +2"),
                                    new AgmChoiceView("AGGRESSIVE_CAPEX", "외부 압박 거부 · 기술 돌파로 정면승부",
                                            "단기 여론에 흔들리지 않고 압도적 제품 성능으로 증명하겠습니다!",
                                            -6, 0L, "비용 없음", "찬성률 -6% · 벤치마크 +14")
                            )),
                    new AgmRoundView(2, "위기대응 소액주주 모임",
                            "주가 하락에 밤잠을 설칩니다. 경영진이 책임지는 모습을 보여줄 건가요?",
                            List.of(
                                    new AgmChoiceView("BUYBACK_PROMISE", "대표이사 직접 주주 간담회 · IR 전면 쇄신",
                                            "제가 직접 시장과 소통하며 기업 가치를 반드시 되살리겠습니다.",
                                            15, midCost, moneyText.format(midCost), "찬성률 +15% · 브랜드 +3.0 · 마케팅 +5.0"),
                                    new AgmChoiceView("TRANSPARENT_IR", "외부 보안 감사 · 투명 지배구조 도입",
                                            "독립 감사와 투명 공시로 한 점 의혹 없는 경영을 펼치겠습니다.",
                                            8, lowCost, moneyText.format(lowCost), "찬성률 +8% · 보안성 +3"),
                                    new AgmChoiceView("LONG_TERM_TRUST", "내부 부실 정리 후 실적으로 답변",
                                            "말보다 다음 분기 실적과 기술부채 해소로 보여드리겠습니다.",
                                            -5, 0L, "비용 없음", "찬성률 -5% · 기술부채 -3")
                            )),
                    new AgmRoundView(3, "준법감시 사외이사",
                            "어수선한 분위기 속에 핵심 인재 이탈 조짐이 보입니다. 조직 안정화 방안을 말씀해 주십시오.",
                            List.of(
                                    new AgmChoiceView("ESOP_AND_RD", "핵심 인재 리텐션 ESOP · 결속 프로그램",
                                            "위기일수록 핵심 인재를 지켜야 합니다. 스톡옵션으로 결속하겠습니다.",
                                            12, midCost, moneyText.format(midCost), "찬성률 +12% · 퇴사위험 -25 · 연산효율 +4"),
                                    new AgmChoiceView("TECH_FOCUS", "핵심 제품 리빌딩 · 효율 극대화",
                                            "선택과 집중으로 제품 경쟁력과 연산 효율을 끌어올리겠습니다.",
                                            6, lowCost, moneyText.format(lowCost), "찬성률 +6% · 벤치마크 +10 · 연산효율 +3"),
                                    new AgmChoiceView("COST_DISCIPLINE", "전사 비상 긴축 · 코드 안정화 총력",
                                            "허리띠를 졸라매고 서비스 안정성과 기술부채 해소에 올인합니다.",
                                            -4, 0L, "비용 없음", "찬성률 -4% · 기술부채 -4 · 안정성 +2")
                            ))
            );
            default -> List.of(
                    new AgmRoundView(1, "기관투자자 대표",
                            "올해 자본 배분과 영업비용 운용의 최우선 기조를 말씀해 주십시오.",
                            List.of(
                                    new AgmChoiceView("DIVIDEND_FOCUS", "주주환원·특별 배당 기조 강화",
                                            "올해 이익의 상당 부분을 주주환원 기조로 배분하겠습니다.",
                                            14, midCost, moneyText.format(midCost), "찬성률 +14% · 브랜드 +3.0"),
                                    new AgmChoiceView("BALANCED_CAPITAL", "수익성·투자 균형 운용 약속",
                                            "안정적 현금흐름을 지키며 점진적으로 환원을 확대하겠습니다.",
                                            7, lowCost, moneyText.format(lowCost), "찬성률 +7% · 안정성 +2"),
                                    new AgmChoiceView("AGGRESSIVE_CAPEX", "단기 환원 축소·공격적 R&D 집중",
                                            "지금은 배당보다 차세대 AI 모델에 전력을 쏟을 때입니다.",
                                            -6, 0L, "비용 없음", "찬성률 -6% · 벤치마크 +14")
                            )),
                    new AgmRoundView(2, "소액주주 연대 대표",
                            "주가 변동성이 큽니다. 시장 신뢰와 소통을 위한 실질적 카드는 무엇입니까?",
                            List.of(
                                    new AgmChoiceView("BUYBACK_PROMISE", "주주친화 IR 로드쇼·가치 제고",
                                            "국내외 기관·개인 대상 IR 로드쇼와 주주가치 제고안을 집행하겠습니다.",
                                            15, midCost, moneyText.format(midCost), "찬성률 +15% · 브랜드 +3.0 · 마케팅 +5.0"),
                                    new AgmChoiceView("TRANSPARENT_IR", "분기 어닝콜·투명 공시 강화",
                                            "매 분기 투명한 가이던스와 보안·운영 지표를 공개하겠습니다.",
                                            8, lowCost, moneyText.format(lowCost), "찬성률 +8% · 보안성 +3"),
                                    new AgmChoiceView("LONG_TERM_TRUST", "단기 주가보다 본질가치 집중",
                                            "주가 대응보다 내부 기술 정비로 장기 실적을 증명하겠습니다.",
                                            -5, 0L, "비용 없음", "찬성률 -5% · 기술부채 -3")
                            )),
                    new AgmRoundView(3, "사외이사 · 기술위원",
                            "핵심 인재 이탈 방지와 차세대 AI 경쟁력 확보 방안을 보고해 주십시오.",
                            List.of(
                                    new AgmChoiceView("ESOP_AND_RD", "임직원 스톡옵션(ESOP)·R&D 특전",
                                            "핵심 인재에게 스톡옵션을 부여하고 R&D 인프라를 전폭 지원하겠습니다.",
                                            12, midCost, moneyText.format(midCost), "찬성률 +12% · 퇴사위험 -25 · 연산효율 +4"),
                                    new AgmChoiceView("TECH_FOCUS", "차세대 모델·추론 효율 집중",
                                            "모델 성능과 서빙 최적화에 예산을 집중 투입하겠습니다.",
                                            6, lowCost, moneyText.format(lowCost), "찬성률 +6% · 벤치마크 +10 · 연산효율 +3"),
                                    new AgmChoiceView("COST_DISCIPLINE", "비용 절감 및 내실 경영 우선",
                                            "불필요한 지출을 줄이고 안정성과 코드 품질을 다지겠습니다.",
                                            -4, 0L, "비용 없음", "찬성률 -4% · 기술부채 -4 · 안정성 +2")
                            ))
            );
        };
    }

    @Transactional(readOnly = true)
    public AgmView annualGeneralMeetingView(PlayerCompany company, int currentElapsedDays, boolean listed, long essentialMonthlyCost) {
        if (!listed || company == null || !company.getTutorialStage().isOperational()) {
            return null;
        }
        return annualGeneralMeetingView(company, agmSchedule(company, currentElapsedDays, true), essentialMonthlyCost);
    }

    /** 대표이사(이사회) 안건을 이번 정기 주주총회에 사전 상정하거나 철회한다. */
    @Transactional
    public ActionResult submitAgmAgenda(long playerId, String agendaKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        boolean listed = listingRepository.findByCompany(company)
                .map(l -> l.getStatus() == CompanyListingStatus.LISTED)
                .orElse(false);
        if (!listed) {
            return new ActionResult(false, "상장 완료된 기업만 주주총회 안건을 상정할 수 있습니다.");
        }
        if (agmSchedule(company, player.getElapsedDays(), true).heldThisYear()) {
            return new ActionResult(false, "올해 정기 주주총회를 이미 마쳐 다음 기수에 안건을 상정할 수 있습니다.");
        }
        try {
            company.submitAgmAgenda(agendaKey);
        } catch (IllegalArgumentException e) {
            return new ActionResult(false, e.getMessage());
        }
        companyRepository.save(company);
        if (company.getAgmSubmittedAgenda() == null) {
            return new ActionResult(true, "대표이사 사전 상정 안건을 철회했습니다. (주주 제안 안건 중심으로 표결)");
        }
        return new ActionResult(true, "정기 주주총회 대표이사 안건 상정 완료 · " + agendaTitle(company.getAgmSubmittedAgenda()));
    }

    private List<AgmAgendaOption> buildBallotAgendas(PlayerCompany company) {
        List<AgmAgendaOption> list = new ArrayList<>();
        String submitted = company.getAgmSubmittedAgenda();
        if (submitted != null) {
            list.add(new AgmAgendaOption(
                    submitted,
                    "대표이사(이사회) 상정안",
                    agendaTitle(submitted),
                    agendaEffectSummary(submitted),
                    true
            ));
        }
        list.add(new AgmAgendaOption("SH_DIVIDEND_FIRST", "기관투자자 제안",
                "고배당 · 현금흐름 중시 경영 기조", "브랜드 +2.0 · 주주 신뢰 강화", false));
        list.add(new AgmAgendaOption("SH_GOVERNANCE_TRUST", "사외이사 제안",
                "투명 거버넌스 · 서비스 안정성 최우선 기조", "안정성 +2 · 보안성 +2", false));
        list.add(new AgmAgendaOption("SH_GROWTH_REINVEST", "소액주주 연대 제안",
                "공격적 성장 재투자 · 점유율 확대 기조", "연산효율 +3 · 마케팅 +4.0", false));
        return list;
    }

    private String agendaTitle(String key) {
        if (key == null) return "미제출 (주주 제안만 표결)";
        return switch (key) {
            case "CEO_RD_SURGE" -> "초격차 AI R&D 집중 투자안";
            case "CEO_SPECIAL_RETURN" -> "주주친화 특별 환원·자사주 기조안";
            case "CEO_GLOBAL_BLITZ" -> "글로벌 거점·시장 공격 확장안";
            case "CEO_TALENT_ESOP" -> "전사 핵심인재 ESOP 결속안";
            case "SH_DIVIDEND_FIRST" -> "고배당 · 현금흐름 중시 경영 기조";
            case "SH_GOVERNANCE_TRUST" -> "투명 거버넌스 · 서비스 안정성 최우선 기조";
            case "SH_GROWTH_REINVEST" -> "공격적 성장 재투자 · 점유율 확대 기조";
            default -> "정기 주총 운영 방향성 안건";
        };
    }

    private String agendaEffectSummary(String key) {
        return switch (key) {
            case "CEO_RD_SURGE" -> "벤치마크 +8 · 기술부채 -2";
            case "CEO_SPECIAL_RETURN" -> "브랜드 +2.5 · 주가 우호 반응";
            case "CEO_GLOBAL_BLITZ" -> "마케팅효과 +6.0 · 브랜드 +1.5";
            case "CEO_TALENT_ESOP" -> "핵심인재 전원 퇴사위험 -15 · 신뢰 +5";
            case "SH_DIVIDEND_FIRST" -> "브랜드 +2.0 · 주주 신뢰 강화";
            case "SH_GOVERNANCE_TRUST" -> "안정성 +2 · 보안성 +2";
            case "SH_GROWTH_REINVEST" -> "연산효율 +3 · 마케팅효과 +4.0";
            default -> "";
        };
    }

    private void applyAdoptedAgendaMandate(PlayerCompany company, String key) {
        company.applyAgmMandate(key);
        switch (key) {
            case "CEO_RD_SURGE" -> company.applyDilemmaOutcome(8, 0, 0, 0, 0, -2, 0.0, 0.0);
            case "CEO_SPECIAL_RETURN" -> company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 2.5, 0.0);
            case "CEO_GLOBAL_BLITZ" -> company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 1.5, 6.0);
            case "CEO_TALENT_ESOP" -> {
                for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                    if (!emp.isResigned()) {
                        emp.adjustResignationRisk(-15);
                        emp.addInterviewTrust(5);
                    }
                }
            }
            case "SH_DIVIDEND_FIRST" -> company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 2.0, 0.0);
            case "SH_GOVERNANCE_TRUST" -> company.applyDilemmaOutcome(0, 2, 2, 0, 0, 0, 0.0, 0.0);
            case "SH_GROWTH_REINVEST" -> company.applyDilemmaOutcome(0, 0, 0, 0, 3, 0, 0.0, 4.0);
            default -> {}
        }
    }

    @Transactional(readOnly = true)
    public AgmView annualGeneralMeetingView(PlayerCompany company, AgmSchedule schedule, long essentialMonthlyCost) {
        if (schedule == null || company == null || !company.getTutorialStage().isOperational()) {
            return null;
        }
        String themeKey = selectAgmThemeKey(company, schedule.fiscalYear());
        String submitted = company.getAgmSubmittedAgenda();
        return new AgmView(
                schedule.fiscalYear(),
                schedule.heldThisYear(),
                schedule.windowOpen(),
                schedule.daysUntilOpen(),
                schedule.scheduleLabel(),
                themeKey,
                agmThemeTitle(themeKey),
                agmThemeSubtitle(themeKey),
                company.getPlayerOwnershipPercent(),
                initialAgmApprovalPercent(company),
                company.getCorporateCash(),
                submitted == null ? "NONE" : submitted,
                agendaTitle(submitted),
                company.getActiveAgmMandateLabel(),
                buildBallotAgendas(company),
                buildAgmRounds(themeKey, essentialMonthlyCost),
                List.of()
        );
    }

    /** 3라운드 대화형 정기 주주총회 최종 표결 (기본 오버로드: 채택 안건 미지정 시 첫 번째 상정 안건 적용). */
    @Transactional
    public ActionResult concludeInteractiveAgm(
            long playerId,
            String r1Key,
            String r2Key,
            String r3Key,
            long essentialMonthlyCost
    ) {
        return concludeInteractiveAgm(playerId, r1Key, r2Key, r3Key, null, essentialMonthlyCost);
    }

    /** 3라운드 대화형 정기 주주총회 최종 표결 + 채택 운영 방향성 안건을 서버에서 재계산·검증하고 반영한다. */
    @Transactional
    public ActionResult concludeInteractiveAgm(
            long playerId,
            String r1Key,
            String r2Key,
            String r3Key,
            String adoptedAgendaKey,
            long essentialMonthlyCost
    ) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 주주총회를 개최할 수 없습니다.");
        }
        boolean listed = listingRepository.findByCompany(company)
                .map(l -> l.getStatus() == CompanyListingStatus.LISTED)
                .orElse(false);
        if (!listed) {
            return new ActionResult(false, "상장 완료된 기업만 정기 주주총회를 개최할 수 있습니다.");
        }
        AgmSchedule schedule = agmSchedule(company, player.getElapsedDays(), true);
        int fiscalYear = schedule.fiscalYear();
        if (schedule.heldThisYear()) {
            return new ActionResult(false, "올해(" + fiscalYear + "기) 정기 주주총회를 이미 마쳤습니다.");
        }
        if (!schedule.windowOpen()) {
            return new ActionResult(false, "정기 주주총회는 설립 기념일 시즌에 개회할 수 있습니다. (D-" + schedule.daysUntilOpen() + "일)");
        }
        List<AgmAgendaOption> ballotAgendas = buildBallotAgendas(company);
        String resolvedAgendaKey;
        if (adoptedAgendaKey == null || adoptedAgendaKey.isBlank()) {
            resolvedAgendaKey = ballotAgendas.getFirst().key();
        } else {
            boolean allowed = ballotAgendas.stream().anyMatch(a -> a.key().equals(adoptedAgendaKey));
            if (!allowed) {
                return new ActionResult(false, "이번 주주총회에 상정되지 않은 운영 방향성 안건입니다.");
            }
            resolvedAgendaKey = adoptedAgendaKey;
        }
        String themeKey = selectAgmThemeKey(company, fiscalYear);
        List<AgmRoundView> rounds = buildAgmRounds(themeKey, essentialMonthlyCost);
        AgmChoiceView c1 = findAgmChoice(rounds.get(0), r1Key);
        AgmChoiceView c2 = findAgmChoice(rounds.get(1), r2Key);
        AgmChoiceView c3 = findAgmChoice(rounds.get(2), r3Key);
        if (c1 == null || c2 == null || c3 == null) {
            return new ActionResult(false, "유효하지 않은 주주총회 답변 선택입니다.");
        }
        int finalApproval = Math.max(5, Math.min(99,
                initialAgmApprovalPercent(company) + c1.approvalDelta() + c2.approvalDelta() + c3.approvalDelta()));
        long totalCost = Math.addExact(Math.addExact(c1.costRaw(), c2.costRaw()), c3.costRaw());

        if (finalApproval < 50) {
            long meetingFee = Math.min(company.getCorporateCash(), HUNDRED_MILLION);
            if (meetingFee > 0) {
                cashLedgerService.withdraw(company, "agm:y" + fiscalYear + ":REJECTED",
                        CompanyCashFlowType.OPERATING, "제" + fiscalYear + "기 주주총회 진행비 (안건 부결)", meetingFee);
            } else {
                cashLedgerService.recordZeroEvent(company, "agm:y" + fiscalYear + ":REJECTED",
                        CompanyCashFlowType.OPERATING, "제" + fiscalYear + "기 주주총회 (안건 부결 · 진행비 0원)");
            }
            company.clearAgmSubmittedAgenda();
            company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, -3.0, -3.0);
            newsService.recordCustomCompanyNews(
                    company, "agm-y" + fiscalYear, CompanyNewsCategory.FINANCE,
                    "[주주총회 부결] " + company.getCompanyName() + " 제" + fiscalYear + "기 안건 찬성률 " + finalApproval + "% 미달",
                    "주주 설득에 실패해 정기 주주총회 안건이 부결됐습니다. (브랜드 -3.0)",
                    "주주총회 공시", StockNewsDirection.NEGATIVE, -140
            );
            companyRepository.save(company);
            return new ActionResult(true, "제" + fiscalYear + "기 주주총회 부결 (찬성률 " + finalApproval + "%) · 브랜드 -3.0 · 집행비 미차감");
        }

        if (totalCost > 0 && company.getCorporateCash() < totalCost) {
            return new ActionResult(false, "결의안 집행에 필요한 법인 현금이 부족합니다. 필요 " + moneyText.format(totalCost));
        }
        if (totalCost > 0) {
            if (!cashLedgerService.withdraw(company, "agm:y" + fiscalYear + ":PASSED",
                    CompanyCashFlowType.OPERATING, "제" + fiscalYear + "기 주주총회 결의 집행", totalCost)) {
                return new ActionResult(false, "주주총회 집행 비용 출금에 실패했습니다.");
            }
        } else {
            long nominalFee = Math.min(company.getCorporateCash(), HUNDRED_MILLION);
            if (nominalFee > 0) {
                cashLedgerService.withdraw(company, "agm:y" + fiscalYear + ":PASSED",
                        CompanyCashFlowType.OPERATING, "제" + fiscalYear + "기 주주총회 진행비", nominalFee);
            } else {
                cashLedgerService.recordZeroEvent(company, "agm:y" + fiscalYear + ":PASSED",
                        CompanyCashFlowType.OPERATING, "제" + fiscalYear + "기 주주총회 가결 (진행비 0원)");
            }
        }

        applyAgmChoice(company, c1.key());
        applyAgmChoice(company, c2.key());
        applyAgmChoice(company, c3.key());
        applyAdoptedAgendaMandate(company, resolvedAgendaKey);
        company.clearAgmSubmittedAgenda();

        boolean landslide = finalApproval >= 75;
        if (landslide) {
            company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 2.5, 3.0);
        }
        String verdict = landslide ? "압도적 가결" : "가결";
        int bp = landslide ? 180 : 70;
        String mandateTitle = agendaTitle(resolvedAgendaKey);
        newsService.recordCustomCompanyNews(
                company, "agm-y" + fiscalYear, CompanyNewsCategory.FINANCE,
                "[주주총회 " + verdict + "] " + company.getCompanyName() + " 제" + fiscalYear + "기 '" + mandateTitle + "' 채택",
                "대표이사의 3라운드 질의응답 끝에 찬성률 " + finalApproval + "%로 '" + mandateTitle + "' 운영 방향성이 공식 채택됐습니다."
                        + (landslide ? " 압도적 지지를 받았습니다. (브랜드 +2.5)" : ""),
                "주주총회 공시", StockNewsDirection.POSITIVE, bp
        );
        companyRepository.save(company);
        return new ActionResult(true, "제" + fiscalYear + "기 주주총회 " + verdict + " (찬성률 " + finalApproval + "%) · 채택 기조: " + mandateTitle);
    }

    private AgmChoiceView findAgmChoice(AgmRoundView round, String key) {
        return round.choices().stream().filter(c -> c.key().equals(key)).findFirst().orElse(null);
    }

    private void applyAgmChoice(PlayerCompany company, String key) {
        switch (key) {
            case "DIVIDEND_FOCUS" -> company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 3.0, 0.0);
            case "BALANCED_CAPITAL" -> company.applyDilemmaOutcome(0, 2, 0, 0, 0, 0, 0.0, 0.0);
            case "AGGRESSIVE_CAPEX" -> company.applyDilemmaOutcome(14, 0, 0, 0, 0, 0, 0.0, 0.0);
            case "BUYBACK_PROMISE" -> company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 3.0, 5.0);
            case "TRANSPARENT_IR" -> company.applyDilemmaOutcome(0, 0, 3, 0, 0, 0, 0.0, 0.0);
            case "LONG_TERM_TRUST" -> company.applyDilemmaOutcome(0, 0, 0, 0, 0, -3, 0.0, 0.0);
            case "ESOP_AND_RD" -> {
                company.applyDilemmaOutcome(0, 0, 0, 0, 4, 0, 0.0, 0.0);
                for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                    if (!emp.isResigned()) {
                        emp.adjustResignationRisk(-25);
                    }
                }
            }
            case "TECH_FOCUS" -> company.applyDilemmaOutcome(10, 0, 0, 0, 3, 0, 0.0, 0.0);
            case "COST_DISCIPLINE" -> company.applyDilemmaOutcome(0, 2, 0, 0, 0, -4, 0.0, 0.0);
            default -> {}
        }
    }

    /** 비서 말풍선 쌍방향 대화(월 1회/비서별): 답변에 따라 비서 신뢰도와 회사 실질 버프를 반영한다. */
    @Transactional
    public ActionResult replyToSecretaryTalk(long playerId, String secretaryKey, String choiceKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 비서 대화를 진행할 수 없습니다.");
        }
        if (secretaryKey == null || secretaryKey.isBlank()) {
            return new ActionResult(false, "유효하지 않은 비서 정보입니다.");
        }
        OwnedSecretary sec = ownedSecretaryRepository.findByPlayerOrderById(player).stream()
                .filter(s -> s.getSecretaryKey().equals(secretaryKey))
                .findFirst().orElse(null);
        if (sec == null) {
            return new ActionResult(false, "해당 비서를 찾을 수 없습니다.");
        }
        int currentMonth = company.getMarketMonthsProcessed();
        if (!sec.canCompanyTalkAt(currentMonth)) {
            return new ActionResult(false, "해당 비서와의 전략 대화는 2개월마다 진행할 수 있습니다.");
        }
        Set<String> allowedChoices = switch (secretaryKey) {
            case "secretary-6" -> Set.of("TECH_PUSH", "STABILITY_GUARD", "BRAND_GROWTH");
            case "secretary-2" -> Set.of("SIDE_SECRETARY", "SIDE_LEADER", "COMPROMISE");
            case "secretary-3" -> Set.of("NEW_LEADS", "RETAIN_USERS", "BALANCED_SALES");
            case "secretary-1" -> Set.of("ZERO_INCIDENT", "AUTOMATION", "TEAM_CARE");
            case "secretary-4" -> Set.of("CULTURE_CARE", "SKILL_BOOST", "FAST_SCALE");
            case "secretary-5" -> Set.of("IR_TRUST", "COST_GUARD", "GROWTH_FIN");
            default -> Set.of();
        };
        if (choiceKey == null || !allowedChoices.contains(choiceKey)) {
            return new ActionResult(false, "해당 비서의 전략 대화 선택지가 아닙니다.");
        }
        int trustDelta;
        String summary;
        switch (choiceKey == null ? "" : choiceKey) {
            case "TECH_PUSH" -> { company.applyDilemmaOutcome(3, 0, 0, 0, 0, 0, 0.0, 0.0); trustDelta = 5; summary = "벤치마크 +3"; }
            case "STABILITY_GUARD" -> { company.applyDilemmaOutcome(0, 1, 0, 0, 0, -1, 0.0, 0.0); trustDelta = 5; summary = "안정성 +1 · 기술부채 -1"; }
            case "BRAND_GROWTH" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 1.0, 2.5); trustDelta = 5; summary = "브랜드 +1.0 · 마케팅 +2.5"; }
            case "SIDE_SECRETARY" -> { company.applyDilemmaOutcome(0, 1, 0, 0, 0, -2, 0.0, 0.0); trustDelta = 8; summary = "기술부채 -2 · 안정성 +1"; }
            case "SIDE_LEADER" -> { company.applyDilemmaOutcome(3, 0, 0, 0, 0, 1, 0.0, 0.0); trustDelta = 2; summary = "벤치마크 +3 · 기술부채 +1"; }
            case "COMPROMISE" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 1, -1, 0.0, 0.0); trustDelta = 5; summary = "연산효율 +1 · 기술부채 -1"; }
            case "NEW_LEADS" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 0.0, 3.5); trustDelta = 6; summary = "마케팅 +3.5"; }
            case "RETAIN_USERS" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 1.5, 0.0); trustDelta = 6; summary = "브랜드 +1.5"; }
            case "BALANCED_SALES" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 0.7, 1.5); trustDelta = 5; summary = "브랜드 +0.7 · 마케팅 +1.5"; }
            case "ZERO_INCIDENT" -> { company.applyDilemmaOutcome(0, 1, 1, 0, 0, 0, 0.0, 0.0); trustDelta = 6; summary = "안정성 +1 · 보안성 +1"; }
            case "AUTOMATION" -> { company.applyDilemmaOutcome(0, 1, 0, 0, 2, 0, 0.0, 0.0); trustDelta = 7; summary = "연산효율 +2 · 안정성 +1"; }
            case "TEAM_CARE", "CULTURE_CARE" -> {
                for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                    if (!emp.isResigned()) emp.adjustResignationRisk(-6);
                }
                trustDelta = 7; summary = "전 핵심인재 퇴사위험 -6";
            }
            case "SKILL_BOOST" -> { company.applyDilemmaOutcome(0, 1, 0, 1, 0, 0, 0.0, 0.0); trustDelta = 6; summary = "완성도 +1 · 안정성 +1"; }
            case "FAST_SCALE" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 2, 0, 0.0, 0.0); trustDelta = 5; summary = "연산효율 +2"; }
            case "IR_TRUST" -> { company.applyDilemmaOutcome(0, 0, 1, 0, 0, 0, 1.5, 0.0); trustDelta = 7; summary = "브랜드 +1.5 · 보안성 +1"; }
            case "COST_GUARD" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 1, -2, 0.0, 0.0); trustDelta = 6; summary = "기술부채 -2 · 연산효율 +1"; }
            case "GROWTH_FIN" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 0.0, 3.5); trustDelta = 5; summary = "마케팅 +3.5"; }
            default -> {
                return new ActionResult(false, "유효하지 않은 비서 대화 선택입니다.");
            }
        }
        sec.addCompanyTrust(trustDelta);
        sec.recordCompanyTalk(currentMonth);
        companyRepository.save(company);
        return new ActionResult(true, "비서 전략 대화 완료 · " + summary + " · 신뢰도 +" + trustDelta + " (현재 " + sec.getCompanyTrust() + ")");
    }

    /** 부서의 월간 업무를 비서에게 맡기거나 대표가 직접 한다. 같은 선택을 두 번 보내도 뒤집히지 않는다. */
    @Transactional
    public ActionResult setDepartmentAutonomousMode(long playerId, CompanyDepartmentType type, boolean delegated) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        var dept = departmentRepository.findByCompanyAndDepartmentType(company, type).orElse(null);
        if (dept == null) return new ActionResult(false, "존재하지 않는 부서입니다.");
        if (ownedSecretaryRepository.findByPlayerOrderById(player).stream().anyMatch(s -> s.getUnpaidSalaryMonths() > 0)) {
            return new ActionResult(false, "비서 월급이 밀려 맡기기를 쓸 수 없습니다 · 월급을 주면 다시 열립니다");
        }
        if (dept.isAutonomousMode() != delegated) dept.toggleAutonomousMode();
        if (!delegated && company.getDelegationPriorityDepartment() == type) {
            company.clearDelegationPriorityDepartment();
        }
        return new ActionResult(true, type.displayName() + (delegated
                ? " 월간 업무를 맡겼습니다 · 다음 달 1일부터 대신 합니다" : " 월간 업무를 대표가 직접 합니다"));
    }

    /** 맡기기인 부서 중 한 곳을 다음 달 1일 첫 순서로 지정하거나 취소한다(1회성). */
    @Transactional
    public ActionResult toggleDelegationPriority(long playerId, CompanyDepartmentType type) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 먼저 부탁하기를 쓸 수 없습니다.");
        }
        var dept = departmentRepository.findByCompanyAndDepartmentType(company, type).orElse(null);
        if (dept == null || !dept.isAutonomousMode()) {
            return new ActionResult(false, "맡기기 상태인 부서만 먼저 부탁할 수 있습니다.");
        }
        List<OwnedSecretary> secs = ownedSecretaryRepository.findByPlayerOrderById(player);
        if (secs.stream().anyMatch(s -> s.getUnpaidSalaryMonths() > 0)) {
            return new ActionResult(false, "비서 월급이 밀려 먼저 부탁하기를 쓸 수 없습니다.");
        }
        String secKey = secretaryKeyFor(type);
        boolean hasSecretary = secs.stream().anyMatch(s -> secKey.equals(s.getSecretaryKey()));
        if (!hasSecretary) {
            return new ActionResult(false, "담당 비서가 있는 부서만 먼저 부탁할 수 있습니다.");
        }
        if (company.getDelegationPriorityDepartment() == type) {
            company.clearDelegationPriorityDepartment();
            return new ActionResult(true, type.displayName() + " 먼저 부탁하기를 취소했습니다.");
        }
        company.updateDelegationPriorityDepartment(type);
        return new ActionResult(true, "다음 달 1일 " + type.displayName() + " 업무를 가장 먼저 부탁했습니다.");
    }

    /** 출범한 부서 조합과 실제 회사 상황(기술부채·안정/보안·채용대기·규모)에 따라 이번 달 경영회의 갈등 키를 결정론적으로 선택한다. */
    public static String resolveMonthlyConflictKey(
            PlayerCompany company,
            java.util.Collection<com.game.buildingstory.domain.CompanyDepartment> departments
    ) {
        java.util.Set<CompanyDepartmentType> activeTypes = departments == null
                ? java.util.Set.of()
                : departments.stream()
                        .map(com.game.buildingstory.domain.CompanyDepartment::getDepartmentType)
                        .collect(java.util.stream.Collectors.toSet());
        List<String> candidates = new ArrayList<>();
        if (activeTypes.contains(CompanyDepartmentType.SALES_MARKETING)
                && activeTypes.contains(CompanyDepartmentType.AI_DEVELOPMENT)) {
            candidates.add("SALES_VS_DEV");
        }
        if (activeTypes.contains(CompanyDepartmentType.AI_DEVELOPMENT)
                && activeTypes.contains(CompanyDepartmentType.SERVICE_OPERATIONS)) {
            candidates.add("DEV_VS_OPS");
        }
        if (activeTypes.contains(CompanyDepartmentType.SALES_MARKETING)
                && activeTypes.contains(CompanyDepartmentType.SERVICE_OPERATIONS)) {
            candidates.add("SALES_VS_OPS");
        }
        if (activeTypes.contains(CompanyDepartmentType.SERVICE_OPERATIONS)
                && activeTypes.contains(CompanyDepartmentType.STRATEGY_FINANCE)) {
            candidates.add("OPS_VS_FINANCE");
        }
        if (activeTypes.contains(CompanyDepartmentType.AI_DEVELOPMENT)
                && activeTypes.contains(CompanyDepartmentType.HR_ORGANIZATION)) {
            candidates.add("DEV_VS_HR");
        }
        if (activeTypes.contains(CompanyDepartmentType.HR_ORGANIZATION)
                && activeTypes.contains(CompanyDepartmentType.STRATEGY_FINANCE)) {
            candidates.add("HR_VS_FINANCE");
        }
        if (candidates.isEmpty()) {
            return "SALES_VS_DEV";
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }
        int currentMonth = Math.max(1, company.getMarketMonthsProcessed());
        boolean hasPendingHires = departments != null && departments.stream()
                .anyMatch(d -> d.getPendingHireCount() > 0);
        int totalGeneral = departments == null ? 0 : departments.stream()
                .mapToInt(com.game.buildingstory.domain.CompanyDepartment::getGeneralEmployeeCount).sum();

        // 실상황 우선 후보 도출 (고착 방지를 위해 짝수 달에는 실상황 우선, 홀수 달에는 순환 후보 선택)
        String situational = null;
        if (candidates.contains("DEV_VS_OPS") && (company.getTechnicalDebt() >= 10 || company.getProductStability() < 78)) {
            situational = "DEV_VS_OPS";
        } else if (candidates.contains("OPS_VS_FINANCE") && (company.getProductSecurity() < 72 || company.getProductStability() < 75)) {
            situational = "OPS_VS_FINANCE";
        } else if (candidates.contains("SALES_VS_OPS") && (company.getComputeEfficiency() < 75 || company.getPaidUsers() >= 300_000L)) {
            situational = "SALES_VS_OPS";
        } else if (candidates.contains("DEV_VS_HR") && hasPendingHires) {
            situational = "DEV_VS_HR";
        } else if (candidates.contains("HR_VS_FINANCE") && totalGeneral >= 25) {
            situational = "HR_VS_FINANCE";
        }

        int baseIdx = Math.floorMod(currentMonth + (int) (company.getId() == null ? 0L : company.getId()), candidates.size());
        if (situational != null && currentMonth % 2 == 0) {
            return situational;
        }
        String picked = candidates.get(baseIdx);
        if (situational != null && picked.equals(situational) && candidates.size() > 1) {
            picked = candidates.get((baseIdx + 1) % candidates.size());
        }
        return picked;
    }

    /** 대표실 월간 경영회의: 부서 간 의견 충돌 중재 (월 1회). */
    @Transactional
    public ActionResult mediateCrossDeptConflict(long playerId, String conflictKey, String choiceKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 경영회의 중재를 진행할 수 없습니다.");
        }
        int currentMonth = Math.max(1, company.getMarketMonthsProcessed());
        if (!company.canMediateCrossDeptAt(currentMonth)) {
            return new ActionResult(false, "이번 달 부서 간 의견 충돌 중재를 이미 완료했습니다.");
        }
        var activeDepartments = departmentRepository.findByCompanyOrderById(company);
        String expectedConflict = resolveMonthlyConflictKey(company, activeDepartments);
        if (!expectedConflict.equals(conflictKey)) {
            return new ActionResult(false, "이번 달 경영회의에 상정된 갈등 안건이 아닙니다.");
        }
        Set<String> allowedMedChoices = switch (expectedConflict) {
            case "SALES_VS_DEV" -> Set.of("FAVOR_SALES", "FAVOR_DEV", "MED_BALANCE");
            case "DEV_VS_OPS" -> Set.of("FAVOR_FEATURE", "FAVOR_STABILITY", "MED_BALANCE");
            case "SALES_VS_OPS" -> Set.of("FAVOR_PROMO", "FAVOR_TRAFFIC", "MED_BALANCE");
            case "OPS_VS_FINANCE" -> Set.of("FAVOR_OPS", "FAVOR_FIN", "MED_BALANCE");
            case "HR_VS_FINANCE" -> Set.of("FAVOR_WELFARE", "FAVOR_BUDGET", "MED_BALANCE");
            default -> Set.of("FAVOR_SPEED", "FAVOR_HR", "MED_BALANCE");
        };
        if (choiceKey == null || !allowedMedChoices.contains(choiceKey)) {
            return new ActionResult(false, "해당 갈등 안건의 유효한 중재 선택지가 아닙니다.");
        }
        String summary;
        switch (choiceKey == null ? "" : choiceKey) {
            case "FAVOR_SALES" -> { company.applyDilemmaOutcome(0, 0, 0, 0, 0, 2, 1.2, 4.0); summary = "영업팀 지지 · 마케팅 +4.0 · 브랜드 +1.2 · 기술부채 +2"; }
            case "FAVOR_DEV" -> { company.applyDilemmaOutcome(0, 1, 0, 0, 0, -2, 0.0, -1.5); summary = "개발팀 지지 · 기술부채 -2 · 안정성 +1 · 마케팅 -1.5"; }
            case "FAVOR_FEATURE" -> { company.applyDilemmaOutcome(4, -1, 0, 2, 0, 2, 0.0, 0.0); summary = "개발팀 배포 지지 · 벤치마크 +4 · 완성도 +2 · 안정성 -1 · 기술부채 +2"; }
            case "FAVOR_STABILITY" -> { company.applyDilemmaOutcome(0, 2, 1, 0, 1, -2, 0.0, 0.0); summary = "운영팀 안정화 지지 · 안정성 +2 · 보안성 +1 · 연산효율 +1 · 기술부채 -2"; }
            case "FAVOR_PROMO" -> { company.applyDilemmaOutcome(0, -1, 0, 0, -1, 0, 1.5, 3.5); summary = "영업팀 프로모션 지지 · 마케팅 +3.5 · 브랜드 +1.5 · 안정성/효율 -1"; }
            case "FAVOR_TRAFFIC" -> { company.applyDilemmaOutcome(0, 2, 1, 0, 2, 0, 0.0, -1.0); summary = "운영팀 트래픽 보호 지지 · 안정성 +2 · 보안성 +1 · 연산효율 +2 · 마케팅 -1.0"; }
            case "FAVOR_OPS" -> { company.applyDilemmaOutcome(0, 2, 1, 0, 1, 0, 0.0, 0.0); summary = "운영팀 지지 · 안정성 +2 · 보안성 +1 · 연산효율 +1"; }
            case "FAVOR_FIN" -> { company.applyDilemmaOutcome(0, -1, 0, 0, 3, -1, 0.0, 0.0); summary = "재무팀 지지 · 연산효율 +3 · 기술부채 -1 · 안정성 -1"; }
            case "FAVOR_WELFARE" -> {
                company.applyDilemmaOutcome(0, 1, 0, 1, 0, 0, 0.6, 0.0);
                for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                    if (!emp.isResigned()) emp.adjustResignationRisk(-6);
                }
                summary = "인사팀 복지 지지 · 퇴사위험 -6 · 안정성 +1 · 완성도 +1 · 브랜드 +0.6";
            }
            case "FAVOR_BUDGET" -> {
                company.applyDilemmaOutcome(0, 0, 0, 0, 2, -1, 0.0, 0.0);
                for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                    if (!emp.isResigned()) emp.adjustResignationRisk(2);
                }
                summary = "재무팀 비용 통제 지지 · 연산효율 +2 · 기술부채 -1 · 퇴사위험 +2";
            }
            case "FAVOR_SPEED" -> {
                company.applyDilemmaOutcome(5, 0, 0, 1, 0, 0, 0.0, 0.0);
                for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                    if (!emp.isResigned()) emp.adjustResignationRisk(3);
                }
                summary = "개발팀 지지 · 벤치마크 +5 · 완성도 +1 · 퇴사위험 +3";
            }
            case "FAVOR_HR" -> {
                company.applyDilemmaOutcome(0, 1, 0, 0, 0, 0, 0.0, 0.0);
                for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                    if (!emp.isResigned()) emp.adjustResignationRisk(-7);
                }
                summary = "인사팀 지지 · 전 핵심인재 퇴사위험 -7 · 안정성 +1";
            }
            case "MED_BALANCE" -> {
                company.applyDilemmaOutcome(0, 1, 1, 1, 0, -1, 0.8, 0.0);
                for (CompanyCoreEmployee emp : coreEmployeeRepository.findByCompanyOrderById(company)) {
                    if (!emp.isResigned()) emp.adjustResignationRisk(-3);
                }
                summary = "균형 절충안 채택 · 안정/보안/완성도 +1 · 브랜드 +0.8";
            }
            default -> {
                return new ActionResult(false, "유효하지 않은 중재 선택입니다.");
            }
        }
        company.recordCrossDeptMediation(currentMonth, choiceKey);
        companyRepository.save(company);
        return new ActionResult(true, "월간 경영회의 중재 완료 · " + summary);
    }

    /** 월 정산 시 무사고 스트릭 갱신과 비서에게 맡긴 부서의 월간 업무를 처리한다. */
    @Transactional
    public void processAutonomousMonthlyActions(
            PlayerCompany company,
            long essentialMonthlyCost,
            boolean hadIncidentThisMonth
    ) {
        processAutonomousMonthlyActions(company, essentialMonthlyCost, essentialMonthlyCost, hadIncidentThisMonth);
    }

    public record PlannedAction(
            int order,
            CompanyDepartmentType departmentType,
            String actionKey,
            String fullTitle,
            String shortTitle,
            long discountedCost,
            int discountPercent,
            boolean prioritized,
            boolean urgent,
            String reason
    ) {}

    public record DeptPlanState(
            CompanyDepartmentType departmentType,
            boolean planned,
            int plannedOrder,
            CompanyDelegationResult.Outcome holdOutcome,
            String actionKey,
            String shortTitle,
            long discountedCost,
            int discountPercent,
            boolean urgent,
            boolean prioritized
    ) {}

    public record DelegationPlan(
            List<PlannedAction> actions,
            Map<CompanyDepartmentType, DeptPlanState> states,
            String emptyReason
    ) {}

    /** 화면 표시용 다음 달 1일 예상 계획. 이미 조회된 컬렉션을 받아 추가 SQL 없이 실행과 같은 규칙으로 고른다. */
    public DelegationPlan previewAutonomousActions(
            PlayerCompany company,
            List<com.game.buildingstory.domain.CompanyDepartment> departments,
            Map<String, OwnedSecretary> secByKey,
            boolean hasHighRiskCore,
            long essentialMonthlyCost,
            long safetyCash,
            boolean listed
    ) {
        if (company == null || !company.getTutorialStage().isOperational() || company.isOperationsSuspended()) {
            return new DelegationPlan(List.of(), new java.util.EnumMap<>(CompanyDepartmentType.class), "");
        }
        var specsByKey = catalog(company, essentialMonthlyCost, listed).stream()
                .collect(Collectors.toMap(ActionSpec::key, s -> s, (a, b) -> a));
        // 다음 달에는 이번 달 실행 기록이 풀리므로 alreadyRunKeys는 비워서 본다.
        return planAutonomousActions(company, departments, specsByKey, secByKey, hasHighRiskCore, safetyCash, Set.of());
    }

    /** 실행과 예상이 함께 쓰는 순수 선택 로직. 아무것도 저장하지 않는다. */
    private DelegationPlan planAutonomousActions(
            PlayerCompany company,
            List<com.game.buildingstory.domain.CompanyDepartment> departments,
            Map<String, ActionSpec> specsByKey,
            Map<String, OwnedSecretary> secByKey,
            boolean hasHighRiskCore,
            long safetyCash,
            Set<String> alreadyRunKeys
    ) {
        CompanyDepartmentType priorityDept = company.getDelegationPriorityDepartment();
        var autoDepts = departments.stream()
                .filter(com.game.buildingstory.domain.CompanyDepartment::isAutonomousMode)
                .sorted(java.util.Comparator
                        .comparingInt((com.game.buildingstory.domain.CompanyDepartment d) ->
                                d.getDepartmentType() == priorityDept ? 0 : 1)
                        .thenComparingInt(d -> {
                            int urgency = autonomousUrgency(company, d.getDepartmentType(), hasHighRiskCore);
                            return urgency >= URGENT ? -urgency : 0;
                        })
                        .thenComparingInt(com.game.buildingstory.domain.CompanyDepartment::getLastDelegatedMonth)
                        .thenComparingInt(d -> -autonomousUrgency(company, d.getDepartmentType(), hasHighRiskCore)))
                .toList();

        final int maxAutoPerMonth = 2;
        long simCash = company.getCorporateCash();
        String monthPrefix = "dept-action:" + company.getMarketMonthsProcessed() + ":";

        List<PlannedAction> planned = new ArrayList<>();
        Map<CompanyDepartmentType, DeptPlanState> states = new java.util.EnumMap<>(CompanyDepartmentType.class);

        for (var dept : autoDepts) {
            CompanyDepartmentType type = dept.getDepartmentType();
            boolean isPriority = type == priorityDept;
            boolean isUrgent = autonomousUrgency(company, type, hasHighRiskCore) >= URGENT;
            List<String> candidateKeys = autonomousActionKeys(company, type, hasHighRiskCore);
            String topKey = candidateKeys.isEmpty() ? "" : candidateKeys.getFirst();
            ActionSpec topSpec = specsByKey.get(topKey);
            String topShort = CompanyDelegationLines.shortTitleByKey(topKey, topSpec == null ? "" : topSpec.title());

            if (planned.size() >= maxAutoPerMonth) {
                states.put(type, new DeptPlanState(type, false, 0, CompanyDelegationResult.Outcome.LIMIT,
                        topKey, topShort, 0L, 0, isUrgent, isPriority));
                continue;
            }
            boolean deptAlreadyRan = !alreadyRunKeys.isEmpty()
                    && candidateKeys.stream().anyMatch(k -> alreadyRunKeys.contains(monthPrefix + k));
            if (deptAlreadyRan) {
                states.put(type, new DeptPlanState(type, false, 0, CompanyDelegationResult.Outcome.ALREADY_DONE,
                        topKey, topShort, 0L, 0, isUrgent, isPriority));
                continue;
            }
            List<ActionSpec> useful = candidateKeys.stream()
                    .map(specsByKey::get)
                    .filter(s -> s != null && hasEffectiveGain(company, s))
                    .toList();
            List<ActionSpec> possible = useful.stream()
                    .filter(s -> tradeoffBlockReason(company, s) == null)
                    .filter(s -> s.departmentType() != CompanyDepartmentType.SALES_MARKETING
                            || company.getBrandScore() >= 55.0 || s.brandDelta() >= 0)
                    .toList();
            if (possible.isEmpty()) {
                var hold = useful.isEmpty()
                        ? CompanyDelegationResult.Outcome.MAXED
                        : CompanyDelegationResult.Outcome.TRADEOFF;
                states.put(type, new DeptPlanState(type, false, 0, hold,
                        topKey, topShort, 0L, 0, isUrgent, isPriority));
                continue;
            }
            int discountPct = CompanySecretaryService.autonomousDiscountPercent(secByKey.get(secretaryKeyFor(type)));
            final long availableCash = simCash;
            ActionSpec chosen = possible.stream()
                    .filter(s -> availableCash - discountedCost(s, discountPct) >= safetyCash)
                    .findFirst().orElse(null);
            if (chosen == null) {
                ActionSpec firstPoss = possible.getFirst();
                long neededCost = discountedCost(firstPoss, discountPct);
                states.put(type, new DeptPlanState(type, false, 0, CompanyDelegationResult.Outcome.CASH,
                        firstPoss.key(), CompanyDelegationLines.shortTitleByKey(firstPoss.key(), firstPoss.title()),
                        neededCost, discountPct, isUrgent, isPriority));
                continue;
            }
            long paid = discountedCost(chosen, discountPct);
            simCash -= paid;
            int order = planned.size() + 1;
            String shortName = CompanyDelegationLines.shortTitleByKey(chosen.key(), chosen.title());
            String reason = CompanyDelegationLines.planReason(type, company, isPriority, isUrgent, hasHighRiskCore);
            planned.add(new PlannedAction(order, type, chosen.key(), chosen.title(), shortName,
                    paid, discountPct, isPriority, isUrgent, reason));
            states.put(type, new DeptPlanState(type, true, order, null,
                    chosen.key(), shortName, paid, discountPct, isUrgent, isPriority));
        }

        String emptyReason = "";
        if (planned.isEmpty()) {
            if (autoDepts.isEmpty()) {
                emptyReason = "맡긴 부서가 없어 다음 달에는 비서가 움직이지 않습니다.";
            } else if (states.values().stream().anyMatch(s -> s.holdOutcome() == CompanyDelegationResult.Outcome.CASH)) {
                emptyReason = "남겨 둘 현금 기준(" + moneyText.format(safetyCash) + ") 때문에 지금은 쉬어 갑니다.";
            } else {
                emptyReason = "지금은 올릴 지표가 충분하거나 조건이 맞지 않아 쉬어 갑니다.";
            }
        }
        return new DelegationPlan(planned, states, emptyReason);
    }

    private static String secretaryKeyFor(CompanyDepartmentType type) {
        return switch (type) {
            case AI_DEVELOPMENT -> "secretary-2";
            case SALES_MARKETING -> "secretary-3";
            case SERVICE_OPERATIONS -> "secretary-1";
            case HR_ORGANIZATION -> "secretary-4";
            case STRATEGY_FINANCE -> "secretary-5";
        };
    }

    /** 안전 현금선(총지출 3개월)과 액션 비용 기준(essentialMonthlyCost)을 분리하고 전역 긴급도 순으로 최대 2건 집행한다. */
    @Transactional
    public void processAutonomousMonthlyActions(
            PlayerCompany company,
            long essentialMonthlyCost,
            long totalMonthlyOutflow,
            boolean hadIncidentThisMonth
    ) {
        if (company == null || !company.getTutorialStage().isOperational() || company.isOperationsSuspended()) {
            return;
        }
        List<String> logs = new ArrayList<>();
        if (hadIncidentThisMonth) {
            company.resetIncidentFreeStreak();
            logs.add("서비스운영팀: 장애 발생으로 무사고 스트릭 초기화");
        } else {
            int streak = company.incrementIncidentFreeStreak();
            if (streak == 3 || streak == 6 || streak == 12 || (streak > 12 && streak % 6 == 0)) {
                company.applyDilemmaOutcome(0, 1, 0, 0, 0, 0, 1.5, 0.0);
                logs.add("서비스운영팀: 무사고 " + streak + "개월 연속 달성 보너스 (브랜드 +1.5 · 안정성 +1)");
            }
        }

        long safetyBase = Math.max(essentialMonthlyCost, totalMonthlyOutflow);
        long safetyCash = Math.multiplyExact(Math.max(10_000_000_000L, safetyBase), 3L);
        long playerId = company.getPlayer().getId();
        boolean listed = listingRepository.findByCompany(company)
                .map(l -> l.getStatus() == CompanyListingStatus.LISTED)
                .orElse(false);
        var specsByKey = catalog(company, essentialMonthlyCost, listed).stream()
                .collect(Collectors.toMap(ActionSpec::key, s -> s, (a, b) -> a));
        Map<String, OwnedSecretary> secByKey = ownedSecretaryRepository.findByPlayerOrderById(company.getPlayer()).stream()
                .collect(Collectors.toMap(OwnedSecretary::getSecretaryKey, s -> s, (a, b) -> a));
        boolean hasHighRiskCore = coreEmployeeRepository.findByCompanyOrderById(company).stream()
                .anyMatch(e -> !e.isResigned() && e.getResignationRisk() >= 35);
        String monthPrefix = "dept-action:" + company.getMarketMonthsProcessed() + ":";
        Set<String> alreadyRunKeys = cashTransactionRepository
                .findByCompanyAndEventKeyStartingWith(company, monthPrefix)
                .stream()
                .map(CompanyCashTransaction::getEventKey)
                .collect(Collectors.toSet());

        var departments = departmentRepository.findByCompanyOrderById(company);
        DelegationPlan plan = planAutonomousActions(
                company, departments, specsByKey, secByKey, hasHighRiskCore, safetyCash, alreadyRunKeys);

        Map<CompanyDepartmentType, com.game.buildingstory.domain.CompanyDepartment> deptByType = departments.stream()
                .collect(Collectors.toMap(com.game.buildingstory.domain.CompanyDepartment::getDepartmentType, d -> d, (a, b) -> a));

        CompanyDelegationResult result = CompanyDelegationResult.start(company.getPlayer().getMonth());

        // 1) 계획된 순서(1번째 -> 2번째)대로 실행
        for (PlannedAction action : plan.actions()) {
            CompanyDepartmentType type = action.departmentType();
            String deptName = type.displayName();
            ActionSpec chosen = specsByKey.get(action.actionKey());
            ActionResult res = execute(playerId, chosen.key(), essentialMonthlyCost);
            if (res.succeeded()) {
                var dept = deptByType.get(type);
                if (dept != null) {
                    dept.recordDelegatedMonth(company.getMarketMonthsProcessed());
                }
                long paid = action.discountedCost();
                int discountPct = action.discountPercent();
                long rebate = Math.max(0L, chosen.cost() - paid);
                if (rebate > 0) {
                    cashLedgerService.deposit(
                            company,
                            "dept-auto-rebate:" + company.getMarketMonthsProcessed() + ":" + chosen.key(),
                            CompanyCashFlowType.OPERATING,
                            "비서에게 맡긴 업무 신뢰 할인 (" + discountPct + "%)",
                            rebate
                    );
                }
                logs.add(deptName + " [비서"
                        + (discountPct > 0 ? "·신뢰할인 " + discountPct + "%" : "") + "]: " + res.message());
                String marker = " 완료 · ";
                int markerIdx = res.message().indexOf(marker);
                String deltaText = markerIdx >= 0 ? res.message().substring(markerIdx + marker.length()) : res.message();
                result.ran(type, chosen.title(), deltaText, paid, discountPct);
            } else {
                logs.add(deptName + " [보류]: " + res.message());
                result.held(type, CompanyDelegationResult.Outcome.BLOCKED);
            }
        }
        // 2) 보류된 부서 기록
        for (var entry : plan.states().entrySet()) {
            DeptPlanState st = entry.getValue();
            if (!st.planned()) {
                var hold = st.holdOutcome();
                String logReason = switch (hold) {
                    case LIMIT -> "맡긴 업무 월 한도(2건) 도달";
                    case ALREADY_DONE -> "이번 달 부서 업무 이미 완료";
                    case MAXED -> "관련 지표 상한 도달로 보류";
                    case TRADEOFF -> "대가로 낼 수치가 부족해 보류";
                    case CASH -> "안전 현금선(총지출 3개월) 미달로 보류";
                    default -> hold.name();
                };
                logs.add(entry.getKey().displayName() + " [보류]: " + logReason);
                result.held(entry.getKey(), hold);
            }
        }
        // "먼저 부탁하기"는 다음 정산에서 한 번 쓰이고 성공이든 보류든 풀린다.
        company.clearDelegationPriorityDepartment();
        company.updateLastBoardDigest(logs.isEmpty() ? "" : String.join(" | ", logs));
        company.updateLastDelegationResult(result.encode());
    }

    private static long discountedCost(ActionSpec spec, int discountPercent) {
        return Math.max(HUNDRED_MILLION,
                Math.round((spec.cost() * (100 - discountPercent) / 100.0) / HUNDRED_MILLION) * HUNDRED_MILLION);
    }

    /** 비서에게 맡겼을 때 하는 월간 업무. 앞에 있는 것부터 고른다. */
    public static List<String> autonomousActionKeys(PlayerCompany company, CompanyDepartmentType type, boolean hasHighRiskCore) {
        return switch (type) {
            case SERVICE_OPERATIONS -> (company.getProductStability() < 75 || company.getProductSecurity() < 70)
                    ? List.of("OPS_CHAOS_DRILL", "OPS_INFERENCE_TUNING")
                    : List.of("OPS_INFERENCE_TUNING", "OPS_CHAOS_DRILL");
            case HR_ORGANIZATION -> hasHighRiskCore
                    ? List.of("HR_RETENTION_PROGRAM", "HR_SKILL_WORKSHOP")
                    : List.of("HR_SKILL_WORKSHOP", "HR_RETENTION_PROGRAM");
            case STRATEGY_FINANCE -> (company.getBrandScore() < 65.0 || company.getProductSecurity() < 70)
                    ? List.of("FINANCE_IR_BRIEFING", "FINANCE_COST_AUDIT")
                    : List.of("FINANCE_COST_AUDIT", "FINANCE_IR_BRIEFING");
            case SALES_MARKETING -> company.getBrandScore() < 55.0
                    ? List.of("SALES_BRAND_CAMPAIGN", "SALES_COMPETITOR_SWITCH", "SALES_CONVERSION_DRIVE")
                    : (company.getProductCompleteness() < 75
                            ? List.of("SALES_COMPETITOR_SWITCH", "SALES_CONVERSION_DRIVE", "SALES_BRAND_CAMPAIGN")
                            : List.of("SALES_CONVERSION_DRIVE", "SALES_COMPETITOR_SWITCH", "SALES_BRAND_CAMPAIGN"));
            case AI_DEVELOPMENT -> company.getTechnicalDebt() >= 15
                    ? List.of("DEV_TECH_DEBT_SPRINT", "DEV_MODEL_HACKATHON")
                    : List.of("DEV_MODEL_HACKATHON", "DEV_TECH_DEBT_SPRINT");
        };
    }

    /** 이 점수부터는 오래 쉰 부서보다 먼저 한다. */
    private static final int URGENT = 70;

    private int autonomousUrgency(PlayerCompany c, CompanyDepartmentType type, boolean hasHighRiskCore) {
        return switch (type) {
            case SERVICE_OPERATIONS -> (c.getProductStability() < 75 || c.getProductSecurity() < 70) ? 100 : 40;
            case HR_ORGANIZATION -> hasHighRiskCore ? 95 : 42;
            case AI_DEVELOPMENT -> c.getTechnicalDebt() >= 20 ? 85 : 45;
            case STRATEGY_FINANCE -> (c.getProductSecurity() < 70 || c.getBrandScore() < 60.0) ? 75 : 38;
            case SALES_MARKETING -> c.getBrandScore() < 55.0 ? 70 : 43;
        };
    }

    /** CEO 스마트폰 기자 긴급 인터뷰 대응 (월 1회, 서버 검증·뉴스 공시·스탯 반영). */
    @Transactional
    public ActionResult answerPressInterview(long playerId, String stanceKey) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 기업이 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 기자 인터뷰에 응할 수 없습니다.");
        }
        int currentMonth = company.getMarketMonthsProcessed();
        if (!company.canAnswerPressInterviewAt(currentMonth)) {
            return new ActionResult(false, "이번 분기 기자 긴급 인터뷰를 이미 완료했습니다. (분기 1회 · 3개월 쿨다운)");
        }
        if (stanceKey == null || stanceKey.isBlank()) {
            return new ActionResult(false, "인터뷰 대응 기조를 선택해 주세요.");
        }
        String headline;
        String body;
        String summary;
        StockNewsDirection dir;
        int bps;
        switch (stanceKey) {
            case "BOLD_CHALLENGE" -> {
                double mktGain = softCappedDouble(company.getMarketingEffect(), 2.5);
                double brdGain = softCappedDouble(company.getBrandScore(), 0.8);
                boolean prBoost = mktGain < 0.05 && brdGain < 0.05;
                bps = prBoost ? 90 : 70;
                company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, brdGain, mktGain);
                headline = "[CEO 인터뷰] " + company.getCompanyName() + " 대표 \"시장의 기준은 우리가 만든다\" 정면 반박";
                summary = prBoost
                        ? "정면 반박 · 화제성 집중"
                        : String.format("정면 반박 · 마케팅 +%.1f · 브랜드 +%.1f", mktGain, brdGain);
                body = "공격적인 자신감 표명으로 업계 화제성이 상승했습니다. (" + summary + ")";
                dir = StockNewsDirection.POSITIVE;
            }
            case "CALM_CONFIDENCE" -> {
                double brdGain = softCappedDouble(company.getBrandScore(), 1.2);
                int stabGain = softCappedInt(company.getProductStability(), 1);
                boolean prBoost = brdGain < 0.05 && stabGain == 0;
                bps = prBoost ? 70 : 50;
                company.applyDilemmaOutcome(0, stabGain, 0, 0, 0, 0, brdGain, 0.0);
                headline = "[CEO 인터뷰] " + company.getCompanyName() + " \"과열 경쟁 대신 품질과 신뢰로 답하겠다\"";
                summary = prBoost
                        ? "품격 있는 응수 · 신뢰 강화"
                        : String.format("품격 있는 응수 · 브랜드 +%.1f · 안정성 +%d", brdGain, stabGain);
                body = "차분하고 품격 있는 대응이 고객사와 투자자들의 호평을 얻었습니다. (" + summary + ")";
                dir = StockNewsDirection.POSITIVE;
            }
            case "TECH_TEASER" -> {
                double mktGain = softCappedDouble(company.getMarketingEffect(), 1.5);
                bps = 60;
                company.applyDilemmaOutcome(2, 0, 0, 0, 0, 0, 0.0, mktGain);
                headline = "[CEO 인터뷰] " + company.getCompanyName() + " 차세대 핵심 기술 로드맵 깜짝 공개";
                summary = String.format("차세대 로드맵 공개 · 벤치마크 +2 · 마케팅 +%.1f", mktGain);
                body = "신기술 예고에 개발 커뮤니티와 시장의 기대감이 높아졌습니다. (" + summary + ")";
                dir = StockNewsDirection.POSITIVE;
            }
            default -> {
                return new ActionResult(false, "유효하지 않은 인터뷰 대응 기조입니다.");
            }
        }
        company.recordPressInterview(currentMonth);
        newsService.recordCustomCompanyNews(
                company, "press-interview-" + currentMonth, CompanyNewsCategory.MARKET,
                headline, body, "기자 인터뷰", dir, bps
        );
        companyRepository.save(company);
        String reaction = competitorRepository.findByCompanyOrderById(company).stream()
                .filter(rival -> rival.getCompetitorKey().equals(company.getRivalRecord().getPressRivalKey())).findFirst()
                .map(rival -> {
                    rival.hearPressAnswer(stanceKey, currentMonth);
                    return " · " + rival.getName() + ": " + CompanyRivalLines.pressReaction(rival.getCompetitorKey(), stanceKey);
                }).orElse("");
        return new ActionResult(true, "기자 인터뷰 완료 · " + summary + reaction);
    }
}
