package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.CompanyRivalRecord;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.service.CompanyRivalInfoService;
import com.game.buildingstory.service.CompanyRivalInfoService.OurValue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** 기업 화면의 '업계 판도': 최근 2년 점유율 흐름, 순위, 다음 목표. */
public record CompanyRivalRaceView(
        String headline,
        String standing,
        List<Row> rows,
        List<Line> lines,
        String scaleTop,
        String scaleBottom,
        int historyMonths,
        String nextGoal,
        List<Goal> goals
) {
    private static final int HEADLINE_MONTHS = 2;
    private static final int KEEP_MONTHS = 12;

    /** line은 그래프의 선 모양과 짝을 이룬다. */
    public record Row(int rank, String line, String name, boolean mine, String share, String change, String changeTone,
                      int benchmark, String move, boolean weakened, String value) {}

    public record Line(String key, String points) {}

    public record Goal(String label, boolean done, String detail) {}

    public int shareRank() { return rows.stream().filter(Row::mine).findFirst().map(Row::rank).orElse(1); }

    static CompanyRivalRaceView from(PlayerCompany company, List<CompanyCompetitor> rivals, OurValue ours) {
        if (rivals.isEmpty()) {
            return null;
        }
        CompanyRivalRecord record = company.getRivalRecord();
        List<List<Double>> history = record.shareHistory();
        int month = company.getMarketMonthsProcessed();
        List<Entry> entries = new ArrayList<>();
        entries.add(new Entry("mine", company.getCompanyName(), true, company.getMarketShare(), company.getPrototypeBenchmark(), "", false, 0,
                ours.amount() <= 0 ? "" : (ours.listed() ? "시가총액 " : "기업가치 ") + CompanyRivalInfoView.compact(ours.amount())));
        for (int i = 0; i < rivals.size(); i++) {
            CompanyCompetitor rival = rivals.get(i);
            String move = rival.moveLabelAt(month + 1);
            entries.add(new Entry(rival.getCompetitorKey(), rival.getName(), false, rival.getMarketShare(), rival.getBenchmark(),
                    move.isEmpty() ? "" : move + " · " + (rival.getBoostUntilMonth() - month) + "개월 남음",
                    rival.boostAt(month + 1) <= 0, i + 1,
                    "시가총액 " + CompanyRivalInfoView.compact(CompanyRivalInfoService.value(company, rivals, rival))));
        }
        List<Entry> ranked = entries.stream().sorted(Comparator.comparingDouble(Entry::share).reversed()).toList();
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < ranked.size(); i++) {
            Entry entry = ranked.get(i);
            Double before = history.size() < 4 ? null : history.get(history.size() - 4).get(entry.index());
            double change = before == null ? 0 : Math.round((entry.share() - before) * 10) / 10.0;
            rows.add(new Row(i + 1, entry.key(), entry.name(), entry.mine(), String.format("%.1f%%", entry.share()),
                    before == null ? "" : change == 0 ? "변화 없음" : String.format("%+.1f%%p", change),
                    change > 0 ? "up" : change < 0 ? "down" : "", entry.benchmark(), entry.move(), entry.weakened(), entry.value()));
        }
        double top = Math.ceil((1 + history.stream().flatMap(List::stream).mapToDouble(Double::doubleValue).max().orElse(40)) / 5) * 5;
        double bottom = Math.floor(history.stream().flatMap(List::stream).mapToDouble(Double::doubleValue).min().orElse(0) / 5) * 5;
        List<Line> lines = history.size() < 2 ? List.of() : entries.stream().sorted(Comparator.comparing(Entry::mine))
                .map(entry -> new Line(entry.key(), IntStream.range(0, history.size())
                        .mapToObj(i -> String.format(Locale.ROOT, "%.1f,%.1f", i * 100.0 / (history.size() - 1),
                                (top - history.get(i).get(entry.index())) * 100.0 / Math.max(5, top - bottom)))
                        .collect(Collectors.joining(" ")))).toList();
        List<Goal> goals = goals(record, month);
        return new CompanyRivalRaceView(record.headlineWithin(month, HEADLINE_MONTHS), standing(company, record, ranked, entries),
                rows, lines, String.format("%.0f%%", top), String.format("%.0f%%", bottom), history.size(),
                history.isEmpty() ? "" : goals.stream().filter(goal -> !goal.done()).findFirst()
                        .map(goal -> goal.label() + (goal.detail().isEmpty() ? "" : " (" + goal.detail() + ")")).orElse(""),
                goals);
    }

    private static String standing(PlayerCompany company, CompanyRivalRecord record, List<Entry> ranked, List<Entry> entries) {
        int shareRank = 1 + IntStream.range(0, ranked.size()).filter(i -> ranked.get(i).mine()).findFirst().orElse(0);
        int techRank = 1 + (int) entries.stream().filter(entry -> !entry.mine() && entry.benchmark() > company.getPrototypeBenchmark()).count();
        String text = "가입 희망 점유율 " + shareRank + "위 · 기술 " + techRank + "위";
        if (shareRank == 1) {
            if (record.getShareStreak() <= 0) return text;
            return techRank == 1 && record.getBothStreak() > 0 ? text + " · 두 부문 1위 " + record.getBothStreak() + "개월째"
                    : text + " · 점유율 1위 " + record.getShareStreak() + "개월째";
        }
        Entry leader = ranked.getFirst();
        return text + String.format(" · 1위 %s에 %.1f%%p 뒤짐", leader.name(), leader.share() - company.getMarketShare());
    }

    private static List<Goal> goals(CompanyRivalRecord record, int month) {
        boolean kept = record.getBestBothStreak() >= KEEP_MONTHS;
        return List.of(
                goal("점유율 1위", record.getFirstShareMonth()),
                goal("기술 1위", record.getFirstTechMonth()),
                goal("점유율과 기술 모두 1위", record.getFirstBothMonth()),
                new Goal("두 부문 1위 12개월 지키기", kept,
                        kept ? "최고 " + record.getBestBothStreak() + "개월" : Math.max(0, record.getBothStreak()) + "/" + KEEP_MONTHS + "개월"),
                goal("내준 두 부문 1위 되찾기", record.getReclaimedMonth()));
    }

    private static Goal goal(String label, Integer month) {
        return new Goal(label, month != null, month == null ? "" : "출시 " + month + "개월째");
    }

    private record Entry(String key, String name, boolean mine, double share, int benchmark, String move, boolean weakened, int index, String value) {}
}
