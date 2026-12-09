package br.com.yuriserrano.bootcampmanager.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

class SqliteImmediateTransactionTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldReserveWriteAccessWhenImmediateTransactionStarts()
            throws Exception {

        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("immediate-test.db"));

        new SqliteSchemaMigrator(factory).migrate();

        try (Connection writer = factory.openImmediateTransaction()) {
            try {
                assertFalse(writer.getAutoCommit());

                try (Statement statement = writer.createStatement();
                        ResultSet results = statement.executeQuery("PRAGMA foreign_keys")) {

                    assertTrue(results.next());
                    assertEquals(1, results.getInt(1));
                }

                try (Connection contender = factory.openConnection();
                        Statement statement = contender.createStatement()) {

                    statement.execute("PRAGMA busy_timeout = 0");

                    SQLException failure = assertThrows(
                            SQLException.class,
                            () -> statement.executeUpdate("""
                                    INSERT INTO developers (id, name, email)
                                    VALUES (1, 'Ruth', 'ruth@example.com')
                                    """));

                    int primaryErrorCode = failure.getErrorCode() & 0xFF;

                    assertEquals(5, primaryErrorCode, "Expected SQLITE_BUSY");
                }

            } finally {
                writer.rollback();
            }
        }

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {

            assertEquals(1, statement.executeUpdate("""
                    INSERT INTO developers (id, name, email)
                    VALUES (1, 'Ruth', 'ruth@example.com')
                    """));
        }
    }

    @Test
    void shouldReleaseWriteAccessBeforeClosingCommittedConnection()
            throws Exception {

        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("commit-test.db"));
        new SqliteSchemaMigrator(factory).migrate();

        try (Connection writer = factory.openImmediateTransaction();
                Statement statement = writer.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO developers (id, name, email)
                    VALUES (1, 'Ruth', 'ruth@example.com')
                    """);

            SqliteConnectionFactory.commitAndEndTransaction(writer);

            try (Connection contender = factory.openConnection();
                    Statement contenderStatement = contender.createStatement()) {
                contenderStatement.execute("PRAGMA busy_timeout = 0");
                assertEquals(1, contenderStatement.executeUpdate("""
                        INSERT INTO developers (id, name, email)
                        VALUES (2, 'Beatriz', 'beatriz@example.com')
                        """));
                assertTrue(new SqliteDeveloperDao(factory)
                        .findById(contender, 1L).isPresent());
            }
        }
    }

    @Test
    void shouldAllowRollbackWhenCommitIsBlockedByReader()
            throws Exception {

        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("rollback-test.db"));
        new SqliteSchemaMigrator(factory).migrate();
        SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

        try (Connection reader = factory.openReadTransaction();
                Connection writer = factory.openImmediateTransaction();
                Statement statement = writer.createStatement()) {
            // The first read holds a shared lock until the reader closes.
            assertTrue(developerDao.findById(reader, 1L).isEmpty());
            statement.execute("PRAGMA busy_timeout = 0");
            statement.executeUpdate("""
                    INSERT INTO developers (id, name, email)
                    VALUES (1, 'Ruth', 'ruth@example.com')
                    """);

            SQLException failure = assertThrows(SQLException.class,
                    () -> SqliteConnectionFactory.commitAndEndTransaction(writer));
            assertEquals(5, failure.getErrorCode() & 0xFF, "Expected SQLITE_BUSY");
            writer.rollback();
        }

        assertTrue(developerDao.findById(1L).isEmpty());
    }
}
