package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

class SqliteDeveloperLookupTest {

    @TempDir
    Path tempDir;

    private SqliteDeveloperDao createMigratedDao() {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("developers.db"));

        new SqliteSchemaMigrator(factory).migrate();

        return new SqliteDeveloperDao(factory);
    }

    @Test
    void shouldFindExistingDeveloper() throws Exception {
        SqliteDeveloperDao dao = createMigratedDao();

        dao.insert(new Developer(
                1L, "Ruth", "ruth@example.com"));

        DeveloperLookup lookup = new SqliteDeveloperLookup(dao);

        Developer developer = lookup.findById(1L).orElseThrow();

        assertEquals(1L, developer.getId());
        assertEquals("Ruth", developer.getName());
        assertEquals("ruth@example.com", developer.getEmail());
    }

    @Test
    void shouldReturnEmptyWhenDeveloperDoesNotExist() {
        DeveloperLookup lookup = new SqliteDeveloperLookup(createMigratedDao());

        assertTrue(lookup.findById(999L).isEmpty());
    }

    @Test
    void shouldRejectNonPositiveDeveloperId() {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("no-schema.db"));

        DeveloperLookup lookup = new SqliteDeveloperLookup(
                new SqliteDeveloperDao(factory));

        assertThrows(IllegalArgumentException.class,
                () -> lookup.findById(0L));

        assertThrows(IllegalArgumentException.class,
                () -> lookup.findById(-1L));
    }

    @Test
    void shouldPreserveCauseWhenDatabaseQueryFails() {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("not-migrated.db"));

        DeveloperLookup lookup = new SqliteDeveloperLookup(
                new SqliteDeveloperDao(factory));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> lookup.findById(1L));

        assertInstanceOf(SQLException.class, exception.getCause());
    }

    @Test
    void shouldRejectNullDeveloperDao() {
        assertThrows(NullPointerException.class,
                () -> new SqliteDeveloperLookup(null));
    }
}
