package br.com.yuriserrano.bootcampmanager.persistence.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;

class SqliteDeveloperNameSearchDaoTest {

    @TempDir
    Path tempDir;

    private SqliteDeveloperDao dao;

    @BeforeEach
    void setUp() {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("developers.db"));

        new SqliteSchemaMigrator(factory).migrate();
        dao = new SqliteDeveloperDao(factory);
    }

    @Test
    void shouldFindPartialNamesIgnoringCaseAndAccents()
            throws Exception {

        dao.insert(new Developer(
                1L, "João Silva", "joao@example.com"));
        dao.insert(new Developer(
                2L, "JOSÉ Lima", "jose@example.com"));
        dao.insert(new Developer(
                3L, "Joana Costa", "joana@example.com"));
        dao.insert(new Developer(
                4L, "Ruth Almeida", "ruth@example.com"));

        assertEquals(
                List.of(3L, 1L, 2L),
                matchingIds("  JÓ  "));
    }

    @Test
    void shouldAcceptSingleCharacterSearches() throws Exception {
        dao.insert(new Developer(
                1L, "Márcia Costa", "marcia@example.com"));
        dao.insert(new Developer(
                2L, "Beatriz Lima", "beatriz@example.com"));
        dao.insert(new Developer(
                3L, "Ruth", "ruth@example.com"));

        assertEquals(List.of(2L, 1L), matchingIds("Á"));
    }

    @Test
    void shouldReturnEmptyListWhenNoNamesMatch() throws Exception {
        dao.insert(new Developer(
                1L, "Yuri Serrano", "yuri@example.com"));

        assertEquals(List.of(), dao.findByName("Beatriz"));
    }

    @Test
    void shouldTreatSpecialCharactersLiterally() throws Exception {
        dao.insert(new Developer(
                1L, "Ana_Dev", "one@example.com"));
        dao.insert(new Developer(
                2L, "AnaXDev", "two@example.com"));
        dao.insert(new Developer(
                3L, "Ana%Dev", "three@example.com"));
        dao.insert(new Developer(
                4L, "Ana!Dev", "four@example.com"));
        dao.insert(new Developer(
                5L, "Ana\\Dev", "five@example.com"));

        assertEquals(List.of(1L), matchingIds("_"));
        assertEquals(List.of(3L), matchingIds("%"));
        assertEquals(List.of(4L), matchingIds("!"));
        assertEquals(List.of(5L), matchingIds("\\"));
    }

    @Test
    void shouldRejectNullOrBlankSearchNames() {
        assertThrows(IllegalArgumentException.class,
                () -> dao.findByName(null));

        assertThrows(IllegalArgumentException.class,
                () -> dao.findByName(""));

        assertThrows(IllegalArgumentException.class,
                () -> dao.findByName("   "));
    }

    @Test
    void shouldRejectSearchFragmentsThatNormalizeToBlank() throws Exception {
        dao.insert(new Developer(1L, "Yuri Serrano", "yuri@example.com"));

        assertThrows(IllegalArgumentException.class,
                () -> dao.findByName("\u0301"));
        assertThrows(IllegalArgumentException.class,
                () -> dao.findByName("\u0301 \u0300"));
    }

    @Test
    void shouldPropagateSQLExceptionWhenSchemaIsMissing() {
        SqliteDeveloperDao unmigratedDao = new SqliteDeveloperDao(
                new SqliteConnectionFactory(
                        tempDir.resolve("unmigrated.db")));

        assertThrows(SQLException.class,
                () -> unmigratedDao.findByName("Yuri"));
    }

    private List<Long> matchingIds(String name) throws SQLException {
        return dao.findByName(name).stream()
                .map(Developer::getId)
                .toList();
    }

}
