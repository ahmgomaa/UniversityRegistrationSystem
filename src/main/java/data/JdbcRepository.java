package data;

import db.DatabaseConnection;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;

/**
 * Base class for the JDBC repositories.
 *
 * A repository reads its table the first time the data is requested and
 * keeps the objects in memory afterwards. Starting the application only
 * opens the connection; nothing is loaded until a screen or a service
 * actually needs it.
 */
public abstract class JdbcRepository<T> {

    protected final Connection connection;

    private ArrayList<T> items;

    protected JdbcRepository(Connection connection) {
        if (connection == null) {
            throw new IllegalArgumentException("Connection must not be null");
        }
        this.connection = connection;
    }

    /** Reads all rows of this repository from the database. */
    protected abstract ArrayList<T> load() throws SQLException;

    /** The rows, loaded from the database on first use and cached after that. */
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

    /** Drops the cache so the next access reads the database again. */
    public final void reload() {
        items = null;
    }

    protected final boolean isLoaded() {
        return items != null;
    }
}
