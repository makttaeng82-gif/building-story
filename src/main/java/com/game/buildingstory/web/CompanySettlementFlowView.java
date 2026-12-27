package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyCashTransaction;
import com.game.buildingstory.domain.CompanyMonthlySettlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 기업 월 정산일 연출용 현금 흐름 뷰.
 * CompanyMonthlySettlement와 그 달 월 처리(정산 + 직후 자동 지출)에서 실제로 기록된
 * CompanyCashTransaction만 사용한다.
 * 설명되지 않는 차액을 임의 항목으로 메우지 않으므로, 항목 누락이 있으면
 * openingCash + totalSignedDelta() != closingCash 로 드러난다.
 */
public record CompanySettlementFlowView(
        long key,
        String companyName,
        int hqLevel,
        String period,
        long openingCash,
        long closingCash,
        long cashDelta,
        String cashDeltaText,
        long unpaidAmount,
        List<Item> inflows,
        List<Item> outflows,
        Item unpaidItem
) {
    private static final int MAX_INFLOWS = 3;
    private static final int MAX_OUTFLOWS = 4;

    /** kind: "in" (받는 돈 +), "out" (내는 돈 -), "unpaid" (못 낸 돈 보정 +) */
    public record Item(String label, long signedAmount, String formattedAmount, String kind) {}

    public static CompanySettlementFlowView from(
            CompanyMonthlySettlement s,
            List<CompanyCashTransaction> settlementTxs,
            MoneyText moneyText
    ) {
        return from(s, settlementTxs, "", 1, moneyText);
    }

    public static CompanySettlementFlowView from(
            CompanyMonthlySettlement s,
            List<CompanyCashTransaction> settlementTxs,
            String companyName,
            int hqLevel,
            MoneyText moneyText
    ) {
        if (s == null) {
            return null;
        }
        long opening = s.getOpeningCash();
        long closing = s.getPostMonthlyCash() != null ? s.getPostMonthlyCash() : s.getClosingCash();
        long delta = Math.subtractExact(closing, opening);
        long unpaid = Math.max(0L, s.getUnpaidAmount());

        // 받는 돈: 도움말(help-modal.js 돈 이름 항목) 및 기업 화면 명칭과 일치
        List<RawItem> rawIn = new ArrayList<>();
        addPositive(rawIn, "월 이용료", s.getSubscriptionRevenue());
        addPositive(rawIn, "기업 계약", s.getContractRevenue());
        addPositive(rawIn, "단기 프로젝트", s.getProjectRevenue());

        // 내는 돈: 월 정산 기본 항목
        long payroll = Math.max(0L, s.getPayrollCost());
        long operating = Math.max(0L, s.getCloudCost())
                + Math.max(0L, s.getPlatformCost())
                + Math.max(0L, s.getGlobalBranchCost());
        long work = Math.max(0L, s.getDevelopmentCost())
                + Math.max(0L, s.getMarketingCost())
                + Math.max(0L, s.getProjectCost())
                + Math.max(0L, s.getContractCost())
                + Math.max(0L, s.getIncidentCost());
        long tax = Math.max(0L, s.getCorporateTax());
        long interest = Math.max(0L, s.getFinancingCost());
        long principal = Math.max(0L, s.getDebtPrincipalPayment());

        // 월 처리 중 실제 장부(CompanyCashTransaction)에 기록된 투자·자동 지출
        long hqBuildCost = 0L;
        long branchBuildCost = 0L;
        long computeBuildCost = 0L;
        long orgUpgradeCost = 0L;
        long hireCost = 0L;
        long delegationNetCost = 0L;

        if (settlementTxs != null) {
            for (CompanyCashTransaction tx : settlementTxs) {
                if (tx == null) continue;
                String key = tx.getEventKey() == null ? "" : tx.getEventKey();
                long amt = tx.getAmount();
                if (key.startsWith("monthly:")) {
                    continue;
                }
                if (key.startsWith("hq:installment:") && amt < 0) {
                    hqBuildCost += -amt;
                } else if ((key.startsWith("branch:installment:") || key.startsWith("branch:upgrade-inst:")) && amt < 0) {
                    branchBuildCost += -amt;
                } else if (key.startsWith("compute:complete:") && amt < 0) {
                    computeBuildCost += -amt;
                } else if (key.startsWith("organization-upgrade:") && amt < 0) {
                    orgUpgradeCost += -amt;
                } else if ((key.startsWith("general-hire:") || key.startsWith("auto-hire:")) && amt < 0) {
                    hireCost += -amt;
                } else if (key.startsWith("dept-action:") && amt < 0) {
                    delegationNetCost += -amt;
                } else if (key.startsWith("dept-auto-rebate:") && amt > 0) {
                    delegationNetCost -= amt;
                }
            }
        }

        List<RawItem> rawOut = new ArrayList<>();
        addPositive(rawOut, "월급", payroll);
        addPositive(rawOut, "운영비", operating);
        addPositive(rawOut, "작업비", work);
        addPositive(rawOut, "법인세", tax);
        addPositive(rawOut, "회사채 이자", interest);
        addPositive(rawOut, "회사채 원금 상환", principal);
        addPositive(rawOut, "본사 공사비", hqBuildCost);
        addPositive(rawOut, "해외 사옥 공사비", branchBuildCost);
        addPositive(rawOut, "연산망 공사비", computeBuildCost);
        addPositive(rawOut, "조직 개편비", orgUpgradeCost);
        addPositive(rawOut, "채용비", hireCost);
        addPositive(rawOut, "비서에게 맡긴 일", delegationNetCost);

        List<Item> inflows = compress(rawIn, MAX_INFLOWS, "그 밖의 수입").stream()
                .map(r -> new Item(r.label(), r.amount(), "+" + moneyText.format(r.amount()), "in"))
                .toList();

        List<Item> outflows = compress(rawOut, MAX_OUTFLOWS, "그 밖의 지출").stream()
                .map(r -> new Item(r.label(), -r.amount(), "-" + moneyText.format(r.amount()), "out"))
                .toList();

        Item unpaidItem = unpaid > 0
                ? new Item("미지급(못 낸 돈)", unpaid, "+" + moneyText.format(unpaid), "unpaid")
                : null;

        String deltaText = delta > 0
                ? "+" + moneyText.format(delta)
                : delta < 0 ? "-" + moneyText.format(-delta) : "0원";

        int clampedLevel = Math.max(1, Math.min(5, hqLevel));
        return new CompanySettlementFlowView(
                s.getId() == null ? s.getPeriodIndex() : s.getId(),
                companyName == null ? "" : companyName,
                clampedLevel,
                s.getGameYear() + "년 " + s.getGameMonth() + "월 정산",
                opening,
                closing,
                delta,
                deltaText,
                unpaid,
                inflows,
                outflows,
                unpaidItem
        );
    }

    /** 화면 항목의 부호 있는 합계. openingCash + totalSignedDelta() == closingCash 여야 한다. */
    public long totalSignedDelta() {
        long sum = 0L;
        for (Item item : inflows) sum = Math.addExact(sum, item.signedAmount());
        for (Item item : outflows) sum = Math.addExact(sum, item.signedAmount());
        if (unpaidItem != null) sum = Math.addExact(sum, unpaidItem.signedAmount());
        return sum;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(360);
        sb.append("{\"key\":").append(key)
                .append(",\"companyName\":\"").append(escapeJson(companyName)).append('"')
                .append(",\"hqLevel\":").append(hqLevel)
                .append(",\"period\":\"").append(escapeJson(period)).append('"')
                .append(",\"openingCash\":").append(openingCash)
                .append(",\"closingCash\":").append(closingCash)
                .append(",\"cashDelta\":").append(cashDelta);
        if (unpaidAmount > 0) sb.append(",\"unpaidAmount\":").append(unpaidAmount);
        sb.append(",\"inflows\":");
        appendItemsJson(sb, inflows);
        sb.append(",\"outflows\":");
        appendItemsJson(sb, outflows);
        if (unpaidItem != null) {
            sb.append(",\"unpaidItem\":");
            appendItemJson(sb, unpaidItem);
        }
        sb.append('}');
        return sb.toString();
    }

    private record RawItem(String label, long amount) {}

    private static void addPositive(List<RawItem> list, String label, long amount) {
        if (amount > 0) {
            list.add(new RawItem(label, amount));
        }
    }

    private static List<RawItem> compress(List<RawItem> items, int maxCount, String otherLabel) {
        if (items.size() <= maxCount) {
            return items.stream()
                    .sorted(Comparator.comparingLong(RawItem::amount).reversed())
                    .toList();
        }
        List<RawItem> sorted = items.stream()
                .sorted(Comparator.comparingLong(RawItem::amount).reversed())
                .toList();
        List<RawItem> kept = new ArrayList<>(sorted.subList(0, maxCount - 1));
        long rest = sorted.subList(maxCount - 1, sorted.size()).stream().mapToLong(RawItem::amount).sum();
        if (rest > 0) {
            kept.add(new RawItem(otherLabel, rest));
        }
        return kept;
    }

    private static void appendItemsJson(StringBuilder sb, List<Item> items) {
        sb.append('[');
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            appendItemJson(sb, items.get(i));
        }
        sb.append(']');
    }

    private static void appendItemJson(StringBuilder sb, Item item) {
        sb.append("{\"label\":\"").append(escapeJson(item.label())).append('"')
                .append(",\"signedAmount\":").append(item.signedAmount()).append('}');
    }

    static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '<' -> out.append("\\u003c");
                case '>' -> out.append("\\u003e");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
