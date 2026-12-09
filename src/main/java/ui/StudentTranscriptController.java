package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import model.Enrollment;
import model.Student;
import service.ReportService.SemesterSummary;
import service.ReportService.Transcript;

public class StudentTranscriptController {

    @FXML
    private Label cgpaValue;

    @FXML
    private Label earnedValue;

    @FXML
    private ScrollPane transcriptListScroll;

    private RowTable transcriptList;

    public void init(AppContext context, Student student) {
        transcriptList = new RowTable(transcriptListScroll);
        transcriptList.setSelectable(false);
        transcriptList.setColumns(new String[] {"CODE", "COURSE", "CREDITS", "GRADE / STATUS"},
                new double[] {2, 6, 1.5, 2.5});
        try {
            Transcript transcript = context.getReports().transcript(student);
            for (SemesterSummary summary : transcript.getSemesters()) {
                transcriptList.addGroup(summary.getSemester() + "  |  GPA "
                        + UiKit.formatGpa(summary.getGpa())
                        + "  |  " + summary.getRegisteredCredits() + " credits");
                for (Enrollment enrollment : summary.getEnrollments()) {
                    String grade = enrollment.getGrade() == null
                            ? enrollment.getStatus().toString()
                            : enrollment.getGrade().toString();
                    transcriptList.addRow(new String[] {
                            enrollment.getCourseSection().getCourse().getCourseCode(),
                            enrollment.getCourseSection().getCourse().getCourseName(),
                            String.valueOf(enrollment.getCourseSection().getCourse().getCreditHours()),
                            grade});
                }
            }
            if (transcript.getSemesters().isEmpty()) {
                transcriptList.showEmpty("No active or completed courses on your transcript yet.");
            }
            cgpaValue.setText(UiKit.formatGpa(transcript.getCgpa()));
            earnedValue.setText(String.valueOf(transcript.getEarnedCredits()));
        } catch (Exception ex) {
            transcriptList.showEmpty("Could not generate transcript: " + UiKit.friendlyError(ex));
            cgpaValue.setText("0.00");
            earnedValue.setText("0");
        }
    }
}
