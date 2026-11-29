package br.com.yuriserrano.bootcampmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BootcampManagerApplicationTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldStartCliAndExitUsingInjectedStreams() {
        StringWriter output = new StringWriter();

        BootcampManagerApplication.run(
                new StringReader("0\n"),
                output);

        String result = output.toString();

        assertTrue(result.contains("=== Bootcamp Manager ==="));
        assertTrue(result.contains("0 - Exit"));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldInitializeDatabaseAndCreateSchema() throws Exception {
        Path databasePath = tempDir.resolve("bootcamp-manager.db");

        SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

        assertTrue(Files.isRegularFile(databasePath));

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "SELECT COUNT(*) FROM developers")) {

            assertTrue(results.next());
            assertEquals(0, results.getInt(1));
        }
    }

    @Test
    void shouldAllowRepeatedDatabaseInitialization() throws Exception {
        Path databasePath = tempDir.resolve("bootcamp-manager.db");

        BootcampManagerApplication.initializeDatabase(databasePath);

        SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM flyway_schema_history
                        WHERE success = 1
                        """)) {

            assertTrue(results.next());
            assertEquals(1, results.getInt(1));
        }
    }
}
