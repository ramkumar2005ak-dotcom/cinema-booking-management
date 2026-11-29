package com.cinema.booking.config;

import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Dto;
import com.cinema.booking.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Validates the Bearer token on every /api request except login, register and health. */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final AuthService auth;

    public AuthInterceptor(AuthService auth) {
        this.auth = auth;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if (HttpMethod.OPTIONS.matches(req.getMethod())) return true;
        String path = req.getRequestURI();
        if (path.equals("/api/health") || path.equals("/api/auth/login") || path.equals("/api/auth/register")) {
            return true;
        }
        String header = req.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please log in first");
        }
        String token = header.substring(7).trim();
        Dto.User user = auth.userForToken(token);
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Session expired - please log in again");
        }
        req.setAttribute("currentUser", user);
        req.setAttribute("token", token);
        return true;
    }
}
