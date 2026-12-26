package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameEvent;
import com.game.buildingstory.domain.OwnedBuilding;
import com.game.buildingstory.service.RedevelopmentAnnouncement;

import java.util.List;

/** 재개발 결과 발표 장면에 보여 줄 내용. */
public record RedevelopmentSceneView(long eventId, String city, String buildingName, String imagePath, String line,
                                     List<Step> steps, RedevelopmentAnnouncement result) {
    /** 재개발이 지나온 단계와 그때까지 쌓인 시세 변화. */
    public record Step(String label, String change) {}

    /** 재개발 결과 이벤트가 아니거나 그사이 건물을 팔았으면 null. */
    static RedevelopmentSceneView of(GameEvent event, List<OwnedBuilding> buildings) {
        RedevelopmentAnnouncement result = RedevelopmentAnnouncement.of(event);
        if (result == null) {
            return null;
        }
        boolean held = "SAFETY_HOLD".equals(result.fromStage());
        String line = result.approved()
                ? (held ? "안전진단에 막혔던 사업이 마지막에 통과했습니다" : "건설사 수주에 이어 마지막 관문을 통과했습니다")
                : (held ? "안전진단을 끝내 넘지 못했습니다" : "건설사까지 정해졌지만 사업이 멈췄습니다");
        List<Step> steps = List.of(
                new Step("추진위 구성", "+10%"),
                held ? new Step("안전진단 보류", "-5%") : new Step("건설사 수주", "+30%"),
                new Step(result.approved() ? "사업 확정" : "전면 백지화", String.format("%+d%%", result.valueBonusPercent())));
        return buildings.stream().filter(building -> building.getId() == result.buildingId()).findFirst()
                .map(building -> new RedevelopmentSceneView(event.getId(), building.getCity(), building.getName(),
                        event.getImageLabel(), line, steps, result))
                .orElse(null);
    }
}
