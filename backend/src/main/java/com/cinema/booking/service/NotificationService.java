package com.cinema.booking.service;

import com.cinema.booking.common.Dto;
import com.cinema.booking.common.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {
    private final JdbcTemplate jdbc;

    public NotificationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void add(long userId, String message) {
        jdbc.update("INSERT INTO notifications(user_id, message, is_read, created_at) VALUES (?,?,0,?)",
                userId, message, LocalDateTime.now());
    }

    public List<Dto.Notification> latest(long userId) {
        return jdbc.query("SELECT id, message, is_read, created_at FROM notifications WHERE user_id = ? "
                + "ORDER BY created_at DESC, id DESC LIMIT 30", Mappers.NOTIFICATION, userId);
    }

    public int unread(long userId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0",
                Integer.class, userId);
        return n == null ? 0 : n;
    }

    public void markAllRead(long userId) {
        jdbc.update("UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0", userId);
    }
}
