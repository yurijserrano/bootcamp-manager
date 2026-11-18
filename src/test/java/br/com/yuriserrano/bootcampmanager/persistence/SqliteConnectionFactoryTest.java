package br.com.yuriserrano.bootcampmanager.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteConnectionFactoryTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldPersistDataAcrossConnections() throws Exception {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("bootcamp-test.db"));

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "CREATE TABLE sample (id INTEGER PRIMARY KEY, name TEXT NOT NULL)");

            statement.executeUpdate("INSERT INTO sample (id, name) VALUES (1, 'Java')");
        }

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("SELECT name FROM sample WHERE id = 1")) {
            assertTrue(results.next());
            assertEquals("Java", results.getString("name"));
        }
    }

    @Test
    void shouldEnableForeignKeysForEveryConnection() throws Exception {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("foreign-keys.db"));

        for (int i = 0; i < 2; i++) {
            try (Connection connection = factory.openConnection();
                    Statement statement = connection.createStatement();
                    ResultSet results = statement.executeQuery("PRAGMA foreign_keys")) {
                assertTrue(results.next());
                assertEquals(1, results.getInt(1));
            }
        }
    }
}
