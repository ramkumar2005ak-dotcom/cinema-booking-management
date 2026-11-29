package com.cinema.client.pages;

import com.cinema.client.util.ApiClient;
import com.cinema.client.util.Async;
import com.cinema.client.util.Ui;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Admin area: analytics dashboard, movie management and show scheduling. */
public class AdminPage extends VBox {
    // analytics
    private final FlowPane tiles = new FlowPane(16, 16);
    private final VBox charts = new VBox(18);
    private final VBox recent = new VBox(6);
    // movies
    private final TableView<JsonNode> table = new TableView<>();
    // shows
    private final ComboBox<JsonNode> movieBox = new ComboBox<>();
    private final ComboBox<JsonNode> screenBox = new ComboBox<>();

    public AdminPage() {
        setSpacing(14);
        setPadding(new Insets(26, 32, 30, 32));
        TabPane tabs = new TabPane(
                tab("Analytics", analyticsTab()), tab("Movies", moviesTab()), tab("Showtimes", showsTab()));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        getChildren().addAll(Ui.label("Admin dashboard", "page-title"), tabs);
        loadAnalytics();
        loadMovies();
        loadScreens();
    }

    private static Tab tab(String name, Node content) {
        Tab t = new Tab(name, content);
        return t;
    }

    // ================= analytics =================
    private Node analyticsTab() {
        Button refresh = Ui.button("Refresh", "secondary-btn", this::loadAnalytics);
        VBox box = new VBox(18, refresh, tiles, charts, Ui.label("Recent bookings", "section-title"), recent);
        box.setPadding(new Insets(16, 4, 16, 4));
        ScrollPane sp = new ScrollPane(box);
        sp.setFitToWidth(true);
        return sp;
    }

    private void loadAnalytics() {
        Async.run(() -> ApiClient.get().get("/api/admin/analytics"), (JsonNode a) -> {
            tiles.getChildren().setAll(
                    tile("Revenue", Ui.money(a.path("revenue").asDouble())),
                    tile("Confirmed bookings", a.path("confirmedBookings").asText()),
                    tile("Cancelled", a.path("cancelledBookings").asText()),
                    tile("Tickets sold", a.path("ticketsSold").asText()),
                    tile("Customers", a.path("customers").asText()),
                    tile("Active movies", a.path("activeMovies").asText()),
                    tile("Points issued", a.path("pointsIssued").asText()));

            XYChart.Series<String, Number> daily = new XYChart.Series<>();
            for (JsonNode d : a.path("dailyRevenue")) {
                String date = d.path("date").asText();
                daily.getData().add(new XYChart.Data<>(date.length() >= 10 ? date.substring(5) : date, d.path("revenue").asDouble()));
            }
            XYChart.Series<String, Number> top = new XYChart.Series<>();
            for (JsonNode m : a.path("topMovies")) {
                String t = m.path("title").asText();
                top.getData().add(new XYChart.Data<>(t.length() > 16 ? t.substring(0, 15) + "…" : t, m.path("tickets").asInt()));
            }
            charts.getChildren().setAll(
                    chart("Revenue - last 7 days", daily, "Revenue"),
                    chart("Top movies by tickets sold", top, "Tickets"));

            recent.getChildren().clear();
            if (a.path("recentBookings").isEmpty()) {
                recent.getChildren().add(Ui.label("No bookings yet.", "muted"));
            }
            for (JsonNode r : a.path("recentBookings")) {
                recent.getChildren().add(Ui.label(r.path("ref").asText() + "  ·  " + r.path("customer").asText() + "  ·  "
                        + r.path("movie").asText() + "  ·  " + Ui.money(r.path("amount").asDouble()) + "  ·  "
                        + r.path("status").asText()));
            }
        }, e -> Ui.error(Async.message(e)));
    }

    private static VBox tile(String label, String value) {
        VBox t = new VBox(4, Ui.label(label, "muted"), Ui.label(value, "stat-value"));
        t.getStyleClass().add("stat-tile");
        t.setMinWidth(170);
        return t;
    }

    private static Node chart(String title, XYChart.Series<String, Number> series, String yLabel) {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setLabel(yLabel);
        BarChart<String, Number> chart = new BarChart<>(x, y);
        chart.setTitle(title);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setPrefHeight(280);
        chart.getData().add(series);
        return chart;
    }

    // ================= movies =================
    private Node moviesTab() {
        table.setPlaceholder(new Label("No movies"));
        table.getColumns().add(column("Title", "title", 230));
        table.getColumns().add(column("Genre", "genre", 190));
        table.getColumns().add(column("Language", "language", 90));
        table.getColumns().add(column("Rating", "rating", 70));
        TableColumn<JsonNode, String> active = new TableColumn<>("Status");
        active.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().path("active").asBoolean() ? "Active" : "Hidden"));
        active.setPrefWidth(80);
        table.getColumns().add(active);
        VBox.setVgrow(table, Priority.ALWAYS);

        Button toggle = Ui.button("Show / hide selected movie", "secondary-btn", () -> {
            JsonNode sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                Ui.info("Select a movie in the table first.");
                return;
            }
            long id = sel.path("id").asLong();
            Async.run(() -> ApiClient.get().post("/api/admin/movies/" + id + "/toggle", null),
                    (JsonNode r) -> loadMovies(), e -> Ui.error(Async.message(e)));
        });
        VBox left = new VBox(10, table, toggle);
        HBox.setHgrow(left, Priority.ALWAYS);

        HBox box = new HBox(20, left, movieForm());
        box.setPadding(new Insets(16, 4, 4, 4));
        return box;
    }

    private static TableColumn<JsonNode, String> column(String name, String field, double width) {
        TableColumn<JsonNode, String> c = new TableColumn<>(name);
        c.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().path(field).asText()));
        c.setPrefWidth(width);
        return c;
    }

    private Node movieForm() {
        TextField title = new TextField();
        title.setPromptText("Title");
        TextField genre = new TextField();
        genre.setPromptText("Genres, comma separated");
        TextField language = new TextField();
        language.setPromptText("Language");
        TextField rating = new TextField();
        rating.setPromptText("Rating 0-10");
        TextField minutes = new TextField();
        minutes.setPromptText("Duration (minutes)");
        DatePicker release = new DatePicker(LocalDate.now());
        TextField poster = new TextField();
        poster.setPromptText("Poster image URL (https://…)");
        TextField trailer = new TextField();
        trailer.setPromptText("Trailer URL (YouTube)");
        TextField preview = new TextField();
        preview.setPromptText("Preview clip URL (.mp4, optional)");
        TextArea description = new TextArea();
        description.setPromptText("Description");
        description.setPrefRowCount(4);
        description.setWrapText(true);
        Label msg = Ui.label("", "error-label");
        msg.setWrapText(true);

        Button add = Ui.button("Add movie", "primary-btn", () -> {
            try {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("title", title.getText().trim());
                body.put("description", description.getText().trim());
                body.put("genre", genre.getText().trim());
                body.put("language", language.getText().trim());
                body.put("rating", new BigDecimal(rating.getText().trim()));
                body.put("durationMin", Integer.parseInt(minutes.getText().trim()));
                body.put("releaseDate", release.getValue() == null ? null : release.getValue().toString());
                body.put("posterUrl", poster.getText().trim());
                body.put("trailerUrl", trailer.getText().trim());
                body.put("previewUrl", preview.getText().trim());
                msg.setText("");
                Async.run(() -> ApiClient.get().post("/api/admin/movies", body), (JsonNode r) -> {
                    title.clear();
                    genre.clear();
                    description.clear();
                    poster.clear();
                    trailer.clear();
                    preview.clear();
                    msg.setStyle("-fx-text-fill: #4ade80;");
                    msg.setText("Movie added.");
                    loadMovies();
                }, e -> {
                    msg.setStyle("");
                    msg.setText(Async.message(e));
                });
            } catch (NumberFormatException ex) {
                msg.setStyle("");
                msg.setText("Rating and duration must be numbers.");
            }
        });

        VBox form = new VBox(8, Ui.label("Add a movie", "section-title"), title, genre, language, rating, minutes,
                release, poster, trailer, preview, description, msg, add);
        form.setPrefWidth(340);
        form.setMinWidth(340);
        form.setPadding(new Insets(18));
        form.getStyleClass().add("glass");
        ScrollPane sp = new ScrollPane(form);
        sp.setFitToWidth(true);
        sp.setPrefWidth(370);
        sp.setMinWidth(370);
        return sp;
    }

    private void loadMovies() {
        Async.run(() -> ApiClient.get().get("/api/admin/movies"), (JsonNode movies) -> {
            table.setItems(FXCollections.observableArrayList());
            JsonNode selected = null;
            movieBox.getItems().clear();
            for (JsonNode m : movies) {
                table.getItems().add(m);
                if (m.path("active").asBoolean()) movieBox.getItems().add(m);
            }
            if (!movieBox.getItems().isEmpty() && movieBox.getValue() == null) movieBox.setValue(movieBox.getItems().get(0));
        }, e -> Ui.error(Async.message(e)));
    }

    // ================= shows =================
    private Node showsTab() {
        movieBox.setConverter(new StringConverter<>() {
            @Override public String toString(JsonNode n) { return n == null ? "" : n.path("title").asText(); }
            @Override public JsonNode fromString(String s) { return null; }
        });
        screenBox.setConverter(new StringConverter<>() {
            @Override public String toString(JsonNode n) {
                return n == null ? "" : n.path("theatre").asText() + " - " + n.path("name").asText();
            }
            @Override public JsonNode fromString(String s) { return null; }
        });
        movieBox.setPrefWidth(320);
        screenBox.setPrefWidth(320);
        DatePicker date = new DatePicker(LocalDate.now().plusDays(1));
        TextField time = new TextField("20:30");
        TextField price = new TextField("12.00");
        Label msg = Ui.label("", "error-label");
        msg.setWrapText(true);

        Button add = Ui.button("Schedule show", "primary-btn", () -> {
            JsonNode movie = movieBox.getValue();
            JsonNode screen = screenBox.getValue();
            if (movie == null || screen == null || date.getValue() == null) {
                msg.setStyle("");
                msg.setText("Choose a movie, screen and date.");
                return;
            }
            try {
                LocalTime t = LocalTime.parse(time.getText().trim());
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("movieId", movie.path("id").asLong());
                body.put("screenId", screen.path("id").asLong());
                body.put("startTime", date.getValue().atTime(t).toString());
                body.put("basePrice", new BigDecimal(price.getText().trim()));
                Async.run(() -> ApiClient.get().post("/api/admin/shows", body), (JsonNode r) -> {
                    msg.setStyle("-fx-text-fill: #4ade80;");
                    msg.setText("Show scheduled.");
                }, e -> {
                    msg.setStyle("");
                    msg.setText(Async.message(e));
                });
            } catch (DateTimeParseException ex) {
                msg.setStyle("");
                msg.setText("Time must look like 20:30 (24-hour HH:mm).");
            } catch (NumberFormatException ex) {
                msg.setStyle("");
                msg.setText("Price must be a number, e.g. 12.00");
            }
        });

        VBox form = new VBox(10, Ui.label("Schedule a new show", "section-title"),
                Ui.label("Movie", "muted"), movieBox, Ui.label("Screen", "muted"), screenBox,
                Ui.label("Date", "muted"), date, Ui.label("Start time (HH:mm)", "muted"), time,
                Ui.label("Base price (Standard seat)", "muted"), price, msg, add);
        form.setPadding(new Insets(22));
        form.setMaxWidth(380);
        form.getStyleClass().add("glass");
        HBox wrap = new HBox(form);
        wrap.setAlignment(Pos.TOP_LEFT);
        wrap.setPadding(new Insets(16, 4, 4, 4));
        return wrap;
    }

    private void loadScreens() {
        Async.run(() -> ApiClient.get().get("/api/admin/screens"), (JsonNode screens) -> {
            screenBox.getItems().clear();
            for (JsonNode s : screens) screenBox.getItems().add(s);
            if (!screenBox.getItems().isEmpty()) screenBox.setValue(screenBox.getItems().get(0));
        }, e -> Ui.error(Async.message(e)));
    }
}
