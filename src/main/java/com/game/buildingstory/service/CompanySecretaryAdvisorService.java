package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCoreEmployee;
import com.game.buildingstory.domain.CompanyDepartment;
import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.PlayerCompany;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 6명의 기업 비서가 현재 회사·부서 상태를 실시간으로 읽고
 * 각자의 말투와 개성으로 120+ 대사 풀 기반 말풍선 제안, 쌍방향 대화, 월간 경영회의 다이제스트를 생성한다. (추가 SQL 0건)
 */
@Service
public class CompanySecretaryAdvisorService {

    public record SecretaryBubble(
            String badge,
            String tone,
            String message,
            String actionLabel,
            String actionTarget,
            String actionType
    ) {}

    public record TalkChoice(String key, String label, String effectHint) {}

    public record SecretaryTalkPrompt(
            String secretaryKey,
            String viewKey,
            int trust,
            String trustLabel,
            boolean canTalk,
            String question,
            List<TalkChoice> choices
    ) {}

    public record DeptOneLiner(String deptName, String status, String tone, String line, boolean autonomous) {}

    public record CrossDeptMediation(
            boolean available,
            String conflictKey,
            String title,
            String summary,
            List<TalkChoice> choices
    ) {}

    public record BoardDigestView(
            int incidentFreeStreak,
            String streakBadge,
            String autonomousLog,
            List<DeptOneLiner> reports,
            CrossDeptMediation mediation
    ) {}

    public record Context(
            PlayerCompany company,
            int elapsedDays,
            List<CompanyDepartment> departments,
            Map<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> loads,
            List<CompanyCoreEmployee> coreEmployees,
            Map<String, OwnedSecretary> secretariesByKey,
            CompanyDepartmentActionService.AgmSchedule agmSchedule,
            CompanyFinanceService.FinanceView financeView,
            boolean hasActiveDilemma,
            boolean chiefResidenceBonus,
            double cloudUtilizationPercent,
            String cloudPlanName,
            boolean operationsBottlenecked,
            long essentialMonthlyCost,
            CompanyGuidance.Flow flow
    ) {
        public Context(
                PlayerCompany company,
                int elapsedDays,
                List<CompanyDepartment> departments,
                Map<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> loads,
                List<CompanyCoreEmployee> coreEmployees,
                Map<String, OwnedSecretary> secretariesByKey,
                CompanyDepartmentActionService.AgmSchedule agmSchedule,
                CompanyFinanceService.FinanceView financeView,
                boolean hasActiveDilemma,
                boolean chiefResidenceBonus,
                double cloudUtilizationPercent,
                String cloudPlanName,
                boolean operationsBottlenecked,
                long essentialMonthlyCost
        ) {
            this(company, elapsedDays, departments, loads, coreEmployees, secretariesByKey,
                    agmSchedule, financeView, hasActiveDilemma, chiefResidenceBonus,
                    cloudUtilizationPercent, cloudPlanName, operationsBottlenecked, essentialMonthlyCost, null);
        }

        /** 클라우드와 운영팀이 함께 막혀 한쪽만 늘리면 효과가 없는 상태. */
        boolean bothBottlenecked() {
            return flow != null && flow.bottleneck() == CompanyGuidance.Bottleneck.BOTH;
        }

        public Context(
                PlayerCompany company,
                int elapsedDays,
                List<CompanyDepartment> departments,
                Map<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> loads,
                List<CompanyCoreEmployee> coreEmployees,
                Map<String, OwnedSecretary> secretariesByKey,
                CompanyDepartmentActionService.AgmSchedule agmSchedule,
                CompanyFinanceService.FinanceView financeView,
                boolean hasActiveDilemma,
                boolean chiefResidenceBonus,
                double cloudUtilizationPercent,
                String cloudPlanName
        ) {
            this(company, elapsedDays, departments, loads, coreEmployees, secretariesByKey,
                    agmSchedule, financeView, hasActiveDilemma, chiefResidenceBonus,
                    cloudUtilizationPercent, cloudPlanName, false, 0L);
        }
    }

    /** 처리한도 안내. 막힌 곳은 공통 판정을 따른다. */
    private SecretaryBubble capacityBubble(Context ctx) {
        long percent = Math.round(ctx.cloudUtilizationPercent());
        if (ctx.operationsBottlenecked()) {
            return new SecretaryBubble("운영팀 한도 " + percent + "%", "danger",
                    "대표님, 서비스운영팀이 받을 수 있는 이용자가 거의 찼습니다. "
                            + (ctx.bothBottlenecked()
                            ? "클라우드도 부족하니 운영팀 채용과 요금제 변경을 함께 결정해 주세요."
                            : "클라우드만 늘려도 이용자는 늘지 않으니 운영팀 채용이나 조직 자동화를 먼저 봐 주세요."),
                    "운영팀 인력 확인", "operations", "nav");
        }
        return new SecretaryBubble("클라우드 한도 " + percent + "%", "danger",
                "대표님, " + ctx.cloudPlanName() + " 클라우드가 받을 수 있는 이용자가 거의 찼습니다. "
                        + (ctx.bothBottlenecked()
                        ? "요금제만 바꾸면 운영팀에서 다시 막히니 채용도 함께 결정해 주세요."
                        : "상위 요금제나 자체망 증설을 검토해 주세요."),
                "연산 인프라 이동", "compute", "nav");
    }

    public List<SecretaryBubble> bubblesForKey(String viewKey, Context ctx) {
        if (ctx == null || ctx.company() == null) {
            return List.of();
        }
        return switch (viewKey) {
            case "executive", "executive-office" -> executiveBubbles(ctx);
            case "development", "core-product" -> developmentBubbles(ctx);
            case "sales", "projects", "contracts" -> salesBubbles(ctx);
            case "operations", "compute" -> operationsBubbles(ctx);
            case "hr" -> hrBubbles(ctx);
            case "finance" -> financeBubbles(ctx);
            default -> executiveBubbles(ctx);
        };
    }

    public SecretaryTalkPrompt talkPromptForKey(String viewKey, Context ctx) {
        if (ctx == null || ctx.company() == null) return null;
        String secKey = switch (viewKey) {
            case "executive", "executive-office" -> "secretary-6";
            case "development", "core-product" -> "secretary-2";
            case "sales", "projects", "contracts" -> "secretary-3";
            case "operations", "compute" -> "secretary-1";
            case "hr" -> "secretary-4";
            case "finance" -> "secretary-5";
            default -> "secretary-6";
        };
        OwnedSecretary sec = ctx.secretariesByKey() == null ? null : ctx.secretariesByKey().get(secKey);
        int trust = sec == null ? 50 : sec.getCompanyTrust();
        int currentMonth = ctx.company().getMarketMonthsProcessed();
        boolean canTalk = sec != null && sec.canCompanyTalkAt(currentMonth);
        String trustLabel = trust >= 75 ? "신뢰 파트너 (" + trust + ")"
                : (trust >= 55 ? "든든한 조력자 (" + trust + ")" : "호흡 맞추는 중 (" + trust + ")");

        return switch (secKey) {
            case "secretary-6" -> new SecretaryTalkPrompt(secKey, viewKey, trust, trustLabel, canTalk,
                    "대표님, 이번 달 전사 비서실 브리핑 초점을 어디에 맞출까요? 정해주시면 각 부서에 먼저 공유해 두겠습니다.",
                    List.of(
                            new TalkChoice("TECH_PUSH", "기술·제품 혁신 최우선", "벤치마크 +3 · 신뢰 +5"),
                            new TalkChoice("STABILITY_GUARD", "안정·내실·현금 방어", "안정성 +1 · 기술부채 -1 · 신뢰 +5"),
                            new TalkChoice("BRAND_GROWTH", "브랜드·시장 존재감 확대", "브랜드 +1.0 · 마케팅 +2.5 · 신뢰 +5")
                    ));
            case "secretary-2" -> new SecretaryTalkPrompt(secKey, viewKey, trust, trustLabel, canTalk,
                    "대표님, 개발팀장님과 의견이 조금 갈려요. 팀장님은 신기능 속도를 높이자고 하고, 저는 기술부채부터 갚자는 입장인데 누구 손을 들어주실래요?",
                    List.of(
                            new TalkChoice("SIDE_SECRETARY", "비서 의견 지지 (기술부채 정리)", "기술부채 -2 · 안정성 +1 · 비서 신뢰 +8"),
                            new TalkChoice("SIDE_LEADER", "팀장 의견 지지 (성능·벤치마크)", "벤치마크 +3 · 기술부채 +1 · 비서 신뢰 +2"),
                            new TalkChoice("COMPROMISE", "절충안 제시 (연산 효율 집중)", "연산효율 +1 · 기술부채 -1 · 비서 신뢰 +5")
                    ));
            case "secretary-3" -> new SecretaryTalkPrompt(secKey, viewKey, trust, trustLabel, canTalk,
                    "대표님! 대형 고객사 리드가 들어왔는데, 신규 수주 공세에 올인할까요 아니면 기존 유료 구독자 만족도 방어에 집중할까요?",
                    List.of(
                            new TalkChoice("NEW_LEADS", "신규 대형 리드 공격 수주", "마케팅 +3.5 · 신뢰 +6"),
                            new TalkChoice("RETAIN_USERS", "기존 유료 고객 유지·브랜드 강화", "브랜드 +1.5 · 신뢰 +6"),
                            new TalkChoice("BALANCED_SALES", "균형 영업 · 팀 사기 케어", "브랜드 +0.7 · 마케팅 +1.5 · 신뢰 +5")
                    ));
            case "secretary-1" -> new SecretaryTalkPrompt(secKey, viewKey, trust, trustLabel, canTalk,
                    "대표님, 무사고 기록을 이어가려면 온콜 교대를 빡빡하게 돌려야 하는데 팀원 피로도가 걱정입니다. 어떤 기조로 갈까요?",
                    List.of(
                            new TalkChoice("ZERO_INCIDENT", "철통 무사고 · 보안 최우선", "안정성 +1 · 보안성 +1 · 신뢰 +6"),
                            new TalkChoice("AUTOMATION", "장애 복구 자동화 스크립트 투자", "연산효율 +2 · 안정성 +1 · 신뢰 +7"),
                            new TalkChoice("TEAM_CARE", "운영팀 피로도 케어 · 안정 균형", "전 핵심인재 퇴사위험 -6 · 신뢰 +7")
                    ));
            case "secretary-4" -> new SecretaryTalkPrompt(secKey, viewKey, trust, trustLabel, canTalk,
                    "대표님, 이번 달 채용·조직 기조를 여쭙고 싶어요. 빠른 증원에 초점을 맞출까요, 아니면 조직문화와 핵심인재 케어에 집중할까요?",
                    List.of(
                            new TalkChoice("CULTURE_CARE", "핵심인재 케어 · 이탈 방어 우선", "전 핵심인재 퇴사위험 -6 · 신뢰 +7"),
                            new TalkChoice("SKILL_BOOST", "현장 온보딩·직무 교육 강화", "완성도 +1 · 안정성 +1 · 신뢰 +6"),
                            new TalkChoice("FAST_SCALE", "성장 속도 맞춤 유연 조직", "연산효율 +2 · 신뢰 +5")
                    ));
            default -> new SecretaryTalkPrompt(secKey, viewKey, trust, trustLabel, canTalk,
                    "대표님, 이번 달 재무·IR 기조를 어떻게 가져갈까요? 시장 신뢰를 높이는 데 초점을 맞출지, 내부 비용 효율을 죌지 결정해 주세요.",
                    List.of(
                            new TalkChoice("IR_TRUST", "투명 IR · 주주 신뢰 강화", "브랜드 +1.5 · 보안성 +1 · 신뢰 +7"),
                            new TalkChoice("COST_GUARD", "비용 효율 점검 · 내실 다지기", "기술부채 -2 · 연산효율 +1 · 신뢰 +6"),
                            new TalkChoice("GROWTH_FIN", "성장 투자 지원 · 마케팅 가속", "마케팅 +3.5 · 신뢰 +5")
                    ));
        };
    }

    public BoardDigestView boardDigestView(Context ctx) {
        PlayerCompany c = ctx.company();
        int streak = c.getIncidentFreeStreak();
        String streakBadge = streak >= 12 ? "무사고 " + streak + "개월 전설"
                : (streak >= 6 ? "무사고 " + streak + "개월 연속"
                : (streak >= 3 ? "무사고 " + streak + "개월 달성"
                : (streak > 0 ? "무사고 " + streak + "개월차" : "안정 가동 준비 중")));

        List<DeptOneLiner> reports = new ArrayList<>();
        for (CompanyDepartment dept : ctx.departments()) {
            var type = dept.getDepartmentType();
            var load = ctx.loads().get(type);
            int util = load == null ? 0 : (int) Math.round(load.utilizationPercent());
            String status = load == null ? "정상" : load.status();
            String tone = load == null ? "" : load.tone();
            String line = switch (type) {
                case AI_DEVELOPMENT -> c.getTechnicalDebt() >= 35
                        ? "기술부채 " + c.getTechnicalDebt() + " 누적 — 리팩토링 스프린트 권고 (가동률 " + util + "%)"
                        : c.getModelVersionLabel() + " 벤치마크 " + c.getPrototypeBenchmark() + "점 유지 중 (가동률 " + util + "%)";
                case SALES_MARKETING -> "유료 이용자 " + String.format("%,d명", c.getPaidUsers())
                        + " · 브랜드 " + String.format("%.1f", c.getBrandScore()) + "점 (가동률 " + util + "%)";
                case SERVICE_OPERATIONS -> "안정성 " + c.getProductStability() + " · 보안 " + c.getProductSecurity()
                        + " · " + streakBadge + " (가동률 " + util + "%)";
                case HR_ORGANIZATION -> "전사 인력 " + ctx.departments().stream().mapToInt(CompanyDepartment::getGeneralEmployeeCount).sum()
                        + "명 관리 중 · " + (c.isAutomaticHiringEnabled() ? "자동채용 가동" : "수동 채용") + " (가동률 " + util + "%)";
                case STRATEGY_FINANCE -> "신용등급 " + (ctx.financeView() != null ? ctx.financeView().creditRating() : "A")
                        + (c.getGlobalBranchCount() > 0
                                ? " · 해외거점 " + c.getGlobalBranchCount() + "곳 관리 중 (가동률 " + util + "%)"
                                : " · 본사(서울) 중심 재무 관리 중 (가동률 " + util + "%)");
            };
            reports.add(new DeptOneLiner(type.displayName(), status, tone, line, dept.isAutonomousMode()));
        }

        int currentMonth = Math.max(1, c.getMarketMonthsProcessed());
        boolean canMediate = c.canMediateCrossDeptAt(currentMonth);
        String conflictKey = CompanyDepartmentActionService.resolveMonthlyConflictKey(c, ctx.departments());
        CrossDeptMediation mediation = switch (conflictKey) {
            case "SALES_VS_DEV" -> new CrossDeptMediation(canMediate, "SALES_VS_DEV",
                    "영업마케팅팀 vs AI개발팀 · 대형 고객사 맞춤 기능 일정 충돌",
                    "영업팀은 '이번 달 맞춤 기능을 넣어야 대형 계약을 따온다'고 하고, 개발팀은 '무리하면 기술부채와 장애 위험이 커진다'고 맞서고 있습니다.",
                    List.of(
                            new TalkChoice("FAVOR_SALES", "영업팀 손 들기 (매출·마케팅 우선)", "마케팅 +4.0 · 브랜드 +1.2 · 기술부채 +2"),
                            new TalkChoice("FAVOR_DEV", "개발팀 손 들기 (코드 품질·안정 우선)", "기술부채 -2 · 안정성 +1 · 마케팅 -1.5"),
                            new TalkChoice("MED_BALANCE", "단계적 출시 절충안 지시", "안정/보안/완성도 +1 · 기술부채 -1 · 브랜드 +0.8 · 퇴사위험 -3")
                    ));
            case "DEV_VS_OPS" -> new CrossDeptMediation(canMediate, "DEV_VS_OPS",
                    "AI개발팀 vs 서비스운영팀 · 신규 모델 배포 속도 vs 안정화 공방",
                    "개발팀은 '경쟁사를 앞서려면 새 모델 배포를 서둘러야 한다'고 하고, 운영팀은 '기술부채를 먼저 정리하지 않으면 장애 위험이 치솟는다'고 맞서고 있습니다.",
                    List.of(
                            new TalkChoice("FAVOR_FEATURE", "개발팀 배포 지지 (벤치마크·완성도 우선)", "벤치마크 +4 · 완성도 +2 · 안정성 -1 · 기술부채 +2"),
                            new TalkChoice("FAVOR_STABILITY", "운영팀 안정화 지지 (장애 예방·부채 정리)", "안정성 +2 · 보안성 +1 · 연산효율 +1 · 기술부채 -2"),
                            new TalkChoice("MED_BALANCE", "카나리 점진 배포 절충", "안정/보안/완성도 +1 · 기술부채 -1 · 브랜드 +0.8 · 퇴사위험 -3")
                    ));
            case "SALES_VS_OPS" -> new CrossDeptMediation(canMediate, "SALES_VS_OPS",
                    "영업마케팅팀 vs 서비스운영팀 · 대규모 유입 프로모션 vs 트래픽 보호",
                    "영업팀은 '지금 공격적으로 프로모션을 열어야 점유율을 가져온다'고 하고, 운영팀은 '인프라 여유가 빡빡해 트래픽 급증 시 품질이 흔들린다'고 우려합니다.",
                    List.of(
                            new TalkChoice("FAVOR_PROMO", "영업팀 프로모션 강행 (유입·브랜드 우선)", "마케팅 +3.5 · 브랜드 +1.5 · 안정성/효율 -1"),
                            new TalkChoice("FAVOR_TRAFFIC", "운영팀 트래픽 보호 지지 (품질·효율 우선)", "안정성 +2 · 보안성 +1 · 연산효율 +2 · 마케팅 -1.0"),
                            new TalkChoice("MED_BALANCE", "초대제 순차 유입 절충", "안정/보안/완성도 +1 · 기술부채 -1 · 브랜드 +0.8 · 퇴사위험 -3")
                    ));
            case "OPS_VS_FINANCE" -> new CrossDeptMediation(canMediate, "OPS_VS_FINANCE",
                    "서비스운영팀 vs 전략재무팀 · 서버 예비 용량 투자 공방",
                    "운영팀은 '트래픽 급증 대비 이중화 투자가 시급하다'고 하고, 재무팀은 '영업이익률 방어를 위해 보수적으로 가야 한다'고 주장합니다.",
                    List.of(
                            new TalkChoice("FAVOR_OPS", "운영팀 손 들기 (안정·보안 강화)", "안정성 +2 · 보안성 +1 · 연산효율 +1"),
                            new TalkChoice("FAVOR_FIN", "재무팀 손 들기 (비용 절감·내실)", "연산효율 +3 · 기술부채 -1 · 안정성 -1"),
                            new TalkChoice("MED_BALANCE", "핵심 구간만 선별 보강", "안정/보안/완성도 +1 · 기술부채 -1 · 브랜드 +0.8 · 퇴사위험 -3")
                    ));
            case "HR_VS_FINANCE" -> new CrossDeptMediation(canMediate, "HR_VS_FINANCE",
                    "인사조직팀 vs 전략재무팀 · 핵심인재 복지·보상 투자 공방",
                    "인사팀은 '조직이 커진 만큼 복지와 보상 체계를 보강해야 이탈을 막는다'고 하고, 재무팀은 '고정 인건비 급증을 통제해야 한다'고 맞섭니다.",
                    List.of(
                            new TalkChoice("FAVOR_WELFARE", "인사팀 복지 지지 (이탈 방어·품질)", "전 핵심인재 퇴사위험 -6 · 안정성 +1 · 완성도 +1 · 브랜드 +0.6"),
                            new TalkChoice("FAVOR_BUDGET", "재무팀 비용 통제 지지 (효율·내실)", "연산효율 +2 · 기술부채 -1 · 퇴사위험 +2"),
                            new TalkChoice("MED_BALANCE", "성과 연동 보상 절충", "안정/보안/완성도 +1 · 기술부채 -1 · 브랜드 +0.8 · 퇴사위험 -3")
                    ));
            default -> new CrossDeptMediation(canMediate, "DEV_VS_HR",
                    "AI개발팀 vs 인사조직팀 · 핵심인재 채용 기준 갈등",
                    "개발팀은 '당장 일손이 급하니 빠르게 뽑아달라'고 하고, 인사팀은 '검증 없이 뽑으면 조직 적합도가 떨어져 이탈이 늘어난다'고 합니다.",
                    List.of(
                            new TalkChoice("FAVOR_SPEED", "개발팀 손 들기 (빠른 투입·성과)", "벤치마크 +5 · 완성도 +1 · 퇴사위험 +3"),
                            new TalkChoice("FAVOR_HR", "인사팀 손 들기 (조직문화·이탈 방어)", "전 핵심인재 퇴사위험 -7 · 안정성 +1"),
                            new TalkChoice("MED_BALANCE", "온보딩 멘토링 병행 절충", "안정/보안/완성도 +1 · 기술부채 -1 · 브랜드 +0.8 · 퇴사위험 -3")
                    ));
        };

        return new BoardDigestView(streak, streakBadge, c.getLastBoardDigest(), reports, mediation);
    }

    private List<SecretaryBubble> executiveBubbles(Context ctx) {
        List<SecretaryBubble> list = new ArrayList<>();
        PlayerCompany c = ctx.company();
        int seed = Math.abs(ctx.elapsedDays() + c.getMarketMonthsProcessed() * 7);
        OwnedSecretary sec = ctx.secretariesByKey() == null ? null : ctx.secretariesByKey().get("secretary-6");
        int trust = sec == null ? 50 : sec.getCompanyTrust();

        // 1) 최우선 능동 제안
        if (c.isOperationsSuspended()) {
            list.add(new SecretaryBubble("긴급 브리핑", "danger",
                    "대표님, 현재 법인 운영이 중단된 상태예요. 미지급 정산금부터 해소해야 전 부서가 다시 힘차게 움직일 수 있어요.",
                    "자금 현황 확인", "finance", "nav"));
        } else if (CompanyGuidance.capacityTight(ctx.cloudUtilizationPercent())) {
            list.add(capacityBubble(ctx));
        } else if (ctx.hasActiveDilemma()) {
            list.add(new SecretaryBubble("결재 대기", "warn",
                    "대표님, 책상 위에 긴급 경영 결재 안건이 올라와 있어요. 기한을 넘기기 전에 방향을 정해주셔야 각 부서가 움직여요.",
                    "결재 안건 열기", "dilemma", "dilemma"));
        } else if (ctx.agmSchedule() != null && ctx.agmSchedule().windowOpen()) {
            String agendaHint = c.getAgmSubmittedAgenda() == null
                    ? "아직 대표이사 상정 안건이 비어 있어요. 주주 제안만 표결할지, 직접 안건을 올릴지 결정해 주세요."
                    : "미리 올려두신 이사회 안건이 주총 테이블에 올라가 있어요. 이제 개회하실까요?";
            list.add(new SecretaryBubble("주총 개회 시즌", "good",
                    "대표님, 설립 기념 정기 주주총회 개회 기간이에요! " + agendaHint,
                    "주총 준비로 이동", "finance", "nav"));
        } else if (ctx.agmSchedule() != null && ctx.agmSchedule().upcomingWithin60Days()) {
            list.add(new SecretaryBubble("주총 D-" + ctx.agmSchedule().daysUntilOpen(), "warn",
                    "대표님, 정기 주주총회까지 " + ctx.agmSchedule().daysUntilOpen() + "일 남았어요. 전략재무팀에서 대표이사 상정 안건을 미리 올려두시면 총회 주도권을 잡기 좋아요.",
                    "안건 상정하러 가기", "finance", "nav"));
        } else {
            var overloaded = highestOverloadedDepartment(ctx);
            var riskyCore = highestRiskCoreEmployee(ctx);
            if (overloaded != null && overloaded.getValue().utilizationPercent() >= 105.0) {
                String deptName = overloaded.getKey().displayName();
                int util = (int) Math.round(overloaded.getValue().utilizationPercent());
                list.add(new SecretaryBubble("과부하 경보", "warn",
                        "대표님, " + deptName + " 가동률이 " + util + "%까지 치솟았어요. 인력을 보강하거나 HR 전배로 숨통을 틔워주는 게 좋겠어요.",
                        deptName + " 확인", departmentKey(overloaded.getKey()), "nav"));
            } else if (riskyCore != null && riskyCore.getResignationRisk() >= 60) {
                list.add(new SecretaryBubble("핵심인재 주의", "warn",
                        "대표님, " + riskyCore.getName() + " 님(퇴사위험 " + riskyCore.getResignationRisk() + ") 표정이 요즘 많이 어두워요. 1:1 면담으로 직접 이야기를 들어보시는 건 어떨까요?",
                        "부서로 이동", departmentKey(riskyCore.getDepartmentType()), "nav"));
            } else {
                list.add(new SecretaryBubble("총괄 브리핑", "good",
                        pick(seed, List.of(
                                "대표님, 전 부서 가동률이 안정권이에요. 지금이 해외 거점이나 차세대 모델에 힘을 실을 적기예요.",
                                "대표님, 오늘도 회사 분위기가 아주 좋아요. " + c.getServiceName() + "의 다음 분기 도약을 같이 그려보시죠.",
                                "대표님, 큰 불은 다 꺼졌어요. '자금·손익' 탭에서 비용 비중을 보시며 다음 투자처를 골라보실까요?",
                                "대표님, 부서별 '자율 운영'을 켜두시면 매달 각 부서가 알아서 필요한 업무를 챙기고 제게 보고서를 올려요."
                        )),
                        "자금·손익 보기", "executive-office", "nav"));
            }
        }

        // 2) 전략·주총 기조·신뢰도 파트너 멘트
        int trustBonus = CompanySecretaryService.trustBonusPercent(sec);
        if (trustBonus > 0) {
            list.add(new SecretaryBubble("신뢰 파트너 (효율+" + trustBonus + "%)", "good",
                    pick(seed + 2, List.of(
                            "대표님과 호흡이 완벽해서 전사 효율에 신뢰 보너스 +" + trustBonus + "%가 붙고 있어요! 급한 안건이 생기면 제가 먼저 정리해서 올려드릴게요.",
                            "대표님, 저를 믿고 맡겨주시는 만큼 각 부서 비서들도 훨씬 능동적으로 움직이고 있어요. 신뢰 보너스 +" + trustBonus + "%, 확실히 체감되시죠?",
                            "신뢰가 쌓일수록 조직의 속도가 달라진다는 걸 매일 체감해요. " + c.getCompanyName() + "의 전성기는 이제 시작이에요."
                    )),
                    null, null, "none"));
        } else if (c.getActiveAgmMandate() != null) {
            list.add(new SecretaryBubble("주총 기조", "good",
                    "지난 주주총회에서 채택된 [" + c.getActiveAgmMandateLabel() + "] 기조에 맞춰 각 부서 보고 라인을 정렬해 두었어요.",
                    null, null, "none"));
        } else if (!"UNDECIDED".equals(c.getStrategicPositioning())) {
            list.add(new SecretaryBubble("전략 코멘트", "good",
                    "현재 [" + c.getStrategicPositioningLabel() + "] 노선을 밟고 계시죠. 경쟁사 동향을 매일 아침 정리해 올려드리고 있어요.",
                    null, null, "none"));
        } else {
            list.add(new SecretaryBubble("전략 제안", "muted",
                    "대표님, 아직 회사의 공식 전략 노선이 미지정 상태예요. '전략·거점' 탭에서 초격차·대중 플랫폼·엔터프라이즈 중 한 축을 정해보시죠.",
                    null, null, "none"));
        }

        // 3) 경영 현장 스케치
        String branchSketch = c.getGlobalBranchCount() > 0
                ? "해외 거점이 " + c.getGlobalBranchCount() + "곳으로 늘어나 시차 때문에 바빠졌지만, 글로벌 기업이 되어가는 기분이 참 뿌듯해요."
                : "언젠가 첫 해외 거점을 세우고 글로벌 시장에 진출할 날을 상상하면, 벌써부터 가슴이 뛰어요.";
        String streakSketch = c.getIncidentFreeStreak() > 0
                ? "운영팀이 현재 무사고 " + c.getIncidentFreeStreak() + "개월을 지키고 있어요. 조용히 뒤에서 애쓰는 팀원들에게 가끔 격려 한마디 건네주시면 좋아할 거예요."
                : "운영팀이 오늘도 장애 없는 서비스를 만들기 위해 24시간 관제 중이에요. 조용히 뒤에서 애쓰는 팀원들에게 가끔 격려 한마디 건네주시면 좋아할 거예요.";
        list.add(new SecretaryBubble("비서실 스케치", "muted",
                pick(seed + 5, List.of(
                        "방금 로비를 지나는데 신입사원들이 " + c.getServiceName() + " 데모를 보며 눈을 반짝이더라고요. 회사에 활기가 넘쳐요.",
                        branchSketch,
                        streakSketch,
                        "대표님, 핵심인재가 5등급에 리더십 40을 넘기면 팀장으로 임명해 지휘 방침까지 내릴 수 있어요. 인재 육성이 곧 회사의 체력이죠.",
                        "부동산이랑 주식까지 함께 보시느라 바쁘실 텐데, 회사 쪽 급한 불은 제가 먼저 말풍선으로 띄워드릴게요."
                )),
                null, null, "none"));

        // 4) 총괄비서 일상·사택 특전 대화 (풍부한 풀)
        List<String> casual = new ArrayList<>(List.of(
                "대표님, 커피 한 잔 내려왔어요. 숫자만 보시다 보면 지치니까 가끔은 연혁 탭에서 우리가 걸어온 길도 한 번 돌아보세요.",
                "처음 창업 멤버 몇 명으로 시작하던 날이 엊그제 같은데, 벌써 " + c.getCompanyName() + subjectParticle(c.getCompanyName()) + " 이렇게 컸네요. 늘 든든해요, 대표님.",
                "다른 부서 비서들도 대표님 결재 속도가 빨라서 일할 맛이 난다고 하더군요. 오늘도 제가 꼼꼼히 챙길게요.",
                "오늘은 창밖 날씨가 유난히 맑네요. 대표님, 잠시 기지개 한 번 켜시고 다음 분기 전략을 함께 살펴보실까요?",
                "가끔은 매출 그래프보다 '우리가 어떤 회사를 만들고 싶은가'를 떠올릴 때가 제일 설레요. 대표님과 함께라서 더 그래요.",
                "비서실 회의에서 '우리 대표님은 위기 때 더 침착하다'는 얘기가 나왔어요. 저도 그 침착함을 닮으려고 노력 중이에요.",
                "점심 메뉴는 골라두셨나요? 오후에 각 부서 보고가 줄줄이 있으니 든든하게 챙겨 드셔야 해요, 대표님!"
        ));
        if (ctx.chiefResidenceBonus()) {
            casual.add("서울 사택 배려 덕분에 출퇴근 시간이 확 줄어서 컨디션이 최고예요! 전사 효율 +5% 보너스, 확실히 보답할게요.");
            casual.add("사택에서 아침에 10분 더 여유롭게 커피를 마시고 출근하니 하루 일정 정리가 훨씬 깔끔해졌어요. 감사해요, 대표님!");
        }
        list.add(new SecretaryBubble("총괄 티타임", "muted", pick(seed + 11, casual), null, null, "none"));
        return list;
    }

    private static String subjectParticle(String text) {
        if (text == null || text.isBlank()) {
            return "가";
        }
        char last = text.trim().charAt(text.trim().length() - 1);
        if (last >= '가' && last <= '힣') {
            return (last - '가') % 28 != 0 ? "이" : "가";
        }
        return "가";
    }

    private List<SecretaryBubble> developmentBubbles(Context ctx) {
        List<SecretaryBubble> list = new ArrayList<>();
        PlayerCompany c = ctx.company();
        int seed = Math.abs(ctx.elapsedDays() + 17);
        var load = ctx.loads().get(CompanyDepartmentType.AI_DEVELOPMENT);

        if ("FAVOR_SALES".equals(c.getLastMediationChoice())) {
            list.add(new SecretaryBubble("경영회의 후속", "warn",
                    "대표님, 지난 회의에서 영업팀 일정을 우선하시느라 개발팀 코드 부채가 조금 쌓였어요. 이번 달엔 제가 먼저 리팩토링 일정을 챙겨둘까요?",
                    "핵심제품 보기", "core-product", "nav"));
        } else if ("FAVOR_DEV".equals(c.getLastMediationChoice()) || "FAVOR_SPEED".equals(c.getLastMediationChoice())) {
            list.add(new SecretaryBubble("경영회의 후속", "good",
                    "대표님! 지난 경영회의에서 개발팀 손을 들어주신 덕분에 연구실 사기가 하늘을 찌르고 있습니다. 기대에 걸맞은 결과로 보답할게요!",
                    "핵심제품 보기", "core-product", "nav"));
        }

        if (c.getTechnicalDebt() >= 35) {
            list.add(new SecretaryBubble("기술부채 경보", "warn",
                    "대표님, 코드베이스 기술부채가 " + c.getTechnicalDebt() + "까지 쌓였습니다! 이대로 신기능만 얹으면 장애가 터질 수 있어요. 리팩토링 스프린트 한 번 돌릴까요?",
                    "핵심제품 보기", "core-product", "nav"));
        } else if (load != null && load.utilizationPercent() >= 105.0) {
            list.add(new SecretaryBubble("개발팀 과부하", "warn",
                    "대표님, 개발팀 가동률이 " + Math.round(load.utilizationPercent()) + "%예요. 야근이 길어지면 핵심 개발자 퇴사위험도 올라가니 증원을 검토해 주세요!",
                    "인력 보강", "development", "nav"));
        } else {
            list.add(new SecretaryBubble("R&D 브리핑", "good",
                    pick(seed, List.of(
                            "대표님, " + c.getModelVersionLabel() + " 벤치마크가 " + c.getPrototypeBenchmark() + "점을 기록 중입니다! 다음 세대 아키텍처 실험도 준비돼 있어요.",
                            "대표님, 개발팀 컨디션이 아주 좋습니다. 팀장 지휘 방침을 '속도 우선'이나 '품질 우선'으로 맞춰보시는 것도 재밌을 거예요!",
                            "대표님, 최근 추론 최적화 아이디어가 여럿 올라왔습니다. 부서 고유 월간 업무로 연산효율을 한 번 확 끌어올려 볼까요?",
                            "대표님, 개발팀 '자율 운영'을 켜두시면 기술부채와 벤치마크를 보고 저희가 알아서 리팩토링과 최적화를 조율하겠습니다!"
                    )),
                    "핵심제품 이동", "core-product", "nav"));
        }

        list.add(new SecretaryBubble("개발실 현장", "muted",
                pick(seed + 5, List.of(
                        "방금 연구실에서 '이번 모델 응답 속도가 체감될 정도로 빨라졌다'며 환호성이 터졌어요. 역시 엔지니어들은 벤치마크 오를 때 제일 행복해하네요.",
                        "개발팀 화이트보드에 새 논문 수식이 빼곡합니다. 대표님이 R&D 예산 밀어주신 보람이 확실히 느껴져요!",
                        "가끔 영업팀에서 무리한 기능 일정을 물어오기도 하지만, 그래도 우리 제품이 잘 팔린다니 개발자들도 내심 뿌듯해합니다.",
                        "대표님, 기술부채는 낮을수록 다음 모델 개발 속도가 빨라집니다. 제가 매달 코드 건강도 체크해 드릴게요.",
                        "어젯밤 GPU 클러스터 학습 로그가 깔끔하게 수렴해서 연구원들이 다 같이 박수 쳤습니다! 다음 버전 기대하셔도 좋아요.",
                        "경쟁사 프론티어AI가 새 벤치마크를 발표했지만, 우리 팀도 절대 뒤처지지 않는 아키텍처를 준비 중입니다!"
                )),
                null, null, "none"));

        list.add(new SecretaryBubble("개발 비서 메모", "muted",
                pick(seed + 13, List.of(
                        "엔지니어들은 복잡한 정치보다 '멋진 기술 문제를 풀 때' 눈이 반짝입니다. 대표님이 기술 노선을 명확히 잡아주셔서 다들 신났어요.",
                        "개발팀 휴게실에 원두 머신을 좋은 걸로 바꿨더니 커밋 수가 늘어난 기분이에요… 농담이지만 분위기가 참 좋습니다!",
                        "핵심 연구원 한 분의 능력치가 부서 전문성과 처리능력을 확 끌어올립니다. 연수 보내주시면 눈에 띄게 성장해요.",
                        "코드 리뷰 문화가 자리 잡으면서 장애 발생률도 조금씩 낮아지고 있습니다. 보이지 않는 곳에서 체력이 쌓이고 있어요."
                )),
                null, null, "none"));
        return list;
    }

    private List<SecretaryBubble> salesBubbles(Context ctx) {
        List<SecretaryBubble> list = new ArrayList<>();
        PlayerCompany c = ctx.company();
        int seed = Math.abs(ctx.elapsedDays() + 29);
        var load = ctx.loads().get(CompanyDepartmentType.SALES_MARKETING);

        if ("FAVOR_SALES".equals(c.getLastMediationChoice())) {
            list.add(new SecretaryBubble("경영회의 후속", "good",
                    "대표님! 지난 회의에서 영업팀 손을 들어주신 덕분에 대형 고객사 미팅 분위기가 완전히 살아났습니다! 바로 수주로 연결할게요!",
                    "고객계약 보기", "contracts", "nav"));
        } else if ("FAVOR_DEV".equals(c.getLastMediationChoice())) {
            list.add(new SecretaryBubble("경영회의 후속", "muted",
                    "대표님, 지난번 개발팀 품질을 우선하신 덕분에 제품 안정성이 좋아져서 고객 설득이 오히려 수월해졌어요. 다음엔 영업에도 힘 실어주세요!",
                    "고객계약 보기", "contracts", "nav"));
        }

        if (CompanyGuidance.capacityTight(ctx.cloudUtilizationPercent())) {
            list.add(capacityBubble(ctx));
        } else if (load != null && load.utilizationPercent() >= 105.0) {
            list.add(new SecretaryBubble("영업 과부하", "warn",
                    "대표님! 문의가 폭주해서 영업마케팅팀 가동률이 " + Math.round(load.utilizationPercent()) + "%를 넘겼습니다! 인력만 조금 더 붙여주시면 계약을 훨씬 더 따올 수 있어요!",
                    "영업팀 인력 확인", "sales", "nav"));
        } else if (c.getBrandScore() < 40.0) {
            list.add(new SecretaryBubble("브랜드 제안", "warn",
                    "대표님, 현재 브랜드 점수가 " + String.format("%.1f", c.getBrandScore()) + "점이라 대기업 영업에서 살짝 밀리고 있어요. 브랜드 캠페인이나 공격적 가격 전략을 써보실래요?",
                    "시장·가격 확인", "core-product", "nav"));
        } else {
            list.add(new SecretaryBubble("세일즈 속보", "good",
                    pick(seed, List.of(
                            "대표님! 유료 이용자 반응이 뜨겁습니다. 지금 단기 사업이나 기업 고객 계약을 추가로 걸어두면 현금흐름이 확 탄탄해질 거예요!",
                            "대표님, 현재 가격 전략(" + c.getPricingStrategyLabel() + ")에 맞춰 마케팅 메시지를 최적화해 두었습니다.",
                            "대표님, 해외 거점을 늘리면 글로벌 B2B 파이프라인도 함께 열립니다. 영업팀은 언제든 출격 준비 완료입니다!",
                            "대표님, 시장 점유율 그래프가 우상향할 때마다 영업팀 단체 채팅방이 축제가 됩니다. 이 기세 그대로 밀어붙이죠!"
                    )),
                    "고객계약 보기", "contracts", "nav"));
        }

        list.add(new SecretaryBubble("현장 분위기", "muted",
                pick(seed + 7, List.of(
                        "오늘 대형 고객사 미팅에서 " + c.getServiceName() + " 데모를 시연했는데, 담당자분이 눈을 못 떼시더라고요!",
                        "마케팅팀이 SNS 바이럴 카피를 세 버전이나 뽑아왔습니다. 브랜드 점수가 오를수록 영업팀 어깨도 으쓱해져요.",
                        "경쟁사들이 할인 공세를 펼치고 있지만, 우리 제품 완성도와 신뢰도로 정면 승부할 수 있습니다, 대표님!",
                        "단기 사업으로 당장 현금을 당겨올지, 장기 구독자 기반을 키울지—대표님 감각을 믿고 그대로 밀겠습니다!",
                        "방금 B2B 고객사 한 곳에서 '경쟁사보다 응답 품질이 훨씬 안정적'이라는 피드백을 보내왔습니다. 개발·운영팀에도 전해줬어요!",
                        "영업팀 화이트보드에 이번 분기 목표 숫자가 큼직하게 적혀 있습니다. 달성하면 회식 한 번 쏘셔야 해요, 대표님!"
                )),
                null, null, "none"));

        list.add(new SecretaryBubble("세일즈 메모", "muted",
                pick(seed + 19, List.of(
                        "고객은 스펙 표보다 '내 업무가 얼마나 편해지는지'에 지갑을 엽니다. 그래서 요즘 체험 사례 영상을 열심히 만들고 있어요.",
                        "브랜드 점수가 높아지면 같은 마케팅비를 써도 유료 전환율이 눈에 띄게 달라집니다. 꾸준한 신뢰가 최고의 영업 무기죠!",
                        "가끔 개발팀과 일정 때문에 투닥거리지만, 결국 다 우리 회사가 잘되길 바라는 마음이라 금방 웃으며 화해합니다.",
                        "대표님, 신규 고객 확보도 중요하지만 기존 고객 해지율을 낮추는 게 진짜 돈이 됩니다. CS 피드백도 놓치지 않을게요."
                )),
                null, null, "none"));
        return list;
    }

    private List<SecretaryBubble> operationsBubbles(Context ctx) {
        List<SecretaryBubble> list = new ArrayList<>();
        PlayerCompany c = ctx.company();
        int seed = Math.abs(ctx.elapsedDays() + 41);
        var load = ctx.loads().get(CompanyDepartmentType.SERVICE_OPERATIONS);
        int streak = c.getIncidentFreeStreak();

        if ("FAVOR_OPS".equals(c.getLastMediationChoice())) {
            list.add(new SecretaryBubble("경영회의 후속", "good",
                    "대표님! 지난 회의에서 운영팀 인프라 보강을 지지해 주셔서 든든합니다. 무사고 기록을 끝까지 지켜내겠습니다!",
                    "연산 인프라 이동", "compute", "nav"));
        } else if ("FAVOR_FIN".equals(c.getLastMediationChoice())) {
            list.add(new SecretaryBubble("경영회의 후속", "warn",
                    "대표님, 지난번 비용 절감 기조에 맞춰 보수적으로 운영 중입니다만, 트래픽이 더 늘어나면 예비 용량 증설을 꼭 검토해 주세요.",
                    "연산 인프라 이동", "compute", "nav"));
        }

        if (CompanyGuidance.capacityTight(ctx.cloudUtilizationPercent())) {
            list.add(capacityBubble(ctx));
        } else if (load != null && load.utilizationPercent() >= 105.0) {
            list.add(new SecretaryBubble("관제실 경보", "danger",
                    "대표님, 서비스운영팀 가동률이 " + Math.round(load.utilizationPercent()) + "%입니다. 트래픽 피크 때 장애가 나면 무사고 기록과 유료 이용자가 동시에 흔들립니다!",
                    "운영팀 인력 확인", "operations", "nav"));
        } else if (c.getProductStability() < 65) {
            list.add(new SecretaryBubble("안정성 주의", "warn",
                    "대표님, 서비스 안정성이 " + c.getProductStability() + "점으로 다소 불안합니다. 운영팀 월간 점검이나 클라우드 여유 용량을 확보해 두는 편이 안전합니다.",
                    "연산 인프라 확인", "compute", "nav"));
        } else if (streak >= 3) {
            list.add(new SecretaryBubble("무사고 " + streak + "개월!", "good",
                    "대표님, 우리 서비스운영팀이 무사고 " + streak + "개월 연속 기록을 이어가고 있습니다! 팀원들 자부심이 하늘을 찌르고 있어요.",
                    "연산 인프라 이동", "compute", "nav"));
        } else {
            list.add(new SecretaryBubble("관제 보고", "good",
                    pick(seed, List.of(
                            "대표님, 서버 가동 상태와 응답 지연 모두 정상 녹색불입니다. 클라우드 요금제와 예비 용량도 여유롭게 감시 중입니다.",
                            "대표님, 서비스 안정성 " + c.getProductStability() + "점, 보안성 " + c.getProductSecurity() + "점으로 탄탄합니다. 대규모 트래픽이 와도 버틸 준비가 되어 있습니다.",
                            "대표님, 이용자가 늘어나는 속도를 보면 다음 클라우드 플랜 전환 시점도 미리 가늠해 두시는 게 좋겠습니다."
                    )),
                    "연산 인프라 이동", "compute", "nav"));
        }

        list.add(new SecretaryBubble("운영팀 현장", "muted",
                pick(seed + 11, List.of(
                        "야간 관제 교대 근무가 조용히 지나가는 날이 제일 반갑습니다. 무사고 기록을 계속 이어가겠습니다, 대표님.",
                        "운영팀은 눈에 잘 안 띄지만, 장애 한 번 막아낼 때마다 회사의 신뢰를 지켜내고 있다는 자부심이 큽니다.",
                        "자동 장애 복구 스크립트를 한 단계 더 다듬어 두었습니다. 트래픽 급증에도 흔들리지 않게 지키겠습니다.",
                        "영업팀이 이용자를 많이 데려올수록 저희 서버 랙도 바빠지지만, 기분 좋은 비명이라고 생각하고 있습니다.",
                        "보안 패치와 침투 테스트를 정기적으로 돌리고 있습니다. 엔터프라이즈 고객들은 결국 '믿을 수 있는 인프라'를 고르니까요.",
                        "예비 연산 용량을 확보해 두면 갑작스러운 바이럴 트래픽이 터져도 여유롭게 받아낼 수 있습니다."
                )),
                null, null, "none"));

        list.add(new SecretaryBubble("관제실 메모", "muted",
                pick(seed + 23, List.of(
                        "관제실 모니터가 전부 초록색일 때 마시는 야식 라면이 제일 맛있다고 팀원들이 그러네요. 오늘도 평온합니다!",
                        "장애는 '설마' 하는 순간에 찾아옵니다. 그래서 저희는 평소보다 한 박자 먼저 점검하고 대비합니다.",
                        "팀장님이 '품질·안정 우선'으로 지휘하시면 매달 서비스 안정성이 조금씩 더 단단해집니다. 든든하죠!"
                )),
                null, null, "none"));
        return list;
    }

    private List<SecretaryBubble> hrBubbles(Context ctx) {
        List<SecretaryBubble> list = new ArrayList<>();
        int seed = Math.abs(ctx.elapsedDays() + 53);
        var riskyCore = highestRiskCoreEmployee(ctx);
        var overloaded = highestOverloadedDepartment(ctx);
        var underloaded = lowestUtilizedDepartment(ctx);

        if ("FAVOR_HR".equals(ctx.company().getLastMediationChoice())) {
            list.add(new SecretaryBubble("경영회의 후속", "good",
                    "대표님, 지난 회의에서 조직문화와 이탈 방어를 우선해 주셔서 핵심인재들 표정이 눈에 띄게 밝아졌습니다!",
                    null, null, "none"));
        } else if ("FAVOR_SPEED".equals(ctx.company().getLastMediationChoice())) {
            list.add(new SecretaryBubble("경영회의 후속", "warn",
                    "대표님, 빠른 투입을 택하신 만큼 신규 입사자 적응과 기존 핵심인재 피로도를 제가 더 꼼꼼히 챙기겠습니다.",
                    null, null, "none"));
        }

        if (riskyCore != null && riskyCore.getResignationRisk() >= 55) {
            list.add(new SecretaryBubble("이직 경보", "danger",
                    "대표님, " + riskyCore.getName() + " 님의 퇴사위험이 " + riskyCore.getResignationRisk() + "까지 올라갔습니다. 1:1 면담으로 마음을 잡거나 잔류 조건을 제시해 주세요!",
                    riskyCore.getDepartmentType().displayName() + " 이동", departmentKey(riskyCore.getDepartmentType()), "nav"));
        } else if (overloaded != null && underloaded != null
                && overloaded.getValue().utilizationPercent() >= 100.0
                && underloaded.getValue().utilizationPercent() < 75.0
                && !overloaded.getKey().equals(underloaded.getKey())) {
            list.add(new SecretaryBubble("전배 제안", "good",
                    "대표님, " + underloaded.getKey().displayName() + "은 여유가 있고 " + overloaded.getKey().displayName()
                            + "은 바쁩니다. 신규 채용 수수료 없이 '부서 간 인력 전배'로 바로 균형을 맞춰보실래요?",
                    null, null, "none"));
        } else {
            list.add(new SecretaryBubble("인사 브리핑", "good",
                    pick(seed, List.of(
                            "대표님, 자동채용을 켜두시면 가동률 105%가 넘는 과부하 부서는 제가 알아서 정원까지 챙겨 채워드릴게요!",
                            "대표님, 인력이 과잉인 부서가 있다면 희망퇴직으로 고정 인건비를 정리해 숨통을 틔울 수도 있습니다.",
                            "대표님, 핵심인재들의 신뢰도와 퇴사위험을 매달 추적 중입니다. 2개월마다 1:1 면담을 챙겨주시면 이탈률이 확 줄어듭니다.",
                            "대표님, 전사 인원이 100명을 넘어가면 HR 업무도 본격적으로 바빠집니다. 미리 인사팀 체력을 키워두면 좋아요."
                    )),
                    null, null, "none"));
        }

        list.add(new SecretaryBubble("HR 라운지", "muted",
                pick(seed + 13, List.of(
                        "신입사원 온보딩 설문에서 '대표님이 직접 챙겨주는 회사라 좋다'는 피드백이 많았어요. 조직문화가 참 건강합니다!",
                        "핵심인재 한 분을 놓치면 다시 뽑고 적응시키는 데 몇 달이 걸립니다. 퇴사 예고가 뜨기 전에 미리 면담으로 관리하는 게 최고예요.",
                        "조직관리 시스템을 올리면 관리 한도와 월 채용 여력이 확 넓어집니다. 회사가 커질수록 인사 인프라 투자가 빛을 발합니다.",
                        "각 부서 팀장님들께 지휘 방침을 명확히 내려주시면 팀원들의 업무 만족도도 훨씬 높아집니다, 대표님.",
                        "직원들은 급여만큼이나 '내 일이 인정받고 있는지'를 중요하게 봅니다. 1:1 면담에서 공감 한마디가 정말 큰 힘이 돼요.",
                        "희망퇴직은 아픈 결정이지만, 적자 위기 때 회사를 살리기 위해 꼭 필요한 카드이기도 합니다. 제가 매끄럽게 챙기겠습니다."
                )),
                null, null, "none"));
        return list;
    }

    private List<SecretaryBubble> financeBubbles(Context ctx) {
        List<SecretaryBubble> list = new ArrayList<>();
        int seed = Math.abs(ctx.elapsedDays() + 67);
        var fv = ctx.financeView();

        if (ctx.agmSchedule() != null && ctx.agmSchedule().windowOpen()) {
            list.add(new SecretaryBubble("주총 개회 가능", "good",
                    "대표님, 정기 주주총회 개회 창이 열렸습니다! 대표이사 안건을 상정해 두셨다면 주주 제안 안건들과 함께 최종 표결에 부치실 수 있습니다.",
                    null, null, "none"));
        } else if (fv != null && fv.bonds().stream().anyMatch(CompanyFinanceService.BondView::refinanceable)) {
            list.add(new SecretaryBubble("차환 기회!", "good",
                    "대표님, 회사 신용등급이 개선되어 기존 회사채를 더 낮은 금리로 차환(리파이낸싱)할 수 있습니다! 월 이자 부담을 바로 줄여보시죠.",
                    null, null, "none"));
        } else if (fv != null && fv.dividendPending()) {
            list.add(new SecretaryBubble("배당 결재", "warn",
                    "대표님, 직전 분기 실적이 확정되어 배당 성향 결정을 기다리고 있습니다. 주주 환원과 현금 유보 사이에서 균형을 잡아주세요.",
                    null, null, "none"));
        } else {
            String rating = fv != null ? fv.creditRating() : "A";
            list.add(new SecretaryBubble("재무 브리핑", "good",
                    pick(seed, List.of(
                            "대표님, 현재 기업 신용등급은 [" + rating + "]입니다. 흑자와 현금 런웨이를 탄탄히 유지하면 회사채 조달 금리가 더 유리해집니다.",
                            "대표님, 법인 현금과 부채 비율을 매일 모니터링 중입니다. 필요할 땐 12/24/36개월 만기 회사채나 50% 부분 조기상환을 유연하게 활용해 보세요.",
                            "대표님, 전략재무팀 전문성이 높아질수록 다음 달 실적 전망 오차가 줄어들고 법인세 절감 효과도 커집니다.",
                            "대표님, 대표실 '자금·손익' 탭에 월간 매출·비용 비중·최근 원장 내역을 깔끔하게 정리해 두었습니다. 수시로 확인해 보세요!"
                    )),
                    "자금·손익 보기", "executive-office", "nav"));
        }

        list.add(new SecretaryBubble("CFO 메모", "muted",
                pick(seed + 19, List.of(
                        "숫자는 거짓말을 하지 않습니다. 매출 성장도 중요하지만 현금흐름과 이자 보상 배율을 함께 챙기는 게 진짜 일류 경영이죠.",
                        "상장 후에는 어닝콜 가이던스와 주주총회 운영 방향성이 주가에 직접 반영됩니다. 시장과의 신뢰를 차곡차곡 쌓아가시죠.",
                        "회사채를 무조건 피할 필요는 없어요. 신용등급이 높을 때 저금리로 조달해 R&D나 해외 거점에 투자하면 훌륭한 레버리지가 됩니다.",
                        "분기 보고서가 나올 때마다 제가 손익 분해표를 정리해 두고 있으니, 적자 원인이 보이면 바로 짚어드리겠습니다, 대표님.",
                        "주주총회에 대표이사 안건을 먼저 올려두면 이사회가 주도권을 쥐고 있다는 신호를 시장에 줄 수 있습니다.",
                        "자사주 매입·소각은 주가 방어뿐 아니라 대표님 지분율 강화에도 효과적입니다. 현금 여유가 있을 때 검토해 보세요."
                )),
                null, null, "none"));
        return list;
    }

    private Map.Entry<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> highestOverloadedDepartment(Context ctx) {
        if (ctx.loads() == null || ctx.loads().isEmpty()) return null;
        return ctx.loads().entrySet().stream()
                .max(Comparator.comparingDouble(e -> e.getValue().utilizationPercent()))
                .orElse(null);
    }

    private Map.Entry<CompanyDepartmentType, CompanyWorkforceService.DepartmentLoad> lowestUtilizedDepartment(Context ctx) {
        if (ctx.loads() == null || ctx.loads().isEmpty()) return null;
        return ctx.loads().entrySet().stream()
                .min(Comparator.comparingDouble(e -> e.getValue().utilizationPercent()))
                .orElse(null);
    }

    private CompanyCoreEmployee highestRiskCoreEmployee(Context ctx) {
        if (ctx.coreEmployees() == null || ctx.coreEmployees().isEmpty()) return null;
        return ctx.coreEmployees().stream()
                .filter(CompanyCoreEmployee::isActive)
                .max(Comparator.comparingInt(CompanyCoreEmployee::getResignationRisk))
                .orElse(null);
    }

    private String departmentKey(CompanyDepartmentType type) {
        return switch (type) {
            case AI_DEVELOPMENT -> "development";
            case SALES_MARKETING -> "sales";
            case SERVICE_OPERATIONS -> "operations";
            case HR_ORGANIZATION -> "hr";
            case STRATEGY_FINANCE -> "finance";
        };
    }

    private String pick(int seed, List<String> pool) {
        if (pool == null || pool.isEmpty()) return "";
        return pool.get(Math.floorMod(seed, pool.size()));
    }
}
