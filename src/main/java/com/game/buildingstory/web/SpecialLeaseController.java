package com.game.buildingstory.web;

import com.game.buildingstory.service.GameService;
import com.game.buildingstory.service.SpecialLeaseService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

@Controller
public class SpecialLeaseController {
    private final SpecialLeaseService leases;
    private final GameService game;

    public SpecialLeaseController(SpecialLeaseService leases, GameService game) {
        this.leases = leases;
        this.game = game;
    }

    @GetMapping("/buildings/{id}/special-lease")
    public String proposal(@PathVariable long id, HttpSession session, Model model) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var player = game.player(playerId);
        model.addAttribute("leaseOffer", leases.offer(player, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        model.addAttribute("leasePaused", false);
        return "fragments/special-lease :: content";
    }

    @PostMapping("/buildings/{id}/special-lease/negotiate")
    @ResponseBody
    public SpecialLeaseService.NegotiationReply negotiate(
            @PathVariable long id,
            @RequestParam int expiresDay,
            @RequestParam int proposedRentRate,
            @RequestParam int proposedTermMonths,
            HttpSession session
    ) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return leases.negotiate(playerId, id, expiresDay, proposedRentRate, proposedTermMonths);
    }

    @GetMapping("/buildings/{id}/special-lease/negotiation-preview")
    @ResponseBody
    public Map<String, String> previewNegotiation(
            @PathVariable long id,
            @RequestParam int expiresDay,
            @RequestParam int proposedRentRate,
            @RequestParam int proposedTermMonths,
            HttpSession session
    ) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        String risk = leases.previewNegotiation(game.player(playerId), id, expiresDay, proposedRentRate, proposedTermMonths)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return Map.of("risk", risk);
    }

    @PostMapping("/buildings/{id}/special-lease/accept")
    @ResponseBody
    public SpecialLeaseService.AcceptReply acceptAjax(
            @PathVariable long id,
            @RequestParam int expiresDay,
            @RequestParam(defaultValue = "false") boolean signed,
            HttpSession session
    ) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return leases.acceptAjax(playerId, id, expiresDay, signed);
    }

    @PostMapping("/buildings/{id}/special-lease/decline")
    @ResponseBody
    public SpecialLeaseService.DeclineReply declineAjax(
            @PathVariable long id,
            @RequestParam int expiresDay,
            HttpSession session
    ) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return leases.declineAjax(playerId, id, expiresDay);
    }

    @PostMapping("/buildings/{id}/special-lease")
    public String respond(@PathVariable long id, @RequestParam int expiresDay, @RequestParam boolean accept,
                          @RequestParam(defaultValue = "false") boolean signed, HttpSession session,
                          RedirectAttributes redirect) {
        Long playerId = (Long) session.getAttribute(SessionKeys.PLAYER_ID);
        if (playerId == null) return "redirect:/login";
        redirect.addFlashAttribute("notice", leases.respond(playerId, id, expiresDay, accept, signed));
        redirect.addFlashAttribute("noticeType", "lease-offer");
        return "redirect:/main";
    }
}
