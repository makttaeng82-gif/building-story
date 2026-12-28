package com.game.buildingstory.service;

import java.util.List;

/**
 * 자산 흐름 창에 넘기는 자료. 개인 돈을 보여 주고 회사는 지분 한 칸만 넣는다.
 *
 * <p>금액은 화면에 그대로 찍을 글자다. tone은 good, bad, 빈 글자 중 하나이고 0원인 줄은 목록에서 뺀다.
 * 그래프와 자산 비중은 기존 netWorthTrend, assetMix를 그대로 쓴다.</p>
 */
public record AssetFlowView(String netWorthText, Change lastMonth, Stake stake, Month month, List<PastYear> past) {

    /** 두 기준일이 쌓이기 전에는 lastMonth가 null이다. totalText에는 회사와 오간 돈을 넣지 않는다. */
    public record Change(String periodText, String totalText, String tone,
                         List<Cause> causes, String otherText, List<CompanyMove> companyMoves) {}

    /** barPercent는 가장 큰 원인을 100으로 둔 막대 길이다. */
    public record Cause(String label, String amountText, String tone, int barPercent) {}

    /** 회사에 넣은 돈·지분을 판 돈. 손익이 아니라 옮긴 돈이다. */
    public record CompanyMove(String label, String amountText) {}

    /** 회사가 없으면 null이다. */
    public record Stake(String shareText, String valueText, String image) {}

    public record Month(String periodText, String totalText, String tone,
                        List<Group> groups, List<CompanyMove> companyMoves, List<Row> expected) {}

    public record Group(String title, List<Row> rows) {}

    public record Row(String label, String amountText, String tone) {}

    /** 회사 등급이 없던 해는 companyGrade가 null이고 화면에는 "결산"으로 적는다. */
    public record PastYear(int year, String netWorthText, String growthText, boolean growthPositive,
                           String grade, String companyGrade) {}
}
