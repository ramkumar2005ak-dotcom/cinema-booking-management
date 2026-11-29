package com.cinema.booking.common;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** All request/response records in one place. */
public final class Dto {
    private Dto() {}

    // ---------- responses ----------
    public record User(long id, String fullName, String email, String role, int loyaltyPoints) {}

    public record AuthResponse(String token, User user) {}

    public record Movie(long id, String title, String description, String genre, String language,
                        double rating, int durationMin, String posterUrl, String trailerUrl,
                        String previewUrl, LocalDate releaseDate, boolean active) {}

    public record ShowInfo(long id, long movieId, String movieTitle, long screenId, String screenName,
                           String theatreName, LocalDateTime startTime, BigDecimal basePrice,
                           int totalSeats, int bookedSeats) {}

    public record SeatInfo(long id, String row, int number, String type, BigDecimal price, boolean booked) {}

    public record SeatMap(ShowInfo show, List<SeatInfo> seats) {}

    public record Booking(long id, String bookingRef, String status, BigDecimal totalAmount, BigDecimal discount,
                          int pointsEarned, int pointsRedeemed, LocalDateTime createdAt, long showId,
                          String movieTitle, String posterUrl, String theatreName, String screenName,
                          LocalDateTime showTime, List<String> seats, String qrBase64) {
        public Booking withQr(String qr) {
            return new Booking(id, bookingRef, status, totalAmount, discount, pointsEarned, pointsRedeemed,
                    createdAt, showId, movieTitle, posterUrl, theatreName, screenName, showTime, seats, qr);
        }
    }

    public record Notification(long id, String message, boolean read, LocalDateTime createdAt) {}

    public record Recommendation(Movie movie, String reason) {}

    // ---------- requests ----------
    public record RegisterRequest(@NotBlank(message = "Full name is required") @Size(max = 100) String fullName,
                                  @NotBlank(message = "Email is required") @Email(message = "Email is not valid") @Size(max = 150) String email,
                                  @NotBlank(message = "Password is required") @Size(min = 8, max = 72, message = "Password must be 8-72 characters") String password) {}

    public record LoginRequest(@NotBlank(message = "Email is required") String email,
                               @NotBlank(message = "Password is required") String password) {}

    public record BookingRequest(@NotNull(message = "showId is required") Long showId,
                                 @NotEmpty(message = "Select at least one seat") List<Long> seatIds,
                                 Integer redeemPoints) {}

    public record ChatRequest(@NotBlank(message = "Message is empty") @Size(max = 500) String message) {}

    public record MovieRequest(@NotBlank String title,
                               @NotBlank String description,
                               @NotBlank String genre,
                               @NotBlank String language,
                               @NotNull @DecimalMin("0.0") @DecimalMax("10.0") BigDecimal rating,
                               @NotNull @Min(30) @Max(400) Integer durationMin,
                               @Pattern(regexp = "^(https?://.*)?$", message = "Poster URL must start with http:// or https://") String posterUrl,
                               @Pattern(regexp = "^(https?://.*)?$", message = "Trailer URL must start with http:// or https://") String trailerUrl,
                               @Pattern(regexp = "^(https?://.*)?$", message = "Preview URL must start with http:// or https://") String previewUrl,
                               @NotNull LocalDate releaseDate) {}

    public record ShowRequest(@NotNull Long movieId, @NotNull Long screenId, @NotNull LocalDateTime startTime,
                              @NotNull @DecimalMin("0.01") BigDecimal basePrice) {}
}
