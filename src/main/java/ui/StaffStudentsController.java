package ui;

import data.DataAccessException;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import model.Student;

import java.util.ArrayList;

public class StaffStudentsController {

    @FXML
    private ScrollPane studentsListScroll;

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

    public void init(AppContext context, StaffController parent) {
        studentsList = new RowTable(studentsListScroll);
        this.context = context;
        this.parent = parent;
        UiKit.clearStatus(statusLabel);

        studentsList.setColumns(
                new String[] {"STUDENT", "ID", "STATUS", "CGPA", "PROGRAM", "ADVISOR"},
                new double[] {3, 2, 2.5, 1.5, 4, 3});

        try {
            loadedStudents = context.getStudents().findAll();
            int active = 0;
            int probation = 0;
            for (Student student : loadedStudents) {
                String advisor = student.getAdvisor() == null
                        ? "None" : student.getAdvisor().getName();
                studentsList.addRow(new String[] {student.getName(),
                        String.valueOf(student.getUserId()),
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
            totalValue.setText(String.valueOf(loadedStudents.size()));
            activeValue.setText(String.valueOf(active));
            probationValue.setText(String.valueOf(probation));
            if (loadedStudents.isEmpty()) {
                studentsList.showEmpty("No students registered yet.");
            }
        } catch (DataAccessException | IllegalArgumentException ex) {
            studentsList.showEmpty("Could not load students.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            studentsList.showEmpty("Could not load students.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }

        studentsList.setSelectionListener(new RowTable.SelectionListener() {
            @Override
            public void selected(int index) {
                if (index < 0 || index >= loadedStudents.size()) {
                    return;
                }
                Student selected = loadedStudents.get(index);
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
                + "  •  " + student.getAcademicStatus()
                + "  •  CGPA " + UiKit.formatGpa(
                        student.getAcademicRecord().calculateCGPA())
                + "  •  " + student.getProgram().getName()
                + "  •  Advisor: " + advisor;
    }
}
