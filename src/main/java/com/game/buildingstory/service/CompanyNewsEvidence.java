package com.game.buildingstory.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * 아직 결론이 나지 않은 회사 기사에 회사 숫자와 엇갈리는 근거를 붙인다.
 *
 * <p>결과는 기사를 낼 때 정해 숨긴다. 사실일 확률은 관련된 회사 숫자 두 가지가 상장사 중간보다 높은지 낮은지로 달라지고,
 * 본문의 근거 세 가지는 늘 2 대 1로 갈린다. 많은 쪽이 맞는 비율은 72%라서 근거 하나만 외워서는 거의 맞히지 못한다.</p>
 */
final class CompanyNewsEvidence {
    static final int NUMBER_WEIGHT_PERCENT = 11;
    static final int MAJORITY_RIGHT_PERCENT = 72;
    private static final String SUPPORTS = "+";
    private static final String DOUBTS = "-";

    private CompanyNewsEvidence() {
    }

    /** 숫자가 높을수록 사실일 가능성이 커지면 toward는 1, 작아지면 -1. */
    private record Number(CompanyMetric metric, int toward) {
    }

    private record Line(String text, String point) {
    }

    /**
     * 근거 한 가지. metric이 있으면 같은 사실도 회사 사정에 따라 뜻이 뒤집힌다.
     * 이때 first는 숫자가 높은 회사에서만 믿을 근거이고, 낮은 회사에서는 의심할 근거다.
     */
    private record Clue(CompanyMetric metric, String high, String low, List<Line> first, List<Line> second) {
        private static Clue plain(List<Line> supports, List<Line> doubts) {
            return new Clue(null, "", "", supports, doubts);
        }

        private Line pick(boolean supports, boolean highCompany, RandomGenerator random) {
            boolean useFirst = metric == null || highCompany ? supports : !supports;
            List<Line> lines = useFirst ? first : second;
            Line line = lines.get(random.nextInt(lines.size()));
            return metric == null ? line : new Line(line.text(), (highCompany ? high : low) + " " + line.point());
        }
    }

    private record Topic(String stance, String sizeLabel, List<Number> numbers, List<Clue> clues) {
    }

    /** 결론 기사의 제목과 첫 문장. */
    record Closing(String title, String lead) {
    }

    /** 기사에 붙일 내용과 숨겨 둔 결과. facts와 points는 한 줄에 하나씩이다. */
    record Brief(boolean willHappen, String stance, String clueText, String facts, String points) {
    }

    private static final Topic CONTRACT = new Topic(
            "회사는 협의 중인 것은 맞지만 정해진 내용은 없다고 밝혔다.", "성사되면",
            List.of(new Number(CompanyMetric.SURPRISE, 1), new Number(CompanyMetric.CASH, 1)),
            List.of(
                    Clue.plain(
                            List.of(new Line("마지막까지 남은 경쟁사는 한 곳으로 알려졌다.", "경쟁사가 적다는 점"),
                                    new Line("경쟁사 두 곳은 지난주에 협상에서 빠졌다.", "경쟁사가 빠졌다는 점")),
                            List.of(new Line("경쟁사 네 곳도 같은 계약을 두고 협의하고 있다.", "경쟁사가 많다는 점"),
                                    new Line("상대방은 다른 회사 다섯 곳에도 견적을 요청했다.", "여러 곳에 견적을 요청했다는 점"))),
                    Clue.plain(
                            List.of(new Line("두 회사는 지난해에도 거래했고 대금은 제때 치러졌다.", "거래한 이력이 있다는 점"),
                                    new Line("상대방은 이미 이 회사의 제품을 석 달째 시험하고 있다.", "이미 시험하고 있다는 점")),
                            List.of(new Line("두 회사가 거래한 기록은 아직 없다.", "거래한 기록이 없다는 점"),
                                    new Line("상대방은 최근 다른 계약을 마지막 단계에서 접은 적이 있다.", "상대방이 계약을 접은 적이 있다는 점"))),
                    new Clue(CompanyMetric.CASH, "현금이 넉넉한 회사가", "현금이 빠듯한 회사가",
                            List.of(new Line("회사는 계약 전인데도 설비와 인력을 먼저 늘리기 시작했다.", "설비와 인력을 먼저 늘린 점")),
                            List.of(new Line("회사는 계약이 끝날 때까지 설비와 인력을 늘리지 않기로 했다.", "증설을 미룬 점")))));

    private static final Topic OPERATIONS = new Topic(
            "회사는 사실관계를 확인하고 있다고 밝혔다.", "사실이면",
            List.of(new Number(CompanyMetric.MARGIN, -1), new Number(CompanyMetric.DEBT, 1)),
            List.of(
                    Clue.plain(
                            List.of(new Line("거래처 두 곳은 최근 약속한 일정이 사흘 넘게 밀렸다고 말했다.", "일정이 실제로 밀렸다는 점"),
                                    new Line("한 거래처는 이번 달 물량의 일부를 다른 회사에 맡겼다.", "거래처가 물량을 옮겼다는 점")),
                            List.of(new Line("거래처들은 최근 약속한 일정이 지켜졌다고 말했다.", "일정이 지켜졌다는 점"),
                                    new Line("이번 달 거래처의 추가 주문은 예정대로 들어왔다.", "추가 주문이 들어왔다는 점"))),
                    Clue.plain(
                            List.of(new Line("지난 점검에서 지적받은 사항 가운데 두 건이 아직 고쳐지지 않았다.", "지적 사항이 남아 있다는 점"),
                                    new Line("같은 문제로 지난해에도 한 차례 점검을 받았다.", "지난해에도 점검을 받았다는 점")),
                            List.of(new Line("지난 점검에서 지적받은 사항은 모두 고친 것으로 기록돼 있다.", "지적 사항을 모두 고쳤다는 점"),
                                    new Line("최근 3년 동안 같은 문제로 점검을 받은 기록은 없다.", "과거 점검 기록이 깨끗하다는 점"))),
                    new Clue(CompanyMetric.MARGIN, "이익에 여유가 있는 회사가", "이익이 빠듯한 회사가",
                            List.of(new Line("회사는 이번 달 정비와 보상에 쓸 예산을 갑자기 늘렸다.", "예산을 갑자기 늘린 점")),
                            List.of(new Line("회사는 이번 분기 정비와 보상에 쓸 예산을 줄였다.", "예산을 줄인 점")))));

    private static final Topic NEW_BUSINESS = new Topic(
            "회사는 첫 성적을 보고 사업을 키울지 정하겠다고 밝혔다.", "본격화되면",
            List.of(new Number(CompanyMetric.CASH, 1), new Number(CompanyMetric.MARGIN, 1)),
            List.of(
                    Clue.plain(
                            List.of(new Line("외부 평가 세 번은 모두 기준을 넘었다.", "외부 평가를 모두 통과했다는 점"),
                                    new Line("먼저 써 본 고객의 재구매율은 회사가 세운 기준을 넘었다.", "재구매율이 기준을 넘었다는 점")),
                            List.of(new Line("외부 평가 세 번 가운데 기준을 넘은 것은 한 번이다.", "외부 평가가 엇갈렸다는 점"),
                                    new Line("먼저 써 본 고객의 재구매율은 회사가 세운 기준에 못 미쳤다.", "재구매율이 기준에 못 미쳤다는 점"))),
                    Clue.plain(
                            List.of(new Line("초기 주문은 첫 목표의 80%를 채웠다.", "초기 주문이 많다는 점"),
                                    new Line("주요 거래처 세 곳이 초기 주문을 확정했다.", "거래처가 주문을 확정했다는 점")),
                            List.of(new Line("초기 주문은 첫 목표의 30%에 그쳤다.", "초기 주문이 적다는 점"),
                                    new Line("주요 거래처 세 곳은 조건을 더 보겠다며 주문을 미뤘다.", "거래처가 주문을 미뤘다는 점"))),
                    new Clue(CompanyMetric.CASH, "현금이 넉넉한 회사가", "현금이 빠듯한 회사가",
                            List.of(new Line("회사는 첫해 예산을 비슷한 사업보다 두 배 크게 잡았다.", "첫해 예산을 크게 잡은 점")),
                            List.of(new Line("회사는 첫해 예산을 비슷한 사업의 절반으로 잡았다.", "첫해 예산을 작게 잡은 점")))));

    private static final Topic REGULATION = new Topic(
            "담당 기관은 개별 회사의 일은 확인해 줄 수 없다고 밝혔다.", "사실이면",
            List.of(new Number(CompanyMetric.MAIN_PRODUCT, 1), new Number(CompanyMetric.MARGIN, -1)),
            List.of(
                    Clue.plain(
                            List.of(new Line("회사는 자료를 내라는 공문을 받은 사실을 인정했다.", "공문이 실제로 왔다는 점"),
                                    new Line("담당 기관은 지난주 회사의 사무실을 방문했다.", "담당 기관이 직접 방문했다는 점")),
                            List.of(new Line("회사는 자료를 내라는 공문을 받은 적이 없다고 밝혔다.", "공문이 오지 않았다는 점"),
                                    new Line("담당 기관의 올해 점검 계획에는 이 회사가 없다.", "점검 계획에 없다는 점"))),
                    Clue.plain(
                            List.of(new Line("같은 업종에서 최근 3년 동안 있었던 비슷한 점검 다섯 건 가운데 네 건이 제재로 끝났다.", "비슷한 점검이 대부분 제재로 끝났다는 점"),
                                    new Line("지난해 같은 이유로 점검받은 경쟁사는 과징금을 냈다.", "경쟁사가 과징금을 냈다는 점")),
                            List.of(new Line("같은 업종에서 최근 3년 동안 있었던 비슷한 점검 다섯 건 가운데 제재로 끝난 것은 한 건이다.", "비슷한 점검이 대부분 제재 없이 끝났다는 점"),
                                    new Line("지난해 같은 이유로 점검받은 경쟁사는 제재를 받지 않았다.", "경쟁사가 제재를 받지 않았다는 점"))),
                    new Clue(CompanyMetric.MAIN_PRODUCT, "주력 제품에 매출이 몰린 회사에서", "매출이 여러 제품에 나뉜 회사에서",
                            List.of(new Line("점검 대상은 매출이 가장 큰 제품으로 알려졌다.", "매출이 가장 큰 제품이 대상이라는 점")),
                            List.of(new Line("점검 대상은 매출이 가장 큰 제품이 아니라 나머지 제품으로 알려졌다.", "나머지 제품이 대상이라는 점")))));

    private static final Topic OWNER = new Topic(
            "회사는 사실관계를 확인하고 있다고 밝혔다.", "사실이면",
            List.of(new Number(CompanyMetric.SURPRISE, -1), new Number(CompanyMetric.PAYOUT, -1)),
            List.of(
                    Clue.plain(
                            List.of(new Line("회사는 해명 자료를 내기로 한 날을 넘겼다.", "해명 자료가 늦어졌다는 점"),
                                    new Line("회사가 낸 해명 자료에는 거래 금액이 빠져 있다.", "해명 자료에 금액이 빠졌다는 점")),
                            List.of(new Line("회사는 의혹이 나온 날 관련 거래 장부를 공개했다.", "장부를 바로 공개했다는 점"),
                                    new Line("회사가 낸 해명 자료에는 거래 금액과 날짜가 모두 적혀 있다.", "해명 자료가 구체적이라는 점"))),
                    Clue.plain(
                            List.of(new Line("외부 감사인은 관련 거래의 원본 서류를 다시 요청했다.", "감사인이 서류를 다시 요청했다는 점"),
                                    new Line("사외이사 두 명이 따로 조사를 요구했다.", "사외이사가 조사를 요구했다는 점")),
                            List.of(new Line("외부 감사인은 추가로 요청한 서류가 없다고 밝혔다.", "감사인이 추가 서류를 요청하지 않았다는 점"),
                                    new Line("사외이사들은 지난해에 이미 같은 거래를 검토했다고 밝혔다.", "사외이사가 이미 검토했다는 점"))),
                    new Clue(CompanyMetric.SURPRISE, "실적이 좋은 회사가", "실적이 나쁜 회사가",
                            List.of(new Line("회사는 예정돼 있던 투자자 설명회를 미뤘다.", "투자자 설명회를 미룬 점")),
                            List.of(new Line("회사는 배당 계획을 그대로 유지한다고 밝혔다.", "배당 계획을 유지한 점")))));

    private static final Map<String, Topic> TOPICS = Map.of(
            StockCompanyNewsCatalog.CONTRACT_FAMILY, CONTRACT,
            StockCompanyNewsCatalog.OPERATIONS_FAMILY, OPERATIONS,
            "신사업", NEW_BUSINESS,
            "규제품질", REGULATION,
            "규제점검", REGULATION,
            "정치규제", REGULATION,
            StockCompanyNewsCatalog.OWNER_RISK_FAMILY, OWNER);

    /** 수주와 운영 차질은 결과표가 따로 있고, 사실로 드러난 오너 의혹은 감사 결과가 글을 정한다. */
    static Optional<Closing> closing(StockCompanyNewsDefinition definition, boolean happened) {
        Topic topic = TOPICS.get(definition.family());
        if (topic == NEW_BUSINESS) {
            return Optional.of(happened ? new Closing("사업 확대 결정", "첫 성적이 기준을 넘어 사업을 키우기로 했다고 공시했다.")
                    : new Closing("사업 확대 보류", "첫 성적이 기준에 못 미쳐 사업을 키우지 않기로 했다고 공시했다."));
        }
        if (topic == REGULATION) {
            return Optional.of(happened ? new Closing("점검 결과 제재 확정", "담당 기관이 위반 사항을 확인하고 제재를 확정했다.")
                    : new Closing("점검 제재 없이 종료", "담당 기관이 위반 사항을 찾지 못해 제재 없이 점검을 끝냈다."));
        }
        return topic == OWNER && !happened
                ? Optional.of(new Closing("의혹 사실무근", "외부 조사에서 의혹을 뒷받침할 거래가 확인되지 않았다고 공시했다.")) : Optional.empty();
    }

    static boolean covers(StockCompanyNewsDefinition definition) {
        return definition.certainty() != StockNewsCertainty.CONFIRMED && TOPICS.containsKey(definition.family());
    }

    /** 사실일 확률. 회사들의 평균은 기사에 정해 둔 기본 확률과 같다. */
    static int chancePercent(StockCompanyNewsDefinition definition, CompanyStandings standings) {
        int leaning = TOPICS.get(definition.family()).numbers().stream()
                .mapToInt(number -> number.toward() * standings.side(number.metric(), definition.stockKey())).sum();
        return definition.confirmationChancePercent() + leaning * NUMBER_WEIGHT_PERCENT;
    }

    static Brief prepare(StockCompanyNewsDefinition definition, CompanyStandings standings, RandomGenerator random) {
        Topic topic = TOPICS.get(definition.family());
        boolean willHappen = random.nextInt(100) < chancePercent(definition, standings);
        boolean majoritySupports = (random.nextInt(100) < MAJORITY_RIGHT_PERCENT) == willHappen;
        int minority = random.nextInt(topic.clues().size());
        List<String> texts = new ArrayList<>();
        List<String> points = new ArrayList<>();
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2));
        Collections.swap(order, 0, random.nextInt(3));
        for (int index : order) {
            Clue clue = topic.clues().get(index);
            boolean supports = (index == minority) != majoritySupports;
            Line line = clue.pick(supports, clue.metric() == null || standings.side(clue.metric(), definition.stockKey()) >= 0, random);
            texts.add(line.text());
            points.add((supports ? SUPPORTS : DOUBTS) + line.point());
        }
        return new Brief(willHappen, topic.stance(), String.join(" ", texts), facts(topic, definition, standings),
                String.join("\n", points));
    }

    /** 결론이 난 뒤, 지난 기사의 어느 근거가 맞았는지 알려준다. */
    static String review(String points, boolean happened) {
        List<String> right = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        for (String point : points.split("\n")) {
            (point.startsWith(SUPPORTS) == happened ? right : wrong).add(point.substring(1));
        }
        return "지난 기사의 근거 가운데 " + quoted(right) + "은 결과와 맞았고, " + quoted(wrong) + "은 맞지 않았다.";
    }

    private static String quoted(List<String> points) {
        return String.join(", ", points);
    }

    private static String facts(Topic topic, StockCompanyNewsDefinition definition, CompanyStandings standings) {
        List<String> rows = new ArrayList<>();
        rows.add(StockNewsArticleView.Fact.line(topic.sizeLabel(), effectText(definition.financialEffect())));
        for (Number number : topic.numbers()) {
            if (standings.knows(number.metric(), definition.stockKey())) {
                rows.add(StockNewsArticleView.Fact.line(number.metric().label(),
                        number.metric().text(standings.value(number.metric(), definition.stockKey()))
                                + " (상장사 중간 " + number.metric().shortText(standings.median(number.metric())) + ")"));
            }
        }
        return String.join("\n", rows);
    }

    private static String effectText(StockCompanyFinancialEffect effect) {
        List<String> parts = new ArrayList<>();
        if (effect.revenueImpactBasisPoints() != 0) {
            parts.add(String.format(Locale.ROOT, "다음 분기 매출 %+.1f%% 안팎", effect.revenueImpactBasisPoints() / 100.0));
        }
        if (effect.operatingExpenseImpactBasisPoints() != 0) {
            int op = effect.operatingExpenseImpactBasisPoints();
            parts.add(String.format(Locale.ROOT, "영업비용률 %+.1f%%p(%s)", op / 100.0, op > 0 ? "비용 증가" : "비용 감소"));
        }
        if (effect.immediateCashImpactBasisPoints() < 0) {
            parts.add(String.format(Locale.ROOT, "바로 나가는 돈 분기 매출의 %.1f%%", -effect.immediateCashImpactBasisPoints() / 100.0));
        }
        return String.join(" · ", parts);
    }
}
