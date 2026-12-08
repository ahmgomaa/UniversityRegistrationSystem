package data;

import db.DatabaseConnection;
import model.AcademicStaff;
import model.CourseSection;
import model.Enrollment;
import model.Grade;
import model.Program;
import model.Student;
import model.User;
import model.enums.AcademicStatus;
import model.enums.EnrollmentStatus;
import model.exceptions.InvalidEnrollmentException;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;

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
        loadEnrollments(students);
        return students;
    }

    private void loadEnrollments(ArrayList<Student> students) throws SQLException {
        String sql = "SELECT user_id, section_id, status, score, enrolled_on, withdrawn_on "
                + "FROM enrollments";
        try (Statement statement = connection.createStatement();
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

    /** Inserts a new user and student row transactionally, keeping the cache in sync. */
    public void add(Student student) {
        boolean prevAutoCommit = true;
        try {
            prevAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement userPs = connection.prepareStatement(
                    "INSERT INTO users (user_id, name, email, password_hash, phone, user_type) "
                            + "VALUES (?, ?, ?, ?, ?, 'STUDENT')")) {
                userPs.setString(1, student.getUserId());
                userPs.setString(2, student.getName());
                userPs.setString(3, student.getEmail());
                userPs.setString(4, student.getPasswordHash());
                userPs.setString(5, student.getPhoneNumber());
                userPs.executeUpdate();
            }
            try (PreparedStatement stuPs = connection.prepareStatement(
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
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw new DataAccessException(
                    "Could not save new student. " + DatabaseConnection.describeError(e), e);
        } finally {
            try {
                connection.setAutoCommit(prevAutoCommit);
            } catch (SQLException ignored) {
            }
        }
        if (isLoaded()) {
            findAll().add(student);
        }
    }

    /** Writes one student, the matching user row and all of the student's enrollments back. */
    public void save(Student student) {
        boolean prevAutoCommit = true;
        try {
            prevAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            updateUserRow(student);
            updateStudentRow(student);
            deleteEnrollments(student.getUserId());
            for (Enrollment enrollment : student.getAcademicRecord().getEnrollments()) {
                insertEnrollment(student.getUserId(), enrollment);
            }
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw new DataAccessException(
                    "Could not save student changes. " + DatabaseConnection.describeError(e), e);
        } finally {
            try {
                connection.setAutoCommit(prevAutoCommit);
            } catch (SQLException ignored) {
            }
        }
    }

    /** Saves every student that has been loaded so far. */
    public void saveAll() {
        if (!isLoaded()) {
            return;
        }
        for (Student student : findAll()) {
            save(student);
        }
    }

    private void updateUserRow(Student student) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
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

    private void updateStudentRow(Student student) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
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

    private void deleteEnrollments(String userId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM enrollments WHERE user_id = ?")) {
            ps.setString(1, userId);
            ps.executeUpdate();
        }
    }

    private void insertEnrollment(String userId, Enrollment enrollment) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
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
