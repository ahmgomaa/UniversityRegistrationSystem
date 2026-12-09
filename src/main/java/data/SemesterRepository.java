package data;

import model.RegistrationPeriod;
import model.Semester;
import model.enums.Term;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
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

    public void add(final Semester semester) {
        if (semester == null) {
            throw new IllegalArgumentException("Semester must not be null");
        }
        if (isDatabaseBacked()) {
            runInTransaction("Could not save new semester.", new SqlWork() {
                @Override
                public void run(Connection conn) throws SQLException {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO semesters (semester_id, term, year, start_date, end_date, "
                                    + "withdrawal_deadline, registration_start, registration_end) "
                                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                        ps.setString(1, semester.getSemesterId());
                        ps.setString(2, semester.getTerm().name());
                        ps.setInt(3, semester.getYear());
                        ps.setDate(4, Date.valueOf(semester.getStartDate()));
                        ps.setDate(5, Date.valueOf(semester.getEndDate()));
                        ps.setDate(6, Date.valueOf(semester.getWithdrawalDeadline()));
                        ps.setDate(7, Date.valueOf(semester.getRegistrationPeriod().getStartDate()));
                        ps.setDate(8, Date.valueOf(semester.getRegistrationPeriod().getEndDate()));
                        ps.executeUpdate();
                    }
                }
            });
        }
        if (isLoaded()) {
            findAll().add(semester);
        }
    }
}
