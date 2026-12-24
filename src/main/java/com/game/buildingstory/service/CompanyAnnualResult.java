package com.game.buildingstory.service;

/**
 * 연간 결산에 함께 싣는 회사 한 해 성과.
 *
 * <p>결산 기록은 한 줄 문자열로 저장한다. 이 값은 개인 결산 9칸 뒤에 붙으며, 회사가 없던 해나
 * 이 기능 이전의 기록에는 없다.</p>
 */
public record CompanyAnnualResult(
        String stageName,
        int months,
        long revenue,
        long operatingProfit,
        long paidUsers,
        Long previousPaidUsers,
        long enterpriseValue,
        boolean promoted,
        boolean gradeRaised
) {
    private static final int OFFSET = 9;
    private static final int LENGTH = 9;

    /** 승급한 해에는 결산 등급을 한 단계 올린다. 이미 최고 등급이면 그대로다. */
    static String raise(String grade) {
        return switch (grade) {
            case "C" -> "B";
            case "B" -> "A";
            default -> "S";
        };
    }

    CompanyAnnualResult withGradeRaised(boolean raised) {
        return new CompanyAnnualResult(stageName, months, revenue, operatingProfit, paidUsers,
                previousPaidUsers, enterpriseValue, promoted, raised);
    }

    String serialize() {
        return "|" + stageName + "|" + months + "|" + revenue + "|" + operatingProfit + "|" + paidUsers + "|"
                + (previousPaidUsers == null ? "" : previousPaidUsers) + "|" + enterpriseValue + "|"
                + promoted + "|" + gradeRaised;
    }

    static CompanyAnnualResult parse(String[] parts) {
        if (parts.length < OFFSET + LENGTH) {
            return null;
        }
        return new CompanyAnnualResult(
                parts[OFFSET],
                Integer.parseInt(parts[OFFSET + 1]),
                Long.parseLong(parts[OFFSET + 2]),
                Long.parseLong(parts[OFFSET + 3]),
                Long.parseLong(parts[OFFSET + 4]),
                parts[OFFSET + 5].isBlank() ? null : Long.valueOf(parts[OFFSET + 5]),
                Long.parseLong(parts[OFFSET + 6]),
                Boolean.parseBoolean(parts[OFFSET + 7]),
                Boolean.parseBoolean(parts[OFFSET + 8]));
    }
}
