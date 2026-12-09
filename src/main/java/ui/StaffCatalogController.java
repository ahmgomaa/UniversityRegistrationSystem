package ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import model.AcademicStaff;
import model.Course;
import model.CourseSection;
import model.Department;
import model.Instructor;
import model.MeetingTime;
import model.Semester;
import model.enums.StaffRole;
import model.enums.Term;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;

public class StaffCatalogController {

    @FXML private TextField courseCodeField;
    @FXML private TextField courseCreditsField;
    @FXML private ComboBox<Department> courseDeptBox;
    @FXML private TextField courseNameField;
    @FXML private ComboBox<Course> prereqBox;
    @FXML private Button createCourseBtn;

    @FXML private TextField semIdField;
    @FXML private ComboBox<Term> semTermBox;
    @FXML private TextField semYearField;
    @FXML private DatePicker semStartPicker;
    @FXML private DatePicker semEndPicker;
    @FXML private DatePicker semWithdrawPicker;
    @FXML private DatePicker regStartPicker;
    @FXML private DatePicker regEndPicker;
    @FXML private Button createSemesterBtn;

    @FXML private TextField secIdField;
    @FXML private TextField secNoField;
    @FXML private TextField secCapField;
    @FXML private ComboBox<Course> secCourseBox;
    @FXML private ComboBox<Semester> secSemesterBox;
    @FXML private ComboBox<Instructor> secInstructorBox;
    @FXML private ComboBox<DayOfWeek> secDayBox;
    @FXML private TextField secStartField;
    @FXML private TextField secEndField;
    @FXML private TextField secRoomField;
    @FXML private Button createSectionBtn;

    @FXML private ComboBox<CourseSection> capSectionBox;
    @FXML private TextField newCapField;
    @FXML private Button updateCapBtn;

    @FXML private Label statusLabel;

    private AppContext context;
    private AcademicStaff staff;

    public void init(AppContext context, AcademicStaff staff) {
        this.context = context;
        this.staff = staff;
        UiKit.clearStatus(statusLabel);

        semTermBox.setItems(FXCollections.observableArrayList(Term.values()));
        secDayBox.setItems(FXCollections.observableArrayList(DayOfWeek.values()));

        try {
            refreshDropdowns();
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }

        if (staff == null || !staff.hasRole(StaffRole.REGISTRAR)) {
            createCourseBtn.setDisable(true);
            createSemesterBtn.setDisable(true);
            createSectionBtn.setDisable(true);
            updateCapBtn.setDisable(true);
            UiKit.showStatus(statusLabel, false, "Only a REGISTRAR can manage catalog items.");
        }
    }

    private void refreshDropdowns() {
        courseDeptBox.setItems(FXCollections.observableArrayList(context.getDepartments().findAll()));
        ArrayList<Course> allCourses = context.getCourses().findAll();
        prereqBox.setItems(FXCollections.observableArrayList(allCourses));
        secCourseBox.setItems(FXCollections.observableArrayList(allCourses));
        ArrayList<Semester> allSemesters = context.getSemesters().findAll();
        semTermBox.setValue(Term.FALL);
        secSemesterBox.setItems(FXCollections.observableArrayList(allSemesters));
        secInstructorBox.setItems(FXCollections.observableArrayList(context.getInstructors().findAll()));
        capSectionBox.setItems(FXCollections.observableArrayList(context.getSections().findAll()));
    }

    @FXML
    private void onCreateCourse() {
        try {
            int credits = Integer.parseInt(courseCreditsField.getText() == null ? "" : courseCreditsField.getText().trim());
            ArrayList<Course> prereqs = new ArrayList<Course>();
            if (prereqBox.getValue() != null) {
                prereqs.add(prereqBox.getValue());
            }
            Course created = context.getCatalogAdmin().createCourse(
                    staff, courseCodeField.getText(), courseNameField.getText(),
                    credits, courseDeptBox.getValue(), prereqs);
            refreshDropdowns();
            courseCodeField.clear();
            courseNameField.clear();
            courseCreditsField.clear();
            prereqBox.setValue(null);
            UiKit.showStatus(statusLabel, true, "Created course " + created.getCourseCode() + ".");
        } catch (NumberFormatException ex) {
            UiKit.showStatus(statusLabel, false, "Credit hours must be a positive integer.");
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onCreateSemester() {
        try {
            int year = Integer.parseInt(semYearField.getText() == null ? "" : semYearField.getText().trim());
            Semester created = context.getCatalogAdmin().createSemester(
                    staff, semIdField.getText(), semTermBox.getValue(), year,
                    semStartPicker.getValue(), semEndPicker.getValue(),
                    semWithdrawPicker.getValue(), regStartPicker.getValue(), regEndPicker.getValue());
            refreshDropdowns();
            semIdField.clear();
            semYearField.clear();
            UiKit.showStatus(statusLabel, true, "Created semester " + created.getSemesterId() + ".");
        } catch (NumberFormatException ex) {
            UiKit.showStatus(statusLabel, false, "Semester year must be a valid integer.");
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onCreateSection() {
        try {
            int capacity = Integer.parseInt(secCapField.getText() == null ? "" : secCapField.getText().trim());
            ArrayList<MeetingTime> meetings = new ArrayList<MeetingTime>();
            if (secDayBox.getValue() != null) {
                LocalTime start = LocalTime.parse(secStartField.getText().trim());
                LocalTime end = LocalTime.parse(secEndField.getText().trim());
                meetings.add(new MeetingTime(secDayBox.getValue(), start, end, secRoomField.getText()));
            }
            CourseSection created = context.getCatalogAdmin().createSection(
                    staff, secIdField.getText(), secCourseBox.getValue(),
                    secInstructorBox.getValue(), secSemesterBox.getValue(),
                    secNoField.getText(), capacity, meetings);
            refreshDropdowns();
            secIdField.clear();
            secNoField.clear();
            secCapField.clear();
            UiKit.showStatus(statusLabel, true, "Created section " + created.getSectionId() + ".");
        } catch (NumberFormatException ex) {
            UiKit.showStatus(statusLabel, false, "Capacity must be a positive integer.");
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onCapSectionChosen() {
        CourseSection section = capSectionBox.getValue();
        if (section != null) {
            newCapField.setText(String.valueOf(section.getCapacity()));
        }
    }

    @FXML
    private void onUpdateCapacity() {
        try {
            CourseSection section = capSectionBox.getValue();
            int cap = Integer.parseInt(newCapField.getText() == null ? "" : newCapField.getText().trim());
            context.getCatalogAdmin().updateSectionCapacity(staff, section, cap);
            refreshDropdowns();
            UiKit.showStatus(statusLabel, true,
                    "Updated capacity for " + section.getSectionId() + " to " + cap + ".");
        } catch (NumberFormatException ex) {
            UiKit.showStatus(statusLabel, false, "Capacity must be a positive integer.");
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }
}
