package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyCompetitor;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.service.CompanyAward;
import com.game.buildingstory.service.CompanyAward.Entry;
import com.game.buildingstory.service.CompanyAwardLines;
import com.game.buildingstory.service.CompanyRivalValuation;
import com.game.buildingstory.service.CompanyRivalValuation.Quality;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/** 성장·경쟁 탭 맨 아래의 '올해의 AI 기업': 지금 발표하면 몇 위인지, 어디를 올리면 되는지, 역대 대상. */
public record CompanyAwardView(
        String schedule,
        int rank,
        String gap,
        List<Row> rows,
        List<Guide> guides,
        List<Past> past,
        int wins
) {
    private static final int PAST_YEARS = 5;

    /** best는 그 분야에서 가장 높은 점수다. */
    public record Row(int rank, String name, boolean mine, Cell product, Cell growth, Cell trust, int total) {}

    public record Cell(int value, boolean best) {}

    /** focus는 지금 먼저 올리면 좋은 분야다. */
    public record Guide(String title, int max, String standing, String text, String button, String target, boolean focus) {}

    public record Past(int year, String winner, boolean mine) {}

    public record Scene(int year, boolean won, String winner, int score, String result, String speech, String reaction,
                        String finalists, List<SceneRank> others) {}

    public record SceneRank(int rank, String name, int score, boolean mine) {}

    static CompanyAwardView from(PlayerCompany company, List<CompanyCompetitor> rivals, int gameMonth) {
        if (rivals.isEmpty()) {
            return null;
        }
        int month = gameMonth % 12;
        List<Entry> standings = CompanyAward.standings(company, rivals, month);
        Entry ours = standings.stream().filter(Entry::ours).findFirst().orElseThrow();
        int rank = standings.indexOf(ours) + 1;
        Entry other = standings.get(rank == 1 ? 1 : 0);
        int gap = Math.abs(ours.total() - other.total());
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < standings.size(); i++) {
            Entry entry = standings.get(i);
            rows.add(new Row(i + 1, entry.name(), entry.ours(), cell(standings, entry, Entry::product),
                    cell(standings, entry, Entry::growth), cell(standings, entry, Entry::trust), entry.total()));
        }
        var record = company.getRivalRecord();
        var awards = record.awards();
        boolean late = company.getMarketMonthsProcessed() + (CompanyAward.MONTH - month) < CompanyAward.READY_MONTHS;
        return new CompanyAwardView(
                late ? "출시 " + CompanyAward.READY_MONTHS + "개월이 지나야 후보가 됩니다 · 내년 12월 발표"
                        : month == 0 ? "올해 발표는 지났습니다 · 성장 점수를 새로 세는 중"
                        : "매년 12월 1일 발표 · " + (CompanyAward.MONTH - month) + "개월 남음",
                rank, gap == 0 ? other.name() + (rank == 1 ? "와 동점, 근소하게 앞섬" : "와 동점, 근소하게 뒤짐")
                : other.name() + (rank == 1 ? "보다 " + gap + "점 앞섬" : "에 " + gap + "점 뒤짐"),
                rows, guides(company, rivals, standings, ours, other),
                awards.subList(Math.max(0, awards.size() - PAST_YEARS), awards.size()).reversed().stream()
                        .map(award -> new Past(award.year(), CompanyAward.name(award.winner(), company), CompanyAward.OURS.equals(award.winner()))).toList(),
                record.getAwardWins());
    }

    private static Cell cell(List<Entry> standings, Entry entry, ToIntFunction<Entry> score) {
        int value = score.applyAsInt(entry);
        return new Cell(value, value == standings.stream().mapToInt(score).max().orElse(0));
    }

    /** 우리가 1위면 바로 아래 회사와, 아니면 1위와 견주어 가장 불리한 분야를 먼저 권한다. */
    private static List<Guide> guides(PlayerCompany company, List<CompanyCompetitor> rivals, List<Entry> standings, Entry ours, Entry other) {
        int product = ours.product() - other.product();
        int growth = ours.growth() - other.growth();
        int trust = ours.trust() - other.trust();
        int worst = Math.min(product, Math.min(growth, trust));
        String[] advice = productAdvice(company, rivals);
        return List.of(
                new Guide("제품", 40, standing(standings, ours, Entry::product), advice[0], advice[1], advice[2], product == worst),
                new Guide("성장", 40, standing(standings, ours, Entry::growth),
                        "지난 12월 뒤로 점유율이 오른 만큼 받습니다. 그대로면 " + CompanyAward.STEADY_GROWTH + "점, 1%p 오를 때마다 +"
                                + CompanyAward.GROWTH_PER_POINT + "점. 마케팅비를 늘리고 영업팀 월간 업무를 맡기세요.",
                        "영업팀으로", "sales:work", product != worst && growth == worst),
                new Guide("신뢰", 20, standing(standings, ours, Entry::trust),
                        "안정성과 보안을 봅니다. 운영팀의 장애 모의훈련·보안 점검으로 오르고, 큰 장애가 나면 깎입니다.",
                        "운영팀으로", "operations:work:incident-drill", product != worst && growth != worst));
    }

    private static String standing(List<Entry> standings, Entry ours, ToIntFunction<Entry> score) {
        Entry best = standings.stream().filter(entry -> !entry.ours()).max(Comparator.comparingInt(score)).orElseThrow();
        int gap = score.applyAsInt(ours) - score.applyAsInt(best);
        return gap > 0 ? "우리가 가장 높음" : gap == 0 ? best.name() + "와 공동 1위" : "1위 " + best.name() + "에 " + -gap + "점 뒤짐";
    }

    /** 제품 점수에서 비중까지 따져 가장 크게 뒤진 항목을 짚는다. {설명, 단추, 갈 곳}. */
    private static String[] productAdvice(PlayerCompany company, List<CompanyCompetitor> rivals) {
        double benchmark = CompanyRivalValuation.marketBenchmark(company, rivals);
        Quality our = CompanyRivalValuation.quality(company, benchmark);
        Quality best = rivals.stream().map(rival -> CompanyRivalValuation.quality(rival, benchmark))
                .max(Comparator.comparingInt(Quality::rounded)).orElseThrow();
        var weakest = Map.of(
                "기술", (our.technology() - best.technology()) * 0.33, "완성도", (our.completeness() - best.completeness()) * 0.22,
                "안정성", (our.stability() - best.stability()) * 0.14, "보안", (our.security() - best.security()) * 0.09,
                "브랜드", (our.brand() - best.brand()) * 0.12, "마케팅", (our.marketing() - best.marketing()) * 0.10)
                .entrySet().stream().min(Map.Entry.comparingByValue()).orElseThrow();
        if (weakest.getValue() >= 0) {
            return new String[]{"모든 항목에서 앞서 있습니다. 완성도는 조금씩 내려가니 제품 개선을 이어 가세요.", "개발팀으로", "core-product:product"};
        }
        return switch (weakest.getKey()) {
            case "기술" -> new String[]{"기술이 가장 뒤져 있습니다. 개발팀 제품 개선에서 추론 모델 고도화나 차세대 모델을 시작하세요.", "개발팀으로", "core-product:product"};
            case "완성도" -> new String[]{"완성도가 가장 뒤져 있습니다. 개발팀 제품 개선에서 문서·업무 자동화 확장을 시작하세요.", "개발팀으로", "core-product:product"};
            case "브랜드", "마케팅" -> new String[]{weakest.getKey() + ("브랜드".equals(weakest.getKey()) ? "가" : "이")
                    + " 가장 뒤져 있습니다. 영업팀의 대규모 브랜드 캠페인을 맡기고 마케팅비를 늘리세요.", "영업팀으로", "sales:work"};
            default -> new String[]{weakest.getKey() + "이 가장 뒤져 있습니다. 개발팀 제품 개선에서 서비스 안정화를 시작하세요.", "개발팀으로", "core-product:product"};
        };
    }

    /** 아직 보지 않은 시상식. 없으면 null이다. */
    static Scene scene(PlayerCompany company) {
        var record = company.getRivalRecord();
        if (!record.isAwardUnseen() || record.awards().isEmpty()) {
            return null;
        }
        var award = record.awards().getLast();
        List<SceneRank> ranks = new ArrayList<>();
        for (int i = 0; i < award.scores().size(); i++) {
            var score = award.scores().get(i);
            ranks.add(new SceneRank(i + 1, CompanyAward.name(score.key(), company), score.total(), CompanyAward.OURS.equals(score.key())));
        }
        SceneRank top = ranks.getFirst();
        SceneRank ours = ranks.stream().filter(SceneRank::mine).findFirst().orElseThrow();
        int gap = top.score() - ours.score();
        return new Scene(award.year(), top.mine(), top.name(), top.score(),
                top.mine() ? record.getAwardWins() == 1 ? "첫 수상 · 브랜드 +" + (int) CompanyAward.WIN_BRAND
                        : record.getAwardWins() + "번째 수상 · 브랜드 +" + (int) CompanyAward.WIN_BRAND
                        : "우리는 " + ours.rank() + "위 · " + (gap == 0 ? "동점, 근소하게 밀림" : gap + "점 차이"),
                top.mine() ? "" : CompanyAwardLines.speech(award.winner(), award.year()),
                top.mine() ? CompanyAwardLines.won(record.getAwardWins()) : CompanyAwardLines.lost(ours.rank(), gap),
                // 결과를 짐작하지 못하게 가나다순으로 부른다.
                ranks.subList(0, 2).stream().map(SceneRank::name).sorted().collect(java.util.stream.Collectors.joining(" · ")),
                ranks.subList(1, ranks.size()));
    }
}
