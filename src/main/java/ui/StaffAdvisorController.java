package ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import model.AcademicStaff;
import model.Student;
import model.enums.StaffRole;
import model.exceptions.UnauthorizedActionException;

import java.util.ArrayList;

public class StaffAdvisorController {

    @FXML
    private ComboBox<Student> studentBox;

    @FXML
    private ComboBox<AcademicStaff> advisorBox;

    @FXML
    private Button assignButton;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private AcademicStaff staff;

    public void init(AppContext context, AcademicStaff staff, Student selected) {
        this.context = context;
        this.staff = staff;
        UiKit.clearStatus(statusLabel);
        try {
            studentBox.setItems(FXCollections.observableArrayList(
                    context.getStudents().findAll()));
            ArrayList<AcademicStaff> advisors = new ArrayList<>();
            for (AcademicStaff member : context.getStaff().findAll()) {
                if (member.hasRole(StaffRole.ADVISOR)) {
                    advisors.add(member);
                }
            }
            advisorBox.setItems(FXCollections.observableArrayList(advisors));
            if (selected != null) {
                studentBox.setValue(selected);
                if (selected.getAdvisor() != null) {
                    advisorBox.setValue(selected.getAdvisor());
                }
            }
            if (advisors.isEmpty()) {
                UiKit.showStatus(statusLabel, false,
                        "No academic staff members with the ADVISOR role are available.");
            }
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }

        if (staff == null || !staff.hasRole(StaffRole.REGISTRAR)) {
            assignButton.setDisable(true);
            UiKit.showStatus(statusLabel, false, "Only a REGISTRAR can assign advisors.");
        }
    }

    @FXML
    private void onStudentChosen() {
        Student student = studentBox.getValue();
        if (student != null && student.getAdvisor() != null) {
            advisorBox.setValue(student.getAdvisor());
        }
    }

    @FXML
    private void onAssign() {
        Student student = studentBox.getValue();
        AcademicStaff advisor = advisorBox.getValue();
        if (student == null || advisor == null) {
            UiKit.showStatus(statusLabel, false, "Select both a student and an advisor first.");
            return;
        }
        try {
            context.getUsers().assignAdvisor(staff, student, advisor);
            UiKit.showStatus(statusLabel, true, "Assigned " + advisor.getName()
                    + " (" + advisor.getUserId() + ") to " + student.getName() + ".");
        } catch (UnauthorizedActionException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (IllegalArgumentException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }
}
