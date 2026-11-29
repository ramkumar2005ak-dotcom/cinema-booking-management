package com.cinema.booking.service;

import com.cinema.booking.common.Dto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Content-based recommender: scores movies by rating, overlap with genres the user has booked before,
 * language affinity and recency. (A transparent scoring model - not a trained ML model.)
 */
@Service
public class RecommendationService {
    private final JdbcTemplate jdbc;
    private final MovieService movies;

    public RecommendationService(JdbcTemplate jdbc, MovieService movies) {
        this.jdbc = jdbc;
        this.movies = movies;
    }

    public List<Dto.Recommendation> forUser(Dto.User user, int limit) {
        List<Dto.Movie> all = movies.list(null, null, null);
        List<String[]> history = jdbc.query("""
                SELECT m.id, m.genre, m.language FROM bookings b
                JOIN shows sh ON sh.id = b.show_id JOIN movies m ON m.id = sh.movie_id
                WHERE b.user_id = ?""", (rs, i) -> new String[]{rs.getString(1), rs.getString(2), rs.getString(3)}, user.id());

        Map<String, Integer> genreWeight = new HashMap<>();
        Map<String, Integer> languageCount = new HashMap<>();
        Set<Long> watched = new HashSet<>();
        for (String[] h : history) {
            watched.add(Long.parseLong(h[0]));
            for (String g : h[1].split(",")) genreWeight.merge(g.trim().toLowerCase(), 1, Integer::sum);
            languageCount.merge(h[2], 1, Integer::sum);
        }
        String topLanguage = languageCount.entrySet().stream().max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);

        List<Dto.Movie> pool = all.stream().filter(m -> !watched.contains(m.id())).toList();
        if (pool.isEmpty()) pool = all;

        List<Dto.Recommendation> result = new ArrayList<>();
        Map<Dto.Movie, Double> scores = new HashMap<>();
        Map<Dto.Movie, String> reasons = new HashMap<>();
        for (Dto.Movie m : pool) {
            double score = m.rating();
            String bestGenre = null;
            int bestWeight = 0;
            for (String g : m.genre().split(",")) {
                int w = genreWeight.getOrDefault(g.trim().toLowerCase(), 0);
                score += 1.5 * w;
                if (w > bestWeight) {
                    bestWeight = w;
                    bestGenre = g.trim();
                }
            }
            if (topLanguage != null && topLanguage.equalsIgnoreCase(m.language())) score += 1.0;
            if (m.releaseDate() != null && ChronoUnit.DAYS.between(m.releaseDate(), LocalDate.now()) < 365) score += 0.5;
            scores.put(m, score);
            if (bestGenre != null) reasons.put(m, "Because you enjoy " + bestGenre);
            else if (history.isEmpty()) reasons.put(m, "Top-rated by audiences");
            else reasons.put(m, "Highly rated pick");
        }
        pool.stream().sorted((a, b) -> Double.compare(scores.get(b), scores.get(a))).limit(limit)
                .forEach(m -> result.add(new Dto.Recommendation(m, reasons.get(m))));
        return result;
    }
}
