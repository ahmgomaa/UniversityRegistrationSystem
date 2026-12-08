package ui;

import data.DataAccessException;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import model.AcademicStaff;
import model.Student;
import model.enums.StaffRole;

import java.util.ArrayList;

public class StaffAdvisorController {

    @FXML
    private ComboBox<Student> studentBox;

    @FXML
    private ComboBox<AcademicStaff> advisorBox;

    @FXML
    private Label statusLabel;

    private AppContext context;

    public void init(AppContext context, Student selected) {
        this.context = context;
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
        } catch (DataAccessException | IllegalArgumentException ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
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
        AcademicStaff previousAdvisor = student.getAdvisor();
        try {
            student.assignAdvisor(advisor);
            context.getStudents().save(student);
            if (SaveCheck.studentSaved(student.getUserId(),
                    student.getAcademicStatus().name(), advisor.getUserId())) {
                UiKit.showStatus(statusLabel, true, "Assigned " + advisor.getName()
                        + " (" + advisor.getUserId() + ") to " + student.getName() + ".");
            } else {
                if (previousAdvisor != null) {
                    student.assignAdvisor(previousAdvisor);
                }
                UiKit.showStatus(statusLabel, false,
                        "The advisor assignment could not be verified in the database. Please try again.");
            }
        } catch (IllegalArgumentException ex) {
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (DataAccessException ex) {
            if (previousAdvisor != null) {
                student.assignAdvisor(previousAdvisor);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            if (previousAdvisor != null) {
                student.assignAdvisor(previousAdvisor);
            }
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }
}
