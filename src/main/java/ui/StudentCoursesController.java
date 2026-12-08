package ui;

import data.DataAccessException;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import model.CourseSection;
import model.Enrollment;
import model.Student;
import model.enums.EnrollmentStatus;
import model.exceptions.RegistrationException;

import java.time.LocalDate;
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
                new String[] {"CODE", "COURSE", "SECTION", "SEMESTER", "STATUS", "GRADE"},
                new double[] {1.8, 4.2, 1.4, 2.0, 2.0, 1.8});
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
            context.getRegistration().withdraw(student, enrollment, LocalDate.now());
            if (SaveCheck.enrollmentSaved(student.getUserId(),
                    enrollment.getCourseSection().getSectionId(), "WITHDRAWN")) {
                String okMsg = currentStatus == EnrollmentStatus.PENDING
                        ? "Cancelled pending registration request for " + code + "."
                        : "Withdrawn from " + code + ". Your seat has been released.";
                show(okMsg, true);
            } else {
                enrollment.restoreState(currentStatus, null, null);
                show("The change could not be verified in the database. Please try again.", false);
            }
        } catch (RegistrationException ex) {
            UiKit.showStatus(statusLabel, false, ruleText("Withdrawal failed", ex));
        } catch (DataAccessException | IllegalArgumentException ex) {
            if (enrollment.getStatus() == EnrollmentStatus.WITHDRAWN
                    && !SaveCheck.enrollmentSaved(student.getUserId(),
                            enrollment.getCourseSection().getSectionId(), "WITHDRAWN")) {
                enrollment.restoreState(currentStatus, null, null);
            }
            show(UiKit.friendlyError(ex), false);
        } catch (Exception ex) {
            if (enrollment.getStatus() == EnrollmentStatus.WITHDRAWN
                    && !SaveCheck.enrollmentSaved(student.getUserId(),
                            enrollment.getCourseSection().getSectionId(), "WITHDRAWN")) {
                enrollment.restoreState(currentStatus, null, null);
            }
            show(UiKit.friendlyError(ex), false);
        }
    }

    static String ruleText(String heading, RegistrationException ex) {
        StringBuilder text = new StringBuilder(heading + ":\n");
        ArrayList<String> errors = ex.getErrors();
        for (int i = 0; i < errors.size(); i++) {
            if (i > 0) {
                text.append("\n");
            }
            text.append("• ").append(errors.get(i));
        }
        return text.toString();
    }
}
