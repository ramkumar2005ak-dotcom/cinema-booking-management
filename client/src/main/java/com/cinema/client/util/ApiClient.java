package com.cinema.client.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Thin HTTP client for the Spring Boot REST API. The JavaFX app never talks to MySQL directly. */
public final class ApiClient {
    private static final ApiClient INSTANCE = new ApiClient();

    public static ApiClient get() {
        return INSTANCE;
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String base;
    private volatile String token;

    private ApiClient() {
        String fromProp = System.getProperty("cinema.api");
        String fromEnv = System.getenv("CINEMA_API");
        String url = fromProp != null ? fromProp : fromEnv != null ? fromEnv : "http://localhost:8080";
        this.base = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public String baseUrl() {
        return base;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    public JsonNode get(String path) {
        return send("GET", path, null);
    }

    public JsonNode post(String path, Object body) {
        return send("POST", path, body);
    }

    private JsonNode send(String method, String path, Object body) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/json");
            if (token != null) b.header("Authorization", "Bearer " + token);
            if (body != null) {
                b.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            } else {
                b.method(method, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> res = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            String text = res.body() == null ? "" : res.body();
            JsonNode json = text.isBlank() ? mapper.createObjectNode() : mapper.readTree(text);
            if (res.statusCode() >= 400) {
                String msg = json.path("error").asText("Request failed (HTTP " + res.statusCode() + ")");
                throw new ApiError(res.statusCode(), msg);
            }
            return json;
        } catch (ApiError e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiError(0, "Request interrupted");
        } catch (IOException e) {
            throw new ApiError(0, "Cannot reach the server at " + base + ". Is the backend running?");
        } catch (RuntimeException e) {
            throw new ApiError(0, "Unexpected client error: " + e.getMessage());
        }
    }
}
