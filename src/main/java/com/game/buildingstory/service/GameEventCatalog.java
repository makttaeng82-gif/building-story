package com.game.buildingstory.service;

import com.game.buildingstory.domain.GameEventDefinition;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class GameEventCatalog {
    /*
     * 날짜가 되면 자동으로 발생하는 고정 이벤트 목록이다.
     *
     * 이벤트 정의는 변하지 않는 원본 데이터이고, 실제 플레이어에게 뜬 이벤트는 GameEvent 엔티티로 저장된다.
     */
    public static final String EFFECT_FIRST_TENANT_MOVE_IN = "FIRST_TENANT_MOVE_IN";

    private final List<GameEventDefinition> definitions = List.of(
            new GameEventDefinition(
                    "first_tenant_intro",
                    1,
                    3,
                    "첫 세입자",
                    "원룸을 보고 간 사람에게서 연락이 왔다. 오늘 바로 짐을 옮기고 싶다고 한다. 이 방의 첫 월세가 여기서 시작된다.",
                    "/assets/buildings/cheongju-1.jpg",
                    EFFECT_FIRST_TENANT_MOVE_IN
            )
    );

    public Optional<GameEventDefinition> findDueEvent(int month, int day) {
        return definitions.stream()
                .filter(definition -> definition.month() == month && definition.day() == day)
                .findFirst();
    }
}
