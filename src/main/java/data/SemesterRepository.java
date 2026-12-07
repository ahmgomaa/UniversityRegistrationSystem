package data;

import model.RegistrationPeriod;
import model.Semester;
import model.enums.Term;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;

public class SemesterRepository extends JdbcRepository<Semester> {

    public SemesterRepository(Connection connection) {
        super(connection);
    }

    @Override
    protected ArrayList<Semester> load() throws SQLException {
        ArrayList<Semester> semesters = new ArrayList<Semester>();
        String sql = "SELECT semester_id, term, year, start_date, end_date, "
                + "withdrawal_deadline, registration_start, registration_end FROM semesters";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                RegistrationPeriod period = new RegistrationPeriod(
                        rs.getDate("registration_start").toLocalDate(),
                        rs.getDate("registration_end").toLocalDate());
                semesters.add(new Semester(rs.getString("semester_id"),
                        Term.valueOf(rs.getString("term")), rs.getInt("year"),
                        rs.getDate("start_date").toLocalDate(),
                        rs.getDate("end_date").toLocalDate(),
                        rs.getDate("withdrawal_deadline").toLocalDate(), period));
            }
        }
        return semesters;
    }

    public Semester findById(String semesterId) {
        for (Semester semester : findAll()) {
            if (semester.getSemesterId().equals(semesterId)) {
                return semester;
            }
        }
        return null;
    }
}
