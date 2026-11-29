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
