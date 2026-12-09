package data;

import model.Course;
import model.Department;
import model.Program;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;

public class ProgramRepository extends JdbcRepository<Program> {

    private final DepartmentRepository departments;
    private final CourseRepository courses;

    public ProgramRepository(Connection connection, DepartmentRepository departments,
                             CourseRepository courses) {
        super(connection);
        this.departments = departments;
        this.courses = courses;
    }

    @Override
    protected ArrayList<Program> load() throws SQLException {
        ArrayList<Program> programs = new ArrayList<Program>();
        String sql = "SELECT program_id, name, dept_code, total_credits, min_cgpa, "
                + "elective_credits, max_credits_per_semester, probation_max_credits, "
                + "probation_cgpa, number_of_levels FROM programs";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Department department = departments.findById(rs.getString("dept_code"));
                programs.add(new Program(rs.getInt("program_id"), rs.getString("name"),
                        department, rs.getInt("total_credits"), rs.getDouble("min_cgpa"),
                        null, null, rs.getInt("elective_credits"),
                        rs.getInt("max_credits_per_semester"),
                        rs.getInt("probation_max_credits"),
                        rs.getDouble("probation_cgpa"), rs.getInt("number_of_levels")));
            }
        }
        loadProgramCourses(connection, programs);
        return programs;
    }

    private void loadProgramCourses(Connection conn, ArrayList<Program> programs) throws SQLException {
        String sql = "SELECT program_id, course_code, course_kind FROM program_courses";
        try (Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Program program = findIn(programs, rs.getInt("program_id"));
                Course course = courses.findById(rs.getString("course_code"));
                if (program == null || course == null) {
                    continue;
                }
                if ("ELECTIVE".equals(rs.getString("course_kind"))) {
                    program.addElectiveCourse(course);
                } else {
                    program.addRequiredCourse(course);
                }
            }
        }
    }

    public Program findById(int programId) {
        return findIn(findAll(), programId);
    }

    private static Program findIn(ArrayList<Program> programs, int programId) {
        for (Program program : programs) {
            if (program.getProgramId() == programId) {
                return program;
            }
        }
        return null;
    }
}
