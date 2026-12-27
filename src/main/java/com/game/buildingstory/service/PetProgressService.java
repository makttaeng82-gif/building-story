package com.game.buildingstory.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.game.buildingstory.domain.PetProgress;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.PetProgressRepository;
import com.game.buildingstory.repo.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 화면 펫의 육성 기록을 저장파일에 보관한다. */
@Service
public class PetProgressService {
    private final PlayerRepository playerRepository;
    private final PetProgressRepository petProgressRepository;
    private final ObjectMapper objectMapper;

    public PetProgressService(PlayerRepository playerRepository, PetProgressRepository petProgressRepository,
                              ObjectMapper objectMapper) {
        this.playerRepository = playerRepository;
        this.petProgressRepository = petProgressRepository;
        this.objectMapper = objectMapper;
    }

    /** 저장한 기록이 없으면 null. */
    @Transactional(readOnly = true)
    public String state(long playerId) {
        return petProgressRepository.findByPlayerId(playerId).map(PetProgress::getState).orElse(null);
    }

    /**
     * 보관할 수 없는 내용이면 false. 늦게 도착한 옛 기록은 새 기록을 덮지 않는다.
     * 경험치는 줄지 않으므로, 다른 주소에 남아 있던 덜 키운 기록이 와도 펫마다 더 키운 쪽을 남긴다.
     */
    @Transactional
    public boolean save(long playerId, JsonNode state) {
        long savedAt = state.path("savedAt").asLong();
        if (!state.isObject() || savedAt <= 0 || state.toString().length() > PetProgress.MAX_LENGTH) {
            return false;
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PetProgress progress = petProgressRepository.findByPlayerId(playerId).orElseGet(() -> new PetProgress(player));
        if (savedAt > progress.getSavedAt()) {
            String merged = keepHigherExperience((ObjectNode) state, progress.getState()).toString();
            if (merged.length() > PetProgress.MAX_LENGTH) {
                return false;
            }
            progress.save(merged, savedAt);
            petProgressRepository.save(progress);
        }
        return true;
    }

    private ObjectNode keepHigherExperience(ObjectNode state, String saved) {
        if (saved == null) {
            return state;
        }
        try {
            objectMapper.readTree(saved).fields().forEachRemaining(pet -> {
                if (pet.getValue().path("exp").asLong() > state.path(pet.getKey()).path("exp").asLong()) {
                    state.set(pet.getKey(), pet.getValue());
                }
            });
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("저장한 펫 기록을 읽을 수 없습니다.", exception);
        }
        return state;
    }
}
