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
import java.util.List;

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
        void shouldReturnEmptyUnmodifiableEnrollmentList()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();

                new SqliteSchemaMigrator(factory).migrate();

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                List<Enrollment> enrollments = dao.findAllById();

                assertTrue(enrollments.isEmpty());

                Enrollment enrollment = new Enrollment(
                                100L,
                                createDeveloper(),
                                createBootcamp());

                assertThrows(
                                UnsupportedOperationException.class,
                                () -> enrollments.add(enrollment));
        }

        @Test
        void shouldListEnrollmentsByAscendingIdWithIndependentProgress()
                        throws Exception {

                SqliteConnectionFactory factory = createFactory();

                new SqliteSchemaMigrator(factory).migrate();

                Developer firstDeveloper = createDeveloper();

                Developer secondDeveloper = new Developer(
                                2L, "Yuri", "yuri@example.com");

                Bootcamp firstBootcamp = createBootcamp();

                firstBootcamp.addContent(new Course(
                                20L, "Advanced Java", "Advanced Topics", 10));

                Bootcamp secondBootcamp = new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                secondBootcamp.addContent(new Course(
                                10L, "Spring Basics", "Introduction", 12));

                persistDependencies(
                                factory, firstDeveloper, firstBootcamp);

                persistDependencies(
                                factory, secondDeveloper, secondBootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                long largeId = (long) Integer.MAX_VALUE + 1L;

                // Insert enrollments in a different order from their IDs.
                dao.insert(new Enrollment(
                                300L, firstDeveloper, firstBootcamp));

                dao.insert(new Enrollment(
                                100L, secondDeveloper, firstBootcamp));

                dao.insert(new Enrollment(
                                largeId, firstDeveloper, secondBootcamp));

                dao.completeContent(300L, 10L);
                dao.completeContent(largeId, 10L);

                List<Enrollment> enrollments = new SqliteEnrollmentDao(createFactory())
                                .findAllById();

                assertEquals(
                                List.of(100L, 300L, largeId),
                                enrollments.stream()
                                                .map(Enrollment::getId)
                                                .toList());

                Enrollment withoutProgress = enrollments.get(0);
                Enrollment partialProgress = enrollments.get(1);
                Enrollment fullProgress = enrollments.get(2);

                assertEquals(2L, withoutProgress.getDeveloper().getId());
                assertEquals("Yuri", withoutProgress.getDeveloper().getName());
                assertEquals(1L, withoutProgress.getBootcamp().getId());

                assertTrue(withoutProgress.getCompletedContents().isEmpty());
                assertEquals(2, withoutProgress.getPendingContents().size());
                assertEquals(0L, withoutProgress.getEarnedXp());

                assertEquals(1L, partialProgress.getDeveloper().getId());
                assertEquals("Ruth", partialProgress.getDeveloper().getName());
                assertEquals(1L, partialProgress.getBootcamp().getId());

                assertEquals(1, partialProgress.getCompletedContents().size());

                assertEquals(
                                10L,
                                partialProgress.getCompletedContents()
                                                .getFirst()
                                                .getId());

                assertEquals(1, partialProgress.getPendingContents().size());

                assertEquals(
                                20L,
                                partialProgress.getPendingContents()
                                                .getFirst()
                                                .getId());

                assertEquals(80L, partialProgress.getEarnedXp());

                assertEquals(1L, fullProgress.getDeveloper().getId());
                assertEquals(2L, fullProgress.getBootcamp().getId());

                assertEquals(
                                "Spring Developer",
                                fullProgress.getBootcamp().getName());

                assertEquals(1, fullProgress.getCompletedContents().size());
                assertTrue(fullProgress.getPendingContents().isEmpty());
                assertEquals(120L, fullProgress.getEarnedXp());

                assertTrue(enrollments.stream()
                                .allMatch(enrollment -> enrollment.getBootcamp()
                                                .isContentsLocked()));

                assertThrows(
                                UnsupportedOperationException.class,
                                () -> enrollments.remove(0));

                assertThrows(
                                UnsupportedOperationException.class,
                                () -> enrollments.add(partialProgress));

                assertThrows(
                                UnsupportedOperationException.class,
                                () -> enrollments.set(0, partialProgress));

                assertThrows(
                                UnsupportedOperationException.class,
                                enrollments::clear);
        }

        @Test
        void shouldPreservePreviousEnrollmentSnapshots()
                        throws Exception {

                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                List<Enrollment> initialSnapshot = dao.findAllById();

                assertEquals(1, initialSnapshot.size());
                assertEquals(100L, initialSnapshot.getFirst().getId());
                assertEquals(0L, initialSnapshot.getFirst().getEarnedXp());

                SqliteConnectionFactory factory = createFactory();

                Developer secondDeveloper = new Developer(
                                2L, "Beatriz", "beatriz@example.com");

                new SqliteDeveloperDao(factory).insert(secondDeveloper);

                Bootcamp bootcamp = new SqliteBootcampDao(factory)
                                .findById(1L)
                                .orElseThrow();

                dao.insert(new Enrollment(
                                50L, secondDeveloper, bootcamp));

                dao.completeContent(100L, 10L);

                List<Enrollment> updatedSnapshot = dao.findAllById();

                assertEquals(
                                List.of(50L, 100L),
                                updatedSnapshot.stream()
                                                .map(Enrollment::getId)
                                                .toList());

                // The previously returned snapshot remains unchanged.
                assertEquals(1, initialSnapshot.size());
                assertEquals(100L, initialSnapshot.getFirst().getId());

                assertTrue(initialSnapshot.getFirst()
                                .getCompletedContents().isEmpty());

                assertEquals(1, initialSnapshot.getFirst()
                                .getPendingContents().size());

                assertEquals(0L, initialSnapshot.getFirst().getEarnedXp());

                Enrollment newEnrollment = updatedSnapshot.get(0);
                Enrollment updatedEnrollment = updatedSnapshot.get(1);

                assertEquals(2L, newEnrollment.getDeveloper().getId());
                assertEquals(0L, newEnrollment.getEarnedXp());

                assertEquals(1L, updatedEnrollment.getDeveloper().getId());
                assertEquals(1, updatedEnrollment.getCompletedContents().size());
                assertTrue(updatedEnrollment.getPendingContents().isEmpty());
                assertEquals(80L, updatedEnrollment.getEarnedXp());
        }

        @Test
        void shouldRejectListingWhenPersistedEnrollmentCannotBeRestored()
                        throws Exception {

                SqliteEnrollmentDao dao = createPersistedEnrollmentDao();

                SqliteConnectionFactory factory = createFactory();

                Developer secondDeveloper = new Developer(
                                2L, "Beatriz", "beatriz@example.com");

                new SqliteDeveloperDao(factory).insert(secondDeveloper);

                SqliteBootcampDao bootcampDao = new SqliteBootcampDao(factory);

                Bootcamp bootcamp = bootcampDao.findById(1L)
                                .orElseThrow();

                dao.insert(new Enrollment(
                                200L, secondDeveloper, bootcamp));

                Bootcamp emptyBootcamp = new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                LocalDate.of(2027, 1, 10),
                                LocalDate.of(2027, 2, 10));

                bootcampDao.insert(emptyBootcamp);

                // Simulate persisted data incompatible with domain invariants.
                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        assertEquals(1, statement.executeUpdate("""
                                        UPDATE enrollments
                                        SET bootcamp_id = 2
                                        WHERE id = 200
                                        """));
                }

                // The first enrollment remains valid.
                assertTrue(dao.findById(100L).isPresent());

                SQLException exception = assertThrows(
                                SQLException.class,
                                dao::findAllById);

                assertEquals(
                                "Cannot restore enrollment 200",
                                exception.getMessage());

                assertTrue(exception.getCause() instanceof IllegalArgumentException);

                // A failed listing must not modify persisted data.
                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT id, bootcamp_id
                                                FROM enrollments
                                                ORDER BY id
                                                """)) {

                        assertTrue(results.next());
                        assertEquals(100L, results.getLong("id"));
                        assertEquals(1L, results.getLong("bootcamp_id"));

                        assertTrue(results.next());
                        assertEquals(200L, results.getLong("id"));
                        assertEquals(2L, results.getLong("bootcamp_id"));

                        assertFalse(results.next());
                }

                assertTrue(dao.findById(100L).isPresent());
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
