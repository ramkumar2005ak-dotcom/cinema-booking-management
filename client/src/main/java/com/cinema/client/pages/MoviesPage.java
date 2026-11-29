package com.cinema.client.pages;

import com.cinema.client.ShellController;
import com.cinema.client.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/** Home page: hero video, search + filters, AI recommendations and the movie grid. */
public class MoviesPage extends ScrollPane implements Disposable {
    private static final String HERO_CLIP = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4";
    private static final String ALL_GENRES = "All genres";
    private static final String ALL_LANGUAGES = "All languages";

    private final FlowPane grid = new FlowPane(22, 22);
    private final FlowPane recoGrid = new FlowPane(18, 18);
    private final VBox recoSection = new VBox(12);
    private final TextField search = new TextField();
    private final ComboBox<String> genreBox = new ComboBox<>();
    private final ComboBox<String> languageBox = new ComboBox<>();
    private final Label status = Ui.label("", "muted");
    private final PauseTransition debounce = new PauseTransition(Duration.millis(300));
    private final VideoBox heroVideo = new VideoBox(HERO_CLIP, 250, true);
    private boolean loadingFilters;
    private long requestSeq;

    public MoviesPage() {
        VBox content = new VBox(24);
        content.setPadding(new Insets(26, 32, 40, 32));

        recoSection.getChildren().addAll(Ui.label("Recommended for you", "section-title"), recoGrid);
        recoSection.setVisible(false);
        recoSection.setManaged(false);

        content.getChildren().addAll(hero(), filterBar(), recoSection,
                Ui.label("Now showing", "section-title"), status, grid);
        setContent(content);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);

        debounce.setOnFinished(e -> loadMovies());
        search.textProperty().addListener((o, a, b) -> debounce.playFromStart());
        genreBox.valueProperty().addListener((o, a, b) -> {
            if (!loadingFilters) loadMovies();
        });
        languageBox.valueProperty().addListener((o, a, b) -> {
            if (!loadingFilters) loadMovies();
        });

        loadFilters();
        loadMovies();
        loadRecommendations();
    }

    private Node hero() {
        StackPane hero = new StackPane();
        hero.setMinHeight(250);
        hero.setPrefHeight(250);
        hero.setMaxHeight(250);
        Region overlay = new Region();
        overlay.getStyleClass().add("hero-overlay");
        VBox text = new VBox(8,
                Ui.label("Your next movie night, reimagined", "hero-title"),
                Ui.label("Pick a film, choose seats on a live seat map and get a QR ticket in seconds.", "hero-sub"));
        text.setAlignment(Pos.CENTER_LEFT);
        text.setPadding(new Insets(0, 0, 0, 38));
        text.setMaxWidth(760);
        StackPane.setAlignment(text, Pos.CENTER_LEFT);
        hero.getChildren().addAll(heroVideo, overlay, text);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(hero.widthProperty());
        clip.heightProperty().bind(hero.heightProperty());
        clip.setArcWidth(30);
        clip.setArcHeight(30);
        hero.setClip(clip);
        return hero;
    }

    private Node filterBar() {
        search.setPromptText("Search by title, genre or keyword…");
        search.setPrefWidth(380);
        HBox.setHgrow(search, Priority.ALWAYS);
        genreBox.getItems().add(ALL_GENRES);
        genreBox.setValue(ALL_GENRES);
        languageBox.getItems().add(ALL_LANGUAGES);
        languageBox.setValue(ALL_LANGUAGES);
        genreBox.setPrefWidth(180);
        languageBox.setPrefWidth(180);
        javafx.scene.control.Button clear = Ui.button("Clear", "secondary-btn", () -> {
            search.clear();
            genreBox.setValue(ALL_GENRES);
            languageBox.setValue(ALL_LANGUAGES);
        });
        HBox bar = new HBox(12, search, genreBox, languageBox, clear);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("glass");
        bar.setPadding(new Insets(14, 18, 14, 18));
        return bar;
    }

    private void loadFilters() {
        Async.run(() -> ApiClient.get().get("/api/movies/filters"), (JsonNode j) -> {
            loadingFilters = true;
            String g = genreBox.getValue();
            String l = languageBox.getValue();
            genreBox.getItems().setAll(ALL_GENRES);
            j.path("genres").forEach(x -> genreBox.getItems().add(x.asText()));
            languageBox.getItems().setAll(ALL_LANGUAGES);
            j.path("languages").forEach(x -> languageBox.getItems().add(x.asText()));
            genreBox.setValue(genreBox.getItems().contains(g) ? g : ALL_GENRES);
            languageBox.setValue(languageBox.getItems().contains(l) ? l : ALL_LANGUAGES);
            loadingFilters = false;
        }, e -> status.setText(Async.message(e)));
    }

    private void loadMovies() {
        long seq = ++requestSeq;
        String genre = ALL_GENRES.equals(genreBox.getValue()) ? "" : genreBox.getValue();
        String language = ALL_LANGUAGES.equals(languageBox.getValue()) ? "" : languageBox.getValue();
        String path = "/api/movies?q=" + ApiClient.enc(search.getText()) + "&genre=" + ApiClient.enc(genre)
                + "&language=" + ApiClient.enc(language);
        status.setText("Loading movies…");
        Async.run(() -> ApiClient.get().get(path), (JsonNode movies) -> {
            if (seq != requestSeq) return; // a newer search is in flight
            grid.getChildren().clear();
            for (JsonNode m : movies) grid.getChildren().add(card(m, null));
            status.setText(movies.isEmpty() ? "No movies match your search." : movies.size() + " movie(s)");
        }, e -> status.setText(Async.message(e)));
    }

    private void loadRecommendations() {
        Async.run(() -> ApiClient.get().get("/api/movies/recommendations"), (JsonNode recs) -> {
            recoGrid.getChildren().clear();
            for (JsonNode r : recs) recoGrid.getChildren().add(card(r.path("movie"), r.path("reason").asText()));
            boolean any = recs.size() > 0;
            recoSection.setVisible(any);
            recoSection.setManaged(any);
        }, e -> { });
    }

    /** A clickable poster card. {@code reason} is shown for recommendations (may be null). */
    static Node card(JsonNode m, String reason) {
        VBox c = new VBox(7);
        c.getStyleClass().add("movie-card");
        c.setPrefWidth(200);
        c.setMaxWidth(200);
        String title = m.path("title").asText();
        Label t = Ui.label(title, "movie-title");
        t.setWrapText(true);
        t.setMaxWidth(180);
        String genre = m.path("genre").asText().split(",")[0].trim();
        Label meta = Ui.label(genre + " • " + m.path("language").asText(), "muted");
        HBox badges = Ui.row(8, Ui.label("★ " + String.format("%.1f", m.path("rating").asDouble()), "rating-badge"),
                Ui.label(m.path("durationMin").asInt() + " min", "muted"));
        c.getChildren().addAll(Ui.poster(m.path("posterUrl").asText(null), title, 180, 270), t, meta, badges);
        if (reason != null && !reason.isBlank()) {
            Label r = Ui.label(reason, "reason-label");
            r.setWrapText(true);
            r.setMaxWidth(180);
            c.getChildren().add(r);
        }
        long id = m.path("id").asLong();
        c.setOnMouseClicked(e -> ShellController.get().showMovie(id));
        Ui.hoverScale(c, 1.05);
        return c;
    }

    @Override
    public void dispose() {
        debounce.stop();
        heroVideo.dispose();
    }
}
