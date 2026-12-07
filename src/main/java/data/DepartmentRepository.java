package data;

import model.Department;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;

public class DepartmentRepository extends JdbcRepository<Department> {

    public DepartmentRepository(Connection connection) {
        super(connection);
    }

    @Override
    protected ArrayList<Department> load() throws SQLException {
        ArrayList<Department> departments = new ArrayList<Department>();
        String sql = "SELECT dept_code, dept_name FROM departments";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                departments.add(new Department(rs.getString("dept_code"),
                        rs.getString("dept_name")));
            }
        }
        return departments;
    }

    public Department findById(String code) {
        for (Department department : findAll()) {
            if (department.getCode().equals(code)) {
                return department;
            }
        }
        return null;
    }
}
