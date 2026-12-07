import data.DataAccessException;
import data.DepartmentRepository;
import data.InstructorRepository;
import data.ProgramRepository;
import data.SectionRepository;
import data.SemesterRepository;
import data.StaffRepository;
import data.StudentRepository;
import model.AcademicStaff;
import model.Course;
import model.CourseSection;
import model.Department;
import model.Enrollment;
import model.Instructor;
import model.Notification;
import model.Program;
import model.Semester;
import model.Student;
import model.User;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import model.enums.StaffRole;
import model.exceptions.UnauthorizedActionException;
import service.GraduationService;
import service.GraduationService.GraduationReport;
import service.GradingService;
import service.GradingService.RosterEntry;
import service.InAppNotificationService;
import model.exceptions.RegistrationException;
import service.RegistrationService;
import service.RegistrationService.PendingRequest;
import service.ReportService;
import service.ReportService.SemesterSummary;
import service.ReportService.Transcript;
import service.UserService;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Scanner;

public class ConsoleUI {

    private final DepartmentRepository departments;
    private final ProgramRepository programs;
    private final StudentRepository students;
    private final InstructorRepository instructors;
    private final StaffRepository staff;
    private final SectionRepository sections;
    private final SemesterRepository semesters;
    private final RegistrationService registration;
    private final GradingService grading;
    private final GraduationService graduation;
    private final ReportService reports;
    private final InAppNotificationService notifications;
    private final UserService users;
    private final Scanner scanner = new Scanner(System.in);

    public ConsoleUI(DepartmentRepository departments,
                     ProgramRepository programs,
                     StudentRepository students,
                     InstructorRepository instructors,
                     StaffRepository staff,
                     SectionRepository sections,
                     SemesterRepository semesters,
                     RegistrationService registration,
                     GradingService grading,
                     GraduationService graduation,
                     ReportService reports,
                     InAppNotificationService notifications,
                     UserService users) {
        this.departments = departments;
        this.programs = programs;
        this.students = students;
        this.instructors = instructors;
        this.staff = staff;
        this.sections = sections;
        this.semesters = semesters;
        this.registration = registration;
        this.grading = grading;
        this.graduation = graduation;
        this.reports = reports;
        this.notifications = notifications;
        this.users = users;
    }

    public void run() {
        System.out.println("==============================================================");
        System.out.println("          UNIVERSITY STUDENT REGISTRATION SYSTEM              ");
        System.out.println("==============================================================");

        boolean running = true;
        while (running) {
            System.out.println();
            System.out.println("--- MAIN MENU ---");
            System.out.println("1. Sign In (Student / Instructor / Academic Staff)");
            System.out.println("2. Browse Course Sections by Semester");
            System.out.println("0. Exit");
            System.out.print("Select an option: ");

            String choice = readLine();
            if (choice == null) {
                break;
            }
            if (choice.equals("1")) {
                signInFlow();
            } else if (choice.equals("2")) {
                browseSectionsFlow();
            } else if (choice.equals("0")) {
                System.out.println("Goodbye!");
                running = false;
            } else {
                System.out.println("Invalid option.");
            }
        }
    }

    private void signInFlow() {
        System.out.print("\nUser ID (e.g. CS-1001, IN-101, AS-101): ");
        String userId = readLine();
        if (userId == null || userId.isEmpty()) {
            return;
        }
        System.out.print("Password (4 digits, demo: 1234): ");
        String password = readLine();
        if (password == null) {
            return;
        }

        User user = findUserById(userId.trim());
        if (user == null || !user.verifyPassword(password.trim())) {
            System.out.println("[ACCESS DENIED] Invalid user ID or password.");
            return;
        }

        System.out.println();
        System.out.println("[WELCOME] " + user.getName() + " (" + user.getUserId() + ")");

        if (user instanceof Student) {
            Student student = (Student) user;
            studentPortal(student);
        } else if (user instanceof Instructor) {
            Instructor instructor = (Instructor) user;
            instructorPortal(instructor);
        } else if (user instanceof AcademicStaff) {
            AcademicStaff staff = (AcademicStaff) user;
            staffPortal(staff);
        }
    }

    private User findUserById(String id) {
        User user = students.findById(id);
        if (user != null) {
            return user;
        }
        user = instructors.findById(id);
        if (user != null) {
            return user;
        }
        return staff.findById(id);
    }

    private void studentPortal(Student student) {
        boolean signedIn = true;
        while (signedIn) {
            System.out.println();
            System.out.println("--- STUDENT PORTAL: " + student.getName()
                    + " [" + student.getStudentNumber() + "] ---");
            System.out.println("Status: " + student.getAcademicStatus()
                    + " | Level: " + student.getLevel()
                    + " | Program: " + student.getProgram().getName()
                    + " | Advisor: " + advisorName(student));
            System.out.println("1. Register in a Course Section");
            System.out.println("2. Withdraw from an Active Enrollment");
            System.out.println("3. View Transcript");
            System.out.println("4. Check Graduation Eligibility");
            System.out.println("5. View Notifications ("
                    + notifications.getInbox(student).size() + ")");
            System.out.println("6. Change Password");
            System.out.println("0. Sign Out");
            System.out.print("Select an option: ");

            String choice = readLine();
            if (choice == null || choice.equals("0")) {
                signedIn = false;
            } else if (choice.equals("1")) {
                registerInSection(student);
            } else if (choice.equals("2")) {
                withdrawFromSection(student);
            } else if (choice.equals("3")) {
                printTranscript(student);
            } else if (choice.equals("4")) {
                printGraduationEligibility(student);
            } else if (choice.equals("5")) {
                printNotifications(student);
            } else if (choice.equals("6")) {
                changePassword(student);
            } else {
                System.out.println("Invalid option.");
            }
        }
    }

    private String advisorName(Student student) {
        if (student.getAdvisor() == null) {
            return "None";
        }
        return student.getAdvisor().getName();
    }

    private void registerInSection(Student student) {
        browseSectionsFlow();
        System.out.print("Enter Section ID (e.g. SEC-CS201-F26-01): ");
        String sectionId = readLine();
        if (sectionId == null || sectionId.isEmpty()) {
            return;
        }
        CourseSection section = sections.findById(sectionId.trim());
        if (section == null) {
            System.out.println("[ERROR] Section not found: " + sectionId);
            return;
        }
        try {
            Enrollment e = registration.register(student, section, LocalDate.now());
            students.saveAll();
            System.out.println("[SUBMITTED] Registration request submitted for "
                    + e.getCourseSection() + " (Pending advisor approval)");
        } catch (RegistrationException ex) {
            System.out.println("[REGISTRATION FAILED]");
            for (String err : ex.getErrors()) {
                System.out.println("  - " + err);
            }
        }
    }

    private void withdrawFromSection(Student student) {
        ArrayList<Enrollment> active = new ArrayList<Enrollment>();
        for (Enrollment e : student.getAcademicRecord().getEnrollments()) {
            if (e.getStatus() == EnrollmentStatus.ENROLLED
                    || e.getStatus() == EnrollmentStatus.PENDING) {
                active.add(e);
            }
        }
        if (active.isEmpty()) {
            System.out.println("No active or pending enrollments.");
            return;
        }
        for (Enrollment e : active) {
            System.out.println(" - " + e.getCourseSection().getSectionId()
                    + ": " + e.getCourseSection()
                    + " [" + e.getStatus() + "]");
        }
        System.out.print("Enter Section ID to withdraw/cancel: ");
        String sectionId = readLine();
        if (sectionId == null || sectionId.isEmpty()) {
            return;
        }
        Enrollment target = null;
        for (Enrollment e : active) {
            if (e.getCourseSection().getSectionId().equalsIgnoreCase(sectionId.trim())) {
                target = e;
            }
        }
        if (target == null) {
            System.out.println("[ERROR] Active enrollment not found.");
            return;
        }
        try {
            registration.withdraw(student, target, LocalDate.now());
            students.saveAll();
            System.out.println("[SUCCESS] Withdrawn from " + sectionId);
        } catch (RegistrationException ex) {
            System.out.println("[WITHDRAWAL FAILED] " + ex.getMessage());
        }
    }

    private void changePassword(User user) {
        System.out.print("Current 4-digit password: ");
        String oldPassword = readLine();
        System.out.print("New 4-digit password: ");
        String newPassword = readLine();
        if (oldPassword == null || newPassword == null) {
            return;
        }
        try {
            user.changePassword(oldPassword.trim(), newPassword.trim());
            if (user instanceof Student) {
                students.saveAll();
            }
            System.out.println("[SUCCESS] Password updated.");
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void printNotifications(Student student) {
        ArrayList<Notification> list = notifications.getInbox(student);
        if (list.isEmpty()) {
            System.out.println("No notifications.");
            return;
        }
        for (Notification n : list) {
            System.out.println(" " + n);
        }
    }

    private void instructorPortal(Instructor instructor) {
        boolean signedIn = true;
        while (signedIn) {
            System.out.println();
            System.out.println("--- INSTRUCTOR PORTAL: " + instructor.getName() + " ---");
            System.out.println("1. View Assigned Sections & Roster");
            System.out.println("2. Record Student Grade");
            System.out.println("0. Sign Out");
            System.out.print("Select an option: ");
            String choice = readLine();
            if (choice == null || choice.equals("0")) {
                signedIn = false;
            } else if (choice.equals("1")) {
                viewInstructorSections(instructor);
            } else if (choice.equals("2")) {
                recordGradeFlow(instructor);
            } else {
                System.out.println("Invalid option.");
            }
        }
    }

    private void viewInstructorSections(Instructor instructor) {
        for (Semester semester : sortedSemesters()) {
            for (CourseSection section : sections.findBySemester(semester)) {
                if (section.getInstructor().equals(instructor)) {
                    ArrayList<RosterEntry> roster = grading.getRoster(instructor, section);
                    System.out.println();
                    System.out.println(section.getSectionId() + " | " + section
                            + " [" + semester + "] ("
                            + roster.size() + "/" + section.getCapacity() + ")");
                    for (RosterEntry entry : roster) {
                        System.out.println("  * " + entry.getStudent().getUserId()
                                + " - " + entry.getStudent().getName()
                                + " [" + entry.getEnrollment().getStatus() + "]");
                    }
                }
            }
        }
    }

    private void recordGradeFlow(Instructor instructor) {
        viewInstructorSections(instructor);
        System.out.print("\nSection ID: ");
        String sectionId = readLine();
        System.out.print("Student ID (e.g. CS-1001): ");
        String studentId = readLine();
        System.out.print("Score (0 - 100): ");
        String scoreText = readLine();
        if (sectionId == null || studentId == null || scoreText == null) {
            return;
        }
        try {
            int score = Integer.parseInt(scoreText.trim());
            Student student = students.findById(studentId.trim());
            if (student == null) {
                System.out.println("[ERROR] Student not found.");
                return;
            }
            Enrollment enrollment = null;
            for (Enrollment e : student.getAcademicRecord().getEnrollments()) {
                if (e.getCourseSection().getSectionId().equalsIgnoreCase(sectionId.trim())) {
                    enrollment = e;
                }
            }
            if (enrollment == null) {
                System.out.println("[ERROR] Enrollment not found in this section.");
                return;
            }
            grading.recordGrade(instructor, student, enrollment, score);
            students.saveAll();
            System.out.println("[SUCCESS] Grade recorded: " + enrollment.getGrade());
        } catch (NumberFormatException ex) {
            System.out.println("[ERROR] Score must be an integer between 0 and 100.");
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        } catch (IllegalStateException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void staffPortal(AcademicStaff member) {
        boolean signedIn = true;
        while (signedIn) {
            System.out.println();
            System.out.println("--- ACADEMIC STAFF PORTAL: " + member.getName()
                    + " " + member.getRoles() + " ---");
            System.out.println("1. View All Students");
            System.out.println("2. Update Student Academic Status [REGISTRAR]");
            System.out.println("3. Assign Advisor to Student [ADVISOR]");
            System.out.println("4. View Section Roster [REGISTRAR]");
            System.out.println("5. Review Pending Course Registrations [ADVISOR]");
            System.out.println("6. Register New User [REGISTRAR]");
            System.out.println("0. Sign Out");
            System.out.print("Select an option: ");
            String choice = readLine();
            if (choice == null || choice.equals("0")) {
                signedIn = false;
            } else if (choice.equals("1")) {
                viewAllStudents();
            } else if (choice.equals("2")) {
                updateStudentStatus(member);
            } else if (choice.equals("3")) {
                assignAdvisor(member);
            } else if (choice.equals("4")) {
                viewRosterAsRegistrar(member);
            } else if (choice.equals("5")) {
                reviewPendingRegistrations(member);
            } else if (choice.equals("6")) {
                registerNewUser(member);
            } else {
                System.out.println("Invalid option.");
            }
        }
    }

    private void viewAllStudents() {
        for (Student s : students.findAll()) {
            System.out.println(" - " + s.getUserId() + " | " + s.getName()
                    + " | " + s.getStudentNumber()
                    + " | Status: " + s.getAcademicStatus()
                    + " | CGPA: " + round2(s.getAcademicRecord().calculateCGPA())
                    + " | Credits: " + s.getAcademicRecord().getEarnedCredits());
        }
    }

    private void updateStudentStatus(AcademicStaff member) {
        System.out.print("Student ID (e.g. CS-1001): ");
        String studentId = readLine();
        System.out.print("New Status (ACTIVE, PROBATION, SUSPENDED, GRADUATED): ");
        String statusText = readLine();
        if (studentId == null || statusText == null) {
            return;
        }
        try {
            Student student = students.findById(studentId.trim());
            if (student == null) {
                System.out.println("[ERROR] Student not found.");
                return;
            }
            AcademicStatus status = AcademicStatus.valueOf(statusText.trim().toUpperCase());
            student.updateAcademicStatus(member, status);
            students.saveAll();
            System.out.println("[SUCCESS] Updated status for " + student.getName());
        } catch (IllegalArgumentException | model.exceptions.UnauthorizedActionException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void assignAdvisor(AcademicStaff member) {
        if (!member.hasRole(model.enums.StaffRole.ADVISOR)) {
            System.out.println("[ERROR] ADVISOR role required.");
            return;
        }
        System.out.print("Student ID (e.g. CS-1001): ");
        String studentId = readLine();
        if (studentId == null) {
            return;
        }
        try {
            Student student = students.findById(studentId.trim());
            if (student == null) {
                System.out.println("[ERROR] Student not found.");
                return;
            }
            student.assignAdvisor(member);
            students.saveAll();
            System.out.println("[SUCCESS] Assigned " + member.getName() + " to " + student.getName());
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void viewRosterAsRegistrar(AcademicStaff member) {
        if (!member.hasRole(model.enums.StaffRole.REGISTRAR)) {
            System.out.println("[ERROR] REGISTRAR role required.");
            return;
        }
        System.out.print("Section ID: ");
        String sectionId = readLine();
        if (sectionId == null) {
            return;
        }
        try {
            CourseSection section = sections.findById(sectionId.trim());
            if (section == null) {
                System.out.println("[ERROR] Section not found.");
                return;
            }
            for (RosterEntry r : grading.getRoster(member, section)) {
                System.out.println("  * " + r.getStudent().getUserId()
                        + " - " + r.getStudent().getName()
                        + " [" + r.getEnrollment().getStatus() + "]");
            }
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void reviewPendingRegistrations(AcademicStaff member) {
        ArrayList<PendingRequest> pending;
        try {
            pending = registration.getPendingRequests(member);
        } catch (UnauthorizedActionException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
            return;
        }
        if (pending.isEmpty()) {
            System.out.println("No pending registration requests.");
            return;
        }
        for (int i = 0; i < pending.size(); i++) {
            PendingRequest req = pending.get(i);
            CourseSection section = req.getEnrollment().getCourseSection();
            System.out.println(" " + (i + 1) + ". " + req.getStudent().getUserId()
                    + " - " + req.getStudent().getName()
                    + " | " + section.getSectionId()
                    + " (" + section.getCourse().getCourseCode()
                    + " Sec " + section.getSectionNo()
                    + ", " + section.getSemester() + ")");
        }
        System.out.print("Select request number (or 0 to cancel): ");
        String indexText = readLine();
        if (indexText == null || indexText.equals("0")) {
            return;
        }
        int idx;
        try {
            idx = Integer.parseInt(indexText.trim()) - 1;
        } catch (NumberFormatException ex) {
            System.out.println("[ERROR] Invalid number.");
            return;
        }
        if (idx < 0 || idx >= pending.size()) {
            System.out.println("[ERROR] Selection out of range.");
            return;
        }
        PendingRequest chosen = pending.get(idx);
        System.out.print("Action — Approve (A) or Reject (R): ");
        String action = readLine();
        if (action == null) {
            return;
        }
        try {
            if (action.equalsIgnoreCase("A")) {
                registration.approveRegistration(member, chosen.getStudent(), chosen.getEnrollment());
                System.out.println("[SUCCESS] Approved " + chosen.getStudent().getName()
                        + " for " + chosen.getEnrollment().getCourseSection().getCourse().getCourseCode());
            } else if (action.equalsIgnoreCase("R")) {
                System.out.print("Rejection reason (optional): ");
                String reason = readLine();
                registration.rejectRegistration(member, chosen.getStudent(), chosen.getEnrollment(), reason);
                System.out.println("[SUCCESS] Rejected " + chosen.getStudent().getName()
                        + "'s request for " + chosen.getEnrollment().getCourseSection().getCourse().getCourseCode());
            } else {
                System.out.println("Invalid action.");
            }
        } catch (UnauthorizedActionException | RegistrationException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void registerNewUser(AcademicStaff member) {
        if (!member.hasRole(StaffRole.REGISTRAR)) {
            System.out.println("[ERROR] REGISTRAR role required.");
            return;
        }
        System.out.println("User type: 1. Student  2. Instructor  3. Academic Staff");
        System.out.print("Select type: ");
        String type = readLine();
        if (type == null) {
            return;
        }
        String suggestedId;
        if ("1".equals(type)) {
            suggestedId = users.nextStudentId();
        } else if ("2".equals(type)) {
            suggestedId = users.nextInstructorId();
        } else if ("3".equals(type)) {
            suggestedId = users.nextStaffId();
        } else {
            System.out.println("Invalid user type.");
            return;
        }
        System.out.print("User ID [default " + suggestedId + "]: ");
        String userId = readLine();
        if (userId == null || userId.isEmpty()) {
            userId = suggestedId;
        }
        System.out.print("Full Name: ");
        String name = readLine();
        System.out.print("Phone (7-15 digits): ");
        String phone = readLine();
        System.out.print("Password (4 digits): ");
        String password = readLine();
        if (name == null || phone == null || password == null) {
            return;
        }
        try {
            if ("1".equals(type)) {
                System.out.print("Admission Year [default " + LocalDate.now().getYear() + "]: ");
                String yearText = readLine();
                int year = (yearText == null || yearText.isEmpty())
                        ? LocalDate.now().getYear()
                        : Integer.parseInt(yearText.trim());
                ArrayList<Program> programList = programs.findAll();
                if (programList.isEmpty()) {
                    System.out.println("[ERROR] No programs found.");
                    return;
                }
                for (int i = 0; i < programList.size(); i++) {
                    System.out.println(" " + (i + 1) + ". " + programList.get(i).getName());
                }
                System.out.print("Select program number: ");
                String progText = readLine();
                if (progText == null) {
                    return;
                }
                int progIdx = Integer.parseInt(progText.trim()) - 1;
                if (progIdx < 0 || progIdx >= programList.size()) {
                    System.out.println("[ERROR] Invalid program selection.");
                    return;
                }
                System.out.print("Advisor ID (optional, press Enter to skip): ");
                String advisorId = readLine();
                AcademicStaff advisor = (advisorId == null || advisorId.isEmpty())
                        ? null : staff.findById(advisorId.trim());
                if (advisorId != null && !advisorId.isEmpty() && advisor == null) {
                    System.out.println("[ERROR] Advisor not found: " + advisorId);
                    return;
                }
                Student created = users.registerStudent(member, userId, name, phone, password,
                        userId, year, programList.get(progIdx), advisor);
                System.out.println("[SUCCESS] Registered Student: " + created.getUserId()
                        + " (" + created.getEmail() + ")");
            } else {
                ArrayList<Department> deptList = departments.findAll();
                if (deptList.isEmpty()) {
                    System.out.println("[ERROR] No departments found.");
                    return;
                }
                for (int i = 0; i < deptList.size(); i++) {
                    System.out.println(" " + (i + 1) + ". " + deptList.get(i).getCode()
                            + " - " + deptList.get(i).getName());
                }
                System.out.print("Select department number: ");
                String deptText = readLine();
                if (deptText == null) {
                    return;
                }
                int deptIdx = Integer.parseInt(deptText.trim()) - 1;
                if (deptIdx < 0 || deptIdx >= deptList.size()) {
                    System.out.println("[ERROR] Invalid department selection.");
                    return;
                }
                Department dept = deptList.get(deptIdx);
                if ("2".equals(type)) {
                    Instructor created = users.registerInstructor(
                            member, userId, name, phone, password, dept);
                    System.out.println("[SUCCESS] Registered Instructor: " + created.getUserId()
                            + " (" + created.getEmail() + ")");
                } else {
                    System.out.print("Roles (comma-separated, e.g. ADVISOR,REGISTRAR): ");
                    String rolesText = readLine();
                    ArrayList<StaffRole> roles = new ArrayList<StaffRole>();
                    if (rolesText != null && !rolesText.isEmpty()) {
                        for (String part : rolesText.split(",")) {
                            String val = part.trim().toUpperCase();
                            if (!val.isEmpty()) {
                                roles.add(StaffRole.valueOf(val));
                            }
                        }
                    }
                    AcademicStaff created = users.registerStaff(
                            member, userId, name, phone, password, dept, roles);
                    System.out.println("[SUCCESS] Registered Staff: " + created.getUserId()
                            + " (" + created.getEmail() + ")");
                }
            }
        } catch (NumberFormatException ex) {
            System.out.println("[ERROR] Invalid numeric input.");
        } catch (UnauthorizedActionException | IllegalArgumentException | DataAccessException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void browseSectionsFlow() {
        for (Semester semester : sortedSemesters()) {
            System.out.println();
            System.out.println("=== Semester: " + semester
                    + " (" + semester.getRegistrationPeriod() + ") ===");
            for (CourseSection section : sections.findBySemester(semester)) {
                int enrolled = countEnrolled(section);
                System.out.println("  " + section.getSectionId() + " | " + section
                        + " | Instructor: " + section.getInstructor().getName()
                        + " | Seats: " + enrolled + "/" + section.getCapacity());
            }
        }
    }

    private void printTranscript(Student student) {
        Transcript transcript = reports.transcript(student);
        System.out.println();
        System.out.println("================ OFFICIAL TRANSCRIPT ================");
        System.out.println("Student : " + student.getName() + " (" + student.getStudentNumber() + ")");
        System.out.println("Program : " + student.getProgram().getName());
        System.out.println("Status  : " + student.getAcademicStatus()
                + " | Level: " + student.getLevel()
                + " | CGPA: " + round2(transcript.getCgpa())
                + " | Earned Credits: " + transcript.getEarnedCredits());
        for (SemesterSummary summary : transcript.getSemesters()) {
            System.out.println("  [" + summary.getSemester() + "] Semester GPA: "
                    + round2(summary.getGpa())
                    + " | Attempted Credits: " + summary.getRegisteredCredits());
            for (Enrollment e : summary.getEnrollments()) {
                Course c = e.getCourseSection().getCourse();
                String gradeText = "";
                if (e.getGrade() != null) {
                    gradeText = " | Grade: " + e.getGrade();
                }
                System.out.println("    * " + c.getCourseCode() + " - " + c.getCourseName()
                        + " (" + c.getCreditHours() + " cr) | " + e.getStatus() + gradeText);
            }
        }
        System.out.println("=====================================================");
    }

    private void printGraduationEligibility(Student student) {
        GraduationReport report = graduation.checkGraduationEligibility(student);
        String decision = "NO";
        if (report.isEligible()) {
            decision = "YES";
        }
        System.out.println("Graduation Eligible: " + decision);
        for (String reason : report.getUnmetReasons()) {
            System.out.println("  - " + reason);
        }
    }

    private ArrayList<Semester> sortedSemesters() {
        ArrayList<Semester> list = new ArrayList<Semester>();
        for (Semester s : semesters.findAll()) {
            list.add(s);
        }
        Collections.sort(list);
        return list;
    }

    private int countEnrolled(CourseSection section) {
        int count = 0;
        for (Student s : students.findAll()) {
            for (Enrollment e : s.getAcademicRecord().getEnrollments()) {
                if (e.getStatus() == EnrollmentStatus.ENROLLED
                        && e.getCourseSection().equals(section)) {
                    count++;
                }
            }
        }
        return count;
    }

    private String round2(double value) {
        return "" + (Math.round(value * 100.0) / 100.0);
    }

    private String readLine() {
        if (scanner.hasNextLine()) {
            return scanner.nextLine().trim();
        }
        return null;
    }
}
