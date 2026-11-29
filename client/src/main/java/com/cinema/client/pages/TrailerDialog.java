package com.cinema.client.pages;

import com.cinema.client.App;
import com.cinema.client.util.Ui;
import javafx.concurrent.Worker;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Modality;
import javafx.stage.Stage;

/** Plays a YouTube trailer in an embedded WebView, with an always-available "open in browser" fallback. */
public final class TrailerDialog {
    private TrailerDialog() {}

    public static void show(String title, String url) {
        if (url == null || url.isBlank()) {
            Ui.info("No trailer link is available for this movie.");
            return;
        }
        Stage st = new Stage();
        st.initOwner(App.stage());
        st.initModality(Modality.APPLICATION_MODAL);
        st.setTitle(title + " - Trailer");

        WebView web = new WebView();
        WebEngine engine = web.getEngine();
        engine.setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                + "Chrome/124.0 Safari/537.36");
        Label status = Ui.label("If the player shows an error, your system's embedded browser may block YouTube - "
                + "use \"Open in browser\".", "muted");
        status.setWrapText(true);
        engine.getLoadWorker().stateProperty().addListener((o, a, b) -> {
            if (b == Worker.State.FAILED) status.setText("The trailer could not be loaded here. Use \"Open in browser\".");
        });
        engine.load(embedUrl(url));

        HBox bar = new HBox(14, Ui.button("Open in browser", "primary-btn", () -> Ui.openInBrowser(url)), status);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12, 16, 12, 16));
        HBox.setHgrow(status, javafx.scene.layout.Priority.ALWAYS);
        bar.getStyleClass().add("nav-bar");

        BorderPane root = new BorderPane(web);
        root.setBottom(bar);
        root.getStyleClass().add("root-bg");
        Scene scene = new Scene(root, 960, 620);
        scene.getStylesheets().add(Ui.CSS);
        st.setScene(scene);
        st.setOnHidden(e -> engine.load(null)); // stop playback
        st.show();
    }

    static String embedUrl(String url) {
        String id = null;
        int v = url.indexOf("v=");
        if (url.contains("youtube.com/watch") && v >= 0) {
            id = url.substring(v + 2);
            int amp = id.indexOf('&');
            if (amp >= 0) id = id.substring(0, amp);
        } else if (url.contains("youtu.be/")) {
            id = url.substring(url.indexOf("youtu.be/") + 9);
            int q = id.indexOf('?');
            if (q >= 0) id = id.substring(0, q);
        }
        return id == null || id.isBlank() ? url : "https://www.youtube.com/embed/" + id + "?autoplay=1&rel=0";
    }
}
