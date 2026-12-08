package ui;

import data.DataAccessException;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import model.AcademicStaff;
import model.CourseSection;
import model.Enrollment;
import model.Student;
import model.enums.EnrollmentStatus;
import model.enums.StaffRole;
import model.exceptions.RegistrationException;
import model.exceptions.UnauthorizedActionException;
import service.RegistrationService.PendingRequest;

import java.util.ArrayList;

public class StaffApprovalsController {

    @FXML
    private ScrollPane requestsListScroll;

    private RowTable requestsList;

    @FXML
    private TextField reasonField;

    @FXML
    private Button approveButton;

    @FXML
    private Button rejectButton;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private AcademicStaff staff;
    private ArrayList<PendingRequest> requests = new ArrayList<>();

    public void init(AppContext context, AcademicStaff staff) {
        this.requestsList = new RowTable(requestsListScroll);
        this.context = context;
        this.staff = staff;
        UiKit.clearStatus(statusLabel);

        requestsList.setColumns(
                new String[] {"STUDENT", "ID", "COURSE", "SECTION", "SEMESTER", "REQUESTED"},
                new double[] {2.8, 1.8, 3.4, 1.2, 1.8, 2.0});

        if (staff == null || !staff.hasRole(StaffRole.ADVISOR)) {
            requestsList.showEmpty("Advisor role required to review registration requests.");
            approveButton.setDisable(true);
            rejectButton.setDisable(true);
            reasonField.setDisable(true);
            UiKit.showStatus(statusLabel, false, "Only an ADVISOR can review registration requests.");
            return;
        }

        refresh(null, false);
    }

    private void refresh(String message, boolean ok) {
        requestsList.clear();
        requests = new ArrayList<>();
        try {
            requests = context.getRegistration().getPendingRequests(staff);
            for (PendingRequest req : requests) {
                Student student = req.getStudent();
                Enrollment enrollment = req.getEnrollment();
                CourseSection section = enrollment.getCourseSection();
                requestsList.addRow(new String[] {
                        student.getName(),
                        student.getUserId(),
                        section.getCourse().getCourseCode() + " — " + section.getCourse().getCourseName(),
                        String.valueOf(section.getSectionNo()),
                        section.getSemester().toString(),
                        enrollment.getEnrolledOn().toString()
                });
            }
            if (requests.isEmpty()) {
                requestsList.showEmpty("No pending registration requests.");
            }
        } catch (UnauthorizedActionException ex) {
            requestsList.showEmpty(ex.getMessage());
            UiKit.showStatus(statusLabel, false, ex.getMessage());
            return;
        } catch (DataAccessException | IllegalArgumentException ex) {
            requestsList.showEmpty("Could not load pending requests.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
            return;
        } catch (Exception ex) {
            requestsList.showEmpty("Could not load pending requests.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
            return;
        }

        UiKit.clearStatus(statusLabel);
        if (message != null) {
            UiKit.showStatus(statusLabel, ok, message);
        }
    }

    @FXML
    private void onApprove() {
        PendingRequest selected = selectedRequest();
        if (selected == null) {
            return;
        }
        Student student = selected.getStudent();
        Enrollment enrollment = selected.getEnrollment();
        CourseSection section = enrollment.getCourseSection();
        try {
            context.getRegistration().approveRegistration(staff, student, enrollment);
            if (SaveCheck.enrollmentSaved(student.getUserId(), section.getSectionId(), "ENROLLED")) {
                refresh("Approved " + student.getName() + " for "
                        + section.getCourse().getCourseCode()
                        + " section " + section.getSectionNo() + ".", true);
            } else {
                enrollment.restoreState(EnrollmentStatus.PENDING, null, null);
                refresh("Approval could not be verified in the database. Please try again.", false);
            }
        } catch (UnauthorizedActionException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (RegistrationException ex) {
            UiKit.showStatus(statusLabel, false,
                    StudentCoursesController.ruleText("Approval failed", ex));
        } catch (DataAccessException | IllegalArgumentException ex) {
            if (enrollment.getStatus() == EnrollmentStatus.ENROLLED
                    && !SaveCheck.enrollmentSaved(student.getUserId(), section.getSectionId(), "ENROLLED")) {
                enrollment.restoreState(EnrollmentStatus.PENDING, null, null);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            if (enrollment.getStatus() == EnrollmentStatus.ENROLLED
                    && !SaveCheck.enrollmentSaved(student.getUserId(), section.getSectionId(), "ENROLLED")) {
                enrollment.restoreState(EnrollmentStatus.PENDING, null, null);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onReject() {
        PendingRequest selected = selectedRequest();
        if (selected == null) {
            return;
        }
        Student student = selected.getStudent();
        Enrollment enrollment = selected.getEnrollment();
        CourseSection section = enrollment.getCourseSection();
        String reason = reasonField.getText();
        try {
            context.getRegistration().rejectRegistration(staff, student, enrollment, reason);
            if (SaveCheck.enrollmentSaved(student.getUserId(), section.getSectionId(), "REJECTED")) {
                reasonField.clear();
                refresh("Rejected " + student.getName() + "'s request for "
                        + section.getCourse().getCourseCode()
                        + " section " + section.getSectionNo() + ".", true);
            } else {
                enrollment.restoreState(EnrollmentStatus.PENDING, null, null);
                refresh("Rejection could not be verified in the database. Please try again.", false);
            }
        } catch (UnauthorizedActionException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (RegistrationException ex) {
            UiKit.showStatus(statusLabel, false,
                    StudentCoursesController.ruleText("Rejection failed", ex));
        } catch (DataAccessException | IllegalArgumentException ex) {
            if (enrollment.getStatus() == EnrollmentStatus.REJECTED
                    && !SaveCheck.enrollmentSaved(student.getUserId(), section.getSectionId(), "REJECTED")) {
                enrollment.restoreState(EnrollmentStatus.PENDING, null, null);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            if (enrollment.getStatus() == EnrollmentStatus.REJECTED
                    && !SaveCheck.enrollmentSaved(student.getUserId(), section.getSectionId(), "REJECTED")) {
                enrollment.restoreState(EnrollmentStatus.PENDING, null, null);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private PendingRequest selectedRequest() {
        int index = requestsList.getSelectedIndex();
        if (index < 0 || index >= requests.size()) {
            UiKit.showStatus(statusLabel, false, "Select a pending request from the table first.");
            return null;
        }
        return requests.get(index);
    }
}
