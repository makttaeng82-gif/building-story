package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCashFlowType;
import com.game.buildingstory.domain.CompanyDilemmaEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyDilemmaEventRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 대표이사(CEO)가 직접 결재하는 선택형 경영 딜레마 이벤트.
 * 3개월 주기로 최대 1건 발생하며, 2개월 내 미결재 시 자동 만료된다.
 * 모든 비용·보상은 회사의 실제 월 필수비용을 기준으로 1억원 단위 산출한다.
 */
@Service
public class CompanyDilemmaService {
    private static final int MIN_MARKET_MONTH = 2;
    private static final int COOLDOWN_MONTHS = 3;
    private static final int DURATION_MONTHS = 2;
    private static final long HUNDRED_MILLION = 100_000_000L;

    private static final List<DilemmaSpec> CATALOG = List.of(
            new DilemmaSpec(
                    "TALENT_POACHING",
                    "인재 방어",
                    "경쟁사 핵심 엔지니어 스카우트 시도",
                    "경쟁 AI 기업이 핵심 모델 아키텍트와 주요 연구원들에게 높은 조건으로 이직을 제안했습니다. 대응 방향을 결정해 주세요."
            ),
            new DilemmaSpec(
                    "OPEN_SOURCE_RELEASE",
                    "기술 전략",
                    "경량 AI 모델 오픈소스 공개 제안",
                    "개발팀이 사내 경량 모델의 가중치 또는 기술 보고서를 공개해 개발자 생태계와 브랜드 인지도를 끌어올리자고 제안했습니다."
            ),
            new DilemmaSpec(
                    "ENTERPRISE_CUSTOM_RFP",
                    "사업 수주",
                    "대형 금융·제조 컨소시엄 커스텀 PoC 제안",
                    "대형 기업 컨소시엄이 맞춤형 AI 구축 PoC를 제안했습니다. 단기 수익은 크지만 커스텀 코드 관리 부담이 뒤따릅니다."
            ),
            new DilemmaSpec(
                    "SECURITY_BUG_BOUNTY",
                    "보안 대응",
                    "외부 화이트해커 취약점 제보",
                    "외부 보안 연구자가 API 인증 흐름의 잠재 취약점을 비공개로 제보했습니다. 포상금 지급과 패치 범위를 결정해야 합니다."
            ),
            new DilemmaSpec(
                    "GOV_AI_CONSORTIUM",
                    "대외 협력",
                    "국가 AI 파운데이션 실증사업 참여",
                    "공공·산업계 공동 AI 실증사업 컨소시엄의 참여 요청이 도착했습니다. 주관기관으로 공동 출자하거나 자문 파트너로 참여할 수 있습니다."
            ),
            new DilemmaSpec(
                    "DATA_COPYRIGHT_DEAL",
                    "지식재산",
                    "대형 언론·출판 연합 학습데이터 라이선스 협상",
                    "국내외 주요 미디어 연합이 학습데이터 정식 라이선스 계약을 제안했습니다. 비용은 들지만 모델 품질과 법적 안정성을 크게 높일 수 있습니다."
            ),
            new DilemmaSpec(
                    "GLOBAL_CLOUD_ALLIANCE",
                    "인프라 제휴",
                    "글로벌 클라우드 사업자 멀티리전 공동 프로모션",
                    "해외 클라우드 사업자가 공동 마케팅 및 추론 최적화 기술 협력을 제안했습니다. 초기 연동 비용이 들지만 연산 효율과 해외 인지도를 얻을 수 있습니다."
            ),
            new DilemmaSpec(
                    "AI_SAFETY_AUDIT",
                    "신뢰·규제",
                    "독립 AI 안전·윤리 위원회 외부 감사 요청",
                    "대형 기업 고객들이 독립 기관의 AI 안전성·보안 감사를 요구하고 있습니다. 선제적으로 감사를 받으면 신뢰도가 높아집니다."
            ),
            new DilemmaSpec(
                    "EXCLUSIVE_ENTERPRISE_PARTNER",
                    "전략 제휴",
                    "국내 대기업 그룹사 독점 AI 공급 파트너십 제안",
                    "대기업 그룹사가 선납 계약금을 조건으로 1년간 동종 업계 경쟁사 공급 제한(독점)을 요청했습니다. 단기 현금 확보와 브랜드 전략 사이에서 선택해야 합니다."
            ),
            new DilemmaSpec(
                    "RESEARCH_LAB_SPINOFF",
                    "조직 전략",
                    "사내 차세대 멀티모달 연구조직 독립 랩 신설",
                    "핵심 연구진이 독립 R&D 랩 설립과 별도 예산을 요청했습니다. 성과가 크지만 단기 비용과 기존 제품 유지 인력 분산이 우려됩니다."
            ),
            new DilemmaSpec(
                    "ACTIVIST_FUND_PRESSURE",
                    "주주 소통",
                    "기관·투자자 수익성 개선 및 자본효율 요구",
                    "주요 투자자들이 공격적 지출을 줄이고 운영 효율과 주주 신뢰를 강화하라는 공개 서한을 보내왔습니다."
            ),
            new DilemmaSpec(
                    "AI_STARTUP_ACQUISITION",
                    "M&A",
                    "특화 AI 추론 최적화 스타트업 전략적 인수 제안",
                    "경량 추론 엔진 기술을 보유한 유망 스타트업이 인수 의향을 타진해 왔습니다. 인수 시 연산 효율과 모델 성능이 단숨에 도약합니다."
            )
    );

    /** 과거 CEO 결재 선택에 대한 인과관계 후속 사건(2막 스토리 체인). */
    private static final List<DilemmaSpec> STORY_ARCS = List.of(
            new DilemmaSpec(
                    "ARC_OPENSOURCE_CLONE",
                    "후속 2막 · 지식재산",
                    "해외 경쟁사의 자사 오픈소스 무단 상용화 포착",
                    "지난번 가중치를 전면 공개한 모델이 해외 스타트업의 상용 서비스에 무단 도용된 정황이 포착됐습니다. 강경 대응과 생태계 전략 중 결단이 필요합니다."
            ),
            new DilemmaSpec(
                    "ARC_CUSTOM_EXPANSION",
                    "후속 2막 · 대형 수주",
                    "컨소시엄 커스텀 PoC 대성공 · 전 계열사 본계약 요청",
                    "앞서 수주한 커스텀 PoC가 기대 이상의 성과를 거두며 컨소시엄이 전 계열사 확대 도입을 제안해 왔습니다."
            ),
            new DilemmaSpec(
                    "ARC_LAB_BREAKTHROUGH",
                    "후속 2막 · R&D 돌파구",
                    "독립 멀티모달 R&D 랩, 차세대 추론 알고리즘 돌파구 발견",
                    "전폭 지원한 독립 R&D 랩이 추론 속도와 품질을 동시에 끌어올리는 핵심 알고리즘을 개발했습니다. 활용 방식을 결정해 주세요."
            ),
            new DilemmaSpec(
                    "ARC_PMI_CLASH",
                    "후속 2막 · 조직 통합",
                    "인수 스타트업 창업진과 기존 AI개발팀 간 기술 문화 충돌",
                    "인수한 추론 스타트업 창업진과 기존 개발팀 사이에 아키텍처 주도권과 개발 방식 갈등이 불거졌습니다."
            )
    );

    private final CompanyDilemmaEventRepository dilemmaRepository;
    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyCashLedgerService cashLedgerService;
    private final MoneyText moneyText;

    public CompanyDilemmaService(
            CompanyDilemmaEventRepository dilemmaRepository,
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyCashLedgerService cashLedgerService,
            MoneyText moneyText
    ) {
        this.dilemmaRepository = dilemmaRepository;
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.cashLedgerService = cashLedgerService;
        this.moneyText = moneyText;
    }

    /** 경영 안건 발행 최소 경과 월. CompanyPhoneService 달력 표시와 같은 기준을 사용한다. */
    public int minimumMarketMonth() {
        return MIN_MARKET_MONTH;
    }

    /** 경영 안건 재발행까지 필요한 경과 월. CompanyPhoneService 달력 표시와 같은 기준을 사용한다. */
    public int cooldownMonths() {
        return COOLDOWN_MONTHS;
    }

    /** 가장 최근에 발행된 경영 안건의 발생 월(시장 월). 발행 이력이 없으면 null. */
    @Transactional(readOnly = true)
    public Integer latestOccurredMarketMonth(PlayerCompany company) {
        if (company == null) {
            return null;
        }
        return dilemmaRepository.findFirstByCompanyOrderByOccurredMarketMonthDesc(company)
                .map(CompanyDilemmaEvent::getOccurredMarketMonth)
                .orElse(null);
    }

    /** 월 결산 정상 완료 시 기존 딜레마 만료 체크 및 신규 딜레마 1건 발행. */
    @Transactional
    public Optional<CompanyDilemmaEvent> processSuccessfulMonth(PlayerCompany company) {
        if (company == null || !company.getTutorialStage().isOperational() || company.isOperationsSuspended()) {
            return Optional.empty();
        }
        int currentMonth = company.getMarketMonthsProcessed();
        Optional<CompanyDilemmaEvent> active = dilemmaRepository.findFirstByCompanyAndResolvedFalseOrderByIdDesc(company);
        if (active.isPresent()) {
            if (currentMonth > active.get().getExpiresMarketMonth()) {
                active.get().expire();
                dilemmaRepository.save(active.get());
            } else {
                return Optional.empty();
            }
        }
        if (currentMonth < MIN_MARKET_MONTH) {
            return Optional.empty();
        }
        Optional<CompanyDilemmaEvent> latest = dilemmaRepository.findFirstByCompanyOrderByOccurredMarketMonthDesc(company);
        if (latest.isPresent() && currentMonth - latest.get().getOccurredMarketMonth() < COOLDOWN_MONTHS) {
            return Optional.empty();
        }
        DilemmaSpec followUp = followUpStoryArc(company, latest.orElse(null));
        DilemmaSpec spec;
        if (followUp != null) {
            spec = followUp;
        } else {
            int occurrenceIndex = Math.max(0, (currentMonth - MIN_MARKET_MONTH) / COOLDOWN_MONTHS);
            int index = Math.floorMod(
                    Long.hashCode(company.getId() == null ? 1L : company.getId()) + occurrenceIndex,
                    CATALOG.size()
            );
            if (latest.isPresent() && CATALOG.get(index).key().equals(latest.get().getDilemmaKey())) {
                index = (index + 1) % CATALOG.size();
            }
            spec = CATALOG.get(index);
        }
        String eventKey = "dilemma:" + currentMonth + ":" + spec.key();
        if (dilemmaRepository.existsByCompanyAndEventKey(company, eventKey)) {
            return Optional.empty();
        }
        CompanyDilemmaEvent created = dilemmaRepository.save(new CompanyDilemmaEvent(
                company,
                eventKey,
                spec.key(),
                currentMonth,
                currentMonth + DURATION_MONTHS
        ));
        return Optional.of(created);
    }

    /** 테스트·진단용 강제 발행. 활성 딜레마가 없을 때만 지정 시나리오를 생성한다. */
    @Transactional
    public Optional<CompanyDilemmaEvent> triggerForTest(PlayerCompany company, String dilemmaKey) {
        if (dilemmaRepository.findFirstByCompanyAndResolvedFalseOrderByIdDesc(company).isPresent()) {
            return Optional.empty();
        }
        DilemmaSpec spec = findSpec(dilemmaKey).orElse(CATALOG.getFirst());
        int currentMonth = Math.max(1, company.getMarketMonthsProcessed());
        String eventKey = "dilemma:test:" + currentMonth + ":" + spec.key() + ":" + System.nanoTime();
        return Optional.of(dilemmaRepository.save(new CompanyDilemmaEvent(
                company,
                eventKey,
                spec.key(),
                currentMonth,
                currentMonth + DURATION_MONTHS
        )));
    }

    /** 현재 미해결 CEO 딜레마의 화면 표시 뷰 (회사당 SQL 1회). */
    @Transactional(readOnly = true)
    public Optional<DilemmaView> activeView(PlayerCompany company, long essentialMonthlyCost) {
        if (company == null || !company.getTutorialStage().isOperational()) {
            return Optional.empty();
        }
        Optional<CompanyDilemmaEvent> active = dilemmaRepository.findFirstByCompanyAndResolvedFalseOrderByIdDesc(company);
        if (active.isEmpty()) {
            return Optional.empty();
        }
        CompanyDilemmaEvent event = active.get();
        DilemmaSpec spec = findSpec(event.getDilemmaKey()).orElse(null);
        if (spec == null) {
            return Optional.empty();
        }
        int remainingMonths = Math.max(1, event.getExpiresMarketMonth() - company.getMarketMonthsProcessed() + 1);
        List<OptionView> options = buildOptions(spec.key(), company, essentialMonthlyCost).stream()
                .map(opt -> toOptionView(opt, company))
                .toList();
        return Optional.of(new DilemmaView(
                event.getId(),
                spec.category(),
                spec.title(),
                spec.description(),
                remainingMonths + "개월 내 결재",
                remainingMonths,
                options
        ));
    }

    /** 대표이사 딜레마 선택지 결재 실행. */
    @Transactional
    public ActionResult choose(long playerId, long dilemmaId, String optionKey, long essentialMonthlyCost) {
        Player player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return new ActionResult(false, "플레이어 정보를 찾을 수 없습니다.");
        }
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null || !company.getTutorialStage().isOperational()) {
            return new ActionResult(false, "운영 중인 회사가 없습니다.");
        }
        if (company.isOperationsSuspended()) {
            return new ActionResult(false, "운영중단 상태에서는 경영 딜레마를 결재할 수 없습니다.");
        }
        CompanyDilemmaEvent event = dilemmaRepository.findById(dilemmaId).orElse(null);
        if (event == null || !event.getCompany().getId().equals(company.getId())) {
            return new ActionResult(false, "유효하지 않은 결재 안건입니다.");
        }
        if (event.isResolved()) {
            return new ActionResult(false, "이미 결재가 완료된 안건입니다.");
        }
        ResolvedOption chosen = buildOptions(event.getDilemmaKey(), company, essentialMonthlyCost).stream()
                .filter(opt -> opt.key().equals(optionKey))
                .findFirst()
                .orElse(null);
        if (chosen == null) {
            return new ActionResult(false, "유효하지 않은 선택지입니다.");
        }
        if (chosen.cashDelta() < 0) {
            long cost = -chosen.cashDelta();
            if (company.getCorporateCash() < cost) {
                return new ActionResult(false, "법인 현금이 부족합니다. 필요 금액 " + moneyText.format(cost));
            }
            if (!cashLedgerService.withdraw(
                    company,
                    event.getEventKey() + ":" + chosen.key() + ":cost",
                    CompanyCashFlowType.OPERATING,
                    "CEO 결재 · " + chosen.label(),
                    cost
            )) {
                return new ActionResult(false, "법인 현금 출금에 실패했습니다. 잔액을 확인해 주세요.");
            }
        } else if (chosen.cashDelta() > 0) {
            cashLedgerService.deposit(
                    company,
                    event.getEventKey() + ":" + chosen.key() + ":gain",
                    CompanyCashFlowType.OPERATING,
                    "CEO 결재 · " + chosen.label(),
                    chosen.cashDelta()
            );
        }
        int beforeBench = company.getPrototypeBenchmark();
        int beforeStab = company.getProductStability();
        int beforeSec = company.getProductSecurity();
        int beforeComp = company.getProductCompleteness();
        int beforeEff = company.getComputeEfficiency();
        int beforeDebt = company.getTechnicalDebt();
        double beforeBrand = company.getBrandScore();
        double beforeMkt = company.getMarketingEffect();

        company.applyDilemmaOutcome(
                chosen.benchmarkDelta(),
                chosen.stabilityDelta(),
                chosen.securityDelta(),
                chosen.completenessDelta(),
                chosen.efficiencyDelta(),
                chosen.techDebtDelta(),
                chosen.brandDelta(),
                chosen.marketingDelta()
        );
        String actualEffect = buildActualEffectSummary(
                chosen.cashDelta(),
                company.getPrototypeBenchmark() - beforeBench,
                company.getProductStability() - beforeStab,
                company.getProductSecurity() - beforeSec,
                company.getProductCompleteness() - beforeComp,
                company.getComputeEfficiency() - beforeEff,
                company.getTechnicalDebt() - beforeDebt,
                company.getBrandScore() - beforeBrand,
                company.getMarketingEffect() - beforeMkt,
                chosen
        );
        String summary = chosen.label() + " 결재 완료 · " + actualEffect;
        event.resolve(chosen.key(), summary);
        dilemmaRepository.save(event);
        companyRepository.save(company);
        return new ActionResult(true, summary);
    }

    private String buildActualEffectSummary(
            long cashDelta,
            int dBench, int dStab, int dSec, int dComp, int dEff, int dDebt,
            double dBrand, double dMkt,
            ResolvedOption chosen
    ) {
        List<String> parts = new ArrayList<>();
        if (cashDelta > 0) parts.add("현금 +" + moneyText.format(cashDelta));
        else if (cashDelta < 0) parts.add("비용 -" + moneyText.format(-cashDelta));
        if (dBench != 0) parts.add("벤치마크 " + (dBench > 0 ? "+" : "") + dBench);
        if (dStab != 0) parts.add("안정성 " + (dStab > 0 ? "+" : "") + dStab);
        else if (chosen.stabilityDelta() != 0) parts.add("안정성 변동없음(상·하한)");
        if (dSec != 0) parts.add("보안성 " + (dSec > 0 ? "+" : "") + dSec);
        else if (chosen.securityDelta() != 0) parts.add("보안성 변동없음(상·하한)");
        if (dComp != 0) parts.add("완성도 " + (dComp > 0 ? "+" : "") + dComp);
        else if (chosen.completenessDelta() != 0) parts.add("완성도 변동없음(상·하한)");
        if (dEff != 0) parts.add("연산효율 " + (dEff > 0 ? "+" : "") + dEff);
        else if (chosen.efficiencyDelta() != 0) parts.add("연산효율 변동없음(상·하한)");
        if (dDebt != 0) parts.add("기술부채 " + (dDebt > 0 ? "+" : "") + dDebt);
        else if (chosen.techDebtDelta() != 0) parts.add("기술부채 변동없음(하한 0)");
        if (Math.abs(dBrand) >= 0.05) parts.add(String.format("브랜드 %+.1f", dBrand));
        else if (Math.abs(chosen.brandDelta()) >= 0.05) parts.add("브랜드 변동없음(상·하한)");
        if (Math.abs(dMkt) >= 0.05) parts.add(String.format("마케팅 %+.1f", dMkt));
        else if (Math.abs(chosen.marketingDelta()) >= 0.05) parts.add("마케팅 변동없음(상·하한)");
        return parts.isEmpty() ? chosen.effectSummary() : String.join(" · ", parts);
    }

    private DilemmaSpec followUpStoryArc(PlayerCompany company, CompanyDilemmaEvent latest) {
        if (latest == null || !latest.isResolved() || latest.getChosenOptionKey() == null) {
            return null;
        }
        String arcKey = null;
        if ("OPEN_SOURCE_RELEASE".equals(latest.getDilemmaKey()) && "RELEASE_WEIGHTS".equals(latest.getChosenOptionKey())) {
            arcKey = "ARC_OPENSOURCE_CLONE";
        } else if ("ENTERPRISE_CUSTOM_RFP".equals(latest.getDilemmaKey()) && "ACCEPT_CUSTOM".equals(latest.getChosenOptionKey())) {
            arcKey = "ARC_CUSTOM_EXPANSION";
        } else if ("RESEARCH_LAB_SPINOFF".equals(latest.getDilemmaKey()) && "FUND_FULL_LAB".equals(latest.getChosenOptionKey())) {
            arcKey = "ARC_LAB_BREAKTHROUGH";
        } else if ("AI_STARTUP_ACQUISITION".equals(latest.getDilemmaKey()) && "FULL_ACQUISITION".equals(latest.getChosenOptionKey())) {
            arcKey = "ARC_PMI_CLASH";
        }
        if (arcKey == null || dilemmaRepository.existsByCompanyAndDilemmaKey(company, arcKey)) {
            return null;
        }
        final String targetKey = arcKey;
        return STORY_ARCS.stream().filter(s -> s.key().equals(targetKey)).findFirst().orElse(null);
    }

    private Optional<DilemmaSpec> findSpec(String key) {
        return CATALOG.stream().filter(spec -> spec.key().equals(key)).findFirst()
                .or(() -> STORY_ARCS.stream().filter(spec -> spec.key().equals(key)).findFirst());
    }

    private List<ResolvedOption> buildOptions(String dilemmaKey, PlayerCompany company, long essentialMonthlyCost) {
        long base = Math.max(10_000_000_000L, essentialMonthlyCost);
        return switch (dilemmaKey) {
            case "TALENT_POACHING" -> {
                long bonusCost = scaledAmount(base, 0.15, 500_000_000L, 8_000_000_000L);
                yield List.of(
                        new ResolvedOption("COUNTER_OFFER", "리텐션 보너스 지급",
                                "핵심 인재 전원 잔류 및 사기 진작", -bonusCost,
                                12, 2, 0, 0, 0, -3, 0.0, 0.0,
                                "법인현금 -" + moneyText.format(bonusCost) + " · 벤치마크 +12 · 안정성 +2 · 기술부채 -3"),
                        new ResolvedOption("PROMOTE_INTERNAL", "내부 승진·권한 위임",
                                "보너스 없이 직책 승격으로 잔류 설득 (인수인계 부담)", 0L,
                                0, 0, 0, 2, 0, 3, 0.0, 0.0,
                                "비용 없음 · 완성도 +2 · 기술부채 +3"),
                        new ResolvedOption("LET_GO", "이직 수용·비용 보전",
                                "추가 지출 없이 자연 이탈 수용", 0L,
                                -8, -2, 0, 0, 0, 0, 0.0, 0.0,
                                "비용 없음 · 벤치마크 -8 · 안정성 -2")
                );
            }
            case "OPEN_SOURCE_RELEASE" -> {
                long fullCost = scaledAmount(base, 0.08, 300_000_000L, 4_000_000_000L);
                long reportCost = scaledAmount(base, 0.03, 100_000_000L, 1_500_000_000L);
                yield List.of(
                        new ResolvedOption("RELEASE_WEIGHTS", "가중치 전면 공개",
                                "개발자 커뮤니티 확산 극대화 (일부 보안 노출)", -fullCost,
                                0, 0, -2, 0, 0, 0, 4.0, 8.0,
                                "법인현금 -" + moneyText.format(fullCost) + " · 브랜드 +4.0 · 마케팅효과 +8.0 · 보안성 -2"),
                        new ResolvedOption("RELEASE_BENCHMARK_ONLY", "기술 보고서만 공개",
                                "핵심 가중치는 보호하고 성능 지표만 발표", -reportCost,
                                0, 0, 0, 0, 0, 0, 1.5, 3.0,
                                "법인현금 -" + moneyText.format(reportCost) + " · 브랜드 +1.5 · 마케팅효과 +3.0"),
                        new ResolvedOption("KEEP_PROPRIETARY", "전면 비공개 유지",
                                "보안 우위 유지, 외부 화제성 일부 감소", 0L,
                                0, 0, 2, 0, 0, 0, -1.0, 0.0,
                                "비용 없음 · 보안성 +2 · 브랜드 -1.0")
                );
            }
            case "ENTERPRISE_CUSTOM_RFP" -> {
                long customBase = scaledAmount(base, 0.10, 500_000_000L, 6_000_000_000L);
                long customNetGain = roundHundredMillion(Math.round(customBase * 1.4));
                long standardGain = roundHundredMillion(Math.round(customBase * 0.6));
                yield List.of(
                        new ResolvedOption("ACCEPT_CUSTOM", "전담 커스텀 PoC 수주",
                                "즉시 순수익 확보, 맞춤형 코드 누적", customNetGain,
                                0, 0, 0, 0, 0, 5, 2.5, 0.0,
                                "법인현금 +" + moneyText.format(customNetGain) + " · 브랜드 +2.5 · 기술부채 +5"),
                        new ResolvedOption("STANDARD_OFFER", "표준 API 플랜 역제안",
                                "커스텀 부담 없이 표준 계약금 확보", standardGain,
                                0, 0, 0, 2, 0, 0, 0.0, 0.0,
                                "법인현금 +" + moneyText.format(standardGain) + " · 완성도 +2"),
                        new ResolvedOption("DECLINE", "로드맵 집중 위해 거절",
                                "내부 연산 효율 및 코드 정비에 집중", 0L,
                                0, 0, 0, 0, 3, -2, 0.0, 0.0,
                                "비용 없음 · 연산효율 +3 · 기술부채 -2")
                );
            }
            case "SECURITY_BUG_BOUNTY" -> {
                long fullBounty = scaledAmount(base, 0.12, 400_000_000L, 6_000_000_000L);
                long internalCost = scaledAmount(base, 0.04, 100_000_000L, 2_000_000_000L);
                yield List.of(
                        new ResolvedOption("FULL_BOUNTY_PATCH", "최고 포상금 지급·전면 패치",
                                "보안 신뢰도를 대폭 끌어올리고 근본 조치", -fullBounty,
                                0, 3, 6, 0, 0, 0, 2.0, 0.0,
                                "법인현금 -" + moneyText.format(fullBounty) + " · 보안성 +6 · 안정성 +3 · 브랜드 +2.0"),
                        new ResolvedOption("INTERNAL_PATCH", "소액 사례 후 내부 긴급 패치",
                                "빠르게 막되 임시 코드 부채 일부 누적", -internalCost,
                                0, 0, 3, 0, 0, 3, 0.0, 0.0,
                                "법인현금 -" + moneyText.format(internalCost) + " · 보안성 +3 · 기술부채 +3"),
                        new ResolvedOption("DEFER_PATCH", "정기 업데이트로 연기",
                                "즉시 지출은 없으나 보안·안정성 리스크 증가", 0L,
                                0, -2, -4, 0, 0, 0, -1.5, 0.0,
                                "비용 없음 · 보안성 -4 · 안정성 -2 · 브랜드 -1.5")
                );
            }
            case "GOV_AI_CONSORTIUM" -> {
                long leadCost = scaledAmount(base, 0.18, 800_000_000L, 10_000_000_000L);
                yield List.of(
                        new ResolvedOption("LEAD_CONSORTIUM", "주관기관 공동 출자 참여",
                                "대규모 연산·데이터 실증으로 모델 성능 도약", -leadCost,
                                18, 0, 0, 0, 4, 0, 3.5, 0.0,
                                "법인현금 -" + moneyText.format(leadCost) + " · 벤치마크 +18 · 연산효율 +4 · 브랜드 +3.5"),
                        new ResolvedOption("ADVISORY_PARTNER", "자문·검증 파트너 참여",
                                "출자 부담 없이 공신력과 보안 검증 경험 확보", 0L,
                                0, 0, 2, 0, 0, 0, 1.5, 0.0,
                                "비용 없음 · 브랜드 +1.5 · 보안성 +2"),
                        new ResolvedOption("PASS_THIS_ROUND", "이번 라운드 불참",
                                "외부 일정 부담을 피하고 내부 기술부채 정리", 0L,
                                0, 0, 0, 0, 0, -2, 0.0, 0.0,
                                "비용 없음 · 기술부채 -2")
                );
            }
            case "DATA_COPYRIGHT_DEAL" -> {
                long fullLicense = scaledAmount(base, 0.14, 500_000_000L, 7_000_000_000L);
                long partialLicense = scaledAmount(base, 0.06, 200_000_000L, 3_000_000_000L);
                yield List.of(
                        new ResolvedOption("FULL_LICENSE", "포괄 라이선스 정식 계약",
                                "고품질 학습 데이터 확보 및 저작권 리스크 완전 해소", -fullLicense,
                                15, 0, 4, 3, 0, 0, 2.5, 0.0,
                                "법인현금 -" + moneyText.format(fullLicense) + " · 벤치마크 +15 · 보안성 +4 · 완성도 +3 · 브랜드 +2.5"),
                        new ResolvedOption("PARTIAL_LICENSE", "핵심 분야 선별 계약",
                                "필수 데이터만 합리적 비용으로 계약", -partialLicense,
                                7, 0, 2, 1, 0, 0, 1.0, 0.0,
                                "법인현금 -" + moneyText.format(partialLicense) + " · 벤치마크 +7 · 보안성 +2 · 완성도 +1 · 브랜드 +1.0"),
                        new ResolvedOption("PUBLIC_DATA_ONLY", "공개 데이터셋만 활용",
                                "비용 절감, 단 경쟁사 대비 학습 데이터 열위", 0L,
                                -4, 0, 0, 0, 2, 0, -1.0, 0.0,
                                "비용 없음 · 연산효율 +2 · 벤치마크 -4 · 브랜드 -1.0")
                );
            }
            case "GLOBAL_CLOUD_ALLIANCE" -> {
                long coInvest = scaledAmount(base, 0.12, 400_000_000L, 6_000_000_000L);
                yield List.of(
                        new ResolvedOption("JOINT_ALLIANCE", "공동 기술·마케팅 제휴 체결",
                                "추론 최적화 공동 개발 및 해외 채널 노출", -coInvest,
                                0, 3, 0, 0, 6, -2, 3.0, 7.0,
                                "법인현금 -" + moneyText.format(coInvest) + " · 연산효율 +6 · 안정성 +3 · 기술부채 -2 · 브랜드 +3.0 · 마케팅 +7.0"),
                        new ResolvedOption("TECH_ONLY", "기술 연동만 제한적 협력",
                                "마케팅 비용 없이 추론 효율 위주 협력", 0L,
                                0, 1, 0, 0, 3, 0, 0.0, 0.0,
                                "비용 없음 · 연산효율 +3 · 안정성 +1"),
                        new ResolvedOption("STAY_INDEPENDENT", "독자 인프라 노선 유지",
                                "외부 종속성을 피하고 자체 보안 강화", 0L,
                                0, 0, 3, 0, 0, 0, 0.0, -2.0,
                                "비용 없음 · 보안성 +3 · 마케팅 -2.0")
                );
            }
            case "AI_SAFETY_AUDIT" -> {
                long auditCost = scaledAmount(base, 0.10, 300_000_000L, 5_000_000_000L);
                yield List.of(
                        new ResolvedOption("FULL_EXTERNAL_AUDIT", "글로벌 기준 전면 외부 감사",
                                "대형 고객사 신뢰 확보 및 보안·안정성 대폭 개선", -auditCost,
                                0, 4, 7, 0, 0, -3, 3.0, 0.0,
                                "법인현금 -" + moneyText.format(auditCost) + " · 보안성 +7 · 안정성 +4 · 기술부채 -3 · 브랜드 +3.0"),
                        new ResolvedOption("SELF_ASSESSMENT", "사내 자체 점검 보고서 발행",
                                "비용 없이 기본 체크리스트만 공개", 0L,
                                0, 1, 2, 0, 0, 0, 0.5, 0.0,
                                "비용 없음 · 보안성 +2 · 안정성 +1 · 브랜드 +0.5"),
                        new ResolvedOption("SKIP_AUDIT", "감사 유보·개발 속도 우선",
                                "개발 일정에 집중하지만 대외 신뢰 소폭 하락", 0L,
                                6, 0, -3, 0, 0, 2, -1.5, 0.0,
                                "비용 없음 · 벤치마크 +6 · 보안성 -3 · 기술부채 +2 · 브랜드 -1.5")
                );
            }
            case "EXCLUSIVE_ENTERPRISE_PARTNER" -> {
                long upfrontCash = roundHundredMillion(Math.round(scaledAmount(base, 0.15, 600_000_000L, 9_000_000_000L) * 1.6));
                long nonExclusiveCash = roundHundredMillion(Math.round(upfrontCash * 0.45));
                yield List.of(
                        new ResolvedOption("SIGN_EXCLUSIVE", "독점 공급 계약 수락",
                                "대규모 선납 현금 확보, 단 타 고객 확장성 제약", upfrontCash,
                                0, 0, 0, 0, 0, 4, -2.0, -4.0,
                                "법인현금 +" + moneyText.format(upfrontCash) + " · 기술부채 +4 · 브랜드 -2.0 · 마케팅 -4.0"),
                        new ResolvedOption("NON_EXCLUSIVE", "비독점 우선지원 계약 역제안",
                                "적정 계약금과 브랜드 신뢰를 균형 있게 확보", nonExclusiveCash,
                                0, 0, 0, 2, 0, 0, 2.0, 0.0,
                                "법인현금 +" + moneyText.format(nonExclusiveCash) + " · 완성도 +2 · 브랜드 +2.0"),
                        new ResolvedOption("REJECT_DEAL", "범용 플랫폼 전략 위해 거절",
                                "개방형 생태계 이미지와 마케팅 탄력 강화", 0L,
                                0, 0, 0, 0, 0, 0, 2.5, 5.0,
                                "비용 없음 · 브랜드 +2.5 · 마케팅 +5.0")
                );
            }
            case "RESEARCH_LAB_SPINOFF" -> {
                long labBudget = scaledAmount(base, 0.16, 600_000_000L, 8_000_000_000L);
                yield List.of(
                        new ResolvedOption("FUND_FULL_LAB", "독립 R&D 랩 전폭 지원",
                                "차세대 모델 벤치마크 대폭 상승 (단기 안정성 부담)", -labBudget,
                                22, -2, 0, 3, 0, 3, 2.0, 0.0,
                                "법인현금 -" + moneyText.format(labBudget) + " · 벤치마크 +22 · 완성도 +3 · 브랜드 +2.0 · 안정성 -2 · 기술부채 +3"),
                        new ResolvedOption("INTERNAL_TF", "사내 소규모 TF로 운영",
                                "안정성을 해치지 않으면서 점진적 기술 축적", 0L,
                                6, 0, 0, 2, 1, 0, 0.0, 0.0,
                                "비용 없음 · 벤치마크 +6 · 완성도 +2 · 연산효율 +1"),
                        new ResolvedOption("FOCUS_CORE_OPS", "현 서비스 안정화 우선 지시",
                                "신규 연구를 미루고 안정성·기술부채 집중 개선", 0L,
                                0, 4, 2, 0, 0, -4, 0.0, 0.0,
                                "비용 없음 · 안정성 +4 · 보안성 +2 · 기술부채 -4")
                );
            }
            case "ACTIVIST_FUND_PRESSURE" -> {
                long irCost = scaledAmount(base, 0.07, 200_000_000L, 3_500_000_000L);
                yield List.of(
                        new ResolvedOption("EFFICIENCY_COMMITMENT", "운영 효율화 로드맵 발표·이행",
                                "비용 효율과 기술부채 정리로 투자자 신뢰 회복", -irCost,
                                0, 2, 0, 0, 5, -5, 3.0, 0.0,
                                "법인현금 -" + moneyText.format(irCost) + " · 연산효율 +5 · 기술부채 -5 · 안정성 +2 · 브랜드 +3.0"),
                        new ResolvedOption("GROWTH_DEFENSE", "장기 성장 투자 명분 적극 설득",
                                "브랜드·마케팅 중심 성장 의지 표명", 0L,
                                4, 0, 0, 0, 0, 0, 1.5, 4.0,
                                "비용 없음 · 벤치마크 +4 · 브랜드 +1.5 · 마케팅 +4.0"),
                        new ResolvedOption("IGNORE_LETTER", "경영 독립성 고수·무대응",
                                "외부 간섭 차단, 단 시장 평판 소폭 하락", 0L,
                                0, 0, 2, 0, 0, 0, -2.0, 0.0,
                                "비용 없음 · 보안성 +2 · 브랜드 -2.0")
                );
            }
            case "AI_STARTUP_ACQUISITION" -> {
                long acqCost = scaledAmount(base, 0.22, 1_000_000_000L, 12_000_000_000L);
                long licenseCost = scaledAmount(base, 0.08, 300_000_000L, 4_000_000_000L);
                yield List.of(
                        new ResolvedOption("FULL_ACQUISITION", "지분 100% 전략적 인수",
                                "핵심 추론 엔진과 인력 일괄 흡수", -acqCost,
                                16, 0, 0, 4, 8, -3, 3.5, 0.0,
                                "법인현금 -" + moneyText.format(acqCost) + " · 벤치마크 +16 · 연산효율 +8 · 완성도 +4 · 기술부채 -3 · 브랜드 +3.5"),
                        new ResolvedOption("TECH_LICENSE", "추론 엔진 기술 라이선스 도입",
                                "인수 부담 없이 연산 효율 개선 기술만 도입", -licenseCost,
                                4, 0, 0, 0, 4, 0, 0.5, 0.0,
                                "법인현금 -" + moneyText.format(licenseCost) + " · 연산효율 +4 · 벤치마크 +4 · 브랜드 +0.5"),
                        new ResolvedOption("PASS_ACQUISITION", "인수 보류·내부 개발 유지",
                                "현금을 보전하고 기존 로드맵 유지", 0L,
                                0, 1, 0, 0, 0, -1, 0.0, 0.0,
                                "비용 없음 · 안정성 +1 · 기술부채 -1")
                );
            }
            case "ARC_OPENSOURCE_CLONE" -> {
                long legalCost = scaledAmount(base, 0.08, 300_000_000L, 4_000_000_000L);
                long licenseGain = roundHundredMillion(Math.round(legalCost * 1.8));
                yield List.of(
                        new ResolvedOption("PATENT_LAWSUIT", "국제 라이선스 소송·강경 대응",
                                "권리 보호 의지를 천명해 보안 신뢰와 브랜드 방어", -legalCost,
                                0, 0, 5, 0, 0, 0, 3.0, 0.0,
                                "법인현금 -" + moneyText.format(legalCost) + " · 보안성 +5 · 브랜드 +3.0"),
                        new ResolvedOption("CONVERT_LICENSE", "공식 유료 라이선스 파트너 전환",
                                "분쟁 대신 정식 로열티 계약을 체결해 현금 확보", licenseGain,
                                0, 0, 2, 0, 0, 0, 2.0, 4.0,
                                "법인현금 +" + moneyText.format(licenseGain) + " · 보안성 +2 · 브랜드 +2.0 · 마케팅 +4.0"),
                        new ResolvedOption("EMBRACE_ECOSYSTEM", "오픈 생태계 확산으로 포용",
                                "개발자 커뮤니티 지지를 얻어 마케팅 파급력 극대화", 0L,
                                0, 0, -1, 0, 0, 0, 2.5, 9.0,
                                "비용 없음 · 브랜드 +2.5 · 마케팅 +9.0 · 보안성 -1")
                );
            }
            case "ARC_CUSTOM_EXPANSION" -> {
                long megaContractGain = roundHundredMillion(Math.round(scaledAmount(base, 0.16, 800_000_000L, 10_000_000_000L) * 2.0));
                long apiContractGain = roundHundredMillion(Math.round(megaContractGain * 0.55));
                yield List.of(
                        new ResolvedOption("FULL_ROLLOUT", "전 계열사 대형 본계약 수주",
                                "막대한 현금 유입과 레퍼런스 확보(커스텀 부채 추가)", megaContractGain,
                                0, 0, 0, 2, 0, 6, 4.0, 0.0,
                                "법인현금 +" + moneyText.format(megaContractGain) + " · 브랜드 +4.0 · 완성도 +2 · 기술부채 +6"),
                        new ResolvedOption("MIGRATE_STANDARD", "표준 엔터프라이즈 API로 전환 계약",
                                "기술부채 부담을 줄이면서 안정적 계약금 확보", apiContractGain,
                                0, 2, 0, 3, 2, -2, 2.0, 0.0,
                                "법인현금 +" + moneyText.format(apiContractGain) + " · 완성도 +3 · 연산효율 +2 · 기술부채 -2 · 브랜드 +2.0"),
                        new ResolvedOption("LIMITED_SCOPE", "핵심 계열사 1곳만 선별 납품",
                                "리스크 최소화 및 서비스 안정성 유지", 0L,
                                0, 3, 2, 0, 0, -3, 0.5, 0.0,
                                "비용 없음 · 안정성 +3 · 보안성 +2 · 기술부채 -3 · 브랜드 +0.5")
                );
            }
            case "ARC_LAB_BREAKTHROUGH" -> {
                long deployCost = scaledAmount(base, 0.10, 400_000_000L, 5_000_000_000L);
                yield List.of(
                        new ResolvedOption("IMMEDIATE_DEPLOY", "주력 서비스에 즉시 상용 적용",
                                "모델 벤치마크와 연산 효율이 단숨에 대폭 도약", -deployCost,
                                24, 0, 0, 4, 8, 0, 3.5, 0.0,
                                "법인현금 -" + moneyText.format(deployCost) + " · 벤치마크 +24 · 연산효율 +8 · 완성도 +4 · 브랜드 +3.5"),
                        new ResolvedOption("PATENT_PAPER", "글로벌 논문 발표·핵심 특허 독점",
                                "업계 위상과 보안·브랜드 가치를 극대화", 0L,
                                10, 0, 4, 0, 2, 0, 5.0, 6.0,
                                "비용 없음 · 벤치마크 +10 · 보안성 +4 · 연산효율 +2 · 브랜드 +5.0 · 마케팅 +6.0"),
                        new ResolvedOption("STAGED_INTEGRATION", "안정성 검증 후 단계적 통합",
                                "무리스크로 기술부채 정리와 성능 개선 병행", 0L,
                                12, 4, 0, 2, 4, -4, 1.0, 0.0,
                                "비용 없음 · 벤치마크 +12 · 안정성 +4 · 연산효율 +4 · 기술부채 -4")
                );
            }
            case "ARC_PMI_CLASH" -> {
                long pmiBonus = scaledAmount(base, 0.08, 300_000_000L, 4_000_000_000L);
                yield List.of(
                        new ResolvedOption("AUTONOMOUS_UNIT", "독립 사업부 자율 보장·화합 보너스",
                                "양측 핵심 인재 모두 잔류하며 시너지 가동", -pmiBonus,
                                8, 2, 0, 3, 5, -2, 1.5, 0.0,
                                "법인현금 -" + moneyText.format(pmiBonus) + " · 벤치마크 +8 · 연산효율 +5 · 완성도 +3 · 기술부채 -2"),
                        new ResolvedOption("JOINT_MEDIATION", "CEO 직접 중재·공동 기술위원회 구성",
                                "비용 없이 기술 표준을 절충하고 부채 정리", 0L,
                                0, 3, 2, 2, 2, -4, 0.0, 0.0,
                                "비용 없음 · 안정성 +3 · 보안성 +2 · 완성도 +2 · 기술부채 -4"),
                        new ResolvedOption("FORCE_UNIFY", "기존 본사 아키텍처로 강제 통합",
                                "단기 통일성은 확보되나 혁신 탄력 일부 저하", 0L,
                                -4, 2, 0, 0, 0, -5, -1.0, 0.0,
                                "비용 없음 · 기술부채 -5 · 안정성 +2 · 벤치마크 -4 · 브랜드 -1.0")
                );
            }
            default -> List.of();
        };
    }

    private OptionView toOptionView(ResolvedOption option, PlayerCompany company) {
        boolean affordable = option.cashDelta() >= 0 || company.getCorporateCash() >= -option.cashDelta();
        String cashText = option.cashDelta() == 0
                ? "비용 없음"
                : (option.cashDelta() > 0 ? "+" : "-") + moneyText.format(Math.abs(option.cashDelta()));
        String cashTone = option.cashDelta() > 0 ? "good" : (option.cashDelta() < 0 ? "warn" : "muted");
        List<EffectBadge> badges = new ArrayList<>();
        addBadge(badges, "벤치마크", option.benchmarkDelta(), true);
        addBadge(badges, "안정성", option.stabilityDelta(), true);
        addBadge(badges, "보안성", option.securityDelta(), true);
        addBadge(badges, "완성도", option.completenessDelta(), true);
        addBadge(badges, "연산효율", option.efficiencyDelta(), true);
        addBadge(badges, "기술부채", option.techDebtDelta(), false);
        addDoubleBadge(badges, "브랜드", option.brandDelta());
        addDoubleBadge(badges, "마케팅", option.marketingDelta());
        return new OptionView(
                option.key(),
                option.label(),
                option.description(),
                cashText,
                cashTone,
                badges,
                affordable,
                affordable ? "" : "법인 현금 부족"
        );
    }

    private void addBadge(List<EffectBadge> badges, String label, int delta, boolean higherIsBetter) {
        if (delta == 0) {
            return;
        }
        String text = label + " " + (delta > 0 ? "+" : "") + delta;
        boolean positive = higherIsBetter ? delta > 0 : delta < 0;
        badges.add(new EffectBadge(text, positive ? "good" : "danger"));
    }

    private void addDoubleBadge(List<EffectBadge> badges, String label, double delta) {
        if (Math.abs(delta) < 0.05) {
            return;
        }
        String text = String.format("%s %+.1f", label, delta);
        badges.add(new EffectBadge(text, delta > 0 ? "good" : "danger"));
    }

    private long scaledAmount(long base, double ratio, long min, long max) {
        long raw = Math.round(base * ratio);
        long clamped = Math.max(min, Math.min(max, raw));
        return roundHundredMillion(clamped);
    }

    private long roundHundredMillion(long amount) {
        long rounded = Math.round(amount / (double) HUNDRED_MILLION) * HUNDRED_MILLION;
        return Math.max(HUNDRED_MILLION, rounded);
    }

    private record DilemmaSpec(String key, String category, String title, String description) {}

    private record ResolvedOption(
            String key,
            String label,
            String description,
            long cashDelta,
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

    public record EffectBadge(String text, String tone) {}

    public record OptionView(
            String key,
            String label,
            String description,
            String cashText,
            String cashTone,
            List<EffectBadge> badges,
            boolean available,
            String unavailableReason
    ) {}

    public record DilemmaView(
            long id,
            String category,
            String title,
            String description,
            String deadlineText,
            int remainingMonths,
            List<OptionView> options
    ) {}

    public record ActionResult(boolean succeeded, String message) {}
}
