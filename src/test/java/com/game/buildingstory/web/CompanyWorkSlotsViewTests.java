package com.game.buildingstory.web;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyWorkSlotsViewTests {
    @Test
    void explainsWhichWorksFillTheCompanySlotsEvenWhenTheDepartmentIsFree() {
        var view = new CompanyWorkSlotsView(3, 3, 0, "네온소프트 구축 2개, 상장 준비 1개",
                Map.of("sales", new CompanyWorkSlotsView.DepartmentSlots("영업마케팅팀", 0, 3)));

        assertThat(view.departments().get("sales").full()).isFalse();
        assertThat(view.shortageText(1)).isEqualTo(
                "회사 전체 슬롯이 모두 찼습니다. 지금 쓰는 일: 네온소프트 구축 2개, 상장 준비 1개. 1개가 비면 시작할 수 있습니다.");
    }

    @Test
    void countsHowManySlotsMustBeFreed() {
        assertThat(new CompanyWorkSlotsView(2, 3, 0, "상장 준비 1개", Map.of()).shortageText(1)).isEmpty();
        assertThat(new CompanyWorkSlotsView(2, 3, 0, "상장 준비 1개", Map.of()).shortageText(2))
                .contains("2개 필요한데 1개 남았습니다", "1개가 비면");
        // 지분이 줄어 한도가 이미 쓰는 수보다 작아진 경우
        assertThat(new CompanyWorkSlotsView(3, 1, 2, "상장 준비 1개", Map.of()).shortageText(1)).contains("3개가 비면");
        // 한도가 필요한 수보다 작으면 기다려도 시작할 수 없다.
        assertThat(new CompanyWorkSlotsView(0, 1, 2, "", Map.of()).shortageText(2))
                .isEqualTo("회사 전체 슬롯 한도가 1개라 2개를 쓰는 업무는 시작할 수 없습니다.");
    }

    @Test
    void namesTheFullDepartmentWhenTheCompanyStillHasRoom() {
        var view = new CompanyWorkSlotsView(1, 4, 0, "", Map.of(
                "development", new CompanyWorkSlotsView.DepartmentSlots("AI개발팀", 1, 1),
                "operations", new CompanyWorkSlotsView.DepartmentSlots("서비스운영팀", 0, 1)));
        assertThat(view.blocker(2, "development,operations")).isEqualTo("AI개발팀 슬롯 부족");
        assertThat(view.blocker(1, "operations")).isEmpty();
        assertThat(view.blocker(4, "operations")).isEqualTo("회사 전체 슬롯 부족");
    }
}
