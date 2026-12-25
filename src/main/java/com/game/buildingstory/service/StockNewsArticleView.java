package com.game.buildingstory.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 시장 뉴스 목록과 상세 팝업이 함께 사용하는 표시 전용 데이터다. */
public record StockNewsArticleView(
        long id,
        String category,
        String categoryText,
        String scopeText,
        String title,
        String source,
        String dateText,
        String publicationDateText,
        String dividendUpdateDateText,
        String firstParagraph,
        String secondParagraph,
        String certaintyText,
        String resultText,
        String priceWindowText,
        String financialEffectText,
        boolean unread,
        String pendingText,
        boolean recent,
        String stockKey,
        String industry,
        List<Fact> facts
) {
    /** 요약표 한 줄. links가 있으면 회사 이름을 눌러 그 종목으로 이동할 수 있다. */
    public record Fact(String label, String value, List<Link> links) {
        public Fact(String label, String value) {
            this(label, value, List.of());
        }

        public record Link(String text, String stockKey) {
        }

        static String line(String label, String value) {
            return label + "\t" + value;
        }

        static List<Fact> parse(String lines) {
            return parse(lines, Map.of());
        }

        static List<Fact> parse(String lines, Map<String, String> stockKeysByName) {
            return lines == null || lines.isBlank() ? List.of() : lines.lines().map(line -> line.split("\t", 2))
                    .map(cells -> new Fact(cells[0], cells[1], linksFor(cells[0], cells[1], stockKeysByName))).toList();
        }

        private static List<Link> linksFor(String label, String value, Map<String, String> stockKeysByName) {
            if (stockKeysByName == null || stockKeysByName.isEmpty()) return List.of();
            if ("내 회사".equals(label)) {
                return List.of(new Link(value, CompanyIpoPolicy.PLAYER_COMPANY_STOCK_KEY));
            }
            if (CompanyRivalryService.FACT_LABEL.equals(label)) {
                String key = stockKeysByName.get(value);
                return key == null ? List.of() : List.of(new Link(value, key));
            }
            if (!"예상 웃돈 곳".equals(label) && !"예상 밑돈 곳".equals(label) && !"내 보유 종목".equals(label)) {
                return List.of();
            }
            String body = value;
            String suffix = "";
            int extra = value.indexOf(" 외 ");
            if (extra >= 0) {
                body = value.substring(0, extra);
                suffix = value.substring(extra);
            }
            List<Link> result = new ArrayList<>();
            boolean matched = false;
            String[] items = body.split(", ");
            for (int i = 0; i < items.length; i++) {
                String item = items[i];
                int split = item.lastIndexOf(' ');
                String name = split > 0 ? item.substring(0, split) : item;
                String key = stockKeysByName.get(name);
                if (key != null) matched = true;
                if (i > 0) result.add(new Link(", ", null));
                result.add(new Link(item, key));
            }
            if (!matched) return List.of();
            if (!suffix.isEmpty()) result.add(new Link(suffix, null));
            return List.copyOf(result);
        }
    }
}
