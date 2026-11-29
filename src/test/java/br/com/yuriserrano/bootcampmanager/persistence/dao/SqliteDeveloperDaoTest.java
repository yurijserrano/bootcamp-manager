package br.com.yuriserrano.bootcampmanager.persistence.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;

class SqliteDeveloperDaoTest {

    @TempDir
    Path tempDir;

    private SqliteConnectionFactory createFactory() {
        return new SqliteConnectionFactory(
                tempDir.resolve("developers-test.db"));
    }

    @Test
    void shouldPersistDeveloperAcrossConnections() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);

        Developer developer = new Developer(
                1, "Ruth", "ruth@example.com");

        dao.insert(developer);

        // Simulate reopening the database with a new factory.
        SqliteDeveloperDao reopenedDao = new SqliteDeveloperDao(createFactory());

        Developer restored = reopenedDao.findById(1).orElseThrow();

        assertEquals(1, restored.getId());
        assertEquals("Ruth", restored.getName());
        assertEquals("ruth@example.com", restored.getEmail());
    }

    @Test
    void shouldReturnEmptyWhenDeveloperDoesNotExist() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);

        assertTrue(dao.findById(999).isEmpty());
    }

    @Test
    void shouldRejectDuplicateDeveloperId() throws Exception {
        SqliteConnectionFactory factory = createFactory();
        new SqliteSchemaMigrator(factory).migrate();

        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);

        dao.insert(new Developer(
                1, "Yuri", "yuri@example.com"));

        assertThrows(SQLException.class,
                () -> dao.insert(new Developer(
                        1, "Beatriz", "beatriz@example.com")));
    }

    @Test
    void shouldReadUncommittedDeveloperUsingCallerConnection(
            @TempDir Path tempDir) throws Exception {

        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("shared-connection-test.db"));

        new SqliteSchemaMigrator(factory).migrate();

        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);

        try (Connection connection = factory.openConnection()) {
            connection.setAutoCommit(false);

            try {
                String sql = """
                        INSERT INTO developers (id, name, email)
                        VALUES (101, 'Ruth', 'ruth@example.com')
                        """;

                try (PreparedStatement statement = connection.prepareStatement(sql)) {

                    assertEquals(1, statement.executeUpdate());
                }

                Developer developer = dao.findById(connection, 101L)
                        .orElseThrow();

                assertEquals(101L, developer.getId());
                assertEquals("Ruth", developer.getName());

                assertFalse(connection.isClosed());

                assertTrue(dao.findById(101L).isEmpty());

            } finally {
                connection.rollback();
            }
        }

        assertTrue(dao.findById(101L).isEmpty());
    }

}
