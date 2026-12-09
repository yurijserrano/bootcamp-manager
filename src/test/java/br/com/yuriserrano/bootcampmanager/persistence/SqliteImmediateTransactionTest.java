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
}
