package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 업계 순위 기록. 월 수는 1위인 동안 양수, 내준 동안 음수로 이어 센다. */
@Embeddable
public class CompanyRivalRecord {
    private static final int HISTORY_MONTHS = 24;
    private static final int AWARD_YEARS = 10;

    @Column(name = "rival_share_streak")
    private Integer shareStreak;
    @Column(name = "rival_tech_streak")
    private Integer techStreak;
    @Column(name = "rival_both_streak")
    private Integer bothStreak;
    @Column(name = "rival_best_both_streak")
    private Integer bestBothStreak;
    @Column(name = "rival_first_share_month")
    private Integer firstShareMonth;
    @Column(name = "rival_first_tech_month")
    private Integer firstTechMonth;
    @Column(name = "rival_first_both_month")
    private Integer firstBothMonth;
    @Column(name = "rival_reclaimed_month")
    private Integer reclaimedMonth;
    /** 최근 점유율. 한 달이 "우리/경쟁사들"이고 오래된 달부터 쉼표로 잇는다. */
    @Column(name = "rival_share_history", length = 1000)
    private String shareHistory;
    @Column(name = "rival_headline", length = 160)
    private String headline;
    @Column(name = "rival_headline_month")
    private Integer headlineMonth;
    /** 고른 대응. 다음 정산에서 결과와 함께 보여 준 뒤 비운다. */
    @Column(name = "rival_response", length = 80)
    private String response;
    /** 상장한 뒤의 시가총액 순위. */
    @Column(name = "rival_value_rank")
    private Integer valueRank;
    @Column(name = "rival_value_rank_month")
    private Integer valueRankMonth;
    /** 단체방에서 함께 기뻐하거나 분해할 마지막 순위 변화. */
    @Column(name = "rival_rank_news", length = 160)
    private String rankNews;
    @Column(name = "rival_rank_up")
    private Boolean rankUp;
    @Column(name = "rival_rank_news_month")
    private Integer rankNewsMonth;
    /** 이번 달 기자가 전하는 상대 대표의 말. */
    @Column(name = "rival_press_key", length = 20)
    private String pressRivalKey;
    @Column(name = "rival_press_line", length = 200)
    private String pressLine;
    /** 역대 올해의 AI 기업. 한 해가 "연차/회사-점수/…"이고 높은 순서다. 오래된 해부터 쉼표로 잇는다. */
    @Column(name = "rival_award_history", length = 1000)
    private String awardHistory;
    @Column(name = "rival_award_wins")
    private Integer awardWins;
    /** 아직 보지 않은 시상식이 있다. */
    @Column(name = "rival_award_unseen")
    private Boolean awardUnseen;

    public int getAwardWins() { return awardWins == null ? 0 : awardWins; }
    public boolean isAwardUnseen() { return Boolean.TRUE.equals(awardUnseen); }
    public void markAwardSeen() { awardUnseen = false; }

    public void recordAward(int year, List<AwardScore> scores, boolean won) {
        List<String> years = new ArrayList<>(awardHistory == null ? List.of() : List.of(awardHistory.split(",")));
        years.add(year + scores.stream().map(score -> "/" + score.key() + "-" + score.total()).collect(Collectors.joining()));
        awardHistory = String.join(",", years.subList(Math.max(0, years.size() - AWARD_YEARS), years.size()));
        if (won) awardWins = getAwardWins() + 1;
        awardUnseen = true;
    }

    /** 오래된 해부터. */
    public List<Award> awards() {
        return awardHistory == null ? List.of() : Stream.of(awardHistory.split(",")).map(text -> {
            String[] parts = text.split("/");
            return new Award(Integer.parseInt(parts[0]), Stream.of(parts).skip(1).map(part -> part.split("-"))
                    .map(part -> new AwardScore(part[0], Integer.parseInt(part[1]))).toList());
        }).toList();
    }

    public record AwardScore(String key, int total) {}

    /** scores는 높은 순서라 첫 회사가 대상이다. */
    public record Award(int year, List<AwardScore> scores) {
        public String winner() { return scores.getFirst().key(); }
    }

    public String getPressRivalKey() { return pressRivalKey; }
    public String getPressLine() { return pressLine; }
    public boolean isRankUp() { return Boolean.TRUE.equals(rankUp); }
    public int getRankNewsMonth() { return rankNewsMonth == null ? 0 : rankNewsMonth; }

    public void provoke(String rivalKey, String line) {
        pressRivalKey = rivalKey;
        pressLine = line;
    }

    /** 이번 달에 바뀐 순위 소식. 없으면 비어 있다. */
    public String rankNewsAt(int month) {
        return rankNews == null || rankNewsMonth == null || rankNewsMonth != month ? "" : rankNews;
    }

    public void recordRankNews(boolean up, String text, int month) {
        rankUp = up;
        rankNews = text;
        rankNewsMonth = month;
    }

    /** 바뀌기 전 순위와 그 순위가 이어진 개월 수. 처음이거나 그대로면 null이다. */
    public ValueRankChange recordValueRank(int rank, int month) {
        Integer before = valueRank;
        if (before != null && before == rank) return null;
        int months = valueRankMonth == null ? 0 : month - valueRankMonth;
        valueRank = rank;
        valueRankMonth = month;
        return before == null ? null : new ValueRankChange(before, months);
    }

    public record ValueRankChange(int before, int months) {}

    public int getShareStreak() { return shareStreak == null ? 0 : shareStreak; }
    public int getTechStreak() { return techStreak == null ? 0 : techStreak; }
    public int getBothStreak() { return bothStreak == null ? 0 : bothStreak; }
    public int getBestBothStreak() { return bestBothStreak == null ? 0 : bestBothStreak; }
    public Integer getFirstShareMonth() { return firstShareMonth; }
    public Integer getFirstTechMonth() { return firstTechMonth; }
    public Integer getFirstBothMonth() { return firstBothMonth; }
    public Integer getReclaimedMonth() { return reclaimedMonth; }

    /** 그 달 뒤로 지난 달이 months를 넘지 않은 소식만 보여준다. */
    public String headlineWithin(int currentMonth, int months) {
        return headline == null || headlineMonth == null || currentMonth - headlineMonth > months ? "" : headline;
    }

    public void announce(String text, int month) {
        headline = text;
        headlineMonth = month;
    }

    public void respond(String text) {
        response = text;
    }

    public String takeResponse() {
        String text = response;
        response = null;
        return text == null ? "" : text;
    }

    public void remember(double playerShare, List<Double> rivalShares) {
        String month = Stream.concat(Stream.of(playerShare), rivalShares.stream())
                .map(share -> String.format(Locale.ROOT, "%.1f", share)).collect(Collectors.joining("/"));
        List<String> months = new ArrayList<>(shareHistory == null ? List.of() : List.of(shareHistory.split(",")));
        months.add(month);
        shareHistory = String.join(",", months.subList(Math.max(0, months.size() - HISTORY_MONTHS), months.size()));
    }

    /** 오래된 달부터, 달마다 [우리, 경쟁사들] 순서의 점유율. */
    public List<List<Double>> shareHistory() {
        return shareHistory == null ? List.of() : Stream.of(shareHistory.split(","))
                .map(month -> Stream.of(month.split("/")).map(Double::valueOf).toList()).toList();
    }

    /** 이번 달 순위를 이어 센다. 기록이 처음이면 바뀐 것으로 치지 않는다. */
    public Change record(boolean shareLead, boolean techLead, int month) {
        int shareBefore = getShareStreak();
        int techBefore = getTechStreak();
        boolean lostBothBefore = firstBothMonth != null && getBothStreak() < 0;
        shareStreak = next(shareBefore, shareLead);
        techStreak = next(techBefore, techLead);
        bothStreak = next(getBothStreak(), shareLead && techLead);
        bestBothStreak = Math.max(getBestBothStreak(), bothStreak);
        if (shareLead && firstShareMonth == null) firstShareMonth = month;
        if (techLead && firstTechMonth == null) firstTechMonth = month;
        if (bothStreak > 0 && firstBothMonth == null) firstBothMonth = month;
        if (bothStreak > 0 && lostBothBefore && reclaimedMonth == null) reclaimedMonth = month;
        return new Change(flipped(shareBefore, shareStreak), Math.abs(shareBefore),
                flipped(techBefore, techStreak), Math.abs(techBefore));
    }

    private static int next(int streak, boolean leading) {
        return leading ? Math.max(0, streak) + 1 : Math.min(0, streak) - 1;
    }

    private static boolean flipped(int before, int after) {
        return before != 0 && (before > 0) != (after > 0);
    }

    /** previous는 뒤집히기 전 상태가 이어진 개월 수다. */
    public record Change(boolean shareFlipped, int previousShareMonths, boolean techFlipped, int previousTechMonths) {
    }
}
