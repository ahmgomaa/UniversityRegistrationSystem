package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.Region;
import model.Student;
import service.GraduationService.GraduationReport;

import java.util.ArrayList;

public class StudentGraduationController {

    @FXML
    private Label line1;

    @FXML
    private Label line2;

    @FXML
    private Label line3;

    @FXML
    private Label creditsLabel;

    @FXML
    private ProgressBar creditsProgress;

    public void init(Student student, AppContext context) {
        line1.setMinHeight(Region.USE_PREF_SIZE);
        try {
            GraduationReport report = context.getGraduation().checkGraduationEligibility(student);
            int earnedCredits = student.getAcademicRecord().getEarnedCredits();
            int requiredCredits = student.getProgram().getTotalCreditsRequired();
            if (report.isEligible()) {
                line1.setText("You are eligible to graduate from "
                        + student.getProgram().getName() + ".");
                line2.setVisible(true);
                line2.setManaged(true);
                line3.setVisible(true);
                line3.setManaged(true);
                line2.setText("CGPA: " + UiKit.formatGpa(
                        student.getAcademicRecord().calculateCGPA())
                        + " (minimum " + UiKit.formatGpa(student.getProgram().getMinimumCGPA()) + ")");
                line3.setText("Earned credits: " + earnedCredits + " / " + requiredCredits);
            } else {
                ArrayList<String> items = new ArrayList<>();
                items.add("Not eligible for graduation yet:");
                items.addAll(report.getUnmetReasons());
                line1.setText(String.join("\n- ", items));
                line2.setVisible(false);
                line2.setManaged(false);
                line3.setVisible(false);
                line3.setManaged(false);
            }
            creditsLabel.setText(earnedCredits + " of " + requiredCredits + " credits earned");
            creditsProgress.setProgress(requiredCredits == 0 ? 0
                    : Math.min(1.0, (double) earnedCredits / requiredCredits));
            creditsProgress.getStyleClass().removeAll("green-progress", "orange-progress");
            creditsProgress.getStyleClass().add(
                    report.isEligible() ? "green-progress" : "orange-progress");
        } catch (Exception ex) {
            line1.setText("Could not check graduation eligibility: " + UiKit.friendlyError(ex));
            line2.setVisible(false);
            line2.setManaged(false);
            line3.setVisible(false);
            line3.setManaged(false);
        }
    }
}
