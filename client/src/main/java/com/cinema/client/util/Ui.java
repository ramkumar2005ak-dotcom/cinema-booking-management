package com.cinema.client.util;

import com.cinema.client.App;
import javafx.animation.FadeTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Small UI helpers shared by all screens. */
public final class Ui {
    public static final String CURRENCY = "$";
    public static final String CSS = Ui.class.getResource("/css/styles.css").toExternalForm();
    public static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    public static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", Locale.ENGLISH);

    private static final Map<String, Image> IMAGES = new ConcurrentHashMap<>();

    private Ui() {}

    public static String money(double v) {
        return String.format(Locale.US, "%s%.2f", CURRENCY, v);
    }

    public static Label label(String text, String... styleClasses) {
        Label l = new Label(text);
        l.getStyleClass().addAll(styleClasses);
        return l;
    }

    public static Button button(String text, String styleClass, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add(styleClass);
        b.setOnAction(e -> action.run());
        return b;
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    public static void hoverScale(Node n, double scale) {
        ScaleTransition in = new ScaleTransition(Duration.millis(150), n);
        in.setToX(scale);
        in.setToY(scale);
        ScaleTransition out = new ScaleTransition(Duration.millis(150), n);
        out.setToX(1);
        out.setToY(1);
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_ENTERED, e -> {
            out.stop();
            in.playFromStart();
        });
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_EXITED, e -> {
            in.stop();
            out.playFromStart();
        });
    }

    public static void fadeIn(Node n) {
        n.setOpacity(0);
        n.setTranslateY(14);
        FadeTransition f = new FadeTransition(Duration.millis(320), n);
        f.setToValue(1);
        TranslateTransition t = new TranslateTransition(Duration.millis(320), n);
        t.setToY(0);
        f.play();
        t.play();
    }

    // ---------- dialogs ----------
    private static Alert alert(Alert.AlertType type, String title, String msg) {
        Alert a = new Alert(type, msg, ButtonType.OK);
        a.setTitle(title);
        a.setHeaderText(null);
        a.getDialogPane().getStylesheets().add(CSS);
        return a;
    }

    public static void error(String msg) {
        alert(Alert.AlertType.ERROR, "Something went wrong", msg).showAndWait();
    }

    public static void info(String msg) {
        alert(Alert.AlertType.INFORMATION, "Cinema AI", msg).showAndWait();
    }

    public static boolean confirm(String msg) {
        Alert a = alert(Alert.AlertType.CONFIRMATION, "Please confirm", msg);
        a.getButtonTypes().setAll(ButtonType.YES, ButtonType.NO);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == ButtonType.YES;
    }

    public static void openInBrowser(String url) {
        if (url == null || url.isBlank()) return;
        if (App.services() != null) App.services().showDocument(url);
    }

    // ---------- images ----------
    private static Image cachedImage(String url, double w, double h) {
        return IMAGES.computeIfAbsent(url + "@" + (int) w + "x" + (int) h, k -> new Image(url, w, h, false, true, true));
    }

    /**
     * Poster with a generated gradient fallback: the gradient (with the title) is always underneath and the real
     * image is shown only once it has loaded successfully, so a dead URL never leaves a blank box.
     */
    public static StackPane poster(String url, String title, double w, double h) {
        StackPane box = new StackPane();
        box.setMinSize(w, h);
        box.setPrefSize(w, h);
        box.setMaxSize(w, h);

        double hue = Math.abs(title == null ? 0 : title.hashCode()) % 360;
        Region fallback = new Region();
        fallback.setBackground(new Background(new BackgroundFill(
                new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.hsb(hue, 0.65, 0.55)), new Stop(1, Color.hsb((hue + 70) % 360, 0.75, 0.22))),
                CornerRadii.EMPTY, Insets.EMPTY)));
        Label t = new Label(title == null ? "" : title);
        t.setWrapText(true);
        t.setTextAlignment(TextAlignment.CENTER);
        t.setMaxWidth(w - 24);
        t.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 15px;");
        box.getChildren().addAll(fallback, t);

        if (url != null && !url.isBlank()) {
            try {
                Image img = cachedImage(url, w, h);
                ImageView iv = new ImageView(img);
                iv.setFitWidth(w);
                iv.setFitHeight(h);
                iv.setVisible(false);
                box.getChildren().add(iv);
                Runnable check = () -> {
                    if (!img.isError() && img.getProgress() >= 1.0) {
                        iv.setVisible(true);
                        t.setVisible(false);
                    }
                };
                img.progressProperty().addListener((o, a, b) -> check.run());
                check.run();
            } catch (IllegalArgumentException ignored) {
                // malformed URL -> keep gradient fallback
            }
        }
        Rectangle clip = new Rectangle(w, h);
        clip.setArcWidth(24);
        clip.setArcHeight(24);
        box.setClip(clip);
        return box;
    }

    /** Large blurred backdrop built from a poster (fallback: nothing, the CSS gradient shows through). */
    public static ImageView backdrop(String url) {
        ImageView iv = new ImageView();
        iv.setPreserveRatio(false);
        iv.setOpacity(0.30);
        iv.setEffect(new javafx.scene.effect.GaussianBlur(38));
        if (url != null && !url.isBlank()) {
            try {
                Image img = new Image(url, true);
                img.errorProperty().addListener((o, a, b) -> iv.setImage(null));
                iv.setImage(img);
            } catch (IllegalArgumentException ignored) {
                // keep empty
            }
        }
        return iv;
    }

    public static HBox row(double spacing, Node... nodes) {
        HBox h = new HBox(spacing, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }
}
