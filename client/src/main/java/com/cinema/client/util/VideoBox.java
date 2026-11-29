package com.cinema.client.util;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.scene.shape.Rectangle;

/**
 * Plays a direct MP4 URL. If the clip cannot be loaded or decoded, a gradient placeholder with a message stays
 * visible instead (nothing is faked as "working").
 */
public class VideoBox extends StackPane implements Disposable {
    private MediaPlayer player;

    /**
     * @param ambient true = muted, looping, no controls (hero banner); false = with play/pause and mute buttons
     */
    public VideoBox(String url, double height, boolean ambient) {
        getStyleClass().add("video-box");
        setMinHeight(height);
        setPrefHeight(height);
        setMaxHeight(height);
        setMinWidth(0);

        Label fallback = Ui.label(ambient ? "" : "Loading preview…", "muted");
        getChildren().add(fallback);

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        clip.setArcWidth(26);
        clip.setArcHeight(26);
        setClip(clip);

        if (url == null || url.isBlank()) {
            fallback.setText(ambient ? "" : "No preview clip available");
            return;
        }
        try {
            Media media = new Media(url);
            player = new MediaPlayer(media);
            MediaView view = new MediaView(player);
            view.setPreserveRatio(false);
            view.fitWidthProperty().bind(widthProperty());
            view.fitHeightProperty().bind(heightProperty());
            view.setVisible(false);
            getChildren().add(0, view);

            player.setCycleCount(MediaPlayer.INDEFINITE);
            player.setMute(ambient);
            player.setOnReady(() -> {
                view.setVisible(true);
                fallback.setVisible(false);
            });
            Runnable failed = () -> {
                view.setVisible(false);
                fallback.setVisible(true);
                fallback.setText(ambient ? "" : "Preview clip could not be played on this machine");
            };
            player.setOnError(failed);
            media.setOnError(failed);

            if (ambient) {
                player.setAutoPlay(true);
            } else {
                Button play = Ui.button("Play", "secondary-btn", () -> {
                    if (player.getStatus() == MediaPlayer.Status.PLAYING) player.pause();
                    else player.play();
                });
                Button mute = Ui.button("Sound on/off", "secondary-btn", () -> player.setMute(!player.isMute()));
                Label note = Ui.label("Sample footage used as a preview placeholder", "muted");
                HBox bar = new HBox(10, play, mute, note);
                bar.setAlignment(Pos.CENTER_LEFT);
                bar.getStyleClass().add("video-bar");
                bar.setMaxHeight(HBox.USE_PREF_SIZE);
                StackPane.setAlignment(bar, Pos.BOTTOM_CENTER);
                getChildren().add(bar);
                player.statusProperty().addListener((o, a, b) ->
                        play.setText(b == MediaPlayer.Status.PLAYING ? "Pause" : "Play"));
            }
        } catch (Exception e) {
            fallback.setVisible(true);
            fallback.setText(ambient ? "" : "Preview clip could not be loaded");
        }
    }

    @Override
    public void dispose() {
        if (player != null) {
            try {
                player.stop();
                player.dispose();
            } catch (Exception ignored) {
                // already disposed
            }
            player = null;
        }
    }
}
