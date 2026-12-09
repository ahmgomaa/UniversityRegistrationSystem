package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import model.User;

public class AccountSettingsController {

    @FXML
    private Label accountInfoLabel;

    @FXML
    private PasswordField oldField;

    @FXML
    private PasswordField newField;

    @FXML
    private PasswordField confirmField;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private JavaFxApp app;
    private User user;

    public void init(AppContext context, JavaFxApp app, User user) {
        this.context = context;
        this.app = app;
        this.user = user;
        UiKit.clearStatus(statusLabel);
        if (accountInfoLabel != null && user != null) {
            accountInfoLabel.setText("Signed in as " + user.getName()
                    + " (" + user.getUserId() + "  |  " + user.getEmail() + ")");
        }
    }

    @FXML
    private void onChange() {
        UiKit.clearStatus(statusLabel);
        String oldPassword = oldField.getText() == null ? "" : oldField.getText().trim();
        String newPassword = newField.getText() == null ? "" : newField.getText().trim();
        String confirmPassword = confirmField.getText() == null ? "" : confirmField.getText().trim();

        if (oldPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            UiKit.showStatus(statusLabel, false,
                    "Enter your current password, new password, and confirmation password.");
            return;
        }
        if (!newPassword.equals(confirmPassword)) {
            UiKit.showStatus(statusLabel, false,
                    "New password and confirmation password do not match.");
            return;
        }
        try {
            context.getUsers().changePassword(user, user, oldPassword, newPassword);
            oldField.clear();
            newField.clear();
            confirmField.clear();
            UiKit.showStatus(statusLabel, true, "Password updated successfully.");
        } catch (IllegalArgumentException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onSignOut() {
        app.signOut();
    }
}
