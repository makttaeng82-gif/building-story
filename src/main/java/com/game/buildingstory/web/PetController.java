package com.game.buildingstory.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.game.buildingstory.service.PetProgressService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 화면 펫이 육성 기록을 저장하는 주소다. 읽을 때는 메인 화면에 함께 실려 간다. */
@RestController
public class PetController {
    private final PetProgressService petProgressService;

    public PetController(PetProgressService petProgressService) {
        this.petProgressService = petProgressService;
    }

    @PostMapping("/pet-state")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@RequestBody JsonNode state, HttpSession session) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        if (!petProgressService.save(playerId, state)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
