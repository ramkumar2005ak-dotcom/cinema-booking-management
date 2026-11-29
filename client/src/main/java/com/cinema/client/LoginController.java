package com.cinema.client;

import com.cinema.client.util.ApiClient;
import com.cinema.client.util.Async;
import com.cinema.client.util.Session;
import com.cinema.client.util.Ui;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;

public class LoginController {
    private static final String BACKGROUND = "https://image.tmdb.org/t/p/w500/ljsZTbVsrQSqZgWeep2B1QiDKuh.jpg";

    @FXML private StackPane root;
    @FXML private ImageView bgImage;
    @FXML private VBox card;
    @FXML private Label modeTitle;
    @FXML private Label errorLabel;
    @FXML private TextField nameField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private Button submitBtn;
    @FXML private Hyperlink toggleLink;

    private boolean registerMode;

    @FXML
    private void initialize() {
        bgImage.setManaged(false);
        bgImage.fitWidthProperty().bind(root.widthProperty());
        bgImage.fitHeightProperty().bind(root.heightProperty());
        bgImage.setEffect(new GaussianBlur(28));
        try {
            Image img = new Image(BACKGROUND, true);
            img.errorProperty().addListener((o, a, b) -> bgImage.setImage(null)); // CSS gradient remains
            bgImage.setImage(img);
        } catch (IllegalArgumentException ignored) {
            // gradient background only
        }
        Ui.fadeIn(card);
    }

    @FXML
    private void onToggle() {
        registerMode = !registerMode;
        nameField.setManaged(registerMode);
        nameField.setVisible(registerMode);
        modeTitle.setText(registerMode ? "Create your account" : "Welcome back");
        submitBtn.setText(registerMode ? "Create account" : "Sign in");
        toggleLink.setText(registerMode ? "Already registered? Sign in" : "New here? Create an account");
        showError(null);
    }

    @FXML
    private void onSubmit() {
        String email = emailField.getText() == null ? "" : emailField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();
        String name = nameField.getText() == null ? "" : nameField.getText().trim();
        if (email.isEmpty() || password.isEmpty() || (registerMode && name.isEmpty())) {
            showError("Please fill in all fields.");
            return;
        }
        if (registerMode && password.length() < 8) {
            showError("Password must be at least 8 characters.");
            return;
        }
        showError(null);
        submitBtn.setDisable(true);
        String idle = submitBtn.getText();
        submitBtn.setText("Please wait…");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email);
        body.put("password", password);
        if (registerMode) body.put("fullName", name);
        String path = registerMode ? "/api/auth/register" : "/api/auth/login";

        Async.run(() -> ApiClient.get().post(path, body), (JsonNode res) -> {
            ApiClient.get().setToken(res.path("token").asText());
            Session.set(res.path("user"));
            App.showShell();
        }, err -> {
            submitBtn.setDisable(false);
            submitBtn.setText(idle);
            showError(Async.message(err));
        });
    }

    private void showError(String msg) {
        boolean show = msg != null;
        errorLabel.setText(show ? msg : "");
        errorLabel.setVisible(show);
        errorLabel.setManaged(show);
    }
}
