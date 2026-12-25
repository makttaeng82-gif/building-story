package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.domain.StockTradeHistory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 주식 화면에서 분기 배당 입금을 한 장의 전표로 보여 주기 위한 요약 모델.
 *
 * <p>별도 DB 열이나 추가 쿼리 없이 최근 체결 기록({@link StockTradeHistory})의 "배당" 행을 묶어
 * 가장 최근 분기 배당 1건만 추려 낸다. 자기 회사(player-company)는 개인 배당 경로가 달라 제외한다.</p>
 */
public record StockDividendSlipView(
        String key,
        long playerId,
        int elapsedDays,
        String quarterLabel,
        String dateLabel,
        int stockCount,
        long totalAmount,
        List<Item> items
) {
    public static final String DIVIDEND_TRADE_TYPE = "배당";
    public static final String PLAYER_COMPANY_KEY = "player-company";
    public static final int MAX_VISIBLE_ROWS = 4;

    public record Item(
            String name,
            long perShare,
            long quantity,
            long amount,
            int otherCount
    ) {
        public boolean isSummary() {
            return otherCount > 0;
        }
    }

    public static Optional<StockDividendSlipView> fromHistories(List<StockTradeHistory> histories, long playerId) {
        if (histories == null || histories.isEmpty()) {
            return Optional.empty();
        }
        int latestDay = -1;
        for (StockTradeHistory history : histories) {
            if (!isPersonalMarketDividend(history)) {
                continue;
            }
            if (history.getElapsedDays() > latestDay) {
                latestDay = history.getElapsedDays();
            }
        }
        if (latestDay < 0) {
            return Optional.empty();
        }

        Map<String, Bucket> byStock = new LinkedHashMap<>();
        for (StockTradeHistory history : histories) {
            if (!isPersonalMarketDividend(history) || history.getElapsedDays() != latestDay) {
                continue;
            }
            String stockKey = history.getStockKey() == null ? history.getStockName() : history.getStockKey();
            Bucket bucket = byStock.computeIfAbsent(stockKey, ignored -> new Bucket(history.getStockName()));
            bucket.quantity += history.getQuantity();
            bucket.amount += history.getNetAmount();
            bucket.perShare = history.getPrice();
        }
        if (byStock.isEmpty()) {
            return Optional.empty();
        }

        List<Bucket> sorted = new ArrayList<>(byStock.values());
        sorted.sort(Comparator.comparingLong((Bucket b) -> b.amount).reversed()
                .thenComparing(b -> b.name, Comparator.nullsLast(String::compareTo)));

        long totalAmount = 0L;
        for (Bucket bucket : sorted) {
            totalAmount += bucket.amount;
        }
        if (totalAmount <= 0L) {
            return Optional.empty();
        }

        List<Item> items = new ArrayList<>();
        if (sorted.size() <= MAX_VISIBLE_ROWS) {
            for (Bucket bucket : sorted) {
                items.add(bucket.toItem());
            }
        } else {
            int individualLimit = MAX_VISIBLE_ROWS - 1;
            for (int i = 0; i < individualLimit; i++) {
                items.add(sorted.get(i).toItem());
            }
            long otherAmount = 0L;
            int otherCount = sorted.size() - individualLimit;
            for (int i = individualLimit; i < sorted.size(); i++) {
                otherAmount += sorted.get(i).amount;
            }
            items.add(new Item("외 " + otherCount + "종목", 0L, 0L, otherAmount, otherCount));
        }

        return Optional.of(new StockDividendSlipView(
                playerId + ":" + latestDay,
                playerId,
                latestDay,
                GameCalendar.quarterTextFromElapsedDay(latestDay),
                GameCalendar.dateText(latestDay),
                sorted.size(),
                totalAmount,
                List.copyOf(items)
        ));
    }

    private static boolean isPersonalMarketDividend(StockTradeHistory history) {
        return history != null
                && DIVIDEND_TRADE_TYPE.equals(history.getTradeType())
                && !PLAYER_COMPANY_KEY.equals(history.getStockKey())
                && history.getQuantity() > 0L
                && history.getNetAmount() > 0L;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(256);
        sb.append('{');
        sb.append("\"key\":\"").append(escape(key)).append("\",");
        sb.append("\"playerId\":").append(playerId).append(',');
        sb.append("\"elapsedDays\":").append(elapsedDays).append(',');
        sb.append("\"quarterLabel\":\"").append(escape(quarterLabel)).append("\",");
        sb.append("\"dateLabel\":\"").append(escape(dateLabel)).append("\",");
        sb.append("\"stockCount\":").append(stockCount).append(',');
        sb.append("\"totalAmount\":").append(totalAmount).append(',');
        sb.append("\"items\":[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            Item item = items.get(i);
            sb.append('{');
            sb.append("\"name\":\"").append(escape(item.name())).append("\",");
            sb.append("\"perShare\":").append(item.perShare()).append(',');
            sb.append("\"quantity\":").append(item.quantity()).append(',');
            sb.append("\"amount\":").append(item.amount()).append(',');
            sb.append("\"otherCount\":").append(item.otherCount());
            sb.append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    private static String escape(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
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

    private static final class Bucket {
        final String name;
        long quantity;
        long amount;
        long perShare;

        Bucket(String name) {
            this.name = name;
        }

        Item toItem() {
            long effectivePerShare = quantity > 0L ? (amount / quantity) : perShare;
            return new Item(name, effectivePerShare, quantity, amount, 0);
        }
    }
}
