package ui;

import data.DataAccessException;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import model.CourseSection;
import model.MeetingTime;
import model.Semester;

import java.util.ArrayList;

public class BrowseController {

    private static final double COL_COURSE = 240;
    private static final double COL_SECTION = 55;
    private static final double COL_INSTRUCTOR = 140;
    private static final double COL_SCHEDULE = 260;
    private static final double COL_SEATS = 75;
    private static final double COL_STATUS = 75;

    @FXML
    private Label sectionsValue;

    @FXML
    private Label seatsValue;

    @FXML
    private Label fullValue;

    @FXML
    private ComboBox<Semester> semesterBox;

    @FXML
    private VBox table;

    @FXML
    private HBox headerRow;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private JavaFxApp app;
    private boolean ready;

    public void init(AppContext context, JavaFxApp app) {
        this.context = context;
        this.app = app;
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
        } catch (DataAccessException | IllegalArgumentException ex) {
            ready = true;
            showLoadFailure(ex);
        } catch (Exception ex) {
            ready = true;
            showLoadFailure(ex);
        }
    }

    private void showLoadFailure(Exception ex) {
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
        try {
            Semester semester = semesterBox.getValue();
            ArrayList<CourseSection> sections = new ArrayList<>();
            if (semester != null) {
                sections.addAll(context.getSections().findBySemester(semester));
            }

            table.getChildren().setAll(headerRow);
            int full = 0;
            int seats = 0;
            for (CourseSection section : sections) {
                int left = seatsLeft(context, section);
                if (left <= 0) {
                    full++;
                } else {
                    seats += left;
                }
                table.getChildren().add(UiKit.separator());
                table.getChildren().add(sectionRow(section, left));
            }
            if (sections.isEmpty()) {
                table.getChildren().add(UiKit.separator());
                table.getChildren().add(UiKit.emptyState("No sections offered in this semester."));
            }

            sectionsValue.setText(String.valueOf(sections.size()));
            seatsValue.setText(String.valueOf(seats));
            fullValue.setText(String.valueOf(full));
        } catch (DataAccessException | IllegalArgumentException ex) {
            showLoadFailure(ex);
        } catch (Exception ex) {
            showLoadFailure(ex);
        }
    }

    private HBox sectionRow(CourseSection section, int seatsLeft) {
        Label course = UiKit.columnLabel(
                section.getCourse().getCourseCode()
                        + " — " + section.getCourse().getCourseName()
                        + " (" + section.getCourse().getCreditHours() + " cr)",
                COL_COURSE);
        course.setFont(UiKit.textFont(javafx.scene.text.FontWeight.SEMI_BOLD, 13));
        HBox.setHgrow(course, Priority.ALWAYS);

        StringBuilder times = new StringBuilder();
        for (MeetingTime meeting : section.getMeetings()) {
            if (times.length() > 0) {
                times.append(", ");
            }
            times.append(meeting);
        }
        Label schedule = UiKit.columnLabel(
                times.length() == 0 ? "TBA" : times.toString(), COL_SCHEDULE);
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

    public static int seatsLeft(AppContext context, CourseSection section) {
        int taken = 0;
        for (model.Student student : context.getStudents().findAll()) {
            for (model.Enrollment enrollment
                    : student.getAcademicRecord().getEnrollments()) {
                if (enrollment.getCourseSection().equals(section)
                        && enrollment.getStatus()
                                == model.enums.EnrollmentStatus.ENROLLED) {
                    taken++;
                }
            }
        }
        return section.getCapacity() - taken;
    }

    public static String describeWithSeats(AppContext context, CourseSection section) {
        int left = seatsLeft(context, section);
        String seats = left <= 0 ? "FULL" : left + " seats left";
        return (left <= 0 ? "[FULL] " : "") + describe(section) + "  •  " + seats;
    }

    public static String describe(CourseSection section) {
        StringBuilder text = new StringBuilder();
        text.append(section.getCourse().getCourseCode())
                .append(" — ").append(section.getCourse().getCourseName())
                .append(" (").append(section.getCourse().getCreditHours()).append(" credits)")
                .append("  •  Section ").append(section.getSectionNo())
                .append("  •  ").append(section.getInstructor().getName())
                .append("  •  Capacity ").append(section.getCapacity());
        for (MeetingTime meeting : section.getMeetings()) {
            text.append("  •  ").append(meeting);
        }
        return text.toString();
    }
}
