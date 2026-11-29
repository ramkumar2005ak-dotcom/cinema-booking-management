package com.cinema.booking.web;

import com.cinema.booking.common.Dto;
import com.cinema.booking.service.MovieService;
import com.cinema.booking.service.RecommendationService;
import com.cinema.booking.service.ShowService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MovieController {
    private final MovieService movies;
    private final ShowService shows;
    private final RecommendationService recommendations;

    public MovieController(MovieService movies, ShowService shows, RecommendationService recommendations) {
        this.movies = movies;
        this.shows = shows;
        this.recommendations = recommendations;
    }

    @GetMapping("/movies")
    public List<Dto.Movie> list(@RequestParam(required = false) String q,
                                @RequestParam(required = false) String genre,
                                @RequestParam(required = false) String language) {
        return movies.list(q, genre, language);
    }

    @GetMapping("/movies/filters")
    public Map<String, List<String>> filters() {
        return movies.filters();
    }

    @GetMapping("/movies/recommendations")
    public List<Dto.Recommendation> recommendations(@RequestAttribute("currentUser") Dto.User user) {
        return recommendations.forUser(user, 6);
    }

    @GetMapping("/movies/{id}")
    public Dto.Movie get(@PathVariable long id) {
        return movies.get(id);
    }

    @GetMapping("/movies/{id}/shows")
    public List<Dto.ShowInfo> shows(@PathVariable long id) {
        movies.get(id); // 404 if the movie does not exist
        return shows.upcomingForMovie(id);
    }

    @GetMapping("/shows/{id}/seats")
    public Dto.SeatMap seats(@PathVariable long id) {
        return shows.seatMap(id);
    }
}
