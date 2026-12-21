package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.CompanyHeadquarters;
import com.game.buildingstory.domain.CompanyNewsCategory;
import com.game.buildingstory.domain.CompanyOverseasRegion;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.CompanyHeadquartersRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Step C: 살아있는 경쟁사(프론티어AI · 모두AI · 트러스트랩) 사옥 증축 · 해외 거점 선점 레이스 · 플레이어 맞대응 서비스.
 * - 분기별 1회 쿨다운과 소폭 건전 부스트로 불공정한 억까 없이 '진짜 경쟁하는 느낌'을 제공한다.
 */
@Service
public class CompanyRivalDynamicsService {

    private final CompanyCompetitorRepository competitorRepository;
    private final CompanyHeadquartersRepository hqRepository;
    private final CompanyNewsService newsService;

    public CompanyRivalDynamicsService(
            CompanyCompetitorRepository competitorRepository,
            CompanyHeadquartersRepository hqRepository,
            @Lazy CompanyNewsService newsService
    ) {
        this.competitorRepository = competitorRepository;
        this.hqRepository = hqRepository;
        this.newsService = newsService;
    }

    public record RivalBoardItem(
            String key,
            String name,
            int hqLevel,
            String branchesText,
            int benchmark,
            String shareText,
            String statusLabel,
            String statusTone
    ) {}

    /** 사옥 세계지도 하단 경쟁사 3사 실시간 사옥·거점·우열 현황 (CompanyReadCache 재사용, 추가 SQL 0). */
    @Transactional(readOnly = true)
    public List<RivalBoardItem> rivalBoard(PlayerCompany company) {
        if (company == null || company.getId() == null) {
            return List.of();
        }
        List<CompanyCompetitor> rivals = CompanyReadCache.forCompany(company.getId(), "companyCompetitors",
                () -> competitorRepository.findByCompanyOrderById(company));
        int myBench = company.getPrototypeBenchmark();
        double myShare = company.getMarketShare();
        return rivals.stream().map(c -> {
            List<String> cities = new java.util.ArrayList<>();
            for (CompanyOverseasRegion r : CompanyOverseasRegion.values()) {
                if (c.hasOpenedRegion(r)) {
                    cities.add(r.getCityName().replace(" 지사", "").replace(" 허브", ""));
                }
            }
            String branchesText = cities.isEmpty() ? "본사 단독" : String.join(" · ", cities);
            boolean benchLead = myBench >= c.getBenchmark();
            boolean shareLead = myShare >= c.getMarketShare();
            String statusLabel;
            String statusTone;
            if (benchLead && shareLead) {
                statusLabel = "우리 우세";
                statusTone = "good";
            } else if (benchLead || shareLead) {
                statusLabel = "접전 중";
                statusTone = "warn";
            } else {
                statusLabel = "추격 중";
                statusTone = "danger";
            }
            return new RivalBoardItem(
                    c.getCompetitorKey(),
                    c.getName(),
                    c.getHeadquartersLevel(),
                    branchesText,
                    c.getBenchmark(),
                    String.format("%.1f%%", c.getMarketShare()),
                    statusLabel,
                    statusTone
            );
        }).toList();
    }

    /** 특정 해외 거점에 이미 입주한 경쟁사 이름 목록 (CompanyReadCache 사용, N+1 없음). */
    @Transactional(readOnly = true)
    public List<String> rivalNamesInRegion(PlayerCompany company, CompanyOverseasRegion region) {
        if (company == null || company.getId() == null || region == null) {
            return List.of();
        }
        List<CompanyCompetitor> rivals = CompanyReadCache.forCompany(company.getId(), "companyCompetitors",
                () -> competitorRepository.findByCompanyOrderById(company));
        return rivals.stream()
                .filter(c -> c.hasOpenedRegion(region))
                .map(CompanyCompetitor::getName)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isFirstMoverInRegion(PlayerCompany company, CompanyOverseasRegion region) {
        return rivalNamesInRegion(company, region).isEmpty();
    }

    /** 월간 정산 직후 호출: 경쟁사 사옥/해외 거점 확장 + 플레이어 성장/추월에 대한 경쟁사 맞대응. */
    @Transactional
    public void processMonth(
            PlayerCompany company,
            CompanyHeadquarters hq
    ) {
        if (company == null || company.isOperationsSuspended()) {
            return;
        }
        int months = company.getMarketMonthsProcessed();
        if (months <= 0) {
            return;
        }
        List<CompanyCompetitor> rivals = competitorRepository.findByCompanyOrderById(company);
        if (rivals.isEmpty()) {
            return;
        }
        int currentQuarter = Math.max(1, (months - 1) / 3 + 1);
        String latestAlert = null;

        // 1) 분기마다 경쟁사 사옥 증축 & 시그니처 해외 거점 진출
        if (months % 3 == 0) {
            int targetHqLv = months >= 108 ? 5 : (months >= 72 ? 4 : (months >= 42 ? 3 : (months >= 18 ? 2 : 1)));
            for (CompanyCompetitor rival : rivals) {
                if (rival.promoteHeadquarters(targetHqLv)) {
                    newsService.recordCustomCompanyNews(
                            company,
                            "rival-hq-" + rival.getCompetitorKey() + "-lv" + targetHqLv,
                            CompanyNewsCategory.MARKET,
                            "[경쟁사 동향] " + rival.getName() + ", 본사 사옥 Lv." + targetHqLv + " 확장 이전",
                            rival.getName() + "가 글로벌 AI 경쟁력 강화를 위해 본사 사옥을 Lv." + targetHqLv + " 규모로 확장했습니다.",
                            "경쟁사 사옥",
                            StockNewsDirection.NEUTRAL,
                            0
                    );
                }
                CompanyOverseasRegion dueRegion = nextScheduledRegionForRival(rival.getCompetitorKey(), months);
                if (dueRegion != null && rival.openRegion(dueRegion)) {
                    String alert = "대표님, " + rival.getName() + "가 " + dueRegion.getCityName()
                            + " 거점을 공식 개설했습니다! 사옥 탭에서 글로벌 진출 현황을 확인해 보세요.";
                    latestAlert = alert;
                    newsService.recordCustomCompanyNews(
                            company,
                            "rival-branch-" + rival.getCompetitorKey() + "-" + dueRegion.name(),
                            CompanyNewsCategory.MARKET,
                            "[글로벌 경쟁] " + rival.getName() + ", " + dueRegion.getCityName() + " 거점 공식 개소",
                            rival.getName() + "가 " + dueRegion.getCityName() + "(" + dueRegion.getRegionLabel()
                                    + ")에 해외 사옥을 열며 글로벌 선점 경쟁이 본격화됐습니다.",
                            "경쟁사 진출",
                            StockNewsDirection.NEUTRAL,
                            0
                    );
                }
            }
        }

        // 2) 플레이어 추월에 반응하는 경쟁사 맞대응 (연 1회=4분기 쿨다운 + 상한 캡으로 무한 복리 억까 방지)
        for (CompanyCompetitor rival : rivals) {
            if (currentQuarter < rival.getLastReactionQuarter() + 4) {
                continue;
            }
            boolean triggered = false;
            switch (rival.getCompetitorKey()) {
                case "frontier" -> {
                    boolean overtaken = company.getPrototypeBenchmark() > rival.getBenchmark();
                    if (overtaken && months >= 12 && rival.getBenchmark() < 2_600) {
                        rival.improveBenchmarkCapped(0.015, 2_600);
                        rival.markReactedInQuarter(currentQuarter);
                        latestAlert = "대표님! 우리 회사의 기술 선도에 맞서 프론티어AI가 차세대 모델 업데이트로 반격했습니다.";
                        newsService.recordCustomCompanyNews(
                                company,
                                "rival-react-frontier-q" + currentQuarter,
                                CompanyNewsCategory.MARKET,
                                "[경쟁 속보] 프론티어AI, 차세대 모델 긴급 발표로 기술 맞대응",
                                company.getCompanyName() + "의 빠른 기술 선도에 대응해 프론티어AI가 벤치마크 성능을 끌어올렸습니다.",
                                "라이벌 맞대응",
                                StockNewsDirection.NEUTRAL,
                                0
                        );
                        triggered = true;
                    }
                }
                case "popular" -> {
                    boolean overtaken = company.getMarketShare() > rival.getMarketShare();
                    if (overtaken && months >= 12 && rival.getMarketing() < 95.0) {
                        rival.boostMarketingCapped(2.5, 95.0);
                        rival.markReactedInQuarter(currentQuarter);
                        latestAlert = "대표님! 모두AI가 점유율 방어를 위해 아시아 대규모 마케팅 프로모션을 시작했습니다.";
                        newsService.recordCustomCompanyNews(
                                company,
                                "rival-react-popular-q" + currentQuarter,
                                CompanyNewsCategory.MARKET,
                                "[경쟁 속보] 모두AI, 대규모 마케팅 공세로 점유율 방어 착수",
                                company.getCompanyName() + "의 시장 선도에 맞서 모두AI가 공격적인 프로모션을 전개하고 있습니다.",
                                "라이벌 맞대응",
                                StockNewsDirection.NEUTRAL,
                                0
                        );
                        triggered = true;
                    }
                }
                default -> {
                    boolean overtaken = company.getMarketShare() > rival.getMarketShare();
                    if (overtaken && months >= 12 && rival.getSecurity() < 95) {
                        rival.improveSecurityCapped(2, 95);
                        rival.markReactedInQuarter(currentQuarter);
                        latestAlert = "대표님! 트러스트랩이 유럽·기업 고객 방어를 위해 보안 표준 강화 캠페인을 발표했습니다.";
                        newsService.recordCustomCompanyNews(
                                company,
                                "rival-react-trust-q" + currentQuarter,
                                CompanyNewsCategory.MARKET,
                                "[경쟁 속보] 트러스트랩, 엔터프라이즈 보안 표준 강화 발표",
                                company.getCompanyName() + "의 성장에 대응해 트러스트랩이 신뢰·보안 역량을 끌어올렸습니다.",
                                "라이벌 맞대응",
                                StockNewsDirection.NEUTRAL,
                                0
                        );
                        triggered = true;
                    }
                }
            }
            if (triggered) {
                break; // 한 달에 최대 1개 라이벌 맞대응만 발생 (피로도 방지)
            }
        }

        // 3) 분기별 업계 1위(점유율·벤치마크) 달성/수성 헤드라인 속보 (순수 몰입 연출, 밸런스 수치 불변)
        if (months >= 6 && months % 3 == 0) {
            boolean shareFirst = rivals.stream().allMatch(r -> company.getMarketShare() > r.getMarketShare());
            boolean benchFirst = rivals.stream().allMatch(r -> company.getPrototypeBenchmark() > r.getBenchmark());
            if (shareFirst && benchFirst) {
                newsService.recordCustomCompanyNews(
                        company,
                        "rival-rank-crown-q" + currentQuarter,
                        CompanyNewsCategory.MARKET,
                        "[업계 1위] " + company.getCompanyName() + ", 점유율·AI 벤치마크 동시 1위 석권!",
                        company.getCompanyName() + "가 프론티어AI·모두AI·트러스트랩 3사를 모두 제치고 글로벌 AI 시장 선두를 굳히고 있습니다.",
                        "업계 순위",
                        StockNewsDirection.POSITIVE,
                        0
                );
            } else if (shareFirst) {
                newsService.recordCustomCompanyNews(
                        company,
                        "rival-rank-share-q" + currentQuarter,
                        CompanyNewsCategory.MARKET,
                        "[점유율 1위] " + company.getCompanyName() + ", 글로벌 AI 시장 점유율 선두!",
                        company.getCompanyName() + "가 경쟁 3사를 앞서며 시장 점유율 1위를 기록 중입니다.",
                        "업계 순위",
                        StockNewsDirection.POSITIVE,
                        0
                );
            }
        }

        competitorRepository.saveAll(rivals);
        if (latestAlert != null && hq != null) {
            hq.recordRivalAlert(latestAlert, months);
            hqRepository.save(hq);
        }
    }

    private CompanyOverseasRegion nextScheduledRegionForRival(String competitorKey, int months) {
        return switch (competitorKey) {
            case "frontier" -> months >= 48 ? CompanyOverseasRegion.LONDON
                    : (months >= 18 ? CompanyOverseasRegion.SILICON_VALLEY : null);
            case "popular" -> months >= 42 ? CompanyOverseasRegion.SINGAPORE
                    : (months >= 15 ? CompanyOverseasRegion.TOKYO : null);
            default -> months >= 54 ? CompanyOverseasRegion.TOKYO
                    : (months >= 24 ? CompanyOverseasRegion.LONDON : null);
        };
    }
}
