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

    /** RAN이면 title은 실행한 업무, detail은 바뀐 수치다. */
    public record Entry(Outcome outcome, String title, String detail) {
        public boolean ran() { return outcome == Outcome.RAN; }

        public String reason() { return outcome.reason; }
    }

    static CompanyDelegationResult start(int month) {
        return new CompanyDelegationResult(month, new EnumMap<>(CompanyDepartmentType.class));
    }

    void ran(CompanyDepartmentType type, String title, String detail) {
        entries.put(type, new Entry(Outcome.RAN, title, detail));
    }

    void held(CompanyDepartmentType type, Outcome outcome) {
        entries.put(type, new Entry(outcome, "", ""));
    }

    String encode() {
        return month + entries.entrySet().stream()
                .map(entry -> "\n" + entry.getKey().name() + "\t" + entry.getValue().outcome().name()
                        + "\t" + entry.getValue().title() + "\t" + entry.getValue().detail())
                .collect(Collectors.joining());
    }

    /** 아직 결과가 없으면 null. */
    public static CompanyDelegationResult decode(String stored) {
        if (stored == null || stored.isBlank()) {
            return null;
        }
        String[] lines = stored.split("\n");
        CompanyDelegationResult result = start(Integer.parseInt(lines[0]));
        for (int i = 1; i < lines.length; i++) {
            String[] parts = lines[i].split("\t", -1);
            result.entries.put(CompanyDepartmentType.valueOf(parts[0]),
                    new Entry(Outcome.valueOf(parts[1]), parts[2], parts[3]));
        }
        return result;
    }
}
