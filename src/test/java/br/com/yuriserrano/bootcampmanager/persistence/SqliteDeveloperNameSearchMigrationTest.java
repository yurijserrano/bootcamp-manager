package br.com.yuriserrano.bootcampmanager.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

class SqliteDeveloperNameSearchMigrationTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldBackfillExistingDevelopersFromVersionOne()
            throws Exception {

        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("upgrade.db"));

        Flyway.configure()
                .dataSource(factory.dataSource())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("1"))
                .load()
                .migrate();

        try (Connection connection = factory.openConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO developers (id, name, email) VALUES (?, ?, ?)")) {

            statement.setLong(1, 1L);
            statement.setString(2, "João Silva");
            statement.setString(3, "joao@example.com");
            statement.executeUpdate();

            statement.setLong(1, 2L);
            statement.setString(2, "JOSÉ Lima");
            statement.setString(3, "jose@example.com");
            statement.executeUpdate();
        }

        new SqliteSchemaMigrator(factory).migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT id, name, name_search
                        FROM developers
                        ORDER BY id
                        """)) {

            assertTrue(results.next());
            assertEquals(1L, results.getLong("id"));
            assertEquals("João Silva", results.getString("name"));
            assertEquals("joao silva", results.getString("name_search"));

            assertTrue(results.next());
            assertEquals(2L, results.getLong("id"));
            assertEquals("JOSÉ Lima", results.getString("name"));
            assertEquals("jose lima", results.getString("name_search"));

            assertFalse(results.next());
        }
    }

    @Test
    void shouldPopulateSearchNameForNewDeveloperAndRemainUpToDate()
            throws Exception {

        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("fresh.db"));

        SqliteSchemaMigrator migrator = new SqliteSchemaMigrator(factory);
        migrator.migrate();

        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
        dao.insert(new Developer(
                3L, "Márcia Costa", "marcia@example.com"));

        migrator.migrate();

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT name_search
                        FROM developers
                        WHERE id = 3
                        """)) {

            assertTrue(results.next());
            assertEquals("marcia costa", results.getString(1));
        }

        try (Connection connection = factory.openConnection();
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM flyway_schema_history
                        WHERE version = '2' AND success = 1
                        """)) {

            assertTrue(results.next());
            assertEquals(1, results.getInt(1));
        }
    }
}
