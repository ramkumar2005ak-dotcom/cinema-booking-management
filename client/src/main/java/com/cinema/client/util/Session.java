package com.cinema.client.util;

import com.fasterxml.jackson.databind.JsonNode;

/** Holds the logged-in user (as returned by the backend). */
public final class Session {
    private static JsonNode user;

    private Session() {}

    public static void set(JsonNode u) {
        user = u;
    }

    public static void clear() {
        user = null;
    }

    public static JsonNode user() {
        return user;
    }

    public static boolean isAdmin() {
        return user != null && "ADMIN".equals(user.path("role").asText());
    }

    public static int points() {
        return user == null ? 0 : user.path("loyaltyPoints").asInt(0);
    }

    public static String name() {
        return user == null ? "" : user.path("fullName").asText("");
    }
}
