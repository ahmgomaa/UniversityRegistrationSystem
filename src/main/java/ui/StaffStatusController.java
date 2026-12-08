package ui;

import data.DataAccessException;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import model.AcademicStaff;
import model.Student;
import model.enums.AcademicStatus;
import model.enums.StaffRole;
import model.exceptions.UnauthorizedActionException;

public class StaffStatusController {

    @FXML
    private ComboBox<Student> studentBox;

    @FXML
    private ComboBox<AcademicStatus> statusBox;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private AcademicStaff staff;

    public void init(AppContext context, AcademicStaff staff, Student selected) {
        this.context = context;
        this.staff = staff;
        UiKit.clearStatus(statusLabel);
        statusBox.setItems(FXCollections.observableArrayList(AcademicStatus.values()));

        try {
            studentBox.setItems(FXCollections.observableArrayList(
                    context.getStudents().findAll()));
            if (selected != null) {
                studentBox.setValue(selected);
                statusBox.setValue(selected.getAcademicStatus());
            }
        } catch (DataAccessException | IllegalArgumentException ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }

        if (staff == null || !staff.hasRole(StaffRole.REGISTRAR)) {
            UiKit.showStatus(statusLabel, false, "Only a REGISTRAR can change academic status.");
        }
    }

    @FXML
    private void onStudentChosen() {
        Student student = studentBox.getValue();
        if (student != null && statusBox.getValue() == null) {
            statusBox.setValue(student.getAcademicStatus());
        }
    }

    @FXML
    private void onUpdate() {
        Student student = studentBox.getValue();
        AcademicStatus newStatus = statusBox.getValue();
        if (student == null || newStatus == null) {
            UiKit.showStatus(statusLabel, false, "Select both a student and a new academic status first.");
            return;
        }
        AcademicStatus previousStatus = student.getAcademicStatus();
        try {
            student.updateAcademicStatus(staff, newStatus);
            context.getStudents().save(student);
            String advisorId = student.getAdvisor() == null
                    ? null : student.getAdvisor().getUserId();
            if (SaveCheck.studentSaved(student.getUserId(),
                    newStatus.name(), advisorId)) {
                UiKit.showStatus(statusLabel, true, "Updated status for "
                        + student.getName() + " to " + newStatus + ".");
            } else {
                student.applyStanding(previousStatus);
                UiKit.showStatus(statusLabel, false,
                        "The status update could not be verified in the database. Please try again.");
            }
        } catch (IllegalArgumentException | UnauthorizedActionException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (DataAccessException ex) {
            student.applyStanding(previousStatus);
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            student.applyStanding(previousStatus);
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }
}
