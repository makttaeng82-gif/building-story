package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.service.EventFlowService;
import com.game.buildingstory.service.JobWorkService;

/**
 * 퇴사 고민(RESIGN_CONFIRM) 및 퇴사 완료·퇴직금 수령(RESIGN_PAYOUT) 장면 뷰.
 *
 * <p>퇴직금은 실제 지급 공식({@link JobWorkService#severanceAmount(Player)})을 그대로 사용한다.</p>
 */
public record ResignSceneView(
        long eventId,
        String stage,
        boolean sixMonthOffer,
        String kicker,
        String title,
        String body,
        String imagePath,
        long severanceAmount,
        int workedDays,
        String primaryLabel,
        String cancelLabel
) {
    private static final String RESIGN_THINK_IMAGE = "/assets/events/resign-think.jpg";
    private static final String RESIGN_SUBMIT_IMAGE = "/assets/events/resign-submit.jpg";

    /** 퇴사 고민 또는 퇴사 완료 이벤트가 아니면 null. */
    static ResignSceneView of(GameEvent event, Player player) {
        if (event == null || event.getEffectKey() == null || player == null) {
            return null;
        }
        String effect = event.getEffectKey();
        long severance = JobWorkService.severanceAmount(player);
        int workedDays = Math.max(0, player.getElapsedDays());
        if (EventFlowService.RESIGN_CONFIRM_EFFECT.equals(effect)) {
            boolean sixMonthOffer = event.getEventKey() != null && event.getEventKey().startsWith("resign_offer_181_");
            return new ResignSceneView(
                    event.getId(),
                    "CONFIRM",
                    sixMonthOffer,
                    sixMonthOffer ? "6개월 근속 달성 · 전업 전환" : "퇴사 결정",
                    sixMonthOffer ? "이제 회사를 떠날 때일까요" : "사직서를 내시겠습니까",
                    sixMonthOffer
                            ? "어느덧 6개월을 채웠습니다. 지금 퇴사하고 전업 건물주로 나설 수도 있고, 원할 때까지 직장을 계속 다닐 수도 있습니다."
                            : "책상 위 사직서에 도장을 찍으면 직장 생활을 마무리하고 전업 건물주로 전환합니다. 결정하기 전에 아래 변경 사항을 확인해 주세요.",
                    RESIGN_THINK_IMAGE,
                    severance,
                    workedDays,
                    event.getActionLabel() != null && !event.getActionLabel().isBlank()
                            ? event.getActionLabel()
                            : "퇴사하고 전업 건물주 되기",
                    "직장 계속 다니기"
            );
        }
        if (EventFlowService.RESIGN_PAYOUT_EFFECT.equals(effect)) {
            return new ResignSceneView(
                    event.getId(),
                    "PAYOUT",
                    false,
                    "퇴사 완료 · 전업 건물주",
                    "사직서를 건넸습니다",
                    "이제 출근 도장 대신 내 건물을 챙길 시간입니다. 퇴직금을 수령하면 전업 건물주로 새 출발합니다.",
                    RESIGN_SUBMIT_IMAGE,
                    severance,
                    workedDays,
                    event.getActionLabel() != null && !event.getActionLabel().isBlank()
                            ? event.getActionLabel()
                            : "퇴직금 수령하기",
                    null
            );
        }
        return null;
    }
}
