package com.game.buildingstory.web;

import com.game.buildingstory.domain.CompanyMonthlySettlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 기업 월 정산일 연출용 현금 흐름 뷰.
 * CompanyMonthlySettlement에 저장된 실제 값만 사용하며,
 * openingCash + sum(inflows) + sum(outflows) + (unpaidItem) == closingCash 를 항상 만족한다.
 */
public record CompanySettlementFlowView(
        long key,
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

    public static CompanySettlementFlowView from(CompanyMonthlySettlement s, MoneyText moneyText) {
        if (s == null) {
            return null;
        }
        long opening = s.getOpeningCash();
        long closing = s.getClosingCash();
        long delta = closing - opening;
        long unpaid = Math.max(0L, s.getUnpaidAmount());

        List<RawItem> rawIn = new ArrayList<>();
        addPositive(rawIn, "월 이용료", s.getSubscriptionRevenue());
        addPositive(rawIn, "기업 계약 대금", s.getContractRevenue());
        addPositive(rawIn, "납품 대금", s.getProjectRevenue());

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

        List<RawItem> rawOut = new ArrayList<>();
        addPositive(rawOut, "월급", payroll);
        addPositive(rawOut, "운영비", operating);
        addPositive(rawOut, "작업비", work);
        addPositive(rawOut, "법인세", tax);
        addPositive(rawOut, "회사채 이자", interest);
        addPositive(rawOut, "회사채 원금 상환", principal);

        long totalIn = rawIn.stream().mapToLong(RawItem::amount).sum();
        long billedOut = rawOut.stream().mapToLong(RawItem::amount).sum();
        // 정산일 처리 중 사옥 분납금·자체 연산망 완공금 등 투자 지출이 함께 출금된 차액을 찾아 표시한다.
        long residualOut = opening + totalIn - billedOut + unpaid - closing;
        if (residualOut > 0) {
            rawOut.add(new RawItem("사옥·연산망 공사비", residualOut));
        } else if (residualOut < 0) {
            rawIn.add(new RawItem("기타 입금", -residualOut));
        }

        List<Item> inflows = compress(rawIn, MAX_INFLOWS, "기타 수입").stream()
                .map(r -> new Item(r.label(), r.amount(), "+" + moneyText.format(r.amount()), "in"))
                .toList();

        List<Item> outflows = compress(rawOut, MAX_OUTFLOWS, "기타 지출").stream()
                .map(r -> new Item(r.label(), -r.amount(), "-" + moneyText.format(r.amount()), "out"))
                .toList();

        Item unpaidItem = unpaid > 0
                ? new Item("미지급(못 낸 돈)", unpaid, "+" + moneyText.format(unpaid), "unpaid")
                : null;

        String deltaText = delta > 0
                ? "+" + moneyText.format(delta)
                : delta < 0 ? "-" + moneyText.format(-delta) : "0원";

        return new CompanySettlementFlowView(
                s.getId() == null ? s.getPeriodIndex() : s.getId(),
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
        for (Item item : inflows) sum += item.signedAmount();
        for (Item item : outflows) sum += item.signedAmount();
        if (unpaidItem != null) sum += unpaidItem.signedAmount();
        return sum;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(320);
        sb.append("{\"key\":").append(key)
                .append(",\"period\":\"").append(escapeJson(period)).append('"')
                .append(",\"openingCash\":").append(openingCash)
                .append(",\"closingCash\":").append(closingCash)
                .append(",\"cashDelta\":").append(cashDelta)
                .append(",\"cashDeltaText\":\"").append(escapeJson(cashDeltaText)).append('"')
                .append(",\"unpaidAmount\":").append(unpaidAmount)
                .append(",\"inflows\":");
        appendItemsJson(sb, inflows);
        sb.append(",\"outflows\":");
        appendItemsJson(sb, outflows);
        sb.append(",\"unpaidItem\":");
        if (unpaidItem == null) {
            sb.append("null");
        } else {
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
                .append(",\"signedAmount\":").append(item.signedAmount())
                .append(",\"formattedAmount\":\"").append(escapeJson(item.formattedAmount())).append('"')
                .append(",\"kind\":\"").append(escapeJson(item.kind())).append("\"}");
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
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
