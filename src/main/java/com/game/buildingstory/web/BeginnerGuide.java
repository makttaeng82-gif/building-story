package com.game.buildingstory.web;

import com.game.buildingstory.domain.MonthlyRecord;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.domain.OwnedSecretary;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.domain.RecordType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 초보 플레이어가 초반에 무엇을 해야 할지 단계별로 안내하는 튜토리얼 상태를 계산한다.
 * DB 스키마를 추가하지 않고 기존 플레이어·건물·기록·해금 상태로 완료 여부를 자동 판정한다.
 */
@Component
public class BeginnerGuide {
    public Summary summarize(
            Player player,
            List<OwnedBuilding> currentCityBuildings,
            List<MonthlyRecord> recentRecords,
            List<OwnedSecretary> ownedSecretaries,
            Map<String, Boolean> cityUnlocks
    ) {
        boolean sejongUnlocked = Boolean.TRUE.equals(cityUnlocks.get("세종"));
        boolean officetelUnlocked = player.getReputation() >= 40 || sejongUnlocked;
        boolean hasRepairDone = recentRecords.stream().anyMatch(record -> record.getType() == RecordType.REPAIR_COMPLETE);
        boolean hasSettlement = player.getElapsedDays() >= 31
                || player.getMonthlyRentIncome() > 0
                || sejongUnlocked;
        boolean hasSecondBuilding = currentCityBuildings.size() >= 2
                || player.getReputation() >= 40
                || sejongUnlocked;
        boolean repairLearned = hasRepairDone
                || !ownedSecretaries.isEmpty()
                || currentCityBuildings.size() >= 3
                || sejongUnlocked;

        List<Step> steps = List.of(
                new Step(
                        "first-settlement",
                        "첫 정산",
                        player.isEmployed()
                                ? "직장 업무로 월급을 올리고 첫 정산을 확인하세요"
                                : "시간 흐름을 보고 첫 월세 정산을 확인하세요",
                        player.isEmployed()
                                ? "시간이 흐르는 동안 상단 직장 카드의 「업무 하기」로 서류를 처리하면 건당 50만원씩 월급이 늘어납니다(최소 75만원 · 6건 300만원 · 최대 9건 450만원). 틀려도 감점은 없고, 퇴사하면 근무일×30만원 퇴직금을 받습니다."
                                : "5초마다 하루가 지나고 매월 1일에 보유 건물 월세가 정산됩니다. 고민할 땐 상단 일시정지를 누르세요.",
                        "기본 흐름 보기",
                        "guide",
                        "basics",
                        hasSettlement
                ),
                new Step(
                        "second-building",
                        "건물 구매",
                        "저평가 매물을 노려 두 번째 건물을 구매하세요",
                        "아래 매물 가격은 5일마다 갱신됩니다. 저평가(90%) 타이밍에 현금 또는 대출구매로 건물을 늘려보세요.",
                        "매물로 이동",
                        "scroll",
                        ".market-panel",
                        hasSecondBuilding
                ),
                new Step(
                        "repair-care",
                        "수리 관리",
                        "수리요청이 뜨면 1개월 안에 처리하세요",
                        "1개월 내 수리하면 평판 +5를 얻고, 2개월 이상 방치하면 세입자가 퇴거해 월세가 끊깁니다.",
                        "수리 안내 보기",
                        "guide",
                        "repair",
                        repairLearned
                ),
                new Step(
                        "unlock-officetel",
                        "오피스텔 해금",
                        "평판 40을 모아 청주 오피스텔 매물을 여세요",
                        "입주 월세 운영(+2~4), 수리 처리(+5), 기부·사치품 구매로 평판을 올리면 상위 매물이 해금됩니다.",
                        "기부·상점 이동",
                        "scroll",
                        "[data-collapsible-key='donation']",
                        officetelUnlocked
                ),
                new Step(
                        "unlock-sejong",
                        "세종 진출",
                        "평판 375를 달성해 다음 도시(세종)로 확장하세요",
                        "대출 한도는 현재 보유 건물 시세의 60% 기준입니다. 보유 건물을 늘려 한도와 월세를 함께 키우세요.",
                        "대출·성장 보기",
                        "guide",
                        "loan",
                        sejongUnlocked
                )
        );

        int completedCount = (int) steps.stream().filter(Step::completed).count();
        Step currentStep = steps.stream()
                .filter(step -> !step.completed())
                .findFirst()
                .orElse(steps.get(steps.size() - 1));
        boolean active = completedCount < steps.size();
        boolean autoOpenModal = active && player.getElapsedDays() <= 3;

        return new Summary(active, autoOpenModal, completedCount, steps.size(), currentStep, steps);
    }

    public record Summary(
            boolean active,
            boolean autoOpenModal,
            int completedCount,
            int totalCount,
            Step currentStep,
            List<Step> steps
    ) {
    }

    public record Step(
            String key,
            String shortLabel,
            String title,
            String description,
            String actionLabel,
            String actionType,
            String actionTarget,
            boolean completed
    ) {
    }
}
