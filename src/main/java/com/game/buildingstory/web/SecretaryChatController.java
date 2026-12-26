package com.game.buildingstory.web;

import com.game.buildingstory.service.SecretaryCatalog;
import com.game.buildingstory.service.SecretaryChatService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 휴대폰 1:1 문자가 쓰는 주소다. */
@RestController
@RequestMapping("/secretaries/{key}/chat")
public class SecretaryChatController {
    private final SecretaryChatService chatService;
    private final SecretaryCatalog secretaryCatalog;

    public SecretaryChatController(SecretaryChatService chatService, SecretaryCatalog secretaryCatalog) {
        this.chatService = chatService;
        this.secretaryCatalog = secretaryCatalog;
    }

    @GetMapping
    public SecretaryChatService.Chat chat(@PathVariable String key, HttpSession session, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return chatService.chat(playerId(session, key), key);
    }

    @PostMapping("/talk")
    public SecretaryChatService.Result talk(@PathVariable String key, HttpSession session) {
        return chatService.talk(playerId(session, key), key);
    }

    @PostMapping("/gift")
    public SecretaryChatService.Result gift(@PathVariable String key, @RequestParam String giftKey, HttpSession session) {
        return chatService.giveGift(playerId(session, key), key, giftKey);
    }

    @PostMapping("/celebrate")
    public SecretaryChatService.Result celebrate(@PathVariable String key, @RequestParam String occasion,
                                                 @RequestParam(required = false) String giftKey, HttpSession session) {
        return chatService.celebrate(playerId(session, key), key, occasion, giftKey);
    }

    private long playerId(HttpSession session, String key) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        if (secretaryCatalog.find(key).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return playerId;
    }
}
