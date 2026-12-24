package com.game.buildingstory.service;

import java.util.List;

/** 종목 상세에 보여주는 경영 성향, 지금 하는 일, 지난 결정. */
public record CompanyDecisionView(String stanceText, Row current, List<Row> past) {
    public record Row(String title, String detail, String dateText, String goal, String changes, String result) {
    }
}
