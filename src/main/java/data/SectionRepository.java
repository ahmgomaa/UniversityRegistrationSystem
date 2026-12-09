package data;

import model.Course;
import model.CourseSection;
import model.Instructor;
import model.MeetingTime;
import model.Semester;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.time.DayOfWeek;
import java.util.ArrayList;

public class SectionRepository extends JdbcRepository<CourseSection> {

    private final CourseRepository courses;
    private final InstructorRepository instructors;
    private final SemesterRepository semesters;

    public SectionRepository(Connection connection, CourseRepository courses,
                             InstructorRepository instructors, SemesterRepository semesters) {
        super(connection);
        this.courses = courses;
        this.instructors = instructors;
        this.semesters = semesters;
    }

    @Override
    protected ArrayList<CourseSection> load() throws SQLException {
        ArrayList<CourseSection> sections = new ArrayList<CourseSection>();
        String sql = "SELECT section_id, course_code, instructor_id, semester_id, "
                + "section_no, capacity FROM course_sections";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                Course course = courses.findById(rs.getString("course_code"));
                Instructor instructor = instructors.findById(rs.getString("instructor_id"));
                Semester semester = semesters.findById(rs.getString("semester_id"));
                sections.add(new CourseSection(rs.getString("section_id"), course, instructor,
                        semester, rs.getString("section_no"), rs.getInt("capacity"), null));
            }
        }
        loadMeetings(connection, sections);
        return sections;
    }

    private void loadMeetings(Connection conn, ArrayList<CourseSection> sections) throws SQLException {
        String sql = "SELECT section_id, meeting_day, start_time, end_time, room FROM meeting_times";
        try (Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                CourseSection section = findIn(sections, rs.getString("section_id"));
                if (section == null) {
                    continue;
                }
                section.addMeeting(new MeetingTime(
                        DayOfWeek.valueOf(rs.getString("meeting_day")),
                        rs.getTime("start_time").toLocalTime(),
                        rs.getTime("end_time").toLocalTime(),
                        rs.getString("room")));
            }
        }
    }

    public CourseSection findById(String sectionId) {
        return findIn(findAll(), sectionId);
    }

    public ArrayList<CourseSection> findBySemester(Semester semester) {
        ArrayList<CourseSection> result = new ArrayList<CourseSection>();
        for (CourseSection section : findAll()) {
            if (section.getSemester().equals(semester)) {
                result.add(section);
            }
        }
        return result;
    }

    public void add(final CourseSection section) {
        if (section == null) {
            throw new IllegalArgumentException("Section must not be null");
        }
        if (isDatabaseBacked()) {
            runInTransaction("Could not save new section.", new SqlWork() {
                @Override
                public void run(Connection conn) throws SQLException {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO course_sections (section_id, course_code, instructor_id, "
                                    + "semester_id, section_no, capacity) VALUES (?, ?, ?, ?, ?, ?)")) {
                        ps.setString(1, section.getSectionId());
                        ps.setString(2, section.getCourse().getCourseCode());
                        ps.setString(3, section.getInstructor().getUserId());
                        ps.setString(4, section.getSemester().getSemesterId());
                        ps.setString(5, section.getSectionNo());
                        ps.setInt(6, section.getCapacity());
                        ps.executeUpdate();
                    }
                    for (MeetingTime m : section.getMeetings()) {
                        try (PreparedStatement mtPs = conn.prepareStatement(
                                "INSERT INTO meeting_times (section_id, meeting_day, start_time, end_time, room) "
                                        + "VALUES (?, ?, ?, ?, ?)")) {
                            mtPs.setString(1, section.getSectionId());
                            mtPs.setString(2, m.getDay().name());
                            mtPs.setTime(3, Time.valueOf(m.getStartTime()));
                            mtPs.setTime(4, Time.valueOf(m.getEndTime()));
                            mtPs.setString(5, m.getRoom());
                            mtPs.executeUpdate();
                        }
                    }
                }
            });
        }
        if (isLoaded()) {
            findAll().add(section);
        }
    }

    public void updateCapacity(final CourseSection section, final int newCapacity) {
        if (section == null) {
            throw new IllegalArgumentException("Section must not be null");
        }
        if (newCapacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        if (isDatabaseBacked()) {
            runInTransaction("Could not update section capacity.", new SqlWork() {
                @Override
                public void run(Connection conn) throws SQLException {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE course_sections SET capacity = ? WHERE section_id = ?")) {
                        ps.setInt(1, newCapacity);
                        ps.setString(2, section.getSectionId());
                        ps.executeUpdate();
                    }
                }
            });
        }
        section.updateCapacity(newCapacity);
    }

    private static CourseSection findIn(ArrayList<CourseSection> sections, String sectionId) {
        for (CourseSection section : sections) {
            if (section.getSectionId().equals(sectionId)) {
                return section;
            }
        }
        return null;
    }
}
