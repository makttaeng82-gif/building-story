package com.game.buildingstory.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.UriComponentsBuilder;

@Component
class StockWindowRequests implements WebMvcConfigurer, HandlerInterceptor {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/stocks/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        String owner = req.getHeader("X-Stock-Window");
        if (owner == null) owner = req.getParameter("windowPlayer");
        if (owner == null) return true;
        var session = req.getSession(false);
        if (session != null && owner.equals(String.valueOf(session.getAttribute(SessionKeys.PLAYER_ID)))) return true;
        res.setStatus(401);
        res.setContentType("text/plain;charset=UTF-8");
        res.getWriter().write("게임이 끝났습니다");
        return false;
    }

    @Override
    public void postHandle(HttpServletRequest req, HttpServletResponse res, Object handler, ModelAndView view) {
        if (req.getHeader("X-Stock-Window") != null && view != null) view.addObject("stockWindowMode", true);
        if (req.getParameter("windowPlayer") == null || view == null || view.getViewName() == null
                || !view.getViewName().startsWith("redirect:/main")) return;
        view.setViewName("redirect:" + UriComponentsBuilder.fromPath("/stocks/window")
                .queryParam("stockKey", req.getParameter("windowStock"))
                .queryParam("windowPlayer", req.getParameter("windowPlayer")).build().encode().toUriString());
    }
}