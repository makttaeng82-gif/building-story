package com.game.buildingstory.service;

import com.game.buildingstory.domain.CompanyMonthlySettlement;
import com.game.buildingstory.domain.PlayerCompany;
import com.game.buildingstory.web.MoneyText;
import org.springframework.stereotype.Service;

/**
 * 기업 신기록 순간(월매출 최고 기록, 유료 이용자 100만·1,000만 돌파) 판정과 직렬화.
 * - 업데이트 전부터 이미 넘은 기록은 첫 실행 때 갑자기 터지지 않도록 기준을 먼저 맞춘다.
 * - 월매출은 지난번 축하한 기록보다 20% 이상 높고 6개월 이상 지났을 때만 축하한다.
 * - 같은 달에 여러 개면 가장 큰 것 하나만 남긴다 (1,000만 > 100만 > 월매출).
 */
@Service
public class CompanyRecordService {
    public static final long USERS_TIER_1 = 1_000_000L;
    public static final long USERS_TIER_2 = 10_000_000L;
    public static final int REVENUE_COOLDOWN_MONTHS = 6;
    public static final int REVENUE_MIN_INCREASE_PERCENT = 20;

    public enum Kind {
        USERS_10M,
        USERS_1M,
        REVENUE_PEAK
    }

    public record RecordEvent(int periodIndex, Kind kind, long value, long previous) {}

    public record RecordView(
            int periodIndex,
            String kind,
            String title,
            String valueText,
            String subText,
            String metricLabel
    ) {
        public String toJson() {
            return "{\"periodIndex\":" + periodIndex
                    + ",\"kind\":\"" + escape(kind) + '"'
                    + ",\"title\":\"" + escape(title) + '"'
                    + ",\"valueText\":\"" + escape(valueText) + '"'
                    + ",\"subText\":\"" + escape(subText) + '"'
                    + ",\"metricLabel\":\"" + escape(metricLabel) + "\"}";
        }

        private static String escape(String s) {
            if (s == null) return "";
            return s.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("<", "\\u003c")
                    .replace(">", "\\u003e");
        }
    }

    /**
     * 월 정산 직후 신기록 여부를 판정해 회사에 기록한다.
     *
     * @param company            정산 대상 회사
     * @param settlement         방금 확정된 월 정산
     * @param previousPaidUsers  이번 정산 직전의 유료 이용자 수 (기존 세이브 초기화용)
     * @param previousMaxRevenue 이번 정산 이전까지의 최고 월매출 (기존 세이브 초기화용, 없으면 0)
     * @return 이번 달에 축하할 신기록이 있으면 RecordEvent, 없으면 null
     */
    public RecordEvent evaluateAfterSettlement(
            PlayerCompany company,
            CompanyMonthlySettlement settlement,
            long previousPaidUsers,
            long previousMaxRevenue
    ) {
        if (company == null || settlement == null) {
            return null;
        }
        int periodIndex = settlement.getPeriodIndex();
        long revenue = Math.max(0L, settlement.getTotalRevenue());
        long paidUsers = settlement.getPaidUsers() != null ? settlement.getPaidUsers() : company.getPaidUsers();

        // 1) 기존 세이브 초기화: 업데이트 전 이미 넘긴 기록은 첫 실행 때 터지지 않게 기준을 맞춘다.
        if (company.getCelebratedUserTier() == null) {
            int baselineTier = previousPaidUsers >= USERS_TIER_2 ? 2
                    : previousPaidUsers >= USERS_TIER_1 ? 1 : 0;
            company.updateCelebratedUserTier(baselineTier);
        }
        boolean justInitializedFirstRevenue = false;
        if (company.getCelebratedPeakRevenue() == null || company.getCelebratedPeakRevenue() <= 0) {
            if (previousMaxRevenue > 0) {
                company.updateCelebratedPeakRevenue(previousMaxRevenue, Math.max(1, periodIndex - 1));
            } else if (revenue > 0) {
                company.updateCelebratedPeakRevenue(revenue, periodIndex);
                justInitializedFirstRevenue = true;
            }
        }

        // 2) 후보 판정: 같은 달에 여러 개면 가장 큰 것 하나만 선택 (1,000만 > 100만 > 월매출)
        int currentTier = company.getCelebratedUserTier() == null ? 0 : company.getCelebratedUserTier();
        RecordEvent event = null;

        if (paidUsers >= USERS_TIER_2 && currentTier < 2) {
            company.updateCelebratedUserTier(2);
            event = new RecordEvent(periodIndex, Kind.USERS_10M, paidUsers, USERS_TIER_2);
        } else if (paidUsers >= USERS_TIER_1 && currentTier < 1) {
            company.updateCelebratedUserTier(1);
            event = new RecordEvent(periodIndex, Kind.USERS_1M, paidUsers, USERS_TIER_1);
        } else if (!justInitializedFirstRevenue && qualifiesRevenuePeak(company, periodIndex, revenue)) {
            long prevPeak = company.getCelebratedPeakRevenue();
            company.updateCelebratedPeakRevenue(revenue, periodIndex);
            event = new RecordEvent(periodIndex, Kind.REVENUE_PEAK, revenue, prevPeak);
        }

        company.updateLatestRecordEvent(event == null ? null : encode(event));
        return event;
    }

    public static boolean qualifiesRevenuePeak(PlayerCompany company, int periodIndex, long revenue) {
        Long peak = company.getCelebratedPeakRevenue();
        Integer peakMonth = company.getCelebratedPeakRevenueMonth();
        if (peak == null || peak <= 0 || peakMonth == null) {
            return false;
        }
        if (periodIndex - peakMonth < REVENUE_COOLDOWN_MONTHS) {
            return false;
        }
        // 오버플로우 없이 ceil(peak * 1.2)를 계산한다.
        long increase = peak / 5L + (peak % 5L == 0L ? 0L : 1L);
        if (peak > Long.MAX_VALUE - increase) {
            return false;
        }
        long required = peak + increase;
        return revenue >= required;
    }

    public static String encode(RecordEvent event) {
        if (event == null) return null;
        return event.periodIndex() + "|" + event.kind().name() + "|" + event.value() + "|" + event.previous();
    }

    public static RecordEvent decode(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String[] parts = raw.split("\\|");
        if (parts.length != 4) return null;
        try {
            return new RecordEvent(
                    Integer.parseInt(parts[0]),
                    Kind.valueOf(parts[1]),
                    Long.parseLong(parts[2]),
                    Long.parseLong(parts[3])
            );
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public static RecordView viewFor(PlayerCompany company, CompanyMonthlySettlement latest, MoneyText moneyText) {
        if (company == null || latest == null) return null;
        RecordEvent event = decode(company.getLatestRecordEvent());
        if (event == null || event.periodIndex() != latest.getPeriodIndex()) {
            return null;
        }
        return switch (event.kind()) {
            case USERS_10M -> new RecordView(
                    event.periodIndex(),
                    event.kind().name(),
                    "유료 이용자 1,000만 돌파",
                    String.format("%,d명", event.value()),
                    "전 세계가 쓰는 대표 AI 서비스로 올라섰습니다",
                    "유료 이용자"
            );
            case USERS_1M -> new RecordView(
                    event.periodIndex(),
                    event.kind().name(),
                    "유료 이용자 100만 돌파",
                    String.format("%,d명", event.value()),
                    "첫 100만 유료 이용자를 넘어섰습니다",
                    "유료 이용자"
            );
            case REVENUE_PEAK -> new RecordView(
                    event.periodIndex(),
                    event.kind().name(),
                    "월매출 최고 기록",
                    moneyText.format(event.value()),
                    "이전 최고 기록 " + moneyText.format(event.previous()) + "을 넘어섰습니다",
                    "최근 월매출"
            );
        };
    }
}
