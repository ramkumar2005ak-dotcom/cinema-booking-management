package com.cinema.client.pages;

import com.cinema.client.ShellController;
import com.cinema.client.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Booking history with ticket view and cancellation. */
public class BookingsPage extends ScrollPane {
    private final VBox list = new VBox(14);
    private final Label status = Ui.label("Loading your bookings…", "muted");

    public BookingsPage() {
        VBox content = new VBox(16, Ui.label("My bookings", "page-title"), status, list);
        content.setPadding(new Insets(26, 32, 40, 32));
        setContent(content);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        load();
    }

    private void load() {
        Async.run(() -> ApiClient.get().get("/api/bookings"), (JsonNode bookings) -> {
            list.getChildren().clear();
            status.setText(bookings.isEmpty() ? "You have no bookings yet - pick a movie and book your first seats!" : "");
            for (JsonNode b : bookings) list.getChildren().add(card(b));
        }, e -> status.setText(Async.message(e)));
    }

    private HBox card(JsonNode b) {
        long id = b.path("id").asLong();
        boolean confirmed = "CONFIRMED".equals(b.path("status").asText());
        LocalDateTime when = LocalDateTime.parse(b.path("showTime").asText());
        List<String> seats = new ArrayList<>();
        b.path("seats").forEach(s -> seats.add(s.asText()));

        Label title = Ui.label(b.path("movieTitle").asText(), "section-title");
        title.setWrapText(true);
        VBox info = new VBox(6, title,
                Ui.label(when.format(Ui.FULL) + "  ·  " + b.path("theatreName").asText() + ", " + b.path("screenName").asText()),
                Ui.label("Seats: " + String.join(", ", seats) + "   ·   Ref " + b.path("bookingRef").asText(), "muted"),
                Ui.label("Total " + Ui.money(b.path("totalAmount").asDouble())
                        + (b.path("pointsEarned").asInt() > 0 && confirmed ? "   ·   +" + b.path("pointsEarned").asInt() + " pts" : ""), "muted"));
        HBox.setHgrow(info, Priority.ALWAYS);

        Label badge = Ui.label(confirmed ? "CONFIRMED" : "CANCELLED", confirmed ? "status-confirmed" : "status-cancelled");
        VBox actions = new VBox(10, badge);
        actions.setAlignment(Pos.CENTER_RIGHT);
        if (confirmed) {
            Button view = Ui.button("View ticket", "primary-btn", () -> Async.run(
                    () -> ApiClient.get().get("/api/bookings/" + id), TicketDialog::show, e -> Ui.error(Async.message(e))));
            actions.getChildren().add(view);
            if (when.isAfter(LocalDateTime.now())) {
                Button cancel = Ui.button("Cancel booking", "danger-btn", () -> cancel(id, b.path("bookingRef").asText()));
                actions.getChildren().add(cancel);
            }
        }

        HBox card = new HBox(18, Ui.poster(b.path("posterUrl").asText(null), b.path("movieTitle").asText(), 90, 135), info, actions);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(14));
        card.getStyleClass().add("glass");
        return card;
    }

    private void cancel(long id, String ref) {
        if (!Ui.confirm("Cancel booking " + ref + "? Your seats will be released.")) return;
        Async.run(() -> ApiClient.get().post("/api/bookings/" + id + "/cancel", null), (JsonNode r) -> {
            ShellController.get().refreshUser();
            load();
        }, e -> Ui.error(Async.message(e)));
    }
}
