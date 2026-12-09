package service;

import data.InstructorRepository;
import data.NotificationRepository;
import data.StaffRepository;
import data.StudentRepository;
import model.AcademicStaff;
import model.Course;
import model.CourseSection;
import model.Department;
import model.Enrollment;
import model.Instructor;
import model.MeetingTime;
import model.Notification;
import model.Program;
import model.RegistrationPeriod;
import model.Semester;
import model.Student;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import model.enums.StaffRole;
import model.enums.Term;
import model.exceptions.RegistrationException;
import model.exceptions.UnauthorizedActionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationAndUserServiceTest {

    private static final Connection DUMMY_CONN = (Connection) Proxy.newProxyInstance(
            Connection.class.getClassLoader(),
            new Class<?>[]{Connection.class},
            (proxy, method, args) -> null);

    private static class InMemoryStudentRepo extends StudentRepository {
        private final ArrayList<Student> data = new ArrayList<>();

        InMemoryStudentRepo() {
            super(DUMMY_CONN, null, null, null);
        }

        @Override
        protected boolean isDatabaseBacked() {
            return false;
        }

        @Override
        protected ArrayList<Student> load() {
            return data;
        }

        @Override
        public void save(Student student) {
            if (!data.contains(student)) {
                data.add(student);
            }
        }

        @Override
        public void add(Student student) {
            data.add(student);
        }
    }

    private static class InMemoryInstructorRepo extends InstructorRepository {
        private final ArrayList<Instructor> data = new ArrayList<>();

        InMemoryInstructorRepo() {
            super(DUMMY_CONN, null);
        }

        @Override
        protected boolean isDatabaseBacked() {
            return false;
        }

        @Override
        protected ArrayList<Instructor> load() {
            return data;
        }

        @Override
        public void add(Instructor instructor) {
            data.add(instructor);
        }
    }

    private static class InMemoryStaffRepo extends StaffRepository {
        private final ArrayList<AcademicStaff> data = new ArrayList<>();

        InMemoryStaffRepo() {
            super(DUMMY_CONN, null);
        }

        @Override
        protected boolean isDatabaseBacked() {
            return false;
        }

        @Override
        protected ArrayList<AcademicStaff> load() {
            return data;
        }

        @Override
        public void add(AcademicStaff member) {
            data.add(member);
        }
    }

    private static class InMemoryNotificationRepo extends NotificationRepository {
        private final ArrayList<Notification> data = new ArrayList<>();

        InMemoryNotificationRepo() {
            super(DUMMY_CONN, null, null, null);
        }

        @Override
        protected boolean isDatabaseBacked() {
            return false;
        }

        @Override
        protected ArrayList<Notification> load() {
            return data;
        }

        @Override
        public void add(Notification notification) {
            data.add(notification);
        }
    }

    private InMemoryStudentRepo studentRepo;
    private InMemoryInstructorRepo instructorRepo;
    private InMemoryStaffRepo staffRepo;
    private InAppNotificationService notificationService;
    private RegistrationService registrationService;
    private GradingService gradingService;
    private ReportService reportService;
    private UserService userService;

    private Department csDept;
    private Program csProgram;
    private AcademicStaff registrar;
    private AcademicStaff advisorA;
    private AcademicStaff advisorB;
    private Instructor instructor;
    private Semester semester;
    private Course cs101;
    private Course cs102;
    private Course cs103;
    private CourseSection sec101;
    private CourseSection sec101Conflict;
    private CourseSection sec102;
    private Student studentAssignedToA;
    private Student studentUnassigned;
    private LocalDate today;

    @BeforeEach
    void setUp() {
        studentRepo = new InMemoryStudentRepo();
        instructorRepo = new InMemoryInstructorRepo();
        staffRepo = new InMemoryStaffRepo();
        notificationService = new InAppNotificationService(new InMemoryNotificationRepo());
        registrationService = new RegistrationService(notificationService, studentRepo);
        gradingService = new GradingService(notificationService, studentRepo);
        reportService = new ReportService();
        userService = new UserService(studentRepo, instructorRepo, staffRepo, notificationService);

        csDept = new Department("CS", "Computer Science");
        cs101 = new Course("CS101", "Intro to CS", 3, null, csDept);
        cs102 = new Course("CS102", "Algorithms", 3, null, csDept);
        cs103 = new Course("CS103", "Databases", 3, null, csDept);
        csProgram = new Program(1, "BSc CS", csDept, 12, 2.0,
                new ArrayList<>(Arrays.asList(cs101, cs102)),
                new ArrayList<>(Arrays.asList(cs103)),
                3, 6, 3, 2.0, 4);

        registrar = new AcademicStaff("AS-101", "Mona Registrar", "0100000001", "1234",
                csDept, new ArrayList<>(Arrays.asList(StaffRole.REGISTRAR)));
        advisorA = new AcademicStaff("AS-102", "Ali Advisor", "0100000002", "1234",
                csDept, new ArrayList<>(Arrays.asList(StaffRole.ADVISOR)));
        advisorB = new AcademicStaff("AS-103", "Noha Advisor", "0100000003", "1234",
                csDept, new ArrayList<>(Arrays.asList(StaffRole.ADVISOR)));
        staffRepo.add(registrar);
        staffRepo.add(advisorA);
        staffRepo.add(advisorB);

        instructor = new Instructor("IN-101", "Dr. Omar", "0100000004", "1234", csDept);
        instructorRepo.add(instructor);

        today = LocalDate.of(2026, 9, 10);
        semester = new Semester("FALL-2026", Term.FALL, 2026,
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 10, 15),
                new RegistrationPeriod(LocalDate.of(2026, 8, 20), LocalDate.of(2026, 9, 25)));

        sec101 = new CourseSection("SEC-CS101-01", cs101, instructor, semester, "01", 1,
                new ArrayList<>(Arrays.asList(new MeetingTime(
                        DayOfWeek.SUNDAY, LocalTime.of(9, 0), LocalTime.of(10, 30), "B12"))));
        sec101Conflict = new CourseSection("SEC-CS103-01", cs103, instructor, semester, "01", 5,
                new ArrayList<>(Arrays.asList(new MeetingTime(
                        DayOfWeek.SUNDAY, LocalTime.of(9, 30), LocalTime.of(11, 0), "A1"))));
        sec102 = new CourseSection("SEC-CS102-01", cs102, instructor, semester, "01", 5,
                new ArrayList<>(Arrays.asList(new MeetingTime(
                        DayOfWeek.MONDAY, LocalTime.of(11, 0), LocalTime.of(12, 30), "B10"))));

        studentAssignedToA = new Student("CS-1001", "Ahmed Samir", "0110000001", "1234",
                "CS-1001", 2025, AcademicStatus.ACTIVE, csProgram, advisorA);
        studentUnassigned = new Student("CS-1002", "Sara Magdy", "0110000002", "1234",
                "CS-1002", 2025, AcademicStatus.ACTIVE, csProgram, null);
        studentRepo.add(studentAssignedToA);
        studentRepo.add(studentUnassigned);
    }

    @Test
    void registrationCreatesPendingAndEnforcesPendingRulesAndNotifies() throws Exception {
        Enrollment pending = registrationService.register(studentAssignedToA, sec101, today);
        assertEquals(EnrollmentStatus.PENDING, pending.getStatus());

        assertFalse(notificationService.getInbox(studentAssignedToA).isEmpty());
        assertFalse(notificationService.getInbox(advisorA).isEmpty());

        // Timetable conflict against a PENDING enrollment should fail
        RegistrationException conflictEx = assertThrows(RegistrationException.class,
                () -> registrationService.register(studentAssignedToA, sec101Conflict, today));
        assertTrue(conflictEx.getErrors().stream().anyMatch(e -> e.contains("Timetable conflict")));

        // Duplicate course while PENDING should fail
        RegistrationException dupEx = assertThrows(RegistrationException.class,
                () -> registrationService.register(studentAssignedToA, sec101, today));
        assertTrue(dupEx.getErrors().stream().anyMatch(e -> e.contains("Already enrolled or pending")));

        // Credit limit includes PENDING credits (3 + 3 = 6 ok, then + 3 = 9 > 6 fails)
        registrationService.register(studentAssignedToA, sec102, today);
        Course cs104 = new Course("CS104", "Networks", 3, null, csDept);
        CourseSection sec104 = new CourseSection("SEC-CS104-01", cs104, instructor, semester, "01", 5,
                new ArrayList<>(Arrays.asList(new MeetingTime(
                        DayOfWeek.WEDNESDAY, LocalTime.of(14, 0), LocalTime.of(15, 30), "C2"))));
        RegistrationException creditEx = assertThrows(RegistrationException.class,
                () -> registrationService.register(studentAssignedToA, sec104, today));
        assertTrue(creditEx.getErrors().stream().anyMatch(e -> e.contains("Credit limit exceeded")));
    }

    @Test
    void advisorVisibilityAndApprovalWorkflowAndCapacityRecheck() throws Exception {
        Enrollment e1 = registrationService.register(studentAssignedToA, sec101, today);
        Enrollment e2 = registrationService.register(studentUnassigned, sec101, today);

        // Non-advisor cannot view or approve
        assertThrows(UnauthorizedActionException.class,
                () -> registrationService.getPendingRequests(registrar));
        assertThrows(UnauthorizedActionException.class,
                () -> registrationService.approveRegistration(registrar, studentAssignedToA, e1));

        // Advisor A sees both their advisee and unassigned student
        assertEquals(2, registrationService.getPendingRequests(advisorA).size());

        // Advisor B sees only unassigned student and cannot approve/reject A's advisee
        assertEquals(1, registrationService.getPendingRequests(advisorB).size());
        assertThrows(UnauthorizedActionException.class,
                () -> registrationService.approveRegistration(advisorB, studentAssignedToA, e1));
        assertThrows(UnauthorizedActionException.class,
                () -> registrationService.rejectRegistration(advisorB, studentAssignedToA, e1, "No"));

        // Advisor A approves studentAssignedToA (fills capacity 1)
        registrationService.approveRegistration(advisorA, studentAssignedToA, e1);
        assertEquals(EnrollmentStatus.ENROLLED, e1.getStatus());

        // Approving second student into capacity-1 section fails on capacity re-check
        RegistrationException fullEx = assertThrows(RegistrationException.class,
                () -> registrationService.approveRegistration(advisorB, studentUnassigned, e2));
        assertTrue(fullEx.getErrors().stream().anyMatch(e -> e.contains("Section is full")));
    }

    @Test
    void rejectAllowsReRegisteringAndWithdrawWorksOnPending() throws Exception {
        Enrollment e1 = registrationService.register(studentAssignedToA, sec101, today);
        registrationService.rejectRegistration(advisorA, studentAssignedToA, e1, "Take CS102 first");
        assertEquals(EnrollmentStatus.REJECTED, e1.getStatus());
        assertTrue(notificationService.getInbox(studentAssignedToA).stream()
                .anyMatch(n -> n.getMessage().contains("Take CS102 first")));

        // Student can re-apply to the same section after rejection
        Enrollment e2 = registrationService.register(studentAssignedToA, sec101, today);
        assertEquals(EnrollmentStatus.PENDING, e2.getStatus());

        // Student can withdraw/cancel a pending request even past withdrawal deadline
        registrationService.withdraw(studentAssignedToA, e2, LocalDate.of(2026, 12, 1));
        assertEquals(EnrollmentStatus.WITHDRAWN, e2.getStatus());
    }

    @Test
    void rosterAndTranscriptExcludePendingAndRejected() throws Exception {
        Enrollment pending = registrationService.register(studentAssignedToA, sec101, today);
        Enrollment rejected = registrationService.register(studentUnassigned, sec102, today);
        registrationService.rejectRegistration(advisorA, studentUnassigned, rejected, "Not needed");

        assertTrue(gradingService.getRoster(instructor, sec101).isEmpty());
        assertTrue(gradingService.getRoster(registrar, sec102).isEmpty());
        assertTrue(reportService.transcript(studentAssignedToA).getSemesters().isEmpty());
        assertTrue(reportService.transcript(studentUnassigned).getSemesters().isEmpty());

        registrationService.approveRegistration(advisorA, studentAssignedToA, pending);
        assertEquals(1, gradingService.getRoster(instructor, sec101).size());
        assertEquals(1, reportService.transcript(studentAssignedToA).getSemesters().size());
    }

    @Test
    void userServiceRegistersAllRolesWithValidationAndNextIds() throws Exception {
        assertEquals("CS-1003", userService.nextStudentId());
        assertEquals("IN-102", userService.nextInstructorId());
        assertEquals("AS-104", userService.nextStaffId());

        // Mismatched confirmation password rejected
        assertThrows(IllegalArgumentException.class,
                () -> userService.signUpStudent(null, "Test", "0111234567",
                        "1234", "9999", 2026, csProgram, advisorA));

        // Sign up student with auto-generated ID
        Student createdStu = userService.signUpStudent("", "Khaled Adel",
                "0111234567", "1234", "1234", 2026, csProgram, advisorA);
        assertEquals("CS-1003", createdStu.getUserId());
        assertEquals("CS-1003@asu.com", createdStu.getEmail());
        assertFalse(notificationService.getInbox(createdStu).isEmpty());

        // Sign up instructor and staff
        Instructor createdIns = userService.signUpInstructor(null, "Dr. Hany",
                "0101234567", "4321", "4321", csDept);
        assertEquals("IN-102", createdIns.getUserId());

        AcademicStaff createdStaff = userService.signUpStaff(null, "Tarek Staff",
                "0121234567", "5678", "5678", csDept,
                new ArrayList<>(Arrays.asList(StaffRole.ADVISOR, StaffRole.REGISTRAR)));
        assertEquals("AS-104", createdStaff.getUserId());

        // Duplicate user ID across types rejected
        assertThrows(IllegalArgumentException.class,
                () -> userService.signUpInstructor("CS-1003", "Dup",
                        "0109999999", "1234", "1234", csDept));

        // Duplicate student ID / student number rejected
        assertThrows(IllegalArgumentException.class,
                () -> userService.signUpStudent("CS-1003", "Dup Num",
                        "0119999999", "1234", "1234", 2026, csProgram, null));

        // Staff without roles rejected
        assertThrows(IllegalArgumentException.class,
                () -> userService.signUpStaff("AS-199", "No Role",
                        "0129999999", "1234", "1234", csDept, new ArrayList<>()));

        // Invalid password format rejected
        assertThrows(IllegalArgumentException.class,
                () -> userService.signUpInstructor("IN-199", "Bad Pin",
                        "0108888888", "12", "12", csDept));
    }
}
