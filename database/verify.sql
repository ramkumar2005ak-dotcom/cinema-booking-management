USE movie_booking;
-- Row counts (expect: movies 12, theatres 3, screens 6, seats 480, shows 168 or more)
SELECT 'movies' AS table_name, COUNT(*) AS total FROM movies
UNION ALL SELECT 'theatres', COUNT(*) FROM theatres
UNION ALL SELECT 'screens',  COUNT(*) FROM screens
UNION ALL SELECT 'seats',    COUNT(*) FROM seats
UNION ALL SELECT 'shows',    COUNT(*) FROM shows
UNION ALL SELECT 'users',    COUNT(*) FROM users;

-- The 12 default movies
SELECT id, title, genre, language, rating, release_date FROM movies ORDER BY id;

-- Upcoming shows (first 10)
SELECT sh.id, m.title, t.name AS theatre, sc.name AS screen, sh.start_time, sh.base_price
FROM shows sh JOIN movies m ON m.id = sh.movie_id
JOIN screens sc ON sc.id = sh.screen_id JOIN theatres t ON t.id = sc.theatre_id
WHERE sh.start_time > NOW() ORDER BY sh.start_time LIMIT 10;
