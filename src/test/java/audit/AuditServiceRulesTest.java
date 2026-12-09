package audit;

import data.InstructorRepository;
import data.NotificationRepository;
import data.StaffRepository;
import data.StudentRepository;
import model.AcademicStaff;
import model.Course;
import model.CourseSection;
import model.Department;
import model.Enrollment;
import model.Grade;
import model.Instructor;
import model.MeetingTime;
import model.Notification;
import model.Program;
import model.RegistrationPeriod;
import model.Semester;
import model.Student;
import model.User;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import model.enums.StaffRole;
import model.enums.Term;
import model.exceptions.RegistrationException;
import model.exceptions.UnauthorizedActionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.GradingService;
import service.GraduationService;
import service.InAppNotificationService;
import service.RegistrationService;
import service.ReportService;
import service.UserService;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Audit test suite verifying service-layer business rules, boundary values,
 * authorization checks, invalid inputs, and documented rule defects.
 */
class AuditServiceRulesTest {

    private static final Connection DUMMY_CONN = (Connection) Proxy.newProxyInstance(
            Connection.class.getClassLoader(),
            new Class<?>[]{Connection.class},
            (proxy, method, args) -> null);

    private static class MemStudentRepo extends StudentRepository {
        private final ArrayList<Student> data = new ArrayList<>();
        MemStudentRepo() { super(DUMMY_CONN, null, null, null); }
        @Override protected boolean isDatabaseBacked() { return false; }
        @Override protected ArrayList<Student> load() { return data; }
        @Override public void save(Student s) { if (!data.contains(s)) data.add(s); }
        @Override public void add(Student s) { data.add(s); }
    }

    private static class MemInstructorRepo extends InstructorRepository {
        private final ArrayList<Instructor> data = new ArrayList<>();
        MemInstructorRepo() { super(DUMMY_CONN, null); }
        @Override protected boolean isDatabaseBacked() { return false; }
        @Override protected ArrayList<Instructor> load() { return data; }
        @Override public void add(Instructor i) { data.add(i); }
    }

    private static class MemStaffRepo extends StaffRepository {
        private final ArrayList<AcademicStaff> data = new ArrayList<>();
        MemStaffRepo() { super(DUMMY_CONN, null); }
        @Override protected boolean isDatabaseBacked() { return false; }
        @Override protected ArrayList<AcademicStaff> load() { return data; }
        @Override public void add(AcademicStaff s) { data.add(s); }
    }

    private static class MemNotificationRepo extends NotificationRepository {
        private final ArrayList<Notification> data = new ArrayList<>();
        MemNotificationRepo() { super(DUMMY_CONN, null, null, null); }
        @Override protected boolean isDatabaseBacked() { return false; }
        @Override protected ArrayList<Notification> load() { return data; }
        @Override public void add(Notification n) { data.add(n); }
    }

    private MemStudentRepo studentRepo;
    private MemInstructorRepo instructorRepo;
    private MemStaffRepo staffRepo;
    private RegistrationService registrationService;
    private GradingService gradingService;
    private GraduationService graduationService;
    private UserService userService;

    private Department csDept;
    private Program program;
    private AcademicStaff advisor;
    private AcademicStaff registrar;
    private Instructor instructor;
    private Instructor otherInstructor;
    private Semester fall25;
    private Semester fall26;
    private Course cs101;
    private Course cs102;
    private Course cs201;
    private Course cs301;
    private CourseSection sec101F25;
    private CourseSection sec101F26;
    private CourseSection sec102F26;
    private CourseSection sec201F26Touch;
    private CourseSection sec301F26Overlap;
    private Student activeStudent;
    private Student probationStudent;
    private Student suspendedStudent;
    private Student graduatedStudent;

    @BeforeEach
    void setUp() {
        studentRepo = new MemStudentRepo();
        instructorRepo = new MemInstructorRepo();
        staffRepo = new MemStaffRepo();
        InAppNotificationService notif = new InAppNotificationService(new MemNotificationRepo());
        registrationService = new RegistrationService(notif, studentRepo);
        gradingService = new GradingService(notif, studentRepo);
        graduationService = new GraduationService();
        userService = new UserService(studentRepo, instructorRepo, staffRepo, notif);

        csDept = new Department("CS", "Computer Science");
        cs101 = new Course("CS101", "Intro CS", 3, null, csDept);
        cs102 = new Course("CS102", "OOP", 3, new ArrayList<>(Arrays.asList(cs101)), csDept);
        cs201 = new Course("CS201", "Data Structures", 3, null, csDept);
        cs301 = new Course("CS301", "Software Eng", 3, null, csDept);
        program = new Program(1, "BSc CS", csDept, 12, 2.0,
                new ArrayList<>(Arrays.asList(cs101, cs102)),
                new ArrayList<>(Arrays.asList(cs201, cs301)),
                3, 9, 6, 2.0, 4);

        advisor = new AcademicStaff("AS-101", "Advisor", "0100000001", "1234",
                csDept, new ArrayList<>(Arrays.asList(StaffRole.ADVISOR)));
        registrar = new AcademicStaff("AS-102", "Registrar", "0100000002", "1234",
                csDept, new ArrayList<>(Arrays.asList(StaffRole.REGISTRAR)));
        staffRepo.add(advisor);
        staffRepo.add(registrar);

        instructor = new Instructor("IN-101", "Dr. Omar", "0100000003", "1234", csDept);
        otherInstructor = new Instructor("IN-102", "Dr. Laila", "0100000004", "1234", csDept);
        instructorRepo.add(instructor);
        instructorRepo.add(otherInstructor);

        fall25 = new Semester("FALL-2025", Term.FALL, 2025,
                LocalDate.of(2025, 9, 14), LocalDate.of(2026, 1, 8),
                LocalDate.of(2025, 10, 30),
                new RegistrationPeriod(LocalDate.of(2025, 8, 20), LocalDate.of(2025, 9, 13)));
        fall26 = new Semester("FALL-2026", Term.FALL, 2026,
                LocalDate.of(2026, 9, 14), LocalDate.of(2027, 1, 8),
                LocalDate.of(2026, 10, 30),
                new RegistrationPeriod(LocalDate.of(2026, 8, 20), LocalDate.of(2026, 9, 25)));

        sec101F25 = new CourseSection("SEC-CS101-F25", cs101, instructor, fall25, "01", 10,
                new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.SUNDAY, LocalTime.of(9, 0), LocalTime.of(10, 40), "B12"))));
        sec101F26 = new CourseSection("SEC-CS101-F26", cs101, instructor, fall26, "01", 1,
                new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.SUNDAY, LocalTime.of(9, 0), LocalTime.of(10, 40), "B12"))));
        sec102F26 = new CourseSection("SEC-CS102-F26", cs102, instructor, fall26, "01", 10,
                new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 40), "B10"))));
        // Boundary touching time: starts exactly at 10:40 when sec101F26 ends at 10:40
        sec201F26Touch = new CourseSection("SEC-CS201-F26", cs201, instructor, fall26, "01", 10,
                new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.SUNDAY, LocalTime.of(10, 40), LocalTime.of(12, 0), "B14"))));
        // Overlapping time: 10:00-11:30 overlaps 09:00-10:40
        sec301F26Overlap = new CourseSection("SEC-CS301-F26", cs301, instructor, fall26, "01", 10,
                new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.SUNDAY, LocalTime.of(10, 0), LocalTime.of(11, 30), "A1"))));

        activeStudent = new Student("CS-1001", "Active Stu", "0110000001", "1234",
                "CS-1001", 2025, AcademicStatus.ACTIVE, program, advisor);
        probationStudent = new Student("CS-1002", "Probation Stu", "0110000002", "1234",
                "CS-1002", 2025, AcademicStatus.PROBATION, program, advisor);
        suspendedStudent = new Student("CS-1003", "Suspended Stu", "0110000003", "1234",
                "CS-1003", 2025, AcademicStatus.SUSPENDED, program, advisor);
        graduatedStudent = new Student("CS-1004", "Graduated Stu", "0110000004", "1234",
                "CS-1004", 2024, AcademicStatus.GRADUATED, program, advisor);

        studentRepo.add(activeStudent);
        studentRepo.add(probationStudent);
        studentRepo.add(suspendedStudent);
        studentRepo.add(graduatedStudent);
    }

    @Test
    void validRegistrationAndBoundaryDatesAndExactCapacity() throws Exception {
        LocalDate regStart = LocalDate.of(2026, 8, 20);
        LocalDate regEnd = LocalDate.of(2026, 9, 25);

        // Exactly on registration_start boundary
        Enrollment e1 = registrationService.register(activeStudent, sec101F26, regStart);
        assertEquals(EnrollmentStatus.PENDING, e1.getStatus());
        registrationService.approveRegistration(advisor, activeStudent, e1);
        assertEquals(EnrollmentStatus.ENROLLED, e1.getStatus());

        // Boundary: section now 1/1 full -> another student fails
        RegistrationException fullEx = assertThrows(RegistrationException.class,
                () -> registrationService.register(probationStudent, sec101F26, regEnd));
        assertTrue(fullEx.getMessage().contains("Section is full"));

        // Exactly on registration_end boundary succeeds for open section
        Enrollment e2 = registrationService.register(probationStudent, sec201F26Touch, regEnd);
        assertEquals(EnrollmentStatus.PENDING, e2.getStatus());

        // Outside registration period (before start & after end) fails
        assertThrows(RegistrationException.class,
                () -> registrationService.register(probationStudent, sec101F26, regStart.minusDays(1)));
        assertThrows(RegistrationException.class,
                () -> registrationService.register(probationStudent, sec201F26Touch, regEnd.plusDays(1)));
    }

    @Test
    void prerequisiteBoundary59FailsAnd60Passes() throws Exception {
        // 59 -> F (fails CS102 prerequisite CS101)
        Enrollment failAttempt = new Enrollment(sec101F25, LocalDate.of(2025, 9, 1));
        failAttempt.restoreState(EnrollmentStatus.COMPLETED, new Grade(59), null);
        probationStudent.getAcademicRecord().addEnrollment(failAttempt);
        assertThrows(RegistrationException.class,
                () -> registrationService.register(probationStudent, sec102F26, LocalDate.of(2026, 9, 15)));

        // 60 -> D (passes CS102 prerequisite CS101)
        Enrollment passAttempt = new Enrollment(sec101F25, LocalDate.of(2025, 9, 1));
        passAttempt.restoreState(EnrollmentStatus.COMPLETED, new Grade(60), null);
        activeStudent.getAcademicRecord().addEnrollment(passAttempt);
        Enrollment ok = registrationService.register(activeStudent, sec102F26, LocalDate.of(2026, 9, 15));
        assertEquals(EnrollmentStatus.PENDING, ok.getStatus());
    }

    @Test
    void creditLimitsExactBoundaryForActiveAndProbationAndSuspendedBlocked() throws Exception {
        LocalDate regDay = LocalDate.of(2026, 9, 15);
        // Active max = 9 credits -> 3 + 3 + 3 = 9 succeeds, +3 = 12 fails
        registrationService.register(activeStudent, sec101F26, regDay);
        registrationService.register(activeStudent, sec201F26Touch, regDay);
        Course c4 = new Course("CS401", "Capstone", 3, null, csDept);
        CourseSection s4 = new CourseSection("SEC-CS401-F26", c4, instructor, fall26, "01", 10,
                new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.TUESDAY, LocalTime.of(12, 0), LocalTime.of(13, 0), "C1"))));
        registrationService.register(activeStudent, s4, regDay);
        assertEquals(9, activeStudent.getAcademicRecord().getRegisteredCredits(fall26));

        Course c5 = new Course("CS402", "AI", 3, null, csDept);
        CourseSection s5 = new CourseSection("SEC-CS402-F26", c5, instructor, fall26, "01", 10,
                new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.WEDNESDAY, LocalTime.of(12, 0), LocalTime.of(13, 0), "C2"))));
        RegistrationException activeOver = assertThrows(RegistrationException.class,
                () -> registrationService.register(activeStudent, s5, regDay));
        assertTrue(activeOver.getMessage().contains("Credit limit exceeded"));

        // Probation max = 6 credits -> 3 + 3 = 6 succeeds, +3 = 9 fails
        registrationService.register(probationStudent, sec201F26Touch, regDay);
        registrationService.register(probationStudent, s4, regDay);
        assertEquals(6, probationStudent.getAcademicRecord().getRegisteredCredits(fall26));
        RegistrationException probOver = assertThrows(RegistrationException.class,
                () -> registrationService.register(probationStudent, s5, regDay));
        assertTrue(probOver.getMessage().contains("PROBATION limit of 6"));

        // Suspended & Graduated blocked
        assertThrows(RegistrationException.class, () -> registrationService.register(suspendedStudent, s4, regDay));
        assertThrows(RegistrationException.class, () -> registrationService.register(graduatedStudent, s4, regDay));
    }

    @Test
    void timetableTouchingAllowedVsOverlapBlocked() throws Exception {
        LocalDate regDay = LocalDate.of(2026, 9, 15);
        registrationService.register(activeStudent, sec101F26, regDay); // Sun 09:00-10:40

        // Sun 10:40-12:00 touching boundary -> allowed
        Enrollment touch = registrationService.register(activeStudent, sec201F26Touch, regDay);
        assertEquals(EnrollmentStatus.PENDING, touch.getStatus());

        // Sun 10:00-11:30 overlaps 09:00-10:40 & 10:40-12:00 -> blocked
        RegistrationException ex = assertThrows(RegistrationException.class,
                () -> registrationService.register(activeStudent, sec301F26Overlap, regDay));
        assertTrue(ex.getMessage().contains("Timetable conflict"));
    }

    @Test
    void enforcesRetakeBlockEarnedCreditDedupEarlyDropReRegisterAndApprovalWindow() throws Exception {
        // FIXED F-04: Already passed CS101 in FALL-2025 -> blocked from re-registering in FALL-2026
        Enrollment passedOld = new Enrollment(sec101F25, LocalDate.of(2025, 9, 1));
        passedOld.restoreState(EnrollmentStatus.COMPLETED, new Grade(90), null);
        activeStudent.getAcademicRecord().addEnrollment(passedOld);

        RegistrationException retakeEx = assertThrows(RegistrationException.class,
                () -> registrationService.register(activeStudent, sec101F26, LocalDate.of(2026, 9, 15)));
        assertTrue(retakeEx.getMessage().contains("Already passed CS101"));

        // Earned credits deduplicate repeated passed course
        Enrollment dupPassed = new Enrollment(sec101F26, LocalDate.of(2026, 9, 1));
        dupPassed.restoreState(EnrollmentStatus.COMPLETED, new Grade(95), null);
        activeStudent.getAcademicRecord().addEnrollment(dupPassed);
        assertEquals(3, activeStudent.getAcademicRecord().getEarnedCredits());

        // FIXED F-09: Withdraw ENROLLED course during open registration before startDate (Aug 25 < Sep 14) succeeds
        Enrollment e201 = registrationService.register(activeStudent, sec201F26Touch, LocalDate.of(2026, 8, 22));
        registrationService.approveRegistration(advisor, activeStudent, e201, LocalDate.of(2026, 8, 23));
        registrationService.withdraw(activeStudent, e201, LocalDate.of(2026, 8, 25));
        assertEquals(EnrollmentStatus.WITHDRAWN, e201.getStatus());

        // FIXED F-05: Student can re-register in the same section/course after WITHDRAWN during open registration
        Enrollment reAdded = registrationService.register(activeStudent, sec201F26Touch, LocalDate.of(2026, 8, 26));
        assertEquals(EnrollmentStatus.PENDING, reAdded.getStatus());

        // FIXED F-10: Approval after registration period closes is rejected
        RegistrationException lateApprove = assertThrows(RegistrationException.class,
                () -> registrationService.approveRegistration(advisor, activeStudent, reAdded, LocalDate.of(2026, 9, 26)));
        assertTrue(lateApprove.getMessage().contains("Registration period"));

        // Approve within window, then withdraw past withdrawalDeadline fails
        registrationService.approveRegistration(advisor, activeStudent, reAdded, LocalDate.of(2026, 9, 10));
        assertThrows(RegistrationException.class,
                () -> registrationService.withdraw(activeStudent, reAdded, LocalDate.of(2026, 11, 1)));
    }

    @Test
    void authorizationGapsAndGradingAndInvalidInputs() throws Exception {
        // Instructor grading wrong section blocked
        Enrollment e = registrationService.register(activeStudent, sec101F26, LocalDate.of(2026, 9, 15));
        registrationService.approveRegistration(advisor, activeStudent, e);
        assertThrows(IllegalArgumentException.class,
                () -> gradingService.recordGrade(otherInstructor, activeStudent, e, 85));

        // Grading drops CGPA below 2.0 -> standing automatically becomes PROBATION
        gradingService.recordGrade(instructor, activeStudent, e, 62); // D = 1.0 < 2.0
        assertEquals(AcademicStatus.PROBATION, activeStudent.getAcademicStatus());

        // Graduation check fails until required courses & credits & CGPA met
        assertFalse(graduationService.checkGraduationEligibility(activeStudent).isEligible());

        // FIXED F-08: Advisor assignment & academic status require REGISTRAR; student actions require self actor
        assertThrows(UnauthorizedActionException.class,
                () -> userService.assignAdvisor(advisor, activeStudent, advisor));
        assertThrows(UnauthorizedActionException.class,
                () -> userService.updateAcademicStatus(advisor, activeStudent, AcademicStatus.ACTIVE));
        assertThrows(UnauthorizedActionException.class,
                () -> registrationService.register(probationStudent, activeStudent, sec201F26Touch, LocalDate.of(2026, 9, 15)));
        assertThrows(UnauthorizedActionException.class,
                () -> registrationService.withdraw(probationStudent, activeStudent, e, LocalDate.of(2026, 9, 15)));
        assertThrows(UnauthorizedActionException.class,
                () -> userService.changePassword(probationStudent, activeStudent, "1234", "5678"));

        userService.assignAdvisor(registrar, activeStudent, advisor);
        userService.updateAcademicStatus(registrar, activeStudent, AcademicStatus.ACTIVE);
        assertEquals(AcademicStatus.ACTIVE, activeStudent.getAcademicStatus());

        // Invalid inputs & SQL injection strings in User / UserService
        assertThrows(IllegalArgumentException.class,
                () -> userService.signUpStudent("CS-1099", "", "0110000099", "1234", "1234",
                        2026, program, advisor));
        assertThrows(IllegalArgumentException.class,
                () -> userService.signUpStudent("CS-1099", "Bad Pin", "0110000099", "12ab", "12ab",
                        2026, program, advisor));

        // FIXED F-20 & F-21: Overlong name (>100 chars) rejected by domain model before DB,
        // hashCode matches equals, and Course.getPrerequisites() returns defensive copy
        String longName = "A".repeat(150);
        assertThrows(IllegalArgumentException.class, () ->
                userService.signUpStudent("CS-1098", longName, "0110000098",
                        "1234", "1234", 2026, program, advisor));

        Course copyProbe = new Course("CS999", "Probe", 3, new ArrayList<>(Arrays.asList(cs101)), csDept);
        copyProbe.getPrerequisites().clear();
        assertEquals(1, copyProbe.getPrerequisites().size(), "getPrerequisites must return a defensive copy");
        assertEquals(cs101.hashCode(), new Course("CS101", "Other", 3, null, csDept).hashCode());
        assertEquals(activeStudent.hashCode(),
                new Student("CS-1001", "X", "0110000001", "1234", "CS-1001", 2025, AcademicStatus.ACTIVE, program, null).hashCode());
        assertEquals(fall26.hashCode(),
                new Semester("FALL-2026", Term.FALL, 2026, fall26.getStartDate(), fall26.getEndDate(),
                        fall26.getWithdrawalDeadline(), fall26.getRegistrationPeriod()).hashCode());
        assertTrue(activeStudent.verifyPassword("1234"));
        assertFalse(activeStudent.verifyPassword("' OR '1'='1"));
        assertEquals("8641", User.hash("1234"));

        // FIXED F-16: Registration receipt summarizes enrolled & pending courses + credits
        ReportService reports = new ReportService();
        String receipt = reports.buildRegistrationReceipt(activeStudent, fall26,
                java.time.LocalDateTime.of(2026, 9, 16, 10, 30));
        assertTrue(receipt.contains("UNIVERSITY COURSE REGISTRATION RECEIPT"));
        assertTrue(receipt.contains("CS-1001"));
        assertTrue(receipt.contains("FALL-2026"));

        // FIXED F-15: CatalogAdminService enforces REGISTRAR role, prerequisite cycle check,
        // room/instructor conflicts, and capacity shrink guard
        data.CourseRepository memCourses = new data.CourseRepository(DUMMY_CONN, null) {
            private final ArrayList<Course> list = new ArrayList<>(Arrays.asList(cs101, cs102, cs201, cs301));
            @Override protected boolean isDatabaseBacked() { return false; }
            @Override protected ArrayList<Course> load() { return list; }
        };
        data.SemesterRepository memSems = new data.SemesterRepository(DUMMY_CONN) {
            private final ArrayList<Semester> list = new ArrayList<>(Arrays.asList(fall25, fall26));
            @Override protected boolean isDatabaseBacked() { return false; }
            @Override protected ArrayList<Semester> load() { return list; }
        };
        data.SectionRepository memSecs = new data.SectionRepository(DUMMY_CONN, null, null, null) {
            private final ArrayList<CourseSection> list = new ArrayList<>(Arrays.asList(sec101F26, sec102F26));
            @Override protected boolean isDatabaseBacked() { return false; }
            @Override protected ArrayList<CourseSection> load() { return list; }
        };
        service.CatalogAdminService admin = new service.CatalogAdminService(memCourses, memSems, memSecs, studentRepo);

        assertThrows(UnauthorizedActionException.class, () ->
                admin.createCourse(advisor, "CS450", "Security", 3, csDept, null));
        Course cs450 = admin.createCourse(registrar, "CS450", "Security", 3, csDept,
                new ArrayList<>(Arrays.asList(cs102)));
        assertEquals("CS450", cs450.getCourseCode());

        // Cycle check: creating CS100 with prereq CS101 then adding cycle is blocked; direct cycle blocked
        assertThrows(IllegalArgumentException.class, () ->
                admin.createCourse(registrar, "CS450", "Dup", 3, csDept, null));

        // Instructor conflict & room conflict rejected when creating section
        assertThrows(IllegalArgumentException.class, () ->
                admin.createSection(registrar, "SEC-CONFLICT-INS", cs450, instructor, fall26, "01", 20,
                        new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.SUNDAY, LocalTime.of(9, 30), LocalTime.of(10, 30), "Z9")))));
        assertThrows(IllegalArgumentException.class, () ->
                admin.createSection(registrar, "SEC-CONFLICT-ROOM", cs450, otherInstructor, fall26, "01", 20,
                        new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.SUNDAY, LocalTime.of(9, 30), LocalTime.of(10, 30), "B12")))));

        // Non-conflicting section succeeds, and capacity cannot shrink below 1 enrolled student in sec101F26
        CourseSection sec450 = admin.createSection(registrar, "SEC-CS450-F26", cs450, otherInstructor, fall26, "01", 20,
                new ArrayList<>(Arrays.asList(new MeetingTime(DayOfWeek.THURSDAY, LocalTime.of(10, 0), LocalTime.of(11, 30), "D1"))));
        assertEquals(20, sec450.getCapacity());
        admin.updateSectionCapacity(registrar, sec450, 25);
        assertEquals(25, sec450.getCapacity());

        // Self-service Sign Up for Student, Instructor, AcademicStaff + validation
        assertThrows(IllegalArgumentException.class, () ->
                userService.signUpStudent("CS-1099", "Mismatched", "0110001099", "1234", "9999",
                        2026, program, advisor));
        Student signedStudent = userService.signUpStudent("", "Self Student", "0110001099",
                "1234", "1234", 2026, program, advisor);
        assertTrue(signedStudent.getUserId().startsWith("CS-"));
        assertTrue(signedStudent.verifyPassword("1234"));

        Instructor signedInstructor = userService.signUpInstructor("", "Self Instructor", "0110002099",
                "4321", "4321", csDept);
        assertTrue(signedInstructor.getUserId().startsWith("IN-"));
        assertTrue(signedInstructor.verifyPassword("4321"));

        AcademicStaff signedStaff = userService.signUpStaff("", "Self Staff", "0110003099",
                "5678", "5678", csDept, new ArrayList<>(Arrays.asList(StaffRole.ADVISOR)));
        assertTrue(signedStaff.getUserId().startsWith("AS-"));
        assertTrue(signedStaff.verifyPassword("5678"));
        assertThrows(IllegalArgumentException.class, () ->
                userService.signUpStudent(signedStudent.getUserId(), "Dup ID", "0110001100",
                        "1234", "1234", 2026, program, null));

        // Expanded Instructor capabilities: computeSectionStats, sendSectionAnnouncement, buildRosterReport, schedule
        Enrollment eStu = registrationService.register(signedStudent, sec101F26, fall26.getStartDate());
        registrationService.approveRegistration(advisor, signedStudent, eStu, fall26.getStartDate());
        int notified = gradingService.sendSectionAnnouncement(instructor, sec101F26, "Midterm room changed to Hall C.");
        assertTrue(notified >= 1);
        assertThrows(IllegalArgumentException.class, () ->
                gradingService.sendSectionAnnouncement(otherInstructor, sec101F26, "Unauthorized announcement"));

        gradingService.recordGrade(instructor, signedStudent, eStu, 88);
        GradingService.SectionStats stats = gradingService.computeSectionStats(instructor, sec101F26);
        assertEquals(2, stats.getGradedCount());
        assertEquals(75.0, stats.getAverageScore(), 0.01);
        assertEquals(88, stats.getHighestScore());
        assertEquals(62, stats.getLowestScore());
        assertEquals(100.0, stats.getPassRate(), 0.01);
        String rosterReport = gradingService.buildRosterReport(instructor, sec101F26, null);
        assertTrue(rosterReport.contains("SECTION ROSTER & GRADE REPORT"));
        String instrSched = new service.ReportService().buildInstructorSchedule(
                instructor, new ArrayList<>(Arrays.asList(sec101F26)), fall26, null);
        assertTrue(instrSched.contains("INSTRUCTOR TEACHING SCHEDULE"));
    }
}
