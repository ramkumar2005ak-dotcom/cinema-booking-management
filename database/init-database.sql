-- =====================================================================
-- Cinema AI - database schema (MySQL 8)
-- Safe to run repeatedly: every table uses CREATE TABLE IF NOT EXISTS.
-- =====================================================================
CREATE DATABASE IF NOT EXISTS movie_booking CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE movie_booking;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  full_name VARCHAR(100) NOT NULL,
  email VARCHAR(150) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role ENUM('CUSTOMER','ADMIN') NOT NULL DEFAULT 'CUSTOMER',
  loyalty_points INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL,
  CONSTRAINT uq_users_email UNIQUE (email),
  CONSTRAINT chk_users_points CHECK (loyalty_points >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS auth_tokens (
  token_hash CHAR(64) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL,
  expires_at DATETIME NOT NULL,
  CONSTRAINT fk_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_tokens_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS movies (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(200) NOT NULL,
  description TEXT NOT NULL,
  genre VARCHAR(120) NOT NULL,
  language VARCHAR(40) NOT NULL,
  rating DECIMAL(3,1) NOT NULL,
  duration_min INT NOT NULL,
  poster_url VARCHAR(500) NULL,
  trailer_url VARCHAR(500) NULL,
  preview_url VARCHAR(500) NULL,
  release_date DATE NOT NULL,
  active TINYINT(1) NOT NULL DEFAULT 1,
  CONSTRAINT uq_movies_title UNIQUE (title),
  CONSTRAINT chk_movies_rating CHECK (rating >= 0 AND rating <= 10),
  CONSTRAINT chk_movies_duration CHECK (duration_min > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS theatres (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  city VARCHAR(80) NOT NULL,
  address VARCHAR(200) NOT NULL,
  CONSTRAINT uq_theatres_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS screens (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  theatre_id BIGINT NOT NULL,
  name VARCHAR(60) NOT NULL,
  CONSTRAINT fk_screens_theatre FOREIGN KEY (theatre_id) REFERENCES theatres(id) ON DELETE CASCADE,
  CONSTRAINT uq_screens UNIQUE (theatre_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS seats (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  screen_id BIGINT NOT NULL,
  row_label CHAR(1) NOT NULL,
  seat_number INT NOT NULL,
  seat_type ENUM('STANDARD','PREMIUM','VIP') NOT NULL DEFAULT 'STANDARD',
  CONSTRAINT fk_seats_screen FOREIGN KEY (screen_id) REFERENCES screens(id) ON DELETE CASCADE,
  CONSTRAINT uq_seats UNIQUE (screen_id, row_label, seat_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS shows (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  movie_id BIGINT NOT NULL,
  screen_id BIGINT NOT NULL,
  start_time DATETIME NOT NULL,
  base_price DECIMAL(8,2) NOT NULL,
  CONSTRAINT fk_shows_movie FOREIGN KEY (movie_id) REFERENCES movies(id),
  CONSTRAINT fk_shows_screen FOREIGN KEY (screen_id) REFERENCES screens(id) ON DELETE CASCADE,
  CONSTRAINT uq_shows_screen_time UNIQUE (screen_id, start_time),
  CONSTRAINT chk_shows_price CHECK (base_price > 0),
  INDEX idx_shows_movie_time (movie_id, start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS bookings (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  booking_ref VARCHAR(16) NOT NULL,
  user_id BIGINT NOT NULL,
  show_id BIGINT NOT NULL,
  total_amount DECIMAL(10,2) NOT NULL,
  discount DECIMAL(10,2) NOT NULL DEFAULT 0,
  points_earned INT NOT NULL DEFAULT 0,
  points_redeemed INT NOT NULL DEFAULT 0,
  status ENUM('CONFIRMED','CANCELLED') NOT NULL DEFAULT 'CONFIRMED',
  created_at DATETIME NOT NULL,
  cancelled_at DATETIME NULL,
  CONSTRAINT uq_bookings_ref UNIQUE (booking_ref),
  CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_bookings_show FOREIGN KEY (show_id) REFERENCES shows(id),
  INDEX idx_bookings_user (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS booking_seats (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  booking_id BIGINT NOT NULL,
  show_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  price DECIMAL(8,2) NOT NULL,
  active_key TINYINT NULL,
  CONSTRAINT fk_bs_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE,
  CONSTRAINT fk_bs_show FOREIGN KEY (show_id) REFERENCES shows(id),
  CONSTRAINT fk_bs_seat FOREIGN KEY (seat_id) REFERENCES seats(id),
  CONSTRAINT uq_active_seat UNIQUE (show_id, seat_id, active_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS notifications (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  message VARCHAR(300) NOT NULL,
  is_read TINYINT(1) NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL,
  CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_notif_user (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ===== default sample data =====

-- ---------- 12 movies (unique key: title) ----------
INSERT INTO movies
  (title, description, genre, language, rating, duration_min, poster_url, trailer_url, preview_url, release_date, active)
VALUES
  ('Inception', 'A skilled thief who steals secrets from dreams is offered a chance to erase his past by planting an idea inside a target''s mind.', 'Sci-Fi, Thriller', 'English', 8.8, 148, 'https://image.tmdb.org/t/p/w500/ljsZTbVsrQSqZgWeep2B1QiDKuh.jpg', 'https://www.youtube.com/watch?v=YoHD9XEInc0', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4', '2010-07-16', 1),
  ('The Dark Knight', 'Batman faces a chaotic criminal mastermind who pushes Gotham City to the edge and tests the hero''s limits.', 'Action, Crime, Drama', 'English', 9.0, 152, 'https://image.tmdb.org/t/p/w500/qJ2tW6WMUDux911r6m7haRef0WH.jpg', 'https://www.youtube.com/watch?v=EXeTwQWrcwY', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4', '2008-07-18', 1),
  ('Interstellar', 'With Earth running out of food, a former pilot joins a daring mission through a wormhole to find humanity a new home.', 'Sci-Fi, Adventure, Drama', 'English', 8.7, 169, 'https://image.tmdb.org/t/p/w500/gEU2QniE6E77NI6lCU6MxlNBvIx.jpg', 'https://www.youtube.com/watch?v=zSWdZVtXT7E', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4', '2014-11-07', 1),
  ('The Matrix', 'A hacker discovers that everyday reality is a simulation and joins a rebellion against the machines that run it.', 'Sci-Fi, Action', 'English', 8.7, 136, 'https://image.tmdb.org/t/p/w500/f89U3ADr1oiB1s9GkdPOEpXUk5H.jpg', 'https://www.youtube.com/watch?v=vKQi3bBA1y8', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4', '1999-03-31', 1),
  ('Parasite', 'A poor family schemes its way into the lives of a wealthy household, with consequences nobody saw coming.', 'Thriller, Drama, Comedy', 'Korean', 8.5, 132, 'https://image.tmdb.org/t/p/w500/7IiTTgloJzvGI1TAYymCfbfl3vT.jpg', 'https://www.youtube.com/watch?v=5xH0HfJHsaY', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4', '2019-05-30', 1),
  ('Avengers: Endgame', 'The remaining Avengers assemble one final time to undo the damage caused by Thanos and restore the universe.', 'Action, Adventure, Sci-Fi', 'English', 8.4, 181, 'https://image.tmdb.org/t/p/w500/or06FN3Dka5tukK1e9sl16pB3iy.jpg', 'https://www.youtube.com/watch?v=TcMBFSGVi1c', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4', '2019-04-26', 1),
  ('Spider-Man: Across the Spider-Verse', 'Miles Morales swings across the multiverse and meets a team of Spider-People, then clashes with them over how to save those he loves.', 'Animation, Action, Adventure', 'English', 8.6, 140, 'https://image.tmdb.org/t/p/w500/8Vt6mWEReuy4Of61Lnj5Xj704m8.jpg', 'https://www.youtube.com/watch?v=shW9i6k8cB0', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4', '2023-06-02', 1),
  ('Dune', 'A gifted young heir is drawn into a war over the desert planet Arrakis, the only source of the universe''s most valuable resource.', 'Sci-Fi, Adventure', 'English', 8.0, 155, 'https://image.tmdb.org/t/p/w500/d5NXSklXo0qyIYkgV94XAgMIckC.jpg', 'https://www.youtube.com/watch?v=n9xhJrPXop4', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4', '2021-10-22', 1),
  ('Oppenheimer', 'The story of J. Robert Oppenheimer and the race to build the first atomic bomb, and the moral weight that followed.', 'Drama, History, Thriller', 'English', 8.3, 180, 'https://image.tmdb.org/t/p/w500/8Gxv8gSFCU0XGDykEGv7zR1n2ua.jpg', 'https://www.youtube.com/watch?v=uYPbbksJxIg', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/WeAreGoingOnBullrun.mp4', '2023-07-21', 1),
  ('Joker', 'A struggling comedian in a decaying Gotham City slowly descends into madness and becomes a symbol of unrest.', 'Crime, Drama, Thriller', 'English', 8.4, 122, 'https://image.tmdb.org/t/p/w500/udDclJoHjfjb8Ekgsd4FDteOkCU.jpg', 'https://www.youtube.com/watch?v=zAGVQLHvwOY', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/VolkswagenGTIReview.mp4', '2019-10-04', 1),
  ('Avatar', 'A paralysed marine is sent to the moon Pandora, where he falls for its people and must choose a side in a looming war.', 'Sci-Fi, Adventure, Fantasy', 'English', 7.9, 162, 'https://image.tmdb.org/t/p/w500/jRXYjXNq0Cs2TcJjLkki24MLp7u.jpg', 'https://www.youtube.com/watch?v=5PSNL1qE6VY', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/SubaruOutbackOnStreetAndDirt.mp4', '2009-12-18', 1),
  ('RRR', 'Two legendary revolutionaries, one a fierce tracker and the other a warrior, forge a friendship while fighting colonial rule in 1920s India.', 'Action, Drama, History', 'Telugu', 7.8, 187, 'https://image.tmdb.org/t/p/w500/nEufeZlyAOLqO2brrs0yeF1lgXO.jpg', 'https://www.youtube.com/watch?v=f_vbAtFSEc0', 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/WhatCarCanYouGetForAGrand.mp4', '2022-03-25', 1)
ON DUPLICATE KEY UPDATE
  poster_url = VALUES(poster_url), trailer_url = VALUES(trailer_url), preview_url = VALUES(preview_url);

-- ---------- 3 theatres (unique key: name) ----------
INSERT INTO theatres (name, city, address) VALUES
  ('Nova Cinemas Downtown',     'Metro City', '12 Central Avenue'),
  ('Orbit Multiplex Riverside', 'Metro City', '88 River Road'),
  ('Starlight Premiere Hills',  'Metro City', '5 Hilltop Plaza')
ON DUPLICATE KEY UPDATE theatres.address = VALUES(address);

-- ---------- 6 screens: 2 per theatre (unique key: theatre_id + name) ----------
INSERT INTO screens (theatre_id, name)
SELECT t.id, s.screen_name
FROM theatres t
CROSS JOIN (SELECT 'Screen 1' AS screen_name UNION ALL SELECT 'Screen 2') s
WHERE 1 = 1
ON DUPLICATE KEY UPDATE screens.name = screens.name;

-- ---------- 480 seats: rows A-H x 10 seats per screen (unique key: screen + row + number) ----------
-- A-C = STANDARD, D-F = PREMIUM, G-H = VIP
INSERT INTO seats (screen_id, row_label, seat_number, seat_type)
SELECT sc.id, r.row_label, n.seat_no,
       CASE WHEN r.row_label <= 'C' THEN 'STANDARD'
            WHEN r.row_label <= 'F' THEN 'PREMIUM'
            ELSE 'VIP' END
FROM screens sc
CROSS JOIN (SELECT 'A' AS row_label UNION ALL SELECT 'B' UNION ALL SELECT 'C' UNION ALL SELECT 'D'
            UNION ALL SELECT 'E' UNION ALL SELECT 'F' UNION ALL SELECT 'G' UNION ALL SELECT 'H') r
CROSS JOIN (SELECT 1 AS seat_no UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
            UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10) n
WHERE 1 = 1
ON DUPLICATE KEY UPDATE seats.seat_type = seats.seat_type;

-- ---------- showtimes: today + next 6 days, 4 slots per screen (unique key: screen + start_time) ----------
INSERT INTO shows (movie_id, screen_id, start_time, base_price)
SELECT m.id, sc.id,
       TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL d.day_offset DAY), sl.slot_time),
       sl.price
FROM (SELECT id, ROW_NUMBER() OVER (ORDER BY id) - 1 AS idx FROM movies WHERE active = 1) m
CROSS JOIN (SELECT COUNT(*) AS cnt FROM movies WHERE active = 1) mc
CROSS JOIN (SELECT id, ROW_NUMBER() OVER (ORDER BY id) - 1 AS idx FROM screens) sc
CROSS JOIN (SELECT 0 AS day_offset UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
            UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6) d
CROSS JOIN (SELECT 0 AS slot_idx, '10:00:00' AS slot_time,  8.50 AS price
            UNION ALL SELECT 1, '13:30:00', 10.00
            UNION ALL SELECT 2, '17:00:00', 12.00
            UNION ALL SELECT 3, '20:30:00', 14.00) sl
WHERE m.idx = MOD(sc.idx * 3 + sl.slot_idx * 5
                  + MOD(TO_DAYS(DATE_ADD(CURDATE(), INTERVAL d.day_offset DAY)), mc.cnt), mc.cnt)
ON DUPLICATE KEY UPDATE shows.id = shows.id;
