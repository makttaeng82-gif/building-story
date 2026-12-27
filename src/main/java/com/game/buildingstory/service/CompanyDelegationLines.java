package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.domain.PlayerCompany;

import java.util.List;
import java.util.Map;

/**
 * 비서에게 맡기기 탭 전용:
 * 1) 짧고 쉬운 업무 이름 (결과 카드 · 다음 달 할 일 공통)
 * 2) 부서별 담당 비서의 상황별 한마디 (다섯 비서 말투 구분, 같은 달에는 새로고침해도 동일)
 */
public final class CompanyDelegationLines {

    public enum SpeechSituation {
        PRIORITIZED,
        UNPAID,
        MANUAL,
        CASH_SHORT,
        MAXED,
        URGENT,
        WAITING
    }

    private static final Map<String, String> SHORT_BY_KEY = Map.ofEntries(
            Map.entry("DEV_TECH_DEBT_SPRINT", "기술부채 정리"),
            Map.entry("DEV_MODEL_HACKATHON", "모델 성능 개선"),
            Map.entry("OPS_CHAOS_DRILL", "장애 훈련·보안 점검"),
            Map.entry("OPS_INFERENCE_TUNING", "처리 속도 최적화"),
            Map.entry("SALES_BRAND_CAMPAIGN", "브랜드 홍보"),
            Map.entry("SALES_CONVERSION_DRIVE", "유료 이용자 확대"),
            Map.entry("SALES_COMPETITOR_SWITCH", "경쟁사 고객 유치"),
            Map.entry("HR_SKILL_WORKSHOP", "직원 역량 교육"),
            Map.entry("HR_RETENTION_PROGRAM", "핵심인재 유지"),
            Map.entry("FINANCE_COST_AUDIT", "비용·인프라 점검"),
            Map.entry("FINANCE_IR_BRIEFING", "시장 신뢰 브리핑")
    );

    private static final Map<String, String> SHORT_BY_FULL_TITLE = Map.ofEntries(
            Map.entry("기술부채 집중 리팩토링 스프린트", "기술부채 정리"),
            Map.entry("사내 AI 모델 성능 해커톤", "모델 성능 개선"),
            Map.entry("무중단 장애 모의훈련·보안 점검", "장애 훈련·보안 점검"),
            Map.entry("추론 파이프라인·캐시 최적화", "처리 속도 최적화"),
            Map.entry("대규모 브랜드 캠페인", "브랜드 홍보"),
            Map.entry("유료전환 집중 프로모션", "유료 이용자 확대"),
            Map.entry("경쟁사 이탈 고객 스위칭 프로모션", "경쟁사 고객 유치"),
            Map.entry("전사 역량 강화 워크숍", "직원 역량 교육"),
            Map.entry("핵심인재 처우·문화 리프레시", "핵심인재 유지"),
            Map.entry("전사 비용·인프라 효율 감사", "비용·인프라 점검"),
            Map.entry("상장사 IR·실적 가이던스 브리핑", "시장 신뢰 브리핑"),
            Map.entry("투자자·시장 신뢰 브리핑", "시장 신뢰 브리핑")
    );

    private CompanyDelegationLines() {
    }

    public static String shortTitleByKey(String actionKey, String fallbackTitle) {
        if (actionKey != null && SHORT_BY_KEY.containsKey(actionKey)) {
            return SHORT_BY_KEY.get(actionKey);
        }
        return shortTitleByName(fallbackTitle);
    }

    public static String shortTitleByName(String title) {
        if (title == null || title.isBlank()) {
            return "";
        }
        return SHORT_BY_FULL_TITLE.getOrDefault(title, title);
    }

    public static String planReason(
            CompanyDepartmentType type,
            PlayerCompany company,
            boolean prioritized,
            boolean urgent,
            boolean hasHighRiskCore
    ) {
        if (prioritized) {
            return "먼저 부탁하신 부서예요";
        }
        if (urgent) {
            return switch (type) {
                case SERVICE_OPERATIONS -> company.getProductSecurity() < 70
                        ? "보안이 낮아 가장 급해요"
                        : "서비스 안정성이 낮아 급해요";
                case HR_ORGANIZATION -> hasHighRiskCore
                        ? "떠날 위험이 있는 핵심인재가 있어요"
                        : "조직 안정이 필요해요";
                case AI_DEVELOPMENT -> "기술부채가 많이 쌓였어요";
                case STRATEGY_FINANCE -> company.getProductSecurity() < 70
                        ? "보안 신뢰를 먼저 다져야 해요"
                        : "시장 신뢰가 떨어져 있어요";
                case SALES_MARKETING -> "브랜드 점수가 낮아 급해요";
            };
        }
        return "오래 쉰 부서 차례예요";
    }

    public static String speech(
            CompanyDepartmentType type,
            SpeechSituation situation,
            PlayerCompany company,
            String actionKey,
            boolean hasHighRiskCore,
            int monthSeed
    ) {
        String shortAction = shortTitleByKey(actionKey, "");
        return switch (type) {
            case SERVICE_OPERATIONS -> speechOps(situation, company, shortAction, monthSeed);
            case AI_DEVELOPMENT -> speechDev(situation, company, shortAction, monthSeed);
            case SALES_MARKETING -> speechSales(situation, company, shortAction, monthSeed);
            case HR_ORGANIZATION -> speechHr(situation, hasHighRiskCore, shortAction, monthSeed);
            case STRATEGY_FINANCE -> speechFinance(situation, company, shortAction, monthSeed);
        };
    }

    private static String speechOps(SpeechSituation s, PlayerCompany c, String act, int seed) {
        return switch (s) {
            case PRIORITIZED -> pick(seed, List.of(
                    "알겠어요, 다음 달 1일에는 " + orDefault(act, "운영 점검") + "부터 챙길게요.",
                    "먼저 맡겨 주셔서 감사해요. 다음 달 첫 순서로 바로 움직일게요."
            ));
            case UNPAID -> pick(seed, List.of(
                    "월급이 정리될 때까지는 운영팀 월간 업무를 잠시 쉬고 있을게요.",
                    "정산이 끝나고 월급이 들어오면 바로 다시 맡아 드릴게요."
            ));
            case MANUAL -> pick(seed, List.of(
                    "서비스운영팀은 대표님이 직접 보고 계세요. 필요하면 언제든 맡겨 주세요.",
                    "운영팀 일정은 대표님 결정에 맞춰 둘게요. 맡기시면 바로 이어받을게요."
            ));
            case CASH_SHORT -> pick(seed, List.of(
                    "남겨 둘 현금이 모자라서 이번 달 운영 점검은 쉬어야 해요.",
                    "법인 현금에 여유가 생기면 바로 " + orDefault(act, "운영 점검") + "을 진행할게요."
            ));
            case MAXED -> pick(seed, List.of(
                    "지금 안정성과 보안이 모두 탄탄해요. 이번 달은 무리해서 손대지 않을게요.",
                    "운영 지표가 충분해서 이번 달은 쉬어 가도 괜찮아요."
            ));
            case URGENT -> c.getProductSecurity() < 70
                    ? pick(seed, List.of(
                            "보안이 " + c.getProductSecurity() + "이라 걱정돼요. 다음 달엔 점검부터 할게요.",
                            "보안 점수가 " + c.getProductSecurity() + "까지 내려왔어요. 장애 훈련과 보안 점검을 서둘러야 해요."
                    ))
                    : pick(seed, List.of(
                            "안정성이 " + c.getProductStability() + "이라 흔들릴 수 있어요. 다음 달엔 점검부터 할게요.",
                            "서비스 안정성이 " + c.getProductStability() + "이에요. 모의훈련으로 먼저 다져 둘게요."
                    ));
            case WAITING -> "OPS_INFERENCE_TUNING".equals(actKeyOrTitle(act, "처리 속도 최적화"))
                    ? pick(seed, List.of(
                            "운영은 안정적이에요. 제 차례가 오면 처리 속도 최적화부터 해 볼게요.",
                            "큰 장애 위험은 없어요. 순서가 오면 서빙 효율을 더 끌어올릴게요."
                    ))
                    : pick(seed, List.of(
                            "운영 상태를 계속 보고 있어요. 제 차례가 오면 " + orDefault(act, "운영 점검") + "을 진행할게요.",
                            "급한 불은 없어요. 다음 차례에 맞춰 운영팀 업무를 챙겨 둘게요."
                    ));
        };
    }

    private static String speechDev(SpeechSituation s, PlayerCompany c, String act, int seed) {
        return switch (s) {
            case PRIORITIZED -> pick(seed, List.of(
                    "네, 다음 달 1일 첫 순서로 " + orDefault(act, "개발 업무") + "부터 시작할게요.",
                    "먼저 부탁해 주셨으니 AI개발팀 일정을 제일 앞으로 당겨 둘게요."
            ));
            case UNPAID -> pick(seed, List.of(
                    "월급이 밀려 있어서 맡긴 개발 업무는 잠시 멈춰 있어요.",
                    "밀린 월급이 정리되면 다시 일정대로 개발팀 업무를 이어갈게요."
            ));
            case MANUAL -> pick(seed, List.of(
                    "AI개발팀 월간 업무는 대표님이 직접 고르시는 상태예요.",
                    "개발팀 방향은 대표님이 직접 챙기고 계세요. 맡기시면 바로 움직일게요."
            ));
            case CASH_SHORT -> pick(seed, List.of(
                    "남겨 둘 현금이 부족해서 이번 달 개발 업무는 미뤄야 해요.",
                    "현금 여유가 돌아오면 바로 " + orDefault(act, "개발 업무") + "부터 진행할게요."
            ));
            case MAXED -> pick(seed, List.of(
                    "모델 상태와 코드가 모두 깔끔해요. 이번 달은 억지로 건드리지 않을게요.",
                    "개발 지표가 충분해서 이번 달은 쉬고 다음 달을 볼게요."
            ));
            case URGENT -> pick(seed, List.of(
                    "기술부채가 " + c.getTechnicalDebt() + "까지 쌓였어요. 이번엔 정리부터 할게요.",
                    "기술부채가 " + c.getTechnicalDebt() + "이라 속도가 떨어져요. 리팩토링이 시급해요."
            ));
            case WAITING -> "기술부채 정리".equals(act)
                    ? pick(seed, List.of(
                            "코드가 조금씩 쌓이고 있어요. 제 차례가 오면 기술부채부터 정리할게요.",
                            "급하진 않지만 차례가 오면 기술부채 정리를 먼저 잡을게요."
                    ))
                    : pick(seed, List.of(
                            "코드 상태는 무난해요. 제 차례가 오면 모델 성능 개선을 해 볼게요.",
                            "개발 쪽은 안정적이에요. 순서가 오면 성능 해커톤으로 끌어올릴게요."
                    ));
        };
    }

    private static String speechSales(SpeechSituation s, PlayerCompany c, String act, int seed) {
        int brand = (int) Math.round(c.getBrandScore());
        return switch (s) {
            case PRIORITIZED -> pick(seed, List.of(
                    "좋아요! 다음 달 1일 맨 먼저 " + orDefault(act, "영업 활동") + "부터 밀어붙일게요.",
                    "먼저 맡겨 주셨으니 영업마케팅팀이 제일 먼저 움직일게요."
            ));
            case UNPAID -> pick(seed, List.of(
                    "월급이 밀려 있어서 마케팅 자동 진행은 잠시 쉬고 있어요.",
                    "월급 정산이 끝나면 다시 영업마케팅팀 업무를 맡아 진행할게요."
            ));
            case MANUAL -> pick(seed, List.of(
                    "영업마케팅팀은 대표님이 직접 챙기고 계세요. 필요하면 맡겨 주세요.",
                    "홍보와 전환 일정은 대표님이 직접 정하시는 중이에요."
            ));
            case CASH_SHORT -> pick(seed, List.of(
                    "남겨 둘 현금이 빠듯해서 이번 달 프로모션은 쉬어야 해요.",
                    "예산 여유가 생기면 바로 " + orDefault(act, "영업 활동") + "을 시작할게요."
            ));
            case MAXED -> pick(seed, List.of(
                    "지금은 무리하게 홍보하지 않아도 괜찮아요. 조건을 보고 다시 움직일게요.",
                    "올릴 지표가 충분하거나 여건이 맞지 않아 이번 달은 쉬어 갈게요."
            ));
            case URGENT -> pick(seed, List.of(
                    "브랜드가 " + brand + "점이라 눈에 잘 안 띄어요. 브랜드 홍보부터 해야 해요.",
                    "브랜드 점수가 " + brand + "점까지 내려왔어요. 다음 달엔 홍보를 먼저 잡을게요."
            ));
            case WAITING -> switch (act) {
                case "유료 이용자 확대" -> pick(seed, List.of(
                        "브랜드는 괜찮아요. 제 차례가 오면 유료 이용자를 더 늘려 볼게요.",
                        "시장 반응이 나쁘지 않아요. 차례가 오면 유료 전환을 집중해서 밀게요."
                ));
                case "경쟁사 고객 유치" -> pick(seed, List.of(
                        "제 차례가 오면 경쟁사 고객을 끌어오는 프로모션을 열어 볼게요.",
                        "순서가 오면 경쟁사 이탈 고객 유치부터 바로 진행할게요."
                ));
                default -> pick(seed, List.of(
                        "시장 흐름을 지켜보고 있어요. 제 차례가 오면 " + orDefault(act, "홍보") + "를 시작할게요.",
                        "순서가 오면 영업마케팅팀이 바로 성과를 만들어 볼게요."
                ));
            };
        };
    }

    private static String speechHr(SpeechSituation s, boolean hasHighRiskCore, String act, int seed) {
        return switch (s) {
            case PRIORITIZED -> pick(seed, List.of(
                    "네, 다음 달 1일에는 " + orDefault(act, "인사 업무") + "부터 가장 먼저 챙길게요.",
                    "먼저 부탁해 주셔서 감사해요. 인사조직팀 일정을 첫 순서로 올려 둘게요."
            ));
            case UNPAID -> pick(seed, List.of(
                    "월급이 밀려 있어서 인사팀 월간 업무를 잠시 멈춰 두고 있어요.",
                    "월급이 정상 지급되면 맡겨 주신 인사 업무를 다시 이어갈게요."
            ));
            case MANUAL -> hasHighRiskCore
                    ? pick(seed, List.of(
                            "이탈 위험이 있는 핵심인재가 보여요. 직접 챙기시거나 저에게 맡겨 주세요.",
                            "마음이 흔들리는 핵심인재가 있어요. 대표님이 직접 보시거나 맡기기로 넘겨 주세요."
                    ))
                    : pick(seed, List.of(
                            "인사조직팀은 대표님이 직접 보고 계세요. 필요하실 때 언제든 맡겨 주세요.",
                            "지금은 대표님이 직접 인사 업무를 정하고 계세요."
                    ));
            case CASH_SHORT -> pick(seed, List.of(
                    "남겨 둘 현금이 부족해서 이번 달 인사 프로그램은 쉬어야 해요.",
                    "현금 여유가 돌아오면 바로 " + orDefault(act, "인사 업무") + "를 진행할게요."
            ));
            case MAXED -> pick(seed, List.of(
                    "조직 지표가 충분히 올라와 있어서 이번 달은 쉬어 가도 괜찮아요.",
                    "지금은 억지로 일정을 잡지 않고 다음 달 상태를 다시 볼게요."
            ));
            case URGENT -> pick(seed, List.of(
                    "이탈 위험이 높은 핵심인재가 있어요. 다음 달엔 핵심인재 유지부터 챙길게요.",
                    "핵심인재가 흔들리고 있어요. 처우와 문화 리프레시를 가장 먼저 해야 해요."
            ));
            case WAITING -> pick(seed, List.of(
                    "조직 분위기는 무난해요. 제 차례가 오면 직원 역량 교육을 열어 볼게요.",
                    "급한 이탈 신호는 없어요. 차례가 오면 전사 역량 강화 워크숍을 챙길게요."
            ));
        };
    }

    private static String speechFinance(SpeechSituation s, PlayerCompany c, String act, int seed) {
        int brand = (int) Math.round(c.getBrandScore());
        return switch (s) {
            case PRIORITIZED -> pick(seed, List.of(
                    "알겠습니다. 다음 달 1일 첫 순서로 " + orDefault(act, "재무 업무") + "부터 처리하겠습니다.",
                    "먼저 지시하신 대로 전략재무팀 일정을 맨 앞으로 배치하겠습니다."
            ));
            case UNPAID -> pick(seed, List.of(
                    "월급이 미지급된 상태라 맡기신 업무를 일시 중단했습니다.",
                    "급여가 정상 정산되면 기존 설정대로 전략재무팀 업무를 재개하겠습니다."
            ));
            case MANUAL -> pick(seed, List.of(
                    "전략재무팀 월간 업무는 대표님께서 직접 판단하고 계십니다.",
                    "재무 일정은 직접 관리로 되어 있습니다. 필요하시면 언제든 맡겨 주십시오."
            ));
            case CASH_SHORT -> pick(seed, List.of(
                    "남겨 둘 현금 기준에 못 미쳐 이번 달 재무 업무는 보류됩니다.",
                    "법인 현금에 여유가 확보되면 " + orDefault(act, "재무 업무") + "를 재개하겠습니다."
            ));
            case MAXED -> pick(seed, List.of(
                    "관련 지표가 이미 충분하거나 조건이 맞지 않아 이번 달은 보류합니다.",
                    "추가 지출 대비 효과가 작아 이번 달은 쉬어 가는 편이 낫습니다."
            ));
            case URGENT -> c.getProductSecurity() < 70
                    ? pick(seed, List.of(
                            "보안이 " + c.getProductSecurity() + "이라 대외 신뢰 관리가 시급합니다. 브리핑부터 준비하겠습니다.",
                            "보안 점수(" + c.getProductSecurity() + ") 보완이 필요합니다. 시장 신뢰 브리핑을 우선 잡겠습니다."
                    ))
                    : pick(seed, List.of(
                            "브랜드가 " + brand + "점이라 시장 신뢰 회복이 급합니다. 브리핑부터 진행하겠습니다.",
                            "시장 신뢰가 낮아져 있습니다(" + brand + "점). 다음 달엔 브리핑을 먼저 처리하겠습니다."
                    ));
            case WAITING -> "비용·인프라 점검".equals(act)
                    ? pick(seed, List.of(
                            "아낄 수 있는 비용이 보입니다. 차례가 오면 바로 점검해 줄여 보겠습니다.",
                            "재무 흐름은 안정적입니다. 순서가 오면 비용·인프라 점검을 진행하겠습니다."
                    ))
                    : pick(seed, List.of(
                            "시장과의 소통을 준비해 두겠습니다. 차례가 오면 신뢰 브리핑을 열겠습니다.",
                            "순서가 돌아오면 " + orDefault(act, "재무 업무") + "로 지표를 다지겠습니다."
                    ));
        };
    }

    private static String actKeyOrTitle(String act, String target) {
        return target.equals(act) ? "OPS_INFERENCE_TUNING" : "";
    }

    private static String orDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }

    private static String pick(int seed, List<String> options) {
        return options.get(Math.floorMod(seed, options.size()));
    }
}
