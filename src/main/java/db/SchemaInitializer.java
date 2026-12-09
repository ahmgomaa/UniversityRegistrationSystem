package db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * Ensures the schema tables/triggers exist and seeds demo data only on a fresh empty database.
 * Never mutates or deletes existing user/enrollment data on startup.
 */
public class SchemaInitializer {

    private static final String[] REQUIRED_TABLES = {
            "departments",
            "users",
            "programs",
            "courses",
            "course_prerequisites",
            "program_courses",
            "staff_members",
            "students",
            "semesters",
            "course_sections",
            "meeting_times",
            "enrollments",
            "notifications"
    };

    public static void ensureSchema(Connection connection) throws SQLException, IOException {
        boolean completeSchema = allTablesExist(connection);
        if (!completeSchema) {
            System.out.println("Missing tables detected - applying schema.sql...");
            executeScript(connection, "/schema.sql");
        }

        if (isFreshEmptyDatabase(connection)) {
            System.out.println("Users table is empty - applying demo_data.sql...");
            executeScript(connection, "/demo_data.sql");
            System.out.println("Demo seed data loaded.");
        }
    }

    private static boolean allTablesExist(Connection connection) throws SQLException {
        Set<String> existing = new HashSet<String>();
        String sql = "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = DATABASE()";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                String tableName = rs.getString(1);
                if (tableName != null) {
                    existing.add(tableName.toLowerCase());
                }
            }
        }
        for (String required : REQUIRED_TABLES) {
            if (!existing.contains(required.toLowerCase())) {
                return false;
            }
        }
        return true;
    }

    private static boolean isFreshEmptyDatabase(Connection connection) throws SQLException {
        return countRows(connection, "users") == 0
                && countRows(connection, "enrollments") == 0
                && countRows(connection, "departments") == 0;
    }

    private static int countRows(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void executeScript(Connection connection, String resourcePath)
            throws SQLException, IOException {
        ArrayList<String> statements = readStatements(resourcePath);
        try (Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }
    }

    static ArrayList<String> readStatements(String resourcePath) throws IOException {
        ArrayList<String> statements = new ArrayList<String>();
        InputStream in = SchemaInitializer.class.getResourceAsStream(resourcePath);
        if (in == null) {
            throw new IOException("Database script resource not found: " + resourcePath);
        }
        String delimiter = ";";
        StringBuffer current = new StringBuffer();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                if (trimmed.toUpperCase().startsWith("DELIMITER ")) {
                    String nextDelimiter = trimmed.substring("DELIMITER ".length()).trim();
                    if (!nextDelimiter.isEmpty()) {
                        delimiter = nextDelimiter;
                    }
                    continue;
                }
                current.append(line).append('\n');
                String currentText = current.toString().trim();
                if (currentText.endsWith(delimiter)) {
                    String sql = currentText.substring(0, currentText.length() - delimiter.length()).trim();
                    if (!sql.isEmpty()) {
                        statements.add(sql);
                    }
                    current.setLength(0);
                }
            }
        }
        String leftover = current.toString().trim();
        if (!leftover.isEmpty()) {
            statements.add(leftover);
        }
        return statements;
    }
}
