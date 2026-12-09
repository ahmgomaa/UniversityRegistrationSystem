package ui;

import data.CourseRepository;
import data.DepartmentRepository;
import data.InstructorRepository;
import data.ProgramRepository;
import data.SectionRepository;
import data.SemesterRepository;
import data.StaffRepository;
import data.StudentRepository;
import service.CatalogAdminService;
import service.GradingService;
import service.GraduationService;
import service.InAppNotificationService;
import service.RegistrationService;
import service.ReportService;
import service.UserService;

/**
 * Holds the objects the whole UI shares: the repositories and the services.
 * The wiring is exactly the same as in Main — the UI never reimplements
 * registration rules, grading, GPA or graduation logic.
 */
public class AppContext {

    private final DepartmentRepository departments;
    private final CourseRepository courses;
    private final ProgramRepository programs;
    private final StudentRepository students;
    private final InstructorRepository instructors;
    private final StaffRepository staff;
    private final SectionRepository sections;
    private final SemesterRepository semesters;
    private final InAppNotificationService notifications;
    private final RegistrationService registration;
    private final GradingService grading;
    private final GraduationService graduation;
    private final ReportService reports;
    private final UserService users;
    private final CatalogAdminService catalogAdmin;

    public AppContext(DepartmentRepository departments, CourseRepository courses,
                      ProgramRepository programs,
                      StudentRepository students, InstructorRepository instructors,
                      StaffRepository staff, SectionRepository sections,
                      SemesterRepository semesters, InAppNotificationService notifications,
                      RegistrationService registration, GradingService grading,
                      GraduationService graduation, ReportService reports,
                      UserService users, CatalogAdminService catalogAdmin) {
        this.departments = departments;
        this.courses = courses;
        this.programs = programs;
        this.students = students;
        this.instructors = instructors;
        this.staff = staff;
        this.sections = sections;
        this.semesters = semesters;
        this.notifications = notifications;
        this.registration = registration;
        this.grading = grading;
        this.graduation = graduation;
        this.reports = reports;
        this.users = users;
        this.catalogAdmin = catalogAdmin;
    }

    public DepartmentRepository getDepartments() {
        return departments;
    }

    public CourseRepository getCourses() {
        return courses;
    }

    public ProgramRepository getPrograms() {
        return programs;
    }

    public StudentRepository getStudents() {
        return students;
    }

    public InstructorRepository getInstructors() {
        return instructors;
    }

    public StaffRepository getStaff() {
        return staff;
    }

    public SectionRepository getSections() {
        return sections;
    }

    public SemesterRepository getSemesters() {
        return semesters;
    }

    public InAppNotificationService getNotifications() {
        return notifications;
    }

    public RegistrationService getRegistration() {
        return registration;
    }

    public GradingService getGrading() {
        return grading;
    }

    public GraduationService getGraduation() {
        return graduation;
    }

    public ReportService getReports() {
        return reports;
    }

    public UserService getUsers() {
        return users;
    }

    public CatalogAdminService getCatalogAdmin() {
        return catalogAdmin;
    }
}
