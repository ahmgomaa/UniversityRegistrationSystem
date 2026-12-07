package ui;

import data.DataAccessException;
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
import model.exceptions.UnauthorizedActionException;

import java.time.LocalDate;
import java.util.ArrayList;

public class StaffRegisterUserController {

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
    private Button createButton;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private AcademicStaff staff;

    public void init(AppContext context, AcademicStaff staff) {
        this.context = context;
        this.staff = staff;

        userTypeBox.setItems(FXCollections.observableArrayList(
                TYPE_STUDENT, TYPE_INSTRUCTOR, TYPE_STAFF));
        userTypeBox.setValue(TYPE_STUDENT);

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

        refreshAdvisorChoices();
        admissionYearField.setText(String.valueOf(LocalDate.now().getYear()));
        updateTypeSections();

        if (staff == null || !staff.hasRole(StaffRole.REGISTRAR)) {
            createButton.setDisable(true);
            UiKit.showStatus(statusLabel, false, "Only a REGISTRAR can register new users.");
        }
    }

    private void refreshAdvisorChoices() {
        ArrayList<AcademicStaff> advisors = new ArrayList<>();
        for (AcademicStaff member : context.getStaff().findAll()) {
            if (member.hasRole(StaffRole.ADVISOR)) {
                advisors.add(member);
            }
        }
        advisorBox.setItems(FXCollections.observableArrayList(advisors));
    }

    @FXML
    private void onUserTypeChanged() {
        UiKit.clearStatus(statusLabel);
        updateTypeSections();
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
    private void onCreateUser() {
        String type = userTypeBox.getValue();
        String userId = userIdField.getText();
        String name = nameField.getText();
        String phone = phoneField.getText();
        String password = passwordField.getText();

        try {
            User created;
            if (TYPE_STUDENT.equals(type)) {
                int admissionYear;
                try {
                    admissionYear = Integer.parseInt(admissionYearField.getText().trim());
                } catch (NumberFormatException ex) {
                    UiKit.showStatus(statusLabel, false, "Admission year must be a valid number.");
                    return;
                }
                Program program = programBox.getValue();
                AcademicStaff advisor = advisorBox.getValue();
                created = context.getUsers().registerStudent(
                        staff, userId, name, phone, password,
                        userId, admissionYear, program, advisor);
            } else if (TYPE_INSTRUCTOR.equals(type)) {
                Department department = departmentBox.getValue();
                created = context.getUsers().registerInstructor(
                        staff, userId, name, phone, password, department);
            } else {
                Department department = departmentBox.getValue();
                ArrayList<StaffRole> roles = new ArrayList<>();
                if (advisorRoleCheck.isSelected()) {
                    roles.add(StaffRole.ADVISOR);
                }
                if (registrarRoleCheck.isSelected()) {
                    roles.add(StaffRole.REGISTRAR);
                }
                created = context.getUsers().registerStaff(
                        staff, userId, name, phone, password, department, roles);
                refreshAdvisorChoices();
            }

            if (SaveCheck.userExists(created.getUserId())) {
                UiKit.showStatus(statusLabel, true,
                        "Created " + type + ": " + created.getName()
                                + " (" + created.getUserId() + ", " + created.getEmail() + ").");
                nameField.clear();
                phoneField.clear();
                passwordField.clear();
                advisorRoleCheck.setSelected(false);
                registrarRoleCheck.setSelected(false);
                updateTypeSections();
            } else {
                UiKit.showStatus(statusLabel, false,
                        "The user was not saved to the database. Try again.");
            }
        } catch (UnauthorizedActionException | IllegalArgumentException | DataAccessException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        }
    }
}
