package com.cinema.client.pages;

import com.cinema.client.ShellController;
import com.cinema.client.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.ArrayList;

/** Movie details, trailer, preview clip and the list of showtimes grouped by day. */
public class MovieDetailPage extends StackPane implements Disposable {
    private final long movieId;
    private final ScrollPane scroll = new ScrollPane();
    private final VBox showsBox = new VBox(14);
    private VideoBox preview;

    public MovieDetailPage(long movieId) {
        this.movieId = movieId;
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        getChildren().add(scroll);
        VBox loading = new VBox(Ui.label("Loading movie…", "muted"));
        loading.setPadding(new Insets(40));
        scroll.setContent(loading);

        Async.run(() -> ApiClient.get().get("/api/movies/" + movieId), this::build, e -> {
            VBox err = new VBox(12, Ui.label(Async.message(e), "error-label"),
                    Ui.button("Back to movies", "secondary-btn", () -> ShellController.get().showMovies()));
            err.setPadding(new Insets(40));
            scroll.setContent(err);
        });
    }

    private void build(JsonNode m) {
        String title = m.path("title").asText();
        ImageView backdrop = Ui.backdrop(m.path("posterUrl").asText(null));
        backdrop.setManaged(false);
        backdrop.fitWidthProperty().bind(widthProperty());
        backdrop.fitHeightProperty().bind(heightProperty());
        getChildren().add(0, backdrop);

        VBox content = new VBox(22);
        content.setPadding(new Insets(26, 36, 44, 36));

        var back = Ui.button("← Back to movies", "secondary-btn", () -> ShellController.get().showMovies());

        // info column
        Label titleLabel = Ui.label(title, "big-title");
        titleLabel.setWrapText(true);
        String year = m.path("releaseDate").asText("").length() >= 4 ? m.path("releaseDate").asText().substring(0, 4) : "";
        HBox meta = Ui.row(10, Ui.label("★ " + String.format("%.1f", m.path("rating").asDouble()) + " / 10", "rating-badge"),
                Ui.label(m.path("durationMin").asInt() + " min", "muted"),
                Ui.label(m.path("language").asText(), "chip"), Ui.label(year, "muted"));
        FlowPane genres = new FlowPane(8, 8);
        for (String g : m.path("genre").asText().split(",")) genres.getChildren().add(Ui.label(g.trim(), "chip"));
        Label desc = Ui.label(m.path("description").asText());
        desc.setWrapText(true);
        desc.setMaxWidth(680);
        desc.setStyle("-fx-font-size: 15px; -fx-line-spacing: 3;");

        String trailer = m.path("trailerUrl").asText(null);
        HBox actions = Ui.row(12,
                Ui.button("▶ Watch trailer", "primary-btn", () -> TrailerDialog.show(title, trailer)),
                Ui.button("Open on YouTube", "secondary-btn", () -> Ui.openInBrowser(trailer)));
        actions.setPadding(new Insets(8, 0, 0, 0));

        VBox info = new VBox(12, titleLabel, meta, genres, desc, actions);
        HBox.setHgrow(info, Priority.ALWAYS);
        HBox top = new HBox(30, Ui.poster(m.path("posterUrl").asText(null), title, 260, 390), info);
        top.setAlignment(Pos.TOP_LEFT);

        // preview clip
        preview = new VideoBox(m.path("previewUrl").asText(null), 320, false);
        preview.setMaxWidth(820);
        VBox previewSection = new VBox(10, Ui.label("Preview clip", "section-title"), preview);

        showsBox.getChildren().add(Ui.label("Loading showtimes…", "muted"));
        VBox showSection = new VBox(10, Ui.label("Showtimes", "section-title"), showsBox);

        content.getChildren().addAll(back, top, previewSection, showSection);
        scroll.setContent(content);
        loadShows(title);
    }

    private void loadShows(String title) {
        Async.run(() -> ApiClient.get().get("/api/movies/" + movieId + "/shows"), (JsonNode shows) -> {
            showsBox.getChildren().clear();
            if (shows.isEmpty()) {
                showsBox.getChildren().add(Ui.label("No upcoming shows for " + title + " right now.", "muted"));
                return;
            }
            Map<LocalDate, List<JsonNode>> byDay = new TreeMap<>();
            for (JsonNode s : shows) {
                LocalDate d = LocalDateTime.parse(s.path("startTime").asText()).toLocalDate();
                byDay.computeIfAbsent(d, k -> new ArrayList<>()).add(s);
            }
            byDay.forEach((day, list) -> {
                FlowPane row = new FlowPane(12, 12);
                for (JsonNode s : list) row.getChildren().add(showButton(s));
                showsBox.getChildren().addAll(Ui.label(day.format(Ui.DAY), "movie-title"), row);
            });
        }, e -> {
            showsBox.getChildren().clear();
            showsBox.getChildren().add(Ui.label(Async.message(e), "error-label"));
        });
    }

    private javafx.scene.Node showButton(JsonNode s) {
        LocalDateTime t = LocalDateTime.parse(s.path("startTime").asText());
        int left = s.path("totalSeats").asInt() - s.path("bookedSeats").asInt();
        String text = t.format(Ui.TIME) + "   " + s.path("theatreName").asText() + "\n"
                + s.path("screenName").asText() + " · from " + Ui.money(s.path("basePrice").asDouble())
                + " · " + (left > 0 ? left + " seats left" : "Sold out");
        javafx.scene.control.Button b = new javafx.scene.control.Button(text);
        b.getStyleClass().add("show-btn");
        b.setDisable(left <= 0);
        long showId = s.path("id").asLong();
        b.setOnAction(e -> ShellController.get().showSeats(showId, movieId));
        return b;
    }

    @Override
    public void dispose() {
        if (preview != null) preview.dispose();
    }
}
