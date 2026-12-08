package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteEnrollmentDao;

class SqliteEnrollmentTransactionTest {

        private static final Clock ENROLLMENT_CLOCK = Clock.fixed(
                        LocalDate.of(2027, 1, 20)
                                        .atStartOfDay(ZoneOffset.UTC)
                                        .toInstant(),
                        ZoneOffset.UTC);

        @TempDir
        Path tempDir;

        private SqliteConnectionFactory createFactory() {
                return new SqliteConnectionFactory(
                                tempDir.resolve("service-transaction-test.db"));
        }

        private SqliteEnrollmentService createServiceWithDependencies()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = new Developer(
                                1L, "Ruth", "ruth@example.com");

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Bootcamp",
                                "Java Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                new SqliteDeveloperDao(factory).insert(developer);
                new SqliteBootcampDao(factory).insert(bootcamp);

                return new SqliteEnrollmentService(factory, ENROLLMENT_CLOCK);
        }

        private SqliteEnrollmentService createEnrolledService()
                        throws Exception {

                SqliteEnrollmentService service = createServiceWithDependencies();

                service.enroll(100L, 1L, 1L);

                return service;
        }

        @Test
        void shouldCommitCompletionAndPreserveDomainValidation()
                        throws Exception {

                SqliteEnrollmentService service = createEnrolledService();

                service.completeContent(100L, 10L);

                SqliteEnrollmentService reopenedService = new SqliteEnrollmentService(createFactory(),
                                ENROLLMENT_CLOCK);

                Enrollment restored = reopenedService
                                .findById(100L)
                                .orElseThrow();

                assertEquals(1, restored.getCompletedContents().size());
                assertTrue(restored.getPendingContents().isEmpty());
                assertEquals(80L, restored.getEarnedXp());

                assertThrows(IllegalStateException.class,
                                () -> reopenedService.completeContent(100L, 10L));

                Enrollment afterRejection = reopenedService
                                .findById(100L)
                                .orElseThrow();

                assertEquals(1, afterRejection.getCompletedContents().size());
                assertEquals(80L, afterRejection.getEarnedXp());
        }

        @Test
        void shouldRollbackCompletionWhenPersistenceFails()
                        throws Exception {

                SqliteEnrollmentService service = createEnrolledService();

                try (Connection connection = createFactory().openConnection();
                                Statement statement = connection.createStatement()) {

                        statement.executeUpdate("""
                                        CREATE TRIGGER reject_completion_for_test
                                        AFTER INSERT ON completed_contents
                                        BEGIN
                                            SELECT RAISE(
                                                FAIL, 'Simulated completion failure'
                                            );
                                        END
                                        """);
                }

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> service.completeContent(100L, 10L));

                assertEquals(
                                "Failed to persist content completion",
                                exception.getMessage());

                assertInstanceOf(
                                SQLException.class,
                                exception.getCause());

                Enrollment restored = new SqliteEnrollmentService(
                                createFactory(), ENROLLMENT_CLOCK)
                                .findById(100L)
                                .orElseThrow();

                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(1, restored.getPendingContents().size());
                assertEquals(0L, restored.getEarnedXp());
        }

        @Test
        void shouldValidateCommittedProgressAfterWaitingForWriteLock()
                        throws Exception {

                SqliteEnrollmentService service = createEnrolledService();
                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(createFactory());

                ExecutorService executor = Executors.newSingleThreadExecutor();

                try {
                        CountDownLatch started = new CountDownLatch(1);
                        Future<Void> competingCompletion;

                        try (Connection writer = createFactory().openImmediateTransaction()) {

                                boolean committed = false;

                                try {
                                        // Persist completion without committing it yet.
                                        dao.completeContent(writer, 100L, 10L);

                                        competingCompletion = executor.submit(() -> {
                                                started.countDown();
                                                service.completeContent(100L, 10L);
                                                return null;
                                        });

                                        assertTrue(started.await(5, TimeUnit.SECONDS));

                                        // The competing operation cannot finish
                                        // while the first writer holds the transaction.
                                        assertThrows(TimeoutException.class,
                                                        () -> competingCompletion.get(
                                                                        150, TimeUnit.MILLISECONDS));

                                        writer.commit();
                                        committed = true;

                                } finally {
                                        if (!committed) {
                                                writer.rollback();
                                        }
                                }
                        }

                        // The first connection is now closed and its lock released.
                        ExecutionException failure = assertThrows(
                                        ExecutionException.class,
                                        () -> competingCompletion.get(
                                                        5, TimeUnit.SECONDS));

                        assertInstanceOf(
                                        IllegalStateException.class,
                                        failure.getCause());

                        Enrollment restored = service.findById(100L)
                                        .orElseThrow();

                        assertEquals(1, restored.getCompletedContents().size());
                        assertTrue(restored.getPendingContents().isEmpty());
                        assertEquals(80L, restored.getEarnedXp());

                } finally {
                        executor.shutdownNow();
                        assertTrue(executor.awaitTermination(
                                        5, TimeUnit.SECONDS));
                }
        }

        @Test
        void shouldCommitEnrollmentAndLockCatalog()
                        throws Exception {

                SqliteEnrollmentService service = createServiceWithDependencies();

                Enrollment enrollment = service.enroll(
                                100L, 1L, 1L);

                assertEquals(100L, enrollment.getId());
                assertTrue(enrollment.getBootcamp().isContentsLocked());

                Enrollment restored = new SqliteEnrollmentService(
                                createFactory(), ENROLLMENT_CLOCK)
                                .findById(100L)
                                .orElseThrow();

                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals(1L, restored.getBootcamp().getId());
                assertTrue(restored.getBootcamp().isContentsLocked());
                assertTrue(restored.getCompletedContents().isEmpty());
        }

        @Test
        void shouldGenerateDistinctIdsForConcurrentEnrollments()
                        throws Exception {

                SqliteEnrollmentService service = createServiceWithDependencies();

                SqliteConnectionFactory factory = createFactory();

                SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

                Developer secondDeveloper = new Developer(
                                2L, "Yuri", "yuri@example.com");

                developerDao.insert(secondDeveloper);

                SqliteEnrollmentDao enrollmentDao = new SqliteEnrollmentDao(factory);

                ExecutorService executor = Executors.newSingleThreadExecutor();

                try {
                        CountDownLatch started = new CountDownLatch(1);

                        Enrollment first;
                        Future<Enrollment> competingEnrollment;

                        try (Connection writer = factory.openImmediateTransaction()) {

                                Developer firstDeveloper = developerDao
                                                .findById(writer, 1L)
                                                .orElseThrow();

                                Bootcamp bootcamp = new SqliteBootcampDao(factory)
                                                .findById(writer, 1L)
                                                .orElseThrow();

                                first = enrollmentDao.insertWithGeneratedId(
                                                writer, firstDeveloper, bootcamp);

                                competingEnrollment = executor.submit(() -> {
                                        started.countDown();
                                        return service.enroll(2L, 1L);
                                });

                                assertTrue(started.await(5, TimeUnit.SECONDS));

                                assertThrows(TimeoutException.class,
                                                () -> competingEnrollment.get(
                                                                150, TimeUnit.MILLISECONDS));

                                writer.commit();
                        }

                        Enrollment second = competingEnrollment.get(
                                        5, TimeUnit.SECONDS);

                        assertTrue(first.getId() > 0);
                        assertTrue(second.getId() > 0);
                        assertNotEquals(first.getId(), second.getId());

                        Enrollment restoredFirst = service
                                        .findById(first.getId())
                                        .orElseThrow();

                        Enrollment restoredSecond = service
                                        .findById(second.getId())
                                        .orElseThrow();

                        assertEquals(1L,
                                        restoredFirst.getDeveloper().getId());

                        assertEquals(2L,
                                        restoredSecond.getDeveloper().getId());

                        assertEquals(1L,
                                        restoredFirst.getBootcamp().getId());

                        assertEquals(1L,
                                        restoredSecond.getBootcamp().getId());

                        assertTrue(restoredFirst.getBootcamp().isContentsLocked());
                        assertTrue(restoredSecond.getBootcamp().isContentsLocked());

                        assertEquals(0L, restoredFirst.getEarnedXp());
                        assertEquals(0L, restoredSecond.getEarnedXp());

                } finally {
                        executor.shutdownNow();

                        assertTrue(executor.awaitTermination(
                                        5, TimeUnit.SECONDS));
                }
        }

        @Test
        void shouldRejectConcurrentDuplicateGeneratedEnrollment()
                        throws Exception {

                SqliteEnrollmentService service = createServiceWithDependencies();

                SqliteConnectionFactory factory = createFactory();

                SqliteEnrollmentDao enrollmentDao = new SqliteEnrollmentDao(factory);

                ExecutorService executor = Executors.newSingleThreadExecutor();

                try {
                        CountDownLatch started = new CountDownLatch(1);

                        Enrollment original;
                        Future<Enrollment> competingEnrollment;

                        try (Connection writer = factory.openImmediateTransaction()) {

                                Developer developer = new SqliteDeveloperDao(factory)
                                                .findById(writer, 1L)
                                                .orElseThrow();

                                Bootcamp bootcamp = new SqliteBootcampDao(factory)
                                                .findById(writer, 1L)
                                                .orElseThrow();

                                original = enrollmentDao.insertWithGeneratedId(
                                                writer, developer, bootcamp);

                                competingEnrollment = executor.submit(() -> {
                                        started.countDown();
                                        return service.enroll(1L, 1L);
                                });

                                assertTrue(started.await(5, TimeUnit.SECONDS));

                                assertThrows(TimeoutException.class,
                                                () -> competingEnrollment.get(
                                                                150, TimeUnit.MILLISECONDS));

                                writer.commit();
                        }

                        ExecutionException failure = assertThrows(
                                        ExecutionException.class,
                                        () -> competingEnrollment.get(
                                                        5, TimeUnit.SECONDS));

                        IllegalArgumentException cause = assertInstanceOf(
                                        IllegalArgumentException.class,
                                        failure.getCause());

                        assertEquals(
                                        "Developer is already enrolled in this bootcamp",
                                        cause.getMessage());

                        Enrollment restored = service
                                        .findById(original.getId())
                                        .orElseThrow();

                        assertEquals(1L, restored.getDeveloper().getId());
                        assertEquals(1L, restored.getBootcamp().getId());

                        assertTrue(restored.getBootcamp().isContentsLocked());
                        assertTrue(restored.getCompletedContents().isEmpty());
                        assertEquals(0L, restored.getEarnedXp());

                        try (Connection connection = factory.openConnection();
                                        Statement statement = connection.createStatement();
                                        var results = statement.executeQuery(
                                                        "SELECT COUNT(*) FROM enrollments")) {

                                assertTrue(results.next());
                                assertEquals(1L, results.getLong(1));
                        }

                } finally {
                        executor.shutdownNow();

                        assertTrue(executor.awaitTermination(
                                        5, TimeUnit.SECONDS));
                }
        }

        @Test
        void shouldRollbackGeneratedEnrollmentWhenPersistenceFails()
                        throws Exception {

                SqliteEnrollmentService service = createServiceWithDependencies();

                SqliteConnectionFactory factory = createFactory();

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        statement.executeUpdate("""
                                        CREATE TRIGGER reject_generated_enrollment_for_test
                                        AFTER INSERT ON enrollments
                                        BEGIN
                                            SELECT RAISE(
                                                FAIL, 'Simulated generated enrollment failure'
                                            );
                                        END
                                        """);
                }

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> service.enroll(1L, 1L));

                assertEquals(
                                "Failed to persist enrollment",
                                exception.getMessage());

                assertInstanceOf(
                                SQLException.class,
                                exception.getCause());

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                var results = statement.executeQuery(
                                                "SELECT COUNT(*) FROM enrollments")) {

                        assertTrue(results.next());
                        assertEquals(0L, results.getLong(1));
                }

                Bootcamp restored = new SqliteBootcampDao(factory)
                                .findById(1L)
                                .orElseThrow();

                assertFalse(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());
        }

        @Test
        void shouldRollbackEnrollmentWhenPersistenceFails()
                        throws Exception {

                SqliteEnrollmentService service = createServiceWithDependencies();

                SqliteConnectionFactory factory = createFactory();

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        statement.executeUpdate("""
                                        CREATE TRIGGER reject_enrollment_for_test
                                        AFTER INSERT ON enrollments
                                        BEGIN
                                            SELECT RAISE(
                                                FAIL, 'Simulated enrollment failure'
                                            );
                                        END
                                        """);
                }

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> service.enroll(100L, 1L, 1L));

                assertEquals(
                                "Failed to persist enrollment",
                                exception.getMessage());

                assertInstanceOf(
                                SQLException.class,
                                exception.getCause());

                assertTrue(service.findById(100L).isEmpty());

                Bootcamp restored = new SqliteBootcampDao(factory)
                                .findById(1L)
                                .orElseThrow();

                assertFalse(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());
        }
}
