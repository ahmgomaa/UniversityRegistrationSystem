package ui;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.stage.FileChooser;
import model.CourseSection;
import model.Enrollment;
import model.MeetingTime;
import model.Semester;
import model.Student;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class StudentScheduleController {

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

    private static final class ScheduleSlot {
        final DayOfWeek day;
        final LocalTime start;
        final String dayText;
        final String timeText;
        final String courseText;
        final String sectionNo;
        final String room;
        final String instructor;
        final String status;

        ScheduleSlot(DayOfWeek day, LocalTime start, String dayText, String timeText,
                     String courseText, String sectionNo, String room,
                     String instructor, String status) {
            this.day = day;
            this.start = start;
            this.dayText = dayText;
            this.timeText = timeText;
            this.courseText = courseText;
            this.sectionNo = sectionNo;
            this.room = room;
            this.instructor = instructor;
            this.status = status;
        }
    }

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
    private Student student;
    private boolean ready;

    public void init(AppContext context, Student student) {
        this.context = context;
        this.student = student;
        this.scheduleTable = new RowTable(scheduleListScroll);
        this.scheduleTable.setSelectable(false);
        this.scheduleTable.setColumns(
                new String[] {"DAY", "TIME", "COURSE", "SEC", "ROOM", "INSTRUCTOR", "STATUS"},
                new double[] {1.6, 1.8, 3.2, 0.8, 1.1, 2.0, 1.4});
        UiKit.clearStatus(statusLabel);

        try {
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
    private void onExportReceipt() {
        Semester semester = semesterBox.getValue();
        if (semester == null) {
            UiKit.showStatus(statusLabel, false, "Select a semester first.");
            return;
        }
        try {
            String receipt = context.getReports().buildRegistrationReceipt(
                    student, semester, LocalDateTime.now());
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Save Registration Receipt");
            chooser.setInitialFileName(student.getUserId() + "_" + semester.getSemesterId() + "_receipt.txt");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Text Files (*.txt)", "*.txt"));
            File file = chooser.showSaveDialog(scheduleListScroll.getScene().getWindow());
            if (file != null) {
                try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
                    writer.write(receipt);
                }
                UiKit.showStatus(statusLabel, true, "Saved receipt to " + file.getName());
            }
        } catch (Exception ex) {
            UiKit.showStatus(statusLabel, false, UiKit.friendlyError(ex));
        }
    }

    private void refresh() {
        scheduleTable.clear();
        Semester semester = semesterBox.getValue();
        if (semester == null) {
            summaryLabel.setText("");
            scheduleTable.showEmpty("No semesters available.");
            return;
        }
        int registeredCredits = student.getAcademicRecord().getRegisteredCredits(semester);
        int maxCredits = student.getAcademicStatus() == AcademicStatus.PROBATION
                ? student.getProgram().getProbationMaxCredits()
                : student.getProgram().getMaxCreditsPerSemester();
        summaryLabel.setText("Credit load for " + semester + ": "
                + registeredCredits + " / " + maxCredits + " credits ("
                + student.getAcademicStatus() + ")");

        ArrayList<ScheduleSlot> slots = new ArrayList<ScheduleSlot>();
        for (Enrollment e : student.getAcademicRecord().getEnrollmentsInSemester(semester)) {
            if (e.getStatus() != EnrollmentStatus.ENROLLED
                    && e.getStatus() != EnrollmentStatus.PENDING) {
                continue;
            }
            CourseSection sec = e.getCourseSection();
            String courseText = sec.getCourse().getCourseCode() + " - " + sec.getCourse().getCourseName();
            if (sec.getMeetings().isEmpty()) {
                slots.add(new ScheduleSlot(DayOfWeek.SUNDAY, LocalTime.MAX, "TBA", "TBA",
                        courseText, sec.getSectionNo(), "TBA",
                        sec.getInstructor().getName(), e.getStatus().name()));
            } else {
                for (MeetingTime m : sec.getMeetings()) {
                    slots.add(new ScheduleSlot(
                            m.getDay(),
                            m.getStartTime(),
                            m.getDay().name(),
                            m.getStartTime() + "-" + m.getEndTime(),
                            courseText,
                            sec.getSectionNo(),
                            m.getRoom(),
                            sec.getInstructor().getName(),
                            e.getStatus().name()));
                }
            }
        }

        Collections.sort(slots, new ScheduleSlotComparator());

        for (ScheduleSlot slot : slots) {
            scheduleTable.addRow(new String[] {
                    slot.dayText, slot.timeText, slot.courseText,
                    slot.sectionNo, slot.room, slot.instructor, slot.status});
        }
        if (slots.isEmpty()) {
            scheduleTable.showEmpty("No active or pending classes in " + semester + ".");
        }
    }

    private static int sundayFirstOrder(DayOfWeek day) {
        return day == DayOfWeek.SUNDAY ? 0 : day.getValue();
    }
}
