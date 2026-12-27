package com.game.buildingstory.web;

import com.game.buildingstory.service.CompanyCustomerContractService.ContractStep;
import com.game.buildingstory.service.CompanyDilemmaService.DilemmaView;
import com.game.buildingstory.service.CompanyGuidance;
import com.game.buildingstory.service.CompanyGuidance.Action;
import com.game.buildingstory.service.CompanyGuidance.ActionType;
import com.game.buildingstory.service.CompanyGuidance.Bottleneck;
import com.game.buildingstory.service.CompanyGuidance.Flow;
import com.game.buildingstory.service.CompanyGuidance.Issue;
import com.game.buildingstory.service.CompanyNextStepService;
import com.game.buildingstory.web.CompanyDecisionView.Item;
import com.game.buildingstory.web.CompanyDecisionView.Order;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyDecisionViewTests {
    /** 1월 31일. 정산 두 번 뒤는 3월 1일이라 29일 남는다. */
    private static final int TODAY = 31;
    private static final Item INCIDENT = Item.go(Order.DAMAGE, "danger", "긴급", "연산장비 장애 · 중대", "피해", "바로 결정", "장애 대응하기", "core-product:incident");
    private static final DilemmaView DILEMMA = new DilemmaView(1L, "전략 제휴", "독점 공급 제안", "", "1개월 내 결재", 1, List.of());

    @Test
    void eachEventAppearsOnceAndUrgentOnesComeFirst() {
        var view = decide(List.of(contract("기업계약 제안 1건"), INCIDENT),
                List.of(issue("INCIDENT", "danger"), capacity("danger", true), issue("DILEMMA", "warn"), issue("TECH_DEBT", "danger")), DILEMMA, null);

        assertThat(view.items()).extracting(Item::title)
                .containsExactly("연산장비 장애 · 중대", "CAPACITY 제목", "독점 공급 제안", "기업계약 제안 1건", "TECH_DEBT 제목");
        // 기한이 가까운 것부터 보인다.
        assertThat(view.items().get(2).due()).isEqualTo("D-1");
        assertThat(view.items().get(3).due()).isEqualTo("D-29");
        // 다음 정산에 끝나는 안건은 긴급이 아니어도 다른 탭에서 알린다.
        assertThat(view.pressing()).extracting(Item::title).containsExactly("연산장비 장애 · 중대", "CAPACITY 제목", "독점 공급 제안");
        assertThat(view.hiddenCount()).isEqualTo(2);
        // 권장은 수치가 나빠도 긴급으로 세지 않는다.
        assertThat(view.urgentCount()).isEqualTo(2);
        assertThat(view.hiddenUrgentCount()).isZero();
    }

    @Test
    void differentEventsOfTheSameKindStaySeparate() {
        var view = decide(List.of(contract("같은 이름"), contract("같은 이름")), List.of(), null, null);
        assertThat(view.items()).hasSize(2);
    }

    @Test
    void reservedExpansionIsOnlyANoteUnderTheFlow() {
        var view = decide(List.of(), List.of(capacity("good", false)), null, null);
        assertThat(view.items()).isEmpty();
        assertThat(view.flowNote()).startsWith("CAPACITY 제목");
    }

    @Test
    void waitingIsNotADecisionButARecommendationIs() {
        var waiting = decide(List.of(), List.of(), null, new ContractStep(CompanyNextStepService.WAITING, "제품을 개선하는 중입니다", "보기", "core-product:product"));
        assertThat(waiting.items()).isEmpty();
        assertThat(waiting.calmText()).isEqualTo("제품을 개선하는 중입니다");

        var step = new ContractStep("기업계약 제안이 와 있습니다", "", "제안 보기", "contracts");
        assertThat(decide(List.of(), List.of(), null, step).items()).hasSize(1);
        // 제안 자체가 이미 한 줄로 있으면 같은 일을 다시 권하지 않는다.
        assertThat(decide(List.of(contract("기업계약 제안 1건")), List.of(), null, step).items()).hasSize(1);
    }

    private static CompanyDecisionView decide(List<Item> items, List<Issue> issues, DilemmaView dilemma, ContractStep next) {
        return CompanyDecisionView.of(items, new CompanyGuidance(new Flow(10, 10, 10, 10, 0, Bottleneck.NONE, 50), issues),
                dilemma, null, List.of(), null, 0, next, "", TODAY);
    }

    private static Item contract(String title) {
        return Item.offer(title, 2, TODAY, "contracts");
    }

    private static Issue issue(String key, String tone) {
        return new Issue(key, tone, key + " 제목", "이유", "", List.of(new Action(ActionType.NAVIGATE, "보기", "", "", "", "", "보기", true, "", key, "", Map.of())));
    }

    private static Issue capacity(String tone, boolean enabled) {
        return new Issue("CAPACITY", tone, "CAPACITY 제목", "이유", "",
                List.of(new Action(ActionType.CLOUD, "늘리기", "", "", "", "", "변경 예약", enabled, "", "compute:cloud", "", Map.of())));
    }
}
