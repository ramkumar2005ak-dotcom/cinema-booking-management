package com.cinema.booking.service;

import com.cinema.booking.common.ApiException;
import com.cinema.booking.common.Dto;
import com.cinema.booking.common.Mappers;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MovieService {
    private final JdbcTemplate jdbc;

    public MovieService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Dto.Movie> list(String q, String genre, String language) {
        StringBuilder sql = new StringBuilder("SELECT * FROM movies WHERE active = 1");
        List<Object> args = new ArrayList<>();
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(title) LIKE ? OR LOWER(description) LIKE ? OR LOWER(genre) LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (genre != null && !genre.isBlank()) {
            sql.append(" AND LOWER(genre) LIKE ?");
            args.add("%" + genre.trim().toLowerCase() + "%");
        }
        if (language != null && !language.isBlank()) {
            sql.append(" AND LOWER(language) = ?");
            args.add(language.trim().toLowerCase());
        }
        sql.append(" ORDER BY release_date DESC, title");
        return jdbc.query(sql.toString(), Mappers.MOVIE, args.toArray());
    }

    public Dto.Movie get(long id) {
        List<Dto.Movie> l = jdbc.query("SELECT * FROM movies WHERE id = ?", Mappers.MOVIE, id);
        if (l.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Movie not found");
        return l.get(0);
    }

    public Map<String, List<String>> filters() {
        TreeSet<String> genres = new TreeSet<>();
        for (String g : jdbc.queryForList("SELECT genre FROM movies WHERE active = 1", String.class)) {
            for (String part : g.split(",")) {
                if (!part.isBlank()) genres.add(part.trim());
            }
        }
        List<String> languages = jdbc.queryForList(
                "SELECT DISTINCT language FROM movies WHERE active = 1 ORDER BY language", String.class);
        return Map.of("genres", new ArrayList<>(genres), "languages", languages);
    }
}
