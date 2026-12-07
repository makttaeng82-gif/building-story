package com.game.buildingstory.web;

import com.game.buildingstory.domain.GameCalendar;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AchievementActivity implements WebMvcConfigurer, HandlerInterceptor {
    private static final String READY = "ACHIEVEMENT_READY";
    private static final String PENDING = "ACHIEVEMENT_PENDING";
    private final AchievementBook book;

    public AchievementActivity(AchievementBook book) {
        this.book = book;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (isGameAction(request, handler)) {
            HttpSession session = request.getSession(false);
            if (session != null && session.getAttribute(SessionKeys.PLAYER_ID) instanceof Long playerId
                    && !Boolean.TRUE.equals(session.getAttribute(READY))) {
                // An action can arrive before the first page's asynchronous baseline request.
                book.initialize(playerId);
                session.setAttribute(READY, true);
            }
        }
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView view) {
        if (!isGameAction(request, handler)) return;
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(SessionKeys.PLAYER_ID) == null) return;

        String path = actionPath(request);
        boolean gameRedirect = view != null && view.getViewName() != null && view.getViewName().startsWith("redirect:/main");
        if ("/tick".equals(path)) {
            int nextDay = Integer.parseInt(request.getParameter("expectedElapsedDays")) + 1;
            // Monthly settlement and periodic stock/IPO changes do not need a check on every game day.
            if (GameCalendar.day(nextDay) == 1 || (nextDay - 1) % 5 == 0) mark(session);
        } else if (gameRedirect) {
            mark(session);
        }
    }

    private boolean isGameAction(HttpServletRequest request, Object handler) {
        if (!"POST".equals(request.getMethod()) || !(handler instanceof HandlerMethod method)) return false;
        if (!GameController.class.equals(method.getBeanType()) && !CompanyController.class.equals(method.getBeanType())) return false;
        String path = actionPath(request);
        return !path.startsWith("/achievements") && !path.endsWith("/read")
                && !"/city".equals(path) && !"/pause/toggle".equals(path) && !"/story/complete".equals(path);
    }

    private String actionPath(HttpServletRequest request) {
        return String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
    }

    static void mark(HttpSession session) {
        session.setAttribute(PENDING, true);
    }

    static boolean needsCheck(HttpSession session) {
        return !Boolean.TRUE.equals(session.getAttribute(READY)) || Boolean.TRUE.equals(session.getAttribute(PENDING));
    }

    static void beginCheck(HttpSession session) {
        session.removeAttribute(PENDING);
    }

    static void finishCheck(HttpSession session) {
        session.setAttribute(READY, true);
    }
}
