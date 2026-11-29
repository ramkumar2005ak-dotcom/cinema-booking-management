package com.cinema.booking.web;

import com.cinema.booking.common.Dto;
import com.cinema.booking.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "time", LocalDateTime.now().toString());
    }

    @PostMapping("/auth/register")
    public ResponseEntity<Dto.AuthResponse> register(@Valid @RequestBody Dto.RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auth.register(req));
    }

    @PostMapping("/auth/login")
    public Dto.AuthResponse login(@Valid @RequestBody Dto.LoginRequest req) {
        return auth.login(req);
    }

    @PostMapping("/auth/logout")
    public Map<String, String> logout(@RequestAttribute("token") String token) {
        auth.logout(token);
        return Map.of("message", "Logged out");
    }

    @GetMapping("/auth/me")
    public Dto.User me(@RequestAttribute("currentUser") Dto.User user) {
        return user;
    }
}
