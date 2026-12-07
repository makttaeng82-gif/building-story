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
                    "오래된 후배의 연락",
                    "회사 후배였던 사람이 찾아왔다. 지낼 곳을 찾고 있다며 원룸에 직접 입주하고 싶다고 한다. 훗날 비서로도 함께할 수 있는 인연의 시작이다.",
                    "/assets/secretaries/secretary-1.png",
                    EFFECT_FIRST_TENANT_MOVE_IN
            )
    );

    public Optional<GameEventDefinition> findDueEvent(int month, int day) {
        return definitions.stream()
                .filter(definition -> definition.month() == month && definition.day() == day)
                .findFirst();
    }
}
