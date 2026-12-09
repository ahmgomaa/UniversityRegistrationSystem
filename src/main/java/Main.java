import data.CourseRepository;
import data.DepartmentRepository;
import data.InstructorRepository;
import data.NotificationRepository;
import data.ProgramRepository;
import data.SectionRepository;
import data.SemesterRepository;
import data.StaffRepository;
import data.StudentRepository;
import db.DatabaseConnection;
import service.CatalogAdminService;
import service.GradingService;
import service.GraduationService;
import service.InAppNotificationService;
import service.RegistrationService;
import service.ReportService;
import service.UserService;

import java.sql.Connection;

public class Main {

    public static void main(String[] args) {
        Connection connection;
        try {
            connection = DatabaseConnection.open();
        } catch (Exception e) {
            System.out.println("[ERROR] Cannot connect to MySQL: " + e.getMessage());
            System.out.println("Check the settings in src/main/resources/db.properties");
            return;
        }

        try {
            start(connection);
        } catch (Exception e) {
            System.out.println("[ERROR] " + e.getMessage());
        } finally {
            try {
                connection.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static void start(Connection connection) throws Exception {
        // The repositories read from MySQL on first use, so nothing is loaded here.
        DepartmentRepository departments = new DepartmentRepository(connection);
        CourseRepository courses = new CourseRepository(connection, departments);
        ProgramRepository programs = new ProgramRepository(connection, departments, courses);
        SemesterRepository semesters = new SemesterRepository(connection);
        InstructorRepository instructors = new InstructorRepository(connection, departments);
        StaffRepository staff = new StaffRepository(connection, departments);
        SectionRepository sections =
                new SectionRepository(connection, courses, instructors, semesters);
        StudentRepository students =
                new StudentRepository(connection, programs, staff, sections);
        NotificationRepository notificationRows =
                new NotificationRepository(connection, students, instructors, staff);

        InAppNotificationService notifications =
                new InAppNotificationService(notificationRows);
        RegistrationService registration =
                new RegistrationService(notifications, students);
        GradingService grading =
                new GradingService(notifications, students);
        GraduationService graduation = new GraduationService();
        ReportService reports = new ReportService();
        UserService users =
                new UserService(students, instructors, staff, notifications);
        CatalogAdminService catalogAdmin =
                new CatalogAdminService(courses, semesters, sections, students);

        ConsoleUI ui = new ConsoleUI(departments, programs, students, instructors, staff,
                sections, semesters, registration, grading, graduation, reports, notifications, users);
        ui.run();
    }
}
