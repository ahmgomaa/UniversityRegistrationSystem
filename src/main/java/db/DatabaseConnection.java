package db;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

public class DatabaseConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/university_registration?useSSL=false&allowPublicKeyRetrieval=true";
    private static final int LOGIN_TIMEOUT_SECONDS = 5;

    private final String url;
    private final String user;
    private final String password;

    public DatabaseConnection(String url, String user, String password) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("Database URL (db.url) must not be empty");
        }
        this.url = url.trim();
        this.user = user == null ? "" : user.trim();
        this.password = password == null ? "" : password;
    }

    public static DatabaseConnection fromProperties() {
        Properties props = new Properties();
        try (InputStream in = DatabaseConnection.class.getResourceAsStream("/db.properties")) {
            if (in != null) {
                props.load(in);
            } else {
                System.err.println("/db.properties not found on classpath; using defaults.");
            }
        } catch (Exception e) {
            System.err.println("Could not read db.properties: " + e.getMessage());
        }
        String url = System.getenv("DB_URL");
        if (url == null || url.trim().isEmpty()) {
            url = props.getProperty("db.url", DEFAULT_URL);
        }
        String user = System.getenv("DB_USER");
        if (user == null || user.trim().isEmpty()) {
            user = props.getProperty("db.user", "root");
        }
        String password = System.getenv("DB_PASSWORD");
        if (password == null) {
            password = props.getProperty("db.password", "");
        }
        return new DatabaseConnection(url, user, password);
    }

    public String getUser() {
        return user;
    }

    public Connection getConnection() throws SQLException {
        if (DriverManager.getLoginTimeout() <= 0) {
            DriverManager.setLoginTimeout(LOGIN_TIMEOUT_SECONDS);
        }
        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw enrichException(e, url, user);
        }
    }

    /** Connects, creating the database and schema first if they are missing. */
    public static Connection open() throws SQLException, IOException {
        return open(fromProperties());
    }

    /** Connects using the given configuration, creating database and schema if missing. */
    public static Connection open(DatabaseConnection db) throws SQLException, IOException {
        Connection connection = null;
        try {
            try {
                connection = db.getConnection();
            } catch (SQLException e) {
                if (isUnknownDatabase(e)) {
                    db.createDatabase();
                    connection = db.getConnection();
                } else {
                    throw e;
                }
            }
            SchemaInitializer.ensureSchema(connection);
            return connection;
        } catch (SQLException e) {
            closeQuietly(connection);
            throw enrichException(e, db.url, db.user);
        } catch (IOException e) {
            closeQuietly(connection);
            throw e;
        } catch (RuntimeException e) {
            closeQuietly(connection);
            throw e;
        }
    }

    public void createDatabase() throws SQLException {
        String databaseName = extractDatabaseName(url);
        if (databaseName == null || databaseName.isEmpty()) {
            return;
        }
        if (!databaseName.matches("[A-Za-z0-9_\\-]+")) {
            throw new SQLException("Invalid database name in db.url: " + databaseName);
        }
        String serverUrl = buildServerUrl(url);
        if (DriverManager.getLoginTimeout() <= 0) {
            DriverManager.setLoginTimeout(LOGIN_TIMEOUT_SECONDS);
        }
        try (Connection connection = DriverManager.getConnection(serverUrl, user, password);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + databaseName + "`");
        } catch (SQLException e) {
            throw enrichException(e, serverUrl, user);
        }
    }

    public static String describeError(Throwable error) {
        if (error == null) {
            return "An unknown database error occurred.";
        }
        SQLException sqlEx = findSqlException(error);
        if (sqlEx != null) {
            DatabaseConnection cfg = fromProperties();
            return formatSqlMessage(sqlEx, cfg.url, cfg.user);
        }
        String msg = error.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            return error.getClass().getSimpleName() + " occurred while accessing the database.";
        }
        return msg.trim();
    }

    private static SQLException enrichException(SQLException e, String url, String user) {
        String friendly = formatSqlMessage(e, url, user);
        if (e.getMessage() != null && e.getMessage().equals(friendly)) {
            return e;
        }
        return new SQLException(friendly, e.getSQLState(), e.getErrorCode(), e);
    }

    private static String formatSqlMessage(SQLException e, String url, String user) {
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        int code = e.getErrorCode();
        String raw = e.getMessage() == null ? "" : e.getMessage().trim();
        String lower = raw.toLowerCase();
        String host = extractHostPort(url);

        if (state.startsWith("08")
                || lower.contains("communications link failure")
                || lower.contains("connection refused")
                || lower.contains("connect timed out")) {
            return "Cannot reach MySQL server at " + host
                    + ". Make sure MySQL is running and check db.url in src/main/resources/db.properties.";
        }
        if (code == 1045 || "28000".equals(state) || lower.contains("access denied for user")) {
            return "MySQL rejected login for user '" + user
                    + "'. Check db.user and db.password in src/main/resources/db.properties.";
        }
        if (code == 1044 || lower.contains("access denied") && lower.contains("database")) {
            return "MySQL user '" + user + "' does not have permission to access or create the database.";
        }
        if (isUnknownDatabase(e)) {
            String dbName = extractDatabaseName(url);
            return "Database '" + (dbName == null ? "university_registration" : dbName)
                    + "' does not exist and could not be accessed.";
        }
        if (code == 1146 || lower.contains("doesn't exist") && lower.contains("table")) {
            return "A required database table is missing (" + firstLine(raw)
                    + "). Restart the application to initialize schema.sql.";
        }
        if (raw.startsWith("Cannot reach MySQL server")
                || raw.startsWith("MySQL rejected login")
                || raw.startsWith("A required database table is missing")) {
            return raw;
        }
        return "Database error: " + firstLine(raw);
    }

    private static boolean isUnknownDatabase(SQLException e) {
        if (e == null) {
            return false;
        }
        if (e.getErrorCode() == 1049) {
            return true;
        }
        String msg = e.getMessage();
        return msg != null && msg.toLowerCase().contains("unknown database");
    }

    private static SQLException findSqlException(Throwable error) {
        Throwable curr = error;
        int depth = 0;
        while (curr != null && depth < 10) {
            if (curr instanceof SQLException) {
                return (SQLException) curr;
            }
            curr = curr.getCause();
            depth++;
        }
        return null;
    }

    private static String firstLine(String text) {
        if (text == null || text.isEmpty()) {
            return "Unknown SQL error";
        }
        int nl = text.indexOf('\n');
        return (nl >= 0 ? text.substring(0, nl) : text).trim();
    }

    private static String extractHostPort(String url) {
        if (url == null) {
            return "localhost:3306";
        }
        int schemeEnd = url.indexOf("://");
        if (schemeEnd < 0) {
            return url;
        }
        String rest = url.substring(schemeEnd + 3);
        int slash = rest.indexOf('/');
        int q = rest.indexOf('?');
        int end = rest.length();
        if (slash >= 0 && slash < end) {
            end = slash;
        }
        if (q >= 0 && q < end) {
            end = q;
        }
        String host = rest.substring(0, end).trim();
        return host.isEmpty() ? "localhost:3306" : host;
    }

    private static String buildServerUrl(String url) {
        String params = "";
        String withoutParams = url;
        int paramIndex = url.indexOf('?');
        if (paramIndex >= 0) {
            withoutParams = url.substring(0, paramIndex);
            params = url.substring(paramIndex);
        }
        int schemeEnd = withoutParams.indexOf("://");
        int slashIndex = withoutParams.lastIndexOf('/');
        if (slashIndex < 0 || (schemeEnd >= 0 && slashIndex <= schemeEnd + 2)) {
            return url;
        }
        return withoutParams.substring(0, slashIndex + 1) + params;
    }

    private static String extractDatabaseName(String url) {
        if (url == null) {
            return null;
        }
        String withoutParams = url;
        int paramIndex = url.indexOf('?');
        if (paramIndex >= 0) {
            withoutParams = url.substring(0, paramIndex);
        }
        int schemeEnd = withoutParams.indexOf("://");
        int slashIndex = withoutParams.lastIndexOf('/');
        if (slashIndex < 0 || slashIndex == withoutParams.length() - 1
                || (schemeEnd >= 0 && slashIndex <= schemeEnd + 2)) {
            return null;
        }
        return withoutParams.substring(slashIndex + 1).trim();
    }

    private static void closeQuietly(Connection connection) {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
        }
    }
}
