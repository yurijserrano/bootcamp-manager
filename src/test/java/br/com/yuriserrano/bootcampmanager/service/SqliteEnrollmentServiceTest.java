package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

class SqliteEnrollmentServiceTest {

        private static final Clock ENROLLMENT_CLOCK = Clock.fixed(
                        LocalDate.of(2027, 1, 20)
                                        .atStartOfDay(ZoneOffset.UTC)
                                        .toInstant(),
                        ZoneOffset.UTC);

        @TempDir
        Path tempDir;

        private SqliteConnectionFactory factory;

        private SqliteConnectionFactory createFactory() {
                return new SqliteConnectionFactory(
                                tempDir.resolve("enrollment-service-test.db"));
        }

        @BeforeEach
        void setUp() throws Exception {
                factory = createFactory();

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
        }

        private SqliteEnrollmentService createServiceAt(LocalDate date) {

                Clock clock = Clock.fixed(
                                date.atStartOfDay(ZoneOffset.UTC).toInstant(),
                                ZoneOffset.UTC);

                return new SqliteEnrollmentService(factory, clock);
        }

        private void assertEnrollmentAllowedOn(LocalDate date)
                        throws SQLException {

                SqliteEnrollmentService service = createServiceAt(date);

                Enrollment enrollment = service.enroll(1L, 1L);

                assertTrue(enrollment.getId() > 0);
                assertEquals(1L, enrollment.getDeveloper().getId());
                assertEquals(1L, enrollment.getBootcamp().getId());
                assertTrue(enrollment.getBootcamp().isContentsLocked());

                assertTrue(service.findById(enrollment.getId()).isPresent());
        }

        private void assertNoEnrollmentWasPersisted()
                        throws SQLException {

                try (var connection = factory.openConnection();
                                var statement = connection.createStatement();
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
        void shouldAllowEnrollmentBeforeBootcampStart()
                        throws Exception {

                assertEnrollmentAllowedOn(
                                LocalDate.of(2027, 1, 9));
        }

        @Test
        void shouldAllowEnrollmentOnBootcampStartDate()
                        throws Exception {

                assertEnrollmentAllowedOn(
                                LocalDate.of(2027, 1, 10));
        }

        @Test
        void shouldAllowEnrollmentDuringBootcamp()
                        throws Exception {

                assertEnrollmentAllowedOn(
                                LocalDate.of(2027, 1, 25));
        }

        @Test
        void shouldAllowEnrollmentOnBootcampEndDate()
                        throws Exception {

                assertEnrollmentAllowedOn(
                                LocalDate.of(2027, 2, 10));
        }

        @Test
        void shouldRejectGeneratedEnrollmentAfterBootcampEnd()
                        throws Exception {

                SqliteEnrollmentService service = createServiceAt(
                                LocalDate.of(2027, 2, 11));

                assertThrows(IllegalArgumentException.class,
                                () -> service.enroll(1L, 1L));

                assertNoEnrollmentWasPersisted();
        }

        @Test
        void shouldRestoreHistoricalEnrollmentAfterBootcampEnd()
                        throws Exception {

                SqliteEnrollmentService service = createServiceAt(
                                LocalDate.of(2027, 2, 10));

                Enrollment enrollment = service.enroll(1L, 1L);

                SqliteEnrollmentService laterService = createServiceAt(
                                LocalDate.of(2027, 2, 11));

                Enrollment restored = laterService
                                .findById(enrollment.getId())
                                .orElseThrow();

                assertEquals(enrollment.getId(), restored.getId());
                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals(1L, restored.getBootcamp().getId());

                assertTrue(restored.getBootcamp().isContentsLocked());
                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(0L, restored.getEarnedXp());
        }

        @Test
        void shouldEnrollWithGeneratedIdAndRestoreAcrossServiceInstances()
                        throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory, ENROLLMENT_CLOCK);

                Enrollment enrolled = service.enroll(1L, 1L);

                assertTrue(enrolled.getId() > 0);
                assertEquals(1L, enrolled.getDeveloper().getId());
                assertEquals(1L, enrolled.getBootcamp().getId());

                assertTrue(enrolled.getBootcamp().isContentsLocked());
                assertTrue(enrolled.getCompletedContents().isEmpty());
                assertEquals(1, enrolled.getPendingContents().size());
                assertEquals(0L, enrolled.getEarnedXp());

                SqliteEnrollmentService reopenedService = new SqliteEnrollmentService(createFactory(),
                                ENROLLMENT_CLOCK);

                Enrollment restored = reopenedService
                                .findById(enrolled.getId())
                                .orElseThrow();

                assertEquals(enrolled.getId(), restored.getId());
                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals(1L, restored.getBootcamp().getId());

                assertTrue(restored.getBootcamp().isContentsLocked());
                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(1, restored.getPendingContents().size());
                assertEquals(0L, restored.getEarnedXp());
        }

        @Test
        void shouldRejectDuplicateEnrollmentWithGeneratedId()
                        throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory, ENROLLMENT_CLOCK);

                Enrollment original = service.enroll(1L, 1L);

                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> service.enroll(1L, 1L));

                assertEquals(
                                "Developer is already enrolled in this bootcamp",
                                exception.getMessage());

                Enrollment restored = service.findById(original.getId())
                                .orElseThrow();

                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals(1L, restored.getBootcamp().getId());

                assertTrue(restored.getBootcamp().isContentsLocked());
                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(0L, restored.getEarnedXp());

                try (var connection = factory.openConnection();
                                var statement = connection.createStatement();
                                var results = statement.executeQuery(
                                                "SELECT COUNT(*) FROM enrollments")) {

                        assertTrue(results.next());
                        assertEquals(1L, results.getLong(1));
                }
        }

        @Test
        void shouldPreserveUnrelatedUniqueConstraintFailure()
                        throws Exception {

                Developer secondDeveloper = new Developer(
                                2L, "Yuri", "yuri@example.com");

                new SqliteDeveloperDao(factory).insert(secondDeveloper);

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                Enrollment original = service.enroll(1L, 1L);

                try (var connection = factory.openConnection();
                                var statement = connection.createStatement()) {

                        statement.executeUpdate("""
                                        CREATE UNIQUE INDEX
                                            enrollment_bootcamp_unique_for_test
                                        ON enrollments (bootcamp_id)
                                        """);
                }

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> service.enroll(2L, 1L));

                assertEquals(
                                "Failed to persist enrollment",
                                exception.getMessage());

                SQLiteException cause = assertInstanceOf(
                                SQLiteException.class,
                                exception.getCause());

                assertEquals(
                                SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE,
                                cause.getResultCode());

                Enrollment restored = service
                                .findById(original.getId())
                                .orElseThrow();

                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals(1L, restored.getBootcamp().getId());
                assertTrue(restored.getBootcamp().isContentsLocked());
                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(0L, restored.getEarnedXp());

                try (var connection = factory.openConnection();
                                var statement = connection.createStatement();
                                var results = statement.executeQuery(
                                                "SELECT COUNT(*) FROM enrollments")) {

                        assertTrue(results.next());
                        assertEquals(1L, results.getLong(1));
                }
        }

        @Test
        void shouldAllowDeveloperInDifferentBootcamps()
                        throws Exception {

                Bootcamp secondBootcamp = new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                secondBootcamp.addContent(new Course(
                                10L, "Spring Basics", "Introduction", 12));

                new SqliteBootcampDao(factory).insert(secondBootcamp);

                EnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                Enrollment first = service.enroll(1L, 1L);
                Enrollment second = service.enroll(1L, 2L);

                assertTrue(first.getId() > 0);
                assertTrue(second.getId() > 0);
                assertTrue(first.getId() != second.getId());

                service.completeContent(first.getId(), 10L);

                EnrollmentService reopenedService = new SqliteEnrollmentService(
                                createFactory(), ENROLLMENT_CLOCK);

                Enrollment restoredFirst = reopenedService
                                .findById(first.getId())
                                .orElseThrow();

                Enrollment restoredSecond = reopenedService
                                .findById(second.getId())
                                .orElseThrow();

                assertEquals(1L, restoredFirst.getDeveloper().getId());
                assertEquals(1L, restoredSecond.getDeveloper().getId());

                assertEquals(1L, restoredFirst.getBootcamp().getId());
                assertEquals(2L, restoredSecond.getBootcamp().getId());

                assertTrue(restoredFirst.getBootcamp().isContentsLocked());
                assertTrue(restoredSecond.getBootcamp().isContentsLocked());

                assertEquals(1, restoredFirst.getCompletedContents().size());
                assertTrue(restoredFirst.getPendingContents().isEmpty());
                assertEquals(80L, restoredFirst.getEarnedXp());

                assertTrue(restoredSecond.getCompletedContents().isEmpty());
                assertEquals(1, restoredSecond.getPendingContents().size());
                assertEquals(0L, restoredSecond.getEarnedXp());
        }

        @Test
        void shouldAllowDifferentDevelopersInSameBootcamp()
                        throws Exception {

                Developer secondDeveloper = new Developer(
                                2L, "Yuri", "yuri@example.com");

                new SqliteDeveloperDao(factory).insert(secondDeveloper);

                EnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                Enrollment first = service.enroll(1L, 1L);

                assertTrue(first.getBootcamp().isContentsLocked());

                Enrollment second = service.enroll(2L, 1L);

                assertTrue(first.getId() > 0);
                assertTrue(second.getId() > 0);
                assertTrue(first.getId() != second.getId());

                service.completeContent(first.getId(), 10L);

                EnrollmentService reopenedService = new SqliteEnrollmentService(
                                createFactory(), ENROLLMENT_CLOCK);

                Enrollment restoredFirst = reopenedService
                                .findById(first.getId())
                                .orElseThrow();

                Enrollment restoredSecond = reopenedService
                                .findById(second.getId())
                                .orElseThrow();

                assertEquals(1L, restoredFirst.getDeveloper().getId());
                assertEquals(2L, restoredSecond.getDeveloper().getId());

                assertEquals(1L, restoredFirst.getBootcamp().getId());
                assertEquals(1L, restoredSecond.getBootcamp().getId());

                assertTrue(restoredFirst.getBootcamp().isContentsLocked());
                assertTrue(restoredSecond.getBootcamp().isContentsLocked());

                assertEquals(1, restoredFirst.getCompletedContents().size());
                assertTrue(restoredFirst.getPendingContents().isEmpty());
                assertEquals(80L, restoredFirst.getEarnedXp());

                assertTrue(restoredSecond.getCompletedContents().isEmpty());
                assertEquals(1, restoredSecond.getPendingContents().size());
                assertEquals(0L, restoredSecond.getEarnedXp());
        }

        @Test
        void shouldReturnEmptyEnrollmentList() {

                EnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                assertTrue(service.getEnrollments().isEmpty());
        }

        @Test
        void shouldListHistoricalEnrollmentsAndPreserveSnapshots()
                        throws Exception {

                EnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                Enrollment firstEnrollment = service.enroll(1L, 1L);

                List<Enrollment> initialSnapshot = service.getEnrollments();

                assertEquals(1, initialSnapshot.size());

                assertEquals(
                                firstEnrollment.getId(),
                                initialSnapshot.getFirst().getId());

                assertEquals(0L, initialSnapshot.getFirst().getEarnedXp());

                Developer secondDeveloper = new Developer(
                                2L, "Beatriz", "beatriz@example.com");

                new SqliteDeveloperDao(factory).insert(secondDeveloper);

                Enrollment secondEnrollment = service.enroll(2L, 1L);

                service.completeContent(
                                firstEnrollment.getId(), 10L);

                // Retrieve enrollments after the bootcamp has ended.
                EnrollmentService laterService = new SqliteEnrollmentService(
                                createFactory(),
                                Clock.fixed(
                                                LocalDate.of(2027, 2, 11)
                                                                .atStartOfDay(ZoneOffset.UTC)
                                                                .toInstant(),
                                                ZoneOffset.UTC));

                List<Enrollment> updatedSnapshot = laterService.getEnrollments();

                List<Long> expectedIds = List.of(
                                firstEnrollment.getId(),
                                secondEnrollment.getId())
                                .stream()
                                .sorted()
                                .toList();

                assertEquals(
                                expectedIds,
                                updatedSnapshot.stream()
                                                .map(Enrollment::getId)
                                                .toList());

                Enrollment restoredFirst = updatedSnapshot.stream()
                                .filter(enrollment -> enrollment.getId() == firstEnrollment.getId())
                                .findFirst()
                                .orElseThrow();

                Enrollment restoredSecond = updatedSnapshot.stream()
                                .filter(enrollment -> enrollment.getId() == secondEnrollment.getId())
                                .findFirst()
                                .orElseThrow();

                assertEquals(1L, restoredFirst.getDeveloper().getId());
                assertEquals("Ruth", restoredFirst.getDeveloper().getName());
                assertEquals(1L, restoredFirst.getBootcamp().getId());

                assertEquals(1, restoredFirst.getCompletedContents().size());
                assertTrue(restoredFirst.getPendingContents().isEmpty());
                assertEquals(80L, restoredFirst.getEarnedXp());

                assertEquals(2L, restoredSecond.getDeveloper().getId());
                assertEquals("Beatriz", restoredSecond.getDeveloper().getName());
                assertEquals(1L, restoredSecond.getBootcamp().getId());

                assertTrue(restoredSecond.getCompletedContents().isEmpty());
                assertEquals(1, restoredSecond.getPendingContents().size());
                assertEquals(0L, restoredSecond.getEarnedXp());

                assertTrue(restoredFirst.getBootcamp().isContentsLocked());
                assertTrue(restoredSecond.getBootcamp().isContentsLocked());

                assertThrows(
                                UnsupportedOperationException.class,
                                updatedSnapshot::clear);

                // Previously returned objects retain their original state.
                assertEquals(1, initialSnapshot.size());

                assertEquals(
                                firstEnrollment.getId(),
                                initialSnapshot.getFirst().getId());

                assertTrue(initialSnapshot.getFirst()
                                .getCompletedContents().isEmpty());

                assertEquals(1, initialSnapshot.getFirst()
                                .getPendingContents().size());

                assertEquals(0L, initialSnapshot.getFirst().getEarnedXp());
        }

        @Test
        void shouldTranslateEnrollmentListingPersistenceFailure()
                        throws Exception {

                EnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                service.enroll(1L, 1L);

                try (var connection = factory.openConnection();
                                var statement = connection.createStatement()) {

                        statement.executeUpdate("""
                                        ALTER TABLE enrollments
                                        RENAME TO enrollments_unavailable
                                        """);
                }

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                service::getEnrollments);

                assertEquals(
                                "Failed to list enrollments",
                                exception.getMessage());

                assertInstanceOf(
                                SQLException.class,
                                exception.getCause());
        }

        @Test
        void shouldRejectInvalidPersistedEnrollmentDuringListing()
                        throws Exception {

                long enrollmentId = createEnrollmentWithEmptyPersistedBootcamp();

                EnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                service::getEnrollments);

                assertEquals(
                                "Failed to list enrollments",
                                exception.getMessage());

                SQLException persistenceCause = assertInstanceOf(
                                SQLException.class,
                                exception.getCause());

                assertEquals(
                                "Cannot restore enrollment " + enrollmentId,
                                persistenceCause.getMessage());

                assertInstanceOf(
                                IllegalArgumentException.class,
                                persistenceCause.getCause());
        }

        @Test
        void shouldReturnEmptyForUnknownEnrollment() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory, ENROLLMENT_CLOCK);

                assertTrue(service.findById(999L).isEmpty());
        }

        @Test
        void shouldTranslateEnrollmentLookupPersistenceFailure()
                        throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                Enrollment original = service.enroll(1L, 1L);

                try (var connection = factory.openConnection();
                                var statement = connection.createStatement()) {

                        statement.executeUpdate("""
                                        ALTER TABLE enrollments
                                        RENAME TO enrollments_unavailable
                                        """);
                }

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> service.findById(original.getId()));

                assertEquals(
                                "Failed to retrieve enrollment",
                                exception.getMessage());

                assertInstanceOf(
                                SQLException.class,
                                exception.getCause());
        }

        private long createEnrollmentWithEmptyPersistedBootcamp()
                        throws SQLException {

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                Enrollment enrollment = service.enroll(1L, 1L);

                Bootcamp emptyBootcamp = new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                new SqliteBootcampDao(factory).insert(emptyBootcamp);

                String sql = """
                                UPDATE enrollments
                                SET bootcamp_id = ?
                                WHERE id = ?
                                """;

                try (var connection = factory.openConnection();
                                var statement = connection.prepareStatement(sql)) {

                        statement.setLong(1, emptyBootcamp.getId());
                        statement.setLong(2, enrollment.getId());

                        assertEquals(1, statement.executeUpdate());
                }

                return enrollment.getId();
        }

        @Test
        void shouldRejectInvalidPersistedEnrollmentDuringLookup()
                        throws Exception {

                long enrollmentId = createEnrollmentWithEmptyPersistedBootcamp();

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> service.findById(enrollmentId));

                assertEquals(
                                "Failed to retrieve enrollment",
                                exception.getMessage());

                SQLException persistenceCause = assertInstanceOf(
                                SQLException.class,
                                exception.getCause());

                assertInstanceOf(
                                IllegalArgumentException.class,
                                persistenceCause.getCause());
        }

        @Test
        void shouldRejectInvalidPersistedEnrollmentDuringCompletion()
                        throws Exception {

                long enrollmentId = createEnrollmentWithEmptyPersistedBootcamp();

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> service.completeContent(
                                                enrollmentId, 10L));

                assertEquals(
                                "Failed to persist content completion",
                                exception.getMessage());

                SQLException persistenceCause = assertInstanceOf(
                                SQLException.class,
                                exception.getCause());

                assertInstanceOf(
                                IllegalArgumentException.class,
                                persistenceCause.getCause());

                try (var connection = factory.openConnection();
                                var statement = connection.createStatement();
                                var results = statement.executeQuery(
                                                "SELECT COUNT(*) FROM completed_contents")) {

                        assertTrue(results.next());
                        assertEquals(0L, results.getLong(1));
                }
        }

        @Test
        void shouldRejectNonPositiveDeveloperIds()
                        throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                for (long invalidId : new long[] {
                                0L, -1L, Long.MIN_VALUE }) {

                        IllegalArgumentException exception = assertThrows(
                                        IllegalArgumentException.class,
                                        () -> service.enroll(invalidId, 1L));

                        assertEquals(
                                        "Developer ID must be positive",
                                        exception.getMessage());
                }

                assertNoEnrollmentWasPersisted();
        }

        @Test
        void shouldRejectNonPositiveBootcampIds()
                        throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                for (long invalidId : new long[] {
                                0L, -1L, Long.MIN_VALUE }) {

                        IllegalArgumentException exception = assertThrows(
                                        IllegalArgumentException.class,
                                        () -> service.enroll(1L, invalidId));

                        assertEquals(
                                        "Bootcamp ID must be positive",
                                        exception.getMessage());
                }

                assertNoEnrollmentWasPersisted();
        }

        @Test
        void shouldRejectEnrollmentInEmptyBootcamp()
                        throws Exception {

                Bootcamp emptyBootcamp = new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                SqliteBootcampDao bootcampDao = new SqliteBootcampDao(factory);

                bootcampDao.insert(emptyBootcamp);

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> service.enroll(1L, 2L));

                assertEquals(
                                "Cannot enroll in a bootcamp without content",
                                exception.getMessage());

                assertNoEnrollmentWasPersisted();

                Bootcamp restored = bootcampDao
                                .findById(2L)
                                .orElseThrow();

                assertFalse(restored.isContentsLocked());
                assertTrue(restored.getContents().isEmpty());
        }

        @Test
        void shouldRejectEnrollmentWithUnknownDeveloper()
                        throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> service.enroll(999L, 1L));

                assertEquals(
                                "Developer not found: 999",
                                exception.getMessage());

                assertNoEnrollmentWasPersisted();
        }

        @Test
        void shouldRejectEnrollmentWithUnknownBootcamp()
                        throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, ENROLLMENT_CLOCK);

                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> service.enroll(1L, 999L));

                assertEquals(
                                "Bootcamp not found: 999",
                                exception.getMessage());

                assertNoEnrollmentWasPersisted();
        }

        @Test
        void shouldCompleteAndRestoreContentAcrossServiceInstances() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory, ENROLLMENT_CLOCK);

                Enrollment enrollment = service.enroll(1L, 1L);

                long enrollmentId = enrollment.getId();

                service.completeContent(enrollmentId, 10L);

                SqliteEnrollmentService reopenedService = new SqliteEnrollmentService(createFactory(),
                                ENROLLMENT_CLOCK);

                Enrollment restored = reopenedService.findById(enrollmentId)
                                .orElseThrow();

                assertEquals(enrollmentId, restored.getId());
                assertEquals(1, restored.getCompletedContents().size());
                assertEquals(10L,
                                restored.getCompletedContents().get(0).getId());

                assertTrue(restored.getPendingContents().isEmpty());
                assertEquals(80L, restored.getEarnedXp());
        }

        @Test
        void shouldRejectCompletionForUnknownEnrollment() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory, ENROLLMENT_CLOCK);

                Enrollment enrollment = service.enroll(1L, 1L);

                assertThrows(IllegalArgumentException.class,
                                () -> service.completeContent(999L, 10L));

                assertTrue(service.findById(999L).isEmpty());

                Enrollment restored = new SqliteEnrollmentService(
                                createFactory(), ENROLLMENT_CLOCK)
                                .findById(enrollment.getId())
                                .orElseThrow();

                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(1, restored.getPendingContents().size());
                assertEquals(0L, restored.getEarnedXp());
        }

        @Test
        void shouldRejectUnknownContentWithoutPersistingProgress() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory, ENROLLMENT_CLOCK);

                Enrollment enrollment = service.enroll(1L, 1L);

                long enrollmentId = enrollment.getId();

                assertThrows(IllegalArgumentException.class,
                                () -> service.completeContent(enrollmentId, 999L));

                Enrollment restored = new SqliteEnrollmentService(createFactory(), ENROLLMENT_CLOCK)
                                .findById(enrollmentId)
                                .orElseThrow();

                assertEquals(enrollmentId, restored.getId());
                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(1, restored.getPendingContents().size());
                assertEquals(0L, restored.getEarnedXp());
        }

        @Test
        void shouldRejectDuplicateContentCompletion() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory, ENROLLMENT_CLOCK);

                Enrollment enrollment = service.enroll(1L, 1L);

                long enrollmentId = enrollment.getId();

                service.completeContent(enrollmentId, 10L);

                assertThrows(IllegalStateException.class,
                                () -> service.completeContent(enrollmentId, 10L));

                Enrollment restored = new SqliteEnrollmentService(createFactory(), ENROLLMENT_CLOCK)
                                .findById(enrollmentId)
                                .orElseThrow();

                assertEquals(enrollmentId, restored.getId());
                assertEquals(1, restored.getCompletedContents().size());
                assertEquals(80L, restored.getEarnedXp());
                assertTrue(restored.getPendingContents().isEmpty());
        }
}
