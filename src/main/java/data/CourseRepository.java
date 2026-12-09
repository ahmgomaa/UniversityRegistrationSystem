package data;

import model.Course;
import model.Department;

import java.sql.Connection;
import java.sql.PreparedStatement;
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
        loadPrerequisites(connection, courses);
        return courses;
    }

    private void loadPrerequisites(Connection conn, ArrayList<Course> courses) throws SQLException {
        String sql = "SELECT course_code, prerequisite_code FROM course_prerequisites";
        try (Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Course course = findIn(courses, rs.getString("course_code"));
                Course prerequisite = findIn(courses, rs.getString("prerequisite_code"));
                if (course != null && prerequisite != null) {
                    course.addPrerequisite(prerequisite);
                }
            }
        }
    }

    public Course findById(String code) {
        return findIn(findAll(), code);
    }

    public void add(final Course course) {
        if (course == null) {
            throw new IllegalArgumentException("Course must not be null");
        }
        if (isDatabaseBacked()) {
            runInTransaction("Could not save new course.", new SqlWork() {
                @Override
                public void run(Connection conn) throws SQLException {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO courses (course_code, course_name, credit_hours, dept_code) "
                                    + "VALUES (?, ?, ?, ?)")) {
                        ps.setString(1, course.getCourseCode());
                        ps.setString(2, course.getCourseName());
                        ps.setInt(3, course.getCreditHours());
                        ps.setString(4, course.getDepartment().getCode());
                        ps.executeUpdate();
                    }
                    for (Course prereq : course.getPrerequisites()) {
                        try (PreparedStatement prePs = conn.prepareStatement(
                                "INSERT INTO course_prerequisites (course_code, prerequisite_code) "
                                        + "VALUES (?, ?)")) {
                            prePs.setString(1, course.getCourseCode());
                            prePs.setString(2, prereq.getCourseCode());
                            prePs.executeUpdate();
                        }
                    }
                }
            });
        }
        if (isLoaded()) {
            findAll().add(course);
        }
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
