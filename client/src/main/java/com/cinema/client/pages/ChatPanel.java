package com.cinema.client.pages;

import com.cinema.client.util.ApiClient;
import com.cinema.client.util.Async;
import com.cinema.client.util.Ui;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.*;

import java.util.Map;

/** Side panel for the CineBot assistant (rule-based, answers from live backend data). */
public class ChatPanel extends VBox {
    private final VBox messages = new VBox(10);
    private final ScrollPane scroll = new ScrollPane(messages);
    private final TextField input = new TextField();

    public ChatPanel() {
        setPrefWidth(350);
        setMinWidth(350);
        setMaxWidth(350);
        setSpacing(10);
        setPadding(new Insets(16));
        getStyleClass().add("chat-panel");

        FlowPane chips = new FlowPane(6, 6);
        for (String q : new String[]{"Recommend a movie", "What's showing?", "My points", "Cancellation policy"}) {
            Button chip = new Button(q);
            chip.getStyleClass().add("quick-chip");
            chip.setOnAction(e -> send(q));
            chips.getChildren().add(chip);
        }

        messages.setPadding(new Insets(4));
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        messages.heightProperty().addListener((o, a, b) -> scroll.setVvalue(1.0));

        input.setPromptText("Ask CineBot…");
        HBox.setHgrow(input, Priority.ALWAYS);
        input.setOnAction(e -> sendInput());
        Button sendBtn = Ui.button("Send", "primary-btn", this::sendInput);
        HBox inputRow = new HBox(8, input, sendBtn);

        getChildren().addAll(Ui.label("CineBot", "section-title"),
                Ui.label("Rule-based assistant using live booking data", "muted"), chips, scroll, inputRow);
        bubble("Hi! Ask me for recommendations, showtimes (e.g. \"showtimes for Inception\"), points or cancellations.", false);
    }

    private void sendInput() {
        String text = input.getText() == null ? "" : input.getText().trim();
        if (text.isEmpty()) return;
        input.clear();
        send(text);
    }

    private void send(String text) {
        bubble(text, true);
        Label typing = Ui.label("CineBot is typing…", "muted");
        messages.getChildren().add(typing);
        Async.run(() -> ApiClient.get().post("/api/chat", Map.of("message", text)), (JsonNode r) -> {
            messages.getChildren().remove(typing);
            bubble(r.path("reply").asText("…"), false);
        }, e -> {
            messages.getChildren().remove(typing);
            bubble("Sorry, I could not reach the server: " + Async.message(e), false);
        });
    }

    private void bubble(String text, boolean user) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.setMaxWidth(250);
        VBox b = new VBox(l);
        b.getStyleClass().add(user ? "bubble-user" : "bubble-bot");
        b.setMaxWidth(270);
        HBox row = new HBox(b);
        row.setAlignment(user ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        messages.getChildren().add(row);
        Ui.fadeIn(row);
    }
}
