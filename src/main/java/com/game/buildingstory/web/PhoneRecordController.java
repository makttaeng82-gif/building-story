package com.game.buildingstory.web;

import com.game.buildingstory.service.BigInvestorInterviewView;
import com.game.buildingstory.service.PhoneRecordService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/phone/records")
public class PhoneRecordController {
    private final PhoneRecordService records;

    public PhoneRecordController(PhoneRecordService records) {
        this.records = records;
    }

    @GetMapping
    public PhoneRecordService.Page records(@SessionAttribute(value = SessionKeys.PLAYER_ID, required = false) Long id) {
        return records.page(requirePlayer(id));
    }

    @PostMapping("/read")
    public Map<String, Integer> read(@SessionAttribute(value = SessionKeys.PLAYER_ID, required = false) Long id,
                                     @RequestParam List<String> seen) {
        return Map.of("unread", records.read(requirePlayer(id), seen));
    }

    @GetMapping("/article/{key}")
    public BigInvestorInterviewView.ArticleView article(
            @SessionAttribute(value = SessionKeys.PLAYER_ID, required = false) Long id, @PathVariable String key) {
        return records.article(requirePlayer(id), key).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private long requirePlayer(Long id) {
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return id;
    }
}
