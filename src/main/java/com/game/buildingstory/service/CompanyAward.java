package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.service.CompanyRivalValuation.Quality;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 올해의 AI 기업. 네 AI 기업을 제품 40, 성장 40, 신뢰 20점으로 견주어 매년 12월에 한 곳을 뽑는다. */
public final class CompanyAward {
    public static final String OURS = "ours";
    public static final int MONTH = 12;
    /** 출시한 지 이만큼 지나야 그해 시상식이 열린다. */
    public static final int READY_MONTHS = 6;
    public static final double WIN_BRAND = 3.0;
    /** 점유율이 그대로면 받는 성장 점수와, 1%p마다 오르내리는 점수. */
    public static final int STEADY_GROWTH = 20;
    public static final int GROWTH_PER_POINT = 3;

    public record Entry(String key, String name, int product, int growth, int trust, double share) {
        public int total() { return product + growth + trust; }

        public boolean ours() { return OURS.equals(key); }
    }

    public static String name(String key, PlayerCompany company) {
        return switch (key) {
            case OURS -> company.getCompanyName();
            case "frontier" -> "프론티어AI";
            case "popular" -> "모두AI";
            default -> "트러스트랩";
        };
    }

    /** 높은 점수부터. 합계가 같으면 제품 점수, 그다음 점유율이 높은 쪽이 앞선다. */
    public static List<Entry> standings(PlayerCompany company, List<CompanyCompetitor> rivals, int monthsSinceAward) {
        double benchmark = CompanyRivalValuation.marketBenchmark(company, rivals);
        var history = company.getRivalRecord().shareHistory();
        List<Entry> entries = new ArrayList<>();
        entries.add(entry(OURS, company.getCompanyName(), CompanyRivalValuation.quality(company, benchmark),
                gained(history, 0, monthsSinceAward), company.getMarketShare()));
        for (int i = 0; i < rivals.size(); i++) {
            CompanyCompetitor rival = rivals.get(i);
            entries.add(entry(rival.getCompetitorKey(), rival.getName(), CompanyRivalValuation.quality(rival, benchmark),
                    gained(history, i + 1, monthsSinceAward), rival.getMarketShare()));
        }
        entries.sort(Comparator.comparingInt(Entry::total).thenComparingInt(Entry::product).thenComparingDouble(Entry::share).reversed());
        return entries;
    }

    private static Entry entry(String key, String name, Quality quality, double gained, double share) {
        return new Entry(key, name, (int) Math.round(quality.score() * 0.4),
                (int) Math.round(Math.max(0, Math.min(40, STEADY_GROWTH + GROWTH_PER_POINT * gained))),
                (int) Math.round((quality.stability() + quality.security()) / 2 * 0.2), share);
    }

    private static double gained(List<List<Double>> history, int index, int months) {
        return history.isEmpty() ? 0 : history.getLast().get(index) - history.get(Math.max(0, history.size() - 1 - months)).get(index);
    }

    private CompanyAward() {
    }
}
