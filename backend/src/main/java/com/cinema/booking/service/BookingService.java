package com.cinema.booking.service;

import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Dto;
import com.cinema.booking.common.Mappers;
import com.cinema.booking.common.Pricing;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class BookingService {
    private static final int MAX_SEATS = 8;
    private static final String REF_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final String BOOKING_SELECT = """
            SELECT b.id, b.booking_ref, b.status, b.total_amount, b.discount, b.points_earned, b.points_redeemed,
                   b.created_at, b.show_id, m.title AS movie_title, m.poster_url, t.name AS theatre_name,
                   sc.name AS screen_name, sh.start_time,
                   (SELECT GROUP_CONCAT(CONCAT(se.row_label, se.seat_number) ORDER BY se.row_label, se.seat_number SEPARATOR ',')
                      FROM booking_seats bs JOIN seats se ON se.id = bs.seat_id WHERE bs.booking_id = b.id) AS seat_list
            FROM bookings b
            JOIN shows sh ON sh.id = b.show_id
            JOIN movies m ON m.id = sh.movie_id
            JOIN screens sc ON sc.id = sh.screen_id
            JOIN theatres t ON t.id = sc.theatre_id
            """;

    private record ShowLock(long screenId, LocalDateTime start, BigDecimal basePrice) {}

    private record SeatRow(long id, String type) {}

    private record BookingRow(long id, long userId, long showId, String status, int earned, int redeemed) {}

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final NotificationService notifications;
    private final QrService qr;
    private final SecureRandom random = new SecureRandom();

    public BookingService(JdbcTemplate jdbc, NamedParameterJdbcTemplate named,
                          NotificationService notifications, QrService qr) {
        this.jdbc = jdbc;
        this.named = named;
        this.notifications = notifications;
        this.qr = qr;
    }

    /**
     * Books seats atomically. The show row is locked (SELECT ... FOR UPDATE) so concurrent bookings for the same
     * show are serialised, and the UNIQUE(show_id, seat_id, active_key) constraint is a second safety net.
     */
    @Transactional
    public Dto.Booking create(Dto.User user, Dto.BookingRequest req) {
        List<Long> seatIds = req.seatIds().stream().filter(Objects::nonNull).distinct().toList();
        if (seatIds.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Select at least one seat");
        if (seatIds.size() > MAX_SEATS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can book at most " + MAX_SEATS + " seats at once");
        }
        long showId = req.showId();

        List<ShowLock> shows = jdbc.query("SELECT screen_id, start_time, base_price FROM shows WHERE id = ? FOR UPDATE",
                (rs, i) -> new ShowLock(rs.getLong("screen_id"), rs.getObject("start_time", LocalDateTime.class),
                        rs.getBigDecimal("base_price")), showId);
        if (shows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Show not found");
        ShowLock show = shows.get(0);
        if (!show.start().isAfter(LocalDateTime.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This show has already started");
        }

        List<SeatRow> seats = named.query("SELECT id, seat_type FROM seats WHERE screen_id = :sid AND id IN (:ids)",
                Map.of("sid", show.screenId(), "ids", seatIds),
                (rs, i) -> new SeatRow(rs.getLong("id"), rs.getString("seat_type")));
        if (seats.size() != seatIds.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "One or more seats do not belong to this show");
        }
        List<Long> taken = named.queryForList(
                "SELECT seat_id FROM booking_seats WHERE show_id = :sh AND active_key = 1 AND seat_id IN (:ids) FOR UPDATE",
                Map.of("sh", showId, "ids", seatIds), Long.class);
        if (!taken.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Some of the selected seats were just booked by someone else. Please pick other seats.");
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        Map<Long, BigDecimal> prices = new LinkedHashMap<>();
        for (SeatRow s : seats) {
            BigDecimal p = Pricing.price(show.basePrice(), s.type());
            prices.put(s.id(), p);
            subtotal = subtotal.add(p);
        }

        // loyalty redemption (row locked so points cannot be spent twice)
        Integer pointsNow = jdbc.queryForObject("SELECT loyalty_points FROM users WHERE id = ? FOR UPDATE",
                Integer.class, user.id());
        int available = pointsNow == null ? 0 : pointsNow;
        int redeem = Math.max(0, req.redeemPoints() == null ? 0 : req.redeemPoints());
        redeem = Math.min(redeem, Math.min(available, Pricing.maxRedeemable(subtotal)));
        BigDecimal discount = BigDecimal.valueOf(redeem).setScale(2);
        BigDecimal total = subtotal.subtract(discount);
        int earned = Pricing.pointsFor(total);

        LocalDateTime now = LocalDateTime.now();
        String ref = newReference();
        KeyHolder keys = new GeneratedKeyHolder();
        final int redeemFinal = redeem;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO bookings(booking_ref, user_id, show_id, total_amount, discount, points_earned, "
                            + "points_redeemed, status, created_at) VALUES (?,?,?,?,?,?,?,'CONFIRMED',?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, ref);
            ps.setLong(2, user.id());
            ps.setLong(3, showId);
            ps.setBigDecimal(4, total);
            ps.setBigDecimal(5, discount);
            ps.setInt(6, earned);
            ps.setInt(7, redeemFinal);
            ps.setObject(8, now);
            return ps;
        }, keys);
        long bookingId = Objects.requireNonNull(keys.getKey()).longValue();

        try {
            List<Map.Entry<Long, BigDecimal>> rows = new ArrayList<>(prices.entrySet());
            jdbc.batchUpdate("INSERT INTO booking_seats(booking_id, show_id, seat_id, price, active_key) VALUES (?,?,?,?,1)",
                    rows, rows.size(), (ps, e) -> {
                        ps.setLong(1, bookingId);
                        ps.setLong(2, showId);
                        ps.setLong(3, e.getKey());
                        ps.setBigDecimal(4, e.getValue());
                    });
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "Some of the selected seats were just booked by someone else. Please pick other seats.");
        }

        jdbc.update("UPDATE users SET loyalty_points = loyalty_points - ? + ? WHERE id = ?", redeem, earned, user.id());

        Dto.Booking booking = findForUser(user, bookingId, true);
        notifications.add(user.id(), "Booking " + ref + " confirmed: " + booking.movieTitle() + " on "
                + booking.showTime().format(DateTimeFormatter.ofPattern("d MMM, HH:mm")) + " (seats "
                + String.join(", ", booking.seats()) + "). You earned " + earned + " points.");
        return booking;
    }

    @Transactional
    public Dto.Booking cancel(Dto.User user, long bookingId) {
        List<BookingRow> rows = jdbc.query(
                "SELECT id, user_id, show_id, status, points_earned, points_redeemed FROM bookings WHERE id = ? FOR UPDATE",
                (rs, i) -> new BookingRow(rs.getLong("id"), rs.getLong("user_id"), rs.getLong("show_id"),
                        rs.getString("status"), rs.getInt("points_earned"), rs.getInt("points_redeemed")), bookingId);
        if (rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found");
        BookingRow b = rows.get(0);
        boolean admin = "ADMIN".equals(user.role());
        if (b.userId() != user.id() && !admin) throw new ApiException(HttpStatus.FORBIDDEN, "This is not your booking");
        if (!"CONFIRMED".equals(b.status())) throw new ApiException(HttpStatus.CONFLICT, "Booking is already cancelled");

        LocalDateTime start = jdbc.queryForObject("SELECT start_time FROM shows WHERE id = ?", LocalDateTime.class, b.showId());
        if (start != null && start.isBefore(LocalDateTime.now().plusHours(1))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Bookings can only be cancelled up to 1 hour before the show");
        }

        jdbc.update("UPDATE bookings SET status = 'CANCELLED', cancelled_at = ? WHERE id = ?", LocalDateTime.now(), bookingId);
        jdbc.update("UPDATE booking_seats SET active_key = NULL WHERE booking_id = ?", bookingId);
        jdbc.update("UPDATE users SET loyalty_points = GREATEST(0, loyalty_points - ? + ?) WHERE id = ?",
                b.earned(), b.redeemed(), b.userId());

        Dto.Booking updated = findForUser(user, bookingId, false);
        notifications.add(b.userId(), "Booking " + updated.bookingRef() + " was cancelled and your seats were released.");
        return updated;
    }

    public List<Dto.Booking> history(Dto.User user) {
        return jdbc.query(BOOKING_SELECT + " WHERE b.user_id = ? ORDER BY b.created_at DESC, b.id DESC",
                Mappers.BOOKING, user.id());
    }

    public Dto.Booking findForUser(Dto.User user, long bookingId, boolean withQr) {
        List<Dto.Booking> l = jdbc.query(BOOKING_SELECT + " WHERE b.id = ?", Mappers.BOOKING, bookingId);
        if (l.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found");
        Dto.Booking b = l.get(0);
        Long owner = jdbc.queryForObject("SELECT user_id FROM bookings WHERE id = ?", Long.class, bookingId);
        if ((owner == null || owner != user.id()) && !"ADMIN".equals(user.role())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This is not your booking");
        }
        if (withQr && "CONFIRMED".equals(b.status())) {
            String payload = "CINEMA-AI|" + b.bookingRef() + "|SHOW:" + b.showId() + "|SEATS:" + String.join(",", b.seats());
            return b.withQr(qr.pngBase64(payload, 260));
        }
        return b;
    }

    private String newReference() {
        StringBuilder sb = new StringBuilder("CB");
        for (int i = 0; i < 8; i++) sb.append(REF_ALPHABET.charAt(random.nextInt(REF_ALPHABET.length())));
        return sb.toString();
    }
}
