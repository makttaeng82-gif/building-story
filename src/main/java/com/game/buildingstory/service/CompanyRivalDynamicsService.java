package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.CompanyHeadquarters;
import com.game.buildingstory.domain.CompanyMonthlySettlement.Change;
import com.game.buildingstory.domain.CompanyMonthlySettlement.ChangeState;
import com.game.buildingstory.domain.CompanyNewsCategory;
import com.game.buildingstory.domain.CompanyOverseasRegion;
import com.game.buildingstory.domain.CompanyRivalRecord;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.repo.CompanyCompetitorRepository;
import com.game.buildingstory.repo.CompanyHeadquartersRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 경쟁사(프론티어AI · 모두AI · 트러스트랩)가 스스로 움직이는 부분.
 * 분기마다 성패가 갈리고, 세대가 바뀌면 흐름이 달라지며, 우리가 앞서면 공세를 편다.
 */
@Service
public class CompanyRivalDynamicsService {

    private final CompanyCompetitorRepository competitorRepository;
    private final CompanyHeadquartersRepository hqRepository;
    private final CompanyNewsService newsService;
    private final CompanyRivalInfoService infoService;
    private static final String SETBACK_LABEL = "개발 차질 수습 중";

    private final Random random = new Random();

    public CompanyRivalDynamicsService(
            CompanyCompetitorRepository competitorRepository,
            CompanyHeadquartersRepository hqRepository,
            @Lazy CompanyNewsService newsService,
            CompanyRivalInfoService infoService
    ) {
        this.competitorRepository = competitorRepository;
        this.hqRepository = hqRepository;
        this.newsService = newsService;
        this.infoService = infoService;
    }

    public record RivalBoardItem(
            String key,
            String name,
            int hqLevel,
            String branchesText,
            int benchmark,
            String shareText,
            String statusLabel,
            String statusTone,
            String moveText,
            boolean weakened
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
            String branchesText = branchesText(c);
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
                    statusTone,
                    c.moveLabelAt(company.getMarketMonthsProcessed() + 1),
                    c.boostAt(company.getMarketMonthsProcessed() + 1) <= 0
            );
        }).toList();
    }

    private static String branchesText(CompanyCompetitor rival) {
        List<String> cities = new ArrayList<>();
        for (CompanyOverseasRegion region : CompanyOverseasRegion.values()) {
            if (rival.hasOpenedRegion(region)) {
                cities.add(region.getCityName().replace(" 지사", "").replace(" 허브", ""));
            }
        }
        return cities.isEmpty() ? "본사 단독" : String.join(" · ", cities);
    }

    /** 사옥 단계와 해외 거점 한 줄. */
    public static String homeText(CompanyCompetitor rival) {
        return "Lv." + rival.getHeadquartersLevel() + " · " + branchesText(rival);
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
                            CompanyRivalPolicy.josa(rival.getName(), "이", "가") + " 글로벌 AI 경쟁력 강화를 위해 본사 사옥을 Lv." + targetHqLv + " 규모로 확장했습니다.",
                            "경쟁사 사옥",
                            StockNewsDirection.NEUTRAL,
                            0
                    );
                }
                CompanyOverseasRegion dueRegion = nextScheduledRegionForRival(rival.getCompetitorKey(), months);
                if (dueRegion != null && rival.openRegion(dueRegion)) {
                    String alert = "대표님, " + CompanyRivalPolicy.josa(rival.getName(), "이", "가") + " " + dueRegion.getCityName()
                            + " 거점을 공식 개설했습니다! 사옥 탭에서 글로벌 진출 현황을 확인해 보세요.";
                    latestAlert = alert;
                    newsService.recordCustomCompanyNews(
                            company,
                            "rival-branch-" + rival.getCompetitorKey() + "-" + dueRegion.name(),
                            CompanyNewsCategory.MARKET,
                            "[글로벌 경쟁] " + rival.getName() + ", " + dueRegion.getCityName() + " 거점 공식 개소",
                            CompanyRivalPolicy.josa(rival.getName(), "이", "가") + " " + dueRegion.getCityName() + "(" + dueRegion.getRegionLabel()
                                    + ")에 해외 사옥을 열며 글로벌 선점 경쟁이 본격화됐습니다.",
                            "경쟁사 진출",
                            StockNewsDirection.NEUTRAL,
                            0
                    );
                }
            }
        }

        // 분기 실패가 새 상태로 덮어쓰기 전에 이번 달 끝난 승부를 읽어 둔다.
        List<String> finished = finishedMoves(company, rivals, months);

        // 2) 분기 성패와 세대 교체. 정산이 끝난 뒤 오르내려 다음 달 점유율부터 작용한다.
        Map<String, CompanyRivalPolicy.Quarter> quarters = new HashMap<>();
        if (months % 3 == 0) {
            double topShare = Math.max(company.getMarketShare(),
                    rivals.stream().mapToDouble(CompanyCompetitor::getMarketShare).max().orElse(0));
            for (CompanyCompetitor rival : rivals) {
                quarters.put(rival.getCompetitorKey(), advanceQuarter(company, rival, rival.getMarketShare() >= topShare, months));
            }
            if (months % CompanyRivalPolicy.GENERATION_MONTHS == 0) {
                openGeneration(company, rivals, months);
            }
        }

        // 3) 끝난 공세의 결과, 새 공세, 순위 변화. 뒤에 적은 소식일수록 중요해 화면 한 줄을 차지한다.
        finished.forEach(text -> company.getRivalRecord().announce(text, months));
        announceRivalSwap(company, rivals, months);
        String attack = attackLeader(company, rivals, months, currentQuarter);
        if (attack == null) {
            attack = checkOurGrowth(company, rivals, months, currentQuarter);
        }
        if (attack != null) {
            latestAlert = attack;
        }
        infoService.settle(company, rivals, quarters, months);
        String valueRank = recordValueRank(company, rivals, months);
        if (valueRank != null) {
            latestAlert = valueRank;
        }
        String rank = recordRank(company, rivals, months);
        if (rank != null) {
            latestAlert = rank;
        }
        String award = holdAward(company, rivals, months);
        if (award != null) {
            latestAlert = award;
        }
        provoke(company, rivals, months);

        competitorRepository.saveAll(rivals);
        if (latestAlert != null && hq != null) {
            hq.recordRivalAlert(latestAlert, months);
            hqRepository.save(hq);
        }
    }

    /** 12월에는 올해의 AI 기업을 뽑고, 11월에는 지금 순위를 미리 알린다. 그달의 다른 큰 소식은 11월 예고가 가리지 않는다. */
    private String holdAward(PlayerCompany company, List<CompanyCompetitor> rivals, int months) {
        int month = company.getPlayer().getMonth();
        int year = company.getPlayer().getYear();
        var record = company.getRivalRecord();
        if (months < CompanyAward.READY_MONTHS) {
            return null;
        }
        if (month == CompanyAward.MONTH - 1 && record.headlineWithin(months, 0).isEmpty()) {
            var standings = CompanyAward.standings(company, rivals, month);
            int rank = 1 + standings.indexOf(standings.stream().filter(CompanyAward.Entry::ours).findFirst().orElseThrow());
            record.announce("다음 달 올해의 AI 기업 발표, 우리는 지금 " + rank + "위", months);
            return null;
        }
        if (month != CompanyAward.MONTH || !record.awards().isEmpty() && record.awards().getLast().year() == year) {
            return null;
        }
        var standings = CompanyAward.standings(company, rivals, CompanyAward.MONTH);
        var winner = standings.getFirst();
        record.recordAward(year, standings.stream().map(entry -> new CompanyRivalRecord.AwardScore(entry.key(), entry.total())).toList(), winner.ours());
        if (winner.ours()) {
            company.adjustBrandScore(CompanyAward.WIN_BRAND);
            PhoneRecords.first(company.getPlayer(), PhoneRecords.First.AWARD);
        }
        String title = winner.name() + ", " + year + "년 차 올해의 AI 기업 대상";
        record.announce(title, months);
        newsService.recordCustomCompanyNews(company, "ai-award-y" + year, CompanyNewsCategory.COMPETITOR, title,
                standings.stream().map(entry -> entry.name() + " " + entry.total() + "점").collect(java.util.stream.Collectors.joining(", "))
                        + (winner.ours() ? ". 수상 소식에 우리 브랜드가 " + (int) CompanyAward.WIN_BRAND + " 올랐습니다." : "."),
                "올해의 AI 기업", StockNewsDirection.NEUTRAL, 0);
        return winner.ours() ? "대표님! 우리가 올해의 AI 기업 대상을 받았어요!"
                : "대표님, 올해의 AI 기업 대상은 " + winner.name() + "에 돌아갔어요.";
    }

    /** 이번 정산 카드에 적을 경쟁사 소식. 지난달에 고른 대응은 그 뒤의 점유율과 함께 한 번만 적는다. */
    @Transactional
    public List<Change> settlementChanges(PlayerCompany company) {
        List<Change> changes = new ArrayList<>();
        var record = company.getRivalRecord();
        String response = record.takeResponse();
        var history = record.shareHistory();
        if (!response.isEmpty() && history.size() >= 2) {
            changes.add(new Change(ChangeState.APPLIED, response, String.format("우리 점유율 %.1f%% → %.1f%%",
                    history.get(history.size() - 2).getFirst(), history.getLast().getFirst())));
        }
        String headline = record.headlineWithin(company.getMarketMonthsProcessed(), 0);
        if (!headline.isEmpty()) {
            changes.add(new Change(ChangeState.AUTO, "업계 판도", headline));
        }
        return changes;
    }

    private CompanyRivalPolicy.Quarter advanceQuarter(PlayerCompany company, CompanyCompetitor rival, boolean leading, int months) {
        String key = rival.getCompetitorKey();
        var quarter = CompanyRivalPolicy.quarter(key, CompanyRivalPolicy.leaderPenalty(leading, rival.getMarketShare()), random.nextInt(100));
        rival.advanceQuarter(CompanyRivalPolicy.growth(key, quarter));
        String title = switch (quarter) {
            case BREAKTHROUGH -> switch (key) {
                case "frontier" -> "프론티어AI, 추론 성능 크게 끌어올린 새 모델 공개";
                case "popular" -> "모두AI, 이용자가 몰린 새 기능으로 돌풍";
                default -> "트러스트랩, 대기업이 줄 서는 보안 특화 모델 출시";
            };
            case SETBACK -> setbackTitle(key);
            default -> null;
        };
        if (title == null) {
            return quarter;
        }
        boolean setback = quarter == CompanyRivalPolicy.Quarter.SETBACK;
        boolean weakened = setback && rival.boostAt(months + 1) == 0;
        if (weakened) {
            rival.startMove(SETBACK_LABEL, CompanyRivalPolicy.SETBACK_SCORE,
                    months + CompanyRivalPolicy.SETBACK_MONTHS, company.getMarketShare());
            offerCard(company, rival, CompanyRivalCardService.OPENING, months);
        }
        company.getRivalRecord().announce(title, months);
        newsService.recordCustomCompanyNews(company, "rival-quarter-" + key + "-m" + months,
                CompanyNewsCategory.COMPETITOR, title,
                setback ? rival.getName() + "의 기술 점수가 내려갔습니다." + (weakened ? " 몇 달 동안 경쟁력도 약해집니다." : "")
                        : rival.getName() + "의 기술 점수가 예상보다 크게 올랐습니다.",
                "경쟁사 동향", StockNewsDirection.NEUTRAL, 0);
        return quarter;
    }

    static String setbackTitle(String key) {
        return switch (key) {
            case "frontier" -> "프론티어AI, 차세대 모델 출시 연기";
            case "popular" -> "모두AI, 새 기능 오류로 개편 철회";
            default -> "트러스트랩, 인증 재심사로 신제품 출시 중단";
        };
    }

    /** 새 기술 세대마다 앞서가는 회사와 뒤처지는 회사가 갈린다. */
    private void openGeneration(PlayerCompany company, List<CompanyCompetitor> rivals, int months) {
        List<Integer> trends = new ArrayList<>(CompanyRivalPolicy.GENERATION_TRENDS);
        Collections.shuffle(trends, random);
        String leader = "";
        String laggard = "";
        for (int i = 0; i < rivals.size(); i++) {
            int trend = trends.get(i % trends.size());
            rivals.get(i).changeGenerationTrend(trend);
            if (trend > 0) leader = rivals.get(i).getName();
            if (trend < 0) laggard = rivals.get(i).getName();
        }
        String title = "AI 기술 세대 교체 · " + leader + " 앞서고 " + laggard + " 뒤처져";
        company.getRivalRecord().announce(title, months);
        newsService.recordCustomCompanyNews(company, "rival-generation-m" + months, CompanyNewsCategory.AI_MARKET, title,
                "새로운 모델 구조가 자리 잡으면서 " + leader + "의 개발이 빨라지고 " + CompanyRivalPolicy.josa(laggard, "은", "는") + " 기존 구조를 바꾸느라 느려졌습니다. "
                        + "이 흐름은 다음 세대 교체까지 이어집니다.", "AI산업동향", StockNewsDirection.NEUTRAL, 0);
    }

    private List<String> finishedMoves(PlayerCompany company, List<CompanyCompetitor> rivals, int months) {
        return rivals.stream()
                .filter(rival -> Integer.valueOf(months).equals(rival.getBoostUntilMonth()) && rival.getMoveShareBefore() != null)
                .map(rival -> {
                    String result = String.format("점유율 %.1f%% → %.1f%%", rival.getMoveShareBefore(), company.getMarketShare());
                    // 우리가 손대지 않은 상대의 차질은 승부로 치지 않는다.
                    if (SETBACK_LABEL.equals(rival.moveLabelAt(months))) {
                        return CompanyRivalPolicy.josa(rival.getName(), "이", "가") + " 차질을 수습했습니다 · 그동안 우리 " + result;
                    }
                    boolean won = company.getMarketShare() >= rival.getMoveShareBefore();
                    rival.recordDuel(won, result);
                    return won ? CompanyRivalPolicy.josa(rival.getName(), "과", "와") + "의 승부에서 이겼습니다 · 우리 " + result
                            : rival.getName() + "에 밀렸습니다 · 우리 " + result;
                })
                .toList();
    }

    /** 상장한 뒤의 시가총액 순위. 석 달도 못 간 뒤집힘은 화면 한 줄로만 남긴다. */
    private String recordValueRank(PlayerCompany company, List<CompanyCompetitor> rivals, int months) {
        var ours = infoService.ourValue(company);
        if (!ours.listed()) {
            return null;
        }
        List<CompanyCompetitor> above = rivals.stream().filter(rival -> rival.getMarketValue() > ours.amount())
                .sorted(Comparator.comparingLong(CompanyCompetitor::getMarketValue)).toList();
        int rank = above.size() + 1;
        var change = company.getRivalRecord().recordValueRank(rank, months);
        if (change == null) {
            return null;
        }
        boolean up = rank < change.before();
        CompanyCompetitor rival = up ? rivals.stream().filter(item -> item.getMarketValue() <= ours.amount())
                .max(Comparator.comparingLong(CompanyCompetitor::getMarketValue)).orElseThrow() : above.getFirst();
        String title = up ? CompanyRivalPolicy.josa(rival.getName(), "을", "를") + " 제치고 시가총액 " + rank + "위에 올랐습니다"
                : rival.getName() + "에 밀려 시가총액 " + rank + "위가 됐습니다";
        company.getRivalRecord().announce(title, months);
        if (change.months() < 3) {
            return null;
        }
        company.getRivalRecord().recordRankNews(up, title, months);
        return "대표님! " + title + ".";
    }

    /** 기자가 전할 상대: 전략 노선의 맞수, 없으면 싸움을 걸어온 곳, 그다음은 점유율이 가장 높은 곳. */
    private void provoke(PlayerCompany company, List<CompanyCompetitor> rivals, int months) {
        String key = switch (company.getStrategicPositioning()) {
            case "FOUNDATION_MODEL" -> "frontier";
            case "MASS_PLATFORM" -> "popular";
            case "ENTERPRISE_TRUST" -> "trust";
            default -> "";
        };
        CompanyCompetitor rival = rivals.stream().filter(item -> key.equals(item.getCompetitorKey())).findFirst()
                .or(() -> rivals.stream().filter(item -> item.boostAt(months + 1) > 0).findFirst())
                .orElseGet(() -> rivals.stream().max(Comparator.comparingDouble(CompanyCompetitor::getMarketShare)).orElseThrow());
        company.getRivalRecord().provoke(rival.getCompetitorKey(),
                CompanyRivalLines.provocation(company, rival, CompanyRivalLines.situation(company, rival, months + 1)));
    }

    /** 앞서가는 우리를 끌어내리려는 공세. 회사마다 1년에 한 번, 한 달에 한 곳만 움직인다. */
    private String attackLeader(PlayerCompany company, List<CompanyCompetitor> rivals, int months, int currentQuarter) {
        if (months < 12) {
            return null;
        }
        CompanyCompetitor rival = rivals.stream()
                .filter(item -> currentQuarter >= item.getLastReactionQuarter() + 4)
                .filter(item -> item.boostAt(months + 1) == 0)
                .filter(item -> CompanyRivalPolicy.provoked(company, item))
                .max(Comparator.comparingDouble(CompanyCompetitor::getMarketShare)).orElse(null);
        if (rival == null) {
            return null;
        }
        String key = rival.getCompetitorKey();
        return startAttack(company, rival, CompanyRivalPolicy.attack(key), attackLabel(key), attackTitle(key),
                CompanyRivalCardService.ATTACK, "따라잡으려는", months, currentQuarter);
    }

    /** 1위가 아니어도 우리가 빠르게 크면 바로 위에 있는 회사가 견제한다. 앞선 회사가 없으면 가장 큰 곳이 나선다. */
    private String checkOurGrowth(PlayerCompany company, List<CompanyCompetitor> rivals, int months, int currentQuarter) {
        var history = company.getRivalRecord().shareHistory();
        if (months < CompanyRivalPolicy.CHECK_FROM_MONTH || history.size() < CompanyRivalPolicy.CHECK_GROWTH_MONTHS
                || company.getMarketShare() - history.get(history.size() - CompanyRivalPolicy.CHECK_GROWTH_MONTHS).getFirst()
                < CompanyRivalPolicy.CHECK_GROWTH) {
            return null;
        }
        CompanyCompetitor rival = rivals.stream().filter(item -> item.getMarketShare() > company.getMarketShare())
                .min(Comparator.comparingDouble(CompanyCompetitor::getMarketShare))
                .orElseGet(() -> rivals.stream().max(Comparator.comparingDouble(CompanyCompetitor::getMarketShare)).orElseThrow());
        if (rival.boostAt(months + 1) != 0 || currentQuarter < rival.getLastReactionQuarter() + 4 && rival.getLastReactionQuarter() > 0) {
            return null;
        }
        return startAttack(company, rival, CompanyRivalPolicy.attack(rival.getCompetitorKey()).asCheck(), "우리 견제 중",
                checkTitle(rival.getCompetitorKey()), CompanyRivalCardService.CHECK, "견제하려는", months, currentQuarter);
    }

    private String startAttack(PlayerCompany company, CompanyCompetitor rival, CompanyRivalPolicy.Attack attack, String label, String title,
                               String cardKind, String purpose, int months, int currentQuarter) {
        String key = rival.getCompetitorKey();
        rival.markReactedInQuarter(currentQuarter);
        rival.startMove(label, attack.score(), months + attack.months(), company.getMarketShare());
        boolean asked = offerCard(company, rival, cardKind, months);
        company.getRivalRecord().announce(title, months);
        newsService.recordCustomCompanyNews(company, "rival-react-" + key + "-q" + currentQuarter,
                CompanyNewsCategory.COMPETITOR, title,
                CompanyRivalPolicy.josa(company.getCompanyName(), "을", "를") + " " + purpose + " 움직임입니다. 앞으로 " + attack.months()
                        + "개월 동안 " + attack.style() + " 밀어붙입니다.", "경쟁사 동향", StockNewsDirection.NEUTRAL, 0);
        return "대표님! " + title + " 소식입니다. "
                + (asked ? "기업 화면에서 어떻게 맞설지 정해 주세요." : "점유율을 지켜봐 주세요.");
    }

    static String attackTitle(String key) {
        return switch (key) {
            case "frontier" -> "프론티어AI, 우리를 겨냥해 차세대 모델 조기 공개";
            case "popular" -> "모두AI, 점유율 되찾으려 전국 할인 공세";
            default -> "트러스트랩, 기업 고객에게 보안 진단 무료 제공";
        };
    }

    static String checkTitle(String key) {
        return switch (key) {
            case "frontier" -> "프론티어AI, 빠르게 크는 우리를 의식해 성능 비교 자료 공개";
            case "popular" -> "모두AI, 빠르게 크는 우리를 견제하는 맞춤 할인 시작";
            default -> "트러스트랩, 우리가 노리던 고객에게 먼저 보안 상담 제안";
        };
    }

    /** 경쟁사끼리 순위가 바뀐 소식. 최근 여섯 달 안에 이미 앞선 적이 있으면 엎치락뒤치락으로 보고 넘긴다. */
    private void announceRivalSwap(PlayerCompany company, List<CompanyCompetitor> rivals, int months) {
        var history = company.getRivalRecord().shareHistory();
        var recent = history.subList(Math.max(0, history.size() - 6), history.size());
        if (recent.size() < 3) {
            return;
        }
        List<CompanyCompetitor> ranked = rivals.stream()
                .sorted(Comparator.comparingDouble(CompanyCompetitor::getMarketShare).reversed()).toList();
        for (int i = 0; i + 1 < ranked.size(); i++) {
            CompanyCompetitor up = ranked.get(i);
            CompanyCompetitor down = ranked.get(i + 1);
            int upIndex = rivals.indexOf(up) + 1;
            int downIndex = rivals.indexOf(down) + 1;
            if (up.getMarketShare() - down.getMarketShare() < 0.1
                    || recent.stream().anyMatch(month -> month.get(upIndex) > month.get(downIndex))
                    || recent.stream().noneMatch(month -> month.get(upIndex) < month.get(downIndex))) {
                continue;
            }
            int rank = i + 1 + (company.getMarketShare() > up.getMarketShare() ? 1 : 0);
            String title = up.getName() + ", " + down.getName() + " 제치고 점유율 " + rank + "위";
            // 분기 성패나 맞대결 결과가 있는 달에는 뉴스로만 남긴다.
            if (company.getRivalRecord().headlineWithin(months, 0).isEmpty()) {
                company.getRivalRecord().announce(title, months);
            }
            newsService.recordCustomCompanyNews(company, "rival-swap-" + up.getCompetitorKey() + "-" + down.getCompetitorKey() + "-m" + months,
                    CompanyNewsCategory.COMPETITOR, title,
                    String.format("%s %.1f%%, %s %.1f%%로 순위가 바뀌었습니다. 우리는 %.1f%%입니다.", up.getName(), up.getMarketShare(),
                            down.getName(), down.getMarketShare(), company.getMarketShare()),
                    "업계 순위", StockNewsDirection.NEUTRAL, 0);
            return;
        }
    }

    private static String attackLabel(String key) {
        return switch (key) {
            case "frontier" -> "차세대 모델 공세 중";
            case "popular" -> "전국 할인 공세 중";
            default -> "보안 무료 진단 공세 중";
        };
    }

    private boolean offerCard(PlayerCompany company, CompanyCompetitor rival, String kind, int months) {
        List<CompanyCompetitor> rivals = competitorRepository.findByCompanyOrderById(company);
        long recent = rivals.stream()
                .filter(item -> item.getCardOfferedMonth() != null && months - item.getCardOfferedMonth() < 12).count();
        if (recent >= CompanyRivalPolicy.CARDS_PER_YEAR || rivals.stream().anyMatch(item -> item.hasOpenCard(months))) {
            return false;
        }
        rival.offerCard(kind, months, months + CompanyRivalPolicy.CARD_MONTHS);
        return true;
    }

    /** 순위가 뒤집힌 달에만 알린다. 석 달도 못 간 뒤집힘은 한 줄로만 남기고 뉴스와 전화는 아낀다. */
    private String recordRank(PlayerCompany company, List<CompanyCompetitor> rivals, int months) {
        CompanyCompetitor shareRival = rivals.stream().max(Comparator.comparingDouble(CompanyCompetitor::getMarketShare)).orElseThrow();
        CompanyCompetitor techRival = rivals.stream().max(Comparator.comparingInt(CompanyCompetitor::getBenchmark)).orElseThrow();
        boolean shareLead = company.getMarketShare() > shareRival.getMarketShare();
        boolean techLead = company.getPrototypeBenchmark() > techRival.getBenchmark();
        var record = company.getRivalRecord();
        record.remember(company.getMarketShare(), rivals.stream().map(CompanyCompetitor::getMarketShare).toList());
        var change = record.record(shareLead, techLead, months);
        String notice = null;
        if (change.techFlipped()) {
            notice = announceRank(company, techLead, "기술", techRival.getName(), change.previousTechMonths(), months);
        }
        if (change.shareFlipped()) {
            String share = announceRank(company, shareLead, "점유율", shareRival.getName(), change.previousShareMonths(), months);
            notice = share == null ? notice : share;
        }
        return notice;
    }

    private String announceRank(PlayerCompany company, boolean gained, String field, String rival, int previousMonths, int months) {
        String title = gained ? CompanyRivalPolicy.josa(rival, "을", "를") + " 제치고 " + field + " 1위에 올랐습니다"
                : rival + "에 " + field + " 1위를 내줬습니다";
        company.getRivalRecord().announce(title, months);
        if (previousMonths < 3) {
            return null;
        }
        company.getRivalRecord().recordRankNews(gained, title, months);
        newsService.recordCustomCompanyNews(company, "rival-rank-" + ("기술".equals(field) ? "tech" : "share") + "-m" + months,
                CompanyNewsCategory.MARKET,
                gained ? company.getCompanyName() + ", " + rival + " 제치고 " + field + " 1위"
                        : rival + ", " + company.getCompanyName() + " 제치고 " + field + " 1위",
                gained ? CompanyRivalPolicy.josa(company.getCompanyName(), "이", "가") + " 업계 " + field + " 선두에 올랐습니다."
                        : CompanyRivalPolicy.josa(company.getCompanyName(), "이", "가") + " " + previousMonths + "개월 동안 지켜 온 " + field + " 선두를 내줬습니다.",
                "업계 순위", gained ? StockNewsDirection.POSITIVE : StockNewsDirection.NEGATIVE, 0);
        return "대표님! " + title + ".";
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
