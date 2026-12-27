package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyDepartmentType;
import com.game.buildingstory.service.CompanyDelegationLines;
import com.game.buildingstory.service.CompanyDelegationResult;
import com.game.buildingstory.service.CompanyDepartmentActionService;
import com.game.buildingstory.service.CompanySecretaryService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * "비서에게 맡기기" 탭.
 * 순서: 지난 달 결과 카드(report) -> 다음 달 1일에 할 일(nextPlan) -> 부서별 담당 비서(rows) -> 바닥 안내.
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
        Report report,
        NextPlan nextPlan
) {
    /** 다음 달 1일에 할 일 한 건 (최대 2건). */
    public record NextPlanItem(
            int order,
            String actor,
            String title,
            String reason,
            String costText
    ) {}

    /** 다음 달 1일에 할 일 카드. 월급 밀림 또는 운영중단 시 null로 숨긴다. */
    public record NextPlan(
            List<NextPlanItem> items,
            String emptyReason
    ) {}

    /** 결과 카드 바뀐 수치 조각. tone: "plus"(초록), "minus"(주황), "note"(중립). */
    public record DeltaChip(String text, String tone) {}

    /** 결과 카드 한 줄. 비서가 없으면 actor에 부서 이름을 넣어 이름 자리가 비지 않게 한다. */
    public record ReportItem(
            boolean ran,
            String actor,
            String department,
            String imagePath,
            boolean noSecretary,
            String title,
            String detail,
            List<DeltaChip> deltas,
            String reason,
            Long spentAmount,
            String spentText,
            String discountText
    ) {}

    /** 비서에게 맡긴 결과 카드. 저장된 실제 결과만 담으며 한 일을 먼저·못 한 일을 뒤에 둔다. */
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

    /** 부서별 담당 비서 한 줄. */
    public record Row(
            String type,
            String department,
            String worker,
            String imagePath,
            boolean delegated,
            String tone,
            String result,
            String detail,
            String duties,
            String speech,
            int plannedOrder,
            boolean prioritized,
            boolean canPrioritize,
            CompanySecretaryService.TrustDiscountInfo trustInfo
    ) {
        static Row of(
                String type,
                String department,
                String worker,
                String imagePath,
                boolean delegated,
                CompanyDelegationResult last,
                CompanyDelegationResult.Entry entry,
                List<String> duties,
                String speech,
                int plannedOrder,
                boolean prioritized,
                boolean canPrioritize,
                CompanySecretaryService.TrustDiscountInfo trustInfo
        ) {
            String text = String.join(" · ", duties);
            if (entry != null && (delegated || entry.ran())) {
                return new Row(type, department, worker, imagePath, delegated, "muted", "", "", text,
                        speech, plannedOrder, prioritized, canPrioritize, trustInfo);
            }
            if (!delegated) {
                return new Row(type, department, worker, imagePath, false, "muted", "대표가 직접 합니다", "", text,
                        speech, plannedOrder, prioritized, canPrioritize, trustInfo);
            }
            return new Row(type, department, worker, imagePath, true, "muted",
                    last == null ? "다음 달 1일 결과부터 보여 줍니다" : "다음 달 1일부터 맡습니다", "", text,
                    speech, plannedOrder, prioritized, canPrioritize, trustInfo);
        }
    }

    static CompanyDelegationView of(
            Map<String, Row> rows,
            CompanyDelegationResult last,
            int marketMonthsProcessed,
            boolean unpaid,
            boolean suspended,
            boolean cashReady,
            String cashText,
            String spendableText,
            CompanyDepartmentActionService.DelegationPlan preview,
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

        NextPlan nextPlan = null;
        if (!unpaid && !suspended && preview != null) {
            List<NextPlanItem> planItems = new ArrayList<>();
            for (var act : preview.actions()) {
                Row row = rows.values().stream()
                        .filter(r -> r.type().equals(act.departmentType().name()))
                        .findFirst().orElse(null);
                String actor = (row == null || row.worker().isEmpty())
                        ? act.departmentType().displayName()
                        : row.worker();
                String costText = "약 " + moneyText.format(act.discountedCost());
                planItems.add(new NextPlanItem(act.order(), actor, act.shortTitle(), act.reason(), costText));
            }
            nextPlan = new NextPlan(planItems, preview.emptyReason());
        }

        return new CompanyDelegationView(
                rows,
                (int) rows.values().stream().filter(Row::delegated).count(),
                unpaid,
                cashReady,
                cashText,
                spendableText,
                resultText,
                report,
                nextPlan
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

        Map<CompanyDepartmentType, Row> rowsByType = new java.util.EnumMap<>(CompanyDepartmentType.class);
        for (Row row : rows.values()) {
            rowsByType.put(CompanyDepartmentType.valueOf(row.type()), row);
        }

        // 실제 처리한 순서(last.entries 삽입 순서)대로 결과 카드를 구성한다.
        for (var pair : last.entries().entrySet()) {
            Row row = rowsByType.get(pair.getKey());
            CompanyDelegationResult.Entry entry = pair.getValue();
            if (row == null || entry == null) {
                continue;
            }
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
                        CompanyDelegationLines.shortTitleByName(entry.title()), entry.detail(),
                        parseDeltas(entry.detail()), "",
                        spent, spentText, discountText
                ));
            } else {
                if (entry.outcome() == CompanyDelegationResult.Outcome.CASH) {
                    anyCashHold = true;
                }
                heldItems.add(new ReportItem(
                        false, actor, row.department(), row.imagePath(), noSecretary,
                        "", "", List.of(), entry.reason(),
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

    /** "안정성 +3 · 기술부채 -8 · 마케팅 추진력 -4" 같은 수치 문장을 색 구분 조각으로 나눈다. */
    static List<DeltaChip> parseDeltas(String detail) {
        if (detail == null || detail.isBlank()) {
            return List.of();
        }
        List<DeltaChip> chips = new ArrayList<>();
        for (String raw : detail.split("\\s*·\\s*")) {
            String part = raw.trim();
            if (part.isEmpty()) continue;
            boolean lowerIsBetter = part.contains("기술부채") || part.contains("퇴사위험");
            String tone;
            if (part.contains("+")) {
                tone = lowerIsBetter ? "minus" : "plus";
            } else if (part.contains("-")) {
                tone = lowerIsBetter ? "plus" : "minus";
            } else {
                tone = "note";
            }
            chips.add(new DeltaChip(part, tone));
        }
        return chips;
    }
}
