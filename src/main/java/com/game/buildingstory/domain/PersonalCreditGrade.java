package com.game.buildingstory.domain;

/**
 * 부동산 단계 개인 신용등급(AAA~B).
 * 기업의 회사채 신용등급과 별개이며, 개인 담보대출 LTV·연이율·임대수익 신용한도 배수를 결정한다.
 */
public enum PersonalCreditGrade {
    AAA(6, 320, 70, 18, "최우량 PB"),
    AA(5, 360, 65, 15, "우량 자산가"),
    A(4, 420, 62, 14, "안정 우대"),
    BBB(3, 480, 60, 12, "기본 등급"),
    BB(2, 560, 55, 6, "주의 구간"),
    B(1, 680, 50, 0, "연체 제한");

    private final int rank;
    private final int annualInterestBps;
    private final int ltvPercent;
    private final int rentLimitMonths;
    private final String label;

    PersonalCreditGrade(int rank, int annualInterestBps, int ltvPercent, int rentLimitMonths, String label) {
        this.rank = rank;
        this.annualInterestBps = annualInterestBps;
        this.ltvPercent = ltvPercent;
        this.rentLimitMonths = rentLimitMonths;
        this.label = label;
    }

    public int getRank() {
        return rank;
    }

    public int getAnnualInterestBps() {
        return annualInterestBps;
    }

    public int getLtvPercent() {
        return ltvPercent;
    }

    public int getRentLimitMonths() {
        return rentLimitMonths;
    }

    public String getLabel() {
        return label;
    }

    public String rateText() {
        return String.format("연 %.1f%%", annualInterestBps / 100.0);
    }

    public boolean isHigherThan(PersonalCreditGrade other) {
        return other == null || this.rank > other.rank;
    }

    public static PersonalCreditGrade fromName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        for (PersonalCreditGrade grade : values()) {
            if (grade.name().equalsIgnoreCase(name.trim())) {
                return grade;
            }
        }
        return null;
    }
}
