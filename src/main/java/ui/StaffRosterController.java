package ui;

import data.DataAccessException;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import model.AcademicStaff;
import model.CourseSection;
import model.Student;
import model.enums.StaffRole;
import service.GradingService.RosterEntry;

import java.util.ArrayList;

public class StaffRosterController {

    @FXML
    private ComboBox<CourseSection> sectionBox;

    @FXML
    private ScrollPane rosterListScroll;

    private RowTable rosterList;

    @FXML
    private Label statusLabel;

    private AppContext context;
    private AcademicStaff staff;

    public void init(AppContext context, AcademicStaff staff) {
        rosterList = new RowTable(rosterListScroll);
        this.context = context;
        this.staff = staff;
        UiKit.clearStatus(statusLabel);

        rosterList.setSelectable(false);
        rosterList.setColumns(new String[] {"STUDENT", "ID", "GRADE / STATUS"},
                new double[] {4, 2, 2.5});

        if (staff == null || !staff.hasRole(StaffRole.REGISTRAR)) {
            sectionBox.setDisable(true);
            rosterList.showEmpty("Registrar role required to view section rosters.");
            UiKit.showStatus(statusLabel, false, "Only a REGISTRAR can view a roster.");
            return;
        }

        try {
            ArrayList<CourseSection> allSections = context.getSections().findAll();
            sectionBox.setItems(FXCollections.observableArrayList(allSections));
            if (allSections.isEmpty()) {
                rosterList.showEmpty("No course sections exist in the database.");
            } else {
                rosterList.showEmpty("Select a section above to view its roster.");
            }
        } catch (DataAccessException | IllegalArgumentException ex) {
            rosterList.showEmpty("Could not load course sections.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            rosterList.showEmpty("Could not load course sections.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onSectionChosen() {
        UiKit.clearStatus(statusLabel);
        CourseSection section = sectionBox.getValue();
        rosterList.clear();
        if (section == null) {
            rosterList.showEmpty("Select a section above to view its roster.");
            return;
        }
        try {
            ArrayList<RosterEntry> entries = context.getGrading().getRoster(staff, section);
            for (RosterEntry entry : entries) {
                Student student = entry.getStudent();
                String grade = entry.getEnrollment().getGrade() == null
                        ? entry.getEnrollment().getStatus().toString()
                        : entry.getEnrollment().getGrade().toString();
                rosterList.addRow(new String[] {student.getName(),
                        String.valueOf(student.getUserId()), grade});
            }
            if (entries.isEmpty()) {
                rosterList.showEmpty("No active or completed students in this section yet.");
            }
        } catch (IllegalArgumentException ex) {
            rosterList.showEmpty(ex.getMessage());
            UiKit.showStatus(statusLabel, false, ex.getMessage());
        } catch (DataAccessException ex) {
            rosterList.showEmpty("Could not load section roster.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        } catch (Exception ex) {
            rosterList.showEmpty("Could not load section roster.");
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }
}
