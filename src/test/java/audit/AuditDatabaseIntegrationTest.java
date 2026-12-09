package audit;

import data.CourseRepository;
import data.DataAccessException;
import data.DepartmentRepository;
import data.InstructorRepository;
import data.NotificationRepository;
import data.ProgramRepository;
import data.SectionRepository;
import data.SemesterRepository;
import data.StaffRepository;
import data.StudentRepository;
import db.DatabaseConnection;
import db.SchemaInitializer;
import model.AcademicStaff;
import model.CourseSection;
import model.Enrollment;
import model.Program;
import model.Student;
import model.enums.EnrollmentStatus;
import model.exceptions.RegistrationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.CatalogAdminService;
import service.InAppNotificationService;
import service.RegistrationService;
import service.UserService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Live MySQL integration tests strictly against isolated `registration_test` database.
 * Production `university_registration` is never accessed or modified.
 */
class AuditDatabaseIntegrationTest {

    private static final String TEST_DB = "registration_test";
    private static final String TEST_URL = "jdbc:mysql://localhost:3306/" + TEST_DB
            + "?useSSL=false&allowPublicKeyRetrieval=true";

    private static class ContextBundle implements AutoCloseable {
        final Connection conn;
        final DepartmentRepository departments;
        final CourseRepository courses;
        final ProgramRepository programs;
        final SemesterRepository semesters;
        final InstructorRepository instructors;
        final StaffRepository staff;
        final SectionRepository sections;
        final StudentRepository students;
        final InAppNotificationService notifications;
        final RegistrationService registration;
        final UserService users;
        final CatalogAdminService catalogAdmin;

        ContextBundle(Connection conn) {
            this.conn = conn;
            this.departments = new DepartmentRepository(conn);
            this.courses = new CourseRepository(conn, departments);
            this.programs = new ProgramRepository(conn, departments, courses);
            this.semesters = new SemesterRepository(conn);
            this.instructors = new InstructorRepository(conn, departments);
            this.staff = new StaffRepository(conn, departments);
            this.sections = new SectionRepository(conn, courses, instructors, semesters);
            this.students = new StudentRepository(conn, programs, staff, sections);
            NotificationRepository notifRepo = new NotificationRepository(conn, students, instructors, staff);
            this.notifications = new InAppNotificationService(notifRepo);
            this.registration = new RegistrationService(notifications, students);
            this.users = new UserService(students, instructors, staff, notifications);
            this.catalogAdmin = new CatalogAdminService(courses, semesters, sections, students);
        }

        @Override
        public void close() {
            try {
                if (conn != null && !conn.isClosed()) {
                    conn.close();
                }
            } catch (SQLException ignored) {
            }
        }
    }

    private Connection openTestConnection() throws SQLException, IOException {
        DatabaseConnection cfg = DatabaseConnection.fromProperties();
        DatabaseConnection db = new DatabaseConnection(TEST_URL, cfg.getUser(), "");
        Connection conn = db.getConnection();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT DATABASE()")) {
            rs.next();
            assertEquals(TEST_DB, rs.getString(1), "Safety guard: must only run on registration_test");
        }
        return conn;
    }

    @BeforeEach
    void resetIsolatedTestDatabase() throws Exception {
        DatabaseConnection cfg = DatabaseConnection.fromProperties();
        String serverUrl = "jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true";
        try (Connection admin = new DatabaseConnection(serverUrl, cfg.getUser(), "").getConnection();
             Statement st = admin.createStatement()) {
            st.executeUpdate("DROP DATABASE IF EXISTS `" + TEST_DB + "`");
            st.executeUpdate("CREATE DATABASE `" + TEST_DB + "`");
        }

        try (Connection conn = openTestConnection()) {
            SchemaInitializer.ensureSchema(conn);
            StringBuffer cleaned = new StringBuffer();
            for (String line : Files.readAllLines(Paths.get("review/seed_edge_cases.sql"), StandardCharsets.UTF_8)) {
                if (!line.trim().startsWith("--")) {
                    cleaned.append(line).append('\n');
                }
            }
            try (Statement st = conn.createStatement()) {
                for (String raw : cleaned.toString().split(";")) {
                    String sql = raw.trim();
                    if (!sql.isEmpty()) {
                        st.executeUpdate(sql);
                    }
                }
            }
        }
    }

    @Test
    void roundTripRegisterApproveWithdrawAndConnectionLossBehavior() throws Exception {
        try (ContextBundle ctx = new ContextBundle(openTestConnection());
             Connection conn = openTestConnection()) {
            Student cs1008 = ctx.students.findById("CS-1008");
            AcademicStaff advisor = ctx.staff.findById("AS-101");
            CourseSection raceSec = ctx.sections.findById("SEC-RACE-F26");

            Enrollment pending = ctx.registration.register(cs1008, raceSec, LocalDate.now());
            assertEquals(EnrollmentStatus.PENDING, pending.getStatus());

            ctx.registration.approveRegistration(advisor, cs1008, pending);
            assertEquals(EnrollmentStatus.ENROLLED, pending.getStatus());

            // Verify persisted in MySQL
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT status FROM enrollments WHERE user_id = ? AND section_id = ?")) {
                ps.setString(1, "CS-1008");
                ps.setString(2, "SEC-RACE-F26");
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals("ENROLLED", rs.getString(1));
                }
            }

            // Withdraw and verify DB state
            ctx.registration.withdraw(cs1008, pending, LocalDate.now());
            assertEquals(EnrollmentStatus.WITHDRAWN, pending.getStatus());

            // FIXED F-05: Drop then re-register in the exact same section persists cleanly without UNIQUE crash
            Enrollment reRegistered = ctx.registration.register(cs1008, raceSec, ctx.students.currentDatabaseDate());
            assertEquals(EnrollmentStatus.PENDING, reRegistered.getStatus());
            ctx.registration.approveRegistration(advisor, cs1008, reRegistered, ctx.students.currentDatabaseDate());
            assertEquals(EnrollmentStatus.ENROLLED, reRegistered.getStatus());

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM enrollments WHERE user_id = ? AND section_id = ?")) {
                ps.setString(1, "CS-1008");
                ps.setString(2, "SEC-RACE-F26");
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals(2, rs.getInt(1), "Historical WITHDRAWN row + new ENROLLED row should both exist");
                }
            }

            // Assign advisor
            ctx.users.assignAdvisor(advisor, cs1008, advisor);
            assertEquals(advisor, ctx.students.findById("CS-1008").getAdvisor());

            // FIXED F-15: Persist new course, section, and capacity update via CatalogAdminService + reject shrinking < enrolled (1)
            model.Course newCourse = ctx.catalogAdmin.createCourse(
                    advisor, "CS499", "Special Topics", 3, ctx.departments.findById("CS"), null);
            model.CourseSection newSec = ctx.catalogAdmin.createSection(
                    advisor, "SEC-CS499-F26-01", newCourse, ctx.instructors.findById("IN-101"),
                    ctx.semesters.findById("FALL-2026"), "01", 15,
                    new java.util.ArrayList<>(java.util.Arrays.asList(
                            new model.MeetingTime(java.time.DayOfWeek.THURSDAY,
                                    java.time.LocalTime.of(14, 0), java.time.LocalTime.of(15, 30), "Z101"))));
            ctx.catalogAdmin.updateSectionCapacity(advisor, newSec, 25);
            assertEquals(25, ctx.sections.findById("SEC-CS499-F26-01").getCapacity());
            assertThrows(IllegalArgumentException.class, () ->
                    ctx.catalogAdmin.updateSectionCapacity(advisor, raceSec, 0));

            // Simulate connection loss mid-operation before another registration
            ctx.conn.close();
            Student cs1009 = ctx.students.findById("CS-1009");
            int beforeCount = cs1009.getAcademicRecord().getEnrollments().size();
            assertThrows(DataAccessException.class,
                    () -> ctx.registration.register(cs1009, raceSec, LocalDate.now()));
            // FIXED F-11: In-memory AcademicRecord remains unchanged when DB write fails
            assertEquals(beforeCount, cs1009.getAcademicRecord().getEnrollments().size(),
                    "In-memory AcademicRecord must remain unchanged when DB write fails");
        }
    }

    @Test
    void sqlInjectionAndLongStringAndSpecialCharacterPersistence() throws Exception {
        try (ContextBundle ctx = new ContextBundle(openTestConnection());
             Connection conn = openTestConnection()) {
            AcademicStaff registrar = ctx.staff.findById("AS-101");
            Program prog = ctx.programs.findById(1);

            // SQL injection payload as user name -> safely parameterized, users table intact
            Student sqli = ctx.users.signUpStudent("CS-1090",
                    "Robert'); DROP TABLE users;--", "0119999990", "1234", "1234",
                    2026, prog, registrar);
            assertNotNull(sqli);

            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
                rs.next();
                assertTrue(rs.getInt(1) >= 14);
            }

            // Self-service Sign Up persists Student, Instructor, Staff across fresh connection
            Student selfStudent = ctx.users.signUpStudent("CS-1095", "Self DB Student",
                    "0118888895", "2468", "2468", 2026, prog, registrar);
            model.Instructor selfInstructor = ctx.users.signUpInstructor("IN-195", "Self DB Instructor",
                    "0118888896", "1357", "1357", ctx.departments.findById("CS"));
            AcademicStaff selfStaff = ctx.users.signUpStaff("AS-195", "Self DB Staff",
                    "0118888897", "9753", "9753", ctx.departments.findById("CS"),
                    new java.util.ArrayList<>(java.util.Arrays.asList(model.enums.StaffRole.ADVISOR)));
            assertNotNull(selfStudent);
            assertNotNull(selfInstructor);
            assertNotNull(selfStaff);

            try (ContextBundle reloaded = new ContextBundle(openTestConnection())) {
                assertTrue(reloaded.students.findById("CS-1095").verifyPassword("2468"));
                assertTrue(reloaded.instructors.findById("IN-195").verifyPassword("1357"));
                assertTrue(reloaded.staff.findById("AS-195").verifyPassword("9753"));

                // Change Password works and persists for Student, Instructor, and AcademicStaff
                Student rStu = reloaded.students.findById("CS-1095");
                model.Instructor rIns = reloaded.instructors.findById("IN-195");
                AcademicStaff rStf = reloaded.staff.findById("AS-195");
                reloaded.users.changePassword(rStu, rStu, "2468", "8642");
                reloaded.users.changePassword(rIns, rIns, "1357", "7531");
                reloaded.users.changePassword(rStf, rStf, "9753", "3579");
            }

            try (ContextBundle verified = new ContextBundle(openTestConnection())) {
                assertTrue(verified.students.findById("CS-1095").verifyPassword("8642"));
                assertTrue(verified.instructors.findById("IN-195").verifyPassword("7531"));
                assertTrue(verified.staff.findById("AS-195").verifyPassword("3579"));

                // Instructor announcement persists notification in DB for enrolled students
                model.Instructor in101 = verified.instructors.findById("IN-101");
                CourseSection sec101F26 = verified.sections.findById("SEC-CS101-F26-01");
                if (in101 != null && sec101F26 != null && sec101F26.getInstructor().equals(in101)) {
                    int enrolled = verified.registration.countEnrolled(sec101F26);
                    if (enrolled > 0) {
                        service.GradingService gs = new service.GradingService(verified.notifications, verified.students);
                        int sent = gs.sendSectionAnnouncement(in101, sec101F26, "Welcome to CS101!");
                        assertEquals(enrolled, sent);
                    }
                }
            }

            // FIXED F-21: Overlong name (>100 chars) rejected cleanly with IllegalArgumentException before hitting DB
            assertThrows(IllegalArgumentException.class, () ->
                    ctx.users.signUpStudent("CS-1091", "X".repeat(120),
                            "0119999991", "1234", "1234", 2026, prog, registrar));
        }
    }

    @Test
    void concurrentLastSeatRaceAllowsOnlyOneEnrollmentInDatabase() throws Exception {
        // Pre-seed two PENDING requests from two students for capacity=1 section SEC-RACE-F26
        try (ContextBundle setup = new ContextBundle(openTestConnection())) {
            setup.registration.register(setup.students.findById("CS-1008"),
                    setup.sections.findById("SEC-RACE-F26"), LocalDate.now());
            setup.registration.register(setup.students.findById("CS-1009"),
                    setup.sections.findById("SEC-RACE-F26"), LocalDate.now());
        }

        // Two independent threads & JDBC Connections synchronized at a CyclicBarrier
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Future<String> f1 = pool.submit(() -> {
            try (ContextBundle b1 = new ContextBundle(openTestConnection())) {
                Student s1 = b1.students.findById("CS-1008");
                AcademicStaff a1 = b1.staff.findById("AS-101");
                Enrollment e1 = findSectionEnrollment(s1, "SEC-RACE-F26");
                barrier.await();
                b1.registration.approveRegistration(a1, s1, e1);
                return "APPROVED";
            } catch (RegistrationException ex) {
                return "REJECTED: " + ex.getMessage();
            }
        });

        Future<String> f2 = pool.submit(() -> {
            try (ContextBundle b2 = new ContextBundle(openTestConnection())) {
                Student s2 = b2.students.findById("CS-1009");
                AcademicStaff a2 = b2.staff.findById("AS-102");
                Enrollment e2 = findSectionEnrollment(s2, "SEC-RACE-F26");
                barrier.await();
                b2.registration.approveRegistration(a2, s2, e2);
                return "APPROVED";
            } catch (RegistrationException ex) {
                return "REJECTED: " + ex.getMessage();
            }
        });

        String r1 = f1.get();
        String r2 = f2.get();
        pool.shutdown();

        System.out.println("CONCURRENT_RACE_RESULTS: Thread1=" + r1 + " | Thread2=" + r2);
        assertTrue(("APPROVED".equals(r1) && r2.startsWith("REJECTED"))
                        || ("APPROVED".equals(r2) && r1.startsWith("REJECTED")),
                "Exactly one thread must approve and one must be rejected as full, got: " + r1 + " / " + r2);

        try (Connection verifyConn = openTestConnection();
             PreparedStatement ps = verifyConn.prepareStatement(
                     "SELECT COUNT(*) FROM enrollments WHERE section_id = 'SEC-RACE-F26' AND status = 'ENROLLED'")) {
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int enrolledCount = rs.getInt(1);
                System.out.println("CONCURRENT_RACE_DB_ENROLLED_COUNT=" + enrolledCount);
                assertEquals(1, enrolledCount,
                        "Capacity-1 section must have at most 1 ENROLLED row under concurrent approvals");
            }
        }
    }

    private static Enrollment findSectionEnrollment(Student student, String sectionId) {
        for (Enrollment e : student.getAcademicRecord().getEnrollments()) {
            if (e.getCourseSection().getSectionId().equals(sectionId)) {
                return e;
            }
        }
        throw new AssertionError("Missing enrollment for " + sectionId);
    }
}
