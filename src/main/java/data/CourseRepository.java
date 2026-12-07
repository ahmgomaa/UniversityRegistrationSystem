package data;

import model.Course;
import model.Department;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;

public class CourseRepository extends JdbcRepository<Course> {

    private final DepartmentRepository departments;

    public CourseRepository(Connection connection, DepartmentRepository departments) {
        super(connection);
        this.departments = departments;
    }

    @Override
    protected ArrayList<Course> load() throws SQLException {
        ArrayList<Course> courses = new ArrayList<Course>();
        String sql = "SELECT course_code, course_name, credit_hours, dept_code FROM courses";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Department department = departments.findById(rs.getString("dept_code"));
                courses.add(new Course(rs.getString("course_code"),
                        rs.getString("course_name"), rs.getInt("credit_hours"),
                        null, department));
            }
        }
        loadPrerequisites(courses);
        return courses;
    }

    private void loadPrerequisites(ArrayList<Course> courses) throws SQLException {
        String sql = "SELECT course_code, prerequisite_code FROM course_prerequisites";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Course course = findIn(courses, rs.getString("course_code"));
                Course prerequisite = findIn(courses, rs.getString("prerequisite_code"));
                if (course != null && prerequisite != null) {
                    course.getPrerequisites().add(prerequisite);
                }
            }
        }
    }

    public Course findById(String code) {
        return findIn(findAll(), code);
    }

    private static Course findIn(ArrayList<Course> courses, String code) {
        for (Course course : courses) {
            if (course.getCourseCode().equals(code)) {
                return course;
            }
        }
        return null;
    }
}
