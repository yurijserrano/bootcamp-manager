package br.com.yuriserrano.bootcampmanager.persistence.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;

class SqliteEnrollmentGeneratedIdTest {
        @TempDir
        Path tempDir;

        private SqliteConnectionFactory factory;
        private SqliteEnrollmentDao dao;

        private Developer firstDeveloper;
        private Developer secondDeveloper;
        private Bootcamp bootcamp;

        @BeforeEach
        void setUp() throws Exception {
                factory = new SqliteConnectionFactory(
                                tempDir.resolve("generated-enrollment-id-test.db"));

                new SqliteSchemaMigrator(factory).migrate();

                dao = new SqliteEnrollmentDao(factory);

                firstDeveloper = new Developer(
                                1L, "Yuri", "yuri@example.com");

                secondDeveloper = new Developer(
                                2L, "Ruth", "ruth@example.com");

                bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 3, 10));

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction to Java", 8));

                SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

                developerDao.insert(firstDeveloper);
                developerDao.insert(secondDeveloper);

                new SqliteBootcampDao(factory).insert(bootcamp);
        }

        private void assertNoPersistedEnrollments()
                        throws SQLException {

                try (Connection connection = factory.openConnection();
                                var statement = connection.createStatement();
                                var results = statement.executeQuery(
                                                "SELECT COUNT(*) FROM enrollments")) {

                        assertTrue(results.next());
                        assertEquals(0L, results.getLong(1));
                }
        }

        @Test
        void shouldRejectNullArgumentsWithoutPersistingEnrollment()
                        throws Exception {

                try (Connection connection = factory.openImmediateTransaction()) {

                        assertThrows(NullPointerException.class,
                                        () -> dao.insertWithGeneratedId(
                                                        null, firstDeveloper, bootcamp));

                        assertThrows(NullPointerException.class,
                                        () -> dao.insertWithGeneratedId(
                                                        connection, null, bootcamp));

                        assertThrows(NullPointerException.class,
                                        () -> dao.insertWithGeneratedId(
                                                        connection, firstDeveloper, null));

                        connection.commit();
                }

                assertNoPersistedEnrollments();
                assertFalse(bootcamp.isContentsLocked());
        }

        @Test
        void shouldRejectEmptyBootcampWithoutPersistingEnrollment()
                        throws Exception {

                Bootcamp emptyBootcamp = new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 3, 10));

                SqliteBootcampDao bootcampDao = new SqliteBootcampDao(factory);

                bootcampDao.insert(emptyBootcamp);

                try (Connection connection = factory.openImmediateTransaction()) {

                        assertThrows(IllegalArgumentException.class,
                                        () -> dao.insertWithGeneratedId(
                                                        connection, firstDeveloper, emptyBootcamp));

                        connection.commit();
                }

                assertNoPersistedEnrollments();

                Bootcamp restored = bootcampDao
                                .findById(emptyBootcamp.getId())
                                .orElseThrow();

                assertTrue(restored.getContents().isEmpty());
                assertFalse(restored.isContentsLocked());
                assertFalse(emptyBootcamp.isContentsLocked());
        }

        @Test
        void shouldRejectEnrollmentForNonPersistedDeveloper()
                        throws Exception {

                Developer unknownDeveloper = new Developer(
                                999L, "Beatriz", "beatriz@example.com");

                try (Connection connection = factory.openImmediateTransaction()) {

                        assertThrows(SQLException.class,
                                        () -> dao.insertWithGeneratedId(
                                                        connection, unknownDeveloper, bootcamp));

                        connection.rollback();
                }

                assertNoPersistedEnrollments();

                Bootcamp restored = new SqliteBootcampDao(factory)
                                .findById(bootcamp.getId())
                                .orElseThrow();

                assertFalse(restored.isContentsLocked());
                assertFalse(bootcamp.isContentsLocked());
                assertEquals(1, restored.getContents().size());
        }

        @Test
        void shouldGenerateEnrollmentIdBeyondIntegerMaxValue()
                        throws Exception {

                long existingId = Integer.MAX_VALUE;

                Enrollment generated;

                try (Connection connection = factory.openImmediateTransaction()) {

                        dao.insert(connection, new Enrollment(
                                        existingId, firstDeveloper, bootcamp));

                        generated = dao.insertWithGeneratedId(
                                        connection, secondDeveloper, bootcamp);

                        assertTrue(generated.getId() > Integer.MAX_VALUE);

                        connection.commit();
                }

                Enrollment existing = dao.findById(existingId)
                                .orElseThrow();

                Enrollment restored = dao.findById(generated.getId())
                                .orElseThrow();

                assertEquals(existingId, existing.getId());
                assertEquals(firstDeveloper.getId(),
                                existing.getDeveloper().getId());

                assertEquals(generated.getId(), restored.getId());
                assertEquals(secondDeveloper.getId(),
                                restored.getDeveloper().getId());

                assertTrue(restored.getBootcamp().isContentsLocked());
        }

        @Test
        void shouldGenerateValidEnrollmentIdWhenMaximumLongIdExists()
                        throws Exception {

                long existingId = Long.MAX_VALUE;

                Enrollment generated;

                try (Connection connection = factory.openImmediateTransaction()) {

                        dao.insert(connection, new Enrollment(
                                        existingId, firstDeveloper, bootcamp));

                        generated = dao.insertWithGeneratedId(
                                        connection, secondDeveloper, bootcamp);

                        assertTrue(generated.getId() > 0);
                        assertNotEquals(existingId, generated.getId());

                        connection.commit();
                }

                Enrollment existing = dao.findById(existingId)
                                .orElseThrow();

                Enrollment restored = dao.findById(generated.getId())
                                .orElseThrow();

                assertEquals(existingId, existing.getId());
                assertEquals(firstDeveloper.getId(),
                                existing.getDeveloper().getId());

                assertEquals(generated.getId(), restored.getId());
                assertEquals(secondDeveloper.getId(),
                                restored.getDeveloper().getId());

                assertTrue(existing.getBootcamp().isContentsLocked());
                assertTrue(restored.getBootcamp().isContentsLocked());
        }

        @Test
        void shouldInsertEnrollmentsWithGeneratedIds()
                        throws Exception {

                Enrollment first;
                Enrollment second;

                try (Connection connection = factory.openImmediateTransaction()) {

                        first = dao.insertWithGeneratedId(
                                        connection, firstDeveloper, bootcamp);

                        second = dao.insertWithGeneratedId(
                                        connection, secondDeveloper, bootcamp);

                        assertTrue(first.getId() > 0);
                        assertTrue(second.getId() > 0);

                        assertNotEquals(first.getId(), second.getId());

                        assertFalse(bootcamp.isContentsLocked());

                        connection.commit();
                }

                Enrollment restoredFirst = dao.findById(first.getId())
                                .orElseThrow();

                Enrollment restoredSecond = dao.findById(second.getId())
                                .orElseThrow();

                assertEquals(firstDeveloper.getId(),
                                restoredFirst.getDeveloper().getId());

                assertEquals(secondDeveloper.getId(),
                                restoredSecond.getDeveloper().getId());

                assertEquals(bootcamp.getId(),
                                restoredFirst.getBootcamp().getId());

                assertEquals(bootcamp.getId(),
                                restoredSecond.getBootcamp().getId());

                assertTrue(restoredFirst.getBootcamp().isContentsLocked());
                assertTrue(restoredSecond.getBootcamp().isContentsLocked());

                assertTrue(restoredFirst.getCompletedContents().isEmpty());
                assertTrue(restoredSecond.getCompletedContents().isEmpty());

                assertEquals(1, restoredFirst.getPendingContents().size());
                assertEquals(1, restoredSecond.getPendingContents().size());

                assertEquals(0L, restoredFirst.getEarnedXp());
                assertEquals(0L, restoredSecond.getEarnedXp());
        }

        @Test
        void shouldRollbackGeneratedEnrollmentWithoutLockingCatalog()
                        throws Exception {

                long generatedId;

                try (Connection connection = factory.openImmediateTransaction()) {

                        Enrollment enrollment = dao.insertWithGeneratedId(
                                        connection, firstDeveloper, bootcamp);

                        generatedId = enrollment.getId();

                        assertTrue(generatedId > 0);

                        assertTrue(dao.findById(connection, generatedId)
                                        .isPresent());

                        assertTrue(dao.findById(generatedId).isEmpty());

                        assertFalse(bootcamp.isContentsLocked());

                        connection.rollback();
                }

                assertTrue(dao.findById(generatedId).isEmpty());

                Bootcamp restored = new SqliteBootcampDao(factory)
                                .findById(bootcamp.getId())
                                .orElseThrow();

                assertFalse(restored.isContentsLocked());
                assertFalse(bootcamp.isContentsLocked());

                assertEquals(1, restored.getContents().size());
        }

        @Test
        void shouldRejectDuplicateEnrollmentWithGeneratedId()
                        throws Exception {

                Enrollment original;

                try (Connection connection = factory.openImmediateTransaction()) {

                        original = dao.insertWithGeneratedId(
                                        connection, firstDeveloper, bootcamp);

                        connection.commit();
                }

                try (Connection connection = factory.openImmediateTransaction()) {

                        assertThrows(SQLException.class,
                                        () -> dao.insertWithGeneratedId(
                                                        connection, firstDeveloper, bootcamp));

                        connection.rollback();
                }

                Enrollment restored = dao.findById(original.getId())
                                .orElseThrow();

                assertEquals(firstDeveloper.getId(),
                                restored.getDeveloper().getId());

                assertEquals(bootcamp.getId(),
                                restored.getBootcamp().getId());

                assertTrue(restored.getBootcamp().isContentsLocked());

                assertTrue(restored.getCompletedContents().isEmpty());

                try (Connection connection = factory.openConnection();
                                var statement = connection.createStatement();
                                var results = statement.executeQuery(
                                                "SELECT COUNT(*) FROM enrollments")) {

                        assertTrue(results.next());
                        assertEquals(1L, results.getLong(1));
                }
        }

}
