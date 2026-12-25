package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyListingStatus;
import com.game.buildingstory.domain.CompanyNewsArticle;
import com.game.buildingstory.domain.CompanyNewsCategory;
import com.game.buildingstory.domain.CompanyQuarterlyReport;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyListingRepository;
import com.game.buildingstory.repo.CompanyNewsArticleRepository;
import com.game.buildingstory.repo.CompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.PlayerCompanyRepository;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.web.MoneyText;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** 실제 월간 운영 결과를 공개 기업뉴스로 변환하고 읽음 상태를 관리한다. */
@Service
public class CompanyNewsService {
    private static final String GUIDANCE_PREFIX = " · 목표";

    private final PlayerRepository playerRepository;
    private final PlayerCompanyRepository companyRepository;
    private final CompanyNewsArticleRepository newsRepository;
    private final CompanyServiceIncidentService incidentService;
    private final CompanyQuarterlyReportRepository quarterlyRepository;
    private final CompanyListingRepository listingRepository;
    private final MoneyText moneyText;
    private final PlayerCompanyStockNewsBridgeService stockNewsBridgeService;

    @Autowired
    public CompanyNewsService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyNewsArticleRepository newsRepository,
            CompanyServiceIncidentService incidentService,
            CompanyQuarterlyReportRepository quarterlyRepository,
            CompanyListingRepository listingRepository,
            MoneyText moneyText,
            PlayerCompanyStockNewsBridgeService stockNewsBridgeService
    ) {
        this.playerRepository = playerRepository;
        this.companyRepository = companyRepository;
        this.newsRepository = newsRepository;
        this.incidentService = incidentService;
        this.quarterlyRepository = quarterlyRepository;
        this.listingRepository = listingRepository;
        this.moneyText = moneyText;
        this.stockNewsBridgeService = stockNewsBridgeService;
    }

    public CompanyNewsService(
            PlayerRepository playerRepository,
            PlayerCompanyRepository companyRepository,
            CompanyNewsArticleRepository newsRepository,
            CompanyServiceIncidentService incidentService,
            CompanyQuarterlyReportRepository quarterlyRepository,
            MoneyText moneyText,
            PlayerCompanyStockNewsBridgeService stockNewsBridgeService
    ) {
        this(playerRepository, companyRepository, newsRepository, incidentService,
                quarterlyRepository, null, moneyText, stockNewsBridgeService);
    }

    @Transactional
    public void recordMonthlyEvents(
            PlayerCompany company,
            CompanyMarketService.MarketSnapshot market,
            CompanyProductProjectService.ProjectMonthResult productResult,
            CompanyComputeConstructionService.ConstructionMonthResult constructionResult,
            CompanyServiceIncidentService.IncidentMonthResult incidentResult,
            Optional<CompanyQuarterlyReport> quarterlyReport
    ) {
        int month = company.getMarketMonthsProcessed();
        if (month % 3 == 0) {
            create(
                    company,
                    "market-" + month,
                    CompanyNewsCategory.MARKET,
                    "생성형 AI 시장 이용자 기반 확대",
                    "전체 AI 서비스 시장은 " + String.format("%,d명", market.totalMarketUsers())
                            + " 규모로 집계됐다. 시장 기준 벤치마크는 "
                            + String.format("%.1f점", market.marketBenchmark())
                            + "이며 경쟁사와 플레이어 기업의 제품력이 점유율을 나눠 갖고 있다.",
                    "AI산업동향",
                    month,
                    StockNewsDirection.NEUTRAL,
                    0,
                    0,
                    false
            );
        }
        if (productResult.completed()) {
            create(
                    company,
                    "product-" + month + "-" + productResult.notice(),
                    CompanyNewsCategory.PRODUCT,
                    company.getCompanyName() + ", " + productResult.notice(),
                    company.getServiceName() + "의 제품 개선 작업이 완료됐다. 개선 결과는 다음 월부터 "
                            + "제품 성능과 시장 경쟁력 계산에 반영된다.",
                    "회사 공시",
                    month,
                    StockNewsDirection.POSITIVE,
                    80,
                    1,
                    true
            );
        }
        if (constructionResult.completed()) {
            create(
                    company,
                    "infrastructure-" + month + "-" + constructionResult.notice(),
                    CompanyNewsCategory.INFRASTRUCTURE,
                    company.getCompanyName() + ", " + constructionResult.notice(),
                    "자체 연산망 공사를 마치고 처리용량을 정식 가동한다. 완공된 설비의 처리용량과 "
                            + "월 운영비는 이후 서비스 운영에 계속 반영된다.",
                    "회사 공시",
                    month,
                    StockNewsDirection.POSITIVE,
                    50,
                    1,
                    true
            );
        }
        if (incidentResult.generated()) {
            incidentService.incidents(company).stream().findFirst().ifPresent(incident -> create(
                    company,
                    "incident-" + incident.getId(),
                    CompanyNewsCategory.INCIDENT,
                    company.getCompanyName() + ", " + incident.getSeverity().getDisplayName() + " "
                            + incidentTitle(incident) + " 발생",
                    "회사 운영 과정에서 " + incidentTitle(incident) + "가 확인됐다. "
                            + "대응이 끝날 때까지 고객 계약과 서비스 처리능력에 영향을 줄 수 있다.",
                    "기업 운영실",
                    month,
                    StockNewsDirection.NEGATIVE,
                    incidentPriceImpact(incident.getSeverity()),
                    1,
                    true
            ));
        }
        quarterlyReport.ifPresent(report -> recordQuarterlyPerformance(company, report));
        recordRandomFieldEvent(company);
    }

    /** 매월 결산 시 생동감 있는 기업 현장 랜덤 뉴스·미니 이벤트(12종)를 발행하고 소폭 지표를 반영한다. */
    @Transactional
    public void recordRandomFieldEvent(PlayerCompany company) {
        int month = company.getMarketMonthsProcessed();
        if (month < 1 || company.isOperationsSuspended()) {
            return;
        }
        String eventKey = "field-event-" + month;
        if (newsRepository.findByCompanyAndEventKey(company, eventKey).isPresent()) {
            return;
        }
        int chanceRoll = Math.floorMod((int) (company.getId() * 37L + month * 53L), 100);
        if (chanceRoll >= 65) {
            return;
        }
        FieldEventSpec ev = selectStrategyAwareFieldEvent(company, month);
        company.applyDilemmaOutcome(
                ev.benchmarkDelta(), ev.stabilityDelta(), ev.securityDelta(),
                ev.completenessDelta(), ev.efficiencyDelta(), ev.techDebtDelta(),
                ev.brandDelta(), ev.marketingDelta()
        );
        create(
                company,
                eventKey,
                ev.category(),
                company.getCompanyName() + ", " + ev.headline(),
                ev.body() + " (" + ev.effectNote() + ")",
                ev.source(),
                month,
                ev.direction(),
                ev.priceBasisPoints(),
                1,
                true
        );
    }

    /** 상장 기업이 어닝콜에서 내건 영업이익 목표를 지켰는지 판정한다. 비교할 분기가 없거나 비상장이면 없다. */
    private Optional<GuidanceResult> guidanceResult(PlayerCompany company, CompanyQuarterlyReport report) {
        boolean listed = listingRepository != null && listingRepository.findByCompany(company)
                .map(listing -> listing.getStatus() == CompanyListingStatus.LISTED)
                .orElse(false);
        if (!listed || company.isOperationsSuspended()) {
            return Optional.empty();
        }
        List<CompanyQuarterlyReport> reports = quarterlyRepository.findByCompanyOrderByQuarterSequenceDesc(company);
        if (reports.size() < 2) {
            return Optional.empty();
        }
        CompanyQuarterlyReport previous = reports.get(1);
        long previousProfit = Math.max(1L, Math.abs(previous.getOperatingProfit()));
        String guidance = company.getEarningsGuidance();
        int targetPercent = switch (guidance) {
            case "CONSERVATIVE" -> 0;
            case "AGGRESSIVE" -> 15;
            default -> 5;
        };
        long target = previous.getOperatingProfit() + previousProfit * targetPercent / 100;
        long actual = report.getOperatingProfit();
        String goal = " 회사가 내건 목표는 영업이익 " + (targetPercent == 0 ? "유지" : targetPercent + "% 증가") + "였다.";
        if (actual >= target && actual > 0) {
            boolean aggressive = "AGGRESSIVE".equals(guidance);
            double brandGain = aggressive ? 5.0 : 3.5;
            company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, brandGain, 4.0);
            return Optional.of(new GuidanceResult(GUIDANCE_PREFIX + " 달성",
                    goal + " (브랜드 +" + brandGain + " · 마케팅 +4.0)", aggressive ? 280 : 180));
        }
        if (actual < target - previousProfit * 15 / 100) {
            company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, -2.5, -3.0);
            return Optional.of(new GuidanceResult(GUIDANCE_PREFIX + " 크게 미달", goal + " (브랜드 -2.5 · 마케팅 -3.0)", -220));
        }
        company.applyDilemmaOutcome(0, 0, 0, 0, 0, 0, 1.0, 0.0);
        return Optional.of(new GuidanceResult(GUIDANCE_PREFIX + "에 근접", goal + " (브랜드 +1.0)", 40));
    }

    private record GuidanceResult(String titleSuffix, String text, int priceBasisPoints) {
    }

    /** 주가 영향이 0인 소식은 회사 화면에만 남긴다. */
    @Transactional
    public void recordCustomCompanyNews(
            PlayerCompany company,
            String eventKey,
            CompanyNewsCategory category,
            String headline,
            String body,
            String source,
            StockNewsDirection direction,
            int priceBasisPoints
    ) {
        create(company, eventKey, category, headline, body, source,
                Math.max(1, company.getMarketMonthsProcessed()), direction, priceBasisPoints, 1, priceBasisPoints != 0);
    }

    private FieldEventSpec selectStrategyAwareFieldEvent(PlayerCompany company, int month) {
        int roll = Math.floorMod((int) (company.getId() * 19L + month * 29L), 100);
        // 35% 확률로 현재 회사의 가격 전략·포지셔닝에 연동된 전용 현장 뉴스 발생
        if (roll < 35) {
            if ("PREMIUM_MARGIN".equals(company.getPricingStrategy()) && roll < 18) {
                return new FieldEventSpec(CompanyNewsCategory.MARKET, "프리미엄 요금제 인상 피로감·일부 가격 저항",
                        "고가 요금제 정책에 대해 개인 구독자 커뮤니티에서 가격 부담 의견이 제기됐다.", "소비자 리포트",
                        StockNewsDirection.NEGATIVE, -35, 0, 0, 0, 0, 0, 0, -1.0, -3.5, "브랜드 -1.0 · 마케팅 -3.5");
            }
            if ("AGGRESSIVE_GROWTH".equals(company.getPricingStrategy()) && roll < 18) {
                return new FieldEventSpec(CompanyNewsCategory.MARKET, "파격 저가 요금제 입소문·신규 유입 폭주",
                        "가성비 AI 플랫폼으로 SNS 바이럴이 번지며 체험 이용자가 급증하고 있다.", "테크 트렌드",
                        StockNewsDirection.POSITIVE, 45, 0, -1, 0, 0, 0, 0, 2.0, 7.0, "마케팅 +7.0 · 브랜드 +2.0 · 안정성 -1");
            }
            if ("FOUNDATION_MODEL".equals(company.getStrategicPositioning())) {
                return new FieldEventSpec(CompanyNewsCategory.PRODUCT, "글로벌 AI 학회서 자사 파운데이션 모델 논문 주목",
                        "초격차 연구 노선의 성과가 국제 학계에서 인용되며 기술 브랜드가 상승했다.", "AI 학술 저널",
                        StockNewsDirection.POSITIVE, 55, 6, 0, 0, 0, 0, 0, 2.5, 0.0, "벤치마크 +6 · 브랜드 +2.5");
            }
            if ("ENTERPRISE_TRUST".equals(company.getStrategicPositioning())) {
                return new FieldEventSpec(CompanyNewsCategory.ENTERPRISE_DEMAND, "대형 금융·공공기관 보안 레퍼런스 호평",
                        "엔터프라이즈 신뢰 노선의 보안 체계가 기업 CIO들 사이에서 높은 평가를 받았다.", "B2B 산업 매체",
                        StockNewsDirection.POSITIVE, 50, 0, 2, 3, 0, 0, 0, 2.0, 0.0, "보안성 +3 · 안정성 +2 · 브랜드 +2.0");
            }
            if ("MASS_PLATFORM".equals(company.getStrategicPositioning())) {
                return new FieldEventSpec(CompanyNewsCategory.MARKET, "대중 플랫폼 생태계 앱 연동 건수 신기록",
                        "일반 이용자와 크리에이터들의 일상 활용 사례가 미디어에 대거 소개됐다.", "디지털 매거진",
                        StockNewsDirection.POSITIVE, 45, 0, 0, 0, 2, 0, 0, 2.0, 5.0, "완성도 +2 · 브랜드 +2.0 · 마케팅 +5.0");
            }
        }
        int idx = Math.floorMod((int) (company.getId() * 19L + month * 29L), FIELD_EVENTS.size());
        return FIELD_EVENTS.get(idx);
    }

    private record FieldEventSpec(
            CompanyNewsCategory category, String headline, String body, String source,
            StockNewsDirection direction, int priceBasisPoints,
            int benchmarkDelta, int stabilityDelta, int securityDelta,
            int completenessDelta, int efficiencyDelta, int techDebtDelta,
            double brandDelta, double marketingDelta, String effectNote
    ) {}

    private static final List<FieldEventSpec> FIELD_EVENTS = List.of(
            new FieldEventSpec(CompanyNewsCategory.PRODUCT, "개발자 커뮤니티서 자사 AI API 호평 확산",
                    "주요 개발자 포럼에서 응답 품질과 문서화에 대한 호평이 이어지고 있다.", "테크 미디어",
                    StockNewsDirection.POSITIVE, 40, 0, 0, 0, 0, 0, 0, 1.5, 4.0, "브랜드 +1.5 · 마케팅 +4.0"),
            new FieldEventSpec(CompanyNewsCategory.PRODUCT, "글로벌 AI 벤치마크 리더보드 상위권 진입",
                    "독립 평가 기관의 추론·코딩 벤치마크에서 자사 모델이 주목할 만한 점수를 기록했다.", "AI 연구 리포트",
                    StockNewsDirection.POSITIVE, 60, 5, 0, 0, 0, 0, 0, 2.0, 0.0, "벤치마크 +5 · 브랜드 +2.0"),
            new FieldEventSpec(CompanyNewsCategory.PRODUCT, "오픈소스 기여자 합류로 코드 품질 개선",
                    "외부 오픈소스 커뮤니티의 최적화 패치가 반영되며 내부 코드 구조가 한층 깔끔해졌다.", "엔지니어링 블로그",
                    StockNewsDirection.POSITIVE, 30, 0, 0, 0, 2, 0, -3, 0.0, 0.0, "완성도 +2 · 기술부채 -3"),
            new FieldEventSpec(CompanyNewsCategory.MARKET, "해외 테크 미디어 자사 AI 서비스 집중 조명",
                    "글로벌 IT 매체가 혁신 AI 서비스 특집 기사로 회사를 소개하며 인지도가 상승했다.", "해외 IT 매체",
                    StockNewsDirection.POSITIVE, 50, 0, 0, 0, 0, 0, 0, 1.5, 6.0, "마케팅 +6.0 · 브랜드 +1.5"),
            new FieldEventSpec(CompanyNewsCategory.PRODUCT, "사내 엔지니어링 블로그 화제·우수 인재 관심 증가",
                    "대규모 서빙 아키텍처 기술 포스트가 업계에서 공유되며 기술 신뢰도가 높아졌다.", "기술 홍보팀",
                    StockNewsDirection.POSITIVE, 30, 0, 2, 0, 2, 0, 0, 0.0, 0.0, "안정성 +2 · 완성도 +2"),
            new FieldEventSpec(CompanyNewsCategory.INFRASTRUCTURE, "대형 클라우드 파트너십 우수 최적화 사례 선정",
                    "효율적인 GPU 스케줄링 구조가 업계 모범 사례로 소개됐다.", "인프라 저널",
                    StockNewsDirection.POSITIVE, 40, 0, 0, 0, 0, 3, 0, 1.0, 0.0, "연산효율 +3 · 브랜드 +1.0"),
            new FieldEventSpec(CompanyNewsCategory.MARKET, "기업 고객 만족도 조사 업계 최상위권 기록",
                    "유료 구독자 및 B2B 고객 대상 설문에서 안정성과 응답 속도가 높은 평가를 받았다.", "시장 조사기관",
                    StockNewsDirection.POSITIVE, 50, 0, 1, 0, 0, 0, 0, 2.5, 0.0, "브랜드 +2.5 · 안정성 +1"),
            new FieldEventSpec(CompanyNewsCategory.INCIDENT, "신규 기능 트래픽 급증으로 일시적 응답 지연",
                    "화제성 유입이 몰리며 피크 시간대 일부 지연이 보고됐다.", "서비스 운영실",
                    StockNewsDirection.NEGATIVE, -30, 0, -2, 0, 0, 0, 0, 0.0, 3.0, "마케팅 +3.0 · 안정성 -2"),
            new FieldEventSpec(CompanyNewsCategory.COMPETITOR, "경쟁사 공격적 할인 공세로 이탈 압박 확대",
                    "주요 경쟁사가 프로모션을 확대하며 가격 민감 고객층의 경쟁이 치열해졌다.", "시장 속보",
                    StockNewsDirection.NEGATIVE, -40, 0, 0, 0, 0, 0, 0, -1.0, -3.0, "브랜드 -1.0 · 마케팅 -3.0"),
            new FieldEventSpec(CompanyNewsCategory.INCIDENT, "AI 학습데이터 개인정보 점검 권고 접수",
                    "관계 기관의 자율 보안 점검 권고에 따라 내부 감사 항목이 늘었다.", "규제 브리핑",
                    StockNewsDirection.NEGATIVE, -40, 0, 0, -2, 0, 0, 2, 0.0, 0.0, "보안성 -2 · 기술부채 +2"),
            new FieldEventSpec(CompanyNewsCategory.INFRASTRUCTURE, "GPU 수급 변동으로 추론 파이프라인 경고 감지",
                    "일부 클러스터 부하 편차로 추론 효율이 일시 저하됐다.", "인프라 관제",
                    StockNewsDirection.NEGATIVE, -30, 0, -1, 0, 0, -2, 0, 0.0, 0.0, "연산효율 -2 · 안정성 -1"),
            new FieldEventSpec(CompanyNewsCategory.PRODUCT, "레거시 모델 마이그레이션 일정 소폭 지연",
                    "구버전 API 호환성 유지 작업이 길어지며 기술부채가 소폭 누적됐다.", "AI개발팀",
                    StockNewsDirection.NEGATIVE, -20, 0, 0, 0, -1, 0, 3, 0.0, 0.0, "기술부채 +3 · 완성도 -1")
    );

    @Transactional
    public void recordQuarterlyPerformance(PlayerCompany company, CompanyQuarterlyReport report) {
        createPerformanceArticle(company, report, company.getMarketMonthsProcessed(), true);
    }

    @Transactional(readOnly = true)
    public List<CompanyNewsArticle> articles(PlayerCompany company) {
        return CompanyReadCache.forCompany(company.getId(), "newsArticlesTop80",
                () -> newsRepository.findTop80ByCompanyOrderByOccurredMarketMonthDescIdDesc(company));
    }

    /**
     * 기업뉴스 기능이 추가되기 전에 생성된 분기보고서도 뉴스에서 확인할 수 있게 시작 시 한 번 보완한다.
     * 화면 조회와 분리해 GET 요청이 데이터베이스를 변경하지 않도록 한다.
     */
    @Transactional
    public void backfillPerformanceArticles() {
        companyRepository.findAll().forEach(company ->
                quarterlyRepository.findByCompanyOrderByQuarterSequenceDesc(company)
                        .forEach(report -> {
                            createPerformanceArticle(
                                    company, report, report.getQuarterSequence() * 3, false);
                            repairPerformancePublication(company, report);
                        }));
    }

    @Transactional
    public boolean markRead(long playerId, long articleId) {
        var player = playerRepository.findByIdForUpdate(playerId).orElse(null);
        if (player == null) {
            return false;
        }
        PlayerCompany company = companyRepository.findByPlayer(player).orElse(null);
        if (company == null) {
            return false;
        }
        CompanyNewsArticle article = newsRepository.findById(articleId).orElse(null);
        if (article == null || !article.getCompany().getId().equals(company.getId())) {
            return false;
        }
        article.markRead();
        return true;
    }

    @Transactional
    public void recordDividendDecision(PlayerCompany company, CompanyQuarterlyReport report, long priceAdjustment) {
        Optional<CompanyNewsArticle> performanceArticle = newsRepository.findByCompanyAndEventKey(
                company, "performance-" + report.getQuarterSequence());
        if (performanceArticle.isPresent()) {
            long dividendPerShare = report.getSettledDividendPerShare();
            String mergedDecision = report.getDividendAmount() <= 0
                    ? "무배당으로 확정됐다."
                    : "배당성향 " + report.getDividendRate() + "% · 주당 "
                            + moneyText.format(dividendPerShare) + "으로 확정됐다.";
            performanceArticle.get().appendUpdate(
                    mergedDecision + " 배당총액은 " + moneyText.format(report.getDividendAmount()) + "이다.");
            stockNewsBridgeService.publishDividendUpdate(performanceArticle.get(),
                    report.getDividendDecidedElapsedDay(), priceAdjustment);
            return;
        }
        long dividendPerShare = report.getSettledDividendPerShare();
        String decision = report.getDividendAmount() <= 0
                ? "무배당"
                : "배당성향 " + report.getDividendRate() + "% · 주당 "
                        + moneyText.format(dividendPerShare);
        create(
                company,
                "dividend-" + report.getQuarterSequence(),
                CompanyNewsCategory.PERFORMANCE,
                company.getCompanyName() + " "
                        + FiscalQuarter.periodText(report, company.getPlayer()) + " 배당 결정",
                decision + "으로 확정됐다. 배당총액은 "
                        + moneyText.format(report.getDividendAmount()) + "이다.",
                "회사 공시",
                company.getMarketMonthsProcessed(),
                StockNewsDirection.NEUTRAL,
                0,
                0,
                false
        );
        newsRepository.findByCompanyAndEventKey(company, "dividend-" + report.getQuarterSequence())
                .ifPresent(article -> stockNewsBridgeService.publishDividendUpdate(article,
                        report.getDividendDecidedElapsedDay(), priceAdjustment));
    }

    /** IPO 신청 사실은 상장 전 기업 내부 뉴스에만 남긴다. */
    @Transactional
    public void recordIpoApplication(PlayerCompany company, com.game.buildingstory.domain.CompanyListing listing) {
        create(
                company,
                "ipo-application-" + listing.getApplicationSequence(),
                CompanyNewsCategory.FINANCE,
                company.getCompanyName() + ", 기업공개 절차 착수",
                "신주 " + listing.getSelectedOfferPercent() + "% 공모안을 선택하고 기업공개 준비를 시작했다. "
                        + "준비기간은 " + CompanyIpoPolicy.PREPARATION_MONTHS + "개월이며 준비비 "
                        + moneyText.format(listing.getPreparationCost()) + "은 반환되지 않는다.",
                "회사 공시",
                company.getMarketMonthsProcessed(),
                StockNewsDirection.NEUTRAL,
                0,
                0,
                false
        );
    }

    /** 준비 완료 사실은 최종 심사 대기 상태로 한 번만 기록한다. */
    @Transactional
    public void recordIpoReady(PlayerCompany company, com.game.buildingstory.domain.CompanyListing listing) {
        create(
                company,
                "ipo-ready-" + listing.getApplicationSequence(),
                CompanyNewsCategory.FINANCE,
                company.getCompanyName() + ", 기업공개 준비 완료",
                "기업공개 준비 절차를 마치고 최종 상장 심사를 기다린다. 상장 확정 시 최신 기업가치로 "
                        + "공모가와 법인 조달금을 다시 계산한다.",
                "회사 공시",
                company.getMarketMonthsProcessed(),
                StockNewsDirection.NEUTRAL,
                0,
                0,
                false
        );
    }

    /** 상장 완료 공시는 기업뉴스와 주식 뉴스에 함께 전달하되 추가 가격 충격은 주지 않는다. */
    @Transactional
    public void recordIpoListing(PlayerCompany company, com.game.buildingstory.domain.CompanyListing listing) {
        create(
                company,
                "ipo-listed-" + listing.getApplicationSequence(),
                CompanyNewsCategory.FINANCE,
                company.getCompanyName() + ", 주식시장 상장 완료",
                "공모가 " + String.format("%,d원", listing.getOfferPrice()) + "에 신주 "
                        + String.format("%,d주", listing.getNewShares()) + "를 발행해 법인자금 "
                        + moneyText.format(listing.getProceeds()) + "을 조달했다.",
                "회사 공시",
                company.getMarketMonthsProcessed(),
                StockNewsDirection.NEUTRAL,
                0,
                0,
                true
        );
    }

    private void create(
            PlayerCompany company,
            String eventKey,
            CompanyNewsCategory category,
            String title,
            String body,
            String source,
            int month,
            StockNewsDirection stockDirection,
            int stockPriceImpactBasisPoints,
            int stockDurationRefreshes,
            boolean publishToStockMarket
    ) {
        if (newsRepository.findByCompanyAndEventKey(company, eventKey).isPresent()) {
            return;
        }
        CompanyNewsArticle article = newsRepository.save(new CompanyNewsArticle(
                company, eventKey, category, title, body, source, month));
        if (publishToStockMarket) {
            stockNewsBridgeService.publish(
                    article,
                    stockDirection,
                    stockPriceImpactBasisPoints,
                    stockDurationRefreshes
            );
        }
    }

    private void createPerformanceArticle(
            PlayerCompany company,
            CompanyQuarterlyReport report,
            int month,
            boolean publishToStockMarket
    ) {
        String eventKey = "performance-" + report.getQuarterSequence();
        if (newsRepository.findByCompanyAndEventKey(company, eventKey).isPresent()) {
            return;
        }
        Optional<GuidanceResult> guidance = publishToStockMarket ? guidanceResult(company, report) : Optional.empty();
        int priceBasisPoints = guidance.map(GuidanceResult::priceBasisPoints).orElse(0);
        create(
                company,
                eventKey,
                CompanyNewsCategory.PERFORMANCE,
                company.getCompanyName() + " "
                        + FiscalQuarter.periodText(report, company.getPlayer()) + " 실적 확정"
                        + guidance.map(GuidanceResult::titleSuffix).orElse(""),
                "분기 매출 " + moneyText.format(report.getRevenue()) + ", 영업이익 "
                        + moneyText.format(report.getOperatingProfit()) + ", 순이익 "
                        + moneyText.format(report.getNetIncome())
                        + "으로 집계됐다." + guidance.map(GuidanceResult::text).orElse(""),
                "회사 공시",
                month,
                priceBasisPoints > 0 ? StockNewsDirection.POSITIVE
                        : priceBasisPoints < 0 ? StockNewsDirection.NEGATIVE : StockNewsDirection.NEUTRAL,
                priceBasisPoints,
                priceBasisPoints == 0 ? 0 : 1,
                publishToStockMarket
        );
    }

    private int incidentPriceImpact(com.game.buildingstory.domain.CompanyServiceIncidentSeverity severity) {
        return switch (severity) {
            case MINOR -> 60;
            case MAJOR -> 120;
            case CRITICAL -> 200;
        };
    }

    private void repairPerformancePublication(PlayerCompany company, CompanyQuarterlyReport report) {
        Optional<CompanyNewsArticle> performance = newsRepository.findByCompanyAndEventKey(
                company, "performance-" + report.getQuarterSequence());
        if (performance.isEmpty()) {
            return;
        }
        CompanyNewsArticle article = performance.get();
        int suffix = article.getTitle() == null ? -1 : article.getTitle().indexOf(GUIDANCE_PREFIX);
        article.revisePublication(
                company.getCompanyName() + " "
                        + FiscalQuarter.periodText(report, company.getPlayer()) + " 실적 확정"
                        + (suffix < 0 ? "" : article.getTitle().substring(suffix)),
                article.getBody(),
                report.getQuarterSequence() * 3,
                performanceElapsedDay(company, report)
        );
        newsRepository.findByCompanyAndEventKey(company, "dividend-" + report.getQuarterSequence())
                .ifPresent(dividend -> {
                    article.mergeUpdate(dividend);
                    newsRepository.delete(dividend);
                });
    }

    private int performanceElapsedDay(PlayerCompany company, CompanyQuarterlyReport report) {
        int currentDay = company.getPlayer().getElapsedDays();
        if (report.getPublishedElapsedDay() > 0) {
            return Math.min(currentDay, report.getPublishedElapsedDay());
        }
        int periodIndex = Math.max(0, report.getEndingPeriodIndex());
        int year = periodIndex / 12 + 1;
        int month = periodIndex % 12 + 1;
        int establishedDay = GameCalendar.day(company.getEstablishedElapsedDay());
        int day = Math.min(establishedDay, GameCalendar.daysInMonth(month));
        return Math.min(currentDay, GameCalendar.elapsedDay(year, month, day));
    }

    private String incidentTitle(com.game.buildingstory.domain.CompanyServiceIncident incident) {
        if (incident.isSecurityIncident()) {
            return "보안사고";
        }
        return incident.isComputeIncident() ? "연산장비 장애" : "서비스 장애";
    }
}
