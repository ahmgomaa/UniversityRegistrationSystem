package service;

import data.InstructorRepository;
import data.StaffRepository;
import data.StudentRepository;
import model.AcademicStaff;
import model.Department;
import model.Instructor;
import model.Program;
import model.Student;
import model.User;
import model.enums.AcademicStatus;
import model.enums.StaffRole;
import model.exceptions.UnauthorizedActionException;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Handles self-service Sign Up, registrar advisor/status updates, and password management
 * for Student, Instructor, and AcademicStaff accounts.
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

    public Student signUpStudent(String userId,
                                 String name,
                                 String phone,
                                 String password,
                                 String confirmPassword,
                                 int admissionYear,
                                 Program program,
                                 AcademicStaff advisor) {
        validateConfirmPassword(password, confirmPassword);
        String resolvedId = isBlank(userId) ? nextStudentId() : userId.trim();
        if (userIdExists(resolvedId)) {
            throw new IllegalArgumentException("User ID already exists: " + resolvedId);
        }
        if (students.findByStudentNumber(resolvedId) != null) {
            throw new IllegalArgumentException("Student number already exists: " + resolvedId);
        }
        Student student = new Student(resolvedId, name, phone, password,
                resolvedId, admissionYear, AcademicStatus.ACTIVE, program, advisor);
        students.add(student);
        notifications.notify(student, "Welcome to the University Registration System!");
        return student;
    }

    public Instructor signUpInstructor(String userId,
                                       String name,
                                       String phone,
                                       String password,
                                       String confirmPassword,
                                       Department department) {
        validateConfirmPassword(password, confirmPassword);
        String resolvedId = isBlank(userId) ? nextInstructorId() : userId.trim();
        if (userIdExists(resolvedId)) {
            throw new IllegalArgumentException("User ID already exists: " + resolvedId);
        }
        Instructor instructor = new Instructor(resolvedId, name, phone, password, department);
        instructors.add(instructor);
        notifications.notify(instructor, "Welcome to the University Registration System!");
        return instructor;
    }

    public AcademicStaff signUpStaff(String userId,
                                     String name,
                                     String phone,
                                     String password,
                                     String confirmPassword,
                                     Department department,
                                     ArrayList<StaffRole> roles) {
        validateConfirmPassword(password, confirmPassword);
        if (roles == null || roles.isEmpty()) {
            throw new IllegalArgumentException("Select at least one staff role (ADVISOR or REGISTRAR)");
        }
        String resolvedId = isBlank(userId) ? nextStaffId() : userId.trim();
        if (userIdExists(resolvedId)) {
            throw new IllegalArgumentException("User ID already exists: " + resolvedId);
        }
        AcademicStaff member = new AcademicStaff(resolvedId, name, phone, password, department, roles);
        staff.add(member);
        notifications.notify(member, "Welcome to the University Registration System!");
        return member;
    }

    private static void validateConfirmPassword(String password, String confirmPassword) {
        if (password == null || password.trim().isEmpty()) {
            throw new IllegalArgumentException("Password must not be empty");
        }
        if (confirmPassword == null || confirmPassword.trim().isEmpty()) {
            throw new IllegalArgumentException("Please confirm your password");
        }
        if (!password.trim().equals(confirmPassword.trim())) {
            throw new IllegalArgumentException("Password and confirmation password do not match");
        }
    }

    public void assignAdvisor(AcademicStaff registrar, Student student, AcademicStaff advisor)
            throws UnauthorizedActionException {
        requireRegistrar(registrar);
        if (student == null) {
            throw new IllegalArgumentException("Student must not be null");
        }
        AcademicStaff previous = student.getAdvisor();
        student.assignAdvisor(registrar, advisor);
        try {
            students.save(student);
        } catch (RuntimeException ex) {
            if (previous != null) {
                student.assignAdvisor(registrar, previous);
            }
            throw ex;
        }
        notifications.notify(student, "Assigned academic advisor: " + advisor.getName());
    }

    public void updateAcademicStatus(AcademicStaff registrar, Student student, model.enums.AcademicStatus newStatus)
            throws UnauthorizedActionException {
        requireRegistrar(registrar);
        if (student == null) {
            throw new IllegalArgumentException("Student must not be null");
        }
        model.enums.AcademicStatus previous = student.getAcademicStatus();
        student.updateAcademicStatus(registrar, newStatus);
        try {
            students.save(student);
        } catch (RuntimeException ex) {
            student.applyStanding(previous);
            throw ex;
        }
        notifications.notify(student, "Academic status updated to " + newStatus);
    }

    public void changePassword(User actor, User target, String oldPassword, String newPassword)
            throws UnauthorizedActionException {
        if (actor == null || target == null || !actor.equals(target)) {
            throw new UnauthorizedActionException("Users may only change their own password");
        }
        target.changePassword(oldPassword, newPassword);
        try {
            students.updateUserPassword(target);
        } catch (RuntimeException ex) {
            try {
                target.changePassword(newPassword, oldPassword);
            } catch (Exception ignored) {
            }
            throw ex;
        }
    }

    private static void requireRegistrar(AcademicStaff actor) throws UnauthorizedActionException {
        if (actor == null || !actor.hasRole(StaffRole.REGISTRAR)) {
            throw new UnauthorizedActionException("Only a REGISTRAR can perform this action");
        }
    }

    public User findUserById(String userId) {
        if (userId == null) {
            return null;
        }
        User user = students.findById(userId);
        if (user != null) {
            return user;
        }
        user = instructors.findById(userId);
        if (user != null) {
            return user;
        }
        return staff.findById(userId);
    }

    public User findUserByIdIgnoreCase(String userId) {
        User user = findUserById(userId);
        if (user != null || userId == null) {
            return user;
        }
        String upper = userId.toUpperCase(Locale.ROOT);
        if (!upper.equals(userId)) {
            return findUserById(upper);
        }
        return null;
    }

    private boolean userIdExists(String userId) {
        return findUserById(userId) != null;
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
