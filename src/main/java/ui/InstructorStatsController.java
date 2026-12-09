package ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.stage.FileChooser;
import model.CourseSection;
import model.Instructor;
import model.enums.LetterGrade;
import service.GradingService.SectionStats;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;

public class InstructorStatsController {

    @FXML
    private Button exportButton;

    @FXML
    private ComboBox<CourseSection> sectionBox;

    @FXML
    private Label averageValue;

    @FXML
    private Label passRateValue;

    @FXML
    private Label rangeValue;

    @FXML
    private Label countsValue;

    @FXML
    private ScrollPane distListScroll;

    @FXML
    private Label statusLabel;

    private RowTable distTable;
    private AppContext context;
    private Instructor instructor;
    private boolean ready;

    public void init(AppContext context, Instructor instructor) {
        this.context = context;
        this.instructor = instructor;
        this.distTable = new RowTable(distListScroll);
        this.distTable.setSelectable(false);
        this.distTable.setColumns(
                new String[] {"GRADE", "POINTS", "COUNT", "SHARE"},
                new double[] {1.5, 1.5, 1.5, 2.0});
        UiKit.clearStatus(statusLabel);

        try {
            ArrayList<CourseSection> mine = new ArrayList<CourseSection>();
            for (CourseSection candidate : context.getSections().findAll()) {
                if (candidate.getInstructor().equals(instructor)) {
                    mine.add(candidate);
                }
            }
            Collections.sort(mine);
            sectionBox.setItems(FXCollections.observableArrayList(mine));
            if (!mine.isEmpty()) {
                sectionBox.setValue(mine.get(0));
            }
            ready = true;
            refresh();
        } catch (Exception ex) {
            ready = true;
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onSectionChosen() {
        if (ready) {
            UiKit.clearStatus(statusLabel);
            refresh();
        }
    }

    @FXML
    private void onExportReport() {
        CourseSection section = sectionBox.getValue();
        if (section == null) {
            UiKit.showStatus(statusLabel, false, "Select a section first.");
            return;
        }
        try {
            String report = context.getGrading().buildRosterReport(
                    instructor, section, LocalDateTime.now());
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Export Section Statistics Report");
            chooser.setInitialFileName(section.getSectionId() + "_stats_report.txt");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Text Files (*.txt)", "*.txt"));
            File file = chooser.showSaveDialog(distListScroll.getScene().getWindow());
            if (file != null) {
                try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
                    writer.write(report);
                }
                UiKit.showStatus(statusLabel, true, "Exported report to " + file.getName());
            }
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void refresh() {
        distTable.clear();
        CourseSection section = sectionBox.getValue();
        if (section == null) {
            averageValue.setText("0.00");
            passRateValue.setText("0%");
            rangeValue.setText("0 / 0");
            countsValue.setText("0 / 0");
            exportButton.setDisable(true);
            distTable.showEmpty("You do not have any assigned course sections yet.");
            return;
        }
        exportButton.setDisable(false);

        try {
            SectionStats stats = context.getGrading().computeSectionStats(instructor, section);
            averageValue.setText(String.format("%.2f", stats.getAverageScore()));
            passRateValue.setText(String.format("%.1f%%", stats.getPassRate()));
            rangeValue.setText(stats.getHighestScore() + " / " + stats.getLowestScore());
            countsValue.setText(stats.getGradedCount() + " / " + stats.getEnrolledCount());

            LetterGrade[] grades = LetterGrade.values();
            int[] counts = stats.getLetterCounts();
            for (int i = 0; i < grades.length; i++) {
                double share = stats.getGradedCount() == 0
                        ? 0.0 : (counts[i] * 100.0) / stats.getGradedCount();
                distTable.addRow(new String[] {
                        grades[i].display(),
                        String.valueOf(grades[i].getPoints()),
                        String.valueOf(counts[i]),
                        String.format("%.1f%%", share)
                });
            }
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }
}
