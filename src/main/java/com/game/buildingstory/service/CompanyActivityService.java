package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyActivity;
import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.PlayerProductState;
import com.game.buildingstory.domain.StockNewsArticle;
import com.game.buildingstory.repo.CompanyActivityRepository;
import com.game.buildingstory.repo.PlayerProductStateRepository;
import com.game.buildingstory.repo.StockNewsArticleRepository;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 가격에 영향이 없는 기업 활동을 만들고, 기업 상세의 활동·타임라인을 조립한다.
 *
 * <p>활동은 5일 가격 갱신 두 번에 한 번꼴로 한 기업씩만 만든다. 같은 기업은 60일 동안 다시 나오지 않는다.
 * 시장 피드나 가격 계산에는 쓰지 않고 기업 상세 화면에서만 보여 준다.</p>
 */
@Service
@Transactional
public class CompanyActivityService {
    private static final int COOLDOWN_DAYS = 60;
    private static final int ACTIVITY_CHANCE_PERCENT = 50;
    private static final int TIMELINE_LIMIT = 15;
    private static final Pattern WON = Pattern.compile("(?<![\\d,])-?\\d{1,3}(?:,\\d{3})+원");
    private static final Pattern EARNINGS = Pattern.compile(
            "(?<period>\\d+년 [1-4]분기) · 매출 (?<revenue>-?[\\d,]+)원 · 영업이익 (?<operating>-?[\\d,]+)원"
            + " · 순이익 (?<net>-?[\\d,]+)원 · 예상 대비 (?<surprise>[+-]\\d+(?:[.,]\\d+)?%)"
            + " / 다음 분기 가이던스 매출 (?<nextRevenue>-?[\\d,]+)원 · 순이익 (?<nextNet>-?[\\d,]+)원");

    private final CompanyActivityRepository activityRepository;
    private final StockNewsArticleRepository articleRepository;
    private final StockUniverseService stockUniverseService;
    private final StockCompanyOverviewCatalog overviewCatalog;
    private final CompanyActivityCatalog catalog;
    private final PlayerProductStateRepository productStateRepository;
    private final MoneyText moneyText;
    private final Random random = new Random();

    public CompanyActivityService(
            CompanyActivityRepository activityRepository,
            StockNewsArticleRepository articleRepository,
            StockUniverseService stockUniverseService,
            StockCompanyOverviewCatalog overviewCatalog,
            CompanyActivityCatalog catalog,
            PlayerProductStateRepository productStateRepository,
            MoneyText moneyText
    ) {
        this.activityRepository = activityRepository;
        this.articleRepository = articleRepository;
        this.stockUniverseService = stockUniverseService;
        this.overviewCatalog = overviewCatalog;
        this.catalog = catalog;
        this.productStateRepository = productStateRepository;
        this.moneyText = moneyText;
    }

    public void afterPriceUpdate(Player player) {
        if (random.nextInt(100) >= ACTIVITY_CHANCE_PERCENT) {
            return;
        }
        List<StockSpec> stocks = stockUniverseService.baseStocks(player);
        if (stocks.isEmpty()) {
            return;
        }
        int cutoff = player.getElapsedDays() - COOLDOWN_DAYS;
        List<StockSpec> eligible = stocks.stream()
                .filter(stock -> !stockUniverseService.isPlayerCompany(stock.key()))
                .filter(stock -> !activityRepository.existsByPlayerAndStockKeyAndElapsedDayGreaterThanEqual(
                        player, stock.key(), cutoff))
                .toList();
        if (eligible.isEmpty()) {
            return;
        }
        StockSpec stock = eligible.get(random.nextInt(eligible.size()));
        String city = overviewCatalog.require(stock.key()).headquarters();
        var product = productStateRepository.findByPlayerAndStockKeyAndActiveTrueOrderById(player, stock.key());
        if (!product.isEmpty() && random.nextInt(100) < 40) {
            PlayerProductState item = product.get(random.nextInt(product.size()));
            record(player, stock.key(), "제품", item.getName() + " 라인업 확대",
                    item.getCategory() + " 제품군을 확대했다.", player.getElapsedDays());
            return;
        }
        CompanyActivityCatalog.Template template = catalog.create(stock, city, random);
        record(player, stock.key(), template.kind(), template.title(), template.body(), player.getElapsedDays());
    }

    public CompanyActivity record(Player player, String stockKey, String kind, String title, String body, int day) {
        return activityRepository.save(new CompanyActivity(player, stockKey, kind, title, body, day));
    }

    @Transactional(readOnly = true)
    public List<ActivityView> recent(Player player, String stockKey) {
        return activityRepository.findTop20ByPlayerAndStockKeyOrderByElapsedDayDescIdDesc(player, stockKey).stream()
                .map(activity -> new ActivityView(
                        GameCalendar.dateText(activity.getElapsedDay()),
                        activity.getKind(),
                        activity.getTitle(),
                        compactBody(activity.getBody()),
                        "실적".equals(activity.getKind()) ? earnings(activity.getBody()) : null))
                .toList();
    }

    private String compactBody(String body) {
        return WON.matcher(body).replaceAll(match -> Matcher.quoteReplacement(
                amountText(match.group().substring(0, match.group().length() - 1))));
    }

    private EarningsView earnings(String body) {
        var match = EARNINGS.matcher(body);
        if (!match.matches()) return null;
        String surprise = match.group("surprise");
        double delta = Double.parseDouble(surprise.substring(0, surprise.length() - 1).replace(',', '.'));
        return new EarningsView(match.group("period"), amountText(match.group("revenue")),
                amountText(match.group("operating")), amountText(match.group("net")), surprise,
                delta > 0 ? "up" : delta < 0 ? "down" : "",
                amountText(match.group("nextRevenue")), amountText(match.group("nextNet")));
    }

    private String amountText(String raw) {
        return moneyText.format(Long.parseLong(raw.replace(",", "")));
    }

    @Transactional(readOnly = true)
    public List<TimelineEntry> timeline(Player player, String stockKey) {
        List<TimelineEntry> entries = new ArrayList<>();
        activityRepository.findTop20ByPlayerAndStockKeyOrderByElapsedDayDescIdDesc(player, stockKey)
                .forEach(activity -> entries.add(new TimelineEntry(
                        GameCalendar.dateText(activity.getElapsedDay()),
                        activity.getKind(),
                        activity.getTitle(),
                        activity.getElapsedDay())));
        articleRepository.findTop12ByPlayerAndStockKeyOrderByPublishedElapsedDaysDescIdDesc(player, stockKey)
                .forEach(article -> entries.add(new TimelineEntry(
                        GameCalendar.dateText(article.getPublishedElapsedDays()),
                        "뉴스",
                        article.getTitle(),
                        article.getPublishedElapsedDays())));
        return entries.stream()
                .sorted(Comparator.comparingInt(TimelineEntry::elapsedDay).reversed())
                .limit(TIMELINE_LIMIT)
                .toList();
    }

    public record ActivityView(String dateText, String kind, String title, String body, EarningsView earnings) {
    }

    public record EarningsView(String period, String revenue, String operatingProfit, String netIncome,
                               String surprise, String surpriseTone, String nextRevenue, String nextNetIncome) {
    }

    public record TimelineEntry(String dateText, String kind, String title, int elapsedDay) {
    }
}
