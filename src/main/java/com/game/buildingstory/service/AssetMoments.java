package com.game.buildingstory.service;

import com.game.buildingstory.domain.MonthlyRecord;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** 개인 결산의 "올해의 기록". 상세 기록은 두 달만 남으므로 매달 가장 큰 일 하나를 골라 둔다. */
final class AssetMoments {
    private static final int YEAR_LIMIT = 3;
    private static final int TEXT_LENGTH = 180;

    private AssetMoments() {
    }

    static String pick(List<MonthlyRecord> records) {
        return records.stream()
                .map(AssetMoments::candidate)
                .filter(Objects::nonNull)
                .max(Comparator.comparingInt(Picked::weight))
                .map(picked -> picked.weight() + "|" + picked.month() + "|" + picked.text())
                .orElse(null);
    }

    /** 큰 일 세 개를 골라 날짜 순서로 돌려준다. saved는 오래된 달부터다. */
    static List<AnnualReviewView.Moment> ofYear(Stream<String> saved) {
        List<Picked> all = saved.filter(Objects::nonNull).map(AssetMoments::parse).toList();
        List<Picked> best = all.stream()
                .sorted(Comparator.comparingInt(Picked::weight).reversed())
                .limit(YEAR_LIMIT)
                .toList();
        return all.stream().filter(best::contains).limit(YEAR_LIMIT)
                .map(picked -> new AnnualReviewView.Moment(picked.month() + "월", picked.text()))
                .toList();
    }

    private static Picked parse(String text) {
        String[] parts = text.split("\\|", 3);
        return new Picked(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), parts[2]);
    }

    private static Picked candidate(MonthlyRecord record) {
        String title = record.getTitle() == null ? "" : record.getTitle();
        String name = record.getBuildingName() == null ? "" : record.getBuildingName();
        String memo = record.getMemo() == null ? "" : record.getMemo();
        long paid = record.getAmount() == null ? 0L : Math.abs(record.getAmount());
        return switch (title) {
            case "퇴직금" -> picked(record, 90, "직장을 그만두고 건물주로 나섰어요");
            case "정부 정착지원금" -> picked(record, 80, memo.replace(" 첫 진입 지원", "") + "에 처음 진출했어요");
            case "재개발 사업시행인가 확정", "재개발 안전진단 통과 · 확정" -> picked(record, 70, "재개발 확정 · " + name);
            case "경매 낙찰" -> picked(record, 60, "경매로 새 건물 · " + name);
            case "현금구매", "대출구매" -> picked(record, 50, "새 건물 · " + name);
            case "건물 판매" -> picked(record, 40, "건물 판매 · " + name);
            case "사치품 구매" -> picked(record, 30, "나를 위한 선물 · " + name);
            case "대출상환" -> paid == 0 ? null : picked(record, 20, "대출 하나를 다 갚았어요");
            default -> title.startsWith("특화운영사업 전환 · ")
                    ? picked(record, 45, name + " · " + title.substring("특화운영사업 전환 · ".length()) + " 시작")
                    : null;
        };
    }

    private static Picked picked(MonthlyRecord record, int weight, String text) {
        return new Picked(weight, record.getMonth(), text.length() > TEXT_LENGTH ? text.substring(0, TEXT_LENGTH) : text);
    }

    private record Picked(int weight, int month, String text) {}
}
