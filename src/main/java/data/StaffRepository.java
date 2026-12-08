package data;

import db.DatabaseConnection;
import model.AcademicStaff;
import model.Department;
import model.User;
import model.enums.StaffRole;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;

public class StaffRepository extends JdbcRepository<AcademicStaff> {

    private final DepartmentRepository departments;

    public StaffRepository(Connection connection, DepartmentRepository departments) {
        super(connection);
        this.departments = departments;
    }

    @Override
    protected ArrayList<AcademicStaff> load() throws SQLException {
        ArrayList<AcademicStaff> staff = new ArrayList<AcademicStaff>();
        String sql = "SELECT u.user_id, u.name, u.phone, u.password_hash, s.dept_code, s.roles "
                + "FROM users u JOIN staff_members s ON u.user_id = s.user_id "
                + "WHERE u.user_type = 'STAFF'";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Department department = departments.findById(rs.getString("dept_code"));
                staff.add(new AcademicStaff(rs.getString("user_id"), rs.getString("name"),
                        rs.getString("phone"),
                        User.HashedPassword.of(rs.getString("password_hash")),
                        department, parseRoles(rs.getString("roles"))));
            }
        }
        return staff;
    }

    public AcademicStaff findById(String userId) {
        for (AcademicStaff member : findAll()) {
            if (member.getUserId().equals(userId)) {
                return member;
            }
        }
        return null;
    }

    /** Inserts a new user and staff_members row transactionally for academic staff. */
    public void add(AcademicStaff member) {
        boolean prevAutoCommit = true;
        try {
            prevAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement userPs = connection.prepareStatement(
                    "INSERT INTO users (user_id, name, email, password_hash, phone, user_type) "
                            + "VALUES (?, ?, ?, ?, ?, 'STAFF')")) {
                userPs.setString(1, member.getUserId());
                userPs.setString(2, member.getName());
                userPs.setString(3, member.getEmail());
                userPs.setString(4, member.getPasswordHash());
                userPs.setString(5, member.getPhoneNumber());
                userPs.executeUpdate();
            }
            try (PreparedStatement staffPs = connection.prepareStatement(
                    "INSERT INTO staff_members (user_id, dept_code, roles) VALUES (?, ?, ?)")) {
                staffPs.setString(1, member.getUserId());
                staffPs.setString(2, member.getDepartment().getCode());
                staffPs.setString(3, formatRoles(member.getRoles()));
                staffPs.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw new DataAccessException(
                    "Could not save new staff member. " + DatabaseConnection.describeError(e), e);
        } finally {
            try {
                connection.setAutoCommit(prevAutoCommit);
            } catch (SQLException ignored) {
            }
        }
        if (isLoaded()) {
            findAll().add(member);
        }
    }

    private static String formatRoles(ArrayList<StaffRole> roles) {
        StringBuilder text = new StringBuilder();
        for (StaffRole role : roles) {
            if (text.length() > 0) {
                text.append(",");
            }
            text.append(role.name());
        }
        return text.toString();
    }

    private static ArrayList<StaffRole> parseRoles(String rolesText) {
        ArrayList<StaffRole> roles = new ArrayList<StaffRole>();
        if (rolesText == null || rolesText.isEmpty()) {
            return roles;
        }
        for (String part : rolesText.split(",")) {
            String value = part.trim();
            if (!value.isEmpty()) {
                roles.add(StaffRole.valueOf(value));
            }
        }
        return roles;
    }
}
