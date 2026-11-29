package com.cinema.booking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BookingApplication {
    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true"); // QR rendering on a server
        SpringApplication.run(BookingApplication.class, args);
    }
}
