package com.cinema.booking.service;

import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Dto;
import com.cinema.booking.common.Mappers;
import com.cinema.booking.common.Pricing;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ShowService {
    static final String SHOW_SELECT = """
            SELECT sh.id, sh.movie_id, m.title AS movie_title, sh.screen_id, sc.name AS screen_name,
                   t.name AS theatre_name, sh.start_time, sh.base_price,
                   (SELECT COUNT(*) FROM seats se WHERE se.screen_id = sc.id) AS total_seats,
                   (SELECT COUNT(*) FROM booking_seats bs WHERE bs.show_id = sh.id AND bs.active_key = 1) AS booked_seats
            FROM shows sh
            JOIN movies m ON m.id = sh.movie_id
            JOIN screens sc ON sc.id = sh.screen_id
            JOIN theatres t ON t.id = sc.theatre_id
            """;

    private final JdbcTemplate jdbc;

    public ShowService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Dto.ShowInfo> upcomingForMovie(long movieId) {
        return jdbc.query(SHOW_SELECT + " WHERE sh.movie_id = ? AND sh.start_time > ? "
                + "ORDER BY sh.start_time, t.name LIMIT 80", Mappers.SHOW, movieId, LocalDateTime.now());
    }

    public Dto.ShowInfo get(long showId) {
        List<Dto.ShowInfo> l = jdbc.query(SHOW_SELECT + " WHERE sh.id = ?", Mappers.SHOW, showId);
        if (l.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Show not found");
        return l.get(0);
    }

    public Dto.SeatMap seatMap(long showId) {
        Dto.ShowInfo show = get(showId);
        BigDecimal base = show.basePrice();
        List<Dto.SeatInfo> seats = jdbc.query("""
                        SELECT se.id, se.row_label, se.seat_number, se.seat_type,
                               EXISTS(SELECT 1 FROM booking_seats bs
                                      WHERE bs.show_id = ? AND bs.seat_id = se.id AND bs.active_key = 1) AS booked
                        FROM seats se WHERE se.screen_id = ? ORDER BY se.row_label, se.seat_number
                        """,
                (rs, i) -> new Dto.SeatInfo(rs.getLong("id"), rs.getString("row_label"), rs.getInt("seat_number"),
                        rs.getString("seat_type"), Pricing.price(base, rs.getString("seat_type")),
                        rs.getBoolean("booked")),
                showId, show.screenId());
        return new Dto.SeatMap(show, seats);
    }

    public Dto.ShowInfo create(Dto.ShowRequest req) {
        if (req.startTime().isBefore(LocalDateTime.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Show time must be in the future");
        }
        Integer movies = jdbc.queryForObject("SELECT COUNT(*) FROM movies WHERE id = ?", Integer.class, req.movieId());
        Integer screens = jdbc.queryForObject("SELECT COUNT(*) FROM screens WHERE id = ?", Integer.class, req.screenId());
        if (movies == null || movies == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Movie not found");
        if (screens == null || screens == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Screen not found");
        try {
            jdbc.update("INSERT INTO shows(movie_id, screen_id, start_time, base_price) VALUES (?,?,?,?)",
                    req.movieId(), req.screenId(), req.startTime(), req.basePrice());
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "A show already exists on that screen at that time");
        }
        Long id = jdbc.queryForObject("SELECT id FROM shows WHERE screen_id = ? AND start_time = ?", Long.class,
                req.screenId(), req.startTime());
        return get(id == null ? -1 : id);
    }
}
