package com.cinema.booking.web;

import com.cinema.booking.common.Dto;
import com.cinema.booking.service.ChatService;
import com.cinema.booking.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Notifications and chatbot endpoints. */
@RestController
@RequestMapping("/api")
public class MiscController {
    private final NotificationService notifications;
    private final ChatService chat;

    public MiscController(NotificationService notifications, ChatService chat) {
        this.notifications = notifications;
        this.chat = chat;
    }

    @GetMapping("/notifications")
    public Map<String, Object> list(@RequestAttribute("currentUser") Dto.User user) {
        return Map.of("unread", notifications.unread(user.id()), "items", notifications.latest(user.id()));
    }

    @PostMapping("/notifications/read-all")
    public Map<String, String> readAll(@RequestAttribute("currentUser") Dto.User user) {
        notifications.markAllRead(user.id());
        return Map.of("message", "ok");
    }

    @PostMapping("/chat")
    public Map<String, String> chat(@RequestAttribute("currentUser") Dto.User user,
                                    @Valid @RequestBody Dto.ChatRequest req) {
        return Map.of("reply", chat.reply(user, req.message()));
    }
}
