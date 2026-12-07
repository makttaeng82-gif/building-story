package com.game.buildingstory.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/** Protects password-free local saves from requests initiated by other websites. */
@Component
@Profile("local-game")
public class LocalGameRequestFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        int port = request.getLocalPort();
        Set<String> allowedHosts = Set.of(
                "127.0.0.1:" + port,
                "localhost:" + port,
                "[::1]:" + port
        );
        Set<String> allowedOrigins = Set.of(
                "http://127.0.0.1:" + port,
                "http://localhost:" + port,
                "http://[::1]:" + port
        );
        String host = request.getHeader("Host");
        String origin = request.getHeader("Origin");
        String fetchSite = request.getHeader("Sec-Fetch-Site");
        if (host == null
                || !allowedHosts.contains(host)
                || (origin != null && !allowedOrigins.contains(origin))
                || "cross-site".equals(fetchSite)) {
            logger.warn("Blocked local-game request: method=" + request.getMethod()
                    + ", uri=" + request.getRequestURI()
                    + ", host=" + host
                    + ", origin=" + origin
                    + ", secFetchSite=" + fetchSite);
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        chain.doFilter(request, response);
    }
}
