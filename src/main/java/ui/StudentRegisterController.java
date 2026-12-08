package ui;

import data.DataAccessException;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import model.CourseSection;
import model.Enrollment;
import model.Semester;
import model.Student;
import model.enums.EnrollmentStatus;
import model.exceptions.RegistrationException;

import java.time.LocalDate;
import java.util.ArrayList;

public class StudentRegisterController {

    @FXML
    private Label titleLabel;

    @FXML
    private Label step1Label;

    @FXML
    private Label step2Label;

    @FXML
    private Label step3Label;

    @FXML
    private VBox semesterPane;

    @FXML
    private ComboBox<Semester> semesterBox;

    @FXML
    private VBox sectionPane;

    @FXML
    private Label sectionsLabel;

    @FXML
    private ScrollPane sectionsListScroll;

    private RowTable sectionsList;

    @FXML
    private VBox confirmPane;

    @FXML
    private Label detailCourse;

    @FXML
    private Label detailSection;

    @FXML
    private Label detailInstructor;

    @FXML
    private Label detailSchedule;

    @FXML
    private Label detailSeats;

    @FXML
    private Button confirmButton;

    @FXML
    private Button chooseAnotherButton;

    @FXML
    private Button againButton;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private Student student;
    private StudentController parent;

    private int regStep = 1;
    private Semester regSemester;
    private CourseSection regSection;
    private ArrayList<CourseSection> sections = new ArrayList<>();

    public void init(AppContext context, Student student, StudentController parent) {
        sectionsList = new RowTable(sectionsListScroll);
        this.context = context;
        this.student = student;
        this.parent = parent;
        sectionsList.setColumns(
                new String[] {"CODE", "COURSE", "NO.", "INSTRUCTOR", "SCHEDULE", "SEATS"},
                new double[] {1.3, 3.2, 0.7, 1.8, 3.6, 1.0});
        regStep = 1;
        render();
        try {
            ArrayList<Semester> semesters = context.getSemesters().findAll();
            semesterBox.setItems(FXCollections.observableArrayList(semesters));
            Semester initial = UiKit.pickDefaultSemester(semesters);
            if (initial != null) {
                semesterBox.setValue(initial);
            }
        } catch (DataAccessException | IllegalArgumentException ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void showPane(VBox pane, boolean visible) {
        pane.setVisible(visible);
        pane.setManaged(visible);
    }

    private void render() {
        UiKit.clearStatus(statusLabel);
        showPane(semesterPane, regStep == 1);
        showPane(sectionPane, regStep == 2);
        showPane(confirmPane, regStep == 3);
        titleLabel.setText("Register — Step " + regStep + " of 3");
        markStep(step1Label, regStep == 1);
        markStep(step2Label, regStep == 2);
        markStep(step3Label, regStep == 3);
        if (regStep == 2) {
            fillSections();
        }
        if (regStep == 3) {
            fillDetail();
        }
    }

    private void markStep(Label label, boolean active) {
        label.getStyleClass().remove("step-pill-active");
        if (active) {
            label.getStyleClass().add("step-pill-active");
        }
    }

    private void fillSections() {
        sections = new ArrayList<>();
        sectionsList.clear();
        try {
            sections = context.getSections().findBySemester(regSemester);
            for (CourseSection section : sections) {
                StringBuilder schedule = new StringBuilder();
                for (model.MeetingTime meeting : section.getMeetings()) {
                    if (schedule.length() > 0) {
                        schedule.append(", ");
                    }
                    schedule.append(meeting);
                }
                int left = BrowseController.seatsLeft(context, section);
                sectionsList.addRow(new String[] {section.getCourse().getCourseCode(),
                        section.getCourse().getCourseName(),
                        String.valueOf(section.getSectionNo()),
                        section.getInstructor().getName(),
                        schedule.length() == 0 ? "TBA" : schedule.toString(),
                        left <= 0 ? "FULL" : left + " left"});
            }
            if (sections.isEmpty()) {
                sectionsList.showEmpty("No sections offered in this semester.");
            }
            sectionsLabel.setText("SECTIONS IN " + regSemester.toString().toUpperCase());
        } catch (DataAccessException | IllegalArgumentException ex) {
            sectionsList.showEmpty("Could not load sections.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            sectionsList.showEmpty("Could not load sections.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void fillDetail() {
        try {
            StringBuilder meetings = new StringBuilder();
            for (model.MeetingTime meeting : regSection.getMeetings()) {
                if (meetings.length() > 0) {
                    meetings.append("  •  ");
                }
                meetings.append(meeting);
            }
            int seatsLeft = BrowseController.seatsLeft(context, regSection);
            detailCourse.setText(regSection.getCourse().getCourseCode() + " — "
                    + regSection.getCourse().getCourseName());
            detailSection.setText("Section " + regSection.getSectionNo()
                    + "  •  " + regSection.getCourse().getCreditHours() + " credits"
                    + "  •  " + regSemester);
            detailInstructor.setText("Instructor: " + regSection.getInstructor().getName());
            detailSchedule.setText("Schedule: " + (meetings.length() == 0
                    ? "to be announced" : meetings.toString()));
            detailSeats.setText(seatsLeft <= 0 ? "This section is full."
                    : seatsLeft + " seats left.");
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
        confirmButton.setVisible(true);
        confirmButton.setManaged(true);
        chooseAnotherButton.setVisible(true);
        chooseAnotherButton.setManaged(true);
        againButton.setVisible(false);
        againButton.setManaged(false);
    }

    @FXML
    private void onSemesterContinue() {
        regSemester = semesterBox.getValue();
        if (regSemester == null) {
            UiKit.showStatus(statusLabel, false, "Choose a semester first.");
            return;
        }
        regStep = 2;
        render();
    }

    @FXML
    private void onBackToSemester() {
        regStep = 1;
        render();
    }

    @FXML
    private void onSectionContinue() {
        int index = sectionsList.getSelectedIndex();
        if (index < 0 || index >= sections.size()) {
            UiKit.showStatus(statusLabel, false, "Select a section from the table first.");
            return;
        }
        regSection = sections.get(index);
        regStep = 3;
        render();
    }

    @FXML
    private void onBackToSection() {
        regStep = 2;
        render();
    }

    @FXML
    private void onConfirm() {
        if (regSection == null) {
            UiKit.showStatus(statusLabel, false, "No section selected. Go back and select a section.");
            return;
        }
        boolean hadEnrollmentBefore = hasPendingInMemory(regSection);
        try {
            context.getRegistration().register(student, regSection, LocalDate.now());
            String code = regSection.getCourse().getCourseCode();
            if (SaveCheck.enrollmentSaved(student.getUserId(),
                    regSection.getSectionId(), "PENDING")) {
                UiKit.showStatus(statusLabel, true,
                        "Registration request submitted for " + code + " section "
                                + regSection.getSectionNo() + ". Pending advisor approval.");
                titleLabel.setText("Register — Done");
                confirmButton.setVisible(false);
                confirmButton.setManaged(false);
                chooseAnotherButton.setVisible(false);
                chooseAnotherButton.setManaged(false);
                againButton.setVisible(true);
                againButton.setManaged(true);
            } else {
                rollbackUnsavedPending(hadEnrollmentBefore);
                UiKit.showStatus(statusLabel, false,
                        "The registration could not be verified in the database. Please try again.");
            }
        } catch (RegistrationException ex) {
            UiKit.showStatus(statusLabel, false,
                    StudentCoursesController.ruleText("Registration failed", ex));
        } catch (DataAccessException | IllegalArgumentException ex) {
            rollbackUnsavedPending(hadEnrollmentBefore);
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            rollbackUnsavedPending(hadEnrollmentBefore);
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private boolean hasPendingInMemory(CourseSection section) {
        for (Enrollment e : student.getAcademicRecord().getEnrollments()) {
            if (e.getCourseSection().equals(section)
                    && e.getStatus() == EnrollmentStatus.PENDING) {
                return true;
            }
        }
        return false;
    }

    private void rollbackUnsavedPending(boolean hadEnrollmentBefore) {
        if (hadEnrollmentBefore || regSection == null) {
            return;
        }
        if (SaveCheck.enrollmentSaved(student.getUserId(), regSection.getSectionId(), "PENDING")) {
            return;
        }
        for (Enrollment e : student.getAcademicRecord().getEnrollments()) {
            if (e.getCourseSection().equals(regSection)
                    && e.getStatus() == EnrollmentStatus.PENDING) {
                student.getAcademicRecord().removeEnrollment(e);
                break;
            }
        }
    }

    @FXML
    private void onAgain() {
        parent.showRegister();
    }

    @FXML
    private void onHome() {
        parent.showHome();
    }
}
