package com.game.buildingstory.service;

import java.util.List;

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
    /** 요약표 한 줄. */
    public record Fact(String label, String value) {
        static String line(String label, String value) {
            return label + "\t" + value;
        }

        static List<Fact> parse(String lines) {
            return lines == null || lines.isBlank() ? List.of() : lines.lines().map(line -> line.split("\t", 2))
                    .map(cells -> new Fact(cells[0], cells[1])).toList();
        }
    }
}
