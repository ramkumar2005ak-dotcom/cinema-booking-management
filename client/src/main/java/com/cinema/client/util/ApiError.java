package com.cinema.client.util;

/** Error returned by the backend (or a connection problem when status == 0). */
public class ApiError extends RuntimeException {
    private final int status;

    public ApiError(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
