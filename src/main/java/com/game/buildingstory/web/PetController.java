package com.game.buildingstory.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.game.buildingstory.service.PetProgressService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 화면 펫이 육성 기록을 읽고 저장하는 주소다. */
@RestController
public class PetController {
    private final PetProgressService petProgressService;

    public PetController(PetProgressService petProgressService) {
        this.petProgressService = petProgressService;
    }

    /** 저장한 기록이 없으면 빈 응답이다. */
    @GetMapping(value = "/pet-state", produces = MediaType.APPLICATION_JSON_VALUE)
    public String load(HttpSession session) {
        return petProgressService.state(playerId(session));
    }

    @PostMapping("/pet-state")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@RequestBody JsonNode state, HttpSession session) {
        if (!petProgressService.save(playerId(session), state)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    private long playerId(HttpSession session) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return playerId;
    }
}
