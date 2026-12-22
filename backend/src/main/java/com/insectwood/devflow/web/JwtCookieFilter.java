package com.insectwood.devflow.web;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import com.insectwood.devflow.auth.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

/**
 * Authenticates from the token cookie. Without a valid token the request continues unauthenticated.
 * Deliberately not {@code oauth2ResourceServer()}: it exempts token requests from CSRF checks,
 * which would remove CSRF protection for a cookie-borne token.
 */
class JwtCookieFilter extends OncePerRequestFilter {

    static final String COOKIE_NAME = "devflow_token";

    private final TokenService tokenService;

    JwtCookieFilter(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        Cookie cookie = WebUtils.getCookie(request, COOKIE_NAME);
        if (cookie != null) {
            tokenService.verify(cookie.getValue()).ifPresent(JwtCookieFilter::authenticate);
        }
        chain.doFilter(request, response);
    }

    private static void authenticate(UUID userId) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of()));
        SecurityContextHolder.setContext(context);
    }
}
