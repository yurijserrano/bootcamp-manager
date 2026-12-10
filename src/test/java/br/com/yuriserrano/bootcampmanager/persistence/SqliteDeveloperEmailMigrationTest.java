package br.com.yuriserrano.bootcampmanager.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteEnrollmentDao;

class SqliteDeveloperEmailMigrationTest {

    private static final String LEGACY_EMAIL = "\t Béatriz@Example.com \u2003";

    @TempDir
    Path tempDir;

    @Test
    void shouldEnforceUniqueEmailsInANewDatabase() throws Exception {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(tempDir.resolve("fresh.db"));
        new SqliteSchemaMigrator(factory).migrate();
        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
        dao.insert(new Developer(11L, "Beatriz Domingos", "béatriz@example.com"));

        SQLiteException failure = assertThrows(SQLiteException.class,
                () -> dao.insert(new Developer(29L, "Ruth Santos", "BÉATRIZ@example.com")));
        assertEquals(SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE, failure.getResultCode());
        assertTrue(dao.findById(29L).isEmpty());

        dao.insert(new Developer(29L, "Ruth Santos", "ruth@example.com"));
        try (Connection connection = factory.openConnection();
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE developers SET email = CAST(? AS BLOB) WHERE id = ?")) {
            update.setString(1, " BÉATRIZ@example.com ");
            update.setLong(2, 29L);
            failure = assertThrows(SQLiteException.class, update::executeUpdate);
            assertEquals(SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE, failure.getResultCode());
        }
        assertEquals("ruth@example.com", dao.findById(29L).orElseThrow().getEmail());
        assertSchemaState(factory, "1,2,3", true);
    }

    @Test
    void shouldUpgradeCompatibleVersionTwoWithoutRewritingDevelopersOrProgress() throws Exception {
        String secondEmail = "ruth@example.com";
        SqliteConnectionFactory factory = createVersionTwo(secondEmail);

        new SqliteSchemaMigrator(factory).migrate();

        assertSchemaState(factory, "1,2,3", true);
        assertRecordsAndIntegrity(factory, secondEmail);
        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
        SQLiteException failure = assertThrows(SQLiteException.class,
                () -> dao.insertWithGeneratedId("Yuri Serrano", "BÉATRIZ@example.com"));
        assertEquals(SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE, failure.getResultCode());
    }

    @ParameterizedTest
    @ValueSource(strings = { LEGACY_EMAIL, "  BÉATRIZ@EXAMPLE.COM  " })
    void shouldBlockVersionThreeAndPreserveDataWhenLegacyEmailsConflict(String secondEmail)
            throws Exception {
        SqliteConnectionFactory factory = createVersionTwo(secondEmail);

        FlywayException failure = assertThrows(FlywayException.class,
                () -> new SqliteSchemaMigrator(factory).migrate());

        assertTrue(failure.getMessage().contains("Conflicting developer IDs: 11 and 29"));
        assertSchemaState(factory, "1,2", false);
        assertRecordsAndIntegrity(factory, secondEmail);
    }

    private SqliteConnectionFactory createVersionTwo(String secondEmail) throws Exception {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(tempDir.resolve("legacy.db"));
        Flyway.configure()
                .dataSource(factory.dataSource())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("2"))
                .load()
                .migrate();

        try (Connection connection = factory.openConnection();
                PreparedStatement developers = connection.prepareStatement("""
                        INSERT INTO developers (id, name, email, name_search)
                        VALUES (11, 'Beatriz Domingos', ?, 'beatriz domingos'),
                               (29, 'Ruth Santos', ?, 'ruth santos')
                        """);
                Statement statement = connection.createStatement()) {
            developers.setString(1, LEGACY_EMAIL);
            developers.setString(2, secondEmail);
            assertEquals(2, developers.executeUpdate());
            statement.executeUpdate("""
                    INSERT INTO bootcamps (id, name, description, start_date, end_date)
                    VALUES (41, 'Java Track', 'Java training', '2027-01-01', '2027-01-31')
                    """);
            statement.executeUpdate("""
                    INSERT INTO contents (bootcamp_id, id, position, kind, title, description, duration_hours)
                    VALUES (41, 4, 0, 'COURSE', 'Java Basics', 'Introduction', 8)
                    """);
            statement.executeUpdate("""
                    INSERT INTO enrollments (id, developer_id, bootcamp_id) VALUES (73, 11, 41)
                    """);
            statement.executeUpdate("""
                    INSERT INTO completed_contents (enrollment_id, bootcamp_id, content_id) VALUES (73, 41, 4)
                    """);
        }
        return factory;
    }

    private void assertSchemaState(SqliteConnectionFactory factory, String versions, boolean hasIndex)
            throws Exception {
        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            try (ResultSet results = statement.executeQuery("""
                    SELECT group_concat(version ORDER BY installed_rank), min(success)
                    FROM flyway_schema_history
                    WHERE version IS NOT NULL
                    """)) {
                assertTrue(results.next());
                assertEquals(versions, results.getString(1));
                assertEquals(1, results.getInt(2));
            }
            try (ResultSet results = statement.executeQuery("""
                    SELECT 1 FROM sqlite_schema
                    WHERE type = 'index' AND name = 'developers_email_unique'
                    """)) {
                assertEquals(hasIndex, results.next());
            }
        }
    }

    private void assertRecordsAndIntegrity(SqliteConnectionFactory factory, String secondEmail)
            throws Exception {
        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            try (ResultSet results = statement.executeQuery("SELECT id, email FROM developers ORDER BY id")) {
                assertTrue(results.next());
                assertEquals(11L, results.getLong("id"));
                assertEquals(LEGACY_EMAIL, results.getString("email"));
                assertTrue(results.next());
                assertEquals(29L, results.getLong("id"));
                assertEquals(secondEmail, results.getString("email"));
                assertFalse(results.next());
            }
            try (ResultSet results = statement.executeQuery("PRAGMA integrity_check")) {
                assertTrue(results.next());
                assertEquals("ok", results.getString(1));
                assertFalse(results.next());
            }
            try (ResultSet results = statement.executeQuery("PRAGMA foreign_key_check")) {
                assertFalse(results.next());
            }
        }
        Enrollment enrollment = new SqliteEnrollmentDao(factory).findById(73L).orElseThrow();
        assertEquals(11L, enrollment.getDeveloper().getId());
        assertEquals(41L, enrollment.getBootcamp().getId());
        assertTrue(enrollment.getBootcamp().isContentsLocked());
        assertEquals(4L, enrollment.getCompletedContents().getFirst().getId());
        assertEquals(80L, enrollment.getEarnedXp());
    }
}
