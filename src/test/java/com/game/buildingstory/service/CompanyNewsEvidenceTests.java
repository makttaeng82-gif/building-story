package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.StockNewsArticle;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CompanyNewsEvidenceTests {
    private final List<StockCompanyNewsDefinition> uncertain = new StockCompanyNewsCatalog(new StockCatalog()).publishable()
            .stream().filter(definition -> definition.certainty() != StockNewsCertainty.CONFIRMED).toList();

    @Test
    void everyUncertainCompanyArticleHasEvidence() {
        assertThat(uncertain).isNotEmpty().allMatch(CompanyNewsEvidence::covers);
    }

    /** 평균 확률이 기본 확률과 다르면 기사마다 무조건 사거나 파는 것이 정답이 된다. */
    @Test
    void companyNumbersMoveTheChanceWithoutMovingTheAverage() {
        var standings = standings(7);
        for (String suffix : List.of("-growth", "-setback", "-product", "-compliance", "-owner-risk", "-political-audit")) {
            var events = uncertain.stream().filter(definition -> definition.key().endsWith(suffix)).toList();
            double gap = events.stream().mapToInt(definition -> CompanyNewsEvidence.chancePercent(definition, standings)
                    - definition.confirmationChancePercent()).average().orElseThrow();
            assertThat(gap).as(suffix).isCloseTo(0, within(0.01));
            assertThat(events).allSatisfy(definition -> assertThat(CompanyNewsEvidence.chancePercent(definition, standings))
                    .isBetween(20, 95));
        }
    }

    @Test
    void cluesAlwaysDisagreeAndOneClueAloneIsNotEnough() {
        var standings = standings(11);
        var random = new Random(5);
        int right = 0;
        int single = 0;
        int trials = 40_000;
        for (int trial = 0; trial < trials; trial++) {
            var definition = uncertain.get(random.nextInt(uncertain.size()));
            var brief = CompanyNewsEvidence.prepare(definition, standings, random);
            String[] points = brief.points().split("\n");
            long supports = Arrays.stream(points).filter(point -> point.startsWith("+")).count();
            assertThat(points).hasSize(3);
            assertThat(supports).isBetween(1L, 2L);
            if ((supports == 2) == brief.willHappen()) right++;
            if (points[random.nextInt(3)].startsWith("+") == brief.willHappen()) single++;
        }
        assertThat(right / (double) trials).isCloseTo(0.72, within(0.01));
        assertThat(single / (double) trials).isLessThan(0.58);
    }

    @Test
    void sameFactMeansTheOppositeForRichAndPoorCompanies() {
        var definition = uncertain.stream().filter(event -> event.key().equals("bytecore-growth")).findFirst().orElseThrow();
        String early = "설비와 인력을 먼저 늘리기 시작했다";
        assertThat(pointsWith(definition, cash(90), early)).allMatch(point -> point.equals("+현금이 넉넉한 회사가 설비와 인력을 먼저 늘린 점"));
        assertThat(pointsWith(definition, cash(10), early)).allMatch(point -> point.equals("-현금이 빠듯한 회사가 설비와 인력을 먼저 늘린 점"));
    }

    @Test
    void articleShowsEvidenceButNeverTheHiddenResult() {
        var definition = uncertain.stream().filter(event -> event.key().equals("bytecore-setback")).findFirst().orElseThrow();
        var brief = CompanyNewsEvidence.prepare(definition, standings(3), new Random(1));
        var article = new StockNewsArticle(new Player("evidence", "hash"), definition, definition.variants().getFirst(), 10);
        article.attachEvidence(brief.stance(), brief.clueText(), brief.facts(), brief.points(), brief.willHappen());
        assertThat(article.getSecondParagraph()).isEqualTo(brief.clueText());
        assertThat(StockNewsArticleView.Fact.parse(article.getSummaryFacts())).extracting(StockNewsArticleView.Fact::label)
                .containsExactly("사실이면", "영업이익률", "부채비율");
        assertThat(Arrays.stream(StockNewsArticleView.class.getRecordComponents()).map(component -> component.getName()))
                .noneMatch(name -> name.toLowerCase().contains("planned") || name.toLowerCase().contains("evidence"));
        assertThat(article.getFirstParagraph().length() + article.getSecondParagraph().length()).isBetween(100, 400);
    }

    @Test
    void conclusionTellsWhichCluesWereRight() {
        String points = "+경쟁사가 적다는 점\n-거래한 기록이 없다는 점\n+현금이 넉넉한 회사가 설비와 인력을 먼저 늘린 점";
        assertThat(CompanyNewsEvidence.review(points, false))
                .isEqualTo("지난 기사의 근거 가운데 거래한 기록이 없다는 점은 결과와 맞았고, "
                        + "경쟁사가 적다는 점, 현금이 넉넉한 회사가 설비와 인력을 먼저 늘린 점은 맞지 않았다.");
    }

    private List<String> pointsWith(StockCompanyNewsDefinition definition, CompanyStandings standings, String text) {
        var random = new Random(9);
        var points = new java.util.ArrayList<String>();
        for (int trial = 0; trial < 300; trial++) {
            var brief = CompanyNewsEvidence.prepare(definition, standings, random);
            if (brief.clueText().contains(text)) {
                points.add(Arrays.stream(brief.points().split("\n")).filter(point -> point.contains("현금")).findFirst().orElseThrow());
            }
        }
        assertThat(points).isNotEmpty();
        return points;
    }

    private CompanyStandings cash(double value) {
        return new CompanyStandings(Map.of(CompanyMetric.CASH, Map.of("bytecore", value, "neonsoft", 50.0, "cloudnine", 40.0, "freshmill", 60.0)));
    }

    /** 모든 상장사에 서로 다른 숫자를 준다. */
    private CompanyStandings standings(long seed) {
        var random = new Random(seed);
        Map<CompanyMetric, Map<String, Double>> values = new EnumMap<>(CompanyMetric.class);
        for (CompanyMetric metric : CompanyMetric.values()) {
            var byStock = new HashMap<String, Double>();
            new StockCatalog().all().forEach(stock -> byStock.put(stock.key(), random.nextDouble() * 100));
            values.put(metric, byStock);
        }
        return new CompanyStandings(values);
    }
}
