package com.game.buildingstory.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 사옥(본사 + 해외 4대 거점) 고유 이벤트 15종 카탈로그.
 * 반복 풀 + 동시 최대 1건 + 3개월 미응답 시 무페널티 자동 만료.
 */
public final class CompanyHeadquartersEventCatalog {

    public record EventChoice(
            String key,
            String label,
            String effectHint,
            long cashDelta,          // 음수=지출, 양수=환급/수익
            int benchmarkDelta,
            int stabilityDelta,
            int securityDelta,
            int efficiencyDelta,
            int techDebtDelta,
            double brandDelta,
            double marketingDelta
    ) {}

    public record EventSpec(
            String code,
            String targetCode,       // "HQ", "TOKYO", "SILICON_VALLEY", "LONDON", "SINGAPORE"
            String targetLabel,
            String secretaryKey,     // 1:1 DM 보고 비서
            String title,
            String description,
            String dmPreview,
            EventChoice choiceA,
            EventChoice choiceB
    ) {}

    private static final List<EventSpec> ALL = List.of(
            // ── 본사 사옥 (3종) ──
            new EventSpec(
                    "HQ_TALENT_FAIR", "HQ", "본사 사옥", "secretary-5",
                    "본사 글로벌 AI 인재 채용 설명회",
                    "본사 사옥 로비에서 대규모 AI 엔지니어 오픈하우스 개최를 제안받았습니다.",
                    "대표님, 본사 사옥에서 AI 인재 채용 설명회를 열자는 제안이 들어왔어요. 사옥 탭에서 방향을 정해 주세요!",
                    new EventChoice("A", "대규모 오픈하우스 개최 (-5억 · 브랜드 +2.5 · 마케팅 +2)", "브랜드 +2.5 · 마케팅 +2 · 비용 5억", -500_000_000L, 0, 0, 0, 0, 0, 2.5, 2.0),
                    new EventChoice("B", "실무 기술 세션 위주 진행 (비용 0 · 기술부채 -1)", "비용 0 · 기술부채 -1", 0L, 0, 0, 0, 0, -1, 0.5, 0.0)
            ),
            new EventSpec(
                    "HQ_VIP_SUMMIT", "HQ", "본사 사옥", "secretary-3",
                    "VIP 대기업 고객사 본사 초청 데모",
                    "주요 B2B 고객사 임원진이 본사 사옥 방문 및 차세대 AI 시연을 요청했습니다.",
                    "대표님, 주요 대기업 고객사 임원진이 본사 사옥 방문을 요청했습니다. 사옥 탭에서 응대 방식을 결정해 주세요!",
                    new EventChoice("A", "전용 쇼룸 풀 데모 (-8억 · 브랜드 +3 · 마케팅 +3)", "브랜드 +3 · 마케팅 +3 · 비용 8억", -800_000_000L, 0, 0, 0, 0, 0, 3.0, 3.0),
                    new EventChoice("B", "핵심 기술 브리핑 중심 (비용 0 · 안정성 +1 · 브랜드 +1)", "비용 0 · 안정성 +1 · 브랜드 +1", 0L, 0, 1, 0, 0, 0, 1.0, 0.0)
            ),
            new EventSpec(
                    "HQ_SMART_BUILDING", "HQ", "본사 사옥", "secretary-1",
                    "친환경·스마트빌딩 에너지 인증 심사",
                    "본사 사옥이 지자체 스마트빌딩 친환경 보조금 심사 대상에 올랐습니다.",
                    "대표님, 본사 사옥이 친환경 스마트빌딩 인증 대상에 선정됐어요! 사옥 탭에서 신청 여부를 확인해 주세요.",
                    new EventChoice("A", "에너지 설비 최적화 후 인증 (+25억 환급 · 연산효율 +1)", "보조금 +25억 · 연산효율 +1", 2_500_000_000L, 0, 0, 0, 1, 0, 1.0, 0.0),
                    new EventChoice("B", "간편 서류 심사만 진행 (+10억 환급)", "보조금 +10억", 1_000_000_000L, 0, 0, 0, 0, 0, 0.5, 0.0)
            ),

            // ── 도쿄 지사 (3종) ──
            new EventSpec(
                    "TOKYO_TECH_SUMMIT", "TOKYO", "도쿄 지사", "secretary-3",
                    "아시아 테크 서밋 기조연설 초청",
                    "도쿄 지사에 아시아 최대 AI 컨퍼런스 메인 기조연설 요청이 도착했습니다.",
                    "대표님, 도쿄 지사로 아시아 테크 서밋 기조연설 초청이 왔어요! 사옥 탭에서 대응안을 선택해 주세요.",
                    new EventChoice("A", "대규모 부스 동시 운영 (-15억 · 마케팅 +5 · 브랜드 +2)", "마케팅 +5 · 브랜드 +2 · 비용 15억", -1_500_000_000L, 0, 0, 0, 0, 0, 2.0, 5.0),
                    new EventChoice("B", "기조연설만 집중 진행 (비용 0 · 브랜드 +2)", "비용 0 · 브랜드 +2", 0L, 0, 0, 0, 0, 0, 2.0, 1.0)
            ),
            new EventSpec(
                    "TOKYO_TELCO_PROMO", "TOKYO", "도쿄 지사", "secretary-3",
                    "일본 대형 통신사 공동 프로모션 제안",
                    "현지 통신사가 자사 요금제 번들로 우리 AI 서비스 프로모션을 제안했습니다.",
                    "대표님, 도쿄 지사에 현지 대형 통신사 공동 프로모션 제안이 들어왔습니다. 사옥 탭에서 검토해 주세요!",
                    new EventChoice("A", "공동 마케팅 투자 (-20억 · 마케팅 +6)", "마케팅 +6 · 비용 20억", -2_000_000_000L, 0, 0, 0, 0, 0, 1.5, 6.0),
                    new EventChoice("B", "성과 배분 제휴 (+15억 제휴금 · 마케팅 +2)", "제휴금 +15억 · 마케팅 +2", 1_500_000_000L, 0, 0, 0, 0, 0, 0.5, 2.0)
            ),
            new EventSpec(
                    "TOKYO_ENTERPRISE_AUDIT", "TOKYO", "도쿄 지사", "secretary-4",
                    "일본 엔터프라이즈 보안 표준 심사",
                    "도쿄 지사가 일본 금융·제조 대기업용 보안 인증 심사를 앞두고 있습니다.",
                    "대표님, 도쿄 지사의 일본 엔터프라이즈 보안 심사 일정이 잡혔습니다. 사옥 탭에서 대응 수준을 골라 주세요.",
                    new EventChoice("A", "최고 등급 보안 감사 통과 (-10억 · 보안 +3 · 브랜드 +2)", "보안 +3 · 브랜드 +2 · 비용 10억", -1_000_000_000L, 0, 1, 3, 0, 0, 2.0, 0.0),
                    new EventChoice("B", "표준 인증만 취득 (비용 0 · 보안 +1)", "비용 0 · 보안 +1", 0L, 0, 0, 1, 0, 0, 0.5, 0.0)
            ),

            // ── 실리콘밸리 지사 (3종) ──
            new EventSpec(
                    "SV_AI_PAPER", "SILICON_VALLEY", "실리콘밸리 지사", "secretary-2",
                    "글로벌 AI 학회 최우수 논문 채택 기회",
                    "실리콘밸리 연구팀의 신규 아키텍처 논문이 세계 최정상 학회 발표 후보에 올랐습니다.",
                    "대표님! 실리콘밸리 지사 연구팀 논문이 글로벌 AI 학회 후보에 올랐어요. 사옥 탭에서 발표 전략을 정해 주세요!",
                    new EventChoice("A", "대규모 벤치마크 검증 지원 (-25억 · 벤치마크 +8 · 브랜드 +2)", "벤치마크 +8 · 브랜드 +2 · 비용 25억", -2_500_000_000L, 8, 0, 0, 0, 0, 2.0, 0.0),
                    new EventChoice("B", "핵심 결과만 간결 발표 (비용 0 · 벤치마크 +3)", "비용 0 · 벤치마크 +3", 0L, 3, 0, 0, 0, 0, 1.0, 0.0)
            ),
            new EventSpec(
                    "SV_OPEN_SOURCE", "SILICON_VALLEY", "실리콘밸리 지사", "secretary-2",
                    "오픈소스 추론 엔진 커뮤니티 협업",
                    "실리콘밸리 개발자 커뮤니티가 우리 추론 최적화 모듈과의 공동 개선을 제안했습니다.",
                    "대표님, 실리콘밸리 지사에서 오픈소스 커뮤니티 협업 제안이 왔어요. 사옥 탭에서 방향을 결정해 주세요!",
                    new EventChoice("A", "전담 리팩토링 스폰서 (-15억 · 기술부채 -3 · 연산효율 +2)", "기술부채 -3 · 연산효율 +2 · 비용 15억", -1_500_000_000L, 0, 0, 0, 2, -3, 1.5, 0.0),
                    new EventChoice("B", "가벼운 코드 리뷰 참여 (비용 0 · 기술부채 -1)", "비용 0 · 기술부채 -1", 0L, 0, 0, 0, 0, -1, 0.5, 0.0)
            ),
            new EventSpec(
                    "SV_RESEARCH_GRANT", "SILICON_VALLEY", "실리콘밸리 지사", "secretary-2",
                    "북미 차세대 모델 공동 연구 컨소시엄",
                    "현지 빅테크·대학 연구소가 실리콘밸리 지사에 공동 연구 기금 참여를 제안했습니다.",
                    "대표님, 실리콘밸리 지사로 북미 공동 연구 컨소시엄 초청이 왔습니다. 사옥 탭에서 확인해 주세요!",
                    new EventChoice("A", "공동 연구비 수령 (+35억 · 벤치마크 +4)", "연구기금 +35억 · 벤치마크 +4", 3_500_000_000L, 4, 0, 0, 0, 0, 1.0, 0.0),
                    new EventChoice("B", "자체 독점 연구 집중 (-10억 · 벤치마크 +6 · 기술부채 -1)", "벤치마크 +6 · 기술부채 -1 · 비용 10억", -1_000_000_000L, 6, 0, 0, 0, -1, 0.5, 0.0)
            ),

            // ── 런던 지사 (3종) ──
            new EventSpec(
                    "LONDON_IR_ROADSHOW", "LONDON", "런던 지사", "secretary-6",
                    "유럽 기관투자자 IR 로드쇼",
                    "런던 금융가 주요 기관투자자들이 우리 기업의 장기 성장 전략 브리핑을 요청했습니다.",
                    "대표님, 런던 지사에서 유럽 기관투자자 IR 로드쇼 요청이 들어왔습니다. 사옥 탭에서 결정해 주세요!",
                    new EventChoice("A", "런던·프랑크푸르트 순회 IR (-20억 · 브랜드 +4)", "브랜드 +4 · 비용 20억", -2_000_000_000L, 0, 0, 0, 0, 0, 4.0, 2.0),
                    new EventChoice("B", "런던 본부 초청 간담회 (비용 0 · 브랜드 +1.5)", "비용 0 · 브랜드 +1.5", 0L, 0, 0, 0, 0, 0, 1.5, 0.0)
            ),
            new EventSpec(
                    "LONDON_EU_COMPLIANCE", "LONDON", "런던 지사", "secretary-4",
                    "EU AI 윤리·신뢰성 선제 인증",
                    "유럽 규제 당국이 마련한 신규 AI 신뢰성 인증의 초기 시범 기업으로 선정됐습니다.",
                    "대표님, 런던 지사가 EU AI 신뢰성 선제 인증 시범 대상에 올랐어요. 사옥 탭에서 선택해 주세요!",
                    new EventChoice("A", "전면 감사·보안 고도화 (-18억 · 보안 +3 · 안정성 +3 · 브랜드 +2)", "보안 +3 · 안정 +3 · 브랜드 +2 · 비용 18억", -1_800_000_000L, 0, 3, 3, 0, 0, 2.0, 0.0),
                    new EventChoice("B", "기본 가이드라인 준수 (비용 0 · 보안 +1 · 안정성 +1)", "비용 0 · 보안 +1 · 안정 +1", 0L, 0, 1, 1, 0, 0, 0.5, 0.0)
            ),
            new EventSpec(
                    "LONDON_FIN_REBATE", "LONDON", "런던 지사", "secretary-6",
                    "영국 첨단산업 R&D 세액 환급",
                    "런던 지사의 유럽 금융·AI 기술 투자가 영국 첨단산업 세액 공제 대상에 포함됐습니다.",
                    "대표님, 런던 지사에서 영국 첨단산업 세액 환급 통지가 도착했습니다! 사옥 탭에서 수령 방식을 정해 주세요.",
                    new EventChoice("A", "현금 세액 환급 수령 (+50억)", "환급 +50억", 5_000_000_000L, 0, 0, 0, 0, 0, 0.5, 0.0),
                    new EventChoice("B", "현지 보안·안정성 기금 재투자 (+20억 · 안정성 +2 · 보안 +2)", "환급 +20억 · 안정 +2 · 보안 +2", 2_000_000_000L, 0, 2, 2, 0, 0, 1.5, 0.0)
            ),

            // ── 싱가포르 허브 (3종) ──
            new EventSpec(
                    "SG_GREEN_IDC", "SINGAPORE", "싱가포르 허브", "secretary-4",
                    "아태 데이터센터 친환경 보조금",
                    "싱가포르 정부가 저전력 AI 인프라 운영 기업에 친환경 보조금 지급을 발표했습니다.",
                    "대표님, 싱가포르 허브가 아태 친환경 데이터센터 보조금 대상에 선정됐습니다! 사옥 탭에서 확인해 주세요.",
                    new EventChoice("A", "친환경 보조금 전액 수령 (+60억 · 연산효율 +1)", "보조금 +60억 · 연산효율 +1", 6_000_000_000L, 0, 0, 0, 1, 0, 1.0, 0.0),
                    new EventChoice("B", "고효율 냉각 튜닝 병행 (+25억 · 연산효율 +3 · 안정성 +1)", "보조금 +25억 · 연산효율 +3 · 안정 +1", 2_500_000_000L, 0, 1, 0, 3, 0, 1.0, 0.0)
            ),
            new EventSpec(
                    "SG_APAC_AWARD", "SINGAPORE", "싱가포르 허브", "secretary-6",
                    "아시아·태평양 글로벌 본부 어워드",
                    "싱가포르 허브가 아태 지역 올해의 혁신 AI 글로벌 본부 후보에 올랐습니다.",
                    "대표님, 싱가포르 허브가 아태 글로벌 본부 어워드 후보에 올랐어요! 사옥 탭에서 대응안을 정해 주세요.",
                    new EventChoice("A", "공식 갈라 및 글로벌 PR (-20억 · 브랜드 +4 · 마케팅 +4)", "브랜드 +4 · 마케팅 +4 · 비용 20억", -2_000_000_000L, 0, 0, 0, 0, 0, 4.0, 4.0),
                    new EventChoice("B", "수상 소감만 발표 (비용 0 · 브랜드 +2)", "비용 0 · 브랜드 +2", 0L, 0, 0, 0, 0, 0, 2.0, 1.0)
            ),
            new EventSpec(
                    "SG_TAX_INCENTIVE", "SINGAPORE", "싱가포르 허브", "secretary-6",
                    "싱가포르 지역본부(RHQ) 장려금 정산",
                    "싱가포르 경제개발청에서 글로벌 총괄 거점 운영 성과에 따른 장려금을 통보했습니다.",
                    "대표님, 싱가포르 허브의 지역본부 장려금 정산이 도착했습니다. 사옥 탭에서 확인해 주세요!",
                    new EventChoice("A", "장려금 현금 수령 (+70억)", "장려금 +70억", 7_000_000_000L, 0, 0, 0, 0, 0, 0.5, 0.0),
                    new EventChoice("B", "아태 마케팅·효율 재투자 (+30억 · 연산효율 +2 · 마케팅 +3)", "장려금 +30억 · 연산효율 +2 · 마케팅 +3", 3_000_000_000L, 0, 0, 0, 2, 0, 1.0, 3.0)
            )
    );

    private static final Map<String, EventSpec> BY_CODE = ALL.stream()
            .collect(Collectors.toUnmodifiableMap(EventSpec::code, Function.identity()));

    private CompanyHeadquartersEventCatalog() {}

    public static List<EventSpec> all() {
        return ALL;
    }

    public static Optional<EventSpec> find(String code) {
        return code == null ? Optional.empty() : Optional.ofNullable(BY_CODE.get(code));
    }

    public static List<EventSpec> forTargets(List<String> targetCodes) {
        return ALL.stream().filter(e -> targetCodes.contains(e.targetCode())).toList();
    }
}
