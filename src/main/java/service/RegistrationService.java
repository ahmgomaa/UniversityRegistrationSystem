package service;

import data.StudentRepository;
import model.AcademicRecord;
import model.AcademicStaff;
import model.Course;
import model.CourseSection;
import model.Enrollment;
import model.Notification;
import model.Program;
import model.Semester;
import model.Student;
import model.User;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import model.enums.StaffRole;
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

    public Enrollment register(User actor, Student student, CourseSection section, LocalDate today)
            throws UnauthorizedActionException, RegistrationException {
        if (actor == null || student == null || !actor.equals(student)) {
            throw new UnauthorizedActionException("Only the signed-in student can register for courses");
        }
        return register(student, section, today);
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

        if (record.hasPassed(section.getCourse())) {
            errors.add("Already passed " + section.getCourse().getCourseCode());
        }

        for (Course prerequisite : section.getCourse().getPrerequisites()) {
            if (!record.hasPassed(prerequisite)) {
                errors.add("Missing prerequisite " + prerequisite.getCourseCode());
            }
        }

        int requiredLevel = program.requiredLevelFor(section.getCourse());
        if (student.getLevel() < requiredLevel) {
            errors.add("Course " + section.getCourse().getCourseCode()
                    + " requires Level " + requiredLevel
                    + " (your current level is " + student.getLevel() + ")");
        }

        int maxCredits = student.getMaxCreditsForCurrentStanding();
        int projectedCredits = record.getRegisteredCredits(semester)
                + section.getCourse().getCreditHours();
        if (projectedCredits > maxCredits) {
            errors.add("Credit limit exceeded: " + projectedCredits
                    + " credits would exceed the " + status
                    + " (Level " + student.getLevel() + ") limit of " + maxCredits);
        }

        if (!errors.isEmpty()) {
            throw new RegistrationException(errors);
        }

        String code = section.getCourse().getCourseCode();
        Notification studentNotif = notificationService.build(student,
                "Registration request submitted for " + code
                        + " section " + section.getSectionNo()
                        + " (pending advisor approval)");
        Notification advisorNotif = student.getAdvisor() == null ? null
                : notificationService.build(student.getAdvisor(),
                        "New registration request from " + student.getName()
                                + " (" + student.getUserId() + ") for "
                                + code + " section " + section.getSectionNo());

        return studentRepository.submitPendingEnrollment(
                student, section, today, studentNotif, advisorNotif,
                notificationService.getRepository());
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
        LocalDate effectiveDate = enrollment != null
                ? enrollment.getEnrolledOn()
                : studentRepository.currentDatabaseDate();
        approveRegistration(advisor, student, enrollment, effectiveDate);
    }

    public void approveRegistration(AcademicStaff advisor, Student student,
                                    Enrollment enrollment, LocalDate today)
            throws UnauthorizedActionException, RegistrationException {
        requireCanReview(advisor, student);
        ArrayList<String> errors = new ArrayList<String>();
        if (student == null || enrollment == null || !student.getAcademicRecord().contains(enrollment)) {
            errors.add("Enrollment does not belong to this student");
        } else {
            CourseSection section = enrollment.getCourseSection();
            Semester semester = section.getSemester();
            AcademicRecord record = student.getAcademicRecord();
            if (enrollment.getStatus() != EnrollmentStatus.PENDING) {
                errors.add("Enrollment is not pending approval (status: " + enrollment.getStatus() + ")");
            }
            if (!semester.getRegistrationPeriod().isOpen(today)) {
                errors.add("Registration period for " + semester + " is not open on " + today);
            }
            if (!student.getAcademicStatus().canRegister()) {
                errors.add("Cannot approve: student academic status is " + student.getAcademicStatus());
            }
            if (!section.hasSeat(countEnrolled(section))) {
                errors.add("Section is full (capacity " + section.getCapacity() + ")");
            }
            for (Course prerequisite : section.getCourse().getPrerequisites()) {
                if (!record.hasPassed(prerequisite)) {
                    errors.add("Missing prerequisite " + prerequisite.getCourseCode());
                }
            }
            int requiredLevel = student.getProgram().requiredLevelFor(section.getCourse());
            if (student.getLevel() < requiredLevel) {
                errors.add("Course " + section.getCourse().getCourseCode()
                        + " requires Level " + requiredLevel
                        + " (student is at Level " + student.getLevel() + ")");
            }
            int enrolledCredits = 0;
            for (Enrollment e : record.getEnrollments()) {
                if (e != enrollment && e.getStatus() == EnrollmentStatus.ENROLLED) {
                    if (e.getCourseSection().conflictsWith(section)) {
                        errors.add("Timetable conflict with section " + e.getCourseSection());
                    }
                    if (e.getCourseSection().getSemester().equals(semester)) {
                        enrolledCredits += e.getCourseSection().getCourse().getCreditHours();
                    }
                }
            }
            int maxCredits = student.getMaxCreditsForCurrentStanding();
            int projected = enrolledCredits + section.getCourse().getCreditHours();
            if (projected > maxCredits) {
                errors.add("Credit limit exceeded: " + projected
                        + " credits would exceed the " + student.getAcademicStatus()
                        + " (Level " + student.getLevel() + ") limit of " + maxCredits);
            }
        }
        if (!errors.isEmpty()) {
            throw new RegistrationException(errors);
        }

        CourseSection section = enrollment.getCourseSection();
        Notification studentNotif = notificationService.build(student,
                "Registration approved for " + section.getCourse().getCourseCode()
                        + " section " + section.getSectionNo()
                        + " by " + advisor.getName());
        studentRepository.approveEnrollmentTransactionally(
                advisor, student, enrollment, studentNotif,
                notificationService.getRepository());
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

        CourseSection section = enrollment.getCourseSection();
        String msg = "Registration rejected for " + section.getCourse().getCourseCode()
                + " section " + section.getSectionNo()
                + " by " + advisor.getName();
        if (reason != null && !reason.trim().isEmpty()) {
            msg += ": " + reason.trim();
        }
        Notification studentNotif = notificationService.build(student, msg);
        studentRepository.rejectEnrollmentTransactionally(
                advisor, student, enrollment, studentNotif,
                notificationService.getRepository());
    }

    public void withdraw(User actor, Student student, Enrollment enrollment, LocalDate today)
            throws UnauthorizedActionException, RegistrationException {
        if (actor == null || student == null || !actor.equals(student)) {
            throw new UnauthorizedActionException("Only the signed-in student can withdraw from courses");
        }
        withdraw(student, enrollment, today);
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

        String code = enrollment.getCourseSection().getCourse().getCourseCode();
        String msg = previousStatus == EnrollmentStatus.PENDING
                ? "Cancelled pending registration request for " + code
                : "Withdrawn from " + code;
        Notification studentNotif = notificationService.build(student, msg);
        studentRepository.withdrawEnrollmentTransactionally(
                student, enrollment, today, studentNotif,
                notificationService.getRepository());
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

    public int countEnrolled(CourseSection section) {
        return studentRepository.countEnrolledLive(section);
    }

    public int seatsLeft(CourseSection section) {
        return section.getCapacity() - countEnrolled(section);
    }
}
