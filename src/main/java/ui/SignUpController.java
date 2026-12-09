package ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import model.AcademicStaff;
import model.Department;
import model.Program;
import model.User;
import model.enums.StaffRole;

import java.time.LocalDate;
import java.util.ArrayList;

public class SignUpController {

    private static final String TYPE_STUDENT = "Student";
    private static final String TYPE_INSTRUCTOR = "Instructor";
    private static final String TYPE_STAFF = "Academic Staff";

    @FXML
    private ComboBox<String> userTypeBox;

    @FXML
    private TextField userIdField;

    @FXML
    private TextField nameField;

    @FXML
    private TextField phoneField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private PasswordField confirmPasswordField;

    @FXML
    private VBox studentFields;

    @FXML
    private TextField admissionYearField;

    @FXML
    private ComboBox<Program> programBox;

    @FXML
    private ComboBox<AcademicStaff> advisorBox;

    @FXML
    private VBox departmentFields;

    @FXML
    private ComboBox<Department> departmentBox;

    @FXML
    private VBox staffRoleFields;

    @FXML
    private CheckBox advisorRoleCheck;

    @FXML
    private CheckBox registrarRoleCheck;

    @FXML
    private Button signUpButton;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private JavaFxApp app;

    public void init(AppContext context, JavaFxApp app) {
        this.context = context;
        this.app = app;
        UiKit.clearStatus(statusLabel);

        userTypeBox.setItems(FXCollections.observableArrayList(
                TYPE_STUDENT, TYPE_INSTRUCTOR, TYPE_STAFF));
        userTypeBox.setValue(TYPE_STUDENT);
        admissionYearField.setText(String.valueOf(LocalDate.now().getYear()));

        try {
            programBox.setItems(FXCollections.observableArrayList(
                    context.getPrograms().findAll()));
            if (!programBox.getItems().isEmpty()) {
                programBox.setValue(programBox.getItems().get(0));
            }

            departmentBox.setItems(FXCollections.observableArrayList(
                    context.getDepartments().findAll()));
            if (!departmentBox.getItems().isEmpty()) {
                departmentBox.setValue(departmentBox.getItems().get(0));
            }

            ArrayList<AcademicStaff> advisors = new ArrayList<AcademicStaff>();
            for (AcademicStaff member : context.getStaff().findAll()) {
                if (member.hasRole(StaffRole.ADVISOR)) {
                    advisors.add(member);
                }
            }
            advisorBox.setItems(FXCollections.observableArrayList(advisors));
            updateTypeSections();
        } catch (Exception ex) {
            signUpButton.setDisable(true);
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onUserTypeChanged() {
        UiKit.clearStatus(statusLabel);
        try {
            updateTypeSections();
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onClearAdvisor() {
        advisorBox.setValue(null);
    }

    private void updateTypeSections() {
        String type = userTypeBox.getValue();
        boolean isStudent = TYPE_STUDENT.equals(type);
        boolean isInstructor = TYPE_INSTRUCTOR.equals(type);
        boolean isStaff = TYPE_STAFF.equals(type);

        setVisible(studentFields, isStudent);
        setVisible(departmentFields, isInstructor || isStaff);
        setVisible(staffRoleFields, isStaff);

        if (isStudent) {
            userIdField.setText(context.getUsers().nextStudentId());
        } else if (isInstructor) {
            userIdField.setText(context.getUsers().nextInstructorId());
        } else if (isStaff) {
            userIdField.setText(context.getUsers().nextStaffId());
        }
    }

    private static void setVisible(VBox box, boolean visible) {
        box.setVisible(visible);
        box.setManaged(visible);
    }

    @FXML
    private void onSignUp() {
        UiKit.clearStatus(statusLabel);
        String type = userTypeBox.getValue();
        String userId = safeTrim(userIdField.getText());
        String name = safeTrim(nameField.getText());
        String phone = safeTrim(phoneField.getText());
        String password = safeTrim(passwordField.getText());
        String confirm = safeTrim(confirmPasswordField.getText());

        if (name.isEmpty()) {
            UiKit.showStatus(statusLabel, false, "Full name must not be empty.");
            return;
        }
        if (phone.isEmpty()) {
            UiKit.showStatus(statusLabel, false, "Phone number must not be empty (7-15 digits).");
            return;
        }
        if (password.isEmpty() || confirm.isEmpty()) {
            UiKit.showStatus(statusLabel, false, "Enter and confirm your 4-digit password.");
            return;
        }

        try {
            User created;
            if (TYPE_STUDENT.equals(type)) {
                String yearText = safeTrim(admissionYearField.getText());
                int admissionYear;
                try {
                    admissionYear = Integer.parseInt(yearText);
                } catch (NumberFormatException ex) {
                    UiKit.showStatus(statusLabel, false, "Admission year must be a valid 4-digit year.");
                    return;
                }
                Program program = programBox.getValue();
                if (program == null) {
                    UiKit.showStatus(statusLabel, false, "Select an academic program first.");
                    return;
                }
                AcademicStaff advisor = advisorBox.getValue();
                created = context.getUsers().signUpStudent(
                        userId, name, phone, password, confirm,
                        admissionYear, program, advisor);
            } else if (TYPE_INSTRUCTOR.equals(type)) {
                Department department = departmentBox.getValue();
                if (department == null) {
                    UiKit.showStatus(statusLabel, false, "Select a department first.");
                    return;
                }
                created = context.getUsers().signUpInstructor(
                        userId, name, phone, password, confirm, department);
            } else {
                Department department = departmentBox.getValue();
                if (department == null) {
                    UiKit.showStatus(statusLabel, false, "Select a department first.");
                    return;
                }
                ArrayList<StaffRole> roles = new ArrayList<StaffRole>();
                if (advisorRoleCheck.isSelected()) {
                    roles.add(StaffRole.ADVISOR);
                }
                if (registrarRoleCheck.isSelected()) {
                    roles.add(StaffRole.REGISTRAR);
                }
                created = context.getUsers().signUpStaff(
                        userId, name, phone, password, confirm, department, roles);
            }

            app.signedIn(created);
        } catch (IllegalArgumentException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onBack() {
        app.showLogin();
    }

    private static String safeTrim(String text) {
        return text == null ? "" : text.trim();
    }
}
