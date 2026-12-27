package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameCalendar;
import com.game.buildingstory.service.CompanyCustomerContractService.ContractStep;
import com.game.buildingstory.service.CompanyDepartmentActionService.ExternalEventResponseView;
import com.game.buildingstory.service.CompanyDilemmaService.DilemmaView;
import com.game.buildingstory.service.CompanyGuidance;
import com.game.buildingstory.service.CompanyNextStepService;
import com.game.buildingstory.service.CompanySecretaryAdvisorService.CrossDeptMediation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 운영 탭의 "대표가 결정할 일". 일마다 만드는 곳이 하나뿐이라 같은 일이 두 번 나오지 않는다.
 *
 * @param calmTitle 결정할 일이 없을 때 대신 보여 줄 한 줄
 * @param pressing  다른 탭에서도 알릴 일. 긴급하거나 다음 정산에 기한이 끝난다
 * @param flowNote  예약을 마쳐 기다리기만 하면 되는 증설 안내
 */
public record CompanyDecisionView(List<Item> items, List<Item> pressing, String calmTitle, String calmText, String flowNote) {
    public static final int VISIBLE_ROWS = 3;
    private static final int NO_DEADLINE = Integer.MAX_VALUE;

    /** 위에 있을수록 먼저 보여 준다. */
    public enum Order { DAMAGE, URGENT, DATED, OPEN, ADVICE }

    /**
     * @param dueDay 기한이 끝나는 날(경과일). 없으면 NO_DEADLINE
     * @param opens 창을 여는 일이면 dilemma 또는 rival, 아니면 빈 문자열
     * @param plan  그 자리에서 비용과 효과를 비교해 실행하는 증설 계획. 없으면 null
     */
    public record Item(Order order, String tone, String tag, String title, String text, String due, int dueDay,
                       String button, String target, String opens, CompanyGuidance.Issue plan) {
        static Item go(Order order, String tone, String tag, String title, String text, String due, String button, String target) {
            return new Item(order, tone, tag, title, text, due, NO_DEADLINE, button, target, "", null);
        }

        static Item offer(String title, int settlements, int today, String target) {
            int dueDay = settlementDay(settlements, today);
            return new Item(Order.DATED, "warn", "제안", title, "조건을 보고 수락할지 정하세요", "D-" + (dueDay - today), dueDay, "제안 보기", target, "", null);
        }

        static Item open(String tag, DilemmaView card, int today, String text, String button, String opens) {
            int dueDay = settlementDay(card.remainingMonths(), today);
            return new Item(Order.DATED, "warn", tag, card.title(), text, "D-" + (dueDay - today), dueDay, button, "", opens, null);
        }

        public boolean urgent() { return "danger".equals(tone); }

        public boolean dated() { return dueDay != NO_DEADLINE; }
    }

    static CompanyDecisionView suspended() {
        return new CompanyDecisionView(List.of(), List.of(), "먼저 운영을 재가동하세요",
                "위에서 부족한 금액을 채우면 모든 부서가 다시 움직입니다", "");
    }

    static CompanyDecisionView of(List<Item> dashboardItems, CompanyGuidance guidance, DilemmaView dilemma, DilemmaView rival,
                                  List<ExternalEventResponseView> events, CrossDeptMediation mediation,
                                  int unpaidSecretaries, ContractStep nextStep, String recovery, int today) {
        List<Item> items = new ArrayList<>(dashboardItems);
        String flowNote = "";
        for (CompanyGuidance.Issue issue : guidance.issues()) {
            switch (issue.key()) {
                // 장애는 종류와 등급을 아는 dashboardItems에서, 결재는 아래 안건에서 온다.
                case "INCIDENT", "DILEMMA" -> { }
                case "CAPACITY" -> {
                    if (issue.actions().stream().anyMatch(CompanyGuidance.Action::enabled)) {
                        boolean danger = "danger".equals(issue.tone());
                        items.add(new Item(danger ? Order.URGENT : Order.ADVICE, issue.tone(), danger ? "긴급" : "권장",
                                issue.title(), issue.reason(), "", NO_DEADLINE, "늘리는 방법", "", "", issue));
                    } else {
                        flowNote = issue.title() + " · " + (issue.note().isEmpty() ? issue.reason() : issue.note());
                    }
                }
                default -> {
                    boolean cash = "CASH".equals(issue.key()) && "danger".equals(issue.tone());
                    items.add(Item.go(cash ? Order.URGENT : Order.ADVICE, cash ? "danger" : "warn", cash ? "긴급" : "권장",
                            issue.title(), issue.reason(), "", issue.actions().getFirst().buttonLabel(), issue.target()));
                }
            }
        }
        if (unpaidSecretaries > 0) {
            items.add(Item.go(Order.URGENT, "danger", "긴급", "비서 " + unpaidSecretaries + "명의 급여가 밀렸습니다",
                    "밀린 비서의 효과가 멈추고 맡은 부서에 불이익이 있습니다", "", "비서 보기", "delegate"));
        }
        if (dilemma != null) {
            items.add(Item.open("결재", dilemma, today, dilemma.category() + " · 기한이 지나면 직접 고를 수 없습니다", "안건 열기", "dilemma"));
        }
        if (rival != null) {
            items.add(Item.open("경쟁사", rival, today, "기한이 지나면 대응하지 않은 것으로 끝납니다", "대응 정하기", "rival"));
        }
        events.stream().filter(ExternalEventResponseView::available).forEach(event -> items.add(Item.go(
                Order.OPEN, "warn", "시장", event.eventTitle(), event.actionTitle() + " · " + event.effectSummary(),
                event.remainingText(), "대응 보기", "desk:issues")));
        if (mediation != null && mediation.available()) {
            items.add(Item.go(Order.OPEN, "warn", "의견 충돌", mediation.title(),
                    "한 부서의 손을 들거나 절충할 수 있습니다", "이번 달", "중재하기", "desk:conflict"));
        }
        boolean waiting = nextStep != null && CompanyNextStepService.WAITING.equals(nextStep.title());
        // 제안은 dashboardItems에 이미 있다.
        if (nextStep != null && !waiting && items.stream().noneMatch(item -> item.target().equals(nextStep.target()))) {
            items.add(Item.go(Order.OPEN, "good", "추천", nextStep.title(), nextStep.text(), "",
                    nextStep.buttonLabel(), nextStep.target()));
        }
        items.sort(Comparator.comparing(Item::order).thenComparing(item -> !item.urgent()).thenComparing(Item::dueDay));
        String calmText = !recovery.isEmpty() ? recovery
                : waiting ? nextStep.text()
                : guidance.flow().limited() ? "" : "이용자를 모두 받고 있습니다";
        int nextSettlement = settlementDay(1, today);
        return new CompanyDecisionView(List.copyOf(items),
                items.stream().filter(item -> item.urgent() || item.dueDay() <= nextSettlement).toList(), "대표가 결정할 일이 없습니다", calmText, flowNote);
    }

    /** 기한은 매월 1일 정산 때마다 한 달씩 줄어든다. */
    private static int settlementDay(int settlements, int today) {
        int month = GameCalendar.monthIndex(today) + Math.max(1, settlements);
        return GameCalendar.elapsedDay(month / 12 + 1, month % 12 + 1, 1);
    }

    public int urgentCount() { return (int) items.stream().filter(Item::urgent).count(); }

    public int hiddenCount() { return Math.max(0, items.size() - VISIBLE_ROWS); }

    public int hiddenUrgentCount() { return (int) items.stream().skip(VISIBLE_ROWS).filter(Item::urgent).count(); }
}
