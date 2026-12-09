package br.com.yuriserrano.bootcampmanager.persistence.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteSchemaMigrator;

class SqliteEnrollmentDaoTest {

        @TempDir
        Path tempDir;

        private SqliteConnectionFactory createFactory() {
                return new SqliteConnectionFactory(
                                tempDir.resolve("enrollments-test.db"));
        }

        private Bootcamp createBootcamp() {
                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Bootcamp",
                                "Java Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                bootcamp.addContent(new Course(
                                10L, "Java Basics", "Introduction", 8));

                return bootcamp;
        }

        private Developer createDeveloper() {
                return new Developer(
                                1L, "Ruth", "ruth@example.com");
        }

        private void persistDependencies(
                        SqliteConnectionFactory factory,
                        Developer developer,
                        Bootcamp bootcamp) throws SQLException {

                new SqliteDeveloperDao(factory).insert(developer);
                new SqliteBootcampDao(factory).insert(bootcamp);
        }

        private SqliteEnrollmentDao createPersistedEnrollmentDao() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                persistDependencies(factory, developer, bootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                dao.insert(new Enrollment(100L, developer, bootcamp));

                return dao;
        }

        @Test
        void shouldInsertEnrollmentAndLockCatalog() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                persistDependencies(factory, developer, bootcamp);

                Enrollment enrollment = new Enrollment(
                                100L, developer, bootcamp);

                assertFalse(bootcamp.isContentsLocked());

                new SqliteEnrollmentDao(factory).insert(enrollment);

                assertTrue(bootcamp.isContentsLocked());

                try (Connection connection = factory.openConnection();

                                PreparedStatement statement = connection.prepareStatement("""
                                                SELECT e.developer_id, e.bootcamp_id,
                                                       b.contents_locked
                                                FROM enrollments e
                                                JOIN bootcamps b ON b.id = e.bootcamp_id
                                                WHERE e.id = ?
                                                """)) {

                        statement.setLong(1, 100L);

                        try (ResultSet results = statement.executeQuery()) {
                                assertTrue(results.next());
                                assertEquals(1L, results.getLong("developer_id"));
                                assertEquals(1L, results.getLong("bootcamp_id"));
                                assertEquals(1, results.getInt("contents_locked"));
                                assertFalse(results.next());
                        }

                }
        }

        @Test
        void shouldRejectEnrollmentWhenDeveloperIsNotPersisted() throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                new SqliteBootcampDao(factory).insert(bootcamp);

                Enrollment enrollment = new Enrollment(
                                100L, developer, bootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                assertThrows(SQLException.class,
                                () -> dao.insert(enrollment));

                assertFalse(bootcamp.isContentsLocked());

                try (Connection connection = factory.openConnection();
                                PreparedStatement statement = connection.prepareStatement("""
                                                SELECT COUNT(*) FROM enrollments
                                                """);
                                ResultSet results = statement.executeQuery()) {

                        assertTrue(results.next());
                        assertEquals(0, results.getInt(1));
                }
        }

        @Test
        void shouldRejectDuplicateDeveloperEnrollment() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                persistDependencies(factory, developer, bootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                dao.insert(new Enrollment(
                                100L, developer, bootcamp));

                assertThrows(SQLException.class,
                                () -> dao.insert(new Enrollment(
                                                101L, developer, bootcamp)));
        }

        @Test
        void shouldRejectDuplicateEnrollmentIdWithoutLockingAnotherBootcamp()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp firstBootcamp = createBootcamp();

                persistDependencies(factory, developer, firstBootcamp);

                Bootcamp secondBootcamp = new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                secondBootcamp.addContent(new Course(
                                10L, "Spring Basics", "Introduction", 12));

                SqliteBootcampDao bootcampDao = new SqliteBootcampDao(factory);

                bootcampDao.insert(secondBootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                dao.insert(new Enrollment(
                                100L, developer, firstBootcamp));

                assertThrows(SQLException.class,
                                () -> dao.insert(new Enrollment(
                                                100L, developer, secondBootcamp)));

                Enrollment restored = dao.findById(100L)
                                .orElseThrow();

                assertEquals(firstBootcamp.getId(),
                                restored.getBootcamp().getId());

                assertTrue(restored.getBootcamp().isContentsLocked());

                assertFalse(secondBootcamp.isContentsLocked());

                Bootcamp restoredSecondBootcamp = bootcampDao
                                .findById(secondBootcamp.getId())
                                .orElseThrow();

                assertFalse(restoredSecondBootcamp.isContentsLocked());
                assertEquals(1, restoredSecondBootcamp.getContents().size());

                try (Connection connection = factory.openConnection();
                                PreparedStatement statement = connection.prepareStatement(
                                                "SELECT COUNT(*) FROM enrollments");
                                ResultSet results = statement.executeQuery()) {

                        assertTrue(results.next());
                        assertEquals(1, results.getInt(1));
                }
        }

        @Test
        void shouldRejectEnrollmentWithCompletedContents() throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                persistDependencies(factory, developer, bootcamp);

                Enrollment enrollment = new Enrollment(
                                100L, developer, bootcamp);

                enrollment.completeContent(10L);
                assertThrows(IllegalArgumentException.class,
                                () -> new SqliteEnrollmentDao(factory)
                                                .insert(enrollment));

                try (Connection connection = factory.openConnection();
                                PreparedStatement statement = connection.prepareStatement(
                                                "SELECT COUNT(*) FROM enrollments");
                                ResultSet results = statement.executeQuery()) {

                        assertTrue(results.next());
                        assertEquals(0, results.getInt(1));
                }
        }

        @Test
        void shouldRestoreEnrollmentAndRelatedEntities() throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                persistDependencies(factory, developer, bootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                dao.insert(new Enrollment(
                                100L, developer, bootcamp));

                SqliteEnrollmentDao reopenedDao = new SqliteEnrollmentDao(createFactory());

                Enrollment restored = reopenedDao.findById(100L)
                                .orElseThrow();

                assertEquals(100L, restored.getId());

                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals("Ruth", restored.getDeveloper().getName());
                assertEquals("ruth@example.com", restored.getDeveloper().getEmail());
                assertEquals(1L, restored.getBootcamp().getId());
                assertEquals("Java Bootcamp", restored.getBootcamp().getName());

                assertTrue(restored.getBootcamp().isContentsLocked());
                assertEquals(1, restored.getBootcamp().getContents().size());
                assertEquals(10L,
                                restored.getBootcamp().getContents().get(0).getId());

                assertTrue(restored.getCompletedContents().isEmpty());
        }

        @Test
        void shouldReturnEmptyWhenEnrollmentDoesNotExist() throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                assertTrue(dao.findById(999L).isEmpty());
        }

        @Test
        void shouldRestoreEnrollmentWithSavedProgress() throws Exception {

                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                dao.completeContent(100L, 10L);

                Enrollment restored = new SqliteEnrollmentDao(createFactory())
                                .findById(100L)
                                .orElseThrow();

                assertEquals(100L, restored.getId());

                assertEquals(1, restored.getCompletedContents().size());
                assertEquals(10L, restored.getCompletedContents().get(0).getId());

                assertTrue(restored.getPendingContents().isEmpty());
                assertEquals(80L, restored.getEarnedXp());

                assertTrue(restored.getBootcamp().isContentsLocked());
        }

        @Test
        void shouldPersistCompletedContent() throws Exception {
                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                dao.completeContent(100L, 10L);

                try (Connection connection = createFactory().openConnection();

                                PreparedStatement statement = connection.prepareStatement("""
                                                SELECT bootcamp_id, content_id
                                                FROM completed_contents
                                                WHERE enrollment_id = ?
                                                """)) {
                        statement.setLong(1, 100L);

                        try (ResultSet results = statement.executeQuery()) {
                                assertTrue(results.next());
                                assertEquals(1L, results.getLong("bootcamp_id"));
                                assertEquals(10L, results.getLong("content_id"));
                                assertFalse(results.next());
                        }
                }
        }

        @Test
        void shouldRejectDuplicateContentCompletion() throws Exception {
                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                dao.completeContent(100L, 10L);

                assertThrows(SQLException.class,
                                () -> dao.completeContent(100L, 10L));
        }

        @Test
        void shouldRejectContentFromAnotherBootcamp() throws Exception {
                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                Bootcamp otherBootcamp = new Bootcamp(
                                2L,
                                "Python Bootcamp",
                                "Python Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                otherBootcamp.addContent(new Course(
                                20L, "Python Basics", "Introduction", 8));

                new SqliteBootcampDao(createFactory()).insert(otherBootcamp);

                assertThrows(IllegalArgumentException.class,
                                () -> dao.completeContent(100L, 20L));
        }

        @Test
        void shouldRejectCompletionForUnknownEnrollmentOrContent() throws Exception {
                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                assertThrows(IllegalArgumentException.class,
                                () -> dao.completeContent(999L, 10L));

                assertThrows(IllegalArgumentException.class,
                                () -> dao.completeContent(100L, 999L));
        }

        @Test
        void shouldRestorePartialProgress() throws Exception {
                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                20L, "Advanced Java", "Advanced Topics", 10));

                persistDependencies(factory, developer, bootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                dao.insert(new Enrollment(100L, developer, bootcamp));
                dao.completeContent(100L, 10L);

                Enrollment restored = new SqliteEnrollmentDao(createFactory())
                                .findById(100L)
                                .orElseThrow();

                assertEquals(1, restored.getCompletedContents().size());
                assertEquals(10L, restored.getCompletedContents().get(0).getId());

                assertEquals(1, restored.getPendingContents().size());
                assertEquals(20L, restored.getPendingContents().get(0).getId());

                assertEquals(80L, restored.getEarnedXp());
        }

        @Test
        void shouldRestoreMultipleCompletedContents() throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                bootcamp.addContent(new Course(
                                20L, "Advanced Java", "Advanced Topics", 10));

                persistDependencies(factory, developer, bootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                dao.insert(new Enrollment(100L, developer, bootcamp));

                dao.completeContent(100L, 20L);
                dao.completeContent(100L, 10L);

                Enrollment restored = new SqliteEnrollmentDao(createFactory())
                                .findById(100L)
                                .orElseThrow();

                assertEquals(2, restored.getCompletedContents().size());

                assertEquals(10L,
                                restored.getCompletedContents().get(0).getId());

                assertEquals(20L,
                                restored.getCompletedContents().get(1).getId());

                assertTrue(restored.getPendingContents().isEmpty());
                assertEquals(180L, restored.getEarnedXp());
        }

        @Test
        void shouldHideUncommittedCompletionAndRollback() throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                persistDependencies(factory, developer, bootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);
                dao.insert(new Enrollment(100L, developer, bootcamp));

                try (Connection writer = factory.openConnection()) {
                        writer.setAutoCommit(false);

                        try {
                                String sql = """
                                                INSERT INTO completed_contents
                                                    (enrollment_id, bootcamp_id, content_id)
                                                VALUES (?, ?, ?)
                                                """;

                                try (PreparedStatement statement = writer.prepareStatement(sql)) {

                                        statement.setLong(1, 100L);
                                        statement.setLong(2, 1L);
                                        statement.setLong(3, 10L);

                                        assertEquals(1, statement.executeUpdate());
                                }

                                Enrollment otherConnectionView = new SqliteEnrollmentDao(createFactory())
                                                .findById(100L)
                                                .orElseThrow();

                                assertTrue(otherConnectionView.getCompletedContents().isEmpty());
                                assertEquals(0L, otherConnectionView.getEarnedXp());

                        } finally {
                                writer.rollback();
                        }
                }

                Enrollment afterRollback = new SqliteEnrollmentDao(createFactory())
                                .findById(100L)
                                .orElseThrow();

                assertTrue(afterRollback.getCompletedContents().isEmpty());
                assertEquals(1, afterRollback.getPendingContents().size());
                assertEquals(0L, afterRollback.getEarnedXp());
        }

        @Test
        void shouldRollbackDaoCompletionWhenTransactionFails() throws Exception {

                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                try (Connection connection = createFactory().openConnection()) {
                        connection.setAutoCommit(false);

                        try {
                                dao.completeContent(connection, 100L, 10L);

                                assertThrows(SQLException.class,
                                                () -> dao.completeContent(connection, 100L, 10L));
                        } finally {
                                connection.rollback();
                        }
                }

                Enrollment restored = new SqliteEnrollmentDao(createFactory())
                                .findById(100L)
                                .orElseThrow();

                assertTrue(restored.getCompletedContents().isEmpty());
                assertEquals(1, restored.getPendingContents().size());
                assertEquals(0L, restored.getEarnedXp());
        }

        @Test
        void shouldRestoreUncommittedEnrollmentUsingCallerConnection()
                        throws Exception {

                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                try (Connection connection = createFactory().openConnection()) {
                        connection.setAutoCommit(false);

                        try {
                                try (Statement statement = connection.createStatement()) {
                                        assertEquals(1, statement.executeUpdate("""
                                                        UPDATE developers
                                                        SET name = 'Transaction Only'
                                                        WHERE id = 1
                                                        """));

                                        assertEquals(1, statement.executeUpdate("""
                                                        UPDATE bootcamps
                                                        SET description = 'Transaction Description'
                                                        WHERE id = 1
                                                        """));
                                }

                                dao.completeContent(connection, 100L, 10L);

                                Enrollment transactionView = dao.findById(connection, 100L).orElseThrow();

                                assertEquals(
                                                "Transaction Only",
                                                transactionView.getDeveloper().getName());

                                assertEquals(
                                                "Transaction Description",
                                                transactionView.getBootcamp().getDescription());

                                assertEquals(1, transactionView.getCompletedContents().size());
                                assertTrue(transactionView.getPendingContents().isEmpty());
                                assertEquals(80L, transactionView.getEarnedXp());

                                assertFalse(connection.isClosed());
                                assertFalse(connection.getAutoCommit());

                                Enrollment otherConnectionView = dao.findById(100L).orElseThrow();

                                assertEquals(
                                                "Ruth",
                                                otherConnectionView.getDeveloper().getName());

                                assertEquals(
                                                "Java Training",
                                                otherConnectionView.getBootcamp().getDescription());

                                assertTrue(
                                                otherConnectionView.getCompletedContents().isEmpty());

                                assertEquals(0L, otherConnectionView.getEarnedXp());

                        } finally {
                                connection.rollback();
                        }
                }

                Enrollment afterRollback = dao.findById(100L).orElseThrow();

                assertEquals("Ruth", afterRollback.getDeveloper().getName());
                assertEquals("Java Training",
                                afterRollback.getBootcamp().getDescription());

                assertTrue(afterRollback.getCompletedContents().isEmpty());
                assertEquals(1, afterRollback.getPendingContents().size());
                assertEquals(0L, afterRollback.getEarnedXp());
        }

        @Test
        void shouldPreserveReadSnapshotAcrossConcurrentCommit()
                        throws Exception {

                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                SqliteConnectionFactory factory = createFactory();

                // Enable WAL only for this isolated test database.
                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery(
                                                "PRAGMA journal_mode = WAL")) {

                        assertTrue(results.next());
                        assertEquals("wal", results.getString(1));
                }

                try (Connection reader = factory.openReadTransaction()) {

                        try {
                                assertFalse(reader.getAutoCommit());

                                Enrollment initial = dao.findById(reader, 100L)
                                                .orElseThrow();

                                assertTrue(initial.getCompletedContents().isEmpty());
                                assertEquals(1, initial.getPendingContents().size());
                                assertEquals(0L, initial.getEarnedXp());

                                // Commit progress using a separate connection.
                                dao.completeContent(100L, 10L);

                                // The existing transaction retains its snapshot.
                                Enrollment sameSnapshot = dao.findById(reader, 100L)
                                                .orElseThrow();

                                assertEquals(100L, sameSnapshot.getId());
                                assertTrue(sameSnapshot.getCompletedContents().isEmpty());
                                assertEquals(1, sameSnapshot.getPendingContents().size());
                                assertEquals(0L, sameSnapshot.getEarnedXp());

                                // A new read transaction observes committed progress.
                                Enrollment freshSnapshot = dao.findById(100L)
                                                .orElseThrow();

                                assertEquals(100L, freshSnapshot.getId());
                                assertEquals(1, freshSnapshot.getCompletedContents().size());

                                assertEquals(
                                                10L,
                                                freshSnapshot.getCompletedContents()
                                                                .getFirst()
                                                                .getId());

                                assertTrue(freshSnapshot.getPendingContents().isEmpty());
                                assertEquals(80L, freshSnapshot.getEarnedXp());

                                assertFalse(reader.isClosed());
                                assertFalse(reader.getAutoCommit());

                        } finally {
                                reader.rollback();
                        }
                }

                Enrollment restored = dao.findById(100L)
                                .orElseThrow();

                assertEquals(1, restored.getCompletedContents().size());
                assertTrue(restored.getPendingContents().isEmpty());
                assertEquals(80L, restored.getEarnedXp());
        }

        @Test
        void shouldRollbackEnrollmentInsertWithoutLockingInMemoryCatalog()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();
                new SqliteSchemaMigrator(factory).migrate();

                Developer developer = createDeveloper();
                Bootcamp bootcamp = createBootcamp();

                persistDependencies(factory, developer, bootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);
                SqliteBootcampDao bootcampDao = new SqliteBootcampDao(factory);

                Enrollment enrollment = new Enrollment(
                                100L, developer, bootcamp);

                try (Connection connection = factory.openConnection()) {
                        connection.setAutoCommit(false);

                        try {
                                dao.insert(connection, enrollment);

                                // The database trigger locks the persisted catalog.
                                Bootcamp transactionView = bootcampDao
                                                .findById(connection, 1L)
                                                .orElseThrow();

                                assertTrue(transactionView.isContentsLocked());

                                // The in-memory catalog remains unchanged.
                                assertFalse(bootcamp.isContentsLocked());
                                assertFalse(connection.isClosed());

                        } finally {
                                connection.rollback();
                        }
                }

                assertTrue(dao.findById(100L).isEmpty());

                Bootcamp restored = bootcampDao.findById(1L)
                                .orElseThrow();

                assertFalse(restored.isContentsLocked());
                assertFalse(bootcamp.isContentsLocked());
        }
}
