package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.service.CompanyRivalInfoService;
import com.game.buildingstory.service.CompanyRivalInfoService.OurValue;
import com.game.buildingstory.service.CompanyRivalLines;
import com.game.buildingstory.service.CompanyRivalValuation;
import com.game.buildingstory.service.CompanyRivalValuation.Quality;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 업계 판도에서 경쟁사를 눌렀을 때 보는 정보. */
public record CompanyRivalInfoView(
        String key,
        String name,
        String strategy,
        String nickname,
        List<String> crowns,
        String value,
        String change,
        String changeTone,
        String reason,
        int score,
        int ourScore,
        String scoreGap,
        String traits,
        String ourEdge,
        String duel,
        String lastDuel,
        String users,
        String revenue,
        String home,
        String attitude,
        boolean ourListed,
        List<Bar> bars
) {
    /** percent는 가장 큰 회사를 100으로 본 길이다. */
    public record Bar(String name, String value, int percent, boolean mine) {}

    static List<CompanyRivalInfoView> list(PlayerCompany company, List<CompanyCompetitor> rivals, OurValue ours, MoneyText moneyText,
                                           java.util.function.Function<CompanyCompetitor, String> home) {
        if (rivals.isEmpty()) {
            return List.of();
        }
        int month = company.getMarketMonthsProcessed() + 1;
        double benchmark = CompanyRivalValuation.marketBenchmark(company, rivals);
        Quality our = CompanyRivalValuation.quality(company, benchmark);
        long topValue = Math.max(ours.listed() ? ours.amount() : 0, rivals.stream().mapToLong(item -> CompanyRivalInfoService.value(company, rivals, item)).max().orElse(0));
        int topScore = Math.max(our.rounded(), rivals.stream().mapToInt(item -> CompanyRivalValuation.quality(item, benchmark).rounded()).max().orElse(0));
        List<Bar> bars = bars(company, rivals, ours);
        return rivals.stream().map(rival -> {
            Quality quality = CompanyRivalValuation.quality(rival, benchmark);
            var situation = CompanyRivalLines.situation(company, rival, month);
            long value = CompanyRivalInfoService.value(company, rivals, rival);
            double change = rival.getMarketValueBefore() == null ? 0
                    : Math.round((value - rival.getMarketValueBefore()) * 1000.0 / rival.getMarketValueBefore()) / 10.0;
            int gap = our.rounded() - quality.rounded();
            List<String> crowns = new ArrayList<>();
            if (value == topValue) crowns.add("시가총액 1위");
            if (quality.rounded() == topScore) crowns.add("제품 점수 1위");
            return new CompanyRivalInfoView(rival.getCompetitorKey(), rival.getName(), rival.getStrategy(),
                    CompanyRivalLines.nickname(rival.getCompetitorKey(), situation), crowns,
                    compact(value), change == 0 ? "" : String.format("%s %.1f%%", change > 0 ? "▲" : "▼", Math.abs(change)),
                    change > 0 ? "up" : "down", change == 0 ? "" : rival.getMarketValueReason(),
                    quality.rounded(), our.rounded(),
                    gap == 0 ? "우리와 같음" : gap > 0 ? "우리가 " + gap + "점 앞섬" : "우리가 " + -gap + "점 뒤짐",
                    traits(quality), edge(our, quality),
                    rival.getDuelWins() + rival.getDuelLosses() == 0 ? "아직 없음" : rival.getDuelWins() + "승 " + rival.getDuelLosses() + "패",
                    rival.getLastDuel(),
                    people(CompanyRivalValuation.paidUsers(company, rival)), moneyText.format(CompanyRivalValuation.monthlyRevenue(company, rival) / 100_000_000L * 100_000_000L),
                    home.apply(rival), CompanyRivalLines.attitude(rival, situation, month - 1), ours.listed(), bars);
        }).toList();
    }

    /** 13.9조, 8,200억. 목록에서 나란히 견주는 짧은 표기다. */
    static String compact(long amount) {
        return amount >= 1_000_000_000_000L ? String.format("%,.1f조", amount / 1_000_000_000_000.0)
                : String.format("%,d억", amount / 100_000_000L);
    }

    private static String people(long count) {
        return count >= 100_000_000L ? String.format("%.1f억 명", count / 100_000_000.0) : String.format("%,d만 명", count / 10_000L);
    }

    private static Map<String, Double> parts(Quality quality) {
        Map<String, Double> parts = new LinkedHashMap<>();
        parts.put("기술", quality.technology());
        parts.put("완성도", quality.completeness());
        parts.put("안정성", quality.stability());
        parts.put("보안", quality.security());
        parts.put("브랜드", quality.brand());
        parts.put("마케팅", quality.marketing());
        return parts;
    }

    private static String traits(Quality quality) {
        var sorted = parts(quality).entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed()).toList();
        return "강점 " + sorted.getFirst().getKey() + " · 약점 " + sorted.getLast().getKey();
    }

    /** 우리가 가장 크게 앞선 분야. 이미 앞선 곳이 없으면 가장 가까운 곳을 알려 준다. */
    private static String edge(Quality our, Quality rival) {
        Map<String, Double> theirs = parts(rival);
        var best = parts(our).entrySet().stream().max(Comparator.comparingDouble(entry -> entry.getValue() - theirs.get(entry.getKey()))).orElseThrow();
        return best.getValue() > theirs.get(best.getKey()) ? "우리는 " + best.getKey() + "에서 앞섭니다" : "따라잡기 가장 가까운 분야는 " + best.getKey() + "입니다";
    }

    private static List<Bar> bars(PlayerCompany company, List<CompanyCompetitor> rivals, OurValue ours) {
        record Entry(String name, long value, boolean mine) {}
        List<Entry> entries = new ArrayList<>();
        entries.add(new Entry(company.getCompanyName(), ours.amount(), true));
        rivals.forEach(rival -> entries.add(new Entry(rival.getName(), CompanyRivalInfoService.value(company, rivals, rival), false)));
        long top = Math.max(1, entries.stream().mapToLong(Entry::value).max().orElse(1));
        return entries.stream().sorted(Comparator.comparingLong(Entry::value).reversed())
                .map(entry -> new Bar(entry.name(), entry.value() <= 0 ? "산정 전" : compact(entry.value()),
                        (int) Math.max(entry.value() > 0 ? 1 : 0, Math.round(entry.value() * 100.0 / top)), entry.mine())).toList();
    }
}
