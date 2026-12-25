package com.game.buildingstory.service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.LongFunction;
import java.util.stream.IntStream;

/** 한 분기에 나온 큰 소식, 실적 발표 뒤의 주가, 배당을 한 줄로 이은 표시값이다. */
public record StockQuarterFlow(
        News news,
        int reactionDay,
        String reactionText,
        String reactionDirection,
        String dividendText,
        String dividendChangeText,
        String dividendDirection
) {
    /** 새로 상장한 회사처럼 앞 발표가 차트에 없을 때 거슬러 볼 봉 수. 한 분기는 약 18봉이다. */
    private static final int QUARTER_CANDLES = 18;
    /** 주가를 1% 넘게 움직인 소식만 큰 소식으로 본다. */
    private static final int BIG_NEWS_BASIS_POINTS = 100;

    /** 소식이 반영된 봉과 그 봉의 등락. 등락에는 시장 흐름도 섞여 있다. */
    public record News(Long id, String title, String changeText, String direction) {
    }

    /** 차트에 발표가 없는 과거 실적이면 null이다. */
    static StockQuarterFlow of(StockFinancialSnapshot.Quarter quarter, boolean latest,
                               List<StockChartPoint> points, String stockName, LongFunction<String> won) {
        if (points.isEmpty()) return null;
        int report = IntStream.range(0, points.size())
                .filter(i -> points.get(i).earnings() != null
                        && points.get(i).earnings().periodText().equals(quarter.periodText()))
                .findFirst().orElse(-1);
        boolean pending = report < 0 && quarter.publishedElapsedDay() > points.getLast().price().getElapsedDays();
        if (report < 0 && !pending) return null;

        int end = pending ? points.size() : report;
        int start = previousReport(points, end);
        var previous = start < 0 ? null : points.get(start).earnings();
        double reaction = pending ? 0 : changePercent(points.get(report));
        long dividend = quarter.dividendPerShare();
        boolean decided = quarter.dividendElapsedDay() > 0;
        long change = decided && dividend >= 0 && previous != null && previous.dividendElapsedDay() > 0
                && previous.dividendPerShare() >= 0 ? dividend - previous.dividendPerShare() : 0;
        return new StockQuarterFlow(
                biggestNews(points, start, end, stockName),
                pending ? 0 : points.get(report).price().getElapsedDays(),
                pending ? "반영 전" : percentText(reaction),
                pending ? "flat" : direction(reaction),
                !decided && latest ? "배당 결정 전" : dividendText(dividend, won),
                change == 0 ? "" : (change > 0 ? "+" : "-") + won.apply(Math.abs(change)),
                direction(change));
    }

    /** 옛 저장에는 내 회사의 주당 금액이 남아 있지 않아 음수로 온다. */
    static String dividendText(long perShare, LongFunction<String> won) {
        return perShare == 0 ? "무배당" : perShare < 0 ? "배당 지급 · 주당 금액 기록 없음" : "주당배당 " + won.apply(perShare);
    }

    /** 마지막 발표 뒤 지금까지 나온 가장 큰 소식. 없으면 null이다. */
    static News sinceLastReport(List<StockChartPoint> points, String stockName) {
        int start = previousReport(points, points.size());
        return biggestNews(points, start, points.size(), stockName);
    }

    private static int previousReport(List<StockChartPoint> points, int end) {
        for (int i = end - 1; i >= 0; i--) {
            if (points.get(i).earnings() != null) return i;
        }
        return -1;
    }

    private static News biggestNews(List<StockChartPoint> points, int start, int end, String stockName) {
        StockChartPoint biggest = null;
        for (StockChartPoint point : points.subList(Math.max(0, start < 0 ? end - QUARTER_CANDLES : start), end)) {
            if (companyNews(point) != null && (biggest == null || companyImpact(point) > companyImpact(biggest))) {
                biggest = point;
            }
        }
        if (biggest == null) return null;
        var news = companyNews(biggest);
        // 앞 분기 발표와 한 봉에 실렸으면 등락이 어느 쪽 몫인지 나눌 수 없다.
        if (biggest.earnings() != null) {
            return new News(news.id(), StockNewsFeedService.headline(news.title(), stockName), "앞 발표와 같은 날 반영", "flat");
        }
        double change = changePercent(biggest);
        return new News(news.id(), StockNewsFeedService.headline(news.title(), stockName), percentText(change), direction(change));
    }

    /** 이 봉에서 주가를 가장 크게 움직인 회사 기사. 내 회사의 실적 공시는 실적 줄에 이미 나오므로 뺀다. */
    private static StockChartPoint.News companyNews(StockChartPoint point) {
        return companyImpact(point) < BIG_NEWS_BASIS_POINTS ? null : point.news().stream()
                .filter(news -> news.category() == StockNewsCategory.COMPANY && !news.appliedDate().isEmpty() && !news.title().contains("실적 확정"))
                .max(Comparator.comparingInt(news -> Math.abs(news.impactBasisPoints()))).orElse(null);
    }

    private static int companyImpact(StockChartPoint point) {
        return Math.abs(point.price().getCompanyImpactBasisPoints());
    }

    private static double changePercent(StockChartPoint point) {
        long open = point.price().getOpenPrice();
        return open == 0 ? 0 : (point.price().getClosePrice() - open) * 100.0 / open;
    }

    private static String percentText(double percent) {
        return String.format(Locale.ROOT, "%+.1f%%", percent);
    }

    private static String direction(double value) {
        return value > 0 ? "up" : value < 0 ? "down" : "flat";
    }
}
