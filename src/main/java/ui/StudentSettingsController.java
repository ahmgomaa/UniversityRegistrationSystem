package ui;

import data.DataAccessException;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import model.Student;

public class StudentSettingsController {

    @FXML
    private PasswordField oldField;

    @FXML
    private PasswordField newField;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private JavaFxApp app;
    private Student student;

    public void init(AppContext context, JavaFxApp app, Student student) {
        this.context = context;
        this.app = app;
        this.student = student;
        UiKit.clearStatus(statusLabel);
    }

    @FXML
    private void onChange() {
        String oldPassword = oldField.getText() == null ? "" : oldField.getText().trim();
        String newPassword = newField.getText() == null ? "" : newField.getText().trim();
        if (oldPassword.isEmpty() || newPassword.isEmpty()) {
            UiKit.showStatus(statusLabel, false,
                    "Enter both your current password and a new 4-digit password.");
            return;
        }
        boolean changedInMemory = false;
        try {
            student.changePassword(oldPassword, newPassword);
            changedInMemory = true;
            context.getStudents().save(student);
            if (SaveCheck.passwordSaved(student.getUserId(),
                    student.getPasswordHash())) {
                oldField.clear();
                newField.clear();
                UiKit.showStatus(statusLabel, true, "Password updated successfully.");
            } else {
                revertPasswordQuietly(newPassword, oldPassword);
                UiKit.showStatus(statusLabel, false,
                        "The password change could not be verified in the database. Please try again.");
            }
        } catch (IllegalArgumentException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (DataAccessException ex) {
            if (changedInMemory) {
                revertPasswordQuietly(newPassword, oldPassword);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            if (changedInMemory) {
                revertPasswordQuietly(newPassword, oldPassword);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void revertPasswordQuietly(String currentInMemory, String restoreOld) {
        try {
            student.changePassword(currentInMemory, restoreOld);
        } catch (Exception ignored) {
        }
    }

    @FXML
    private void onSignOut() {
        app.signOut();
    }
}
