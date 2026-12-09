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
import model.MeetingTime;
import model.Semester;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class InstructorScheduleController {

    private static final class ScheduleSlot {
        final DayOfWeek day;
        final LocalTime start;
        final String dayText;
        final String timeText;
        final String courseText;
        final String sectionNo;
        final String room;
        final String enrollmentText;

        ScheduleSlot(DayOfWeek day, LocalTime start, String dayText, String timeText,
                     String courseText, String sectionNo, String room, String enrollmentText) {
            this.day = day;
            this.start = start;
            this.dayText = dayText;
            this.timeText = timeText;
            this.courseText = courseText;
            this.sectionNo = sectionNo;
            this.room = room;
            this.enrollmentText = enrollmentText;
        }
    }

    private static final class ScheduleSlotComparator implements Comparator<ScheduleSlot> {
        @Override
        public int compare(ScheduleSlot s1, ScheduleSlot s2) {
            int dayCmp = Integer.compare(sundayFirstOrder(s1.day), sundayFirstOrder(s2.day));
            if (dayCmp != 0) {
                return dayCmp;
            }
            return s1.start.compareTo(s2.start);
        }
    }

    @FXML
    private Button exportButton;

    @FXML
    private ComboBox<Semester> semesterBox;

    @FXML
    private Label summaryLabel;

    @FXML
    private ScrollPane scheduleListScroll;

    @FXML
    private Label statusLabel;

    private RowTable scheduleTable;
    private AppContext context;
    private Instructor instructor;
    private ArrayList<CourseSection> mySections = new ArrayList<CourseSection>();
    private boolean ready;

    public void init(AppContext context, Instructor instructor) {
        this.context = context;
        this.instructor = instructor;
        this.scheduleTable = new RowTable(scheduleListScroll);
        this.scheduleTable.setSelectable(false);
        this.scheduleTable.setColumns(
                new String[] {"DAY", "TIME", "COURSE", "SEC", "ROOM", "ENROLLED / CAP"},
                new double[] {1.6, 1.8, 3.4, 0.8, 1.2, 1.8});
        UiKit.clearStatus(statusLabel);

        try {
            mySections = new ArrayList<CourseSection>();
            for (CourseSection sec : context.getSections().findAll()) {
                if (sec.getInstructor().equals(instructor)) {
                    mySections.add(sec);
                }
            }
            Collections.sort(mySections);

            ArrayList<Semester> semesters = context.getSemesters().findAll();
            semesterBox.setItems(FXCollections.observableArrayList(semesters));
            Semester initial = UiKit.pickDefaultSemester(semesters);
            if (initial != null) {
                semesterBox.setValue(initial);
            }
            ready = true;
            refresh();
        } catch (Exception ex) {
            ready = true;
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    @FXML
    private void onSemesterChosen() {
        if (ready) {
            UiKit.clearStatus(statusLabel);
            refresh();
        }
    }

    @FXML
    private void onExportSchedule() {
        Semester semester = semesterBox.getValue();
        try {
            String text = context.getReports().buildInstructorSchedule(
                    instructor, mySections, semester, LocalDateTime.now());
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Export Teaching Schedule");
            String semId = semester == null ? "all" : semester.getSemesterId();
            chooser.setInitialFileName(instructor.getUserId() + "_" + semId + "_schedule.txt");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Text Files (*.txt)", "*.txt"));
            File file = chooser.showSaveDialog(scheduleListScroll.getScene().getWindow());
            if (file != null) {
                try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
                    writer.write(text);
                }
                UiKit.showStatus(statusLabel, true, "Exported schedule to " + file.getName());
            }
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void refresh() {
        scheduleTable.clear();
        Semester semester = semesterBox.getValue();
        if (semester == null) {
            summaryLabel.setText("Select a semester to view your teaching schedule.");
            scheduleTable.showEmpty("No semesters available.");
            exportButton.setDisable(true);
            return;
        }
        exportButton.setDisable(false);

        int sectionCount = 0;
        int totalEnrolled = 0;
        ArrayList<ScheduleSlot> slots = new ArrayList<ScheduleSlot>();
        for (CourseSection sec : mySections) {
            if (!sec.getSemester().equals(semester)) {
                continue;
            }
            sectionCount++;
            int enrolled = context.getRegistration().countEnrolled(sec);
            totalEnrolled += enrolled;
            String courseText = sec.getCourse().getCourseCode() + " — " + sec.getCourse().getCourseName();
            String capText = enrolled + " / " + sec.getCapacity();
            if (sec.getMeetings().isEmpty()) {
                slots.add(new ScheduleSlot(DayOfWeek.SUNDAY, LocalTime.MAX, "TBA", "TBA",
                        courseText, sec.getSectionNo(), "TBA", capText));
            } else {
                for (MeetingTime m : sec.getMeetings()) {
                    slots.add(new ScheduleSlot(
                            m.getDay(),
                            m.getStartTime(),
                            m.getDay().name(),
                            m.getStartTime() + "–" + m.getEndTime(),
                            courseText,
                            sec.getSectionNo(),
                            m.getRoom(),
                            capText));
                }
            }
        }

        summaryLabel.setText("Teaching load for " + semester + ": " + sectionCount
                + " section(s), " + totalEnrolled + " active enrolled student(s).");

        Collections.sort(slots, new ScheduleSlotComparator());
        for (ScheduleSlot slot : slots) {
            scheduleTable.addRow(new String[] {
                    slot.dayText, slot.timeText, slot.courseText,
                    slot.sectionNo, slot.room, slot.enrollmentText});
        }
        if (slots.isEmpty()) {
            scheduleTable.showEmpty("No assigned sections in " + semester + ".");
        }
    }

    private static int sundayFirstOrder(DayOfWeek day) {
        return day == DayOfWeek.SUNDAY ? 0 : day.getValue();
    }
}
