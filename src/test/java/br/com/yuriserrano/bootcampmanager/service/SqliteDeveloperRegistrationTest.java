package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

class SqliteDeveloperRegistrationTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldRegisterAndPersistDeveloper() throws Exception {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("developers.db"));

        new SqliteSchemaMigrator(factory).migrate();

        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
        DeveloperRegistration registration = new SqliteDeveloperRegistration(dao);

        Developer registered = registration.register(
                "João Silva", "joao@example.com");

        assertEquals(1L, registered.getId());
        assertEquals("João Silva", registered.getName());
        assertEquals("joao@example.com", registered.getEmail());

        Optional<Developer> persisted = dao.findById(1L);

        assertTrue(persisted.isPresent());
        assertEquals("João Silva", persisted.orElseThrow().getName());
        assertEquals("joao@example.com",
                persisted.orElseThrow().getEmail());

        assertEquals(
                List.of(registered.getId()),
                dao.findByName("JOAO").stream()
                        .map(Developer::getId)
                        .toList());
    }

    @Test
    void shouldRejectInvalidDeveloperData() {
        SqliteDeveloperDao dao = new SqliteDeveloperDao(
                new SqliteConnectionFactory(
                        tempDir.resolve("invalid.db")));

        DeveloperRegistration registration = new SqliteDeveloperRegistration(dao);

        assertThrows(IllegalArgumentException.class,
                () -> registration.register(
                        null, "yuri@example.com"));

        assertThrows(IllegalArgumentException.class,
                () -> registration.register(
                        "   ", "yuri@example.com"));

        assertThrows(IllegalArgumentException.class,
                () -> registration.register(
                        "Yuri", "   "));
    }

    @Test
    void shouldGenerateDistinctIdsForMultipleDevelopers()
            throws Exception {

        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("multiple.db"));

        new SqliteSchemaMigrator(factory).migrate();

        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
        DeveloperRegistration registration = new SqliteDeveloperRegistration(dao);

        Developer ruth = registration.register(
                "Ruth", "ruth@example.com");

        Developer beatriz = registration.register(
                "Beatriz", "beatriz@example.com");

        assertEquals(1L, ruth.getId());
        assertEquals(2L, beatriz.getId());

        assertEquals("Ruth",
                dao.findById(ruth.getId()).orElseThrow().getName());

        assertEquals("Beatriz",
                dao.findById(beatriz.getId()).orElseThrow().getName());
    }

    @Test
    void shouldPreserveSQLExceptionWhenPersistenceFails() {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(
                tempDir.resolve("unmigrated.db"));

        DeveloperRegistration registration = new SqliteDeveloperRegistration(
                new SqliteDeveloperDao(factory));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> registration.register("Yuri", "yuri@example.com"));

        assertInstanceOf(
                SQLException.class,
                exception.getCause());
    }

    @Test
    void shouldAllowNamesakesWithDistinctEmails() throws Exception {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(tempDir.resolve("namesakes.db"));
        new SqliteSchemaMigrator(factory).migrate();
        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
        DeveloperRegistration registration = new SqliteDeveloperRegistration(dao);

        Developer first = registration.register("Beatriz Domingos", "béatriz@example.com");
        Developer second = registration.register("Beatriz Domingos", "beatriz@example.com");

        assertNotEquals(first.getId(), second.getId());
        assertEquals(List.of(first.getEmail(), second.getEmail()), dao.findByName("Beatriz").stream()
                .map(Developer::getEmail)
                .toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Béatriz@example.com",
            "Béatriz@EXAMPLE.COM",
            " \u2003BÉATRIZ@example.COM\t"
    })
    void shouldRejectEmailAlreadyUsedByAnotherDeveloper(String duplicateEmail) throws Exception {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(tempDir.resolve("duplicate.db"));
        new SqliteSchemaMigrator(factory).migrate();
        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
        DeveloperRegistration registration = new SqliteDeveloperRegistration(dao);
        Developer original = registration.register("Beatriz Domingos", "\t Béatriz@example.com \u2003");

        assertThrows(DeveloperEmailAlreadyRegisteredException.class,
                () -> registration.register("Ruth Santos", duplicateEmail));

        Developer restored = dao.findById(original.getId()).orElseThrow();
        assertEquals("Beatriz Domingos", restored.getName());
        assertEquals("Béatriz@example.com", restored.getEmail());
        assertTrue(dao.findByName("Ruth").isEmpty());
        assertEquals(1, dao.findByName("Beatriz").size());
    }

    @Test
    void shouldAllowOnlyOneConcurrentRegistrationForTheSameEmail() throws Exception {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(tempDir.resolve("concurrent.db"));
        new SqliteSchemaMigrator(factory).migrate();
        SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
        DeveloperRegistration registration = new SqliteDeveloperRegistration(dao);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> register = () -> {
            ready.countDown();
            assertTrue(start.await(5, TimeUnit.SECONDS));
            try {
                registration.register("Beatriz Domingos", "beatriz@example.com");
                return true;
            } catch (DeveloperEmailAlreadyRegisteredException exception) {
                return false;
            }
        };

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(register);
            var second = executor.submit(register);
            try {
                assertTrue(ready.await(5, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            assertNotEquals(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
        }

        assertEquals(1, dao.findByName("Beatriz").size());
    }

    @Test
    void shouldRejectNullDeveloperDao() {
        assertThrows(NullPointerException.class,
                () -> new SqliteDeveloperRegistration(null));
    }

    @Test
    void shouldContinueGeneratingIdsAfterReopeningDatabase()
            throws Exception {

        Path databasePath = tempDir.resolve("restart.db");

        SqliteConnectionFactory firstFactory = new SqliteConnectionFactory(databasePath);

        new SqliteSchemaMigrator(firstFactory).migrate();

        DeveloperRegistration firstRegistration = new SqliteDeveloperRegistration(
                new SqliteDeveloperDao(firstFactory));

        Developer first = firstRegistration.register(
                "Yuri", "yuri@example.com");

        SqliteConnectionFactory secondFactory = new SqliteConnectionFactory(databasePath);

        new SqliteSchemaMigrator(secondFactory).migrate();

        DeveloperRegistration secondRegistration = new SqliteDeveloperRegistration(
                new SqliteDeveloperDao(secondFactory));

        Developer second = secondRegistration.register(
                "Beatriz", "beatriz@example.com");

        assertEquals(1L, first.getId());
        assertEquals(2L, second.getId());

        SqliteDeveloperDao dao = new SqliteDeveloperDao(secondFactory);

        assertEquals("Yuri",
                dao.findById(first.getId()).orElseThrow().getName());

        assertEquals("Beatriz",
                dao.findById(second.getId()).orElseThrow().getName());
    }

}
