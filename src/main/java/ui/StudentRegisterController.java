package ui;

import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import model.CourseSection;
import model.Enrollment;
import model.Semester;
import model.Student;
import model.enums.EnrollmentStatus;
import model.exceptions.RegistrationException;

import java.util.ArrayList;
import java.util.Locale;

public class StudentRegisterController {

    private static final class SectionChoice {
        final CourseSection section;
        final int seatsLeft;

        SectionChoice(CourseSection section, int seatsLeft) {
            this.section = section;
            this.seatsLeft = seatsLeft;
        }
    }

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
    private TextField searchField;

    @FXML
    private CheckBox hideFullCheck;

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
    private final ArrayList<SectionChoice> loadedSections = new ArrayList<>();
    private final ArrayList<CourseSection> filteredSections = new ArrayList<>();

    @FXML
    private void initialize() {
        searchField.textProperty().addListener(new ChangeListener<String>() {
            @Override
            public void changed(ObservableValue<? extends String> obs, String oldValue, String newValue) {
                renderSections();
            }
        });
    }

    public void init(AppContext context, Student student, StudentController parent) {
        sectionsList = new RowTable(sectionsListScroll);
        this.context = context;
        this.student = student;
        this.parent = parent;
        sectionsList.setColumns(
                new String[] {"CODE", "COURSE", "LVL", "NO.", "INSTRUCTOR", "SCHEDULE", "SEATS"},
                new double[] {1.2, 3.0, 1.1, 0.6, 1.7, 3.2, 1.0});
        regStep = 1;
        render();
        try {
            ArrayList<Semester> semesters = context.getSemesters().findAll();
            semesterBox.setItems(FXCollections.observableArrayList(semesters));
            Semester initial = UiKit.pickDefaultSemester(semesters);
            if (initial != null) {
                semesterBox.setValue(initial);
            }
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
        titleLabel.setText("Register - Step " + regStep + " of 3");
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
        loadedSections.clear();
        filteredSections.clear();
        sectionsList.clear();
        if (searchField != null) {
            searchField.clear();
        }
        if (hideFullCheck != null) {
            hideFullCheck.setSelected(false);
        }
        sectionsLabel.setText("SECTIONS IN " + regSemester.toString().toUpperCase()
                + "  |  YOUR LEVEL: " + student.getLevel()
                + " (MAX " + student.getMaxCreditsForCurrentStanding() + " CR)");
        try {
            for (CourseSection section : context.getSections().findBySemester(regSemester)) {
                int left = context.getRegistration().seatsLeft(section);
                loadedSections.add(new SectionChoice(section, left));
            }
            renderSections();
        } catch (Exception ex) {
            sectionsList.showEmpty("Could not load sections.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onFilterChanged() {
        renderSections();
    }

    private void renderSections() {
        String filter = searchField == null || searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase(Locale.ROOT);
        boolean hideFull = hideFullCheck != null && hideFullCheck.isSelected();

        sectionsList.clear();
        filteredSections.clear();
        for (SectionChoice entry : loadedSections) {
            CourseSection section = entry.section;
            if (hideFull && entry.seatsLeft <= 0) {
                continue;
            }
            if (!filter.isEmpty()) {
                String code = section.getCourse().getCourseCode().toLowerCase(Locale.ROOT);
                String name = section.getCourse().getCourseName().toLowerCase(Locale.ROOT);
                String instructor = section.getInstructor().getName().toLowerCase(Locale.ROOT);
                if (!code.contains(filter) && !name.contains(filter) && !instructor.contains(filter)) {
                    continue;
                }
            }
            filteredSections.add(section);
            int reqLevel = student.getProgram().requiredLevelFor(section.getCourse());
            String lvlText = student.getLevel() < reqLevel
                    ? "L" + reqLevel + " (Locked)" : "L" + reqLevel;
            sectionsList.addRow(new String[] {section.getCourse().getCourseCode(),
                    section.getCourse().getCourseName(),
                    lvlText,
                    String.valueOf(section.getSectionNo()),
                    section.getInstructor().getName(),
                    UiKit.formatMeetings(section, ", ", "TBA"),
                    entry.seatsLeft <= 0 ? "FULL" : entry.seatsLeft + " left"});
        }
        if (filteredSections.isEmpty()) {
            sectionsList.showEmpty(loadedSections.isEmpty()
                    ? "No sections offered in this semester."
                    : "No sections match your filter.");
        }
    }

    private void fillDetail() {
        detailCourse.setText(regSection.getCourse().getCourseCode() + " - "
                + regSection.getCourse().getCourseName());
        detailSection.setText("Section " + regSection.getSectionNo()
                + "  |  Level " + student.getProgram().requiredLevelFor(regSection.getCourse())
                + "  |  " + regSection.getCourse().getCreditHours() + " credits"
                + "  |  " + regSemester);
        detailInstructor.setText("Instructor: " + regSection.getInstructor().getName());
        detailSchedule.setText("Schedule: "
                + UiKit.formatMeetings(regSection, "  |  ", "to be announced"));
        try {
            int seatsLeft = context.getRegistration().seatsLeft(regSection);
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
        if (index < 0 || index >= filteredSections.size()) {
            UiKit.showStatus(statusLabel, false, "Select a section from the table first.");
            return;
        }
        regSection = filteredSections.get(index);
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
            context.getRegistration().register(
                    student, student, regSection, context.getStudents().currentDatabaseDate());
            String code = regSection.getCourse().getCourseCode();
            UiKit.showStatus(statusLabel, true,
                    "Registration request submitted for " + code + " section "
                            + regSection.getSectionNo() + ". Pending advisor approval.");
            titleLabel.setText("Register - Done");
            confirmButton.setVisible(false);
            confirmButton.setManaged(false);
            chooseAnotherButton.setVisible(false);
            chooseAnotherButton.setManaged(false);
            againButton.setVisible(true);
            againButton.setManaged(true);
        } catch (RegistrationException ex) {
            UiKit.showStatus(statusLabel, false,
                    UiKit.ruleText("Registration failed", ex));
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
