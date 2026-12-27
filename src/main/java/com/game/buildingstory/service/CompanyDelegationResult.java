package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyDepartmentType;

import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;

/** 매월 1일 비서가 맡은 월간 업무의 부서별 결과. 회사에 한 줄씩 저장하고 다음 정산까지 보여 준다. */
public record CompanyDelegationResult(int month, Map<CompanyDepartmentType, Entry> entries) {

    public enum Outcome {
        RAN(""),
        LIMIT("회사 전체 2건을 이미 했습니다"),
        ALREADY_DONE("이번 달 업무를 대표가 먼저 했습니다"),
        MAXED("올릴 수치가 이미 충분합니다"),
        TRADEOFF("대가로 낼 수치가 부족합니다"),
        CASH("남겨 둘 현금이 부족합니다"),
        BLOCKED("지금은 할 수 없는 업무입니다");

        private final String reason;

        Outcome(String reason) {
            this.reason = reason;
        }
    }

    /** RAN이면 title은 실행한 업무, detail은 바뀐 수치다. spentAmount·discountPercent는 옛 세이브에는 null이다. */
    public record Entry(Outcome outcome, String title, String detail, Long spentAmount, Integer discountPercent) {
        public Entry(Outcome outcome, String title, String detail) {
            this(outcome, title, detail, null, null);
        }

        public boolean ran() { return outcome == Outcome.RAN; }

        public String reason() { return outcome.reason; }
    }

    static CompanyDelegationResult start(int month) {
        return new CompanyDelegationResult(month, new EnumMap<>(CompanyDepartmentType.class));
    }

    void ran(CompanyDepartmentType type, String title, String detail) {
        entries.put(type, new Entry(Outcome.RAN, title, detail, null, null));
    }

    void ran(CompanyDepartmentType type, String title, String detail, long spentAmount, int discountPercent) {
        entries.put(type, new Entry(Outcome.RAN, title, detail, Math.max(0L, spentAmount), Math.max(0, discountPercent)));
    }

    void held(CompanyDepartmentType type, Outcome outcome) {
        entries.put(type, new Entry(outcome, "", "", null, null));
    }

    String encode() {
        return month + entries.entrySet().stream()
                .map(entry -> {
                    Entry v = entry.getValue();
                    String base = "\n" + entry.getKey().name() + "\t" + v.outcome().name()
                            + "\t" + v.title() + "\t" + v.detail();
                    if (v.spentAmount() != null) {
                        return base + "\t" + v.spentAmount() + "\t" + (v.discountPercent() == null ? 0 : v.discountPercent());
                    }
                    return base;
                })
                .collect(Collectors.joining());
    }

    /** 아직 결과가 없으면 null. 옛 세이브(4칸)와 새 세이브(6칸)를 모두 읽는다. */
    public static CompanyDelegationResult decode(String stored) {
        if (stored == null || stored.isBlank()) {
            return null;
        }
        String[] lines = stored.split("\n");
        CompanyDelegationResult result = start(Integer.parseInt(lines[0]));
        for (int i = 1; i < lines.length; i++) {
            String[] parts = lines[i].split("\t", -1);
            Long spent = (parts.length >= 5 && !parts[4].isBlank()) ? Long.parseLong(parts[4]) : null;
            Integer discount = (parts.length >= 6 && !parts[5].isBlank()) ? Integer.parseInt(parts[5]) : null;
            result.entries.put(CompanyDepartmentType.valueOf(parts[0]),
                    new Entry(Outcome.valueOf(parts[1]), parts[2], parts[3], spent, discount));
        }
        return result;
    }
}
