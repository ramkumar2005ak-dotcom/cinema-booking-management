package com.cinema.booking.web;

import com.cinema.booking.common.Dto;
import com.cinema.booking.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
    private final BookingService bookings;

    public BookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    @GetMapping
    public List<Dto.Booking> mine(@RequestAttribute("currentUser") Dto.User user) {
        return bookings.history(user);
    }

    @GetMapping("/{id}")
    public Dto.Booking one(@RequestAttribute("currentUser") Dto.User user, @PathVariable long id) {
        return bookings.findForUser(user, id, true);
    }

    @PostMapping
    public ResponseEntity<Dto.Booking> create(@RequestAttribute("currentUser") Dto.User user,
                                              @Valid @RequestBody Dto.BookingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookings.create(user, req));
    }

    @PostMapping("/{id}/cancel")
    public Dto.Booking cancel(@RequestAttribute("currentUser") Dto.User user, @PathVariable long id) {
        return bookings.cancel(user, id);
    }
}
