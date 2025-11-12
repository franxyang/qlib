package library.controllers;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import library.Main;
import library.models.UserRecord;
import library.services.UserStore;

import java.io.IOException;
import java.util.Objects;

public class RegisterController {

    @FXML private Label         headerLabel;
    @FXML private TextField     usernameField;
    @FXML private PasswordField passwordField;
    @FXML private TextField     fullNameField;

    private String selectedRole;
    private final UserStore userStore = UserStore.getInstance();

    public void setRole(String role) {
        if (role == null || role.isBlank()) {
            role = "student";
        }
        this.selectedRole = role;
        headerLabel.setText(capitalize(role) + " Register");
    }

    @FXML
    private void handleBack(ActionEvent event) throws IOException {
        Parent home = FXMLLoader.load(Objects.requireNonNull(getClass().getResource("/fxml/Home.fxml")));
        Main.getPrimaryStage().setScene(new Scene(home, 640, 480));
    }

    @FXML
    private void handleGoToLogin(ActionEvent event) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/Login.fxml"));
        Parent root = loader.load();
        LoginController ctrl = loader.getController();
        ctrl.setRole(selectedRole == null ? "student" : selectedRole);
        Main.getPrimaryStage().setScene(new Scene(root, 640, 480));
    }

    @FXML
    private void handleRegister(ActionEvent event) {
        if (selectedRole == null || selectedRole.isBlank()) {
            showAlert(Alert.AlertType.ERROR, "No role selected", "Please choose a role from the home screen before registering.");
            return;
        }

        String username = usernameField.getText() == null ? "" : usernameField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();
        String fullName = fullNameField.getText() == null ? "" : fullNameField.getText().trim();

        if (username.isEmpty() || password.isEmpty() || fullName.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Missing information", "Please fill in username, password and full name.");
            return;
        }

        try {
            UserRecord record = new UserRecord(username, password, fullName, selectedRole);
            userStore.registerUser(record);
            showAlert(Alert.AlertType.INFORMATION, "Registration successful",
                    "Your account has been created and activated.");
            clearForm();
        } catch (IllegalStateException e) {
            showAlert(Alert.AlertType.ERROR, "Duplicate account",
                    "An account with this username already exists for the selected role.");
        } catch (IllegalArgumentException e) {
            showAlert(Alert.AlertType.ERROR, "Invalid data", e.getMessage());
        }
    }

    private void clearForm() {
        usernameField.clear();
        passwordField.clear();
        fullNameField.clear();
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return s.substring(0,1).toUpperCase() + s.substring(1);
    }
}
