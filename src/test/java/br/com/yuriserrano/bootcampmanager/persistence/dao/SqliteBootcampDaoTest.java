package br.com.yuriserrano.bootcampmanager.persistence.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;

class SqliteBootcampDaoTest {

        private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);

        private static final LocalDate END_DATE = LocalDate.of(2027, 2, 10);

        @TempDir
        Path tempDir;

        private SqliteConnectionFactory createFactory() {
                return new SqliteConnectionFactory(
                                tempDir.resolve("bootcamps-test.db"));
        }

        private Bootcamp createBootcamp() {
                return new Bootcamp(
                                1L,
                                "Java Bootcamp",
                                "Java Training",
                                START_DATE,
                                END_DATE);
        }

        @Test
        void shouldInsertBootcampAndContentsInOrder() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                20L, "Java Basics", "Introduction", 8));

                bootcamp.addContent(new Mentorship(
                                10L, "Career Guidance", "Career Mentorship",
                                LocalDate.of(2027, 1, 15)));

                new SqliteBootcampDao(factory).insert(bootcamp);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT id, position, kind,
                                                       duration_hours, mentorship_date
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                ORDER BY position
                                                """)) {
                        assertTrue(results.next());
                        assertEquals(20L, results.getLong("id"));
                        assertEquals(0, results.getInt("position"));
                        assertEquals("COURSE", results.getString("kind"));
                        assertEquals(8, results.getInt("duration_hours"));

                        assertTrue(results.next());
                        assertEquals(10L, results.getLong("id"));
                        assertEquals(1, results.getInt("position"));
                        assertEquals("MENTORSHIP", results.getString("kind"));
                        assertEquals("2027-01-15", results.getString("mentorship_date"));

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldRollBackContentWhenCommitFails() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();
                SqliteBootcampDao dao = new SqliteBootcampDao(factory);
                dao.insert(createBootcamp());
                dao.addCourse(1L, "Java Basics", "Introduction", 8);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {
                        statement.execute("""
                                        CREATE TABLE required_mentorships (
                                            id INTEGER REFERENCES bootcamps(id)
                                                DEFERRABLE INITIALLY DEFERRED
                                        )
                                        """);
                        statement.execute("""
                                        CREATE TRIGGER require_mentorship_bootcamp
                                        AFTER INSERT ON contents
                                        WHEN NEW.kind = 'MENTORSHIP'
                                        BEGIN
                                            INSERT INTO required_mentorships VALUES (999);
                                        END
                                        """);
                }

                SQLException failure = assertThrows(SQLException.class,
                                () -> dao.addMentorship(1L, "Career Guidance",
                                                "Career Mentorship", START_DATE));
                assertTrue(failure.getMessage().contains("FOREIGN KEY constraint failed"));
                assertEquals(0, failure.getSuppressed().length);

                Bootcamp restored = dao.findById(1L).orElseThrow();
                assertEquals(1, restored.getContents().size());
                assertEquals("Java Basics", restored.getContents().getFirst().getTitle());

                Course next = dao.addCourse(1L, "Advanced Java", "Practice", 12);
                assertEquals(2L, next.getId());
                assertEquals(2, dao.findById(1L).orElseThrow().getContents().size());
        }

        @Test
        void shouldReportFailedGeneratedInsertWhenReaderBlocksCommit() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();
                SqliteBootcampDao dao = new SqliteBootcampDao(factory);

                try (Connection reader = factory.openReadTransaction()) {
                        assertTrue(dao.findById(reader, 1L).isEmpty());

                        SQLException failure = assertThrows(SQLException.class,
                                        () -> dao.insertWithGeneratedId(
                                                        "Java Bootcamp", "Java Training",
                                                        START_DATE, END_DATE));
                        assertEquals(5, failure.getErrorCode() & 0xFF, "Expected SQLITE_BUSY");
                }

                assertTrue(dao.findAllById().isEmpty());
                Bootcamp retry = dao.insertWithGeneratedId(
                                "Java Bootcamp", "Java Training", START_DATE, END_DATE);
                assertEquals(retry.getId(), dao.findAllById().getFirst().getId());
        }

        @Test
        void shouldPersistLockedCatalog() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                new SqliteBootcampDao(factory).insert(bootcamp);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT contents_locked
                                                FROM bootcamps
                                                WHERE id = 1
                                                """)) {

                        assertTrue(results.next());
                        assertEquals(1, results.getInt("contents_locked"));
                }
        }

        @Test
        void shouldRollbackWhenContentInsertionFails() throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                // Simulate a database failure on the second content.
                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {
                        statement.executeUpdate("""
                                        CREATE TRIGGER reject_second_content_for_test
                                        BEFORE INSERT ON contents
                                        FOR EACH ROW
                                        WHEN NEW.id = 20
                                        BEGIN
                                            SELECT RAISE(
                                                ABORT, 'Simulated content insertion failure'
                                            );
                                        END
                                        """);
                }

                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                bootcamp.addContent(new Course(
                                20L, "Advanced Java", "Advanced Topics", 10));

                SqliteBootcampDao dao = new SqliteBootcampDao(factory);

                SQLException exception = assertThrows(
                                SQLException.class,
                                () -> dao.insert(bootcamp));

                assertTrue(exception.getMessage().contains("Simulated content insertion failure"));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {
                        try (ResultSet results = statement.executeQuery("""
                                        SELECT COUNT(*)
                                        FROM bootcamps
                                        WHERE id = 1
                                        """)) {
                                assertTrue(results.next());
                                assertEquals(0, results.getInt(1));
                        }

                        try (ResultSet results = statement.executeQuery("""
                                        SELECT COUNT(*)
                                        FROM contents
                                        WHERE bootcamp_id = 1
                                        """)) {

                                assertTrue(results.next());
                                assertEquals(0, results.getInt(1));
                        }
                }
        }

        @Test
        void shouldRestoreBootcampAndContentsInOrder() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                20L, "Java Basics", "Introduction", 8));

                bootcamp.addContent(new Mentorship(
                                10L, "Career Guidance", "Career Mentorship",
                                LocalDate.of(2027, 1, 15)));

                new SqliteBootcampDao(factory).insert(bootcamp);

                SqliteBootcampDao reopenedDao = new SqliteBootcampDao(createFactory());

                Bootcamp restored = reopenedDao.findById(1L).orElseThrow();

                assertEquals(1L, restored.getId());
                assertEquals("Java Bootcamp", restored.getName());
                assertEquals("Java Training", restored.getDescription());
                assertEquals(START_DATE, restored.getStartDate());
                assertEquals(END_DATE, restored.getEndDate());
                assertFalse(restored.isContentsLocked());

                assertEquals(2, restored.getContents().size());

                Course course = assertInstanceOf(
                                Course.class, restored.getContents().get(0));

                assertEquals(20L, course.getId());
                assertEquals("Java Basics", course.getTitle());
                assertEquals("Introduction", course.getDescription());
                assertEquals(8, course.getDurationHours());

                Mentorship mentorship = assertInstanceOf(
                                Mentorship.class, restored.getContents().get(1));

                assertEquals(10L, mentorship.getId());
                assertEquals("Career Guidance", mentorship.getTitle());
                assertEquals("Career Mentorship", mentorship.getDescription());
                assertEquals(LocalDate.of(2027, 1, 15), mentorship.getDate());
        }

        @Test
        void shouldRestoreLockedCatalog() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                bootcamp.lockContents();

                new SqliteBootcampDao(factory).insert(bootcamp);

                Bootcamp restored = new SqliteBootcampDao(createFactory())
                                .findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());

                assertThrows(IllegalStateException.class,
                                () -> restored.addContent(new Course(
                                                20L, "Advanced Java", "Advanced Topics", 10)));
        }

        @Test
        void shouldReturnEmptyWhenBootcampDoesNotExist() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                SqliteBootcampDao dao = new SqliteBootcampDao(factory);

                assertTrue(dao.findById(999L).isEmpty());
        }

        @Test
        void shouldRestoreBootcampWithoutContents() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Bootcamp bootcamp = createBootcamp();

                new SqliteBootcampDao(factory).insert(bootcamp);

                Bootcamp restored = new SqliteBootcampDao(createFactory())
                                .findById(1L)
                                .orElseThrow();

                assertEquals(1L, restored.getId());
                assertTrue(restored.getContents().isEmpty());
                assertFalse(restored.isContentsLocked());
        }

        @Test
        void shouldReadUncommittedBootcampUsingCallerConnection()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Bootcamp bootcamp = createBootcamp();
                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                SqliteBootcampDao dao = new SqliteBootcampDao(factory);
                dao.insert(bootcamp);

                try (Connection connection = factory.openConnection()) {
                        connection.setAutoCommit(false);

                        try {
                                try (Statement statement = connection.createStatement()) {
                                        assertEquals(1, statement.executeUpdate("""
                                                        UPDATE bootcamps
                                                        SET description = 'Uncommitted description'
                                                        WHERE id = 1
                                                        """));
                                }

                                Bootcamp transactionView = dao.findById(connection, 1L).orElseThrow();

                                assertEquals(
                                                "Uncommitted description",
                                                transactionView.getDescription());

                                assertEquals(1, transactionView.getContents().size());
                                assertEquals(
                                                10L,
                                                transactionView.getContents().get(0).getId());

                                assertFalse(connection.isClosed());
                                assertFalse(connection.getAutoCommit());

                                Bootcamp otherConnectionView = dao.findById(1L).orElseThrow();

                                assertEquals(
                                                "Java Training",
                                                otherConnectionView.getDescription());

                        } finally {
                                connection.rollback();
                        }
                }

                Bootcamp afterRollback = dao.findById(1L).orElseThrow();

                assertEquals("Java Training", afterRollback.getDescription());
                assertEquals(1, afterRollback.getContents().size());
                assertEquals(10L, afterRollback.getContents().get(0).getId());
        }

        @Test
        void shouldGenerateIdsAndRestoreBootcamps() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                SqliteBootcampDao dao = new SqliteBootcampDao(factory);

                Bootcamp first = dao.insertWithGeneratedId(
                                "  Java Bootcamp  ",
                                "  Java Training  ",
                                START_DATE,
                                END_DATE);

                Bootcamp second = dao.insertWithGeneratedId(
                                "Spring Boot",
                                "Backend Training",
                                START_DATE,
                                END_DATE);

                assertEquals(1L, first.getId());
                assertEquals(2L, second.getId());

                SqliteBootcampDao reopenedDao = new SqliteBootcampDao(createFactory());

                Bootcamp restored = reopenedDao
                                .findById(first.getId())
                                .orElseThrow();

                assertEquals("Java Bootcamp", restored.getName());
                assertEquals("Java Training", restored.getDescription());
                assertEquals(START_DATE, restored.getStartDate());
                assertEquals(END_DATE, restored.getEndDate());

                assertTrue(restored.getContents().isEmpty());
                assertFalse(restored.isContentsLocked());

                assertEquals(
                                "Spring Boot",
                                reopenedDao.findById(second.getId())
                                                .orElseThrow()
                                                .getName());
        }

        @Test
        void shouldContinueGeneratedIdsAfterReopeningDatabase()
                        throws Exception {

                SqliteConnectionFactory firstFactory = createFactory();
                new SqliteSchemaMigrator(firstFactory).migrate();

                SqliteBootcampDao firstDao = new SqliteBootcampDao(firstFactory);

                Bootcamp first = firstDao.insertWithGeneratedId(
                                "Java Bootcamp",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                SqliteConnectionFactory secondFactory = createFactory();

                SqliteBootcampDao secondDao = new SqliteBootcampDao(secondFactory);

                Bootcamp second = secondDao.insertWithGeneratedId(
                                "Spring Boot",
                                "Backend Training",
                                START_DATE,
                                END_DATE);

                assertEquals(1L, first.getId());
                assertEquals(2L, second.getId());

                assertEquals(
                                "Java Bootcamp",
                                secondDao.findById(first.getId())
                                                .orElseThrow()
                                                .getName());

                assertEquals(
                                "Spring Boot",
                                secondDao.findById(second.getId())
                                                .orElseThrow()
                                                .getName());
        }

        @Test
        void shouldReturnEmptyListWhenNoBootcampsExist()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                SqliteBootcampDao dao = new SqliteBootcampDao(factory);

                assertTrue(dao.findAllById().isEmpty());
        }

        @Test
        void shouldListBootcampsByIdAndRestoreTheirContents()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                SqliteBootcampDao dao = new SqliteBootcampDao(factory);

                Bootcamp second = new Bootcamp(
                                20L,
                                "Spring Boot",
                                "Backend Training",
                                START_DATE,
                                END_DATE);

                dao.insert(second);

                Bootcamp first = new Bootcamp(
                                3L,
                                "Java Developer",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                first.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                first.lockContents();

                dao.insert(first);

                SqliteBootcampDao reopenedDao = new SqliteBootcampDao(createFactory());

                List<Bootcamp> bootcamps = reopenedDao.findAllById();

                assertEquals(2, bootcamps.size());

                assertEquals(3L, bootcamps.get(0).getId());
                assertEquals(20L, bootcamps.get(1).getId());

                assertEquals(
                                "Java Developer",
                                bootcamps.get(0).getName());

                assertEquals(
                                "Spring Boot",
                                bootcamps.get(1).getName());

                assertTrue(bootcamps.get(0).isContentsLocked());

                assertEquals(1, bootcamps.get(0).getContents().size());

                Course restoredCourse = assertInstanceOf(
                                Course.class,
                                bootcamps.get(0).getContents().get(0));

                assertEquals("Java Basics", restoredCourse.getTitle());
                assertEquals(8, restoredCourse.getDurationHours());

                assertTrue(bootcamps.get(1).getContents().isEmpty());
                assertFalse(bootcamps.get(1).isContentsLocked());

                assertThrows(UnsupportedOperationException.class,
                                () -> bootcamps.clear());
        }

        @Test
        void shouldRejectInvalidDetailsBeforeInserting()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                SqliteBootcampDao dao = new SqliteBootcampDao(factory);

                assertThrows(IllegalArgumentException.class,
                                () -> dao.insertWithGeneratedId(
                                                null, "Training", START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> dao.insertWithGeneratedId(
                                                "   ", "Training", START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> dao.insertWithGeneratedId(
                                                "Java", null, START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> dao.insertWithGeneratedId(
                                                "Java", "   ", START_DATE, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> dao.insertWithGeneratedId(
                                                "Java", "Training", null, END_DATE));

                assertThrows(IllegalArgumentException.class,
                                () -> dao.insertWithGeneratedId(
                                                "Java", "Training", START_DATE, null));

                assertTrue(dao.findAllById().isEmpty());

                Bootcamp valid = dao.insertWithGeneratedId(
                                "Java",
                                "Training",
                                START_DATE,
                                END_DATE);

                assertEquals(1L, valid.getId());
        }

        @Test
        void shouldRejectReversedDateRangeWithoutPersistence()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                SqliteBootcampDao dao = new SqliteBootcampDao(factory);

                assertThrows(IllegalArgumentException.class,
                                () -> dao.insertWithGeneratedId(
                                                "Java Bootcamp",
                                                "Java Training",
                                                END_DATE,
                                                START_DATE));

                assertTrue(dao.findAllById().isEmpty());

                Bootcamp valid = dao.insertWithGeneratedId(
                                "Java Bootcamp",
                                "Java Training",
                                START_DATE,
                                END_DATE);

                assertEquals(1L, valid.getId());
        }
}
