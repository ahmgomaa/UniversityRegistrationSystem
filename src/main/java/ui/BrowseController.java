package ui;

import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import model.CourseSection;
import model.Semester;

import java.util.ArrayList;
import java.util.Locale;

public class BrowseController {

    private static final double COL_COURSE = 240;
    private static final double COL_SECTION = 55;
    private static final double COL_INSTRUCTOR = 140;
    private static final double COL_SCHEDULE = 260;
    private static final double COL_SEATS = 75;
    private static final double COL_STATUS = 75;

    private static final class SectionRowData {
        final CourseSection section;
        final int seatsLeft;

        SectionRowData(CourseSection section, int seatsLeft) {
            this.section = section;
            this.seatsLeft = seatsLeft;
        }
    }

    @FXML
    private Label sectionsValue;

    @FXML
    private Label seatsValue;

    @FXML
    private Label fullValue;

    @FXML
    private ComboBox<Semester> semesterBox;

    @FXML
    private TextField searchField;

    @FXML
    private VBox table;

    @FXML
    private HBox headerRow;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private JavaFxApp app;
    private boolean ready;
    private final ArrayList<SectionRowData> loadedRows = new ArrayList<>();

    @FXML
    private void initialize() {
        searchField.textProperty().addListener(new ChangeListener<String>() {
            @Override
            public void changed(ObservableValue<? extends String> obs, String oldValue, String newValue) {
                if (ready) {
                    renderFilteredRows();
                }
            }
        });
    }

    public void init(AppContext context, JavaFxApp app) {
        this.context = context;
        this.app = app;
        ready = false;
        loadedRows.clear();
        if (searchField != null) {
            searchField.clear();
        }
        UiKit.clearStatus(statusLabel);
        try {
            ArrayList<Semester> semesters = context.getSemesters().findAll();
            semesterBox.setItems(FXCollections.observableArrayList(semesters));
            Semester initial = UiKit.pickDefaultSemester(semesters);
            if (initial != null) {
                semesterBox.setValue(initial);
            }
            ready = true;
            refresh();
        } catch (Exception ex) {
            ready = true;
            showLoadFailure(ex);
        }
    }

    private void showLoadFailure(Exception ex) {
        loadedRows.clear();
        table.getChildren().setAll(headerRow, UiKit.separator(),
                UiKit.emptyState("Could not load course sections."));
        sectionsValue.setText("0");
        seatsValue.setText("0");
        fullValue.setText("0");
        UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
    }

    @FXML
    private void onSemesterChosen() {
        if (ready) {
            UiKit.clearStatus(statusLabel);
            refresh();
        }
    }

    @FXML
    private void onBack() {
        try {
            app.showLogin();
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void refresh() {
        loadedRows.clear();
        try {
            Semester semester = semesterBox.getValue();
            if (semester != null) {
                for (CourseSection section : context.getSections().findBySemester(semester)) {
                    int left = context.getRegistration().seatsLeft(section);
                    loadedRows.add(new SectionRowData(section, left));
                }
            }
            renderFilteredRows();
        } catch (Exception ex) {
            showLoadFailure(ex);
        }
    }

    private void renderFilteredRows() {
        String filter = searchField == null || searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase(Locale.ROOT);

        table.getChildren().setAll(headerRow);
        int shown = 0;
        int full = 0;
        int seats = 0;
        for (SectionRowData entry : loadedRows) {
            CourseSection section = entry.section;
            if (!matchesFilter(section, filter)) {
                continue;
            }
            shown++;
            if (entry.seatsLeft <= 0) {
                full++;
            } else {
                seats += entry.seatsLeft;
            }
            table.getChildren().add(UiKit.separator());
            table.getChildren().add(sectionRow(section, entry.seatsLeft));
        }
        if (shown == 0) {
            table.getChildren().add(UiKit.separator());
            table.getChildren().add(UiKit.emptyState(
                    loadedRows.isEmpty() ? "No sections offered in this semester." : "No sections match your filter."));
        }

        sectionsValue.setText(String.valueOf(shown));
        seatsValue.setText(String.valueOf(seats));
        fullValue.setText(String.valueOf(full));
    }

    private boolean matchesFilter(CourseSection section, String filter) {
        if (filter.isEmpty()) {
            return true;
        }
        String code = section.getCourse().getCourseCode().toLowerCase(Locale.ROOT);
        String name = section.getCourse().getCourseName().toLowerCase(Locale.ROOT);
        String instructor = section.getInstructor().getName().toLowerCase(Locale.ROOT);
        return code.contains(filter) || name.contains(filter) || instructor.contains(filter);
    }

    private HBox sectionRow(CourseSection section, int seatsLeft) {
        Label course = UiKit.columnLabel(
                section.getCourse().getCourseCode()
                        + " - " + section.getCourse().getCourseName()
                        + " (" + section.getCourse().getCreditHours() + " cr, L"
                        + section.getCourse().getCourseLevel() + ")",
                COL_COURSE);
        course.setFont(UiKit.textFont(javafx.scene.text.FontWeight.SEMI_BOLD, 13));
        HBox.setHgrow(course, Priority.ALWAYS);

        Label schedule = UiKit.columnLabel(
                UiKit.formatMeetings(section, ", ", "TBA"), COL_SCHEDULE);
        HBox.setHgrow(schedule, Priority.ALWAYS);

        Label status = UiKit.softPill(seatsLeft <= 0 ? "FULL" : "Open",
                seatsLeft <= 0 ? UiKit.RED : UiKit.GREEN);
        HBox statusCell = new HBox(status);
        statusCell.setPrefWidth(COL_STATUS);
        statusCell.setMinWidth(COL_STATUS);
        statusCell.setAlignment(Pos.CENTER_LEFT);

        HBox row = new HBox(12,
                course,
                UiKit.columnLabel(String.valueOf(section.getSectionNo()), COL_SECTION),
                UiKit.columnLabel(section.getInstructor().getName(), COL_INSTRUCTOR),
                schedule,
                UiKit.columnLabel(Math.max(0, seatsLeft) + " / " + section.getCapacity(), COL_SEATS),
                statusCell);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(12, 16, 12, 16));
        return row;
    }
}
