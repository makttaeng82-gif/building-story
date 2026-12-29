package com.game.buildingstory.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.game.buildingstory.domain.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.function.Supplier;

/** 확정된 거래와 정산에서만 호출한다. 같은 값이면 옛 기록을 유지한다. */
final class PhoneRecords {
    private PhoneRecords() {}

    enum Kind {
        WEALTH("자산", "최고 순자산"), GROWTH("자산", "한 달 최대 증가액"),
        SALE("부동산", "가장 큰 매각 차익"), RENT("부동산", "가장 많이 받은 월세"),
        BID("경매", "최고 낙찰가"), DISCOUNT("경매", "최고 낙찰 할인율"),
        GAIN("주식", "한 번에 가장 많이 번 거래"), LOSS("주식", "한 번에 가장 크게 잃은 거래"),
        BEST("인터뷰", "가장 많이 번 인터뷰"), WORST("인터뷰", "가장 크게 잃은 인터뷰"),
        HITS("인터뷰", "맞힌 인터뷰"),
        REVENUE("기업", "최고 월매출"), VALUE("기업", "최고 기업가치"), SHARE("기업", "최고 점유율");

        final String category;
        final String title;
        Kind(String category, String title) { this.category = category; this.title = title; }
    }

    enum First {
        PURCHASE("첫 건물 직접 매입"), AUCTION("첫 경매 인수"), LEAVE("퇴사"), SEOUL("서울 첫 입성"),
        TEN_BILLION("순자산 100억 돌파"), TRILLION("순자산 1조 돌파"), STOCK("주식시장 개방"),
        INTERVIEW("첫 인터뷰 답변"), COMPANY("기업 설립"), BRANCH("첫 해외 지사 완공"),
        IPO("기업 상장"), AWARD("첫 올해의 AI 기업 대상");

        final String title;
        First(String title) { this.title = title; }
    }

    static void first(Player player, First key) {
        first(player, key, player.getElapsedDays());
    }

    static void first(Player player, First key, int day) {
        if (player.phoneRecord(key.name()) != null) return;
        String date = day > 0 ? GameCalendar.dateText(day) : "";
        player.putPhoneRecord(key.name(), new PhoneRecord(BigDecimal.ZERO, day, "", date, null), false);
    }

    static void best(Player player, Kind kind, long amount, int day, String detail) {
        String date = kind == Kind.VALUE ? monthText(day) : GameCalendar.dateText(day);
        best(player, kind, BigDecimal.valueOf(amount), day, detail, date, null);
    }

    private static String monthText(int day) {
        return GameCalendar.year(day) + "년 " + GameCalendar.month(day) + "월";
    }

    private static void best(Player player, Kind kind, BigDecimal score, int day, String detail,
                             String date, Supplier<String> article) {
        boolean loss = kind == Kind.LOSS || kind == Kind.WORST;
        if (kind != Kind.WEALTH && (loss ? score.signum() >= 0 : score.signum() <= 0)) return;
        PhoneRecord old = player.phoneRecord(kind.name());
        if (old != null && (loss ? score.compareTo(old.score()) >= 0 : score.compareTo(old.score()) <= 0)) return;
        player.putPhoneRecord(kind.name(), new PhoneRecord(score, day, detail, date,
                article == null ? null : article.get()), true);
    }

    static void assets(Player p, AssetMonthRecord row, AssetMonthRecord prior) {
        int day = row.getElapsedDays();
        long value = row.getNetWorth();
        best(p, Kind.WEALTH, value, day, "매월 1일 정산 기준");
        int knownDay = p.getRecordsSinceDay() == null && (prior == null || !row.isCompared()) ? 0 : day;
        if (value >= 10_000_000_000L) first(p, First.TEN_BILLION, knownDay);
        if (value >= 1_000_000_000_000L) first(p, First.TRILLION, knownDay);
        if (!row.isCompared()) return;
        String month = GameCalendar.year(day - 1) + "년 " + GameCalendar.month(day - 1) + "월";
        if (prior != null && prior.getPeriodIndex() + 1 == row.getPeriodIndex()) {
            BigDecimal gain = BigDecimal.valueOf(value).subtract(BigDecimal.valueOf(prior.getNetWorth()));
            best(p, Kind.GROWTH, gain, day, "순자산 증가", month, null);
        }
        best(p, Kind.RENT, BigDecimal.valueOf(row.getRent()), day, "전체 건물", month, null);
    }

    static void trade(Player p, long profit, String name, long quantity, int day) {
        best(p, profit < 0 ? Kind.LOSS : Kind.GAIN, profit, day,
                name + " · " + String.format(Locale.ROOT, "%,d주", quantity));
    }

    private static BigDecimal percent(long amount, long total) {
        return BigDecimal.valueOf(amount).movePointRight(2).divide(BigDecimal.valueOf(total), 15, RoundingMode.HALF_UP);
    }

    static void auction(Player p, AuctionEvent auction, long paid) {
        first(p, First.AUCTION);
        best(p, Kind.BID, paid, p.getElapsedDays(), auction.getName());
        long market = auction.getMarketPrice();
        if (market > paid && market > 0) {
            best(p, Kind.DISCOUNT, percent(market - paid, market), p.getElapsedDays(),
                    auction.getName(), GameCalendar.dateText(p.getElapsedDays()), null);
        }
    }

    static void revenue(Player p, String name, CompanyMonthlySettlement row) {
        String month = row.getGameYear() + "년 " + row.getGameMonth() + "월";
        best(p, Kind.REVENUE, BigDecimal.valueOf(row.getTotalRevenue()), p.getElapsedDays(), name, month, null);
    }

    static void share(Player p, PlayerCompany company) {
        if (company.getTotalMarketUsers() > 0) {
            best(p, Kind.SHARE, percent(company.getPaidUsers(), company.getTotalMarketUsers()),
                    p.getElapsedDays(), company.getCompanyName(), monthText(p.getElapsedDays()), null);
        }
    }

    private static final ObjectMapper ARTICLES = new ObjectMapper();

    static BigInvestorInterviewView.ArticleView article(String json) {
        try {
            return ARTICLES.readValue(json, BigInvestorInterviewView.ArticleView.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("인터뷰 기사를 읽을 수 없습니다.", ex);
        }
    }

    static void interview(Player p, BigInvestorInterview iv, long profit,
                          Supplier<BigInvestorInterviewView.ArticleView> article) {
        int day = iv.getFinishedDay();
        if (iv.getFinishedPrice() != null) {
            best(p, profit < 0 ? Kind.WORST : Kind.BEST, BigDecimal.valueOf(profit), day, iv.getStockName(),
                    GameCalendar.dateText(day), () -> {
                        try {
                            return ARTICLES.writeValueAsString(article.get());
                        } catch (JsonProcessingException ex) {
                            throw new IllegalStateException("인터뷰 기사를 보관할 수 없습니다.", ex);
                        }
                    });
        }
        if (iv.getFirstAnswer() != BigInvestorInterview.FirstAnswer.CONFIDENT
                || iv.getSecondAnswer() == BigInvestorInterview.SecondAnswer.GOT_AHEAD
                || iv.getResultSuccess() == null) return;
        PhoneRecord old = p.phoneRecord(Kind.HITS.name());
        long total = old == null ? 0 : Long.parseLong(old.detail());
        long hits = old == null ? 0 : old.score().longValueExact();
        p.putPhoneRecord(Kind.HITS.name(), new PhoneRecord(BigDecimal.valueOf(hits + (iv.getResultSuccess() ? 1 : 0)),
                day, Long.toString(total + 1), GameCalendar.dateText(day), null), false);
    }
}
