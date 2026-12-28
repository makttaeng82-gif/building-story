package com.game.buildingstory.service;

import java.util.List;

/**
 * 연간 결산 화면에 넘기는 자료. 개인 결산 한 장과, 회사가 있던 해에만 회사 결산 한 장이다.
 *
 * <p>문구와 금액은 모두 화면에 그대로 찍을 수 있는 글자로 넘긴다. 기록이 없는 항목은 목록에서 뺀다.</p>
 */
public record AnnualReviewView(int year, PersonalPage personal, CompanyPage company) {

    /** growth가 0보다 작으면 줄어든 해다. nextText는 다음 등급 기준이며 최고 등급이면 비어 있다. */
    public record PersonalPage(String grade, String gradeLabel, String image,
                               long netWorth, String netWorthText, long growth, String growthText,
                               String basisText, String nextText,
                               List<Fact> facts, List<Moment> moments, Comment comment) {}

    /**
     * 예전 결산에는 회사 등급이 없어 grade가 null이다. 이때 checks는 비어 있고 도장을 찍지 않는다.
     * revenueChange는 작년 매출이 없으면 null이다.
     */
    public record CompanyPage(String companyName, String grade, String gradeLabel, String image,
                              long revenue, String revenueText, Long revenueChange, String revenueChangeText,
                              List<Check> checks, List<Fact> facts, List<Moment> moments, Comment comment) {}

    /** tone은 good, bad, 빈 글자 중 하나다. note는 없으면 비어 있다. */
    public record Fact(String label, String value, String note, String tone) {}

    /** when은 "4월"처럼 짧은 시점이다. */
    public record Moment(String when, String text) {}

    /** 근거가 될 기록이 없으면 Comment 자체가 null이다. */
    public record Comment(String name, String image, String text) {}

    public record Check(String label, boolean met) {}
}
