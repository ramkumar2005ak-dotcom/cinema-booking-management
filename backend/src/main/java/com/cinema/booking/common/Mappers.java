package com.cinema.booking.common;

import org.springframework.jdbc.core.RowMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

public final class Mappers {
    private Mappers() {}

    public static final RowMapper<Dto.User> USER = (rs, i) -> new Dto.User(
            rs.getLong("id"), rs.getString("full_name"), rs.getString("email"),
            rs.getString("role"), rs.getInt("loyalty_points"));

    public static final RowMapper<Dto.Movie> MOVIE = (rs, i) -> new Dto.Movie(
            rs.getLong("id"), rs.getString("title"), rs.getString("description"), rs.getString("genre"),
            rs.getString("language"), rs.getDouble("rating"), rs.getInt("duration_min"),
            rs.getString("poster_url"), rs.getString("trailer_url"), rs.getString("preview_url"),
            rs.getObject("release_date", LocalDate.class), rs.getBoolean("active"));

    public static final RowMapper<Dto.ShowInfo> SHOW = (rs, i) -> new Dto.ShowInfo(
            rs.getLong("id"), rs.getLong("movie_id"), rs.getString("movie_title"), rs.getLong("screen_id"),
            rs.getString("screen_name"), rs.getString("theatre_name"),
            rs.getObject("start_time", LocalDateTime.class), rs.getBigDecimal("base_price"),
            rs.getInt("total_seats"), rs.getInt("booked_seats"));

    public static final RowMapper<Dto.Notification> NOTIFICATION = (rs, i) -> new Dto.Notification(
            rs.getLong("id"), rs.getString("message"), rs.getBoolean("is_read"),
            rs.getObject("created_at", LocalDateTime.class));

    public static final RowMapper<Dto.Booking> BOOKING = (rs, i) -> {
        String seatList = rs.getString("seat_list");
        List<String> seats = seatList == null || seatList.isBlank() ? List.of() : Arrays.asList(seatList.split(","));
        return new Dto.Booking(rs.getLong("id"), rs.getString("booking_ref"), rs.getString("status"),
                rs.getBigDecimal("total_amount"), rs.getBigDecimal("discount"), rs.getInt("points_earned"),
                rs.getInt("points_redeemed"), rs.getObject("created_at", LocalDateTime.class), rs.getLong("show_id"),
                rs.getString("movie_title"), rs.getString("poster_url"), rs.getString("theatre_name"),
                rs.getString("screen_name"), rs.getObject("start_time", LocalDateTime.class), seats, null);
    };
}
