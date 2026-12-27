package com.game.buildingstory.web;

import java.util.List;

/** 고객사 창의 목록. 계약 종류별로 묶는다. */
public record CompanyClientBoardView(int servedCount, int totalCount, List<Group> groups) {
    /** 기업계약 화면에 보이는 다음 고객. */
    public record Target(
            String key, boolean chosen, String clientName, String monogram, String color,
            String projectName, String term, String monthlyFee,
            List<Check> checks, boolean met, boolean ready, String guide, String actionLabel, String actionTarget, String stockTip
    ) {
    }

    /** 계약하기 전에 확인하는 내용. blocker가 비어 있어야 계약할 수 있다. */
    public record Deal(
            Target client, CompanyOutlookView outlook, String incomeDetail, String costDetail, String build, String risk,
            String lateWarning, String capacityWarning, String blocker
    ) {
    }

    public record Check(String label, int current, int required, boolean met) {
        public int percent() {
            return Math.min(100, Math.max(0, current) * 100 / Math.max(1, required));
        }

        public String text() {
            return current + " / " + required + (met ? " 충족" : " · " + (required - current) + " 부족");
        }
    }

    public record Group(String typeName, String stageText, boolean open, List<Row> rows) {
    }

    /** tone은 색을 고르는 이름이다. selectable이면 눌러서 계약 내용을 볼 수 있다. */
    public record Row(
            String key, String clientName, String monogram, String color,
            String status, String tone, String conditions, String monthlyFee, boolean target, boolean selectable
    ) {
    }
}
