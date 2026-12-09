package data;

import db.DatabaseConnection;
import model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;

public abstract class JdbcRepository<T> {

    protected final Connection connection;

    private ArrayList<T> items;

    protected JdbcRepository(Connection connection) {
        if (connection == null) {
            throw new IllegalArgumentException("Connection must not be null");
        }
        this.connection = connection;
    }

    protected boolean isDatabaseBacked() {
        return true;
    }

    protected abstract ArrayList<T> load() throws SQLException;

    public final ArrayList<T> findAll() {
        if (items == null) {
            try {
                items = load();
            } catch (SQLException e) {
                throw new DataAccessException(DatabaseConnection.describeError(e), e);
            } catch (DataAccessException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new DataAccessException(
                        "Invalid record found in the database: " + e.getMessage(), e);
            }
        }
        return items;
    }

    public final void reload() {
        items = null;
    }

    protected final boolean isLoaded() {
        return items != null;
    }

    protected interface SqlWork {
        void run(Connection conn) throws SQLException;
    }

    protected final void runInTransaction(String errorPrefix, SqlWork work) {
        boolean prevAutoCommit = true;
        try {
            prevAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            work.run(connection);
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw new DataAccessException(
                    errorPrefix + " " + DatabaseConnection.describeError(e), e);
        } finally {
            try {
                connection.setAutoCommit(prevAutoCommit);
            } catch (SQLException ignored) {
            }
        }
    }

    protected final void insertUserRow(Connection conn, User user, String userType) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO users (user_id, name, email, password_hash, phone, user_type) "
                        + "VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, user.getUserId());
            ps.setString(2, user.getName());
            ps.setString(3, user.getEmail());
            ps.setString(4, user.getPasswordHash());
            ps.setString(5, user.getPhoneNumber());
            ps.setString(6, userType);
            ps.executeUpdate();
        }
    }

    public final void updateUserPassword(final User user) {
        if (user == null || !isDatabaseBacked()) {
            return;
        }
        runInTransaction("Could not update password.", new SqlWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET password_hash = ? WHERE user_id = ?")) {
                    ps.setString(1, user.getPasswordHash());
                    ps.setString(2, user.getUserId());
                    ps.executeUpdate();
                }
            }
        });
    }
}
