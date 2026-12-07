package com.game.buildingstory.web;

import com.game.buildingstory.service.ActionResult;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

public record InlineActionError(String target, String action, String message) {
    static void report(HttpSession session, RedirectAttributes redirect, String scope,
                       String target, String action, ActionResult result) {
        String attribute = scope + "ActionError";
        if (result.succeeded()) {
            session.removeAttribute(attribute);
            redirect.addFlashAttribute("notice", result.message());
        } else {
            session.setAttribute(attribute, new InlineActionError(target, action, result.message()));
            redirect.addFlashAttribute("freshActionError", true);
        }
    }
}
