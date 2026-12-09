package service;

import model.AcademicRecord;
import model.CourseSection;
import model.Enrollment;
import model.Instructor;
import model.MeetingTime;
import model.Semester;
import model.Student;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;

public class ReportService {

    public static class SemesterSummary {

        private final Semester semester;
        private final ArrayList<Enrollment> enrollments;
        private final double gpa;
        private final int registeredCredits;

        public SemesterSummary(Semester semester, ArrayList<Enrollment> enrollments,
                               double gpa, int registeredCredits) {
            this.semester = semester;
            this.enrollments = enrollments;
            this.gpa = gpa;
            this.registeredCredits = registeredCredits;
        }

        public Semester getSemester() {
            return semester;
        }

        public ArrayList<Enrollment> getEnrollments() {
            return enrollments;
        }

        public double getGpa() {
            return gpa;
        }

        public int getRegisteredCredits() {
            return registeredCredits;
        }
    }

    public static class Transcript {

        private final Student student;
        private final ArrayList<SemesterSummary> semesters;
        private final double cgpa;
        private final int earnedCredits;

        public Transcript(Student student, ArrayList<SemesterSummary> semesters,
                          double cgpa, int earnedCredits) {
            this.student = student;
            this.semesters = semesters;
            this.cgpa = cgpa;
            this.earnedCredits = earnedCredits;
        }

        public Student getStudent() {
            return student;
        }

        public ArrayList<SemesterSummary> getSemesters() {
            return semesters;
        }

        public double getCgpa() {
            return cgpa;
        }

        public int getEarnedCredits() {
            return earnedCredits;
        }
    }

    public Transcript transcript(Student student) {
        AcademicRecord record = student.getAcademicRecord();

        ArrayList<Semester> semesters = new ArrayList<Semester>();
        for (Enrollment e : record.getEnrollments()) {
            if (e.getStatus() == EnrollmentStatus.PENDING
                    || e.getStatus() == EnrollmentStatus.REJECTED) {
                continue;
            }
            Semester sem = e.getCourseSection().getSemester();
            if (!semesters.contains(sem)) {
                semesters.add(sem);
            }
        }

        Collections.sort(semesters);

        ArrayList<SemesterSummary> summaries = new ArrayList<SemesterSummary>();
        for (Semester sem : semesters) {
            ArrayList<Enrollment> list = new ArrayList<Enrollment>();
            int credits = 0;
            for (Enrollment e : record.getEnrollmentsInSemester(sem)) {
                if (e.getStatus() == EnrollmentStatus.PENDING
                        || e.getStatus() == EnrollmentStatus.REJECTED) {
                    continue;
                }
                list.add(e);
                if (e.getStatus() != EnrollmentStatus.WITHDRAWN) {
                    credits += e.getCourseSection().getCourse().getCreditHours();
                }
            }
            summaries.add(new SemesterSummary(sem, list, record.calculateGPA(sem), credits));
        }

        return new Transcript(student, summaries, record.calculateCGPA(),
                record.getEarnedCredits());
    }

    public static String round2(double value) {
        return "" + (Math.round(value * 100.0) / 100.0);
    }

    public String buildRegistrationReceipt(Student student, Semester semester, LocalDateTime generatedAt) {
        if (student == null || semester == null) {
            throw new IllegalArgumentException("Student and semester are required for receipt");
        }
        LocalDateTime ts = generatedAt == null ? LocalDateTime.now().withNano(0) : generatedAt.withNano(0);
        StringBuffer sb = new StringBuffer();
        sb.append("=================================================================\n");
        sb.append("            UNIVERSITY COURSE REGISTRATION RECEIPT               \n");
        sb.append("=================================================================\n");
        sb.append("Generated : ").append(ts.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("Student   : ").append(student.getName()).append(" (").append(student.getUserId()).append(")\n");
        sb.append("Program   : ").append(student.getProgram().getName()).append("\n");
        sb.append("Standing  : ").append(student.getAcademicStatus()).append("\n");
        sb.append("Semester  : ").append(semester).append(" (").append(semester.getSemesterId()).append(")\n");
        sb.append("-----------------------------------------------------------------\n");

        int enrolledCredits = 0;
        int pendingCredits = 0;
        int count = 0;
        for (Enrollment e : student.getAcademicRecord().getEnrollmentsInSemester(semester)) {
            if (e.getStatus() != EnrollmentStatus.ENROLLED
                    && e.getStatus() != EnrollmentStatus.PENDING) {
                continue;
            }
            count++;
            CourseSection sec = e.getCourseSection();
            int ch = sec.getCourse().getCreditHours();
            if (e.getStatus() == EnrollmentStatus.ENROLLED) {
                enrolledCredits += ch;
            } else {
                pendingCredits += ch;
            }
            sb.append(String.format("%d. %s - %s (Sec %s, %d cr) [%s]\n",
                    count,
                    sec.getCourse().getCourseCode(),
                    sec.getCourse().getCourseName(),
                    sec.getSectionNo(),
                    ch,
                    e.getStatus()));
            sb.append("   Instructor: ").append(sec.getInstructor().getName()).append("\n");
            if (sec.getMeetings().isEmpty()) {
                sb.append("   Schedule  : TBA\n");
            } else {
                for (MeetingTime m : sec.getMeetings()) {
                    sb.append("   Schedule  : ").append(m).append("\n");
                }
            }
        }
        if (count == 0) {
            sb.append("No active or pending enrollments in this semester.\n");
        }
        int maxAllowed = student.getAcademicStatus() == AcademicStatus.PROBATION
                ? student.getProgram().getProbationMaxCredits()
                : student.getProgram().getMaxCreditsPerSemester();
        sb.append("-----------------------------------------------------------------\n");
        sb.append("Enrolled Credits : ").append(enrolledCredits).append("\n");
        sb.append("Pending Credits  : ").append(pendingCredits).append("\n");
        sb.append("Total Attempted  : ").append(enrolledCredits + pendingCredits)
                .append(" / ").append(maxAllowed).append(" max allowed\n");
        sb.append("=================================================================\n");
        return sb.toString();
    }

    public String buildInstructorSchedule(Instructor instructor,
                                          ArrayList<CourseSection> sections,
                                          Semester semester,
                                          LocalDateTime generatedAt) {
        if (instructor == null) {
            throw new IllegalArgumentException("Instructor is required for teaching schedule");
        }
        LocalDateTime ts = generatedAt == null ? LocalDateTime.now().withNano(0) : generatedAt.withNano(0);
        StringBuffer sb = new StringBuffer();
        sb.append("=================================================================\n");
        sb.append("                  INSTRUCTOR TEACHING SCHEDULE                   \n");
        sb.append("=================================================================\n");
        sb.append("Generated  : ").append(ts.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("Instructor : ").append(instructor.getName()).append(" (").append(instructor.getUserId()).append(")\n");
        sb.append("Department : ").append(instructor.getDepartment().getName()).append("\n");
        sb.append("Semester   : ").append(semester == null ? "All Semesters" : semester.toString()).append("\n");
        sb.append("-----------------------------------------------------------------\n");

        int count = 0;
        if (sections != null) {
            for (CourseSection sec : sections) {
                if (!sec.getInstructor().equals(instructor)) {
                    continue;
                }
                if (semester != null && !sec.getSemester().equals(semester)) {
                    continue;
                }
                count++;
                sb.append(String.format("%d. %s - %s (Sec %s, Cap %d) [%s]\n",
                        count,
                        sec.getCourse().getCourseCode(),
                        sec.getCourse().getCourseName(),
                        sec.getSectionNo(),
                        sec.getCapacity(),
                        sec.getSemester()));
                if (sec.getMeetings().isEmpty()) {
                    sb.append("   Schedule : TBA\n");
                } else {
                    for (MeetingTime m : sec.getMeetings()) {
                        sb.append("   Schedule : ").append(m).append("\n");
                    }
                }
            }
        }
        if (count == 0) {
            sb.append("No assigned teaching sections for the selected filter.\n");
        }
        sb.append("=================================================================\n");
        return sb.toString();
    }
}
