package ui;

import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import model.Student;
import model.StudentNameComparator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

public class StaffStudentsController {

    @FXML
    private ScrollPane studentsListScroll;

    @FXML
    private TextField searchField;

    private RowTable studentsList;

    @FXML
    private Label totalValue;

    @FXML
    private Label activeValue;

    @FXML
    private Label probationValue;

    @FXML
    private Label detailLabel;

    @FXML
    private VBox actionsBox;

    @FXML
    private Label actionsLabel;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private StaffController parent;
    private ArrayList<Student> loadedStudents = new ArrayList<>();
    private final ArrayList<Student> displayedStudents = new ArrayList<>();

    @FXML
    private void initialize() {
        searchField.textProperty().addListener(new ChangeListener<String>() {
            @Override
            public void changed(ObservableValue<? extends String> obs, String oldValue, String newValue) {
                renderStudents();
            }
        });
    }

    public void init(AppContext context, StaffController parent) {
        studentsList = new RowTable(studentsListScroll);
        this.context = context;
        this.parent = parent;
        if (searchField != null) {
            searchField.clear();
        }
        UiKit.clearStatus(statusLabel);

        studentsList.setColumns(
                new String[] {"STUDENT", "ID", "LVL", "STATUS", "CGPA", "PROGRAM", "ADVISOR"},
                new double[] {2.8, 1.8, 1.0, 2.2, 1.3, 3.6, 2.8});

        try {
            loadedStudents = new ArrayList<Student>(context.getStudents().findAll());
            Collections.sort(loadedStudents, new StudentNameComparator());
            renderStudents();
        } catch (Exception ex) {
            loadedStudents = new ArrayList<Student>();
            displayedStudents.clear();
            studentsList.showEmpty("Could not load students.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }

        studentsList.setSelectionListener(new RowTable.SelectionListener() {
            @Override
            public void selected(int index) {
                if (index < 0 || index >= displayedStudents.size()) {
                    return;
                }
                Student selected = displayedStudents.get(index);
                parent.setSelectedStudent(selected);
                detailLabel.setText(describe(selected));
                actionsLabel.setText(
                        ("Actions for " + selected.getName()).toUpperCase());
                detailLabel.setVisible(true);
                detailLabel.setManaged(true);
                actionsBox.setVisible(true);
                actionsBox.setManaged(true);
            }
        });
    }

    private void renderStudents() {
        String filter = searchField == null || searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase(Locale.ROOT);
        studentsList.clear();
        displayedStudents.clear();
        detailLabel.setVisible(false);
        detailLabel.setManaged(false);
        actionsBox.setVisible(false);
        actionsBox.setManaged(false);

        int active = 0;
        int probation = 0;
        for (Student student : loadedStudents) {
            if (!matchesFilter(student, filter)) {
                continue;
            }
            displayedStudents.add(student);
            String advisor = student.getAdvisor() == null
                    ? "None" : student.getAdvisor().getName();
            studentsList.addRow(new String[] {student.getName(),
                    String.valueOf(student.getUserId()),
                    "L" + student.getLevel(),
                    student.getAcademicStatus().name(),
                    UiKit.formatGpa(student.getAcademicRecord().calculateCGPA()),
                    student.getProgram().getName(), advisor});
            if ("ACTIVE".equals(student.getAcademicStatus().name())) {
                active++;
            }
            if ("PROBATION".equals(student.getAcademicStatus().name())) {
                probation++;
            }
        }
        totalValue.setText(String.valueOf(displayedStudents.size()));
        activeValue.setText(String.valueOf(active));
        probationValue.setText(String.valueOf(probation));
        if (displayedStudents.isEmpty()) {
            studentsList.showEmpty(loadedStudents.isEmpty()
                    ? "No students registered yet."
                    : "No students match your filter.");
        }
    }

    private boolean matchesFilter(Student student, String filter) {
        if (filter.isEmpty()) {
            return true;
        }
        return student.getName().toLowerCase(Locale.ROOT).contains(filter)
                || String.valueOf(student.getUserId()).contains(filter)
                || ("l" + student.getLevel()).equals(filter)
                || ("level " + student.getLevel()).contains(filter)
                || student.getProgram().getName().toLowerCase(Locale.ROOT).contains(filter);
    }

    @FXML
    private void onStatus() {
        parent.showStatusPane();
    }

    @FXML
    private void onAdvisor() {
        parent.showAdvisorPane();
    }

    private String describe(Student student) {
        String advisor = student.getAdvisor() == null
                ? "No advisor" : student.getAdvisor().getName();
        return student.getName() + " (" + student.getUserId() + ")"
                + "  |  Level " + student.getLevel() + "/" + student.getProgram().getNumberOfLevels()
                + "  |  " + student.getAcademicStatus()
                + "  |  CGPA " + UiKit.formatGpa(
                        student.getAcademicRecord().calculateCGPA())
                + "  |  " + student.getProgram().getName()
                + "  |  Advisor: " + advisor;
    }
}
