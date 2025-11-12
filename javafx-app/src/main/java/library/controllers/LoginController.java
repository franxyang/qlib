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

public class LoginController {
    @FXML private Label         headerLabel;
    @FXML private TextField     usernameField;
    @FXML private PasswordField passwordField;

    private String selectedRole;
    private final UserStore userStore = UserStore.getInstance();

    public void setRole(String role) {
        if (role == null || role.isBlank()) {
            role = "student"; // sensible default
        }
        this.selectedRole = role;
        String roleName = switch (role.toLowerCase()) {
            case "student", "staff" -> "Student/Staff";
            case "author" -> "Author";
            case "librarian" -> "Librarian";
            default -> capitalize(role);
        };
        headerLabel.setText(roleName + " Login");
    }

    @FXML
    private void handleBack(ActionEvent event) throws IOException {
        Parent home = FXMLLoader.load(Objects.requireNonNull(getClass().getResource("/fxml/Home.fxml")));
        Main.getPrimaryStage().setScene(new Scene(home, 640, 480));
    }

    @FXML
    private void handleLogin(ActionEvent event) {
        if (selectedRole == null || selectedRole.isBlank()) {
            showAlert(Alert.AlertType.ERROR, "No role selected", "Please choose a role from the home screen before logging in.");
            return;
        }

        String username = usernameField.getText() == null ? "" : usernameField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Missing credentials", "Please enter both username and password.");
            return;
        }

        UserRecord record = userStore.findUser(selectedRole, username)
                .orElse(null);
        if (record == null) {
            showAlert(Alert.AlertType.ERROR, "Unknown account", "No account was found for the provided username and role.");
            return;
        }
        if (!record.getPassword().equals(password)) {
            showAlert(Alert.AlertType.ERROR, "Invalid credentials", "The username or password is incorrect.");
            return;
        }
        if (!record.isActive()) {
            showAlert(Alert.AlertType.WARNING, "Account inactive", "This account has been deactivated. Please contact a librarian for assistance.");
            return;
        }

        // Credentials are valid -> proceed to dashboard
        String fxml;
        switch (selectedRole.toLowerCase()) {
            case "student":   fxml = "/fxml/StudentDashboard.fxml";   break;
            case "author":    fxml = "/fxml/AuthorDashboard.fxml";    break;
            case "librarian": fxml = "/fxml/LibrarianDashboard.fxml"; break;
            default:           fxml = "/fxml/Home.fxml";               break;
        }
        try {
            Parent dash = FXMLLoader.load(getClass().getResource(fxml));
            Main.getPrimaryStage().setScene(new Scene(dash, 1000, 700));
        } catch (IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Unable to open dashboard", "The dashboard screen could not be loaded.");
        }
    }

    /** Navigate to the standalone Register screen while keeping the role. */
    @FXML
    private void handleGoToRegister(ActionEvent event) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/Register.fxml"));
        Parent root = loader.load();
        RegisterController ctrl = loader.getController();
        ctrl.setRole(selectedRole == null ? "student" : selectedRole);
        Main.getPrimaryStage().setScene(new Scene(root, 640, 480));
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
