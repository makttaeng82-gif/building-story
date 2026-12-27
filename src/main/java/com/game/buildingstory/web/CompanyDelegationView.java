package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.service.CompanyDelegationResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * "비서에게 맡기기" 탭. 맨 위에 지난 달 결과 카드(report), 그 아래 부서별 설정 목록(rows)을 보여 준다.
 *
 * @param unpaid 비서 월급이 밀려 맡기기를 쓸 수 없는지. 고른 설정은 남겨 두고 월급을 주면 다시 쓴다.
 */
public record CompanyDelegationView(
        Map<String, Row> rows,
        int delegatedCount,
        boolean unpaid,
        boolean cashReady,
        String cashText,
        String spendableText,
        String resultText,
        Report report
) {
    /**
     * 결과 카드 한 줄.
     * 비서가 없으면 actor에 부서 이름을 넣어 이름 자리가 비지 않게 한다.
     */
    public record ReportItem(
            boolean ran,
            String actor,
            String department,
            String imagePath,
            boolean noSecretary,
            String title,
            String detail,
            String reason,
            Long spentAmount,
            String spentText,
            String discountText
    ) {}

    /**
     * 비서에게 맡긴 결과 카드.
     * 저장된 실제 결과만 담으며, 한 일을 먼저·못 한 일을 뒤에 둔다.
     * 옛 세이브(금액 칸 없음)는 showTotal=false로 합계를 숨기고 저장된 detail 문장을 그대로 보여 준다.
     */
    public record Report(
            int month,
            String key,
            String title,
            String badge,
            List<ReportItem> items,
            String footTitle,
            String footSub,
            boolean showTotal,
            long totalSpent,
            String totalSpentText
    ) {}

    /**
     * 아래 부서별 설정 목록 한 줄.
     * 위 결과 카드에 이미 나온 부서는 지난 결과를 비워 같은 내용이 두 번 나오지 않게 한다.
     * 결과가 없는 부서의 안내와 비서 없음 안내는 남긴다.
     */
    public record Row(
            String type,
            String department,
            String worker,
            String imagePath,
            boolean delegated,
            String tone,
            String result,
            String detail,
            String duties
    ) {
        static Row of(String type, String department, String worker, String imagePath, boolean delegated,
                      CompanyDelegationResult last, CompanyDelegationResult.Entry entry, List<String> duties) {
            String text = String.join(" · ", duties);
            // 결과 카드에 이미 표시되는 부서는 아래 목록에서 지난 결과를 중복 표시하지 않는다.
            if (entry != null && (delegated || entry.ran())) {
                return new Row(type, department, worker, imagePath, delegated, "muted", "", "", text);
            }
            if (!delegated) {
                return new Row(type, department, worker, imagePath, false, "muted", "대표가 직접 합니다", "", text);
            }
            return new Row(type, department, worker, imagePath, true, "muted",
                    last == null ? "다음 달 1일 결과부터 보여 줍니다" : "다음 달 1일부터 맡습니다", "", text);
        }
    }

    static CompanyDelegationView of(
            Map<String, Row> rows,
            CompanyDelegationResult last,
            int marketMonthsProcessed,
            boolean unpaid,
            boolean cashReady,
            String cashText,
            String spendableText,
            MoneyText moneyText
    ) {
        String resultText = "";
        Report report = null;
        if (last != null && !last.entries().isEmpty()) {
            long ranCount = last.entries().values().stream().filter(CompanyDelegationResult.Entry::ran).count();
            long heldCount = last.entries().size() - ranCount;
            resultText = "비서가 맡은 업무 " + ranCount + "건 실행" + (heldCount > 0 ? " · " + heldCount + "건 보류" : "");
            report = buildReport(rows, last, marketMonthsProcessed, cashText, moneyText);
        }
        return new CompanyDelegationView(
                rows,
                (int) rows.values().stream().filter(Row::delegated).count(),
                unpaid,
                cashReady,
                cashText,
                spendableText,
                resultText,
                report
        );
    }

    private static Report buildReport(
            Map<String, Row> rows,
            CompanyDelegationResult last,
            int marketMonthsProcessed,
            String cashText,
            MoneyText moneyText
    ) {
        List<ReportItem> ranItems = new ArrayList<>();
        List<ReportItem> heldItems = new ArrayList<>();
        boolean allRanHaveAmount = true;
        boolean anyDiscount = false;
        boolean anyCashHold = false;
        long totalSpent = 0L;

        for (Row row : rows.values()) {
            CompanyDepartmentType type = CompanyDepartmentType.valueOf(row.type());
            CompanyDelegationResult.Entry entry = last.entries().get(type);
            if (entry == null) {
                continue;
            }
            // 대표가 직접 하는 부서이면서 실행 기록도 없으면 카드에 넣지 않는다.
            if (!row.delegated() && !entry.ran()) {
                continue;
            }
            boolean noSecretary = row.worker().isEmpty();
            String actor = noSecretary ? row.department() : row.worker();

            if (entry.ran()) {
                Long spent = entry.spentAmount();
                Integer discount = entry.discountPercent();
                String spentText = "";
                String discountText = "";
                if (spent != null) {
                    totalSpent += spent;
                    spentText = spent > 0 ? "-" + moneyText.format(spent) : "0원";
                    if (discount != null && discount > 0) {
                        anyDiscount = true;
                        discountText = discount + "% 할인";
                    }
                } else {
                    allRanHaveAmount = false;
                }
                ranItems.add(new ReportItem(
                        true, actor, row.department(), row.imagePath(), noSecretary,
                        entry.title(), entry.detail(), "",
                        spent, spentText, discountText
                ));
            } else {
                if (entry.outcome() == CompanyDelegationResult.Outcome.CASH) {
                    anyCashHold = true;
                }
                heldItems.add(new ReportItem(
                        false, actor, row.department(), row.imagePath(), noSecretary,
                        "", "", entry.reason(),
                        null, "", ""
                ));
            }
        }

        if (ranItems.isEmpty() && heldItems.isEmpty()) {
            return null;
        }

        List<ReportItem> ordered = new ArrayList<>(ranItems.size() + heldItems.size());
        ordered.addAll(ranItems);
        ordered.addAll(heldItems);

        int ranCount = ranItems.size();
        int heldCount = heldItems.size();
        String badge = "처리 " + ranCount + "건" + (heldCount > 0 ? " · 보류 " + heldCount + "건" : "");

        String footTitle;
        String footSub;
        if (ranCount > 0) {
            footTitle = "비서가 맡은 업무 " + ranCount + "건을 마쳤습니다";
            if (heldCount > 0) {
                footSub = "나머지는 위 이유로 다음 달에 다시 봅니다.";
            } else {
                footSub = anyDiscount ? "할인된 금액이 법인 현금에서 나갔습니다." : "쓴 돈이 법인 현금에서 나갔습니다.";
            }
        } else {
            footTitle = "이번 달은 비서가 처리한 업무가 없습니다";
            footSub = anyCashHold
                    ? "법인 현금이 " + cashText + "보다 많아지면 다시 시작합니다."
                    : "조건이 맞는 다음 달에 다시 봅니다.";
        }

        boolean showTotal = ranCount == 0 || allRanHaveAmount;
        String totalSpentText = totalSpent > 0 ? "-" + moneyText.format(totalSpent) : "0원";
        String key = marketMonthsProcessed + ":" + last.month() + ":" + ranCount + ":" + heldCount;

        return new Report(
                last.month(),
                key,
                last.month() + "월 비서에게 맡긴 결과",
                badge,
                ordered,
                footTitle,
                footSub,
                showTotal,
                totalSpent,
                totalSpentText
        );
    }
}
