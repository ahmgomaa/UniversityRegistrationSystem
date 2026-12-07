package service;

import data.StudentRepository;
import model.AcademicRecord;
import model.AcademicStaff;
import model.Course;
import model.CourseSection;
import model.Enrollment;
import model.Program;
import model.Semester;
import model.Student;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import model.enums.StaffRole;
import model.exceptions.InvalidEnrollmentException;
import model.exceptions.RegistrationException;
import model.exceptions.UnauthorizedActionException;

import java.time.LocalDate;
import java.util.ArrayList;

public class RegistrationService {

    public static class PendingRequest {

        private final Student student;
        private final Enrollment enrollment;

        public PendingRequest(Student student, Enrollment enrollment) {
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

    private final InAppNotificationService notificationService;
    private final StudentRepository studentRepository;

    public RegistrationService(InAppNotificationService notificationService,
                               StudentRepository studentRepository) {
        this.notificationService = notificationService;
        this.studentRepository = studentRepository;
    }

    public Enrollment register(Student student, CourseSection section, LocalDate today)
            throws RegistrationException {
        ArrayList<String> errors = new ArrayList<String>();
        AcademicRecord record = student.getAcademicRecord();
        Semester semester = section.getSemester();
        Program program = student.getProgram();
        AcademicStatus status = student.getAcademicStatus();

        if (!status.canRegister()) {
            errors.add("Cannot register: academic status is " + status);
        }

        if (!semester.getRegistrationPeriod().isOpen(today)) {
            errors.add("Registration period for " + semester + " is not open on " + today);
        }

        int enrolledCount = countEnrolled(section);
        if (!section.hasSeat(enrolledCount)) {
            errors.add("Section is full (capacity " + section.getCapacity() + ")");
        }

        for (Enrollment e : record.getEnrollments()) {
            if ((e.getStatus() == EnrollmentStatus.ENROLLED
                    || e.getStatus() == EnrollmentStatus.PENDING)
                    && e.getCourseSection().conflictsWith(section)) {
                errors.add("Timetable conflict with section " + e.getCourseSection());
            }
        }

        if (record.hasEnrolledIn(section.getCourse(), semester)) {
            errors.add("Already enrolled or pending in " + section.getCourse().getCourseCode()
                    + " in " + semester);
        }

        for (Course prerequisite : section.getCourse().getPrerequisites()) {
            if (!record.hasPassed(prerequisite)) {
                errors.add("Missing prerequisite " + prerequisite.getCourseCode());
            }
        }

        int maxCredits = program.getMaxCreditsPerSemester();
        if (status == AcademicStatus.PROBATION) {
            maxCredits = program.getProbationMaxCredits();
        }
        int projectedCredits = record.getRegisteredCredits(semester)
                + section.getCourse().getCreditHours();
        if (projectedCredits > maxCredits) {
            errors.add("Credit limit exceeded: " + projectedCredits
                    + " credits would exceed the " + status + " limit of " + maxCredits);
        }

        if (!errors.isEmpty()) {
            throw new RegistrationException(errors);
        }

        for (Enrollment existing : record.getEnrollments()) {
            if (existing.getCourseSection().equals(section)
                    && existing.getStatus() == EnrollmentStatus.REJECTED) {
                record.removeEnrollment(existing);
            }
        }

        Enrollment enrollment = new Enrollment(section, today);
        try {
            record.addEnrollment(enrollment);
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        studentRepository.save(student);
        String code = section.getCourse().getCourseCode();
        notificationService.notify(student,
                "Registration request submitted for " + code
                        + " section " + section.getSectionNo()
                        + " (pending advisor approval)");
        if (student.getAdvisor() != null) {
            notificationService.notify(student.getAdvisor(),
                    "New registration request from " + student.getName()
                            + " (" + student.getUserId() + ") for "
                            + code + " section " + section.getSectionNo());
        }
        return enrollment;
    }

    public ArrayList<PendingRequest> getPendingRequests(AcademicStaff advisor)
            throws UnauthorizedActionException {
        requireAdvisor(advisor);
        ArrayList<PendingRequest> requests = new ArrayList<PendingRequest>();
        for (Student student : studentRepository.findAll()) {
            AcademicStaff assigned = student.getAdvisor();
            if (assigned != null && !assigned.equals(advisor)) {
                continue;
            }
            for (Enrollment enrollment : student.getAcademicRecord().getEnrollments()) {
                if (enrollment.getStatus() == EnrollmentStatus.PENDING) {
                    requests.add(new PendingRequest(student, enrollment));
                }
            }
        }
        return requests;
    }

    public void approveRegistration(AcademicStaff advisor, Student student, Enrollment enrollment)
            throws UnauthorizedActionException, RegistrationException {
        requireCanReview(advisor, student);
        ArrayList<String> errors = new ArrayList<String>();
        if (student == null || enrollment == null || !student.getAcademicRecord().contains(enrollment)) {
            errors.add("Enrollment does not belong to this student");
        } else {
            if (enrollment.getStatus() != EnrollmentStatus.PENDING) {
                errors.add("Enrollment is not pending approval (status: " + enrollment.getStatus() + ")");
            }
            if (!student.getAcademicStatus().canRegister()) {
                errors.add("Cannot approve: student academic status is " + student.getAcademicStatus());
            }
            CourseSection section = enrollment.getCourseSection();
            if (!section.hasSeat(countEnrolled(section))) {
                errors.add("Section is full (capacity " + section.getCapacity() + ")");
            }
        }
        if (!errors.isEmpty()) {
            throw new RegistrationException(errors);
        }
        try {
            enrollment.approve();
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        studentRepository.save(student);
        CourseSection section = enrollment.getCourseSection();
        notificationService.notify(student,
                "Registration approved for " + section.getCourse().getCourseCode()
                        + " section " + section.getSectionNo()
                        + " by " + advisor.getName());
    }

    public void rejectRegistration(AcademicStaff advisor, Student student,
                                   Enrollment enrollment, String reason)
            throws UnauthorizedActionException, RegistrationException {
        requireCanReview(advisor, student);
        ArrayList<String> errors = new ArrayList<String>();
        if (student == null || enrollment == null || !student.getAcademicRecord().contains(enrollment)) {
            errors.add("Enrollment does not belong to this student");
        } else if (enrollment.getStatus() != EnrollmentStatus.PENDING) {
            errors.add("Enrollment is not pending approval (status: " + enrollment.getStatus() + ")");
        }
        if (!errors.isEmpty()) {
            throw new RegistrationException(errors);
        }
        try {
            enrollment.reject();
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        studentRepository.save(student);
        CourseSection section = enrollment.getCourseSection();
        String msg = "Registration rejected for " + section.getCourse().getCourseCode()
                + " section " + section.getSectionNo()
                + " by " + advisor.getName();
        if (reason != null && !reason.trim().isEmpty()) {
            msg += ": " + reason.trim();
        }
        notificationService.notify(student, msg);
    }

    public void withdraw(Student student, Enrollment enrollment, LocalDate today)
            throws RegistrationException {
        ArrayList<String> errors = new ArrayList<String>();

        if (!student.getAcademicRecord().contains(enrollment)) {
            errors.add("Enrollment does not belong to this student");
        }
        EnrollmentStatus previousStatus = enrollment.getStatus();
        if (previousStatus != EnrollmentStatus.ENROLLED
                && previousStatus != EnrollmentStatus.PENDING) {
            errors.add("Enrollment is not active or pending (status: " + previousStatus + ")");
        }

        Semester semester = enrollment.getCourseSection().getSemester();
        if (previousStatus == EnrollmentStatus.ENROLLED && !semester.isWithdrawalAllowed(today)) {
            errors.add("Withdrawal from " + semester + " is not allowed on " + today);
        }

        if (!errors.isEmpty()) {
            throw new RegistrationException(errors);
        }
        try {
            enrollment.withdraw(today);
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        studentRepository.save(student);
        String code = enrollment.getCourseSection().getCourse().getCourseCode();
        if (previousStatus == EnrollmentStatus.PENDING) {
            notificationService.notify(student,
                    "Cancelled pending registration request for " + code);
        } else {
            notificationService.notify(student, "Withdrawn from " + code);
        }
    }

    private static void requireAdvisor(AcademicStaff advisor) throws UnauthorizedActionException {
        if (advisor == null || !advisor.hasRole(StaffRole.ADVISOR)) {
            throw new UnauthorizedActionException("Only an ADVISOR can review course registrations");
        }
    }

    private static void requireCanReview(AcademicStaff advisor, Student student)
            throws UnauthorizedActionException {
        requireAdvisor(advisor);
        if (student != null && student.getAdvisor() != null
                && !student.getAdvisor().equals(advisor)) {
            throw new UnauthorizedActionException("Only the student's assigned advisor ("
                    + student.getAdvisor().getName() + ") can review this request");
        }
    }

    private int countEnrolled(CourseSection section) {
        int count = 0;
        for (Student s : studentRepository.findAll()) {
            for (Enrollment e : s.getAcademicRecord().getEnrollments()) {
                if (e.getStatus() == EnrollmentStatus.ENROLLED
                        && e.getCourseSection().equals(section)) {
                    count++;
                }
            }
        }
        return count;
    }
}
