package br.com.yuriserrano.bootcampmanager.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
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
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;

class SqliteEnrollmentServiceTest {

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

        @Test
        void shouldEnrollWithGeneratedIdAndRestoreAcrossServiceInstances()
                        throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                Enrollment enrolled = service.enroll(1L, 1L);

                assertTrue(enrolled.getId() > 0);
                assertEquals(1L, enrolled.getDeveloper().getId());
                assertEquals(1L, enrolled.getBootcamp().getId());

                assertTrue(enrolled.getBootcamp().isContentsLocked());
                assertTrue(enrolled.getCompletedContents().isEmpty());
                assertEquals(1, enrolled.getPendingContents().size());
                assertEquals(0L, enrolled.getEarnedXp());

                SqliteEnrollmentService reopenedService = new SqliteEnrollmentService(createFactory());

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

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                Enrollment original = service.enroll(1L, 1L);

                assertThrows(SQLException.class,
                                () -> service.enroll(1L, 1L));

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
        void shouldEnrollAndRestoreAcrossServiceInstances() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                Enrollment enrolled = service.enroll(100L, 1L, 1L);

                assertEquals(100L, enrolled.getId());
                assertTrue(enrolled.getBootcamp().isContentsLocked());

                SqliteEnrollmentService reopenedService = new SqliteEnrollmentService(createFactory());

                Enrollment restored = reopenedService.findById(100L)
                                .orElseThrow();

                assertEquals(100L, restored.getId());
                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals(1L, restored.getBootcamp().getId());
                assertEquals(1, restored.getPendingContents().size());
                assertEquals(0L, restored.getEarnedXp());
                assertTrue(restored.getBootcamp().isContentsLocked());
        }

        @Test
        void shouldReturnEmptyForUnknownEnrollment() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                assertTrue(service.findById(999L).isEmpty());
        }

        @Test
        void shouldRejectEnrollmentWithUnknownDeveloper() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                assertThrows(SQLException.class,
                                () -> service.enroll(100L, 999L, 1L));

                assertTrue(service.findById(100L).isEmpty());

                Bootcamp bootcamp = new SqliteBootcampDao(factory)
                                .findById(1L)
                                .orElseThrow();

                assertFalse(bootcamp.isContentsLocked());
        }

        @Test
        void shouldRejectEnrollmentWithUnknownBootcamp() throws Exception {
                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                assertThrows(SQLException.class,
                                () -> service.enroll(100L, 1L, 999L));

                assertTrue(service.findById(100L).isEmpty());
        }

        @Test
        void shouldRejectDuplicateDeveloperEnrollment() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                service.enroll(100L, 1L, 1L);

                assertThrows(SQLException.class,
                                () -> service.enroll(101L, 1L, 1L));

                assertTrue(service.findById(100L).isPresent());
                assertTrue(service.findById(101L).isEmpty());
        }

        @Test
        void shouldCompleteAndRestoreContentAcrossServiceInstances() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                service.enroll(100L, 1L, 1L);
                service.completeContent(100L, 10L);

                SqliteEnrollmentService reopenedService = new SqliteEnrollmentService(createFactory());

                Enrollment restored = reopenedService.findById(100L)
                                .orElseThrow();

                assertEquals(1, restored.getCompletedContents().size());
                assertEquals(10L,
                                restored.getCompletedContents().get(0).getId());

                assertTrue(restored.getPendingContents().isEmpty());
                assertEquals(80L, restored.getEarnedXp());
        }

        @Test
        void shouldRejectCompletionForUnknownEnrollment() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                assertThrows(IllegalArgumentException.class,
                                () -> service.completeContent(999L, 10L));

                assertTrue(service.findById(999L).isEmpty());
        }

        @Test
        void shouldRejectUnknownContentWithoutPersistingProgress() throws Exception {
                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                service.enroll(100L, 1L, 1L);

                assertThrows(IllegalArgumentException.class,
                                () -> service.completeContent(100L, 999L));

                Enrollment restored = new SqliteEnrollmentService(createFactory())
                                .findById(100L)
                                .orElseThrow();

                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(1, restored.getPendingContents().size());
                assertEquals(0L, restored.getEarnedXp());
        }

        @Test
        void shouldRejectDuplicateContentCompletion() throws Exception {

                SqliteEnrollmentService service = new SqliteEnrollmentService(factory);

                service.enroll(100L, 1L, 1L);
                service.completeContent(100L, 10L);

                assertThrows(IllegalStateException.class,
                                () -> service.completeContent(100L, 10L));

                Enrollment restored = new SqliteEnrollmentService(createFactory())
                                .findById(100L)
                                .orElseThrow();

                assertEquals(1, restored.getCompletedContents().size());
                assertEquals(80L, restored.getEarnedXp());
                assertTrue(restored.getPendingContents().isEmpty());
        }
}
