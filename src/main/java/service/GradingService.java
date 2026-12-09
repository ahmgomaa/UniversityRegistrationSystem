package service;

import data.StudentRepository;
import model.AcademicStaff;
import model.CourseSection;
import model.Enrollment;
import model.Grade;
import model.Instructor;
import model.Notification;
import model.Program;
import model.Student;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import model.enums.LetterGrade;
import model.enums.StaffRole;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

public class GradingService {

    private final InAppNotificationService notificationService;
    private final StudentRepository studentRepository;

    public GradingService(InAppNotificationService notificationService,
                          StudentRepository studentRepository) {
        this.notificationService = notificationService;
        this.studentRepository = studentRepository;
    }

    public static class RosterEntry {

        private final Student student;
        private final Enrollment enrollment;

        public RosterEntry(Student student, Enrollment enrollment) {
            this.student = student;
            this.enrollment = enrollment;
        }

        public Student getStudent() {
            return student;
        }

        public Enrollment getEnrollment() {
            return enrollment;
        }
    }

    public static class SectionStats {

        private final int totalStudents;
        private final int enrolledCount;
        private final int gradedCount;
        private final int withdrawnCount;
        private final int passedCount;
        private final int failedCount;
        private final double averageScore;
        private final int highestScore;
        private final int lowestScore;
        private final double passRate;
        private final int[] letterCounts;

        public SectionStats(int totalStudents, int enrolledCount, int gradedCount,
                            int withdrawnCount, int passedCount, int failedCount,
                            double averageScore, int highestScore, int lowestScore,
                            double passRate, int[] letterCounts) {
            this.totalStudents = totalStudents;
            this.enrolledCount = enrolledCount;
            this.gradedCount = gradedCount;
            this.withdrawnCount = withdrawnCount;
            this.passedCount = passedCount;
            this.failedCount = failedCount;
            this.averageScore = averageScore;
            this.highestScore = highestScore;
            this.lowestScore = lowestScore;
            this.passRate = passRate;
            this.letterCounts = letterCounts;
        }

        public int getTotalStudents() { return totalStudents; }
        public int getEnrolledCount() { return enrolledCount; }
        public int getGradedCount() { return gradedCount; }
        public int getWithdrawnCount() { return withdrawnCount; }
        public int getPassedCount() { return passedCount; }
        public int getFailedCount() { return failedCount; }
        public double getAverageScore() { return averageScore; }
        public int getHighestScore() { return highestScore; }
        public int getLowestScore() { return lowestScore; }
        public double getPassRate() { return passRate; }
        public int[] getLetterCounts() { return letterCounts.clone(); }
    }

    public void recordGrade(Instructor instructor, Student student,
                            Enrollment enrollment, int score) {
        if (!enrollment.getCourseSection().getInstructor().equals(instructor)) {
            throw new IllegalArgumentException("Only the instructor of the section can record grades");
        }
        if (!student.getAcademicRecord().contains(enrollment)) {
            throw new IllegalArgumentException("Enrollment does not belong to this student");
        }
        if (enrollment.getStatus() != EnrollmentStatus.ENROLLED) {
            throw new IllegalStateException("Only an active enrollment can be completed, was "
                    + enrollment.getStatus());
        }
        Grade grade = new Grade(score);
        int previousLevel = student.getLevel();
        AcademicStatus nextStanding = computeStandingAfterGrade(student, enrollment, grade);
        int nextLevel = computeLevelAfterGrade(student, enrollment, grade);
        Notification gradeNotif = notificationService.build(student,
                "Grade recorded for " + enrollment.getCourseSection().getCourse().getCourseCode());
        Notification standingNotif = nextStanding != student.getAcademicStatus()
                ? notificationService.build(student, "Academic standing updated to " + nextStanding)
                : null;
        Notification levelNotif = nextLevel > previousLevel
                ? notificationService.build(student,
                        "Advanced from Level " + previousLevel + " to Level " + nextLevel
                                + " (max " + student.getProgram().maxCreditsFor(nextStanding, nextLevel)
                                + " credits/semester)")
                : null;

        studentRepository.recordGradeTransactionally(
                student, enrollment, grade, nextStanding, gradeNotif, standingNotif, levelNotif,
                notificationService.getRepository());
    }

    private int computeLevelAfterGrade(Student student, Enrollment target, Grade grade) {
        int earned = student.getAcademicRecord().getEarnedCredits();
        if (grade.isPassed()
                && !student.getAcademicRecord().hasPassed(target.getCourseSection().getCourse())) {
            earned += target.getCourseSection().getCourse().getCreditHours();
        }
        return student.getProgram().levelFor(earned);
    }

    private AcademicStatus computeStandingAfterGrade(Student student, Enrollment target, Grade grade) {
        Program program = student.getProgram();
        int credits = 0;
        double points = 0.0;
        for (Enrollment e : student.getAcademicRecord().getEnrollments()) {
            if (e.equals(target)) {
                int ch = e.getCourseSection().getCourse().getCreditHours();
                credits += ch;
                points += grade.getGradePoints() * ch;
            } else if (e.getStatus() == EnrollmentStatus.COMPLETED && e.getGrade() != null) {
                int ch = e.getCourseSection().getCourse().getCreditHours();
                credits += ch;
                points += e.getGrade().getGradePoints() * ch;
            }
        }
        double cgpa = credits == 0 ? 0.0 : points / credits;
        AcademicStatus current = student.getAcademicStatus();
        if (current == AcademicStatus.ACTIVE && cgpa < program.getProbationCGPA()) {
            return AcademicStatus.PROBATION;
        }
        if (current == AcademicStatus.PROBATION && cgpa >= program.getProbationCGPA()) {
            return AcademicStatus.ACTIVE;
        }
        return current;
    }

    public void updateStanding(Student student) {
        Program program = student.getProgram();
        double cgpa = student.getAcademicRecord().calculateCGPA();
        AcademicStatus current = student.getAcademicStatus();
        AcademicStatus next = current;

        if (current == AcademicStatus.ACTIVE && cgpa < program.getProbationCGPA()) {
            next = AcademicStatus.PROBATION;
        } else if (current == AcademicStatus.PROBATION
                && cgpa >= program.getProbationCGPA()) {
            next = AcademicStatus.ACTIVE;
        }

        if (next != current) {
            student.applyStanding(next);
            studentRepository.save(student);
            notificationService.notify(student,
                    "Academic standing updated to " + next);
        }
    }

    public ArrayList<RosterEntry> getRoster(Instructor instructor, CourseSection section) {
        if (!section.getInstructor().equals(instructor)) {
            throw new IllegalArgumentException("Only the instructor of the section can view its roster");
        }
        return buildRoster(section);
    }

    public ArrayList<RosterEntry> getRoster(AcademicStaff staff, CourseSection section) {
        if (!staff.hasRole(StaffRole.REGISTRAR)) {
            throw new IllegalArgumentException("Only a REGISTRAR can view a roster");
        }
        return buildRoster(section);
    }

    private ArrayList<RosterEntry> buildRoster(CourseSection section) {
        ArrayList<RosterEntry> roster = new ArrayList<RosterEntry>();
        for (Student s : studentRepository.findAll()) {
            for (Enrollment e : s.getAcademicRecord().getEnrollments()) {
                if (e.getCourseSection().equals(section)
                        && e.getStatus() != EnrollmentStatus.PENDING
                        && e.getStatus() != EnrollmentStatus.REJECTED) {
                    roster.add(new RosterEntry(s, e));
                }
            }
        }
        return roster;
    }

    public SectionStats computeSectionStats(Instructor instructor, CourseSection section) {
        if (section == null || !section.getInstructor().equals(instructor)) {
            throw new IllegalArgumentException("Only the instructor of the section can view its statistics");
        }
        ArrayList<RosterEntry> roster = buildRoster(section);
        int enrolledCount = 0;
        int gradedCount = 0;
        int withdrawnCount = 0;
        int passedCount = 0;
        int failedCount = 0;
        int scoreSum = 0;
        int highest = 0;
        int lowest = 100;
        int[] letterCounts = new int[LetterGrade.values().length];

        for (RosterEntry entry : roster) {
            Enrollment e = entry.getEnrollment();
            if (e.getStatus() == EnrollmentStatus.ENROLLED) {
                enrolledCount++;
            } else if (e.getStatus() == EnrollmentStatus.WITHDRAWN) {
                withdrawnCount++;
            } else if (e.getStatus() == EnrollmentStatus.COMPLETED && e.getGrade() != null) {
                gradedCount++;
                int sc = e.getGrade().getScore();
                scoreSum += sc;
                if (gradedCount == 1 || sc > highest) {
                    highest = sc;
                }
                if (gradedCount == 1 || sc < lowest) {
                    lowest = sc;
                }
                if (e.getGrade().isPassed()) {
                    passedCount++;
                } else {
                    failedCount++;
                }
                LetterGrade lg = LetterGrade.fromScore(sc);
                letterCounts[lg.ordinal()]++;
            }
        }

        double average = gradedCount == 0 ? 0.0 : ((double) scoreSum) / gradedCount;
        double passRate = gradedCount == 0 ? 0.0 : (passedCount * 100.0) / gradedCount;
        if (gradedCount == 0) {
            lowest = 0;
        }
        return new SectionStats(roster.size(), enrolledCount, gradedCount, withdrawnCount,
                passedCount, failedCount, average, highest, lowest, passRate, letterCounts);
    }

    public int sendSectionAnnouncement(Instructor instructor, CourseSection section, String message) {
        if (section == null || !section.getInstructor().equals(instructor)) {
            throw new IllegalArgumentException("Only the instructor of the section can send announcements");
        }
        String clean = message == null ? "" : message.trim();
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Announcement message must not be empty");
        }
        if (clean.length() > 400) {
            throw new IllegalArgumentException("Announcement message must not exceed 400 characters");
        }
        String fullMessage = "[Announcement - " + section.getCourse().getCourseCode()
                + " Sec " + section.getSectionNo() + "] " + clean;
        ArrayList<RosterEntry> roster = buildRoster(section);
        int sent = 0;
        for (RosterEntry entry : roster) {
            if (entry.getEnrollment().getStatus() == EnrollmentStatus.ENROLLED) {
                notificationService.notify(entry.getStudent(), fullMessage);
                sent++;
            }
        }
        if (sent == 0) {
            throw new IllegalStateException("No active ENROLLED students in this section to notify");
        }
        return sent;
    }

    public String buildRosterReport(Instructor instructor, CourseSection section, LocalDateTime generatedAt) {
        if (section == null || !section.getInstructor().equals(instructor)) {
            throw new IllegalArgumentException("Only the instructor of the section can export its roster");
        }
        LocalDateTime ts = generatedAt == null ? LocalDateTime.now().withNano(0) : generatedAt.withNano(0);
        ArrayList<RosterEntry> roster = buildRoster(section);
        SectionStats stats = computeSectionStats(instructor, section);

        StringBuffer sb = new StringBuffer();
        sb.append("=================================================================\n");
        sb.append("                 SECTION ROSTER & GRADE REPORT                   \n");
        sb.append("=================================================================\n");
        sb.append("Generated  : ").append(ts.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("Instructor : ").append(instructor.getName()).append(" (").append(instructor.getUserId()).append(")\n");
        sb.append("Course     : ").append(section.getCourse().getCourseCode()).append(" - ")
                .append(section.getCourse().getCourseName()).append("\n");
        sb.append("Section    : ").append(section.getSectionNo())
                .append(" (").append(section.getSemester()).append(")\n");
        sb.append("-----------------------------------------------------------------\n");

        if (roster.isEmpty()) {
            sb.append("No students in this section.\n");
        } else {
            for (int i = 0; i < roster.size(); i++) {
                RosterEntry entry = roster.get(i);
                Student st = entry.getStudent();
                Enrollment en = entry.getEnrollment();
                String gradeText = en.getGrade() == null ? en.getStatus().name() : en.getGrade().toString();
                sb.append(String.format("%d. %-8s %-28s %s\n",
                        i + 1, st.getUserId(), st.getName(), gradeText));
            }
        }
        sb.append("-----------------------------------------------------------------\n");
        sb.append("Total Roster : ").append(stats.getTotalStudents())
                .append(" | Active: ").append(stats.getEnrolledCount())
                .append(" | Graded: ").append(stats.getGradedCount())
                .append(" | Withdrawn: ").append(stats.getWithdrawnCount()).append("\n");
        sb.append(String.format("Average Score: %.2f | Pass Rate: %.1f%% | High: %d | Low: %d\n",
                stats.getAverageScore(), stats.getPassRate(),
                stats.getHighestScore(), stats.getLowestScore()));
        sb.append("Grade Counts : ");
        LetterGrade[] letters = LetterGrade.values();
        int[] counts = stats.getLetterCounts();
        for (int i = 0; i < letters.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(letters[i].display()).append("=").append(counts[i]);
        }
        sb.append("\n=================================================================\n");
        return sb.toString();
    }
}
