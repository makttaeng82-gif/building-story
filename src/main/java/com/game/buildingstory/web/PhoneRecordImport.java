package com.game.buildingstory.web;

import com.game.buildingstory.service.PhoneRecordService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class PhoneRecordImport implements WebMvcConfigurer, HandlerInterceptor {
    private static final String READY = "PHONE_RECORDS_READY_PLAYER";
    private final PhoneRecordService records;

    PhoneRecordImport(PhoneRecordService records) {
        this.records = records;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).order(-1);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var session = request.getSession(false);
        if (handler instanceof HandlerMethod && session != null
                && session.getAttribute(SessionKeys.PLAYER_ID) instanceof Long id
                && !id.equals(session.getAttribute(READY))) {
            records.prepare(id);
            session.setAttribute(READY, id);
        }
        return true;
    }
}
