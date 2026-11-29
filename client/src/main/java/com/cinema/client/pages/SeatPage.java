package com.cinema.client.pages;

import com.cinema.client.ShellController;
import com.cinema.client.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Interactive seat selection. The seat map is re-polled every 5 seconds, so seats booked by other users
 * become unavailable without leaving the page.
 */
public class SeatPage extends ScrollPane implements Disposable {
    private static final int MAX_SEATS = 8;

    private final long showId;
    private final long movieId;
    private final VBox seatRows = new VBox(8);
    private final Map<Long, ToggleButton> buttons = new HashMap<>();
    private final Map<Long, JsonNode> seatData = new HashMap<>();
    private final Set<Long> selected = new LinkedHashSet<>();

    private final Label title = Ui.label("Loading…", "big-title");
    private final Label subtitle = Ui.label("", "muted");
    private final Label seatsLabel = Ui.label("No seats selected");
    private final Label subtotalLabel = Ui.label("");
    private final Label discountLabel = Ui.label("");
    private final Label totalLabel = Ui.label(Ui.money(0), "price-big");
    private final Label message = Ui.label("", "error-label");
    private final Spinner<Integer> redeem = new Spinner<>();
    private final Button confirm = Ui.button("Confirm booking", "primary-btn", () -> { });
    private final Timeline poll;
    private boolean built;
    private boolean booking;

    public SeatPage(long showId, long movieId) {
        this.showId = showId;
        this.movieId = movieId;

        message.setWrapText(true);
        seatsLabel.setWrapText(true);
        redeem.setEditable(false);
        redeem.setPrefWidth(120);
        redeem.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 0, 0));
        redeem.valueProperty().addListener((o, a, b) -> updateTotals());
        confirm.setMaxWidth(Double.MAX_VALUE);
        confirm.setDisable(true);
        confirm.setOnAction(e -> book());

        // left: screen + seats + legend
        Region screen = new Region();
        screen.getStyleClass().add("screen-bar");
        screen.setMaxWidth(560);
        Label screenText = Ui.label("S C R E E N", "muted");
        seatRows.setAlignment(Pos.CENTER);
        VBox seatArea = new VBox(10, screen, screenText, seatRows, legend());
        seatArea.setAlignment(Pos.CENTER);
        seatArea.setPadding(new Insets(24));
        seatArea.getStyleClass().add("glass");
        HBox.setHgrow(seatArea, Priority.ALWAYS);

        // right: summary
        VBox summary = new VBox(12,
                Ui.label("Your selection", "section-title"), seatsLabel, new Separator(),
                subtotalLabel,
                Ui.row(10, Ui.label("Use points:"), redeem, Ui.label("(max 20% off)", "muted")),
                discountLabel,
                Ui.label("Total", "muted"), totalLabel, message, confirm);
        summary.setPrefWidth(320);
        summary.setMinWidth(320);
        summary.setMaxWidth(320);
        summary.setPadding(new Insets(22));
        summary.getStyleClass().add("glass");

        HBox body = new HBox(24, seatArea, summary);
        body.setAlignment(Pos.TOP_CENTER);

        Button back = Ui.button("← Back to movie", "secondary-btn", () -> ShellController.get().showMovie(movieId));
        VBox content = new VBox(16, back, title, subtitle, body);
        content.setPadding(new Insets(26, 32, 40, 32));
        setContent(content);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);

        refresh();
        poll = new Timeline(new KeyFrame(Duration.seconds(5), e -> {
            if (!booking) refresh();
        }));
        poll.setCycleCount(Animation.INDEFINITE);
        poll.play();
        updateSelection();
    }

    private void refresh() {
        Async.run(() -> ApiClient.get().get("/api/shows/" + showId + "/seats"), this::apply, e -> {
            if (!built) message.setText(Async.message(e));
        });
    }

    private void apply(JsonNode map) {
        JsonNode show = map.path("show");
        title.setText(show.path("movieTitle").asText());
        subtitle.setText(show.path("theatreName").asText() + " · " + show.path("screenName").asText() + " · "
                + LocalDateTime.parse(show.path("startTime").asText()).format(Ui.FULL));
        if (!built) {
            build(map.path("seats"));
            built = true;
            return;
        }
        // live update: lock seats booked by others, release seats that were cancelled
        for (JsonNode s : map.path("seats")) {
            long id = s.path("id").asLong();
            ToggleButton b = buttons.get(id);
            if (b == null) continue;
            boolean booked = s.path("booked").asBoolean();
            if (booked && !b.isDisabled()) {
                if (b.isSelected()) {
                    b.setSelected(false);
                    message.setText("Seat " + s.path("row").asText() + s.path("number").asInt() + " was just taken by someone else.");
                }
                b.setDisable(true);
            } else if (!booked && b.isDisabled()) {
                b.setDisable(false);
            }
        }
    }

    private void build(JsonNode seats) {
        seatRows.getChildren().clear();
        Map<String, List<JsonNode>> rows = new TreeMap<>();
        for (JsonNode s : seats) rows.computeIfAbsent(s.path("row").asText(), k -> new ArrayList<>()).add(s);
        rows.forEach((row, list) -> {
            HBox line = new HBox(6);
            line.setAlignment(Pos.CENTER);
            Label rl = Ui.label(row, "row-label");
            line.getChildren().add(rl);
            for (JsonNode s : list) {
                long id = s.path("id").asLong();
                seatData.put(id, s);
                ToggleButton tb = new ToggleButton(String.valueOf(s.path("number").asInt()));
                tb.getStyleClass().addAll("seat", "seat-" + s.path("type").asText().toLowerCase());
                tb.setDisable(s.path("booked").asBoolean());
                tb.setTooltip(new Tooltip(row + s.path("number").asInt() + " · " + s.path("type").asText()
                        + " · " + Ui.money(s.path("price").asDouble())));
                tb.selectedProperty().addListener((o, was, is) -> {
                    if (is) {
                        if (selected.size() >= MAX_SEATS) {
                            tb.setSelected(false);
                            message.setText("You can select at most " + MAX_SEATS + " seats.");
                            return;
                        }
                        selected.add(id);
                        message.setText("");
                    } else {
                        selected.remove(id);
                    }
                    updateSelection();
                });
                buttons.put(id, tb);
                line.getChildren().add(tb);
                if (s.path("number").asInt() == 5) {
                    Region aisle = new Region();
                    aisle.setMinWidth(24);
                    line.getChildren().add(aisle);
                }
            }
            line.getChildren().add(Ui.label(row, "row-label"));
            seatRows.getChildren().add(line);
        });
    }

    private Region legend() {
        HBox l = new HBox(18,
                legendItem("seat-standard", "Standard ×1.0"), legendItem("seat-premium", "Premium ×1.4"),
                legendItem("seat-vip", "VIP ×1.8"), legendItem(null, "Booked"));
        l.setAlignment(Pos.CENTER);
        l.setPadding(new Insets(14, 0, 0, 0));
        return l;
    }

    private HBox legendItem(String seatClass, String text) {
        Region dot = new Region();
        dot.getStyleClass().add("legend-dot");
        if (seatClass != null) dot.getStyleClass().add(seatClass);
        else dot.setStyle("-fx-background-color: rgba(255,255,255,0.10); -fx-border-color: rgba(255,255,255,0.2);");
        return Ui.row(6, dot, Ui.label(text, "muted"));
    }

    /** Called when the selected seats change: refresh labels and the maximum redeemable points. */
    private void updateSelection() {
        double subtotal = subtotal();
        List<String> labels = new ArrayList<>();
        for (long id : selected) {
            JsonNode s = seatData.get(id);
            labels.add(s.path("row").asText() + s.path("number").asInt());
        }
        seatsLabel.setText(labels.isEmpty() ? "No seats selected" : String.join(", ", labels));
        int max = Math.min(Session.points(), (int) Math.floor(subtotal * 0.20));
        int current = redeem.getValue() == null ? 0 : redeem.getValue();
        redeem.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, Math.max(0, max), Math.min(current, Math.max(0, max))));
        redeem.setDisable(max <= 0);
        confirm.setDisable(selected.isEmpty() || booking);
        updateTotals();
    }

    private void updateTotals() {
        double subtotal = subtotal();
        int points = redeem.getValue() == null ? 0 : redeem.getValue();
        subtotalLabel.setText("Subtotal: " + Ui.money(subtotal) + "  (" + selected.size() + " seat(s))");
        discountLabel.setText(points > 0 ? "Points discount: -" + Ui.money(points) : "");
        totalLabel.setText(Ui.money(Math.max(0, subtotal - points)));
    }

    private double subtotal() {
        double sum = 0;
        for (long id : selected) sum += seatData.get(id).path("price").asDouble();
        return sum;
    }

    private void book() {
        if (selected.isEmpty() || booking) return;
        booking = true;
        confirm.setDisable(true);
        confirm.setText("Booking…");
        message.setText("");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("showId", showId);
        body.put("seatIds", new ArrayList<>(selected));
        body.put("redeemPoints", redeem.getValue() == null ? 0 : redeem.getValue());
        Async.run(() -> ApiClient.get().post("/api/bookings", body), (JsonNode booked) -> {
            ShellController shell = ShellController.get();
            shell.refreshUser();
            shell.showBookings();
            TicketDialog.show(booked);
        }, err -> {
            booking = false;
            confirm.setText("Confirm booking");
            message.setText(Async.message(err));
            refresh(); // show whichever seats were taken
            updateSelection();
        });
    }

    @Override
    public void dispose() {
        poll.stop();
    }
}
