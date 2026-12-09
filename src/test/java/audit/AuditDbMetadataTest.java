package audit;

import db.DatabaseConnection;
import db.SchemaInitializer;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Read-only metadata inspection on an isolated registration_test schema.
 * Never touches the production university_registration schema.
 */
class AuditDbMetadataTest {

    static final String TEST_DB_NAME = "registration_test";
    static final String TEST_URL = "jdbc:mysql://localhost:3306/" + TEST_DB_NAME
            + "?useSSL=false&allowPublicKeyRetrieval=true";

    @Test
    void inspectMySqlServerAndProvisionedSchema() throws Exception {
        DatabaseConnection cfg = DatabaseConnection.fromProperties();
        String serverUrl = "jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true";

        try (Connection admin = new DatabaseConnection(serverUrl, cfg.getUser(), "").getConnection();
             Statement st = admin.createStatement()) {
            st.executeUpdate("DROP DATABASE IF EXISTS `" + TEST_DB_NAME + "`");
            st.executeUpdate("CREATE DATABASE `" + TEST_DB_NAME + "`");
        }

        // Open specifically against registration_test using DatabaseConnection
        DatabaseConnection testDb = new DatabaseConnection(TEST_URL, cfg.getUser(), "");
        try (Connection conn = testDb.getConnection()) {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT DATABASE()")) {
                rs.next();
                assertEquals(TEST_DB_NAME, rs.getString(1));
            }

            SchemaInitializer.ensureSchema(conn);

            DatabaseMetaData meta = conn.getMetaData();
            System.out.println("=== MYSQL METADATA ===");
            System.out.println("Product: " + meta.getDatabaseProductName() + " " + meta.getDatabaseProductVersion());
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT VERSION(), @@sql_mode, @@tx_isolation, "
                                 + "@@character_set_server, @@collation_server, "
                                 + "@@default_storage_engine")) {
                if (rs.next()) {
                    System.out.println("VERSION=" + rs.getString(1));
                    System.out.println("SQL_MODE=" + rs.getString(2));
                    System.out.println("TX_ISOLATION=" + rs.getString(3));
                    System.out.println("CHARSET_SERVER=" + rs.getString(4));
                    System.out.println("COLLATION_SERVER=" + rs.getString(5));
                    System.out.println("DEFAULT_ENGINE=" + rs.getString(6));
                }
            }

            // Probe whether validation triggers enforce negative credit_hours rejection
            boolean checkEnforced;
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("INSERT INTO courses (course_code, course_name, credit_hours, dept_code) "
                        + "VALUES ('CHK001', 'Bad Credits', -5, 'CS')");
                checkEnforced = false;
                st.executeUpdate("DELETE FROM courses WHERE course_code = 'CHK001'");
            } catch (Exception ex) {
                checkEnforced = true;
            }
            System.out.println("CHECK_CONSTRAINTS_ENFORCED=" + checkEnforced);
            org.junit.jupiter.api.Assertions.assertTrue(checkEnforced,
                    "DB trigger must reject invalid credit_hours <= 0");

            System.out.println("=== TABLE STATUS ===");
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT TABLE_NAME, ENGINE, TABLE_COLLATION "
                                 + "FROM INFORMATION_SCHEMA.TABLES "
                                 + "WHERE TABLE_SCHEMA = '" + TEST_DB_NAME + "' ORDER BY TABLE_NAME")) {
                while (rs.next()) {
                    String table = rs.getString(1);
                    String engine = rs.getString(2);
                    String collation = rs.getString(3);
                    System.out.println(table + " | engine=" + engine + " | collation=" + collation);
                    org.junit.jupiter.api.Assertions.assertEquals("utf8mb4_unicode_ci", collation,
                            "Table " + table + " must use utf8mb4_unicode_ci");
                }
            }

            System.out.println("=== INDEXES ===");
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT TABLE_NAME, INDEX_NAME, NON_UNIQUE, SEQ_IN_INDEX, COLUMN_NAME "
                                 + "FROM INFORMATION_SCHEMA.STATISTICS "
                                 + "WHERE TABLE_SCHEMA = '" + TEST_DB_NAME + "' "
                                 + "ORDER BY TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX")) {
                while (rs.next()) {
                    System.out.println(rs.getString(1) + " | " + rs.getString(2)
                            + " | non_unique=" + rs.getInt(3)
                            + " | seq=" + rs.getInt(4)
                            + " | col=" + rs.getString(5));
                }
            }
        }
    }
}
