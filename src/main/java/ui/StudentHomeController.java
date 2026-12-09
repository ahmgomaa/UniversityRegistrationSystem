package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import model.CourseSection;
import model.Enrollment;
import model.Student;
import model.enums.EnrollmentStatus;

public class StudentHomeController {

    @FXML
    private Label titleLabel;

    @FXML
    private Label identityLabel;

    @FXML
    private Label standingLabel;

    @FXML
    private Label cgpaValue;

    @FXML
    private Label creditsValue;

    @FXML
    private ProgressBar creditsProgress;

    @FXML
    private Label unreadValue;

    @FXML
    private ScrollPane coursesListScroll;

    @FXML
    private Label statusLabel;

    private RowTable coursesList;

    private StudentController parent;

    public void init(AppContext context, Student student, StudentController parent) {
        coursesList = new RowTable(coursesListScroll);
        this.parent = parent;
        UiKit.clearStatus(statusLabel);

        int unread = 0;
        try {
            unread = context.getNotifications().getInbox(student).size();
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }

        double cgpa = student.getAcademicRecord().calculateCGPA();
        int earned = student.getAcademicRecord().getEarnedCredits();
        int required = student.getProgram().getTotalCreditsRequired();
        String advisorText = student.getAdvisor() == null
                ? "Unassigned" : student.getAdvisor().getName();
        int currentLevel = student.getLevel();
        int totalLevels = student.getProgram().getNumberOfLevels();
        int creditsToNext = student.getCreditsToNextLevel();
        String levelText = "Level " + currentLevel + " of " + totalLevels;
        if (currentLevel < totalLevels && creditsToNext > 0) {
            levelText += " (" + creditsToNext + " cr to Level " + (currentLevel + 1) + ")";
        } else if (currentLevel >= totalLevels) {
            levelText += " (Max level)";
        }

        titleLabel.setText("Welcome, " + student.getName());
        identityLabel.setText(student.getName() + "  |  " + student.getUserId()
                + "  |  " + student.getProgram().getName());
        standingLabel.setText("Academic status: " + student.getAcademicStatus()
                + "  |  " + levelText
                + "  |  Max " + student.getMaxCreditsForCurrentStanding() + " cr/sem"
                + "  |  Advisor: " + advisorText);
        cgpaValue.setText(UiKit.formatGpa(cgpa));
        creditsValue.setText(earned + " / " + required);
        creditsProgress.setProgress(required == 0 ? 0 : Math.min(1.0, (double) earned / required));
        unreadValue.setText(String.valueOf(unread));
        unreadValue.getStyleClass().removeAll("orange-text", "gray-text");
        unreadValue.getStyleClass().add(unread > 0 ? "orange-text" : "gray-text");

        coursesList.setSelectable(false);
        coursesList.setColumns(new String[] {"CODE", "COURSE", "SECTION", "SCHEDULE", "CREDITS", "STATUS"},
                new double[] {1.6, 3.6, 1.1, 3.6, 1.2, 1.6});
        int shown = 0;
        for (Enrollment enrollment : student.getAcademicRecord().getEnrollments()) {
            if (enrollment.getStatus() == EnrollmentStatus.ENROLLED
                    || enrollment.getStatus() == EnrollmentStatus.PENDING) {
                CourseSection section = enrollment.getCourseSection();
                coursesList.addRow(new String[] {section.getCourse().getCourseCode(),
                        section.getCourse().getCourseName(),
                        String.valueOf(section.getSectionNo()),
                        UiKit.formatMeetings(section, ", ", "TBA"),
                        String.valueOf(section.getCourse().getCreditHours()),
                        enrollment.getStatus().toString()});
                shown++;
            }
        }
        if (shown == 0) {
            coursesList.showEmpty("You have no active or pending courses this semester.");
        }
        int tableRows = shown == 0 ? 1 : Math.min(shown, 6);
        double tableHeight = Math.max(120, 42 + 42 * tableRows);
        coursesListScroll.setPrefHeight(tableHeight);
        coursesListScroll.setMaxHeight(tableHeight);
    }

    @FXML
    private void onRegister() {
        parent.showRegister();
    }
}
