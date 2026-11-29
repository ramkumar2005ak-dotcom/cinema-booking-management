package com.cinema.booking.service;

import com.cinema.booking.common.Dto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/** Rule-based assistant (keyword intents answered from live database data). It does not use an LLM. */
@Service
public class ChatService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.ENGLISH);
    private final MovieService movies;
    private final ShowService shows;
    private final RecommendationService recommendations;
    private final JdbcTemplate jdbc;

    public ChatService(MovieService movies, ShowService shows, RecommendationService recommendations, JdbcTemplate jdbc) {
        this.movies = movies;
        this.shows = shows;
        this.recommendations = recommendations;
        this.jdbc = jdbc;
    }

    public String reply(Dto.User user, String message) {
        String text = message.toLowerCase(Locale.ROOT).trim();
        List<Dto.Movie> all = movies.list(null, null, null);

        // 1) a specific movie was mentioned -> show its upcoming shows
        for (Dto.Movie m : all) {
            if (mentions(text, m.title())) {
                List<Dto.ShowInfo> upcoming = shows.upcomingForMovie(m.id());
                if (upcoming.isEmpty()) return m.title() + " has no upcoming shows right now.";
                String list = upcoming.stream().limit(5).map(s -> "- " + s.startTime().format(FMT) + " at "
                        + s.theatreName() + ", " + s.screenName() + " (from $" + s.basePrice() + ")")
                        .collect(Collectors.joining("\n"));
                return m.title() + " (" + m.genre() + ", rated " + m.rating() + "/10, " + m.durationMin()
                        + " min). Next shows:\n" + list + "\nOpen the movie page to pick seats.";
            }
        }
        if (has(text, "hello", "hi ", "hey") || text.equals("hi")) {
            return "Hi " + user.fullName().split(" ")[0] + "! I can recommend movies, list what is showing, "
                    + "check showtimes, explain pricing, points and cancellations.";
        }
        if (has(text, "recommend", "suggest", "what should i watch", "something to watch")) {
            List<Dto.Recommendation> recs = recommendations.forUser(user, 3);
            return "Here are my top picks for you:\n" + recs.stream().map(r -> "- " + r.movie().title() + " ("
                    + r.movie().rating() + "/10) - " + r.reason()).collect(Collectors.joining("\n"));
        }
        if (has(text, "point", "loyalty", "reward")) {
            Integer pts = jdbc.queryForObject("SELECT loyalty_points FROM users WHERE id = ?", Integer.class, user.id());
            return "You have " + (pts == null ? 0 : pts) + " loyalty points. You earn 1 point per $10 spent and can "
                    + "redeem points at checkout (1 point = $1 off, up to 20% of the order).";
        }
        if (has(text, "cancel", "refund")) {
            return "You can cancel a confirmed booking from 'My Bookings' up to 1 hour before the show. "
                    + "Seats are released immediately and loyalty points are adjusted.";
        }
        if (has(text, "price", "cost", "how much", "vip", "premium")) {
            return "Seat prices are the show's base price x 1.0 (Standard), x 1.4 (Premium) or x 1.8 (VIP). "
                    + "The exact price is shown on the seat map.";
        }
        if (has(text, "my booking", "history", "my ticket")) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM bookings WHERE user_id = ? AND status = 'CONFIRMED'",
                    Integer.class, user.id());
            return "You have " + (n == null ? 0 : n) + " confirmed booking(s). Open 'My Bookings' to view QR tickets.";
        }
        // genre question
        for (String g : movies.filters().get("genres")) {
            if (text.contains(g.toLowerCase())) {
                List<Dto.Movie> matches = movies.list(null, g, null);
                return g + " movies: " + matches.stream().map(m -> m.title() + " (" + m.rating() + ")")
                        .collect(Collectors.joining(", "));
            }
        }
        if (has(text, "showing", "now playing", "movies", "what's on", "whats on", "list")) {
            return "Now showing: " + all.stream().limit(12).map(m -> m.title() + " (" + m.rating() + ")")
                    .collect(Collectors.joining(", "));
        }
        if (has(text, "book", "seat", "ticket")) {
            return "To book: open a movie, choose a showtime, click your seats on the seat map and press Confirm. "
                    + "Your QR ticket appears right away.";
        }
        return "I did not understand that. Try: 'recommend a movie', 'what's showing', 'showtimes for <movie>', "
                + "'my points' or 'cancellation policy'.";
    }

    private static boolean has(String text, String... keys) {
        for (String k : keys) if (text.contains(k)) return true;
        return false;
    }

    private static boolean mentions(String text, String title) {
        String t = title.toLowerCase(Locale.ROOT);
        List<String> candidates = new ArrayList<>();
        candidates.add(t);
        candidates.add(t.replaceFirst("^the ", ""));
        for (String part : t.split(":")) candidates.add(part.trim().replaceFirst("^the ", ""));
        for (String c : candidates) if (c.length() > 3 && text.contains(c)) return true;
        return false;
    }
}
