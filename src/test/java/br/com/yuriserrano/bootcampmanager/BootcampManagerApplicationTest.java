package br.com.yuriserrano.bootcampmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Optional;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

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
                                output,
                                id -> Optional.empty());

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
                        assertEquals(2, results.getInt(1));
                }
        }

        @Test
        void shouldStartWithConfiguredDatabasePath() {
                Path databasePath = tempDir.resolve("custom.db");
                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("0\n"),
                                output,
                                errors);

                assertEquals(0, exitCode);
                assertTrue(Files.isRegularFile(databasePath));
                assertTrue(output.toString().contains("Goodbye!"));
                assertTrue(errors.toString().isEmpty());
        }

        @Test
        void shouldNotStartCliWhenDatabaseInitializationFails()
                        throws Exception {

                Path regularFile = tempDir.resolve("not-a-directory");
                Files.writeString(regularFile, "test");

                Path databasePath = regularFile.resolve("database.db");

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("0\n"),
                                output,
                                errors);

                assertEquals(1, exitCode);
                assertTrue(errors.toString()
                                .contains("Failed to initialize database:"));
                assertFalse(output.toString()
                                .contains("=== Bootcamp Manager ==="));
        }

        @Test
        void shouldRejectUnexpectedArguments() {
                Path databasePath = tempDir.resolve("unused.db");
                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString(), "extra" },
                                new StringReader("0\n"),
                                output,
                                errors);

                assertEquals(2, exitCode);
                assertFalse(Files.exists(databasePath));
                assertTrue(errors.toString().contains("Usage:"));
                assertFalse(output.toString()
                                .contains("=== Bootcamp Manager ==="));
        }

        @Test
        void shouldRejectBlankDatabasePath() {
                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { "" },
                                new StringReader("0\n"),
                                output,
                                errors);

                assertEquals(2, exitCode);
                assertTrue(errors.toString().contains("Usage:"));
                assertFalse(output.toString()
                                .contains("=== Bootcamp Manager ==="));
        }

        @Test
        void shouldFindDeveloperFromInitializedDatabase() throws Exception {
                Path databasePath = tempDir.resolve("lookup.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                new SqliteDeveloperDao(factory).insert(
                                new Developer(29L, "Ruth", "ruth@example.com"));

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("1\n29\n0\n"),
                                output,
                                errors);

                assertEquals(0, exitCode);
                assertTrue(output.toString().contains("ID: 29"));
                assertTrue(output.toString().contains("Name: Ruth"));
                assertTrue(output.toString().contains("Email: ruth@example.com"));
                assertTrue(errors.toString().isEmpty());
        }
}
