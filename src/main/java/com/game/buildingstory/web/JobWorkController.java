package com.game.buildingstory.web;

import com.game.buildingstory.service.JobWorkService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/job-work")
public class JobWorkController {
    private final JobWorkService jobWorkService;

    public JobWorkController(JobWorkService jobWorkService) {
        this.jobWorkService = jobWorkService;
    }

    @GetMapping
    public ResponseEntity<?> current(HttpSession session) {
        long playerId = requirePlayerId(session);
        try {
            return ResponseEntity.ok(jobWorkService.currentState(playerId));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/submit")
    public ResponseEntity<?> submit(
            HttpSession session,
            @RequestParam int monthIndex,
            @RequestParam int cardIndex,
            @RequestParam boolean approve
    ) {
        long playerId = requirePlayerId(session);
        try {
            return ResponseEntity.ok(jobWorkService.submit(playerId, monthIndex, cardIndex, approve));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    private long requirePlayerId(HttpSession session) {
        Object value = session.getAttribute(SessionKeys.PLAYER_ID);
        if (value instanceof Long id) {
            return id;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
