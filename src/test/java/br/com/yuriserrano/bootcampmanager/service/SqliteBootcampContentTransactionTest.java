package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteEnrollmentDao;

class SqliteBootcampContentTransactionTest {

    @TempDir
    Path tempDir;

    private ExecutorService executor;

    private SqliteConnectionFactory createFactory() {
        return new SqliteConnectionFactory(
                tempDir.resolve("content-transaction-test.db"));
    }

    @BeforeEach
    void setUp() throws SQLException {
        SqliteConnectionFactory factory = createFactory();

        new SqliteSchemaMigrator(factory).migrate();

        Developer developer = new Developer(
                1L, "Ruth", "ruth@example.com");

        Bootcamp bootcamp = new Bootcamp(
                1L,
                "Java Developer",
                "Java Training",
                LocalDate.of(2027, 1, 10),
                LocalDate.of(2027, 3, 10));

        bootcamp.addContent(new Course(
                1L,
                "Java Basics",
                "Introduction to Java",
                8));

        new SqliteDeveloperDao(factory).insert(developer);
        new SqliteBootcampDao(factory).insert(bootcamp);

        executor = Executors.newFixedThreadPool(2);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        if (executor != null) {
            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    10, TimeUnit.SECONDS));
        }
    }

    @Test
    void shouldGenerateDistinctCoordinatesForConcurrentCourses()
            throws Exception {

        SqliteBootcampDao firstDao = new SqliteBootcampDao(createFactory());

        SqliteBootcampDao secondDao = new SqliteBootcampDao(createFactory());

        CountDownLatch started = new CountDownLatch(2);

        Future<Course> firstAddition;
        Future<Course> secondAddition;

        // Reserve write access before starting both competing operations.
        try (Connection writer = createFactory().openImmediateTransaction()) {

            try {
                firstAddition = executor.submit(() -> {
                    started.countDown();

                    return firstDao.addCourse(
                            1L,
                            "Java OOP",
                            "Object-oriented programming",
                            12);
                });

                secondAddition = executor.submit(() -> {
                    started.countDown();

                    return secondDao.addCourse(
                            1L,
                            "Java Collections",
                            "Collections Framework",
                            10);
                });

                assertTrue(started.await(
                        5, TimeUnit.SECONDS));

                assertThrows(
                        TimeoutException.class,
                        () -> firstAddition.get(
                                150, TimeUnit.MILLISECONDS));

                assertThrows(
                        TimeoutException.class,
                        () -> secondAddition.get(
                                150, TimeUnit.MILLISECONDS));

            } finally {
                // This transaction did not modify any data.
                writer.rollback();
            }
        }

        Course first = firstAddition.get(
                5, TimeUnit.SECONDS);

        Course second = secondAddition.get(
                5, TimeUnit.SECONDS);

        assertEquals(
                Set.of(2L, 3L),
                Set.of(first.getId(), second.getId()));

        assertEquals("Java OOP", first.getTitle());
        assertEquals("Java Collections", second.getTitle());

        Bootcamp restored = findBootcamp();

        assertEquals(
                List.of(1L, 2L, 3L),
                contentIds(restored));

        assertEquals(
                List.of(0L, 1L, 2L),
                findPositions());

        assertEquals(
                Set.of(
                        "Java Basics",
                        "Java OOP",
                        "Java Collections"),
                Set.copyOf(
                        restored.getContents().stream()
                                .map(Content::getTitle)
                                .toList()));

        Course persistedFirst = assertInstanceOf(
                Course.class,
                restored.getContents()
                        .get((int) first.getId() - 1));

        Course persistedSecond = assertInstanceOf(
                Course.class,
                restored.getContents()
                        .get((int) second.getId() - 1));

        assertEquals("Java OOP", persistedFirst.getTitle());
        assertEquals(12, persistedFirst.getDurationHours());
        assertEquals(120, persistedFirst.calculateXp());

        assertEquals("Java Collections", persistedSecond.getTitle());
        assertEquals(10, persistedSecond.getDurationHours());
        assertEquals(100, persistedSecond.calculateXp());

        assertFalse(restored.isContentsLocked());
    }

    @Test
    void shouldRejectCourseAdditionAfterConcurrentEnrollmentCommits()
            throws Exception {

        SqliteConnectionFactory factory = createFactory();

        SqliteBootcampDao bootcampDao = new SqliteBootcampDao(factory);

        SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

        SqliteEnrollmentDao enrollmentDao = new SqliteEnrollmentDao(factory);

        SqliteBootcampDao competingDao = new SqliteBootcampDao(createFactory());

        CountDownLatch started = new CountDownLatch(1);

        Future<Course> competingAddition;

        try (Connection writer = factory.openImmediateTransaction()) {

            boolean committed = false;

            try {
                Developer developer = developerDao
                        .findById(writer, 1L)
                        .orElseThrow();

                Bootcamp bootcamp = bootcampDao
                        .findById(writer, 1L)
                        .orElseThrow();

                Enrollment enrollment = new Enrollment(
                        100L, developer, bootcamp);

                // Persist the enrollment without committing it yet.
                enrollmentDao.insert(writer, enrollment);

                assertTrue(
                        bootcampDao.findById(writer, 1L)
                                .orElseThrow()
                                .isContentsLocked());

                competingAddition = executor.submit(() -> {
                    started.countDown();

                    return competingDao.addCourse(
                            1L,
                            "Java OOP",
                            "Object-oriented programming",
                            12);
                });

                assertTrue(started.await(
                        5, TimeUnit.SECONDS));

                assertThrows(
                        TimeoutException.class,
                        () -> competingAddition.get(
                                150, TimeUnit.MILLISECONDS));

                writer.commit();
                committed = true;

            } finally {
                if (!committed) {
                    writer.rollback();
                }
            }
        }

        ExecutionException failure = assertThrows(
                ExecutionException.class,
                () -> competingAddition.get(
                        5, TimeUnit.SECONDS));

        IllegalStateException cause = assertInstanceOf(
                IllegalStateException.class,
                failure.getCause());

        assertEquals(
                "Cannot add content after enrollment has started",
                cause.getMessage());

        Bootcamp restored = findBootcamp();

        assertTrue(restored.isContentsLocked());
        assertEquals(List.of(1L), contentIds(restored));
        assertEquals(List.of(0L), findPositions());

        Enrollment restoredEnrollment = new SqliteEnrollmentService(createFactory())
                .findById(100L)
                .orElseThrow();

        assertEquals(
                1L, restoredEnrollment.getDeveloper().getId());

        assertTrue(
                restoredEnrollment.getBootcamp().isContentsLocked());

        assertEquals(
                List.of(1L),
                restoredEnrollment.getPendingContents()
                        .stream()
                        .map(Content::getId)
                        .toList());
    }

    @Test
    void shouldIncludeCommittedCourseWhenConcurrentEnrollmentWaits()
            throws Exception {

        SqliteEnrollmentService enrollmentService = new SqliteEnrollmentService(createFactory());

        CountDownLatch started = new CountDownLatch(1);

        Future<Enrollment> competingEnrollment;

        try (Connection writer = createFactory().openImmediateTransaction()) {

            boolean committed = false;

            try {
                // Seed an uncommitted course to control transaction order.
                try (Statement statement = writer.createStatement()) {
                    assertEquals(
                            1,
                            statement.executeUpdate("""
                                    INSERT INTO contents
                                        (bootcamp_id, id, position, kind,
                                         title, description,
                                         duration_hours, mentorship_date)
                                    VALUES
                                        (1, 2, 1, 'COURSE',
                                         'Java OOP',
                                         'Object-oriented programming',
                                         12, NULL)
                                    """));
                }

                competingEnrollment = executor.submit(() -> {
                    started.countDown();

                    return enrollmentService.enroll(
                            100L, 1L, 1L);
                });

                assertTrue(started.await(
                        5, TimeUnit.SECONDS));

                assertThrows(
                        TimeoutException.class,
                        () -> competingEnrollment.get(
                                150, TimeUnit.MILLISECONDS));

                writer.commit();
                committed = true;

            } finally {
                if (!committed) {
                    writer.rollback();
                }
            }
        }

        Enrollment enrollment = competingEnrollment.get(
                5, TimeUnit.SECONDS);

        assertEquals(100L, enrollment.getId());
        assertTrue(enrollment.getBootcamp().isContentsLocked());

        assertEquals(
                List.of(1L, 2L),
                contentIds(enrollment.getBootcamp()));

        assertEquals(
                List.of(1L, 2L),
                enrollment.getPendingContents()
                        .stream()
                        .map(Content::getId)
                        .toList());

        assertEquals(0L, enrollment.getEarnedXp());

        Bootcamp restored = findBootcamp();

        assertTrue(restored.isContentsLocked());
        assertEquals(List.of(1L, 2L), contentIds(restored));
        assertEquals(List.of(0L, 1L), findPositions());

        Course persisted = assertInstanceOf(
                Course.class, restored.getContents().get(1));

        assertEquals("Java OOP", persisted.getTitle());
        assertEquals(12, persisted.getDurationHours());
        assertEquals(120, persisted.calculateXp());

        Enrollment restoredEnrollment = new SqliteEnrollmentService(createFactory())
                .findById(100L)
                .orElseThrow();

        assertEquals(
                List.of(1L, 2L),
                restoredEnrollment.getPendingContents()
                        .stream()
                        .map(Content::getId)
                        .toList());
    }

    @Test
    void shouldPreserveCatalogIntegrityDuringConcurrentAdditionAndEnrollment()
            throws Exception {

        SqliteBootcampDao bootcampDao = new SqliteBootcampDao(createFactory());

        SqliteEnrollmentService enrollmentService = new SqliteEnrollmentService(createFactory());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Future<Course> addition = executor.submit(() -> {
            ready.countDown();

            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Start signal not received");
            }

            return bootcampDao.addCourse(
                    1L,
                    "Java OOP",
                    "Object-oriented programming",
                    12);
        });

        Future<Enrollment> enrollment = executor.submit(() -> {
            ready.countDown();

            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Start signal not received");
            }

            return enrollmentService.enroll(
                    100L, 1L, 1L);
        });

        assertTrue(ready.await(5, TimeUnit.SECONDS));

        start.countDown();

        Enrollment registered = enrollment.get(
                5, TimeUnit.SECONDS);

        List<Long> expectedIds;

        try {
            Course added = addition.get(
                    5, TimeUnit.SECONDS);

            assertEquals(2L, added.getId());
            assertEquals("Java OOP", added.getTitle());

            expectedIds = List.of(1L, 2L);

        } catch (ExecutionException exception) {
            IllegalStateException cause = assertInstanceOf(
                    IllegalStateException.class,
                    exception.getCause());

            assertEquals(
                    "Cannot add content after enrollment has started",
                    cause.getMessage());

            expectedIds = List.of(1L);
        }

        assertEquals(100L, registered.getId());
        assertTrue(registered.getBootcamp().isContentsLocked());

        assertEquals(
                expectedIds,
                contentIds(registered.getBootcamp()));

        Bootcamp restored = findBootcamp();

        assertTrue(restored.isContentsLocked());
        assertEquals(expectedIds, contentIds(restored));

        assertEquals(
                expectedIds.size() == 2
                        ? List.of(0L, 1L)
                        : List.of(0L),
                findPositions());

        Enrollment restoredEnrollment = new SqliteEnrollmentService(createFactory())
                .findById(100L)
                .orElseThrow();

        assertEquals(
                expectedIds,
                restoredEnrollment.getPendingContents()
                        .stream()
                        .map(Content::getId)
                        .toList());

        assertThrows(
                IllegalStateException.class,
                () -> bootcampDao.addCourse(
                        1L,
                        "Java Advanced",
                        "Advanced Java Training",
                        16));

        assertEquals(
                expectedIds,
                contentIds(findBootcamp()));
    }

    private Bootcamp findBootcamp() throws SQLException {
        return new SqliteBootcampDao(createFactory())
                .findById(1L)
                .orElseThrow();
    }

    private static List<Long> contentIds(Bootcamp bootcamp) {
        return bootcamp.getContents().stream()
                .map(Content::getId)
                .toList();
    }

    private List<Long> findPositions() throws SQLException {
        String sql = """
                SELECT position
                FROM contents
                WHERE bootcamp_id = ?
                ORDER BY position
                """;

        List<Long> positions = new ArrayList<>();

        try (Connection connection = createFactory().openConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, 1L);

            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    positions.add(results.getLong("position"));
                }
            }
        }

        return positions;
    }

}
