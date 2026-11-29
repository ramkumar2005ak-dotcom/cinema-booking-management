package com.cinema.booking.service;

import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Dto;
import com.cinema.booking.common.Mappers;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

@Service
public class AuthService {
    private static final int WELCOME_POINTS = 50;
    private final JdbcTemplate jdbc;
    private final NotificationService notifications;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10);
    private final SecureRandom random = new SecureRandom();
    // used to keep login timing similar when the email does not exist
    private final String dummyHash = encoder.encode("not-a-real-password");

    public AuthService(JdbcTemplate jdbc, NotificationService notifications) {
        this.jdbc = jdbc;
        this.notifications = notifications;
    }

    public BCryptPasswordEncoder encoder() {
        return encoder;
    }

    public Dto.AuthResponse register(Dto.RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        String password = req.password();
        if (!password.matches(".*[A-Za-z].*") || !password.matches(".*\\d.*")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must contain at least one letter and one digit");
        }
        try {
            jdbc.update("INSERT INTO users(full_name, email, password_hash, role, loyalty_points, created_at) "
                            + "VALUES (?,?,?,?,?,?)",
                    req.fullName().trim(), email, encoder.encode(password), "CUSTOMER", WELCOME_POINTS,
                    LocalDateTime.now());
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        Dto.User user = findByEmail(email);
        notifications.add(user.id(), "Welcome to Cinema AI! You received " + WELCOME_POINTS + " loyalty points.");
        return new Dto.AuthResponse(issueToken(user.id()), findByEmail(email));
    }

    public Dto.AuthResponse login(Dto.LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        List<String> hashes = jdbc.queryForList("SELECT password_hash FROM users WHERE email = ?", String.class, email);
        boolean ok = encoder.matches(req.password(), hashes.isEmpty() ? dummyHash : hashes.get(0));
        if (hashes.isEmpty() || !ok) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        Dto.User user = findByEmail(email);
        return new Dto.AuthResponse(issueToken(user.id()), user);
    }

    public void logout(String token) {
        jdbc.update("DELETE FROM auth_tokens WHERE token_hash = ?", sha256(token));
    }

    public Dto.User userForToken(String token) {
        List<Dto.User> users = jdbc.query(
                "SELECT u.id, u.full_name, u.email, u.role, u.loyalty_points FROM auth_tokens t "
                        + "JOIN users u ON u.id = t.user_id WHERE t.token_hash = ? AND t.expires_at > ?",
                Mappers.USER, sha256(token), LocalDateTime.now());
        return users.isEmpty() ? null : users.get(0);
    }

    private Dto.User findByEmail(String email) {
        return jdbc.query("SELECT id, full_name, email, role, loyalty_points FROM users WHERE email = ?",
                Mappers.USER, email).get(0);
    }

    private String issueToken(long userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("DELETE FROM auth_tokens WHERE expires_at < ?", now); // housekeeping
        jdbc.update("INSERT INTO auth_tokens(token_hash, user_id, created_at, expires_at) VALUES (?,?,?,?)",
                sha256(token), userId, now, now.plusHours(24));
        return token;
    }

    private static String sha256(String value) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
