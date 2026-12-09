package data;

import db.DatabaseConnection;
import model.Notification;
import model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;

public class NotificationRepository extends JdbcRepository<Notification> {

    private final StudentRepository students;
    private final InstructorRepository instructors;
    private final StaffRepository staff;

    public NotificationRepository(Connection connection, StudentRepository students,
                                  InstructorRepository instructors, StaffRepository staff) {
        super(connection);
        this.students = students;
        this.instructors = instructors;
        this.staff = staff;
    }

    @Override
    protected ArrayList<Notification> load() throws SQLException {
        ArrayList<Notification> notifications = new ArrayList<Notification>();
        String sql = "SELECT recipient_id, message, sent_at FROM notifications";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                User recipient = findUser(rs.getString("recipient_id"));
                if (recipient == null) {
                    continue;
                }
                notifications.add(new Notification(recipient, rs.getString("message"),
                        rs.getTimestamp("sent_at").toLocalDateTime()));
            }
        }
        return notifications;
    }

    public ArrayList<Notification> findByRecipient(User user) {
        ArrayList<Notification> result = new ArrayList<Notification>();
        for (Notification notification : findAll()) {
            if (notification.getRecipient().equals(user)) {
                result.add(notification);
            }
        }
        return result;
    }

    /** Stores a new notification and keeps the cache in sync when it is loaded. */
    public void add(Notification notification) {
        try {
            insertRow(connection, notification);
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not save notification. " + DatabaseConnection.describeError(e), e);
        }
        recordInCache(notification);
    }

    /** Inserts a notification row using a caller-owned transactional connection. */
    public void insertRow(Connection conn, Notification notification) throws SQLException {
        if (conn == null || notification == null) {
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO notifications (recipient_id, message, sent_at) VALUES (?, ?, ?)")) {
            ps.setString(1, notification.getRecipient().getUserId());
            ps.setString(2, notification.getMessage());
            ps.setTimestamp(3, Timestamp.valueOf(notification.getSentAt()));
            ps.executeUpdate();
        }
    }

    /** Appends a notification to the in-memory cache if already loaded. */
    public void recordInCache(Notification notification) {
        if (notification != null && isLoaded()) {
            findAll().add(notification);
        }
    }

    private User findUser(String userId) {
        User user = students.findById(userId);
        if (user != null) {
            return user;
        }
        user = instructors.findById(userId);
        if (user != null) {
            return user;
        }
        return staff.findById(userId);
    }
}
