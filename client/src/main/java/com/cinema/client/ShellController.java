package com.cinema.client;

import com.cinema.client.pages.*;
import com.cinema.client.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.animation.*;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.List;

/** Main window: navigation bar + page host. Pages call the show* methods to navigate. */
public class ShellController {
    private static ShellController instance;

    public static ShellController get() {
        return instance;
    }

    @FXML private StackPane root;
    @FXML private Pane ambient;
    @FXML private BorderPane layout;
    @FXML private StackPane contentHost;
    @FXML private Button navMovies;
    @FXML private Button navBookings;
    @FXML private Button navAdmin;
    @FXML private Button notifBtn;
    @FXML private Button chatBtn;
    @FXML private Label pointsLabel;
    @FXML private Label userLabel;

    private Node currentPage;
    private ChatPanel chatPanel;
    private Timeline poller;

    @FXML
    private void initialize() {
        instance = this;
        userLabel.setText(Session.name() + (Session.isAdmin() ? " (admin)" : ""));
        updatePoints();
        if (Session.isAdmin()) {
            navAdmin.setManaged(true);
            navAdmin.setVisible(true);
        }
        buildAmbient();
        onMovies();
        pollNotifications();
        poller = new Timeline(new KeyFrame(Duration.seconds(20), e -> pollNotifications()));
        poller.setCycleCount(Animation.INDEFINITE);
        poller.play();
    }

    // ---------- navigation ----------
    public void showMovies() {
        setPage(new MoviesPage(), navMovies);
    }

    public void showMovie(long movieId) {
        setPage(new MovieDetailPage(movieId), navMovies);
    }

    public void showSeats(long showId, long movieId) {
        setPage(new SeatPage(showId, movieId), navMovies);
    }

    public void showBookings() {
        setPage(new BookingsPage(), navBookings);
    }

    public void showAdmin() {
        setPage(new AdminPage(), navAdmin);
    }

    private void setPage(Node page, Button active) {
        disposeCurrent();
        currentPage = page;
        contentHost.getChildren().setAll(page);
        Ui.fadeIn(page);
        for (Button b : List.of(navMovies, navBookings, navAdmin)) b.getStyleClass().remove("active");
        if (active != null) active.getStyleClass().add("active");
    }

    private void disposeCurrent() {
        if (currentPage instanceof Disposable d) d.dispose();
        currentPage = null;
    }

    @FXML private void onMovies() { showMovies(); }

    @FXML private void onBookings() { showBookings(); }

    @FXML private void onAdmin() { showAdmin(); }

    @FXML
    private void onChat() {
        if (chatPanel == null) chatPanel = new ChatPanel();
        layout.setRight(layout.getRight() == null ? chatPanel : null);
    }

    @FXML
    private void onLogout() {
        Async.run(() -> ApiClient.get().post("/api/auth/logout", null), r -> finishLogout(), e -> finishLogout());
    }

    private void finishLogout() {
        if (poller != null) poller.stop();
        disposeCurrent();
        ApiClient.get().setToken(null);
        Session.clear();
        instance = null;
        App.showLogin();
    }

    // ---------- header state ----------
    private void updatePoints() {
        pointsLabel.setText("★ " + Session.points() + " pts");
    }

    /** Re-reads the user (loyalty points can change after booking/cancelling). */
    public void refreshUser() {
        Async.run(() -> ApiClient.get().get("/api/auth/me"), (JsonNode u) -> {
            Session.set(u);
            updatePoints();
        }, e -> { });
    }

    private void pollNotifications() {
        Async.run(() -> ApiClient.get().get("/api/notifications"), (JsonNode j) -> {
            int unread = j.path("unread").asInt();
            notifBtn.setText(unread > 0 ? "Notifications (" + unread + ")" : "Notifications");
            if (unread > 0) {
                if (!notifBtn.getStyleClass().contains("badge-count")) notifBtn.getStyleClass().add("badge-count");
            } else {
                notifBtn.getStyleClass().remove("badge-count");
            }
        }, e -> { });
        refreshUser();
    }

    @FXML
    private void onNotifications() {
        Async.run(() -> ApiClient.get().get("/api/notifications"), (JsonNode j) -> {
            Stage st = new Stage();
            st.initOwner(App.stage());
            st.initModality(Modality.APPLICATION_MODAL);
            st.setTitle("Notifications");
            VBox list = new VBox(10);
            list.setPadding(new Insets(18));
            list.getChildren().add(Ui.label("Notifications", "page-title"));
            JsonNode items = j.path("items");
            if (!items.isArray() || items.isEmpty()) {
                list.getChildren().add(Ui.label("You have no notifications yet.", "muted"));
            } else {
                for (JsonNode n : items) {
                    VBox item = new VBox(3);
                    item.getStyleClass().add("glass-soft");
                    item.setPadding(new Insets(10, 14, 10, 14));
                    Label msg = Ui.label((n.path("read").asBoolean() ? "" : "● ") + n.path("message").asText());
                    msg.setWrapText(true);
                    String when = LocalDateTime.parse(n.path("createdAt").asText()).format(Ui.FULL);
                    item.getChildren().addAll(msg, Ui.label(when, "muted"));
                    list.getChildren().add(item);
                }
            }
            ScrollPane sp = new ScrollPane(list);
            sp.setFitToWidth(true);
            StackPane rootPane = new StackPane(sp);
            rootPane.getStyleClass().add("root-bg");
            Scene scene = new Scene(rootPane, 520, 560);
            scene.getStylesheets().add(Ui.CSS);
            st.setScene(scene);
            st.show();
            Async.run(() -> ApiClient.get().post("/api/notifications/read-all", null), r -> pollNotifications(), e -> { });
        }, e -> Ui.error(Async.message(e)));
    }

    // ---------- decorative animated glow ----------
    private void buildAmbient() {
        Circle a = glow(Color.rgb(139, 92, 246, 0.38), 300);
        Circle b = glow(Color.rgb(6, 182, 212, 0.28), 260);
        a.setLayoutX(220);
        a.setLayoutY(240);
        b.layoutXProperty().bind(ambient.widthProperty().subtract(180));
        b.layoutYProperty().bind(ambient.heightProperty().subtract(120));
        ambient.getChildren().addAll(a, b);
        drift(a, 160, 90, 14);
        drift(b, -140, -80, 17);
    }

    private static Circle glow(Color c, double radius) {
        Circle circle = new Circle(radius);
        circle.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, c), new Stop(1, Color.TRANSPARENT)));
        return circle;
    }

    private static void drift(Node n, double dx, double dy, double seconds) {
        TranslateTransition t = new TranslateTransition(Duration.seconds(seconds), n);
        t.setByX(dx);
        t.setByY(dy);
        t.setAutoReverse(true);
        t.setCycleCount(Animation.INDEFINITE);
        t.setInterpolator(Interpolator.EASE_BOTH);
        t.play();
    }
}
