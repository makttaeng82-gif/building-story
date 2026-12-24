package com.game.buildingstory.web;

import com.game.buildingstory.desktop.LocalGameUpdater;
import com.game.buildingstory.domain.Player;
import com.game.buildingstory.repo.PlayerRepository;
import com.game.buildingstory.service.AuthService;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Controller
@Profile("local-game")
public class LocalSaveController {
    private final PlayerRepository players;
    private final AuthService authService;

    public LocalSaveController(PlayerRepository players, AuthService authService) {
        this.players = players;
        this.authService = authService;
    }

    @GetMapping("/login")
    public String saves(Model model) {
        // 마지막에 플레이한 저장이 먼저, 기록이 없는 예전 저장은 새로 만든 순서로 온다.
        var saves = new ArrayList<>(players.findAll(Sort.by("id").descending()));
        saves.sort(Comparator.comparing(Player::getLastPlayedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        model.addAttribute("saves", saves);
        model.addAttribute("latestSave", saves.isEmpty() ? null : saves.get(0));
        model.addAttribute("appVersion", LocalGameUpdater.currentVersion());
        return "local-saves";
    }

    @PostMapping("/local-saves/new")
    public String newGame(@RequestParam String username, HttpSession session, RedirectAttributes redirect) {
        try {
            var player = authService.register(username, UUID.randomUUID().toString());
            players.markPlayed(player.getId(), Instant.now());
            session.setAttribute(SessionKeys.PLAYER_ID, player.getId());
            return "redirect:/";
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("error", exception.getMessage());
            return "redirect:/login";
        }
    }

    @PostMapping("/local-saves/continue")
    public String continueGame(@RequestParam long playerId, HttpSession session) {
        if (players.markPlayed(playerId, Instant.now()) == 0) {
            return "redirect:/login";
        }
        session.setAttribute(SessionKeys.PLAYER_ID, playerId);
        return "redirect:/";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }
}
