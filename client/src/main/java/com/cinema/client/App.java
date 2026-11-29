package com.cinema.client;

import com.cinema.client.util.Ui;
import javafx.application.Application;
import javafx.application.HostServices;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class App extends Application {
    private static Stage stage;
    private static HostServices services;

    public static Stage stage() {
        return stage;
    }

    public static HostServices services() {
        return services;
    }

    @Override
    public void start(Stage primary) {
        stage = primary;
        services = getHostServices();
        primary.setTitle("Cinema AI - Smart Movie Booking");
        primary.setMinWidth(1100);
        primary.setMinHeight(720);
        showLogin();
        primary.show();
    }

    public static void showLogin() {
        setRoot("login.fxml");
    }

    public static void showShell() {
        setRoot("shell.fxml");
    }

    private static void setRoot(String fxml) {
        try {
            FXMLLoader loader = new FXMLLoader(App.class.getResource("/fxml/" + fxml));
            Parent root = loader.load();
            Scene scene = stage.getScene();
            if (scene == null) {
                scene = new Scene(root, 1320, 820);
                scene.getStylesheets().add(Ui.CSS);
                stage.setScene(scene);
            } else {
                scene.setRoot(root);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load " + fxml, e);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
