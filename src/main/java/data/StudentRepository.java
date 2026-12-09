package data;

import db.DatabaseConnection;
import model.AcademicStaff;
import model.CourseSection;
import model.Enrollment;
import model.Grade;
import model.Notification;
import model.Program;
import model.Student;
import model.User;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import model.exceptions.InvalidEnrollmentException;
import model.exceptions.RegistrationException;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;

public class StudentRepository extends JdbcRepository<Student> {

    private final ProgramRepository programs;
    private final StaffRepository staff;
    private final SectionRepository sections;

    public StudentRepository(Connection connection, ProgramRepository programs,
                             StaffRepository staff, SectionRepository sections) {
        super(connection);
        this.programs = programs;
        this.staff = staff;
        this.sections = sections;
    }

    @Override
    protected ArrayList<Student> load() throws SQLException {
        ArrayList<Student> students = new ArrayList<Student>();
        String sql = "SELECT u.user_id, u.name, u.phone, u.password_hash, s.student_number, "
                + "s.admission_year, s.academic_status, s.program_id, s.advisor_id "
                + "FROM students s JOIN users u ON s.user_id = u.user_id";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Program program = programs.findById(rs.getInt("program_id"));
                String advisorId = rs.getString("advisor_id");
                AcademicStaff advisor = advisorId == null ? null : staff.findById(advisorId);
                students.add(new Student(rs.getString("user_id"), rs.getString("name"),
                        rs.getString("phone"),
                        User.HashedPassword.of(rs.getString("password_hash")),
                        rs.getString("student_number"), rs.getInt("admission_year"),
                        AcademicStatus.valueOf(rs.getString("academic_status")),
                        program, advisor));
            }
        }
        loadEnrollments(connection, students);
        return students;
    }

    private void loadEnrollments(Connection conn, ArrayList<Student> students) throws SQLException {
        String sql = "SELECT user_id, section_id, status, score, enrolled_on, withdrawn_on "
                + "FROM enrollments ORDER BY enrollment_id";
        try (Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Student student = findIn(students, rs.getString("user_id"));
                CourseSection section = sections.findById(rs.getString("section_id"));
                if (student == null || section == null) {
                    continue;
                }
                Date enrolledDate = rs.getDate("enrolled_on");
                if (enrolledDate == null) {
                    continue;
                }
                Enrollment enrollment = new Enrollment(section, enrolledDate.toLocalDate());
                EnrollmentStatus status = EnrollmentStatus.valueOf(rs.getString("status"));
                int score = rs.getInt("score");
                Grade grade = rs.wasNull() ? null : new Grade(score);
                Date withdrawnOn = rs.getDate("withdrawn_on");
                enrollment.restoreState(status, grade,
                        withdrawnOn == null ? null : withdrawnOn.toLocalDate());
                try {
                    student.getAcademicRecord().addEnrollment(enrollment);
                } catch (InvalidEnrollmentException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }

    public Student findById(String userId) {
        return findIn(findAll(), userId);
    }

    public Student findByStudentNumber(String studentNumber) {
        if (studentNumber == null) {
            return null;
        }
        String clean = studentNumber.trim();
        for (Student student : findAll()) {
            if (student.getStudentNumber().equalsIgnoreCase(clean)) {
                return student;
            }
        }
        return null;
    }

    /** Returns live enrolled seat count from MySQL when DB-backed, or in-memory count in unit stubs. */
    public int countEnrolledLive(CourseSection section) {
        if (!isDatabaseBacked()) {
            int count = 0;
            for (Student s : findAll()) {
                for (Enrollment e : s.getAcademicRecord().getEnrollments()) {
                    if (e.getStatus() == EnrollmentStatus.ENROLLED
                            && e.getCourseSection().equals(section)) {
                        count++;
                    }
                }
            }
            return count;
        }
        try {
            return countEnrolledInDb(connection, section.getSectionId());
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not read section seat count. " + DatabaseConnection.describeError(e), e);
        }
    }

    /** Returns the database server's current date (or local date in unit-test stubs). */
    public LocalDate currentDatabaseDate() {
        if (!isDatabaseBacked()) {
            return LocalDate.now();
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT CURDATE()")) {
            if (rs.next()) {
                Date d = rs.getDate(1);
                if (d != null) {
                    return d.toLocalDate();
                }
            }
            return LocalDate.now();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not read database clock. " + DatabaseConnection.describeError(e), e);
        }
    }

    /** Inserts a new user and student row transactionally, keeping the cache in sync. */
    public void add(final Student student) {
        runInTransaction("Could not save new student.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                insertUserRow(conn, student, "STUDENT");
                try (PreparedStatement stuPs = conn.prepareStatement(
                        "INSERT INTO students (user_id, student_number, admission_year, "
                                + "academic_status, program_id, advisor_id) VALUES (?, ?, ?, ?, ?, ?)")) {
                    stuPs.setString(1, student.getUserId());
                    stuPs.setString(2, student.getStudentNumber());
                    stuPs.setInt(3, student.getAdmissionYear());
                    stuPs.setString(4, student.getAcademicStatus().name());
                    stuPs.setInt(5, student.getProgram().getProgramId());
                    if (student.getAdvisor() != null) {
                        stuPs.setString(6, student.getAdvisor().getUserId());
                    } else {
                        stuPs.setNull(6, Types.VARCHAR);
                    }
                    stuPs.executeUpdate();
                }
            }
        });
        if (isLoaded()) {
            findAll().add(student);
        }
    }

    /** Writes student profile/standing/advisor updates without wiping enrollment history. */
    public void save(final Student student) {
        runInTransaction("Could not save student changes.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                updateUserRow(conn, student);
                updateStudentRow(conn, student);
            }
        });
    }

    /**
     * Atomically locks the target section row, verifies live seat capacity, persists the new
     * PENDING enrollment and notifications in one transaction, and mutates memory only after commit.
     */
    public Enrollment submitPendingEnrollment(final Student student,
                                              final CourseSection section,
                                              LocalDate today,
                                              final Notification studentNotif,
                                              final Notification advisorNotif,
                                              final NotificationRepository notifRepo)
            throws RegistrationException {
        final Enrollment enrollment = new Enrollment(section, today);
        if (!isDatabaseBacked()) {
            ArrayList<Enrollment> removed = removePriorRejected(student, section);
            try {
                student.getAcademicRecord().addEnrollment(enrollment);
                save(student);
            } catch (RuntimeException ex) {
                student.getAcademicRecord().removeEnrollment(enrollment);
                for (Enrollment old : removed) {
                    try {
                        student.getAcademicRecord().addEnrollment(old);
                    } catch (InvalidEnrollmentException ignored) {
                    }
                }
                throw ex;
            } catch (InvalidEnrollmentException e) {
                throw new RuntimeException(e);
            }
            if (studentNotif != null) {
                notifRepo.add(studentNotif);
            }
            if (advisorNotif != null) {
                notifRepo.add(advisorNotif);
            }
            return enrollment;
        }

        final RegistrationException[] regFailure = new RegistrationException[1];
        runInTransaction("Could not submit registration request.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                int capacity = lockSectionCapacity(conn, section.getSectionId());
                int enrolled = countEnrolledInDb(conn, section.getSectionId());
                if (enrolled >= capacity) {
                    regFailure[0] = new RegistrationException(new ArrayList<String>(
                            Collections.singletonList("Section is full (capacity " + capacity + ")")));
                    return;
                }
                try (PreparedStatement del = conn.prepareStatement(
                        "DELETE FROM enrollments WHERE user_id = ? AND section_id = ? AND status = 'REJECTED'")) {
                    del.setString(1, student.getUserId());
                    del.setString(2, section.getSectionId());
                    del.executeUpdate();
                }
                insertEnrollment(conn, student.getUserId(), enrollment);
                notifRepo.insertRow(conn, studentNotif);
                notifRepo.insertRow(conn, advisorNotif);
            }
        });
        if (regFailure[0] != null) {
            throw regFailure[0];
        }

        removePriorRejected(student, section);
        try {
            student.getAcademicRecord().addEnrollment(enrollment);
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        notifRepo.recordInCache(studentNotif);
        notifRepo.recordInCache(advisorNotif);
        return enrollment;
    }

    /**
     * Atomically locks the section row FOR UPDATE, re-verifies live ENROLLED count < capacity,
     * transitions PENDING -> ENROLLED, inserts notification, and updates memory only after commit.
     */
    public void approveEnrollmentTransactionally(final AcademicStaff advisor,
                                                 final Student student,
                                                 final Enrollment enrollment,
                                                 final Notification studentNotif,
                                                 final NotificationRepository notifRepo)
            throws RegistrationException {
        if (!isDatabaseBacked()) {
            try {
                enrollment.approve();
                save(student);
            } catch (RuntimeException ex) {
                enrollment.restoreState(EnrollmentStatus.PENDING, null, null);
                throw ex;
            } catch (InvalidEnrollmentException e) {
                throw new RuntimeException(e);
            }
            notifRepo.add(studentNotif);
            return;
        }

        final String sectionId = enrollment.getCourseSection().getSectionId();
        final RegistrationException[] regFailure = new RegistrationException[1];
        runInTransaction("Could not approve registration.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                int capacity = lockSectionCapacity(conn, sectionId);
                int enrolled = countEnrolledInDb(conn, sectionId);
                if (enrolled >= capacity) {
                    regFailure[0] = new RegistrationException(new ArrayList<String>(
                            Collections.singletonList("Section is full (capacity " + capacity + ")")));
                    return;
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE enrollments SET status = 'ENROLLED', reviewed_by = ?, reviewed_at = NOW() "
                                + "WHERE user_id = ? AND section_id = ? AND status = 'PENDING'")) {
                    ps.setString(1, advisor.getUserId());
                    ps.setString(2, student.getUserId());
                    ps.setString(3, sectionId);
                    if (ps.executeUpdate() == 0) {
                        regFailure[0] = new RegistrationException(new ArrayList<String>(
                                Collections.singletonList("Enrollment is no longer pending approval")));
                        return;
                    }
                }
                notifRepo.insertRow(conn, studentNotif);
            }
        });
        if (regFailure[0] != null) {
            throw regFailure[0];
        }

        try {
            enrollment.approve();
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        notifRepo.recordInCache(studentNotif);
    }

    public void rejectEnrollmentTransactionally(final AcademicStaff advisor,
                                                final Student student,
                                                final Enrollment enrollment,
                                                final Notification studentNotif,
                                                final NotificationRepository notifRepo) {
        if (!isDatabaseBacked()) {
            try {
                enrollment.reject();
                save(student);
            } catch (RuntimeException ex) {
                enrollment.restoreState(EnrollmentStatus.PENDING, null, null);
                throw ex;
            } catch (InvalidEnrollmentException e) {
                throw new RuntimeException(e);
            }
            notifRepo.add(studentNotif);
            return;
        }

        runInTransaction("Could not reject registration.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE enrollments SET status = 'REJECTED', reviewed_by = ?, reviewed_at = NOW() "
                                + "WHERE user_id = ? AND section_id = ? AND status = 'PENDING'")) {
                    ps.setString(1, advisor.getUserId());
                    ps.setString(2, student.getUserId());
                    ps.setString(3, enrollment.getCourseSection().getSectionId());
                    ps.executeUpdate();
                }
                notifRepo.insertRow(conn, studentNotif);
            }
        });

        try {
            enrollment.reject();
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        notifRepo.recordInCache(studentNotif);
    }

    public void withdrawEnrollmentTransactionally(final Student student,
                                                  final Enrollment enrollment,
                                                  final LocalDate date,
                                                  final Notification studentNotif,
                                                  final NotificationRepository notifRepo) {
        final EnrollmentStatus previous = enrollment.getStatus();
        if (!isDatabaseBacked()) {
            try {
                enrollment.withdraw(date);
                save(student);
            } catch (RuntimeException ex) {
                enrollment.restoreState(previous, null, null);
                throw ex;
            } catch (InvalidEnrollmentException e) {
                throw new RuntimeException(e);
            }
            notifRepo.add(studentNotif);
            return;
        }

        runInTransaction("Could not withdraw enrollment.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE enrollments SET status = 'WITHDRAWN', withdrawn_on = ? "
                                + "WHERE user_id = ? AND section_id = ? AND status = ?")) {
                    ps.setDate(1, Date.valueOf(date));
                    ps.setString(2, student.getUserId());
                    ps.setString(3, enrollment.getCourseSection().getSectionId());
                    ps.setString(4, previous.name());
                    ps.executeUpdate();
                }
                notifRepo.insertRow(conn, studentNotif);
            }
        });

        try {
            enrollment.withdraw(date);
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        notifRepo.recordInCache(studentNotif);
    }

    public void recordGradeTransactionally(final Student student,
                                           final Enrollment enrollment,
                                           final Grade grade,
                                           final AcademicStatus nextStanding,
                                           final Notification gradeNotif,
                                           final Notification standingNotif,
                                           final NotificationRepository notifRepo) {
        final AcademicStatus previousStanding = student.getAcademicStatus();
        if (!isDatabaseBacked()) {
            try {
                enrollment.complete(grade);
                if (nextStanding != previousStanding) {
                    student.applyStanding(nextStanding);
                }
                save(student);
            } catch (RuntimeException ex) {
                enrollment.restoreState(EnrollmentStatus.ENROLLED, null, null);
                student.applyStanding(previousStanding);
                throw ex;
            } catch (InvalidEnrollmentException e) {
                throw new RuntimeException(e);
            }
            notifRepo.add(gradeNotif);
            if (standingNotif != null) {
                notifRepo.add(standingNotif);
            }
            return;
        }

        runInTransaction("Could not record grade.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE enrollments SET status = 'COMPLETED', score = ? "
                                + "WHERE user_id = ? AND section_id = ? AND status = 'ENROLLED'")) {
                    ps.setInt(1, grade.getScore());
                    ps.setString(2, student.getUserId());
                    ps.setString(3, enrollment.getCourseSection().getSectionId());
                    ps.executeUpdate();
                }
                if (nextStanding != previousStanding) {
                    try (PreparedStatement stPs = conn.prepareStatement(
                            "UPDATE students SET academic_status = ? WHERE user_id = ?")) {
                        stPs.setString(1, nextStanding.name());
                        stPs.setString(2, student.getUserId());
                        stPs.executeUpdate();
                    }
                }
                notifRepo.insertRow(conn, gradeNotif);
                notifRepo.insertRow(conn, standingNotif);
            }
        });

        try {
            enrollment.complete(grade);
        } catch (InvalidEnrollmentException e) {
            throw new RuntimeException(e);
        }
        if (nextStanding != previousStanding) {
            student.applyStanding(nextStanding);
        }
        notifRepo.recordInCache(gradeNotif);
        notifRepo.recordInCache(standingNotif);
    }

    private static ArrayList<Enrollment> removePriorRejected(Student student, CourseSection section) {
        ArrayList<Enrollment> removed = new ArrayList<Enrollment>();
        for (Enrollment existing : student.getAcademicRecord().getEnrollments()) {
            if (existing.getCourseSection().equals(section)
                    && existing.getStatus() == EnrollmentStatus.REJECTED) {
                student.getAcademicRecord().removeEnrollment(existing);
                removed.add(existing);
            }
        }
        return removed;
    }

    private static int lockSectionCapacity(Connection conn, String sectionId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT capacity FROM course_sections WHERE section_id = ? FOR UPDATE")) {
            ps.setString(1, sectionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Section not found: " + sectionId);
                }
                return rs.getInt(1);
            }
        }
    }

    private static int countEnrolledInDb(Connection conn, String sectionId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM enrollments WHERE section_id = ? AND status = 'ENROLLED'")) {
            ps.setString(1, sectionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private void updateUserRow(Connection conn, Student student) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE users SET name = ?, email = ?, phone = ?, password_hash = ? "
                        + "WHERE user_id = ?")) {
            ps.setString(1, student.getName());
            ps.setString(2, student.getEmail());
            ps.setString(3, student.getPhoneNumber());
            ps.setString(4, student.getPasswordHash());
            ps.setString(5, student.getUserId());
            ps.executeUpdate();
        }
    }

    private void updateStudentRow(Connection conn, Student student) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE students SET academic_status = ?, advisor_id = ? WHERE user_id = ?")) {
            ps.setString(1, student.getAcademicStatus().name());
            if (student.getAdvisor() != null) {
                ps.setString(2, student.getAdvisor().getUserId());
            } else {
                ps.setNull(2, Types.VARCHAR);
            }
            ps.setString(3, student.getUserId());
            ps.executeUpdate();
        }
    }

    private void insertEnrollment(Connection conn, String userId, Enrollment enrollment) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO enrollments (user_id, section_id, status, score, enrolled_on, "
                        + "withdrawn_on) VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, userId);
            ps.setString(2, enrollment.getCourseSection().getSectionId());
            ps.setString(3, enrollment.getStatus().name());
            if (enrollment.getGrade() != null) {
                ps.setInt(4, enrollment.getGrade().getScore());
            } else {
                ps.setNull(4, Types.INTEGER);
            }
            ps.setDate(5, Date.valueOf(enrollment.getEnrolledOn()));
            if (enrollment.getWithdrawnOn() != null) {
                ps.setDate(6, Date.valueOf(enrollment.getWithdrawnOn()));
            } else {
                ps.setNull(6, Types.DATE);
            }
            ps.executeUpdate();
        }
    }

    private static Student findIn(ArrayList<Student> students, String userId) {
        for (Student student : students) {
            if (student.getUserId().equals(userId)) {
                return student;
            }
        }
        return null;
    }
}
