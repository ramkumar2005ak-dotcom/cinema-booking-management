package com.cinema.booking.service;

import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Dto;
import com.cinema.booking.common.Mappers;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class AdminService {
    private final JdbcTemplate jdbc;

    public AdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> analytics() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("revenue", jdbc.queryForObject(
                "SELECT COALESCE(SUM(total_amount), 0) FROM bookings WHERE status = 'CONFIRMED'", BigDecimal.class));
        out.put("confirmedBookings", jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE status = 'CONFIRMED'", Integer.class));
        out.put("cancelledBookings", jdbc.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE status = 'CANCELLED'", Integer.class));
        out.put("ticketsSold", jdbc.queryForObject(
                "SELECT COUNT(*) FROM booking_seats WHERE active_key = 1", Integer.class));
        out.put("customers", jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE role = 'CUSTOMER'", Integer.class));
        out.put("activeMovies", jdbc.queryForObject("SELECT COUNT(*) FROM movies WHERE active = 1", Integer.class));
        out.put("pointsIssued", jdbc.queryForObject(
                "SELECT COALESCE(SUM(points_earned), 0) FROM bookings WHERE status = 'CONFIRMED'", Integer.class));

        // revenue for each of the last 7 days (missing days filled with zero)
        LocalDate from = LocalDate.now().minusDays(6);
        Map<String, BigDecimal> revenueByDay = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) revenueByDay.put(from.plusDays(i).toString(), BigDecimal.ZERO);
        jdbc.query("SELECT DATE(created_at) AS d, SUM(total_amount) AS r FROM bookings "
                        + "WHERE status = 'CONFIRMED' AND created_at >= ? GROUP BY DATE(created_at)",
                (RowCallbackHandler) rs -> revenueByDay.put(rs.getString("d"), rs.getBigDecimal("r")),
                from.atStartOfDay());
        List<Map<String, Object>> daily = new ArrayList<>();
        revenueByDay.forEach((d, r) -> daily.add(Map.of("date", d, "revenue", r)));
        out.put("dailyRevenue", daily);

        out.put("topMovies", jdbc.query("""
                SELECT m.title AS title, COUNT(bs.id) AS tickets, SUM(bs.price) AS gross
                FROM booking_seats bs
                JOIN bookings b ON b.id = bs.booking_id AND b.status = 'CONFIRMED'
                JOIN shows sh ON sh.id = b.show_id
                JOIN movies m ON m.id = sh.movie_id
                GROUP BY m.id, m.title ORDER BY tickets DESC LIMIT 6""",
                (rs, i) -> Map.<String, Object>of("title", rs.getString("title"), "tickets", rs.getInt("tickets"),
                        "gross", rs.getBigDecimal("gross"))));

        out.put("recentBookings", jdbc.query("""
                SELECT b.booking_ref, u.full_name, m.title, b.total_amount, b.status
                FROM bookings b JOIN users u ON u.id = b.user_id
                JOIN shows sh ON sh.id = b.show_id JOIN movies m ON m.id = sh.movie_id
                ORDER BY b.created_at DESC, b.id DESC LIMIT 8""",
                (rs, i) -> Map.<String, Object>of("ref", rs.getString("booking_ref"), "customer", rs.getString("full_name"),
                        "movie", rs.getString("title"), "amount", rs.getBigDecimal("total_amount"),
                        "status", rs.getString("status"))));
        return out;
    }

    public List<Dto.Movie> allMovies() {
        return jdbc.query("SELECT * FROM movies ORDER BY active DESC, title", Mappers.MOVIE);
    }

    public Dto.Movie createMovie(Dto.MovieRequest r) {
        try {
            jdbc.update("INSERT INTO movies(title, description, genre, language, rating, duration_min, poster_url, "
                            + "trailer_url, preview_url, release_date, active) VALUES (?,?,?,?,?,?,?,?,?,?,1)",
                    r.title().trim(), r.description().trim(), r.genre().trim(), r.language().trim(), r.rating(),
                    r.durationMin(), blankToNull(r.posterUrl()), blankToNull(r.trailerUrl()),
                    blankToNull(r.previewUrl()), r.releaseDate());
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "A movie with this title already exists");
        }
        return jdbc.query("SELECT * FROM movies WHERE title = ?", Mappers.MOVIE, r.title().trim()).get(0);
    }

    public Dto.Movie toggleMovie(long id) {
        int n = jdbc.update("UPDATE movies SET active = 1 - active WHERE id = ?", id);
        if (n == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Movie not found");
        return jdbc.query("SELECT * FROM movies WHERE id = ?", Mappers.MOVIE, id).get(0);
    }

    public List<Map<String, Object>> screens() {
        return jdbc.query("SELECT sc.id, sc.name, t.name AS theatre FROM screens sc "
                        + "JOIN theatres t ON t.id = sc.theatre_id ORDER BY t.name, sc.name",
                (rs, i) -> Map.<String, Object>of("id", rs.getLong("id"), "name", rs.getString("name"),
                        "theatre", rs.getString("theatre")));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
