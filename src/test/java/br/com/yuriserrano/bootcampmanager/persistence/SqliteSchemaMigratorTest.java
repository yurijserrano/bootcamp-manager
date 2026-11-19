package br.com.yuriserrano.bootcampmanager.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteSchemaMigratorTest {

    @TempDir
    Path tempDir;

    private SqliteConnectionFactory createFactory() {
        return new SqliteConnectionFactory(
                tempDir.resolve("migration-test.db"));
    }

    @Test
    void shouldCreateSchemaAndRecordMigration() throws Exception {
        SqliteConnectionFactory factory = createFactory();

        SqliteSchemaMigrator migrator = new SqliteSchemaMigrator(factory);

        migrator.migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            try (ResultSet results = statement.executeQuery("""
                    SELECT COUNT(*)
                    FROM sqlite_master
                    WHERE type = 'table'
                    AND name IN (
                        'bootcamps',
                        'developers',
                        'contents',
                        'enrollments',
                        'completed_contents'
                    )
                    """)) {
                assertTrue(results.next());
                assertEquals(5, results.getInt(1));
            }

            try (ResultSet results = statement.executeQuery("""
                    SELECT version, success
                    FROM flyway_schema_history
                    WHERE version = '1'
                    """)) {
                assertTrue(results.next());
                assertEquals("1", results.getString("version"));
                assertEquals(1, results.getInt("success"));
            }
        }
    }

    @Test
    void shouldPreserveDataWhenMigratedAgain() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        SqliteSchemaMigrator migrator = new SqliteSchemaMigrator(factory);

        migrator.migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO developers (id, name, email)
                    VALUES (1, 'Yuri', 'yuri@example.com')
                    """);
        }

        migrator.migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            try (ResultSet results = statement.executeQuery("""
                    SELECT name
                    FROM developers
                    WHERE id = 1
                    """)) {

                assertTrue(results.next());
                assertEquals("Yuri", results.getString("name"));
            }

            try (ResultSet results = statement.executeQuery("""
                    SELECT COUNT(*)
                    FROM flyway_schema_history
                    WHERE version = '1' AND success = 1
                    """)) {

                assertTrue(results.next());
                assertEquals(1, results.getInt(1));
            }
        }

    }

    @Test
    void shouldRejectEnrollmentInEmptyBootcamp() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO bootcamps
                        (id, name, description, start_date, end_date)
                    VALUES
                        (1, 'Java', 'Java training',
                         '2027-01-10', '2027-02-10')
                    """);

            statement.executeUpdate("""
                    INSERT INTO developers (id, name, email)
                    VALUES (1, 'Yuri', 'yuri@example.com')
                    """);

            assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                            INSERT INTO enrollments
                                (id, developer_id, bootcamp_id)
                            VALUES (100, 1, 1)
                            """));
        }
    }

    @Test
    void shouldProtectCatalogAfterEnrollment() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO bootcamps
                        (id, name, description, start_date, end_date)
                    VALUES
                        (1, 'Java', 'Java training',
                         '2027-01-10', '2027-02-10')
                    """);

            statement.executeUpdate("""
                    INSERT INTO developers (id, name, email)
                    VALUES (1, 'Yuri', 'yuri@example.com')
                    """);

            statement.executeUpdate("""
                    INSERT INTO contents
                        (bootcamp_id, id, position, kind,
                         title, description, duration_hours)
                    VALUES
                        (1, 10, 0, 'COURSE',
                         'Java Basics', 'Introduction', 8)
                    """);

            statement.executeUpdate("""
                    INSERT INTO enrollments
                        (id, developer_id, bootcamp_id)
                    VALUES (100, 1, 1)
                    """);

            try (ResultSet results = statement.executeQuery("""
                    SELECT contents_locked
                    FROM bootcamps
                    WHERE id = 1
                    """)) {

                assertTrue(results.next());
                assertEquals(1, results.getInt(1));
            }

            assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                            INSERT INTO contents
                                (bootcamp_id, id, position, kind,
                                 title, description, duration_hours)
                            VALUES
                                (1, 11, 1, 'COURSE',
                                 'Advanced Java', 'Advanced topics', 10)
                            """));

            assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                            UPDATE contents
                            SET title = 'Modified Title'
                            WHERE bootcamp_id = 1 AND id = 10
                            """));

            assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                            DELETE FROM contents
                            WHERE bootcamp_id = 1 AND id = 10
                            """));

            assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                            UPDATE bootcamps
                            SET contents_locked = 0
                            WHERE id = 1
                            """));
        }
    }

    @Test
    void shouldRejectDuplicateEnrollment() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO bootcamps
                        (id, name, description, start_date, end_date)
                    VALUES
                        (1, 'Java', 'Java training',
                         '2027-01-10', '2027-02-10')
                    """);

            statement.executeUpdate("""
                    INSERT INTO developers (id, name, email)
                    VALUES (1, 'Ruth', 'ruth@example.com')
                    """);

            statement.executeUpdate("""
                    INSERT INTO contents
                        (bootcamp_id, id, position, kind,
                         title, description, duration_hours)
                    VALUES
                        (1, 10, 0, 'COURSE',
                         'Java Basics', 'Introduction', 8)
                    """);

            statement.executeUpdate("""
                    INSERT INTO enrollments
                        (id, developer_id, bootcamp_id)
                    VALUES (100, 1, 1)
                    """);

            assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                            INSERT INTO enrollments
                                (id, developer_id, bootcamp_id)
                            VALUES (101, 1, 1)
                            """));
        }
    }

    @Test
    void shouldRejectCompletionFromAnotherBootcamp() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO bootcamps
                        (id, name, description, start_date, end_date)
                    VALUES
                        (1, 'Java', 'Java training',
                         '2027-01-10', '2027-02-10'),
                        (2, 'Python', 'Python training',
                         '2027-01-10', '2027-02-10')
                    """);

            statement.executeUpdate("""
                    INSERT INTO developers (id, name, email)
                    VALUES (1, 'Beatriz', 'beatriz@example.com')
                    """);

            statement.executeUpdate("""
                    INSERT INTO contents
                        (bootcamp_id, id, position, kind,
                         title, description, duration_hours)
                    VALUES
                        (1, 10, 0, 'COURSE',
                         'Java Basics', 'Introduction', 8),
                        (2, 10, 0, 'COURSE',
                         'Python Basics', 'Introduction', 8)
                    """);

            statement.executeUpdate("""
                    INSERT INTO enrollments
                        (id, developer_id, bootcamp_id)
                    VALUES (100, 1, 1)
                    """);

            assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                            INSERT INTO completed_contents
                                (enrollment_id, bootcamp_id, content_id)
                            VALUES (100, 2, 10)
                            """));

            assertEquals(1, statement.executeUpdate("""
                    INSERT INTO completed_contents
                        (enrollment_id, bootcamp_id, content_id)
                    VALUES (100, 1, 10)
                    """));
        }
    }

    @Test
    void shouldRejectDuplicateContentPositionWithinBootcamp() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO bootcamps
                        (id, name, description, start_date, end_date)
                    VALUES
                        (1, 'Java', 'Java training',
                         '2027-01-10', '2027-02-10'),
                        (2, 'Python', 'Python training',
                         '2027-01-10', '2027-02-10')
                    """);

            assertEquals(3, statement.executeUpdate("""
                    INSERT INTO contents
                        (bootcamp_id, id, position, kind,
                         title, description, duration_hours)
                    VALUES
                        (1, 10, 0, 'COURSE',
                         'Java Basics', 'Introduction', 8),
                        (1, 11, 1, 'COURSE',
                         'Advanced Java', 'Advanced topics', 10),
                        (2, 10, 0, 'COURSE',
                         'Python Basics', 'Introduction', 8)
                    """));

            SQLException exception = assertThrows(SQLException.class,
                    () -> statement.executeUpdate("""
                            INSERT INTO contents
                                (bootcamp_id, id, position, kind,
                                 title, description, duration_hours)
                            VALUES
                                (1, 12, 0, 'COURSE',
                                 'Java Collections', 'Collections API', 6)
                            """));

            assertTrue(exception.getMessage()
                    .contains("UNIQUE constraint failed"));
        }
    }

    @Test
    void shouldRejectInvalidContentSubtypeAttributes() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO bootcamps
                        (id, name, description, start_date, end_date)
                    VALUES
                        (1, 'Java', 'Java training',
                         '2027-01-10', '2027-02-10')
                    """);

            assertEquals(2, statement.executeUpdate("""
                    INSERT INTO contents
                        (bootcamp_id, id, position, kind,
                         title, description,
                         duration_hours, mentorship_date)
                    VALUES
                        (1, 10, 0, 'COURSE',
                         'Java Basics', 'Introduction',
                         8, NULL),
                        (1, 11, 1, 'MENTORSHIP',
                         'Career Guidance', 'Career mentorship',
                         NULL, '2027-01-15')
                    """));

            String[] invalidStatements = {
                    """
                            INSERT INTO contents
                                (bootcamp_id, id, position, kind,
                                 title, description, duration_hours)
                            VALUES
                                (1, 12, 2, 'COURSE',
                                 'Invalid Course', 'Invalid duration', 0)
                            """,
                    """
                            INSERT INTO contents
                                (bootcamp_id, id, position, kind,
                                 title, description,
                                 duration_hours, mentorship_date)
                            VALUES
                                (1, 13, 3, 'COURSE',
                                 'Invalid Course', 'Unexpected date',
                                 8, '2027-01-15')
                            """,
                    """
                            INSERT INTO contents
                                (bootcamp_id, id, position, kind,
                                 title, description,
                                 duration_hours, mentorship_date)
                            VALUES
                                (1, 14, 4, 'MENTORSHIP',
                                 'Invalid Mentorship', 'Unexpected duration',
                                 4, '2027-01-15')
                            """,
                    """
                            INSERT INTO contents
                                (bootcamp_id, id, position, kind,
                                 title, description)
                            VALUES
                                (1, 15, 5, 'MENTORSHIP',
                                 'Invalid Mentorship', 'Missing date')
                            """,
                    """
                            INSERT INTO contents
                                (bootcamp_id, id, position, kind,
                                 title, description, duration_hours)
                            VALUES
                                (1, 16, 6, 'WORKSHOP',
                                 'Invalid Type', 'Unsupported content', 8)
                            """
            };

            for (String sql : invalidStatements) {
                SQLException exception = assertThrows(
                        SQLException.class,
                        () -> statement.executeUpdate(sql));

                assertTrue(exception.getMessage()
                        .contains("CHECK constraint failed"));
            }
        }
    }
}