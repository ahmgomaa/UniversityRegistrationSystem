package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import model.User;

public class LoginController {

    @FXML
    private TextField idField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private Label errorLabel;

    @FXML
    private Button signInButton;

    private AppContext context;
    private JavaFxApp app;

    public void init(AppContext context, JavaFxApp app) {
        this.context = context;
        this.app = app;
        UiKit.clearStatus(errorLabel);
    }

    public void showError(String message) {
        UiKit.showStatus(errorLabel, false, message);
    }

    @FXML
    private void onSignIn() {
        UiKit.clearStatus(errorLabel);
        String id = idField.getText() == null ? "" : idField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText().trim();
        if (id.isEmpty() || password.isEmpty()) {
            UiKit.showStatus(errorLabel, false, "Enter your user ID and 4-digit password.");
            return;
        }
        try {
            this.context = app.ensureContext();
            User user = context.getUsers().findUserByIdIgnoreCase(id);
            if (user == null || !user.verifyPassword(password)) {
                if (!password.matches("\\d{4}")) {
                    UiKit.showStatus(errorLabel, false,
                            "Invalid user ID or password. Passwords must be 4 digits.");
                } else {
                    UiKit.showStatus(errorLabel, false, "Invalid user ID or password.");
                }
                return;
            }
            app.signedIn(user);
        } catch (Exception ex) {
            UiKit.showStatus(errorLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onSignUp() {
        UiKit.clearStatus(errorLabel);
        try {
            this.context = app.ensureContext();
            app.showSignUp();
        } catch (Exception ex) {
            UiKit.showStatus(errorLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onBrowse() {
        UiKit.clearStatus(errorLabel);
        try {
            this.context = app.ensureContext();
            app.showBrowse();
        } catch (Exception ex) {
            UiKit.showStatus(errorLabel, false, UiKit.friendlyError(ex));
        }
    }
}
