package service;

import data.InstructorRepository;
import data.StaffRepository;
import data.StudentRepository;
import model.AcademicStaff;
import model.Department;
import model.Instructor;
import model.Program;
import model.Student;
import model.enums.AcademicStatus;
import model.enums.StaffRole;
import model.exceptions.UnauthorizedActionException;

import java.util.ArrayList;

/**
 * Handles creation and persistence of new Student, Instructor, and AcademicStaff accounts
 * by a REGISTRAR staff member.
 */
public class UserService {

    private final StudentRepository students;
    private final InstructorRepository instructors;
    private final StaffRepository staff;
    private final InAppNotificationService notifications;

    public UserService(StudentRepository students,
                       InstructorRepository instructors,
                       StaffRepository staff,
                       InAppNotificationService notifications) {
        this.students = students;
        this.instructors = instructors;
        this.staff = staff;
        this.notifications = notifications;
    }

    public String nextStudentId() {
        int max = 1000;
        for (Student s : students.findAll()) {
            String id = s.getUserId();
            if (id.matches("CS-\\d{4}")) {
                int num = Integer.parseInt(id.substring(3));
                if (num > max) {
                    max = num;
                }
            }
        }
        return String.format("CS-%04d", max + 1);
    }

    public String nextInstructorId() {
        int max = 100;
        for (Instructor i : instructors.findAll()) {
            String id = i.getUserId();
            if (id.matches("IN-\\d{3}")) {
                int num = Integer.parseInt(id.substring(3));
                if (num > max) {
                    max = num;
                }
            }
        }
        return String.format("IN-%03d", max + 1);
    }

    public String nextStaffId() {
        int max = 100;
        for (AcademicStaff member : staff.findAll()) {
            String id = member.getUserId();
            if (id.matches("AS-\\d{3}")) {
                int num = Integer.parseInt(id.substring(3));
                if (num > max) {
                    max = num;
                }
            }
        }
        return String.format("AS-%03d", max + 1);
    }

    public Student registerStudent(AcademicStaff registrar,
                                   String userId,
                                   String name,
                                   String phone,
                                   String password,
                                   String studentNumber,
                                   int admissionYear,
                                   Program program,
                                   AcademicStaff advisor) throws UnauthorizedActionException {
        requireRegistrar(registrar);
        String resolvedId = isBlank(userId) ? nextStudentId() : userId.trim();
        if (userIdExists(resolvedId)) {
            throw new IllegalArgumentException("User ID already exists: " + resolvedId);
        }
        String resolvedStudentNumber = isBlank(studentNumber) ? resolvedId : studentNumber.trim();
        if (students.findByStudentNumber(resolvedStudentNumber) != null) {
            throw new IllegalArgumentException("Student number already exists: " + resolvedStudentNumber);
        }
        Student student = new Student(resolvedId, name, phone, password,
                resolvedStudentNumber, admissionYear, AcademicStatus.ACTIVE, program, advisor);
        students.add(student);
        notifications.notify(student, "Welcome to the University Registration System!");
        return student;
    }

    public Instructor registerInstructor(AcademicStaff registrar,
                                         String userId,
                                         String name,
                                         String phone,
                                         String password,
                                         Department department) throws UnauthorizedActionException {
        requireRegistrar(registrar);
        String resolvedId = isBlank(userId) ? nextInstructorId() : userId.trim();
        if (userIdExists(resolvedId)) {
            throw new IllegalArgumentException("User ID already exists: " + resolvedId);
        }
        Instructor instructor = new Instructor(resolvedId, name, phone, password, department);
        instructors.add(instructor);
        return instructor;
    }

    public AcademicStaff registerStaff(AcademicStaff registrar,
                                       String userId,
                                       String name,
                                       String phone,
                                       String password,
                                       Department department,
                                       ArrayList<StaffRole> roles) throws UnauthorizedActionException {
        requireRegistrar(registrar);
        if (roles == null || roles.isEmpty()) {
            throw new IllegalArgumentException("Select at least one staff role (ADVISOR or REGISTRAR)");
        }
        String resolvedId = isBlank(userId) ? nextStaffId() : userId.trim();
        if (userIdExists(resolvedId)) {
            throw new IllegalArgumentException("User ID already exists: " + resolvedId);
        }
        AcademicStaff member = new AcademicStaff(resolvedId, name, phone, password, department, roles);
        staff.add(member);
        return member;
    }

    private static void requireRegistrar(AcademicStaff actor) throws UnauthorizedActionException {
        if (actor == null || !actor.hasRole(StaffRole.REGISTRAR)) {
            throw new UnauthorizedActionException("Only a REGISTRAR can register new users");
        }
    }

    private boolean userIdExists(String userId) {
        return students.findById(userId) != null
                || instructors.findById(userId) != null
                || staff.findById(userId) != null;
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
