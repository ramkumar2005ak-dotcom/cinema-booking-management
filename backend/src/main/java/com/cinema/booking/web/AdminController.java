package com.cinema.booking.web;

import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Dto;
import com.cinema.booking.service.AdminService;
import com.cinema.booking.service.ShowService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;
    private final ShowService shows;

    public AdminController(AdminService admin, ShowService shows) {
        this.admin = admin;
        this.shows = shows;
    }

    private static void requireAdmin(Dto.User user) {
        if (!"ADMIN".equals(user.role())) throw new ApiException(HttpStatus.FORBIDDEN, "Admin access required");
    }

    @GetMapping("/analytics")
    public Map<String, Object> analytics(@RequestAttribute("currentUser") Dto.User user) {
        requireAdmin(user);
        return admin.analytics();
    }

    @GetMapping("/movies")
    public List<Dto.Movie> movies(@RequestAttribute("currentUser") Dto.User user) {
        requireAdmin(user);
        return admin.allMovies();
    }

    @PostMapping("/movies")
    public ResponseEntity<Dto.Movie> createMovie(@RequestAttribute("currentUser") Dto.User user,
                                                 @Valid @RequestBody Dto.MovieRequest req) {
        requireAdmin(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(admin.createMovie(req));
    }

    @PostMapping("/movies/{id}/toggle")
    public Dto.Movie toggle(@RequestAttribute("currentUser") Dto.User user, @PathVariable long id) {
        requireAdmin(user);
        return admin.toggleMovie(id);
    }

    @GetMapping("/screens")
    public List<Map<String, Object>> screens(@RequestAttribute("currentUser") Dto.User user) {
        requireAdmin(user);
        return admin.screens();
    }

    @PostMapping("/shows")
    public ResponseEntity<Dto.ShowInfo> createShow(@RequestAttribute("currentUser") Dto.User user,
                                                   @Valid @RequestBody Dto.ShowRequest req) {
        requireAdmin(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(shows.create(req));
    }
}
