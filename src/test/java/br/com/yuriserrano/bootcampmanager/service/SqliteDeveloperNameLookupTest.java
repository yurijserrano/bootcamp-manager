package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

class SqliteDeveloperNameLookupTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldFindDevelopersByNormalizedPartialName()
            throws Exception {

        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("developers.db"));

        new SqliteSchemaMigrator(factory).migrate();

        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);

        dao.insert(new Developer(
                1L, "João Silva", "joao@example.com"));
        dao.insert(new Developer(
                2L, "José Lima", "jose@example.com"));
        dao.insert(new Developer(
                3L, "Joana Costa", "joana@example.com"));

        SqliteDeveloperLookup lookup = new SqliteDeveloperLookup(dao);

        List<Developer> results = lookup.findByName("  JÓ  ");

        assertEquals(
                List.of(3L, 1L, 2L),
                results.stream().map(Developer::getId).toList());
    }

    @Test
    void shouldReturnEmptyListWhenNoDevelopersMatch() {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("empty.db"));

        new SqliteSchemaMigrator(factory).migrate();

        SqliteDeveloperLookup lookup = new SqliteDeveloperLookup(
                new SqliteDeveloperDao(factory));

        assertTrue(lookup.findByName("Yuri").isEmpty());
    }

    @Test
    void shouldRejectNullOrBlankSearchNames() {
        SqliteDeveloperLookup lookup = new SqliteDeveloperLookup(
                new SqliteDeveloperDao(
                        new SqliteConnectionFactory(
                                tempDir.resolve("invalid.db"))));

        assertThrows(IllegalArgumentException.class,
                () -> lookup.findByName(null));

        assertThrows(IllegalArgumentException.class,
                () -> lookup.findByName(""));

        assertThrows(IllegalArgumentException.class,
                () -> lookup.findByName("   "));
    }

    @Test
    void shouldPreserveSQLExceptionAsCause() {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("unmigrated.db"));

        SqliteDeveloperLookup lookup = new SqliteDeveloperLookup(
                new SqliteDeveloperDao(factory));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> lookup.findByName("Yuri"));

        assertInstanceOf(
                SQLException.class,
                exception.getCause());
    }
}
