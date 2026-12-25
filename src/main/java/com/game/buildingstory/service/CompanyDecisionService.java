package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDecision;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.ListedCompany;
import com.game.buildingstory.domain.ListedCompanyQuarterlyReport;
import com.game.buildingstory.domain.OwnedStock;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.domain.StockPriceHistory;
import com.game.buildingstory.repo.CompanyDecisionRepository;
import com.game.buildingstory.repo.ListedCompanyQuarterlyReportRepository;
import com.game.buildingstory.repo.ListedCompanyRepository;
import com.game.buildingstory.repo.OwnedStockRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import com.game.buildingstory.repo.StockPriceHistoryRepository;
import com.game.buildingstory.service.CompanyDecisionPolicy.Situation;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 상장기업이 자기 주가를 올리려고 스스로 내리는 결정을 진행한다.
 *
 * <p>회사마다 분기에 한 번, 실적 발표 뒤 1~8주 사이의 정해진 날에 상황을 살핀다. 결정하면 돈을 쓰고,
 * 몇 분기 뒤 결과가 나온다. 주가와 차트는 회사 기사와 같은 경로로 움직인다.</p>
 */
@Service
@Transactional
public class CompanyDecisionService {
    static final String NEWS_FAMILY = "경영결정";
    private static final int DAYS_PER_QUARTER = 91;
    private static final int COOLDOWN_DAYS = GameCalendar.DAYS_PER_YEAR;
    private static final int FEED_INTERVAL_DAYS = 20;
    private static final int REBUILD_LIMIT_DAYS = 3 * GameCalendar.DAYS_PER_YEAR;
    private static final long ROUND_UNIT = 10_000_000_000L;
    private static final int SUCCESS_GROWTH_BASIS_POINTS = 450;
    private static final int MAX_GROWTH_OVER_BASE_BASIS_POINTS = 900;

    private final CompanyDecisionRepository decisionRepository;
    private final ListedCompanyRepository companyRepository;
    private final ListedCompanyQuarterlyReportRepository reportRepository;
    private final StockNewsArticleRepository articleRepository;
    private final StockPriceHistoryRepository priceRepository;
    private final OwnedStockRepository ownedStockRepository;
    private final StockUniverseService stockUniverseService;
    private final ListedCompanyFinancialService financialService;
    private final ListedCompanyFinancialCatalog financialCatalog;
    private final ProductLifecycleService productLifecycleService;
    private final MoneyText moneyText;
    private final Random random = new Random();

    public CompanyDecisionService(
            CompanyDecisionRepository decisionRepository,
            ListedCompanyRepository companyRepository,
            ListedCompanyQuarterlyReportRepository reportRepository,
            StockNewsArticleRepository articleRepository,
            StockPriceHistoryRepository priceRepository,
            OwnedStockRepository ownedStockRepository,
            StockUniverseService stockUniverseService,
            ListedCompanyFinancialService financialService,
            ListedCompanyFinancialCatalog financialCatalog,
            ProductLifecycleService productLifecycleService,
            MoneyText moneyText
    ) {
        this.decisionRepository = decisionRepository;
        this.companyRepository = companyRepository;
        this.reportRepository = reportRepository;
        this.articleRepository = articleRepository;
        this.priceRepository = priceRepository;
        this.ownedStockRepository = ownedStockRepository;
        this.stockUniverseService = stockUniverseService;
        this.financialService = financialService;
        this.financialCatalog = financialCatalog;
        this.productLifecycleService = productLifecycleService;
        this.moneyText = moneyText;
    }

    /** 끝난 결정의 결과를 먼저 내고, 오늘 상황을 살필 차례인 회사가 새 결정을 한다. */
    public void publishDueNews(Player player, int lastUpdateDay) {
        int today = player.getElapsedDays();
        Map<String, StockSpec> stocks = stockUniverseService.stocks(player).stream()
                .filter(stock -> financialCatalog.supports(stock.key()))
                .collect(Collectors.toMap(StockSpec::key, Function.identity()));
        List<CompanyDecision> active = decisionRepository.findByPlayerAndFinishedDayIsNull(player);
        List<StockSpec> reviewers = stocks.values().stream()
                .filter(stock -> isReviewDue(player, stock.key(), lastUpdateDay))
                .sorted(Comparator.comparing(StockSpec::key))
                .toList();
        if (active.isEmpty() && reviewers.isEmpty()) {
            return;
        }
        Map<String, ListedCompany> companies = companyRepository.findByPlayer(player).stream()
                .collect(Collectors.toMap(ListedCompany::getStockKey, Function.identity()));
        for (CompanyDecision decision : active) {
            finishIfDue(player, stocks.get(decision.getStockKey()), companies.get(decision.getStockKey()), decision);
        }
        if (reviewers.isEmpty()) {
            return;
        }
        List<CompanyDecision> recent = decisionRepository.findByPlayerAndAnnouncedDayGreaterThan(player, today - COOLDOWN_DAYS);
        Map<String, Integer> yearlyReturns = yearlyReturns(player);
        for (StockSpec stock : reviewers) {
            boolean busy = active.stream().anyMatch(decision -> decision.isActive() && decision.getStockKey().equals(stock.key()));
            if (busy) {
                continue;
            }
            ListedCompany company = companies.get(stock.key());
            List<ListedCompanyQuarterlyReport> reports = reportRepository.findTop4ByListedCompanyOrderByFiscalPeriodIndexDesc(company);
            String rebuildReason = rebuildReason(player, company, reports);
            if (rebuildReason != null) {
                announceRebuild(player, stock, company, rebuildReason);
                continue;
            }
            if (recent.stream().anyMatch(decision -> decision.getStockKey().equals(stock.key()))) {
                continue;
            }
            StockSpec rival = rival(stock, stocks.values());
            Situation situation = situation(player, stock, company, reports, yearlyReturns, stocks,
                    rival == null ? null : companies.get(rival.key()));
            if (CompanyDecisionPolicy.decidesNow(situation, random)) {
                announce(player, stock, company, CompanyDecisionPolicy.choose(situation, random), situation,
                        reports, rival, rival == null ? null : companies.get(rival.key()));
            }
        }
    }

    @Transactional(readOnly = true)
    public CompanyDecisionView view(Player player, ListedCompany company) {
        List<CompanyDecision> decisions = decisionRepository
                .findTop4ByPlayerAndStockKeyOrderByAnnouncedDayDescIdDesc(player, company.getStockKey());
        return new CompanyDecisionView(
                CompanyStance.of(company.getStockKey()).text(),
                decisions.stream().filter(CompanyDecision::isActive).findFirst().map(decision -> row(player, decision)).orElse(null),
                decisions.stream().filter(decision -> !decision.isActive()).limit(3).map(decision -> row(player, decision)).toList());
    }

    private CompanyDecisionView.Row row(Player player, CompanyDecision decision) {
        String left = decision.getType() == CompanyDecisionType.REBUILD
                ? "부채비율 " + CompanyDecisionPolicy.REBUILD_EXIT_DEBT_PERCENT + "% 이하까지"
                : quartersLeftText(decision.getDueDay() - player.getElapsedDays());
        return new CompanyDecisionView.Row(
                decision.getTitle(),
                decision.isActive() ? decision.getReason() + " · " + left : decision.getReason(),
                GameCalendar.dateText(decision.isActive() ? decision.getAnnouncedDay() : decision.getFinishedDay()),
                decision.getGoal(), decision.getChanges(), decision.getResult());
    }

    private String quartersLeftText(int days) {
        return days <= DAYS_PER_QUARTER / 2 ? "곧 결과 발표" : Math.ceilDiv(days, DAYS_PER_QUARTER) + "분기 남음";
    }

    /** 회사마다 분기 시작 5~55일 뒤의 정해진 날에 상황을 살핀다. 실적과 같은 날 몰려 나오지 않게 한다. */
    private boolean isReviewDue(Player player, String stockKey, int lastUpdateDay) {
        int today = player.getElapsedDays();
        int quarterStart = GameCalendar.elapsedDay(player.getYear(), (player.getMonth() - 1) / 3 * 3 + 1, 1);
        int offset = 5 + new Random(Objects.hash(player.getId(), stockKey, quarterStart) * 31L).nextInt(51);
        return lastUpdateDay < quarterStart + offset && quarterStart + offset <= today;
    }

    /** 재건이 필요한 까닭. 필요 없거나 재건을 끝낸 지 1년이 안 됐으면 null이다. */
    private String rebuildReason(Player player, ListedCompany company, List<ListedCompanyQuarterlyReport> reports) {
        List<CompanyDecision> latest = decisionRepository
                .findTop4ByPlayerAndStockKeyOrderByAnnouncedDayDescIdDesc(player, company.getStockKey());
        if (latest.stream().anyMatch(decision -> decision.getType() == CompanyDecisionType.REBUILD
                && decision.getFinishedDay() > player.getElapsedDays() - COOLDOWN_DAYS)) {
            return null;
        }
        if (reports.size() >= 2 && reports.stream().limit(2).allMatch(report -> report.getNetIncome() < 0)) {
            return "적자 지속";
        }
        if (company.debtPercent() > CompanyDecisionPolicy.REBUILD_DEBT_PERCENT) {
            return "과도한 부채";
        }
        if (company.debtPercent() <= CompanyDecisionPolicy.REBUILD_AFTER_FAILURE_DEBT_PERCENT) {
            return null;
        }
        return latest.isEmpty() || latest.getFirst().isSuccess() ? null : latest.getFirst().getTitle() + " 실패와 빚 부담";
    }

    /** 같은 업종에서 원래 매출 규모가 가장 비슷한 상장기업. */
    private StockSpec rival(StockSpec stock, java.util.Collection<StockSpec> stocks) {
        double revenue = financialCatalog.require(stock.key()).quarterlyRevenue();
        return stocks.stream()
                .filter(other -> !other.key().equals(stock.key()) && other.industry().equals(stock.industry()))
                .min(Comparator.comparingDouble((StockSpec other) ->
                                Math.abs(Math.log(financialCatalog.require(other.key()).quarterlyRevenue() / revenue)))
                        .thenComparing(StockSpec::key))
                .orElse(null);
    }

    private Situation situation(Player player, StockSpec stock, ListedCompany company,
                                List<ListedCompanyQuarterlyReport> reports, Map<String, Integer> yearlyReturns,
                                Map<String, StockSpec> stocks, ListedCompany rival) {
        ListedCompanyFinancialProfile profile = financialCatalog.require(stock.key());
        CompanyStance stance = CompanyStance.of(stock.key());
        long cost = expansionCost(company, 20);
        long borrowed = borrowing(company, reports.getFirst(), stance, cost);
        int[] peers = stocks.values().stream()
                .filter(other -> other.industry().equals(stock.industry()) && yearlyReturns.containsKey(other.key()))
                .mapToInt(other -> yearlyReturns.get(other.key())).sorted().toArray();
        int relative = peers.length < 2 || !yearlyReturns.containsKey(stock.key()) ? 0
                : yearlyReturns.get(stock.key()) - peers[peers.length / 2];
        return new Situation(stance, relative, company.debtPercent(), company.getDebt(),
                Math.max(0, company.getCash() - operatingReserve(reports.getFirst()) * 6 / 5),
                raisedPayout(stance, profile, company, reports).isPresent(),
                productLifecycleService.growthAdjustmentBasisPoints(player, stock.key()),
                company.getOperatingExpenseBasisPoints() - profile.operatingExpenseBasisPoints(),
                (int) reports.stream().limit(2).mapToInt(ListedCompanyQuarterlyReport::getEarningsSurpriseBasisPoints).average().orElse(0),
                ListedCompany.debtPercent(company.getDebt() + borrowed, company.getNetAssets()),
                rival != null, rival == null ? 0 : margin(company) - margin(rival));
    }

    private Optional<Integer> raisedPayout(CompanyStance stance, ListedCompanyFinancialProfile profile,
                                           ListedCompany company, List<ListedCompanyQuarterlyReport> reports) {
        return NpcDividendPolicy.affordableRaise(profile.dividendPayoutBasisPoints(), company.getDividendPayoutBasisPoints(),
                stance == CompanyStance.SHAREHOLDER ? 2_000 : 1_000, reports);
    }

    private void announce(Player player, StockSpec stock, ListedCompany company, CompanyDecisionType type,
                          Situation situation, List<ListedCompanyQuarterlyReport> reports, StockSpec rival,
                          ListedCompany rivalCompany) {
        int successPercent = CompanyDecisionPolicy.successPercent(type, situation);
        boolean success = random.nextInt(100) < successPercent;
        String reason = CompanyDecisionPolicy.reason(type, situation);
        int opening = scaled(stock, type.openingBasisPoints(successPercent));
        boolean inFeed = showsInFeed(player, stock.key(), type);
        String title;
        String goal;
        String fact;
        String changes;
        int quarters = 2;
        switch (type) {
            case EXPAND -> {
                quarters = 2 + random.nextInt(3);
                long cost = expansionCost(company, 12 + random.nextInt(17));
                long borrowed = borrowing(company, reports.getFirst(), situation.stance(), cost);
                int debtBefore = company.debtPercent();
                long cashBefore = company.getCash();
                company.invest(cost, borrowed);
                financialService.reforecast(player, company, 0);
                title = project(player, stock);
                goal = "연간 매출 성장률 " + rate(SUCCESS_GROWTH_BASIS_POINTS) + "p 올리기";
                fact = moneyText.format(cost) + "을 투자한다." + (borrowed == 0 ? " 모두 보유 현금으로 낸다."
                        : borrowed == cost ? " 모두 새로 빌린다." : " 이 가운데 " + moneyText.format(borrowed) + "은 새로 빌린다.");
                changes = balanceChanges(debtBefore, cashBefore, company);
            }
            case COST_CUT -> {
                int debtBefore = company.debtPercent();
                long cashBefore = company.getCash();
                long cost = company.getQuarterlyRevenue() / 100 * 3;
                company.applyImmediateProfitOrLoss(-cost);
                financialService.reforecast(player, company, 0);
                title = "비용 절감";
                goal = "영업비용률 " + rate(costCutBasisPoints(stock)) + "p 낮추기";
                fact = "겹치는 조직과 사업을 정리한다. 정리 비용으로 " + moneyText.format(cost) + "을 쓴다.";
                changes = balanceChanges(debtBefore, cashBefore, company);
            }
            case PRICE_WAR -> {
                int hit = baseMargin(stock) * 15 / 100;
                boolean matched = random.nextInt(100) < 60;
                financialService.applyCompanyNews(player, stock.key(), new StockCompanyFinancialEffect(150, hit, 0, 0));
                title = "가격 인하 경쟁";
                goal = rival.name() + " 고객 가져오기";
                fact = "주력 제품의 가격을 내린다. " + rival.name() + (matched ? "도 같은 날 가격을 내렸다." : "의 가격은 그대로다.");
                changes = "발표 분기 영업비용률 " + signedRate(hit) + "p(비용 증가) · 매출 +1.5%";
                respond(player, rival, stock, matched, inFeed);
            }
            case REPAY_DEBT -> {
                quarters = 0;
                int debtBefore = company.debtPercent();
                long cashBefore = company.getCash();
                long amount = Math.min(company.getDebt() * 2 / 5, situation.repayable());
                company.repayDebt(amount);
                financialService.reforecast(player, company, 0);
                title = "차입금 상환";
                goal = "이자 부담 줄이기";
                fact = "보유 현금으로 차입금 " + moneyText.format(amount) + "을 갚았다.";
                changes = balanceChanges(debtBefore, cashBefore, company);
            }
            case RAISE_DIVIDEND -> {
                quarters = 0;
                int before = company.getDividendPayoutBasisPoints();
                int after = raisedPayout(situation.stance(), financialCatalog.require(stock.key()), company, reports).orElseThrow();
                company.reviseDividendPayout(after);
                reports.getFirst().recordDividendPolicyChange(after, reason, player.getElapsedDays());
                title = "배당 확대";
                goal = "순이익의 " + NpcDividendPolicy.rateText(after) + "를 배당하기";
                changes = "배당성향 " + NpcDividendPolicy.rateText(before) + " → " + NpcDividendPolicy.rateText(after);
                fact = changes + ". 다음 분기 실적의 배당부터 적용한다.";
            }
            default -> throw new IllegalArgumentException("발표할 수 없는 결정입니다: " + type);
        }
        int due = player.getElapsedDays() + quarters * DAYS_PER_QUARTER;
        CompanyDecision decision = decisionRepository.save(new CompanyDecision(player, stock.key(), type, title, reason, goal,
                changes, due, success, opening, inFeed));
        if (type.immediate()) {
            decision.finish(player.getElapsedDays(), "완료", "");
        }
        publish(player, stock, decision, ":start", stock.name() + ", " + title + (type.immediate() ? "" : " 시작"), fact,
                "배경은 " + is(reason) + ". 목표는 " + (type.immediate() ? is(goal) + "."
                        : goal + "이고, 결과는 " + GameCalendar.dateText(due) + "쯤 나온다."), opening);
    }

    private void announceRebuild(Player player, StockSpec stock, ListedCompany company, String reason) {
        company.changeRebuilding(true);
        int opening = scaled(stock, CompanyDecisionType.REBUILD_START_BASIS_POINTS);
        String goal = "부채비율 " + CompanyDecisionPolicy.REBUILD_EXIT_DEBT_PERCENT + "% 이하와 흑자";
        CompanyDecision decision = decisionRepository.save(new CompanyDecision(player, stock.key(), CompanyDecisionType.REBUILD,
                "재건", reason, goal, "시작할 때 부채비율 " + company.debtPercent() + "%",
                player.getElapsedDays() + REBUILD_LIMIT_DAYS, true, opening, showsInFeed(player, stock.key(), CompanyDecisionType.REBUILD)));
        publish(player, stock, decision, ":start", stock.name() + ", 재건 돌입", "투자를 줄이고 배당을 멈춘다. 자산을 팔아 빚을 갚고, 판 만큼 매출도 준다.",
                "배경은 " + is(reason) + ". 현재 부채비율은 " + company.debtPercent() + "%이고 목표는 " + goal + "다.", opening);
    }

    /** 경쟁사의 대응도 그 회사의 결정이므로 같은 날 그 회사 기사로 남긴다. */
    private void respond(Player player, StockSpec rival, StockSpec challenger, boolean matched, boolean inFeed) {
        int hit = baseMargin(rival) * 12 / 100;
        financialService.applyCompanyNews(player, rival.key(), matched
                ? new StockCompanyFinancialEffect(0, hit, 0, 0) : new StockCompanyFinancialEffect(-250, 0, 0, 0));
        StockNewsArticle article = article(player, rival, "decision-response:" + rival.key() + ":" + player.getElapsedDays(),
                rival.name() + (matched ? ", 가격 인하 맞대응" : ", 가격 유지"),
                challenger.name() + "의 가격 인하에 " + (matched ? "같은 폭으로 가격을 내려 맞섰다." : "가격을 그대로 두기로 했다."),
                matched ? "이번 분기 영업비용률이 " + rate(hit) + "p 늘어난다." : "이번 분기 매출이 2.5% 줄어들 수 있다.",
                scaled(rival, matched ? -150 : -100));
        if (!inFeed) {
            article.keepOutOfFeed();
        }
    }

    private void finishIfDue(Player player, StockSpec stock, ListedCompany company, CompanyDecision decision) {
        if (decision.getType() == CompanyDecisionType.REBUILD) {
            finishRebuildIfDue(player, stock, company, decision);
            return;
        }
        if (decision.getDueDay() > player.getElapsedDays()) {
            return;
        }
        ListedCompanyFinancialProfile profile = financialCatalog.require(stock.key());
        int growth = company.getAnnualGrowthBasisPoints();
        int expense = company.getOperatingExpenseBasisPoints();
        int margin = baseMargin(stock);
        boolean success = decision.isSuccess();
        String result;
        String fact;
        switch (decision.getType()) {
            case EXPAND -> {
                if (success) {
                    company.changeAnnualGrowth(Math.min(growth + SUCCESS_GROWTH_BASIS_POINTS,
                            profile.annualGrowthBasisPoints() + MAX_GROWTH_OVER_BASE_BASIS_POINTS));
                    result = "목표 달성";
                    fact = "예정대로 끝났고 새 매출이 늘고 있다.";
                } else {
                    company.changeOperatingExpense(Math.min(expense + margin * 12 / 100,
                            profile.operatingExpenseBasisPoints() + margin * 40 / 100));
                    result = "목표 미달";
                    fact = "수요가 기대에 못 미쳤고 운영 비용만 늘었다.";
                }
            }
            case COST_CUT -> {
                if (success) {
                    company.changeOperatingExpense(Math.max(expense - costCutBasisPoints(stock),
                            profile.operatingExpenseBasisPoints() - margin * 30 / 100));
                    company.changeAnnualGrowth(growth - 100);
                    result = "목표 달성";
                    fact = "비용이 줄었다. 사업을 줄인 만큼 성장은 느려진다.";
                } else {
                    company.changeAnnualGrowth(growth - 150);
                    result = "목표 미달";
                    fact = "비용은 줄지 않았고 정리한 사업의 매출만 빠졌다.";
                }
            }
            case PRICE_WAR -> {
                if (success) {
                    financialService.applyCompanyNews(player, stock.key(), new StockCompanyFinancialEffect(500, 0, 0, 0));
                    result = "목표 달성";
                    fact = "가격을 되돌린 뒤에도 새 고객이 남았다. 이번 분기 매출이 5% 늘어날 전망이다.";
                } else {
                    result = "목표 미달";
                    fact = "가격을 되돌리자 고객도 돌아갔다. 이익만 줄었다.";
                }
            }
            default -> throw new IllegalStateException("결과를 기다리지 않는 결정입니다: " + decision.getType());
        }
        financialService.reforecast(player, company, company.getAnnualGrowthBasisPoints() - growth);
        String changes = finishedChanges(growth, expense, company);
        decision.finish(player.getElapsedDays(), result, changes);
        publish(player, stock, decision, ":end", stock.name() + ", " + decision.getTitle() + " " + result, fact,
                GameCalendar.dateText(decision.getAnnouncedDay()) + "에 세운 목표는 " + decision.getGoal() + "였다."
                        + (changes.isEmpty() ? "" : " " + changes + "."),
                scaled(stock, decision.getType().impactBasisPoints(success)) - decision.getOpeningImpactBasisPoints());
    }

    private void finishRebuildIfDue(Player player, StockSpec stock, ListedCompany company, CompanyDecision decision) {
        boolean recovered = company.debtPercent() <= CompanyDecisionPolicy.REBUILD_EXIT_DEBT_PERCENT
                && reportRepository.findFirstByListedCompanyOrderByFiscalPeriodIndexDesc(company)
                .filter(report -> report.getNetIncome() > 0).isPresent();
        if (!recovered && decision.getDueDay() > player.getElapsedDays()) {
            return;
        }
        company.changeRebuilding(false);
        String result = recovered ? "목표 달성" : "목표 미달";
        String changes = "끝날 때 " + company.debtPercent() + "%";
        decision.finish(player.getElapsedDays(), result, changes);
        publish(player, stock, decision, ":end", stock.name() + ", 재건 " + (recovered ? "마무리" : "기간 종료"),
                recovered ? "빚을 줄이고 흑자로 돌아섰다. 멈췄던 투자와 배당을 다시 시작한다."
                        : "정해 둔 3년이 지나 재건을 끝낸다. 부채는 목표까지 줄이지 못했다.",
                decision.getChanges() + ".",
                recovered ? scaled(stock, CompanyDecisionType.REBUILD_END_BASIS_POINTS) : 0);
    }

    private String finishedChanges(int growth, int expense, ListedCompany company) {
        StringBuilder text = new StringBuilder();
        if (company.getAnnualGrowthBasisPoints() != growth) {
            text.append("연간 성장률 ").append(rate(growth)).append(" → ").append(rate(company.getAnnualGrowthBasisPoints()));
        }
        if (company.getOperatingExpenseBasisPoints() != expense) {
            text.append(text.isEmpty() ? "" : " · ").append("영업비용률 ").append(rate(expense)).append(" → ")
                    .append(rate(company.getOperatingExpenseBasisPoints()));
        }
        return text.toString();
    }

    private void publish(Player player, StockSpec stock, CompanyDecision decision, String step, String title,
                         String first, String second, int impactBasisPoints) {
        StockNewsArticle article = article(player, stock, "decision:" + decision.getId() + step, title, first, second,
                impactBasisPoints);
        if (":start".equals(step)) {
            article.showFacts(decisionFacts(player, decision));
        }
        if (!decision.isInFeed() && !isHeld(player, stock.key())) {
            article.keepOutOfFeed();
        }
    }

    /** 바뀐 숫자, 결과 예정일, 이 회사가 바로 앞에 내린 결정의 결과. */
    private String decisionFacts(Player player, CompanyDecision decision) {
        List<String> facts = new java.util.ArrayList<>();
        if (!decision.getChanges().isEmpty()) {
            facts.add(StockNewsArticleView.Fact.line("달라진 숫자", decision.getChanges()));
        }
        if (decision.isActive() && decision.getType() != CompanyDecisionType.REBUILD) {
            facts.add(StockNewsArticleView.Fact.line("결과 예정", GameCalendar.dateText(decision.getDueDay()) + "쯤"));
        }
        decisionRepository.findTop4ByPlayerAndStockKeyOrderByAnnouncedDayDescIdDesc(player, decision.getStockKey()).stream()
                .filter(past -> !past.isActive() && !past.getId().equals(decision.getId())).findFirst()
                .ifPresent(past -> facts.add(StockNewsArticleView.Fact.line("지난 결정", past.getTitle() + " · " + past.getResult())));
        return String.join("\n", facts);
    }

    private StockNewsArticle article(Player player, StockSpec stock, String eventKey, String title, String first,
                                     String second, int impactBasisPoints) {
        StockNewsDirection direction = impactBasisPoints > 0 ? StockNewsDirection.POSITIVE
                : impactBasisPoints < 0 ? StockNewsDirection.NEGATIVE : StockNewsDirection.NEUTRAL;
        return articleRepository.save(new StockNewsArticle(player, eventKey, NEWS_FAMILY, stock.industry(), stock.key(),
                stock.name(), direction, "회사 공시", title, first, second, impactBasisPoints, 1));
    }

    /** 모든 결정은 종목 상세에 남고, 시장 뉴스에는 보유 종목과 한 달에 한두 건의 큰 결정만 올린다. */
    private boolean showsInFeed(Player player, String stockKey, CompanyDecisionType type) {
        return isHeld(player, stockKey) || !type.immediate() && decisionRepository
                .findByPlayerAndAnnouncedDayGreaterThan(player, player.getElapsedDays() - FEED_INTERVAL_DAYS).stream()
                .noneMatch(CompanyDecision::isInFeed);
    }

    private boolean isHeld(Player player, String stockKey) {
        return ownedStockRepository.findByPlayerAndStockKey(player, stockKey).map(OwnedStock::getQuantity).orElse(0L) > 0;
    }

    /** 최근 1년 주가 변화율. 1년 전 가격이 없는 새 상장사는 빠진다. */
    private Map<String, Integer> yearlyReturns(Player player) {
        int today = player.getElapsedDays();
        List<Integer> days = IntStream.concat(IntStream.rangeClosed(today - 9, today - 1),
                IntStream.rangeClosed(today - COOLDOWN_DAYS - 9, today - COOLDOWN_DAYS - 1)).boxed().toList();
        Map<String, Long> now = new HashMap<>();
        Map<String, Long> yearAgo = new HashMap<>();
        for (StockPriceHistory price : priceRepository.findByPlayerAndElapsedDaysInOrderByElapsedDaysDescIdDesc(player, days)) {
            (price.getElapsedDays() >= today - 9 ? now : yearAgo).putIfAbsent(price.getStockKey(), price.getClosePrice());
        }
        Map<String, Integer> returns = new HashMap<>();
        yearAgo.forEach((key, old) -> {
            if (now.containsKey(key) && old > 0) {
                returns.put(key, (int) ((now.get(key) - old) * 100 / old));
            }
        });
        return returns;
    }

    private String project(Player player, StockSpec stock) {
        List<String> names = switch (stock.industry()) {
            case "IT" -> List.of("데이터센터 증설", "산업용 AI 신사업");
            case "식품" -> List.of("생산공장 증설", "해외 식품 신사업");
            case "유통" -> List.of("물류센터 증설", "즉시배송 신사업");
            case "제조" -> List.of("생산라인 증설", "친환경 소재 신사업");
            case "통신" -> List.of("통신망 증설", "기업 보안 신사업");
            default -> List.of("설비 증설");
        };
        var products = productLifecycleService.products(player, stock.key());
        int pick = random.nextInt(names.size() + (products.isEmpty() ? 0 : 1));
        return pick < names.size() ? names.get(pick) : products.getFirst().name() + " 사업 확장";
    }

    private long expansionCost(ListedCompany company, int netAssetPercent) {
        return Math.max(ROUND_UNIT, round(Math.max(0, company.getNetAssets()) / 100 * netAssetPercent));
    }

    /** 성향에 따라 빌리는 비율이 다르고, 현금으로 내면 운영자금이 모자라는 만큼은 더 빌린다. */
    private long borrowing(ListedCompany company, ListedCompanyQuarterlyReport latest, CompanyStance stance, long cost) {
        long planned = cost / 100 * stance.borrowingPercent();
        long shortfall = cost - planned - Math.max(0, company.getCash() - operatingReserve(latest));
        return Math.min(cost, planned + Math.max(0, shortfall));
    }

    private long operatingReserve(ListedCompanyQuarterlyReport latest) {
        return NpcDividendPolicy.operatingReserve(latest.getCostOfRevenue(), latest.getOperatingExpenses(), latest.getInterestExpense());
    }

    private int baseMargin(StockSpec stock) {
        ListedCompanyFinancialProfile profile = financialCatalog.require(stock.key());
        return profile.grossMarginBasisPoints() - profile.operatingExpenseBasisPoints();
    }

    private int margin(ListedCompany company) {
        return company.getGrossMarginBasisPoints() - company.getOperatingExpenseBasisPoints();
    }

    private int costCutBasisPoints(StockSpec stock) {
        return baseMargin(stock) / 10;
    }

    private int scaled(StockSpec stock, int basisPoints) {
        return basisPoints * switch (stock.riskType()) {
            case SAFE -> 80;
            case NORMAL -> 100;
            case AGGRESSIVE -> 130;
        } / 100;
    }

    private long round(long amount) {
        return amount / ROUND_UNIT * ROUND_UNIT;
    }

    private String balanceChanges(int debtBefore, long cashBefore, ListedCompany company) {
        String debt = debtBefore == company.debtPercent() ? ""
                : "부채비율 " + debtBefore + "% → " + company.debtPercent() + "%";
        String cash = cashBefore == company.getCash() ? ""
                : "현금 " + moneyText.format(cashBefore) + " → " + moneyText.format(company.getCash());
        if (debt.isEmpty()) return cash;
        return cash.isEmpty() ? debt : debt + " · " + cash;
    }

    private String is(String text) {
        return NpcCompanyListingService.withJosa(text, "이다", "다");
    }

    private String rate(int basisPoints) {
        return String.format(Locale.ROOT, "%.1f%%", basisPoints / 100.0);
    }

    private String signedRate(int basisPoints) {
        return String.format(Locale.ROOT, "%+.1f%%", basisPoints / 100.0);
    }
}
