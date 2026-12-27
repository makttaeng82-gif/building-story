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
    }
}
