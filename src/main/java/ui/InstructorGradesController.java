package ui;

import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import model.CourseSection;
import model.Enrollment;
import model.Instructor;
import model.Student;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import service.GradingService.RosterEntry;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

public class InstructorGradesController {

    private static final class RosterEntryComparator implements Comparator<RosterEntry> {
        @Override
        public int compare(RosterEntry r1, RosterEntry r2) {
            int nameCmp = r1.getStudent().getName().compareToIgnoreCase(r2.getStudent().getName());
            if (nameCmp != 0) {
                return nameCmp;
            }
            return r1.getStudent().getUserId().compareToIgnoreCase(r2.getStudent().getUserId());
        }
    }

    @FXML
    private Label identityLabel;

    @FXML
    private Button exportButton;

    @FXML
    private Label studentsValue;

    @FXML
    private Label gradedValue;

    @FXML
    private Label pendingValue;

    @FXML
    private ComboBox<CourseSection> sectionBox;

    @FXML
    private VBox rosterPane;

    @FXML
    private TextField searchField;

    @FXML
    private ScrollPane rosterListScroll;

    private RowTable rosterList;

    @FXML
    private VBox gradePane;

    @FXML
    private Label doneLabel;

    @FXML
    private VBox formCard;

    @FXML
    private Label whoLabel;

    @FXML
    private TextField scoreField;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private Instructor instructor;

    private CourseSection section;
    private ArrayList<RosterEntry> roster = new ArrayList<RosterEntry>();
    private final ArrayList<RosterEntry> displayedRoster = new ArrayList<RosterEntry>();
    private RosterEntry selectedEntry;
    private boolean updating;

    @FXML
    private void initialize() {
        searchField.textProperty().addListener(new ChangeListener<String>() {
            @Override
            public void changed(ObservableValue<? extends String> obs, String oldValue, String newValue) {
                if (!updating) {
                    renderRosterRows();
                }
            }
        });
    }

    public void init(AppContext context, Instructor instructor) {
        this.rosterList = new RowTable(rosterListScroll);
        this.context = context;
        this.instructor = instructor;
        UiKit.clearStatus(statusLabel);

        if (identityLabel != null && instructor != null) {
            identityLabel.setText(instructor.getName() + " (" + instructor.getUserId()
                    + "  |  " + instructor.getDepartment().getName() + ")");
        }

        rosterList.setColumns(new String[] {"STUDENT", "ID", "GRADE / STATUS"},
                new double[] {4, 2, 2.5});
        rosterList.setSelectionListener(new RowTable.SelectionListener() {
            @Override
            public void selected(int index) {
                if (updating) {
                    return;
                }
                selectedEntry = (index >= 0 && index < displayedRoster.size())
                        ? displayedRoster.get(index) : null;
                showGradePane();
            }
        });

        try {
            ArrayList<CourseSection> mine = mySections();
            updating = true;
            sectionBox.setItems(FXCollections.observableArrayList(mine));
            if (!mine.isEmpty()) {
                section = mine.get(0);
                sectionBox.setValue(section);
                loadRoster();
            } else {
                section = null;
            }
            updating = false;
            showRoster();
            showGradePane();
            exportButton.setDisable(section == null);
            if (mine.isEmpty()) {
                rosterPane.setVisible(true);
                rosterPane.setManaged(true);
                rosterList.clear();
                rosterList.showEmpty("You do not have any assigned course sections yet.");
            }
        } catch (Exception ex) {
            updating = false;
            showRoster();
            showGradePane();
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private ArrayList<CourseSection> mySections() {
        ArrayList<CourseSection> mine = new ArrayList<CourseSection>();
        for (CourseSection candidate : context.getSections().findAll()) {
            if (candidate.getInstructor().equals(instructor)) {
                mine.add(candidate);
            }
        }
        Collections.sort(mine);
        return mine;
    }

    private void showRoster() {
        rosterPane.setVisible(section != null);
        rosterPane.setManaged(section != null);
        int graded = 0;
        int pending = 0;
        for (RosterEntry entry : roster) {
            EnrollmentStatus st = entry.getEnrollment().getStatus();
            if (st == EnrollmentStatus.ENROLLED) {
                pending++;
            } else if (st == EnrollmentStatus.COMPLETED) {
                graded++;
            }
        }
        studentsValue.setText(String.valueOf(roster.size()));
        gradedValue.setText(String.valueOf(graded));
        pendingValue.setText(String.valueOf(pending));
        if (section == null) {
            return;
        }
        renderRosterRows();
    }

    private void renderRosterRows() {
        String filter = searchField == null || searchField.getText() == null
                ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        updating = true;
        rosterList.clear();
        displayedRoster.clear();
        for (RosterEntry entry : roster) {
            Student student = entry.getStudent();
            if (!filter.isEmpty()
                    && !student.getName().toLowerCase(Locale.ROOT).contains(filter)
                    && !student.getUserId().toLowerCase(Locale.ROOT).contains(filter)) {
                continue;
            }
            displayedRoster.add(entry);
            Enrollment enrollment = entry.getEnrollment();
            String grade = enrollment.getGrade() == null
                    ? enrollment.getStatus().toString()
                    : enrollment.getGrade().toString();
            rosterList.addRow(new String[] {student.getName(),
                    String.valueOf(student.getUserId()), grade});
        }
        if (displayedRoster.isEmpty()) {
            rosterList.showEmpty(roster.isEmpty()
                    ? "No active or completed students in this section yet."
                    : "No roster entries match your filter.");
        }
        updating = false;
    }

    private void showGradePane() {
        gradePane.setVisible(selectedEntry != null);
        gradePane.setManaged(selectedEntry != null);
        if (selectedEntry == null) {
            return;
        }
        Student student = selectedEntry.getStudent();
        Enrollment enrollment = selectedEntry.getEnrollment();
        boolean graded = enrollment.getStatus() != EnrollmentStatus.ENROLLED;
        doneLabel.setVisible(graded);
        doneLabel.setManaged(graded);
        formCard.setVisible(!graded);
        formCard.setManaged(!graded);
        if (graded) {
            if (enrollment.getStatus() == EnrollmentStatus.WITHDRAWN) {
                doneLabel.setText(student.getName()
                        + " withdrew from this section. Nothing to record.");
            } else {
                doneLabel.setText(student.getName() + " is already graded: "
                        + enrollment.getGrade() + ". Nothing to record.");
            }
        } else {
            whoLabel.setText("Grade for " + student.getName()
                    + " (" + student.getUserId() + ") in "
                    + section.getCourse().getCourseCode() + ".");
            scoreField.clear();
        }
    }

    @FXML
    private void onSectionChosen() {
        if (updating) {
            return;
        }
        section = sectionBox.getValue();
        selectedEntry = null;
        exportButton.setDisable(section == null);
        UiKit.clearStatus(statusLabel);
        loadRoster();
        showRoster();
        showGradePane();
    }

    @FXML
    private void onRecord() {
        recordGrade(scoreField.getText());
    }

    @FXML
    private void onExportRoster() {
        if (section == null) {
            UiKit.showStatus(statusLabel, false, "Select a section first.");
            return;
        }
        try {
            String report = context.getGrading().buildRosterReport(
                    instructor, section, LocalDateTime.now());
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Export Grade Sheet");
            chooser.setInitialFileName(section.getSectionId() + "_grade_sheet.txt");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Text Files (*.txt)", "*.txt"));
            File file = chooser.showSaveDialog(rosterListScroll.getScene().getWindow());
            if (file != null) {
                try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
                    writer.write(report);
                }
                UiKit.showStatus(statusLabel, true, "Exported grade sheet to " + file.getName());
            }
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void loadRoster() {
        roster = new ArrayList<RosterEntry>();
        if (section == null) {
            return;
        }
        try {
            roster = context.getGrading().getRoster(instructor, section);
            Collections.sort(roster, new RosterEntryComparator());
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void recordGrade(String scoreText) {
        if (selectedEntry == null || section == null) {
            UiKit.showStatus(statusLabel, false, "Select an enrolled student from the roster first.");
            return;
        }
        String trimmed = scoreText == null ? "" : scoreText.trim();
        if (trimmed.isEmpty()) {
            UiKit.showStatus(statusLabel, false, "Enter a numerical score between 0 and 100.");
            return;
        }
        int score;
        try {
            score = Integer.parseInt(trimmed);
        } catch (NumberFormatException ex) {
            UiKit.showStatus(statusLabel, false, "Score must be a whole number from 0 to 100.");
            return;
        }
        if (score < 0 || score > 100) {
            UiKit.showStatus(statusLabel, false, "Score must be between 0 and 100.");
            return;
        }
        Student gradedStudent = selectedEntry.getStudent();
        Enrollment targetEnrollment = selectedEntry.getEnrollment();
        if (targetEnrollment.getStatus() != EnrollmentStatus.ENROLLED) {
            UiKit.showStatus(statusLabel, false, "Only an active ENROLLED student can be graded.");
            return;
        }
        if (!UiKit.confirm("Confirm grade",
                "Record " + score + " for " + gradedStudent.getName() + " in "
                        + section.getCourse().getCourseCode()
                        + "?\nGrades cannot be edited in the app once recorded.")) {
            return;
        }
        AcademicStatus previousStanding = gradedStudent.getAcademicStatus();
        try {
            context.getGrading().recordGrade(instructor, gradedStudent, targetEnrollment, score);
            UiKit.showStatus(statusLabel, true,
                    "Grade recorded for " + gradedStudent.getName() + ": "
                            + targetEnrollment.getGrade() + ".");
            selectedEntry = null;
            loadRoster();
            showRoster();
            showGradePane();
        } catch (Exception ex) {
            if (targetEnrollment.getStatus() == EnrollmentStatus.COMPLETED) {
                targetEnrollment.restoreState(EnrollmentStatus.ENROLLED, null, null);
                gradedStudent.applyStanding(previousStanding);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }
}
