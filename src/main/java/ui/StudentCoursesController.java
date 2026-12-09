package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import model.CourseSection;
import model.Enrollment;
import model.Student;
import model.enums.EnrollmentStatus;
import model.exceptions.RegistrationException;

import java.util.ArrayList;

public class StudentCoursesController {

    @FXML
    private Label emptyLabel;

    @FXML
    private VBox content;

    @FXML
    private ScrollPane coursesListScroll;

    private RowTable coursesList;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private Student student;
    private ArrayList<Enrollment> enrollments = new ArrayList<>();

    public void init(AppContext context, Student student) {
        coursesList = new RowTable(coursesListScroll);
        this.context = context;
        this.student = student;
        coursesList.setColumns(
                new String[] {"CODE", "COURSE", "SECTION", "SCHEDULE", "SEMESTER", "STATUS", "GRADE"},
                new double[] {1.5, 3.2, 1.1, 3.4, 1.7, 1.7, 1.5});
        show(null, false);
    }

    private void show(String message, boolean ok) {
        enrollments = student.getAcademicRecord().getEnrollments();
        coursesList.clear();
        for (Enrollment enrollment : enrollments) {
            CourseSection section = enrollment.getCourseSection();
            String grade = enrollment.getGrade() == null
                    ? "-" : enrollment.getGrade().toString();
            coursesList.addRow(new String[] {section.getCourse().getCourseCode(),
                    section.getCourse().getCourseName(),
                    String.valueOf(section.getSectionNo()),
                    UiKit.formatMeetings(section, ", ", "TBA"),
                    section.getSemester().toString(),
                    enrollment.getStatus().toString(), grade});
        }
        UiKit.clearStatus(statusLabel);
        if (message != null) {
            UiKit.showStatus(statusLabel, ok, message);
        }
        boolean empty = enrollments.isEmpty();
        emptyLabel.setVisible(empty);
        emptyLabel.setManaged(empty);
        content.setVisible(!empty);
        content.setManaged(!empty);
    }

    @FXML
    private void onWithdraw() {
        int index = coursesList.getSelectedIndex();
        if (index < 0 || index >= enrollments.size()) {
            UiKit.showStatus(statusLabel, false, "Select a course enrollment from the table first.");
            return;
        }
        Enrollment enrollment = enrollments.get(index);
        EnrollmentStatus currentStatus = enrollment.getStatus();
        if (currentStatus != EnrollmentStatus.ENROLLED
                && currentStatus != EnrollmentStatus.PENDING) {
            UiKit.showStatus(statusLabel, false,
                    "Only an ENROLLED or PENDING course can be withdrawn (current status: "
                            + currentStatus + ").");
            return;
        }
        String code = enrollment.getCourseSection().getCourse().getCourseCode();
        String name = enrollment.getCourseSection().getCourse().getCourseName();
        String confirmTitle = currentStatus == EnrollmentStatus.PENDING
                ? "Cancel registration request" : "Confirm withdrawal";
        String confirmBody = currentStatus == EnrollmentStatus.PENDING
                ? "Cancel your pending request for " + code + " — " + name
                        + ", Section " + enrollment.getCourseSection().getSectionNo() + "?"
                : "Withdraw from " + code + " — " + name + ", Section "
                        + enrollment.getCourseSection().getSectionNo()
                        + "?\nYour seat is released. This cannot be undone from the app.";
        if (!UiKit.confirm(confirmTitle, confirmBody)) {
            return;
        }
        try {
            context.getRegistration().withdraw(
                    student, student, enrollment, context.getStudents().currentDatabaseDate());
            String okMsg = currentStatus == EnrollmentStatus.PENDING
                    ? "Cancelled pending registration request for " + code + "."
                    : "Withdrawn from " + code + ". Your seat has been released.";
            show(okMsg, true);
        } catch (RegistrationException ex) {
            UiKit.showStatus(statusLabel, false, UiKit.ruleText("Withdrawal failed", ex));
        } catch (Exception ex) {
            if (enrollment.getStatus() == EnrollmentStatus.WITHDRAWN) {
                enrollment.restoreState(currentStatus, null, null);
            }
            show(UiKit.friendlyError(ex), false);
        }
    }
}
