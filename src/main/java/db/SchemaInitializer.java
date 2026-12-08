package db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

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

        ensureMigrations(connection);

        if (isUsersTableEmpty(connection)) {
            System.out.println("Users table is empty - applying demo_data.sql...");
            cleanOrphanSeedRowsIfUsersEmpty(connection);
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

    private static boolean isUsersTableEmpty(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM users")) {
            return !rs.next() || rs.getInt(1) == 0;
        }
    }

    private static void cleanOrphanSeedRowsIfUsersEmpty(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM notifications");
            statement.executeUpdate("DELETE FROM enrollments");
            statement.executeUpdate("DELETE FROM meeting_times");
            statement.executeUpdate("DELETE FROM course_sections");
            statement.executeUpdate("DELETE FROM students");
            statement.executeUpdate("DELETE FROM staff_members");
        }
    }

    private static void ensureMigrations(Connection connection) throws SQLException {
        ensureEnrollmentStatusEnum(connection);
        migrateLegacyUserIds(connection);
        normalizeUserEmailsAndPhones(connection);
        ensureAdvisorRoles(connection);
        ensureValidSemesterDates(connection);
    }

    private static void ensureEnrollmentStatusEnum(Connection connection) throws SQLException {
        String sql = "SELECT COLUMN_TYPE FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = 'enrollments' "
                + "AND COLUMN_NAME = 'status'";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            if (rs.next()) {
                String columnType = rs.getString(1);
                if (columnType != null
                        && (!columnType.contains("'PENDING'") || !columnType.contains("'REJECTED'"))) {
                    statement.executeUpdate(
                            "ALTER TABLE enrollments MODIFY COLUMN status "
                                    + "ENUM('PENDING','ENROLLED','WITHDRAWN','COMPLETED','REJECTED') NOT NULL");
                }
            }
        }
    }

    private static void migrateLegacyUserIds(Connection connection) throws SQLException {
        Set<String> allIds = new HashSet<String>();
        LinkedHashMap<String, String> userTypes = new LinkedHashMap<String, String>();

        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT user_id, user_type FROM users ORDER BY user_id")) {
            while (rs.next()) {
                String id = rs.getString("user_id");
                String type = rs.getString("user_type");
                if (id != null && type != null) {
                    allIds.add(id);
                    userTypes.put(id, type);
                }
            }
        }

        LinkedHashMap<String, String> renames = new LinkedHashMap<String, String>();
        for (Map.Entry<String, String> entry : userTypes.entrySet()) {
            String id = entry.getKey();
            String type = entry.getValue();
            if (isValidUserIdForType(id, type)) {
                continue;
            }
            String replacement = chooseReplacementId(id, type, allIds);
            allIds.add(replacement);
            renames.put(id, replacement);
        }

        for (Map.Entry<String, String> rename : renames.entrySet()) {
            renameUserIdTransactionally(connection, rename.getKey(), rename.getValue(),
                    userTypes.get(rename.getKey()));
        }
    }

    private static boolean isValidUserIdForType(String id, String type) {
        if ("STUDENT".equals(type)) {
            return id.matches("CS-\\d{4}");
        }
        if ("INSTRUCTOR".equals(type)) {
            return id.matches("IN-\\d{3}");
        }
        if ("STAFF".equals(type)) {
            return id.matches("AS-\\d{3}");
        }
        return true;
    }

    private static String chooseReplacementId(String oldId, String type, Set<String> taken) {
        if ("STAFF".equals(type)) {
            if ("AS-11".equalsIgnoreCase(oldId) && !taken.contains("AS-101")) {
                return "AS-101";
            }
            int num = 101;
            while (taken.contains(String.format("AS-%03d", num))) {
                num++;
            }
            return String.format("AS-%03d", num);
        }
        if ("INSTRUCTOR".equals(type)) {
            if ("IN-11".equalsIgnoreCase(oldId) && !taken.contains("IN-101")) {
                return "IN-101";
            }
            int num = 101;
            while (taken.contains(String.format("IN-%03d", num))) {
                num++;
            }
            return String.format("IN-%03d", num);
        }
        int num = 1001;
        while (taken.contains(String.format("CS-%04d", num))) {
            num++;
        }
        return String.format("CS-%04d", num);
    }

    private static void renameUserIdTransactionally(Connection connection, String oldId,
                                                    String newId, String userType) throws SQLException {
        boolean prevAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            String tempEmail = newId + ".migrating@asu.com";
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO users (user_id, name, email, password_hash, phone, user_type) "
                            + "SELECT ?, name, ?, password_hash, phone, user_type FROM users WHERE user_id = ?")) {
                ps.setString(1, newId);
                ps.setString(2, tempEmail);
                ps.setString(3, oldId);
                ps.executeUpdate();
            }

            if ("STAFF".equals(userType) || "INSTRUCTOR".equals(userType)) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO staff_members (user_id, dept_code, roles) "
                                + "SELECT ?, dept_code, roles FROM staff_members WHERE user_id = ?")) {
                    ps.setString(1, newId);
                    ps.setString(2, oldId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE students SET advisor_id = ? WHERE advisor_id = ?")) {
                    ps.setString(1, newId);
                    ps.setString(2, oldId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE course_sections SET instructor_id = ? WHERE instructor_id = ?")) {
                    ps.setString(1, newId);
                    ps.setString(2, oldId);
                    ps.executeUpdate();
                }
            }

            if ("STUDENT".equals(userType)) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO students (user_id, student_number, admission_year, academic_status, program_id, advisor_id) "
                                + "SELECT ?, CONCAT(student_number, '_TMP'), admission_year, academic_status, program_id, advisor_id "
                                + "FROM students WHERE user_id = ?")) {
                    ps.setString(1, newId);
                    ps.setString(2, oldId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE enrollments SET user_id = ? WHERE user_id = ?")) {
                    ps.setString(1, newId);
                    ps.setString(2, oldId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement(
                        "DELETE FROM students WHERE user_id = ?")) {
                    ps.setString(1, oldId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE students SET student_number = ? WHERE user_id = ?")) {
                    ps.setString(1, newId);
                    ps.setString(2, newId);
                    ps.executeUpdate();
                }
            }

            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE notifications SET recipient_id = ? WHERE recipient_id = ?")) {
                ps.setString(1, newId);
                ps.setString(2, oldId);
                ps.executeUpdate();
            }

            if ("STAFF".equals(userType) || "INSTRUCTOR".equals(userType)) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "DELETE FROM staff_members WHERE user_id = ?")) {
                    ps.setString(1, oldId);
                    ps.executeUpdate();
                }
            }

            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM users WHERE user_id = ?")) {
                ps.setString(1, oldId);
                ps.executeUpdate();
            }

            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE users SET email = ? WHERE user_id = ?")) {
                ps.setString(1, newId + "@asu.com");
                ps.setString(2, newId);
                ps.executeUpdate();
            }

            connection.commit();
            System.out.println("[MIGRATION] Migrated legacy user ID " + oldId + " -> " + newId);
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw e;
        } finally {
            connection.setAutoCommit(prevAutoCommit);
        }
    }

    private static void normalizeUserEmailsAndPhones(Connection connection) throws SQLException {
        ArrayList<String[]> emailFixes = new ArrayList<String[]>();
        ArrayList<String[]> phoneFixes = new ArrayList<String[]>();

        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT user_id, email, phone FROM users")) {
            while (rs.next()) {
                String userId = rs.getString("user_id");
                String email = rs.getString("email");
                String phone = rs.getString("phone");
                if (userId == null) {
                    continue;
                }
                if (!isValidEmail(email)) {
                    emailFixes.add(new String[]{userId, userId.trim() + "@asu.com"});
                }
                if (!isValidPhone(phone)) {
                    phoneFixes.add(new String[]{userId, sanitizePhone(phone)});
                }
            }
        }

        if (!emailFixes.isEmpty()) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE users SET email = ? WHERE user_id = ?")) {
                for (String[] fix : emailFixes) {
                    ps.setString(1, fix[1]);
                    ps.setString(2, fix[0]);
                    ps.executeUpdate();
                }
            }
        }

        if (!phoneFixes.isEmpty()) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE users SET phone = ? WHERE user_id = ?")) {
                for (String[] fix : phoneFixes) {
                    ps.setString(1, fix[1]);
                    ps.setString(2, fix[0]);
                    ps.executeUpdate();
                }
            }
        }
    }

    private static boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        String clean = email.trim();
        int at = clean.indexOf('@');
        int dot = clean.lastIndexOf('.');
        return at > 0
                && at == clean.lastIndexOf('@')
                && dot > at + 1
                && dot < clean.length() - 1
                && !clean.contains(" ")
                && !clean.contains("..");
    }

    private static boolean isValidPhone(String phone) {
        if (phone == null) {
            return false;
        }
        String clean = phone.trim();
        if (clean.length() < 7 || clean.length() > 15) {
            return false;
        }
        for (int i = 0; i < clean.length(); i++) {
            if (!Character.isDigit(clean.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static String sanitizePhone(String phone) {
        StringBuilder digits = new StringBuilder();
        if (phone != null) {
            for (int i = 0; i < phone.length(); i++) {
                if (Character.isDigit(phone.charAt(i))) {
                    digits.append(phone.charAt(i));
                }
            }
        }
        while (digits.length() < 10) {
            digits.append('0');
        }
        if (digits.length() > 15) {
            digits.setLength(15);
        }
        return digits.toString();
    }

    private static void ensureAdvisorRoles(Connection connection) throws SQLException {
        String sql = "SELECT DISTINCT sm.user_id, sm.roles "
                + "FROM students s JOIN staff_members sm ON s.advisor_id = sm.user_id";
        ArrayList<String[]> roleFixes = new ArrayList<String[]>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                String staffId = rs.getString("user_id");
                String roles = rs.getString("roles");
                String safeRoles = roles == null ? "" : roles.trim();
                if (!safeRoles.contains("ADVISOR")) {
                    String updated = safeRoles.isEmpty() ? "ADVISOR" : "ADVISOR," + safeRoles;
                    roleFixes.add(new String[]{staffId, updated});
                }
            }
        }
        if (!roleFixes.isEmpty()) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE staff_members SET roles = ? WHERE user_id = ?")) {
                for (String[] fix : roleFixes) {
                    ps.setString(1, fix[1]);
                    ps.setString(2, fix[0]);
                    ps.executeUpdate();
                }
            }
        }
    }

    private static void ensureValidSemesterDates(Connection connection) throws SQLException {
        String sql = "SELECT semester_id, start_date, end_date, withdrawal_deadline, "
                + "registration_start, registration_end FROM semesters";
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                String id = rs.getString("semester_id");
                Date startD = rs.getDate("start_date");
                Date endD = rs.getDate("end_date");
                Date wdD = rs.getDate("withdrawal_deadline");
                Date regStartD = rs.getDate("registration_start");
                Date regEndD = rs.getDate("registration_end");
                if (startD == null || endD == null || wdD == null || regStartD == null || regEndD == null) {
                    continue;
                }
                LocalDate start = startD.toLocalDate();
                LocalDate end = endD.toLocalDate();
                LocalDate wd = wdD.toLocalDate();
                LocalDate regStart = regStartD.toLocalDate();
                LocalDate regEnd = regEndD.toLocalDate();
                boolean changed = false;
                if (start.isAfter(end)) {
                    end = start.plusDays(90);
                    changed = true;
                }
                if (wd.isBefore(start) || wd.isAfter(end)) {
                    wd = start.plusDays(Math.max(1, (end.toEpochDay() - start.toEpochDay()) / 3));
                    if (wd.isAfter(end)) {
                        wd = end;
                    }
                    changed = true;
                }
                if (regStart.isAfter(regEnd)) {
                    regEnd = regStart.plusDays(14);
                    changed = true;
                }
                if (changed) {
                    try (PreparedStatement ps = connection.prepareStatement(
                            "UPDATE semesters SET end_date = ?, withdrawal_deadline = ?, "
                                    + "registration_end = ? WHERE semester_id = ?")) {
                        ps.setDate(1, Date.valueOf(end));
                        ps.setDate(2, Date.valueOf(wd));
                        ps.setDate(3, Date.valueOf(regEnd));
                        ps.setString(4, id);
                        ps.executeUpdate();
                    }
                }
            }
        }
    }

    private static void executeScript(Connection connection, String resourcePath)
            throws SQLException, IOException {
        ArrayList<String> statements = readStatements(resourcePath);
        try (Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.executeUpdate(sql);
            }
        }
    }

    private static ArrayList<String> readStatements(String resourcePath) throws IOException {
        ArrayList<String> statements = new ArrayList<String>();
        InputStream in = SchemaInitializer.class.getResourceAsStream(resourcePath);
        if (in == null) {
            throw new IOException("Database script resource not found: " + resourcePath);
        }
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            while (line != null) {
                String trimmed = line.trim();
                if (!trimmed.startsWith("--")) {
                    text.append(line).append('\n');
                }
                line = reader.readLine();
            }
        }
        String[] parts = text.toString().split(";");
        for (String part : parts) {
            String sql = part.trim();
            if (!sql.isEmpty()) {
                statements.add(sql);
            }
        }
        return statements;
    }
}
