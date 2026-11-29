package com.cinema.booking.config;

import com.cinema.booking.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Inserts sample data on startup. Every insert is guarded by a UNIQUE key (ON DUPLICATE KEY UPDATE) or an
 * existence check, so restarting the application never duplicates rows.
 * Media URLs (poster/trailer/preview) are refreshed on each start so a corrected URL in this file takes effect.
 */
@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final String TMDB = "https://image.tmdb.org/t/p/w500";
    private static final String YT = "https://www.youtube.com/watch?v=";
    private static final String CLIP = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/";

    private record Seed(String title, String description, String genre, String language, String rating, int minutes,
                        String poster, String trailer, String preview, String release) {}

    private static final List<Seed> MOVIES = List.of(
            new Seed("Inception", "A skilled thief who steals secrets from dreams is offered a chance to erase his past by planting an idea inside a target's mind.",
                    "Sci-Fi, Thriller", "English", "8.8", 148, TMDB + "/ljsZTbVsrQSqZgWeep2B1QiDKuh.jpg", YT + "YoHD9XEInc0", CLIP + "ForBiggerBlazes.mp4", "2010-07-16"),
            new Seed("The Dark Knight", "Batman faces a chaotic criminal mastermind who pushes Gotham City to the edge and tests the hero's limits.",
                    "Action, Crime, Drama", "English", "9.0", 152, TMDB + "/qJ2tW6WMUDux911r6m7haRef0WH.jpg", YT + "EXeTwQWrcwY", CLIP + "ForBiggerEscapes.mp4", "2008-07-18"),
            new Seed("Interstellar", "With Earth running out of food, a former pilot joins a daring mission through a wormhole to find humanity a new home.",
                    "Sci-Fi, Adventure, Drama", "English", "8.7", 169, TMDB + "/gEU2QniE6E77NI6lCU6MxlNBvIx.jpg", YT + "zSWdZVtXT7E", CLIP + "ForBiggerJoyrides.mp4", "2014-11-07"),
            new Seed("The Matrix", "A hacker discovers that everyday reality is a simulation and joins a rebellion against the machines that run it.",
                    "Sci-Fi, Action", "English", "8.7", 136, TMDB + "/f89U3ADr1oiB1s9GkdPOEpXUk5H.jpg", YT + "vKQi3bBA1y8", CLIP + "ForBiggerMeltdowns.mp4", "1999-03-31"),
            new Seed("Parasite", "A poor family schemes its way into the lives of a wealthy household, with consequences nobody saw coming.",
                    "Thriller, Drama, Comedy", "Korean", "8.5", 132, TMDB + "/7IiTTgloJzvGI1TAYymCfbfl3vT.jpg", YT + "5xH0HfJHsaY", CLIP + "TearsOfSteel.mp4", "2019-05-30"),
            new Seed("Avengers: Endgame", "The remaining Avengers assemble one final time to undo the damage caused by Thanos and restore the universe.",
                    "Action, Adventure, Sci-Fi", "English", "8.4", 181, TMDB + "/or06FN3Dka5tukK1e9sl16pB3iy.jpg", YT + "TcMBFSGVi1c", CLIP + "BigBuckBunny.mp4", "2019-04-26"),
            new Seed("Spider-Man: Across the Spider-Verse", "Miles Morales swings across the multiverse and meets a team of Spider-People, then clashes with them over how to save those he loves.",
                    "Animation, Action, Adventure", "English", "8.6", 140, TMDB + "/8Vt6mWEReuy4Of61Lnj5Xj704m8.jpg", YT + "shW9i6k8cB0", CLIP + "ElephantsDream.mp4", "2023-06-02"),
            new Seed("Dune", "A gifted young heir is drawn into a war over the desert planet Arrakis, the only source of the universe's most valuable resource.",
                    "Sci-Fi, Adventure", "English", "8.0", 155, TMDB + "/d5NXSklXo0qyIYkgV94XAgMIckC.jpg", YT + "n9xhJrPXop4", CLIP + "Sintel.mp4", "2021-10-22"),
            new Seed("Oppenheimer", "The story of J. Robert Oppenheimer and the race to build the first atomic bomb, and the moral weight that followed.",
                    "Drama, History, Thriller", "English", "8.3", 180, TMDB + "/8Gxv8gSFCU0XGDykEGv7zR1n2ua.jpg", YT + "uYPbbksJxIg", CLIP + "WeAreGoingOnBullrun.mp4", "2023-07-21"),
            new Seed("Joker", "A struggling comedian in a decaying Gotham City slowly descends into madness and becomes a symbol of unrest.",
                    "Crime, Drama, Thriller", "English", "8.4", 122, TMDB + "/udDclJoHjfjb8Ekgsd4FDteOkCU.jpg", YT + "zAGVQLHvwOY", CLIP + "VolkswagenGTIReview.mp4", "2019-10-04"),
            new Seed("Avatar", "A paralysed marine is sent to the moon Pandora, where he falls for its people and must choose a side in a looming war.",
                    "Sci-Fi, Adventure, Fantasy", "English", "7.9", 162, TMDB + "/jRXYjXNq0Cs2TcJjLkki24MLp7u.jpg", YT + "5PSNL1qE6VY", CLIP + "SubaruOutbackOnStreetAndDirt.mp4", "2009-12-18"),
            new Seed("RRR", "Two legendary revolutionaries, one a fierce tracker and the other a warrior, forge a friendship while fighting colonial rule in 1920s India.",
                    "Action, Drama, History", "Telugu", "7.8", 187, TMDB + "/nEufeZlyAOLqO2brrs0yeF1lgXO.jpg", YT + "f_vbAtFSEc0", CLIP + "WhatCarCanYouGetForAGrand.mp4", "2022-03-25")
    );

    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final boolean enabled;

    public DataSeeder(JdbcTemplate jdbc, AuthService auth, @Value("${app.seed.enabled:true}") boolean enabled) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.enabled = enabled;
    }

    @Override
    public void run(String... args) {
        if (!enabled) {
            log.info("Seeding disabled (app.seed.enabled=false)");
            return;
        }
        seedUsers();
        seedMovies();
        seedTheatres();
        seedShows();
        log.info("Seed check complete: {} movies, {} theatres, {} screens, {} seats, {} shows",
                count("movies"), count("theatres"), count("screens"), count("seats"), count("shows"));
    }

    private void seedUsers() {
        createUserIfMissing("Cinema Admin", "admin@cinema.local", "Admin@123", "ADMIN", 0);
        createUserIfMissing("Demo Customer", "demo@cinema.local", "Demo@1234", "CUSTOMER", 100);
    }

    private void createUserIfMissing(String name, String email, String password, String role, int points) {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
        if (exists != null && exists > 0) return;
        jdbc.update("INSERT INTO users(full_name, email, password_hash, role, loyalty_points, created_at) VALUES (?,?,?,?,?,?)",
                name, email, auth.encoder().encode(password), role, points, LocalDateTime.now());
    }

    private void seedMovies() {
        String sql = "INSERT INTO movies(title, description, genre, language, rating, duration_min, poster_url, "
                + "trailer_url, preview_url, release_date, active) VALUES (?,?,?,?,?,?,?,?,?,?,1) "
                + "ON DUPLICATE KEY UPDATE poster_url = VALUES(poster_url), trailer_url = VALUES(trailer_url), "
                + "preview_url = VALUES(preview_url)";
        jdbc.batchUpdate(sql, MOVIES, MOVIES.size(), (ps, m) -> {
            ps.setString(1, m.title());
            ps.setString(2, m.description());
            ps.setString(3, m.genre());
            ps.setString(4, m.language());
            ps.setBigDecimal(5, new BigDecimal(m.rating()));
            ps.setInt(6, m.minutes());
            ps.setString(7, m.poster());
            ps.setString(8, m.trailer());
            ps.setString(9, m.preview());
            ps.setDate(10, Date.valueOf(m.release()));
        });
    }

    private void seedTheatres() {
        String[][] theatres = {
                {"Nova Cinemas Downtown", "Metro City", "12 Central Avenue"},
                {"Orbit Multiplex Riverside", "Metro City", "88 River Road"},
                {"Starlight Premiere Hills", "Metro City", "5 Hilltop Plaza"}};
        for (String[] t : theatres) {
            jdbc.update("INSERT INTO theatres(name, city, address) VALUES (?,?,?) ON DUPLICATE KEY UPDATE id = id",
                    t[0], t[1], t[2]);
            Long theatreId = jdbc.queryForObject("SELECT id FROM theatres WHERE name = ?", Long.class, t[0]);
            for (String screen : new String[]{"Screen 1", "Screen 2"}) {
                jdbc.update("INSERT INTO screens(theatre_id, name) VALUES (?,?) ON DUPLICATE KEY UPDATE id = id",
                        theatreId, screen);
                Long screenId = jdbc.queryForObject("SELECT id FROM screens WHERE theatre_id = ? AND name = ?",
                        Long.class, theatreId, screen);
                seedSeats(screenId == null ? -1 : screenId);
            }
        }
    }

    /** 8 rows (A-H) x 10 seats. A-C standard, D-F premium, G-H VIP. */
    private void seedSeats(long screenId) {
        List<Object[]> rows = new ArrayList<>();
        for (char row = 'A'; row <= 'H'; row++) {
            String type = row <= 'C' ? "STANDARD" : row <= 'F' ? "PREMIUM" : "VIP";
            for (int n = 1; n <= 10; n++) rows.add(new Object[]{screenId, String.valueOf(row), n, type});
        }
        jdbc.batchUpdate("INSERT INTO seats(screen_id, row_label, seat_number, seat_type) VALUES (?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE id = id", rows);
    }

    /** Seven days of shows (4 per screen per day). Movie choice depends only on the date, so reruns are stable. */
    private void seedShows() {
        List<Long> movieIds = jdbc.queryForList("SELECT id FROM movies WHERE active = 1 ORDER BY id", Long.class);
        List<Long> screenIds = jdbc.queryForList("SELECT id FROM screens ORDER BY id", Long.class);
        if (movieIds.isEmpty() || screenIds.isEmpty()) return;
        LocalTime[] slots = {LocalTime.of(10, 0), LocalTime.of(13, 30), LocalTime.of(17, 0), LocalTime.of(20, 30)};
        String[] prices = {"8.50", "10.00", "12.00", "14.00"};
        List<Object[]> rows = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int day = 0; day < 7; day++) {
            LocalDate date = today.plusDays(day);
            int dateKey = (int) (date.toEpochDay() % movieIds.size());
            for (int s = 0; s < screenIds.size(); s++) {
                for (int t = 0; t < slots.length; t++) {
                    long movieId = movieIds.get((s * 3 + t * 5 + dateKey) % movieIds.size());
                    rows.add(new Object[]{movieId, screenIds.get(s), date.atTime(slots[t]), new BigDecimal(prices[t])});
                }
            }
        }
        jdbc.batchUpdate("INSERT INTO shows(movie_id, screen_id, start_time, base_price) VALUES (?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE id = id", rows);
    }

    private int count(String table) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
        return n == null ? 0 : n;
    }
}
