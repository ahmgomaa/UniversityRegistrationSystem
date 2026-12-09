package data;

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
    public void add(final Instructor instructor) {
        runInTransaction("Could not save new instructor.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                insertUserRow(conn, instructor, "INSTRUCTOR");
                try (PreparedStatement staffPs = conn.prepareStatement(
                        "INSERT INTO staff_members (user_id, dept_code, roles) VALUES (?, ?, '')")) {
                    staffPs.setString(1, instructor.getUserId());
                    staffPs.setString(2, instructor.getDepartment().getCode());
                    staffPs.executeUpdate();
                }
            }
        });
        if (isLoaded()) {
            findAll().add(instructor);
        }
    }
}
