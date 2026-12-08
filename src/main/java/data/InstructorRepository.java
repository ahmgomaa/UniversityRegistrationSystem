package data;

import db.DatabaseConnection;
import model.Department;
import model.Instructor;
import model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;

public class InstructorRepository extends JdbcRepository<Instructor> {

    private final DepartmentRepository departments;

    public InstructorRepository(Connection connection, DepartmentRepository departments) {
        super(connection);
        this.departments = departments;
    }

    @Override
    protected ArrayList<Instructor> load() throws SQLException {
        ArrayList<Instructor> instructors = new ArrayList<Instructor>();
        String sql = "SELECT u.user_id, u.name, u.phone, u.password_hash, s.dept_code "
                + "FROM users u JOIN staff_members s ON u.user_id = s.user_id "
                + "WHERE u.user_type = 'INSTRUCTOR'";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Department department = departments.findById(rs.getString("dept_code"));
                instructors.add(new Instructor(rs.getString("user_id"), rs.getString("name"),
                        rs.getString("phone"),
                        User.HashedPassword.of(rs.getString("password_hash")), department));
            }
        }
        return instructors;
    }

    public Instructor findById(String userId) {
        for (Instructor instructor : findAll()) {
            if (instructor.getUserId().equals(userId)) {
                return instructor;
            }
        }
        return null;
    }

    /** Inserts a new user and staff_members row transactionally for an instructor. */
    public void add(Instructor instructor) {
        boolean prevAutoCommit = true;
        try {
            prevAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement userPs = connection.prepareStatement(
                    "INSERT INTO users (user_id, name, email, password_hash, phone, user_type) "
                            + "VALUES (?, ?, ?, ?, ?, 'INSTRUCTOR')")) {
                userPs.setString(1, instructor.getUserId());
                userPs.setString(2, instructor.getName());
                userPs.setString(3, instructor.getEmail());
                userPs.setString(4, instructor.getPasswordHash());
                userPs.setString(5, instructor.getPhoneNumber());
                userPs.executeUpdate();
            }
            try (PreparedStatement staffPs = connection.prepareStatement(
                    "INSERT INTO staff_members (user_id, dept_code, roles) VALUES (?, ?, '')")) {
                staffPs.setString(1, instructor.getUserId());
                staffPs.setString(2, instructor.getDepartment().getCode());
                staffPs.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw new DataAccessException(
                    "Could not save new instructor. " + DatabaseConnection.describeError(e), e);
        } finally {
            try {
                connection.setAutoCommit(prevAutoCommit);
            } catch (SQLException ignored) {
            }
        }
        if (isLoaded()) {
            findAll().add(instructor);
        }
    }
}
