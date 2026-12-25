package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockPriceHistory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 봉 0에서 1분기, 봉 4에서 2분기 실적이 나온 차트. 봉 하나는 5일이다. */
class StockQuarterFlowTests {
    private final Player player = new Player("quarter-flow", "hash");
    private final StockFinancialSnapshot.Quarter first = quarter("1년 1분기", 5, 5, 100);
    private final StockFinancialSnapshot.Quarter second = quarter("1년 2분기", 25, 25, 120);

    @Test
    void joinsTheBiggestNewsTheReactionAndTheDividendOfOneQuarter() {
        List<StockChartPoint> points = points(second);

        var flow = StockQuarterFlow.of(second, true, points, "바이트코어", won -> won + "원");

        assertThat(flow.news()).isEqualTo(new StockQuarterFlow.News(2L, "대형 설비 사고", "-12.0%", "down"));
        assertThat(flow).extracting(StockQuarterFlow::reactionDay, StockQuarterFlow::reactionText, StockQuarterFlow::reactionDirection)
                .containsExactly(25, "+3.0%", "up");
        assertThat(flow).extracting(StockQuarterFlow::dividendText, StockQuarterFlow::dividendChangeText, StockQuarterFlow::dividendDirection)
                .containsExactly("주당배당 120원", "+20원", "up");
    }

    @Test
    void earningsDisclosuresAndSmallNewsAreNotTheStoryOfAQuarter() {
        List<StockChartPoint> points = points(second);

        // 봉 4의 실적 공시와 봉 5의 작은 소식은 세지 않고 봉 6의 소식만 이번 분기 소식이 된다.
        assertThat(StockQuarterFlow.sinceLastReport(points.subList(0, 6), "바이트코어")).isNull();
        assertThat(StockQuarterFlow.sinceLastReport(points, "바이트코어").id()).isEqualTo(5L);
        assertThat(StockQuarterFlow.of(first, false, points, "바이트코어", won -> won + "원").news()).isNull();
    }

    @Test
    void aReportWithoutACandleWaitsAndAnOldReportOutsideTheChartHasNoFlow() {
        List<StockChartPoint> points = points(second);
        var today = StockQuarterFlow.of(quarter("1년 3분기", 40, 40, 0), true, points, "바이트코어", won -> won + "원");

        assertThat(today).extracting(StockQuarterFlow::reactionDay, StockQuarterFlow::reactionText, StockQuarterFlow::dividendText)
                .containsExactly(0, "반영 전", "무배당");
        assertThat(StockQuarterFlow.of(quarter("0년 4분기", 0, 0, 90), false, points, "바이트코어", won -> won + "원")).isNull();
    }

    @Test
    void onlyTheLatestUndecidedDividendIsStillWaiting() {
        var undecidedFirst = quarter("1년 1분기", 5, 0, 0);
        var undecidedSecond = quarter("1년 2분기", 25, 0, 0);
        List<StockChartPoint> points = new ArrayList<>(points(undecidedSecond));
        points.set(0, new StockChartPoint(candle(5, 100, 0), 0, List.of(), undecidedFirst, null));

        assertThat(StockQuarterFlow.of(undecidedSecond, true, points, "내 회사", won -> won + "원").dividendText()).isEqualTo("배당 결정 전");
        assertThat(StockQuarterFlow.of(undecidedFirst, false, points, "내 회사", won -> won + "원").dividendText()).isEqualTo("무배당");
        var announcedToday = quarter("1년 3분기", 40, 0, 0);
        assertThat(StockQuarterFlow.of(announcedToday, true, points, "내 회사", won -> won + "원").dividendText()).isEqualTo("배당 결정 전");
        assertThat(StockQuarterFlow.of(undecidedSecond, false, points, "내 회사", won -> won + "원").dividendText()).isEqualTo("무배당");
        assertThat(StockQuarterFlow.dividendText(-1, won -> won + "원")).contains("기록 없음");
    }

    @Test
    void newsBeforeTheFirstReportOfANewListingIsStillShown() {
        assertThat(StockQuarterFlow.sinceLastReport(points(second).subList(1, 4), "바이트코어").id()).isEqualTo(2L);
    }

    @Test
    void theLargestOfSeveralArticlesInOneCandleIsShown() {
        List<StockChartPoint> points = List.of(new StockChartPoint(candle(25, 88, -1_100), 0, List.of(
                new StockChartPoint.News(8L, "바이트코어, 새 광고 공개", StockNewsCategory.COMPANY, "1/4", "1/5", false, 100),
                new StockChartPoint.News(7L, "바이트코어, 대형 설비 사고", StockNewsCategory.COMPANY, "1/3", "1/5", false, -1_200)),
                null, null));

        assertThat(StockQuarterFlow.sinceLastReport(points, "바이트코어").id()).isEqualTo(7L);
    }

    @Test
    void newsSharingACandleWithTheReportDoesNotClaimTheMove() {
        List<StockChartPoint> points = List.of(new StockChartPoint(
                candle(25, 112, 200), 0, List.of(news(6, "바이트코어, AI 보안심사 강화")), second, null));

        assertThat(StockQuarterFlow.sinceLastReport(points, "바이트코어"))
                .extracting(StockQuarterFlow.News::changeText, StockQuarterFlow.News::direction)
                .containsExactly("앞 발표와 같은 날 반영", "flat");
    }

    private List<StockChartPoint> points(StockFinancialSnapshot.Quarter fourthCandle) {
        return List.of(
                new StockChartPoint(candle(5, 100, 0), 0, List.of(), first, first),
                new StockChartPoint(candle(10, 104, 400), 0, List.of(news(1, "바이트코어, 공급 계약 확정")), null, null),
                new StockChartPoint(candle(15, 88, -1_100), 0, List.of(news(2, "속보 · 바이트코어, 대형 설비 사고")), null, null),
                new StockChartPoint(candle(20, 101, 0), 0, List.of(), null, null),
                new StockChartPoint(candle(25, 103, 1_500), 0, List.of(news(3, "바이트코어, 실적 확정")), fourthCandle, fourthCandle),
                new StockChartPoint(candle(30, 101, 50), 0, List.of(news(4, "바이트코어, 가격 유지")), null, null),
                new StockChartPoint(candle(35, 98, -300), 0, List.of(news(5, "바이트코어, 신제품 출시 연기")), null, null));
    }

    private StockChartPoint.News news(long id, String title) {
        return new StockChartPoint.News(id, title, StockNewsCategory.COMPANY, "1/1", "1/5");
    }

    private StockPriceHistory candle(int day, long close, int companyImpact) {
        while (player.getElapsedDays() < day) player.advanceDay();
        return new StockPriceHistory(player, "bytecore", 100, Math.max(100, close), Math.min(100, close), close, 1,
                0, 0, companyImpact, 0, 0, 0, 0, 0, 0);
    }

    private static StockFinancialSnapshot.Quarter quarter(String period, int published, int dividendDay, long dividend) {
        return new StockFinancialSnapshot.Quarter(period, 1_000, 100, 80, 0, published, dividendDay, dividend, null, 0, null, 0);
    }
}
