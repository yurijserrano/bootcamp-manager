package br.com.yuriserrano.bootcampmanager.persistence.dao;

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
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;

class SqliteBootcampContentDaoTest {

        @TempDir
        Path tempDir;

        private SqliteConnectionFactory factory;
        private SqliteBootcampDao dao;

        @BeforeEach
        void setUp() {
                factory = new SqliteConnectionFactory(
                                tempDir.resolve("bootcamp-content-test.db"));

                new SqliteSchemaMigrator(factory).migrate();

                dao = new SqliteBootcampDao(factory);
        }

        @Test
        void shouldAppendCoursesToEmptyBootcamp()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                Course first = dao.addCourse(
                                1L, " Java Basics ", " Introduction ", 8);

                Course second = dao.addCourse(
                                1L, "Java OOP", "Object-oriented programming", 12);

                assertEquals(1L, first.getId());
                assertEquals("Java Basics", first.getTitle());
                assertEquals("Introduction", first.getDescription());
                assertEquals(8, first.getDurationHours());
                assertEquals(80, first.calculateXp());

                assertEquals(2L, second.getId());

                SqliteBootcampDao reopenedDao = new SqliteBootcampDao(
                                new SqliteConnectionFactory(
                                                tempDir.resolve("bootcamp-content-test.db")));

                Bootcamp restored = reopenedDao.findById(1L)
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
                assertEquals("Object-oriented programming",
                                restoredSecond.getDescription());
                assertEquals(12, restoredSecond.getDurationHours());
                assertEquals(120, restoredSecond.calculateXp());

                assertEquals(List.of(0L, 1L), findPositions(1L));
        }

        @Test
        void shouldContinueAfterHighestIdAndPosition()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                bootcamp.addContent(new Mentorship(
                                30L,
                                "Career Guidance",
                                "Career mentoring",
                                LocalDate.of(2027, 1, 20)));

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                dao.insert(bootcamp);

                // Introduce a gap in the persisted catalog positions.
                executeSql("""
                                UPDATE contents
                                SET position = 9
                                WHERE bootcamp_id = 1 AND id = 10
                                """);

                Course added = dao.addCourse(
                                1L, "Java OOP", "Object-oriented programming", 12);

                assertEquals(31L, added.getId());

                Bootcamp restored = dao.findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(30L, 10L, 31L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Mentorship restoredMentorship = assertInstanceOf(
                                Mentorship.class, restored.getContents().get(0));

                assertEquals(
                                LocalDate.of(2027, 1, 20),
                                restoredMentorship.getDate());

                assertEquals(List.of(0L, 9L, 10L), findPositions(1L));
        }

        @Test
        void shouldGenerateContentIdsIndependentlyForEachBootcamp()
                        throws SQLException {

                dao.insert(createBootcamp(1L));
                dao.insert(createBootcamp(2L));

                Course first = dao.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                Course second = dao.addCourse(
                                2L, "Spring Boot", "Backend Training", 12);

                assertEquals(1L, first.getId());
                assertEquals(1L, second.getId());

                assertEquals(
                                "Java Basics",
                                dao.findById(1L).orElseThrow()
                                                .getContents().get(0).getTitle());

                assertEquals(
                                "Spring Boot",
                                dao.findById(2L).orElseThrow()
                                                .getContents().get(0).getTitle());

                assertEquals(List.of(0L), findPositions(1L));
                assertEquals(List.of(0L), findPositions(2L));
        }

        @Test
        void shouldRejectInvalidOrMissingBootcamp()
                        throws SQLException {

                assertThrows(
                                IllegalArgumentException.class,
                                () -> dao.addCourse(
                                                0L, "Java Basics", "Introduction", 8));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> dao.addCourse(
                                                999L, "Java Basics", "Introduction", 8));

                assertTrue(dao.findAllById().isEmpty());
        }

        @Test
        void shouldRejectCourseAdditionToLockedCatalog()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                bootcamp.addContent(new Course(
                                1L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                dao.insert(bootcamp);

                assertThrows(
                                IllegalStateException.class,
                                () -> dao.addCourse(
                                                1L, "Java OOP", "OOP Training", 12));

                Bootcamp restored = dao.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());
                assertEquals(List.of(0L), findPositions(1L));
        }

        @Test
        void shouldRejectInvalidCourseWithoutConsumingId()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> dao.addCourse(
                                                1L, " ", "Introduction", 8));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> dao.addCourse(
                                                1L, "Java Basics", "Introduction", 0));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> dao.addCourse(
                                                1L, "Java Basics", "Introduction", 214_748_365));

                assertTrue(
                                dao.findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                Course valid = dao.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                assertEquals(1L, valid.getId());
                assertEquals(List.of(0L), findPositions(1L));
        }

        @Test
        void shouldRollbackCourseAdditionWhenPersistenceFails()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                dao.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                executeSql("""
                                CREATE TRIGGER reject_course_insertion_for_test
                                AFTER INSERT ON contents
                                BEGIN
                                    SELECT RAISE(
                                        FAIL, 'Simulated course insertion failure'
                                    );
                                END
                                """);

                assertThrows(
                                SQLException.class,
                                () -> dao.addCourse(
                                                1L, "Java OOP", "OOP Training", 12));

                Bootcamp restored = dao.findById(1L)
                                .orElseThrow();

                assertEquals(1, restored.getContents().size());
                assertEquals("Java Basics",
                                restored.getContents().get(0).getTitle());

                assertEquals(List.of(0L), findPositions(1L));

                executeSql("""
                                DROP TRIGGER reject_course_insertion_for_test
                                """);

                Course added = dao.addCourse(
                                1L, "Java OOP", "OOP Training", 12);

                assertEquals(2L, added.getId());
                assertEquals(List.of(0L, 1L), findPositions(1L));
        }

        @Test
        void shouldRejectAdditionWhenContentIdsAreExhausted()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                bootcamp.addContent(new Course(
                                Long.MAX_VALUE,
                                "Java Basics",
                                "Introduction",
                                8));

                dao.insert(bootcamp);

                assertThrows(
                                IllegalStateException.class,
                                () -> dao.addCourse(
                                                1L, "Java OOP", "OOP Training", 12));

                Bootcamp restored = dao.findById(1L)
                                .orElseThrow();

                assertEquals(1, restored.getContents().size());
                assertEquals(
                                Long.MAX_VALUE,
                                restored.getContents().get(0).getId());
        }

        @Test
        void shouldRejectAdditionWhenContentPositionsAreExhausted()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                dao.addCourse(
                                1L, "Java Basics", "Introduction", 8);

                executeSql("""
                                UPDATE contents
                                SET position = 9223372036854775807
                                WHERE bootcamp_id = 1 AND id = 1
                                """);

                assertThrows(
                                IllegalStateException.class,
                                () -> dao.addCourse(
                                                1L, "Java OOP", "OOP Training", 12));

                assertEquals(
                                1,
                                dao.findById(1L).orElseThrow()
                                                .getContents().size());

                assertEquals(
                                List.of(Long.MAX_VALUE),
                                findPositions(1L));
        }

        @Test
        void shouldRestoreCourseWithMaximumSupportedDuration()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                seedPersistedCourse(214_748_364L);

                Bootcamp restored = dao.findById(1L)
                                .orElseThrow();

                Course course = assertInstanceOf(
                                Course.class,
                                restored.getContents().get(0));

                assertEquals(1L, course.getId());
                assertEquals(214_748_364, course.getDurationHours());
                assertEquals(2_147_483_640, course.calculateXp());
        }

        @Test
        void shouldRejectPersistedCourseDurationsOutsideSupportedRange()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                seedPersistedCourse(214_748_365L);

                for (long duration : List.of(
                                214_748_365L,
                                2_147_483_647L,
                                2_147_483_648L,
                                4_294_967_297L,
                                Long.MAX_VALUE)) {

                        try (Connection connection = factory.openConnection();
                                        PreparedStatement statement = connection.prepareStatement("""
                                                        UPDATE contents
                                                        SET duration_hours = ?
                                                        WHERE bootcamp_id = 1
                                                          AND id = 1
                                                        """)) {

                                statement.setLong(1, duration);

                                assertEquals(1, statement.executeUpdate());
                        }

                        SQLException failure = assertThrows(
                                        SQLException.class,
                                        () -> dao.findById(1L));

                        assertTrue(failure.getMessage().contains(
                                        "Invalid persisted course data"));

                        if (duration > Integer.MAX_VALUE) {
                                assertInstanceOf(
                                                ArithmeticException.class,
                                                failure.getCause());
                        } else {
                                assertInstanceOf(
                                                IllegalArgumentException.class,
                                                failure.getCause());
                        }
                }
        }

        @Test
        void shouldRejectPersistedNonIntegerCourseDurations()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                seedPersistedCourse(8.5);

                for (Object duration : List.of(8.5, "invalid")) {

                        try (Connection connection = factory.openConnection();
                                        PreparedStatement statement = connection.prepareStatement("""
                                                        UPDATE contents
                                                        SET duration_hours = ?
                                                        WHERE bootcamp_id = 1
                                                          AND id = 1
                                                        """)) {

                                statement.setObject(1, duration);

                                assertEquals(1, statement.executeUpdate());
                        }

                        SQLException failure = assertThrows(
                                        SQLException.class,
                                        () -> dao.findById(1L));

                        assertTrue(failure.getMessage().contains(
                                        "Invalid persisted course duration type"));
                }
        }

        @Test
        void shouldRejectCourseAdditionWhenPersistedCatalogIsInvalid()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                seedPersistedCourse(4_294_967_297L);

                assertThrows(
                                SQLException.class,
                                () -> dao.addCourse(
                                                1L,
                                                "Java OOP",
                                                "Object-oriented programming",
                                                12));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT id, position, duration_hours
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                ORDER BY position
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(1L, results.getLong("id"));
                        assertEquals(0L, results.getLong("position"));
                        assertEquals(
                                        4_294_967_297L,
                                        results.getLong("duration_hours"));

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldRejectInvalidPersistedMentorshipDates()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                bootcamp.addContent(new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                LocalDate.of(2027, 1, 20)));

                dao.insert(bootcamp);

                for (String invalidDate : List.of(
                                "2027-02-30",
                                "20/01/2027",
                                "invalid",
                                "")) {

                        try (Connection connection = factory.openConnection();
                                        PreparedStatement statement = connection.prepareStatement("""
                                                        UPDATE contents
                                                        SET mentorship_date = ?
                                                        WHERE bootcamp_id = 1
                                                          AND id = 1
                                                        """)) {

                                statement.setString(1, invalidDate);

                                assertEquals(1, statement.executeUpdate());
                        }

                        SQLException failure = assertThrows(
                                        SQLException.class,
                                        () -> dao.findById(1L));

                        assertTrue(failure.getMessage().contains(
                                        "Invalid persisted mentorship data"));

                        assertInstanceOf(
                                        DateTimeParseException.class,
                                        failure.getCause());
                }
        }

        @Test
        void shouldRejectCourseAdditionWhenPersistedMentorshipIsInvalid()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                bootcamp.addContent(new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                LocalDate.of(2027, 1, 20)));

                dao.insert(bootcamp);

                executeSql("""
                                UPDATE contents
                                SET mentorship_date = '2027-02-30'
                                WHERE bootcamp_id = 1
                                  AND id = 1
                                """);

                assertThrows(
                                SQLException.class,
                                () -> dao.addCourse(
                                                1L,
                                                "Java Basics",
                                                "Introduction to Java",
                                                8));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT id, position, kind, mentorship_date
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                ORDER BY position
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(1L, results.getLong("id"));
                        assertEquals(0L, results.getLong("position"));
                        assertEquals("MENTORSHIP", results.getString("kind"));
                        assertEquals(
                                        "2027-02-30",
                                        results.getString("mentorship_date"));

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldAppendAndRestoreMentorshipsInMixedCatalog()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                LocalDate firstDate = LocalDate.of(2027, 1, 20);
                LocalDate secondDate = LocalDate.of(2027, 2, 10);

                Mentorship first = dao.addMentorship(
                                1L,
                                " Career Guidance ",
                                " Career mentoring ",
                                firstDate);

                Course course = dao.addCourse(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                Mentorship second = dao.addMentorship(
                                1L,
                                "Code Review",
                                "Review Java exercises",
                                secondDate);

                assertEquals(1L, first.getId());
                assertEquals("Career Guidance", first.getTitle());
                assertEquals("Career mentoring", first.getDescription());
                assertEquals(firstDate, first.getDate());
                assertEquals(30, first.calculateXp());

                assertEquals(2L, course.getId());
                assertEquals(3L, second.getId());

                SqliteBootcampDao reopenedDao = new SqliteBootcampDao(
                                new SqliteConnectionFactory(
                                                tempDir.resolve("bootcamp-content-test.db")));

                Bootcamp restored = reopenedDao.findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L, 3L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Mentorship restoredFirst = assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(0));

                Course restoredCourse = assertInstanceOf(
                                Course.class,
                                restored.getContents().get(1));

                Mentorship restoredSecond = assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(2));

                assertEquals("Career Guidance", restoredFirst.getTitle());
                assertEquals("Career mentoring", restoredFirst.getDescription());
                assertEquals(firstDate, restoredFirst.getDate());
                assertEquals(30, restoredFirst.calculateXp());

                assertEquals("Java Basics", restoredCourse.getTitle());
                assertEquals("Introduction to Java", restoredCourse.getDescription());
                assertEquals(8, restoredCourse.getDurationHours());
                assertEquals(80, restoredCourse.calculateXp());

                assertEquals("Code Review", restoredSecond.getTitle());
                assertEquals("Review Java exercises", restoredSecond.getDescription());
                assertEquals(secondDate, restoredSecond.getDate());
                assertEquals(30, restoredSecond.calculateXp());

                assertFalse(restored.isContentsLocked());

                assertEquals(List.of(0L, 1L, 2L), findPositions(1L));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT kind, duration_hours,
                                                       mentorship_date
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                  AND id = 1
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(
                                        "MENTORSHIP",
                                        results.getString("kind"));

                        results.getInt("duration_hours");
                        assertTrue(results.wasNull());

                        assertEquals(
                                        firstDate.toString(),
                                        results.getString("mentorship_date"));

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldGenerateMentorshipIdsIndependentlyForEachBootcamp()
                        throws SQLException {

                dao.insert(createBootcamp(1L));
                dao.insert(createBootcamp(2L));

                LocalDate date = LocalDate.of(2027, 1, 20);

                dao.addCourse(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                Mentorship first = dao.addMentorship(
                                1L,
                                "Java Q&A",
                                "Java mentoring",
                                date);

                Mentorship second = dao.addMentorship(
                                2L,
                                "Spring Q&A",
                                "Spring mentoring",
                                date);

                assertEquals(2L, first.getId());
                assertEquals(1L, second.getId());

                assertEquals(
                                List.of(1L, 2L),
                                dao.findById(1L).orElseThrow()
                                                .getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of(1L),
                                dao.findById(2L).orElseThrow()
                                                .getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(List.of(0L, 1L), findPositions(1L));
                assertEquals(List.of(0L), findPositions(2L));
        }

        @Test
        void shouldRejectMentorshipAdditionToInvalidOrMissingBootcamp()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                LocalDate date = LocalDate.of(2027, 1, 20);

                for (long bootcampId : List.of(-1L, 0L, 999L)) {
                        assertThrows(
                                        IllegalArgumentException.class,
                                        () -> dao.addMentorship(
                                                        bootcampId,
                                                        "Career Guidance",
                                                        "Career mentoring",
                                                        date));
                }

                assertTrue(
                                dao.findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                assertEquals(1, dao.findAllById().size());
                assertTrue(findPositions(1L).isEmpty());
        }

        @Test
        void shouldRejectInvalidMentorshipWithoutConsumingId()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                LocalDate date = LocalDate.of(2027, 1, 20);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> dao.addMentorship(
                                                1L,
                                                " ",
                                                "Career mentoring",
                                                date));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> dao.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                " ",
                                                date));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> dao.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                null));

                assertTrue(
                                dao.findById(1L).orElseThrow()
                                                .getContents().isEmpty());

                Mentorship valid = dao.addMentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                date);

                assertEquals(1L, valid.getId());
                assertEquals(List.of(0L), findPositions(1L));
        }

        @Test
        void shouldRejectMentorshipAdditionToLockedCatalog()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                bootcamp.addContent(new Course(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.lockContents();

                dao.insert(bootcamp);

                assertThrows(
                                IllegalStateException.class,
                                () -> dao.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                LocalDate.of(2027, 1, 20)));

                Bootcamp restored = dao.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());

                Course existing = assertInstanceOf(
                                Course.class,
                                restored.getContents().get(0));

                assertEquals(1L, existing.getId());
                assertEquals("Java Basics", existing.getTitle());
                assertEquals("Introduction to Java", existing.getDescription());
                assertEquals(8, existing.getDurationHours());
                assertEquals(80, existing.calculateXp());

                assertEquals(List.of(0L), findPositions(1L));
        }

        @Test
        void shouldRollbackMentorshipAdditionWhenPersistenceFails()
                        throws SQLException {

                dao.insert(createBootcamp(1L));

                dao.addCourse(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                LocalDate date = LocalDate.of(2027, 1, 20);

                executeSql("""
                                CREATE TRIGGER reject_mentorship_insertion_for_test
                                AFTER INSERT ON contents
                                WHEN NEW.kind = 'MENTORSHIP'
                                BEGIN
                                    SELECT RAISE(
                                        FAIL, 'Simulated mentorship insertion failure'
                                    );
                                END
                                """);

                SQLException failure = assertThrows(
                                SQLException.class,
                                () -> dao.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                date));

                assertTrue(failure.getMessage().contains(
                                "Simulated mentorship insertion failure"));

                Bootcamp restored = dao.findById(1L)
                                .orElseThrow();

                assertEquals(1, restored.getContents().size());
                assertEquals(
                                "Java Basics",
                                restored.getContents().get(0).getTitle());

                assertFalse(restored.isContentsLocked());

                assertEquals(List.of(0L), findPositions(1L));

                executeSql("""
                                DROP TRIGGER reject_mentorship_insertion_for_test
                                """);

                Mentorship added = dao.addMentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                date);

                assertEquals(2L, added.getId());
                assertEquals(date, added.getDate());
                assertEquals(30, added.calculateXp());

                assertEquals(List.of(0L, 1L), findPositions(1L));
        }

        @Test
        void shouldRejectPersistedNonIntegerContentIds()
                        throws SQLException {

                dao.insert(createBootcamp(1L));
                dao.insert(createBootcamp(2L));

                executeSql("""
                                INSERT INTO contents
                                    (bootcamp_id, id, position, kind,
                                     title, description,
                                     duration_hours, mentorship_date)
                                VALUES
                                    (1, 1.5, 0, 'COURSE',
                                     'Java Basics', 'Introduction',
                                     8, NULL),
                                    (2, 'abc', 0, 'MENTORSHIP',
                                     'Career Guidance', 'Career mentoring',
                                     NULL, '2027-01-20')
                                """);

                for (long bootcampId : List.of(1L, 2L)) {
                        SQLException failure = assertThrows(
                                        SQLException.class,
                                        () -> dao.findById(bootcampId));

                        assertTrue(failure.getMessage().contains(
                                        "Invalid persisted content ID type"));

                        assertTrue(failure.getMessage().contains(
                                        "Bootcamp ID: " + bootcampId));
                }

                assertThrows(
                                SQLException.class,
                                dao::findAllById);
        }

        @Test
        void shouldRejectPersistedNonIntegerContentPositions()
                        throws SQLException {

                dao.insert(createBootcamp(1L));
                dao.insert(createBootcamp(2L));

                executeSql("""
                                INSERT INTO contents
                                    (bootcamp_id, id, position, kind,
                                     title, description,
                                     duration_hours, mentorship_date)
                                VALUES
                                    (1, 1, 0.5, 'COURSE',
                                     'Java Basics', 'Introduction',
                                     8, NULL),
                                    (2, 1, 'abc', 'MENTORSHIP',
                                     'Career Guidance', 'Career mentoring',
                                     NULL, '2027-01-20')
                                """);

                for (long bootcampId : List.of(1L, 2L)) {
                        SQLException failure = assertThrows(
                                        SQLException.class,
                                        () -> dao.findById(bootcampId));

                        assertTrue(failure.getMessage().contains(
                                        "Invalid persisted content position type"));

                        assertTrue(failure.getMessage().contains(
                                        "Bootcamp ID: " + bootcampId));

                        assertTrue(failure.getMessage().contains(
                                        "content ID: 1"));
                }

                assertThrows(
                                SQLException.class,
                                dao::findAllById);
        }

        @Test
        void shouldRejectContentAdditionWhenPersistedCoordinatesAreInvalid()
                        throws SQLException {

                for (long bootcampId : List.of(1L, 2L, 3L)) {
                        dao.insert(createBootcamp(bootcampId));
                }

                executeSql("""
                                INSERT INTO contents
                                    (bootcamp_id, id, position, kind,
                                     title, description,
                                     duration_hours, mentorship_date)
                                VALUES
                                    (1, 1.5, 0, 'COURSE',
                                     'Java Basics', 'Introduction',
                                     8, NULL),
                                    (2, 1, 0.5, 'COURSE',
                                     'Java Basics', 'Introduction',
                                     8, NULL),
                                    (3, 1, 'abc', 'COURSE',
                                     'Java Basics', 'Introduction',
                                     8, NULL)
                                """);

                for (long bootcampId : List.of(1L, 2L, 3L)) {
                        SQLException courseFailure = assertThrows(
                                        SQLException.class,
                                        () -> dao.addCourse(
                                                        bootcampId,
                                                        "Java OOP",
                                                        "Object-oriented programming",
                                                        12));

                        SQLException mentorshipFailure = assertThrows(
                                        SQLException.class,
                                        () -> dao.addMentorship(
                                                        bootcampId,
                                                        "Career Guidance",
                                                        "Career mentoring",
                                                        LocalDate.of(2027, 1, 20)));

                        String expectedMessage = bootcampId == 1L
                                        ? "Invalid persisted content ID type"
                                        : "Invalid persisted content position type";

                        for (SQLException failure : List.of(
                                        courseFailure, mentorshipFailure)) {

                                assertTrue(failure.getMessage().contains(
                                                expectedMessage));

                                assertTrue(failure.getMessage().contains(
                                                "Bootcamp ID: " + bootcampId));
                        }
                }

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT bootcamp_id,
                                                       id,
                                                       typeof(id) AS id_type,
                                                       position,
                                                       typeof(position) AS position_type,
                                                       kind,
                                                       title,
                                                       description,
                                                       duration_hours,
                                                       mentorship_date
                                                FROM contents
                                                ORDER BY bootcamp_id, position
                                                """)) {

                        List<String> expectedIds = List.of("1.5", "1", "1");
                        List<String> expectedIdTypes = List.of(
                                        "real", "integer", "integer");

                        List<String> expectedPositions = List.of(
                                        "0", "0.5", "abc");

                        List<String> expectedPositionTypes = List.of(
                                        "integer", "real", "text");

                        for (int index = 0; index < 3; index++) {
                                assertTrue(results.next());

                                assertEquals(
                                                index + 1L,
                                                results.getLong("bootcamp_id"));

                                assertEquals(
                                                expectedIds.get(index),
                                                results.getString("id"));

                                assertEquals(
                                                expectedIdTypes.get(index),
                                                results.getString("id_type"));

                                assertEquals(
                                                expectedPositions.get(index),
                                                results.getString("position"));

                                assertEquals(
                                                expectedPositionTypes.get(index),
                                                results.getString("position_type"));

                                assertEquals("COURSE", results.getString("kind"));
                                assertEquals("Java Basics", results.getString("title"));
                                assertEquals("Introduction", results.getString("description"));
                                assertEquals(8, results.getInt("duration_hours"));

                                results.getString("mentorship_date");
                                assertTrue(results.wasNull());
                        }

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldRejectInvalidPersistedBootcampDates()
                        throws SQLException {

                dao.insert(new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 3, 10)));

                dao.insert(new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 3, 10)));

                executeSql("""
                                UPDATE bootcamps
                                SET start_date = '2027-02-30'
                                WHERE id = 1
                                """);

                executeSql("""
                                UPDATE bootcamps
                                SET end_date = '2027-02-30'
                                WHERE id = 2
                                """);

                for (long bootcampId : List.of(1L, 2L)) {
                        SQLException failure = assertThrows(
                                        SQLException.class,
                                        () -> dao.findById(bootcampId));

                        assertTrue(failure.getMessage().contains(
                                        "Invalid persisted bootcamp data"));

                        assertTrue(failure.getMessage().contains(
                                        "Bootcamp ID: " + bootcampId));

                        assertInstanceOf(
                                        DateTimeParseException.class,
                                        failure.getCause());
                }

                assertThrows(
                                SQLException.class,
                                dao::findAllById);
        }

        @Test
        void shouldRejectInvalidPersistedBootcampText()
                        throws SQLException {

                dao.insert(createBootcamp(1L));
                dao.insert(createBootcamp(2L));

                executeSql("""
                                UPDATE bootcamps
                                SET name = char(9)
                                WHERE id = 1
                                """);

                executeSql("""
                                UPDATE bootcamps
                                SET description = char(9)
                                WHERE id = 2
                                """);

                for (long bootcampId : List.of(1L, 2L)) {
                        SQLException failure = assertThrows(
                                        SQLException.class,
                                        () -> dao.findById(bootcampId));

                        assertTrue(failure.getMessage().contains(
                                        "Invalid persisted bootcamp data"));

                        assertTrue(failure.getMessage().contains(
                                        "Bootcamp ID: " + bootcampId));

                        IllegalArgumentException cause = assertInstanceOf(
                                        IllegalArgumentException.class,
                                        failure.getCause());

                        String expectedMessage = bootcampId == 1L
                                        ? "Bootcamp name cannot be blank"
                                        : "Bootcamp description cannot be blank";

                        assertEquals(
                                        expectedMessage,
                                        cause.getMessage());
                }

                assertThrows(
                                SQLException.class,
                                dao::findAllById);
        }

        @Test
        void shouldRejectContentAdditionWhenPersistedBootcampIsInvalid()
                        throws SQLException {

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

                dao.insert(bootcamp);

                executeSql("""
                                UPDATE bootcamps
                                SET start_date = '2027-02-30'
                                WHERE id = 1
                                """);

                SQLException courseFailure = assertThrows(
                                SQLException.class,
                                () -> dao.addCourse(
                                                1L,
                                                "Java OOP",
                                                "Object-oriented programming",
                                                12));

                SQLException mentorshipFailure = assertThrows(
                                SQLException.class,
                                () -> dao.addMentorship(
                                                1L,
                                                "Career Guidance",
                                                "Career mentoring",
                                                LocalDate.of(2027, 3, 10)));

                for (SQLException failure : List.of(
                                courseFailure, mentorshipFailure)) {

                        assertTrue(failure.getMessage().contains(
                                        "Invalid persisted bootcamp data"));

                        assertTrue(failure.getMessage().contains(
                                        "Bootcamp ID: 1"));

                        assertInstanceOf(
                                        DateTimeParseException.class,
                                        failure.getCause());
                }

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT id, position, kind,
                                                       title, description,
                                                       duration_hours,
                                                       mentorship_date
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                ORDER BY position
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(1L, results.getLong("id"));
                        assertEquals(0L, results.getLong("position"));
                        assertEquals("COURSE", results.getString("kind"));
                        assertEquals("Java Basics", results.getString("title"));

                        assertEquals(
                                        "Introduction to Java",
                                        results.getString("description"));

                        assertEquals(
                                        8,
                                        results.getInt("duration_hours"));

                        results.getString("mentorship_date");
                        assertTrue(results.wasNull());

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldRejectPersistedMentorshipOutsideBootcampPeriod()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                dao.insert(bootcamp);

                dao.addMentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                bootcamp.getStartDate());

                List<LocalDate> invalidDates = List.of(
                                bootcamp.getStartDate().minusDays(1),
                                bootcamp.getEndDate().plusDays(1));

                String sql = """
                                UPDATE contents
                                SET mentorship_date = ?
                                WHERE bootcamp_id = 1 AND id = 1
                                """;

                try (Connection connection = factory.openConnection();
                                PreparedStatement statement = connection.prepareStatement(sql)) {

                        for (LocalDate invalidDate : invalidDates) {
                                statement.setString(1, invalidDate.toString());

                                assertEquals(1, statement.executeUpdate());

                                SQLException exception = assertThrows(
                                                SQLException.class,
                                                () -> dao.findById(1L));

                                assertTrue(exception.getMessage().contains(
                                                "Invalid persisted content data"));

                                assertTrue(exception.getMessage().contains(
                                                "Bootcamp ID: 1, content ID: 1"));

                                IllegalArgumentException cause = assertInstanceOf(
                                                IllegalArgumentException.class,
                                                exception.getCause());

                                assertEquals(
                                                "Mentorship date must be within the bootcamp period",
                                                cause.getMessage());

                                assertThrows(
                                                SQLException.class,
                                                dao::findAllById);
                        }
                }
        }

        @Test
        void shouldRejectContentAdditionWhenPersistedMentorshipIsOutsideBootcampPeriod()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                dao.insert(bootcamp);

                dao.addCourse(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                dao.addMentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                bootcamp.getStartDate());

                executeSql("""
                                UPDATE contents
                                SET mentorship_date = '1900-01-01'
                                WHERE bootcamp_id = 1 AND id = 2
                                """);

                SQLException courseFailure = assertThrows(
                                SQLException.class,
                                () -> dao.addCourse(
                                                1L,
                                                "Java OOP",
                                                "Object-oriented programming",
                                                12));

                SQLException mentorshipFailure = assertThrows(
                                SQLException.class,
                                () -> dao.addMentorship(
                                                1L,
                                                "Code Review",
                                                "Review exercises",
                                                bootcamp.getStartDate()));

                assertInstanceOf(
                                IllegalArgumentException.class,
                                courseFailure.getCause());

                assertInstanceOf(
                                IllegalArgumentException.class,
                                mentorshipFailure.getCause());

                assertEquals(List.of(0L, 1L), findPositions(1L));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT id, kind, mentorship_date
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                ORDER BY position
                                                """)) {

                        assertTrue(results.next());
                        assertEquals(1L, results.getLong("id"));
                        assertEquals("COURSE", results.getString("kind"));

                        assertTrue(results.next());
                        assertEquals(2L, results.getLong("id"));
                        assertEquals("MENTORSHIP", results.getString("kind"));
                        assertEquals(
                                        "1900-01-01",
                                        results.getString("mentorship_date"));

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldRejectMentorshipOutsideBootcampPeriodWithoutConsumingId()
                        throws SQLException {

                Bootcamp bootcamp = createBootcamp(1L);

                dao.insert(bootcamp);

                dao.addCourse(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8);

                List<LocalDate> invalidDates = List.of(
                                bootcamp.getStartDate().minusDays(1),
                                bootcamp.getEndDate().plusDays(1));

                for (LocalDate invalidDate : invalidDates) {
                        IllegalArgumentException exception = assertThrows(
                                        IllegalArgumentException.class,
                                        () -> dao.addMentorship(
                                                        1L,
                                                        "Career Guidance",
                                                        "Career mentoring",
                                                        invalidDate));

                        assertEquals(
                                        "Mentorship date must be within the bootcamp period",
                                        exception.getMessage());
                }

                Bootcamp restored = dao.findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(List.of(0L), findPositions(1L));

                Mentorship valid = dao.addMentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                bootcamp.getEndDate());

                assertEquals(2L, valid.getId());
                assertEquals(bootcamp.getEndDate(), valid.getDate());
                assertEquals(30, valid.calculateXp());

                assertEquals(List.of(0L, 1L), findPositions(1L));
        }

        private static Bootcamp createBootcamp(long id) {
                return new Bootcamp(
                                id,
                                "Java Developer",
                                "Java Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 3, 10));
        }

        private void executeSql(String sql) throws SQLException {
                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        statement.executeUpdate(sql);
                }
        }

        private List<Long> findPositions(long bootcampId)
                        throws SQLException {

                String sql = """
                                SELECT position
                                FROM contents
                                WHERE bootcamp_id = ?
                                ORDER BY position
                                """;

                List<Long> positions = new ArrayList<>();

                try (Connection connection = factory.openConnection();
                                PreparedStatement statement = connection.prepareStatement(sql)) {

                        statement.setLong(1, bootcampId);

                        try (ResultSet results = statement.executeQuery()) {
                                while (results.next()) {
                                        positions.add(results.getLong("position"));
                                }
                        }
                }

                return positions;
        }

        private void seedPersistedCourse(Object duration)
                        throws SQLException {

                String sql = """
                                INSERT INTO contents
                                    (bootcamp_id, id, position, kind,
                                     title, description,
                                     duration_hours, mentorship_date)
                                VALUES
                                    (1, 1, 0, 'COURSE',
                                     'Java Basics', 'Introduction to Java',
                                     ?, NULL)
                                """;

                try (Connection connection = factory.openConnection();
                                PreparedStatement statement = connection.prepareStatement(sql)) {

                        statement.setObject(1, duration);

                        assertEquals(1, statement.executeUpdate());
                }
        }

}
