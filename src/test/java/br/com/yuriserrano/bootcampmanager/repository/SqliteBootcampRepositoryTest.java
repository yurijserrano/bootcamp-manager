package br.com.yuriserrano.bootcampmanager.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteException;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;

class SqliteBootcampRepositoryTest {

        private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);

        private static final LocalDate END_DATE = LocalDate.of(2027, 2, 10);

        @TempDir
        Path tempDir;

        private SqliteConnectionFactory createFactory() {
                return new SqliteConnectionFactory(
                                tempDir.resolve("bootcamp-repository-test.db"));
        }

        private SqliteBootcampRepository createRepository() {
                return new SqliteBootcampRepository(
                                new SqliteBootcampDao(createFactory()));
        }

        private SqliteBootcampRepository createMigratedRepository()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                return new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));
        }

        @Test
        void shouldRejectNullDao() {
                assertThrows(NullPointerException.class,
                                () -> new SqliteBootcampRepository(null));
        }

        @Test
        void shouldRejectNullBootcamp() throws Exception {
                SqliteBootcampRepository repository = createMigratedRepository();

                assertThrows(NullPointerException.class,
                                () -> repository.insert(null));
        }

        @Test
        void shouldPersistBootcampAcrossRepositoryInstances()
                        throws Exception {

                SqliteBootcampRepository repository = createMigratedRepository();

                Bootcamp bootcamp = new Bootcamp(
                                20L, "Java Developer", "Java Training",
                                START_DATE, END_DATE);

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();
                repository.insert(bootcamp);

                SqliteBootcampRepository reopened = createRepository();

                Bootcamp restored = reopened.findById(20L).orElseThrow();

                assertEquals(20L, restored.getId());
                assertEquals("Java Developer", restored.getName());
                assertEquals(1, restored.getContents().size());

                Course course = assertInstanceOf(
                                Course.class, restored.getContents().get(0));

                assertEquals(8, course.getDurationHours());
                assertTrue(restored.isContentsLocked());

                assertTrue(reopened.findById(999L).isEmpty());
        }

        @Test
        void shouldListBootcampsInAscendingIdOrder()
                        throws Exception {

                SqliteBootcampRepository repository = createMigratedRepository();

                repository.insert(new Bootcamp(
                                20L, "Spring Boot", "Backend Training",
                                START_DATE, END_DATE));

                repository.insert(new Bootcamp(
                                3L, "Java", "Java Training",
                                START_DATE, END_DATE));

                List<Bootcamp> bootcamps = createRepository().findAll();

                assertEquals(
                                List.of(3L, 20L),
                                bootcamps.stream().map(Bootcamp::getId).toList());

                assertThrows(UnsupportedOperationException.class,
                                () -> bootcamps.clear());
        }

        @Test
        void shouldRejectDuplicateBootcampId() throws Exception {

                SqliteBootcampRepository repository = createMigratedRepository();

                repository.insert(new Bootcamp(
                                3L, "Java", "Java Training",
                                START_DATE, END_DATE));

                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.insert(new Bootcamp(
                                                3L,
                                                "Python",
                                                "Python Training",
                                                START_DATE,
                                                END_DATE)));

                assertInstanceOf(
                                SQLiteException.class,
                                exception.getCause());

                assertEquals(1, repository.findAll().size());
                assertEquals(
                                "Java",
                                repository.findById(3L).orElseThrow().getName());
        }

        @Test
        void shouldWrapSqlFailures() {

                // The database schema has not been migrated.
                SqliteBootcampRepository repository = createRepository();

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                repository::findAll);

                assertInstanceOf(SQLException.class, exception.getCause());
        }

        @Test
        void shouldCreateBootcampsWithGeneratedIds()
                        throws Exception {

                SqliteBootcampRepository repository = createMigratedRepository();

                repository.insert(new Bootcamp(
                                20L, "Existing", "Existing Training",
                                START_DATE, END_DATE));

                Bootcamp first = repository.create(
                                "  Java Bootcamp  ",
                                "  Java Training  ",
                                START_DATE,
                                END_DATE);

                Bootcamp second = createRepository().create(
                                "Spring Boot",
                                "Backend Training",
                                START_DATE,
                                END_DATE);

                assertEquals(21L, first.getId());
                assertEquals(22L, second.getId());

                assertEquals("Java Bootcamp", first.getName());
                assertEquals("Java Training", first.getDescription());

                assertEquals(
                                List.of(20L, 21L, 22L),
                                createRepository().findAll().stream()
                                                .map(Bootcamp::getId)
                                                .toList());
        }

        @Test
        void shouldRejectInvalidCreationWithoutPersistence()
                        throws Exception {

                SqliteBootcampRepository repository = createMigratedRepository();

                assertThrows(IllegalArgumentException.class,
                                () -> repository.create(
                                                null,
                                                "Java Training",
                                                START_DATE,
                                                END_DATE));

                assertTrue(repository.findAll().isEmpty());

                Bootcamp valid = repository.create(
                                "Java Bootcamp",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldWrapGeneratedCreationSqlFailures() {

                // The database schema has not been migrated.
                SqliteBootcampRepository repository = createRepository();

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> repository.create(
                                                "Java Bootcamp",
                                                "Java Training",
                                                START_DATE,
                                                END_DATE));

                assertInstanceOf(SQLException.class, exception.getCause());
        }

        @Test
        void shouldWrapInsertSqlFailures() {

                // The database schema has not been migrated.
                SqliteBootcampRepository repository = createRepository();

                Bootcamp bootcamp = new Bootcamp(
                                3L,
                                "Java",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> repository.insert(bootcamp));

                assertInstanceOf(
                                SQLException.class,
                                exception.getCause());
        }

        @Test
        void shouldPersistAddedMentorshipsAcrossRepositoryInstances()
                        throws Exception {

                BootcampRepository repository = createMigratedRepository();

                repository.insert(new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE));

                LocalDate firstDate = START_DATE.plusDays(10);
                LocalDate secondDate = START_DATE.plusDays(20);

                Mentorship first = repository.addMentorship(
                                1L, " Career Guidance ", " Career mentoring ", firstDate);

                BootcampRepository reopened = createRepository();

                Course course = reopened.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                Mentorship second = reopened.addMentorship(
                                1L, "Code Review", "Review exercises", secondDate);

                assertEquals(1L, first.getId());
                assertEquals(2L, course.getId());
                assertEquals(3L, second.getId());

                Bootcamp restored = createRepository()
                                .findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L, 3L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Mentorship restoredFirst = assertInstanceOf(
                                Mentorship.class, restored.getContents().get(0));

                Course restoredCourse = assertInstanceOf(
                                Course.class, restored.getContents().get(1));

                Mentorship restoredSecond = assertInstanceOf(
                                Mentorship.class, restored.getContents().get(2));

                assertEquals("Career Guidance", restoredFirst.getTitle());
                assertEquals("Career mentoring", restoredFirst.getDescription());
                assertEquals(firstDate, restoredFirst.getDate());
                assertEquals(30, restoredFirst.calculateXp());

                assertEquals("Java Basics", restoredCourse.getTitle());
                assertEquals(8, restoredCourse.getDurationHours());
                assertEquals(80, restoredCourse.calculateXp());

                assertEquals("Code Review", restoredSecond.getTitle());
                assertEquals("Review exercises", restoredSecond.getDescription());
                assertEquals(secondDate, restoredSecond.getDate());
                assertEquals(30, restoredSecond.calculateXp());
        }

        @Test
        void shouldPreserveInvalidMentorshipAdditionExceptions()
                        throws Exception {

                BootcampRepository repository = createMigratedRepository();

                repository.insert(new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE));

                LocalDate date = START_DATE.plusDays(10);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addMentorship(
                                                999L, "Career Guidance", "Career mentoring", date));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addMentorship(
                                                1L, "Career Guidance", "Career mentoring", null));

                assertTrue(
                                createRepository().findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                Mentorship valid = repository.addMentorship(
                                1L, "Career Guidance", "Career mentoring", date);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldPreserveLockedCatalogValidationForMentorships()
                        throws Exception {

                BootcampRepository repository = createMigratedRepository();

                Bootcamp bootcamp = new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE);

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> repository.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                START_DATE.plusDays(10)));

                assertEquals(
                                "Cannot add content after enrollment has started",
                                exception.getMessage());

                Bootcamp restored = createRepository()
                                .findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());

                assertEquals(
                                List.of(1L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

        @Test
        void shouldWrapMentorshipAdditionSqlFailures() {

                // The database schema has not been migrated.
                BootcampRepository repository = createRepository();

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> repository.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                START_DATE.plusDays(10)));

                assertEquals(
                                "Failed to add mentorship to bootcamp",
                                exception.getMessage());

                assertInstanceOf(
                                SQLException.class,
                                exception.getCause());
        }

        @Test
        void shouldPersistAddedCoursesAcrossRepositoryInstances()
                        throws Exception {

                BootcampRepository repository = createMigratedRepository();

                repository.insert(new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE));

                Course first = repository.addCourse(
                                1L, " Java Basics ", " Introduction ", 8);

                BootcampRepository reopened = createRepository();

                Course second = reopened.addCourse(
                                1L, "Java OOP", "OOP Training", 12);

                assertEquals(1L, first.getId());
                assertEquals(2L, second.getId());

                Bootcamp restored = createRepository()
                                .findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Course restoredFirst = assertInstanceOf(
                                Course.class, restored.getContents().get(0));

                Course restoredSecond = assertInstanceOf(
                                Course.class, restored.getContents().get(1));

                assertEquals("Java Basics", restoredFirst.getTitle());
                assertEquals("Introduction", restoredFirst.getDescription());
                assertEquals(8, restoredFirst.getDurationHours());
                assertEquals(80, restoredFirst.calculateXp());

                assertEquals("Java OOP", restoredSecond.getTitle());
                assertEquals("OOP Training", restoredSecond.getDescription());
                assertEquals(12, restoredSecond.getDurationHours());
                assertEquals(120, restoredSecond.calculateXp());
        }

        @Test
        void shouldPreserveInvalidCourseAdditionExceptions()
                        throws Exception {

                BootcampRepository repository = createMigratedRepository();

                repository.insert(new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addCourse(
                                                999L, "Java Basics", "Introduction", 8));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> repository.addCourse(
                                                1L, "Java Basics", "Introduction", 0));

                assertTrue(
                                createRepository().findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                Course valid = repository.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldPreserveLockedCatalogValidation()
                        throws Exception {

                BootcampRepository repository = createMigratedRepository();

                Bootcamp bootcamp = new Bootcamp(
                                1L, "Java Developer", "Java Training",
                                START_DATE, END_DATE);

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> repository.addCourse(
                                                1L, "Java OOP", "OOP Training", 12));

                assertEquals(
                                "Cannot add content after enrollment has started",
                                exception.getMessage());

                Bootcamp restored = createRepository()
                                .findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());

                assertEquals(
                                List.of(1L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());
        }

        @Test
        void shouldWrapCourseAdditionSqlFailures() {

                // The database schema has not been migrated.
                BootcampRepository repository = createRepository();

                IllegalStateException exception = assertThrows(
                                IllegalStateException.class,
                                () -> repository.addCourse(
                                                1L, "Java Basics", "Introduction", 8));

                assertEquals(
                                "Failed to add course to bootcamp",
                                exception.getMessage());

                assertInstanceOf(
                                SQLException.class,
                                exception.getCause());
        }
}
