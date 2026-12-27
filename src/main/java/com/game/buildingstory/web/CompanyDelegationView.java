package com.game.buildingstory.web;

import com.game.buildingstory.service.CompanyDelegationResult;

import java.util.List;
import java.util.Map;

/**
 * "비서에게 맡기기" 탭. 부서마다 누가 월간 업무를 하는지와 지난 결과를 한 줄로 보여 준다.
 *
 * @param unpaid 비서 월급이 밀려 맡기기를 쓸 수 없는지. 고른 설정은 남겨 두고 월급을 주면 다시 쓴다.
 */
public record CompanyDelegationView(Map<String, Row> rows, int delegatedCount, boolean unpaid, boolean cashReady, String cashText,
                                    String spendableText, String resultText) {

    /**
     * @param worker    일을 맡는 비서 이름. 비서가 없으면 빈 문자열이고 부서가 대신 처리한다.
     * @param tone      실행 good, 보류 warn, 결과가 없으면 muted
     * @param duties    맡는 월간 업무
     */
    public record Row(String type, String department, String worker, String imagePath, boolean delegated,
                      String tone, String result, String detail, String duties) {

        static Row of(String type, String department, String worker, String imagePath, boolean delegated,
                      CompanyDelegationResult last, CompanyDelegationResult.Entry entry, List<String> duties) {
            String text = String.join(" · ", duties);
            // 이번 달에 비서가 한 일은 직접으로 바꿔도 다음 정산까지 남긴다.
            if (!delegated && (entry == null || !entry.ran())) {
                return new Row(type, department, worker, imagePath, false, "muted", "대표가 직접 합니다", "", text);
            }
            if (entry == null) {
                return new Row(type, department, worker, imagePath, true, "muted",
                        last == null ? "다음 달 1일 결과부터 보여 줍니다" : "다음 달 1일부터 맡습니다", "", text);
            }
            return entry.ran()
                    ? new Row(type, department, worker, imagePath, delegated, "good", last.month() + "월 실행 · " + entry.title(), entry.detail(), text)
                    : new Row(type, department, worker, imagePath, true, "warn", last.month() + "월 보류", entry.reason(), text);
        }
    }

    static CompanyDelegationView of(Map<String, Row> rows, CompanyDelegationResult last, boolean unpaid, boolean cashReady, String cashText,
                                    String spendableText) {
        String resultText = "";
        if (last != null && !last.entries().isEmpty()) {
            long ran = last.entries().values().stream().filter(CompanyDelegationResult.Entry::ran).count();
            long held = last.entries().size() - ran;
            resultText = "비서가 맡은 업무 " + ran + "건 실행" + (held > 0 ? " · " + held + "건 보류" : "");
        }
        return new CompanyDelegationView(rows, (int) rows.values().stream().filter(Row::delegated).count(), unpaid, cashReady, cashText,
                spendableText, resultText);
    }
}
