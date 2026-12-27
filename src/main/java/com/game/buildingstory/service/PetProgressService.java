package com.game.buildingstory.service;

import com.fasterxml.jackson.databind.JsonNode;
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

    public PetProgressService(PlayerRepository playerRepository, PetProgressRepository petProgressRepository) {
        this.playerRepository = playerRepository;
        this.petProgressRepository = petProgressRepository;
    }

    /** 저장한 기록이 없으면 null. */
    @Transactional(readOnly = true)
    public String state(long playerId) {
        return petProgressRepository.findByPlayerId(playerId).map(PetProgress::getState).orElse(null);
    }

    /** 보관할 수 없는 내용이면 false. 늦게 도착한 옛 기록은 새 기록을 덮지 않는다. */
    @Transactional
    public boolean save(long playerId, JsonNode state) {
        String text = state.toString();
        long savedAt = state.path("savedAt").asLong();
        if (!state.isObject() || savedAt <= 0 || text.length() > PetProgress.MAX_LENGTH) {
            return false;
        }
        Player player = playerRepository.findByIdForUpdate(playerId).orElseThrow();
        PetProgress progress = petProgressRepository.findByPlayerId(playerId).orElseGet(() -> new PetProgress(player));
        if (savedAt > progress.getSavedAt()) {
            progress.save(text, savedAt);
            petProgressRepository.save(progress);
        }
        return true;
    }
}
