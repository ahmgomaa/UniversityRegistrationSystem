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
import model.enums.LetterGrade;
import model.enums.StaffRole;
import model.exceptions.UnauthorizedActionException;
import service.GraduationService;
import service.GraduationService.GraduationReport;
import service.GradingService;
import service.GradingService.RosterEntry;
import service.GradingService.SectionStats;
import service.InAppNotificationService;
import model.exceptions.RegistrationException;
import service.RegistrationService;
import service.RegistrationService.PendingRequest;
import service.ReportService;
import service.ReportService.SemesterSummary;
import service.ReportService.Transcript;
import service.UserService;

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
            System.out.println("3. Sign Up (Create New Account)");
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
            } else if (choice.equals("3")) {
                signUpFlow();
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

        User user = users.findUserByIdIgnoreCase(userId.trim());
        if (user == null || !user.verifyPassword(password.trim())) {
            System.out.println("[ACCESS DENIED] Invalid user ID or password.");
            return;
        }

        openPortalFor(user);
    }

    private void openPortalFor(User user) {
        System.out.println();
        System.out.println("[WELCOME] " + user.getName() + " (" + user.getUserId() + ")");

        if (user instanceof Student) {
            Student student = (Student) user;
            studentPortal(student);
        } else if (user instanceof Instructor) {
            Instructor instructor = (Instructor) user;
            instructorPortal(instructor);
        } else if (user instanceof AcademicStaff) {
            AcademicStaff member = (AcademicStaff) user;
            staffPortal(member);
        }
    }

    private void signUpFlow() {
        System.out.println();
        System.out.println("--- SIGN UP (CREATE NEW ACCOUNT) ---");
        System.out.println("1. Student  2. Instructor  3. Academic Staff");
        System.out.print("Select account type: ");
        String type = readLine();
        if (type == null) {
            return;
        }
        String t = type.trim();
        if (!t.equals("1") && !t.equals("2") && !t.equals("3")) {
            System.out.println("Invalid account type.");
            return;
        }

        String suggestedId = t.equals("1") ? users.nextStudentId()
                : (t.equals("2") ? users.nextInstructorId() : users.nextStaffId());
        System.out.print("User ID (Enter for " + suggestedId + "): ");
        String userId = readLine();
        System.out.print("Full Name: ");
        String name = readLine();
        System.out.print("Phone Number (7-15 digits): ");
        String phone = readLine();
        System.out.print("Password (4 digits): ");
        String password = readLine();
        System.out.print("Confirm Password (4 digits): ");
        String confirm = readLine();
        if (name == null || phone == null || password == null || confirm == null) {
            return;
        }

        try {
            User created;
            if (t.equals("1")) {
                System.out.print("Admission Year (e.g. 2026): ");
                String yearText = readLine();
                int year = Integer.parseInt(yearText == null ? "" : yearText.trim());
                ArrayList<Program> progList = programs.findAll();
                for (Program p : progList) {
                    System.out.println("  [" + p.getProgramId() + "] " + p.getName());
                }
                System.out.print("Program ID: ");
                String progText = readLine();
                int progId = Integer.parseInt(progText == null ? "" : progText.trim());
                Program program = programs.findById(progId);
                if (program == null) {
                    System.out.println("[ERROR] Program not found.");
                    return;
                }
                System.out.print("Advisor ID (optional, Enter to skip): ");
                String advisorId = readLine();
                AcademicStaff advisor = (advisorId == null || advisorId.trim().isEmpty())
                        ? null : staff.findById(advisorId.trim());
                created = users.signUpStudent(userId, name, phone, password, confirm, year, program, advisor);
            } else {
                ArrayList<Department> deptList = departments.findAll();
                for (Department d : deptList) {
                    System.out.println("  [" + d.getCode() + "] " + d.getName());
                }
                System.out.print("Department Code: ");
                String deptCode = readLine();
                Department dept = deptCode == null ? null : departments.findById(deptCode.trim().toUpperCase());
                if (dept == null) {
                    System.out.println("[ERROR] Department not found.");
                    return;
                }
                if (t.equals("2")) {
                    created = users.signUpInstructor(userId, name, phone, password, confirm, dept);
                } else {
                    System.out.print("Roles (ADVISOR,REGISTRAR or single role): ");
                    String rolesText = readLine();
                    ArrayList<StaffRole> roles = new ArrayList<StaffRole>();
                    if (rolesText != null) {
                        for (String part : rolesText.split(",")) {
                            if (!part.trim().isEmpty()) {
                                roles.add(StaffRole.valueOf(part.trim().toUpperCase()));
                            }
                        }
                    }
                    created = users.signUpStaff(userId, name, phone, password, confirm, dept, roles);
                }
            }
            System.out.println("[SUCCESS] Account created: " + created.getUserId() + " (" + created.getEmail() + ")");
            openPortalFor(created);
        } catch (NumberFormatException ex) {
            System.out.println("[ERROR] Invalid numeric input.");
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        } catch (DataAccessException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void studentPortal(Student student) {
        boolean signedIn = true;
        while (signedIn) {
            System.out.println();
            System.out.println("--- STUDENT PORTAL: " + student.getName()
                    + " [" + student.getStudentNumber() + "] ---");
            int lvl = student.getLevel();
            int totalLvls = student.getProgram().getNumberOfLevels();
            int toNext = student.getCreditsToNextLevel();
            String lvlDetail = lvl < totalLvls && toNext > 0
                    ? lvl + "/" + totalLvls + " (" + toNext + " cr to next)"
                    : lvl + "/" + totalLvls;
            System.out.println("Status: " + student.getAcademicStatus()
                    + " | Level: " + lvlDetail
                    + " | Max Cr/Sem: " + student.getMaxCreditsForCurrentStanding()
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
            Enrollment e = registration.register(student, student, section, students.currentDatabaseDate());
            System.out.println("[SUBMITTED] Registration request submitted for "
                    + e.getCourseSection() + " (Pending advisor approval)");
        } catch (UnauthorizedActionException ex) {
            System.out.println("[REGISTRATION FAILED] " + ex.getMessage());
        } catch (RegistrationException ex) {
            System.out.println("[REGISTRATION FAILED] " + ex.getMessage());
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
            registration.withdraw(student, student, target, students.currentDatabaseDate());
            System.out.println("[SUCCESS] Withdrawn from " + sectionId);
        } catch (UnauthorizedActionException ex) {
            System.out.println("[WITHDRAWAL FAILED] " + ex.getMessage());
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
            users.changePassword(user, user, oldPassword.trim(), newPassword.trim());
            System.out.println("[SUCCESS] Password updated.");
        } catch (UnauthorizedActionException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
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
            System.out.println("3. View Section Statistics & Grade Distribution");
            System.out.println("4. Send Announcement to Section Students");
            System.out.println("5. View My Teaching Schedule");
            System.out.println("6. Change Password");
            System.out.println("0. Sign Out");
            System.out.print("Select an option: ");
            String choice = readLine();
            if (choice == null || choice.equals("0")) {
                signedIn = false;
            } else if (choice.equals("1")) {
                viewInstructorSections(instructor);
            } else if (choice.equals("2")) {
                recordGradeFlow(instructor);
            } else if (choice.equals("3")) {
                viewSectionStatsFlow(instructor);
            } else if (choice.equals("4")) {
                sendAnnouncementFlow(instructor);
            } else if (choice.equals("5")) {
                viewTeachingScheduleFlow(instructor);
            } else if (choice.equals("6")) {
                changePassword(instructor);
            } else {
                System.out.println("Invalid option.");
            }
        }
    }

    private void viewSectionStatsFlow(Instructor instructor) {
        viewInstructorSections(instructor);
        System.out.print("\nSection ID: ");
        String sectionId = readLine();
        if (sectionId == null || sectionId.trim().isEmpty()) {
            return;
        }
        CourseSection section = sections.findById(sectionId.trim());
        if (section == null) {
            System.out.println("[ERROR] Section not found.");
            return;
        }
        try {
            SectionStats stats = grading.computeSectionStats(instructor, section);
            System.out.println("--- STATISTICS FOR " + section.getSectionId() + " ---");
            System.out.println("Total: " + stats.getTotalStudents()
                    + " | Active: " + stats.getEnrolledCount()
                    + " | Graded: " + stats.getGradedCount()
                    + " | Withdrawn: " + stats.getWithdrawnCount());
            System.out.println(String.format("Avg: %.2f | Pass Rate: %.1f%% | High: %d | Low: %d",
                    stats.getAverageScore(), stats.getPassRate(),
                    stats.getHighestScore(), stats.getLowestScore()));
            LetterGrade[] letters = LetterGrade.values();
            int[] counts = stats.getLetterCounts();
            for (int i = 0; i < letters.length; i++) {
                System.out.println("  " + letters[i].display() + ": " + counts[i]);
            }
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void sendAnnouncementFlow(Instructor instructor) {
        viewInstructorSections(instructor);
        System.out.print("\nSection ID: ");
        String sectionId = readLine();
        if (sectionId == null || sectionId.trim().isEmpty()) {
            return;
        }
        CourseSection section = sections.findById(sectionId.trim());
        if (section == null) {
            System.out.println("[ERROR] Section not found.");
            return;
        }
        System.out.print("Announcement message: ");
        String message = readLine();
        try {
            int sent = grading.sendSectionAnnouncement(instructor, section, message);
            System.out.println("[SUCCESS] Sent announcement to " + sent + " enrolled student(s).");
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        } catch (IllegalStateException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void viewTeachingScheduleFlow(Instructor instructor) {
        ArrayList<CourseSection> all = sections.findAll();
        System.out.println(reports.buildInstructorSchedule(
                instructor, all, null, java.time.LocalDateTime.now()));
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
            System.out.println("3. Assign Advisor to Student [REGISTRAR]");
            System.out.println("4. View Section Roster [REGISTRAR]");
            System.out.println("5. Review Pending Course Registrations [ADVISOR]");
            System.out.println("6. Change Password");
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
                changePassword(member);
            } else {
                System.out.println("Invalid option.");
            }
        }
    }

    private void viewAllStudents() {
        for (Student s : students.findAll()) {
            System.out.println(" - " + s.getUserId() + " | " + s.getName()
                    + " | " + s.getStudentNumber()
                    + " | Level: " + s.getLevel() + "/" + s.getProgram().getNumberOfLevels()
                    + " | Status: " + s.getAcademicStatus()
                    + " | CGPA: " + ReportService.round2(s.getAcademicRecord().calculateCGPA())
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
            users.updateAcademicStatus(member, student, status);
            System.out.println("[SUCCESS] Updated status for " + student.getName());
        } catch (IllegalArgumentException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        } catch (UnauthorizedActionException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void assignAdvisor(AcademicStaff member) {
        if (!member.hasRole(StaffRole.REGISTRAR)) {
            System.out.println("[ERROR] REGISTRAR role required.");
            return;
        }
        System.out.print("Student ID (e.g. CS-1001): ");
        String studentId = readLine();
        System.out.print("Advisor ID (e.g. AS-101): ");
        String advisorId = readLine();
        if (studentId == null || advisorId == null) {
            return;
        }
        try {
            Student student = students.findById(studentId.trim());
            AcademicStaff advisor = staff.findById(advisorId.trim());
            if (student == null || advisor == null) {
                System.out.println("[ERROR] Student or advisor not found.");
                return;
            }
            users.assignAdvisor(member, student, advisor);
            System.out.println("[SUCCESS] Assigned " + advisor.getName() + " to " + student.getName());
        } catch (UnauthorizedActionException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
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
        System.out.print("Action - Approve (A) or Reject (R): ");
        String action = readLine();
        if (action == null) {
            return;
        }
        try {
            if (action.equalsIgnoreCase("A")) {
                registration.approveRegistration(
                        member, chosen.getStudent(), chosen.getEnrollment(),
                        students.currentDatabaseDate());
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
        } catch (UnauthorizedActionException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        } catch (RegistrationException ex) {
            System.out.println("[ERROR] " + ex.getMessage());
        }
    }

    private void browseSectionsFlow() {
        for (Semester semester : sortedSemesters()) {
            System.out.println();
            System.out.println("=== Semester: " + semester
                    + " (" + semester.getRegistrationPeriod() + ") ===");
            for (CourseSection section : sections.findBySemester(semester)) {
                int enrolled = registration.countEnrolled(section);
                System.out.println("  " + section.getSectionId()
                        + " | L" + section.getCourse().getCourseLevel()
                        + " | " + section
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
                + " | CGPA: " + ReportService.round2(transcript.getCgpa())
                + " | Earned Credits: " + transcript.getEarnedCredits());
        for (SemesterSummary summary : transcript.getSemesters()) {
            System.out.println("  [" + summary.getSemester() + "] Semester GPA: "
                    + ReportService.round2(summary.getGpa())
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

    private String readLine() {
        if (scanner.hasNextLine()) {
            return scanner.nextLine().trim();
        }
        return null;
    }
}
