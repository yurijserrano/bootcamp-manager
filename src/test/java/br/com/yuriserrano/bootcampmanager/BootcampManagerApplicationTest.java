package br.com.yuriserrano.bootcampmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.Optional;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.sql.Statement;
import java.util.List;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Content;
import br.com.yuriserrano.bootcampmanager.model.Course;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.model.Enrollment;
import br.com.yuriserrano.bootcampmanager.model.Mentorship;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteEnrollmentDao;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.repository.SqliteBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.service.SqliteEnrollmentService;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BootcampManagerApplicationTest {

        @TempDir
        Path tempDir;

        private static final Clock FIXED_CLOCK = Clock.fixed(
                        Instant.parse("2026-11-16T15:00:00Z"),
                        ZoneId.of("America/Sao_Paulo"));

        private final BootcampService bootcampService = new BootcampService(
                        FIXED_CLOCK,
                        new InMemoryBootcampRepository());

        @Test
        void shouldStartCliAndExitUsingInjectedStreams() {

                DeveloperLookup lookup = new DeveloperLookup() {
                        @Override
                        public Optional<Developer> findById(long id) {
                                return Optional.empty();
                        }

                        @Override
                        public List<Developer> findByName(String name) {
                                return List.of();
                        }
                };

                DeveloperRegistration registration = (name, email) -> {
                        throw new AssertionError("Unexpected developer registration");
                };

                StringWriter output = new StringWriter();

                BootcampManagerApplication.run(
                                new StringReader("0\n"),
                                output,
                                lookup,
                                registration,
                                bootcampService,
                                new UnusedEnrollmentService());

                String result = output.toString();

                assertTrue(result.contains("=== Bootcamp Manager ==="));
                assertTrue(result.contains("0 - Exit"));
                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldInitializeDatabaseAndCreateSchema() throws Exception {
                Path databasePath = tempDir.resolve("bootcamp-manager.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                assertTrue(Files.isRegularFile(databasePath));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery(
                                                "SELECT COUNT(*) FROM developers")) {

                        assertTrue(results.next());
                        assertEquals(0, results.getInt(1));
                }
        }

        @Test
        void shouldAllowRepeatedDatabaseInitialization() throws Exception {
                Path databasePath = tempDir.resolve("bootcamp-manager.db");

                BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT group_concat(version ORDER BY installed_rank)
                                                FROM flyway_schema_history
                                                WHERE success = 1 AND version IS NOT NULL
                                                """)) {

                        assertTrue(results.next());
                        assertEquals("1,2,3", results.getString(1));
                }
        }

        @Test
        void shouldStartWithConfiguredDatabasePath() {
                Path databasePath = tempDir.resolve("custom.db");
                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("0\n"),
                                output,
                                errors);

                assertEquals(0, exitCode);
                assertTrue(Files.isRegularFile(databasePath));
                assertTrue(output.toString().contains("Goodbye!"));
                assertTrue(errors.toString().isEmpty());
        }

        @Test
        void shouldNotStartCliWhenDatabaseInitializationFails()
                        throws Exception {

                Path regularFile = tempDir.resolve("not-a-directory");
                Files.writeString(regularFile, "test");

                Path databasePath = regularFile.resolve("database.db");

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("0\n"),
                                output,
                                errors);

                assertEquals(1, exitCode);
                assertTrue(errors.toString()
                                .contains("Failed to initialize database:"));
                assertFalse(output.toString()
                                .contains("=== Bootcamp Manager ==="));
        }

        @Test
        void shouldRejectUnexpectedArguments() {
                Path databasePath = tempDir.resolve("unused.db");
                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString(), "extra" },
                                new StringReader("0\n"),
                                output,
                                errors);

                assertEquals(2, exitCode);
                assertFalse(Files.exists(databasePath));
                assertTrue(errors.toString().contains("Usage:"));
                assertFalse(output.toString()
                                .contains("=== Bootcamp Manager ==="));
        }

        @Test
        void shouldRejectBlankDatabasePath() {
                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { "" },
                                new StringReader("0\n"),
                                output,
                                errors);

                assertEquals(2, exitCode);
                assertTrue(errors.toString().contains("Usage:"));
                assertFalse(output.toString()
                                .contains("=== Bootcamp Manager ==="));
        }

        @Test
        void shouldFindDeveloperFromInitializedDatabase() throws Exception {
                Path databasePath = tempDir.resolve("lookup.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                new SqliteDeveloperDao(factory).insert(
                                new Developer(29L, "Ruth", "ruth@example.com"));

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("1\n29\n0\n"),
                                output,
                                errors);

                assertEquals(0, exitCode);
                assertTrue(output.toString().contains("ID:     29"));
                assertTrue(output.toString().contains("Name:   Ruth"));
                assertTrue(output.toString().contains(
                                "Email:  ruth@example.com"));
                assertTrue(errors.toString().isEmpty());
        }

        @Test
        void shouldFindDevelopersByNameFromInitializedDatabase()
                        throws Exception {

                Path databasePath = tempDir.resolve("name-lookup.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);

                dao.insert(new Developer(1L, "João Silva", "joao@example.com"));
                dao.insert(new Developer(2L, "José Lima", "jose@example.com"));
                dao.insert(new Developer(3L, "Joana Costa", "joana@example.com"));

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("2\nJO\n0\n"),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(result.contains("3 developers found."));
                assertTrue(result.contains("Name:   Joana Costa"));
                assertTrue(result.contains("Name:   João Silva"));
                assertTrue(result.contains("Name:   José Lima"));

                assertTrue(result.indexOf("Name:   Joana Costa") < result.indexOf("Name:   João Silva"));
                assertTrue(result.indexOf("Name:   João Silva") < result.indexOf("Name:   José Lima"));

                assertTrue(result.contains("Goodbye!"));
                assertTrue(errors.toString().isEmpty());
        }

        @Test
        void shouldKeepCliAvailableWhenPersistedDeveloperIsInvalid() throws Exception {
                Path databasePath = tempDir.resolve("invalid-developer.db");
                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);
                SqliteDeveloperDao dao = new SqliteDeveloperDao(factory);
                dao.insert(new Developer(29L, "Ruth Almeida", "ruth@example.com"));
                dao.insert(new Developer(30L, "Ruth Santos", "ruth.santos@example.com"));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {
                        assertEquals(1, statement.executeUpdate(
                                        "UPDATE developers SET email = char(9) WHERE id = 30"));
                }

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();
                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("2\nRuth\n1\n30\n1\n29\n0\n"),
                                output,
                                errors);

                String result = output.toString();
                assertEquals(0, exitCode);
                assertTrue(result.contains("Unable to retrieve developers."));
                assertTrue(result.contains("Unable to retrieve developer."));
                assertFalse(result.contains("Invalid developer name."));
                assertFalse(result.contains("developers found."));
                assertFalse(result.contains("Ruth Santos"));
                assertTrue(result.contains("Name:   Ruth Almeida"));
                assertTrue(result.contains("Goodbye!"));
                assertTrue(errors.toString().isEmpty());
        }

        @Test
        void shouldRegisterAndFindDeveloperThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve("registration-cli.db");

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                "3\nJoão Silva\njoao@example.com\n"
                                                                + "2\nJOAO\n"
                                                                + "1\n1\n"
                                                                + "0\n"),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(result.contains("Developer registered successfully."));
                assertTrue(result.contains("ID:     1"));
                assertTrue(result.contains("1 developer found."));
                assertTrue(result.contains("Name:   João Silva"));
                assertTrue(result.contains("Goodbye!"));
                assertTrue(errors.toString().isEmpty());

                SqliteDeveloperDao dao = new SqliteDeveloperDao(
                                new SqliteConnectionFactory(databasePath));

                Developer persisted = dao.findById(1L).orElseThrow();

                assertEquals("João Silva", persisted.getName());
                assertEquals("joao@example.com", persisted.getEmail());
        }

        @Test
        void shouldContinueAfterRejectingDuplicateDeveloperEmails() {
                Path databasePath = tempDir.resolve("duplicate-email-cli.db");
                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();
                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("""
                                                3
                                                Beatriz Domingos
                                                beatriz@example.com
                                                3
                                                Beatriz Domingos
                                                beatriz@example.com
                                                3
                                                Ruth Santos
                                                BEATRIZ@EXAMPLE.COM
                                                3
                                                Beatriz Domingos
                                                beatriz.work@example.com
                                                2
                                                Beatriz
                                                2
                                                Ruth
                                                0
                                                """),
                                output,
                                errors);

                String result = output.toString();
                assertEquals(0, exitCode);
                assertEquals(2, result.lines()
                                .filter(line -> line.equals("Developer registered successfully.")).count());
                assertEquals(2, result.lines()
                                .filter(line -> line.endsWith("Developer email is already registered.")).count());
                assertTrue(result.contains("2 developers found."));
                assertTrue(result.contains("Email:  beatriz@example.com"));
                assertTrue(result.contains("Email:  beatriz.work@example.com"));
                assertTrue(result.contains("No developers found."));
                assertTrue(result.contains("Goodbye!"));
                assertFalse(result.contains("SQLITE_CONSTRAINT"));
                assertTrue(errors.toString().isEmpty());
        }

        @Test
        void shouldPreserveDevelopersAcrossApplicationRestarts()
                        throws Exception {

                Path databasePath = tempDir.resolve("persistent-cli.db");

                // First application execution: register two developers.
                StringWriter firstOutput = new StringWriter();
                StringWriter firstErrors = new StringWriter();

                int firstExitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                "3\nYuri Serrano\nyuri@example.com\n"
                                                                + "3\nBeatriz Domingos\nbeatriz@example.com\n"
                                                                + "0\n"),
                                firstOutput,
                                firstErrors);

                assertEquals(0, firstExitCode);
                assertTrue(firstErrors.toString().isEmpty());

                String firstResult = firstOutput.toString();

                assertTrue(firstResult.contains("ID:     1"));
                assertTrue(firstResult.contains("ID:     2"));
                assertTrue(firstResult.contains("Goodbye!"));

                // Second execution: retrieve existing developers and register another.
                StringWriter secondOutput = new StringWriter();
                StringWriter secondErrors = new StringWriter();

                int secondExitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                "1\n1\n"
                                                                + "1\n2\n"
                                                                + "2\nYURI\n"
                                                                + "3\nRuth Santos\nruth@example.com\n"
                                                                + "0\n"),
                                secondOutput,
                                secondErrors);

                assertEquals(0, secondExitCode);
                assertTrue(secondErrors.toString().isEmpty());

                String secondResult = secondOutput.toString();

                assertTrue(secondResult.contains("Name:   Yuri Serrano"));
                assertTrue(secondResult.contains("Name:   Beatriz Domingos"));
                assertTrue(secondResult.contains("1 developer found."));
                assertTrue(secondResult.contains("Name:   Ruth Santos"));
                assertTrue(secondResult.contains("ID:     3"));
                assertTrue(secondResult.contains("Goodbye!"));

                // Verify all three developers remain persisted.
                SqliteDeveloperDao dao = new SqliteDeveloperDao(
                                new SqliteConnectionFactory(databasePath));

                assertEquals("Yuri Serrano",
                                dao.findById(1L).orElseThrow().getName());

                assertEquals("Beatriz Domingos",
                                dao.findById(2L).orElseThrow().getName());

                assertEquals("Ruth Santos",
                                dao.findById(3L).orElseThrow().getName());
        }

        @Test
        void shouldScheduleAndListBootcampThroughCli() {
                Path databasePath = tempDir.resolve("bootcamp-scheduling-cli.db");

                LocalDate startDate = LocalDate.now().plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                "5\n"
                                                                + "4\nJava Developer\nJava Training\n"
                                                                + startDate + "\n"
                                                                + endDate + "\n"
                                                                + "5\n"
                                                                + "0\n"),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("No bootcamps found."));
                assertTrue(result.contains("Bootcamp scheduled successfully."));
                assertTrue(result.contains("1 bootcamp found."));
                assertTrue(result.contains("Goodbye!"));

                int emptyPosition = result.indexOf("No bootcamps found.");
                int scheduledPosition = result.indexOf("Bootcamp scheduled successfully.");
                int listedPosition = result.indexOf("1 bootcamp found.");

                assertTrue(emptyPosition < scheduledPosition);
                assertTrue(scheduledPosition < listedPosition);

                String listing = result.substring(listedPosition);

                assertTrue(listing.contains("Bootcamp #1"));
                assertTrue(listing.contains("ID:          1"));
                assertTrue(listing.contains("Name:        Java Developer"));
                assertTrue(listing.contains("Description: Java Training"));
                assertTrue(listing.contains("Start date:  " + startDate));
                assertTrue(listing.contains("End date:    " + endDate));

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(
                                                new SqliteConnectionFactory(databasePath)));

                assertEquals(1, repository.findAll().size());

                Bootcamp persisted = repository.findById(1L).orElseThrow();

                assertEquals("Java Developer", persisted.getName());
                assertEquals("Java Training", persisted.getDescription());
                assertEquals(startDate, persisted.getStartDate());
                assertEquals(endDate, persisted.getEndDate());
        }

        @Test
        void shouldPreserveBootcampsAcrossApplicationRestarts() {
                Path databasePath = tempDir.resolve("persistent-bootcamps-cli.db");

                LocalDate startDate = LocalDate.now().plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                // First application execution: schedule two bootcamps.
                StringWriter firstOutput = new StringWriter();
                StringWriter firstErrors = new StringWriter();

                int firstExitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                "4\nJava Developer\nJava Training\n"
                                                                + startDate + "\n"
                                                                + endDate + "\n"
                                                                + "4\nSpring Boot\nBackend Training\n"
                                                                + startDate + "\n"
                                                                + endDate + "\n"
                                                                + "0\n"),
                                firstOutput,
                                firstErrors);

                assertEquals(0, firstExitCode);
                assertTrue(firstErrors.toString().isEmpty());

                String firstResult = firstOutput.toString();

                assertTrue(firstResult.contains("Bootcamp scheduled successfully."));
                assertTrue(firstResult.contains("ID:          1"));
                assertTrue(firstResult.contains("ID:          2"));
                assertTrue(firstResult.contains("Goodbye!"));

                // Second execution: list existing bootcamps and schedule another.
                StringWriter secondOutput = new StringWriter();
                StringWriter secondErrors = new StringWriter();

                int secondExitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                "5\n"
                                                                + "4\nJava Advanced\nAdvanced Java Training\n"
                                                                + startDate + "\n"
                                                                + endDate + "\n"
                                                                + "5\n"
                                                                + "0\n"),
                                secondOutput,
                                secondErrors);

                assertEquals(0, secondExitCode);
                assertTrue(secondErrors.toString().isEmpty());

                String secondResult = secondOutput.toString();

                assertTrue(secondResult.contains("2 bootcamps found."));
                assertTrue(secondResult.contains("Bootcamp scheduled successfully."));
                assertTrue(secondResult.contains("3 bootcamps found."));
                assertTrue(secondResult.contains("Goodbye!"));

                int initialListingPosition = secondResult.indexOf("2 bootcamps found.");

                int scheduledPosition = secondResult.indexOf("Bootcamp scheduled successfully.");

                int finalListingPosition = secondResult.indexOf("3 bootcamps found.");

                assertTrue(initialListingPosition < scheduledPosition);
                assertTrue(scheduledPosition < finalListingPosition);

                String initialListing = secondResult.substring(
                                initialListingPosition,
                                scheduledPosition);

                assertTrue(initialListing.contains("ID:          1"));
                assertTrue(initialListing.contains("Name:        Java Developer"));
                assertTrue(initialListing.contains("ID:          2"));
                assertTrue(initialListing.contains("Name:        Spring Boot"));

                assertFalse(initialListing.contains("Name:        Java Advanced"));

                String finalListing = secondResult.substring(finalListingPosition);

                assertTrue(finalListing.contains("ID:          1"));
                assertTrue(finalListing.contains("ID:          2"));
                assertTrue(finalListing.contains("ID:          3"));

                assertTrue(finalListing.contains("Name:        Java Developer"));
                assertTrue(finalListing.contains("Name:        Spring Boot"));
                assertTrue(finalListing.contains("Name:        Java Advanced"));

                assertTrue(
                                finalListing.indexOf("ID:          1") < finalListing.indexOf("ID:          2"));

                assertTrue(
                                finalListing.indexOf("ID:          2") < finalListing.indexOf("ID:          3"));

                // Verify all three bootcamps remain persisted.
                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(
                                                new SqliteConnectionFactory(databasePath)));

                List<Bootcamp> persisted = repository.findAll();

                assertEquals(
                                List.of(1L, 2L, 3L),
                                persisted.stream()
                                                .map(Bootcamp::getId)
                                                .toList());

                assertEquals(
                                List.of("Java Developer", "Spring Boot", "Java Advanced"),
                                persisted.stream()
                                                .map(Bootcamp::getName)
                                                .toList());

                assertEquals(
                                List.of("Java Training", "Backend Training",
                                                "Advanced Java Training"),
                                persisted.stream()
                                                .map(Bootcamp::getDescription)
                                                .toList());

                for (Bootcamp bootcamp : persisted) {
                        assertEquals(startDate, bootcamp.getStartDate());
                        assertEquals(endDate, bootcamp.getEndDate());
                }
        }

        @Test
        void shouldFindBootcampFromInitializedDatabase() {
                Path databasePath = tempDir.resolve("bootcamp-lookup.db");

                LocalDate startDate = LocalDate.of(2027, 1, 3);
                LocalDate endDate = startDate.plusMonths(2);

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                repository.insert(new Bootcamp(
                                7L,
                                "Spring Boot",
                                "Backend Training",
                                startDate,
                                endDate));

                repository.insert(new Bootcamp(
                                42L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate));

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("6\n42\n0\n"),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("Bootcamp ID:"));
                assertTrue(result.contains("Bootcamp found."));
                assertTrue(result.contains("ID:          42"));
                assertTrue(result.contains("Name:        Java Developer"));
                assertTrue(result.contains("Description: Java Training"));
                assertTrue(result.contains("Start date:  " + startDate));
                assertTrue(result.contains("End date:    " + endDate));

                assertFalse(result.contains("Name:        Spring Boot"));
                assertFalse(result.contains("Bootcamp not found."));
                assertFalse(result.contains("Unable to retrieve bootcamp."));

                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldReportMissingBootcampFromInitializedDatabase() {
                Path databasePath = tempDir.resolve("missing-bootcamp.db");

                BootcampManagerApplication.initializeDatabase(databasePath);

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("6\n999\n0\n"),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("Bootcamp ID:"));
                assertTrue(result.contains("Bootcamp not found."));

                assertFalse(result.contains("Bootcamp found."));
                assertFalse(result.contains("Invalid bootcamp ID."));
                assertFalse(result.contains("Unable to retrieve bootcamp."));

                assertTrue(result.contains("Goodbye!"));
        }

        @Test
        void shouldPreserveCoursesAcrossApplicationRestarts() {
                Path databasePath = tempDir.resolve("persistent-courses-cli.db");

                LocalDate startDate = LocalDate.now().plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                // First execution: schedule two bootcamps and add a course.
                StringWriter firstOutput = new StringWriter();
                StringWriter firstErrors = new StringWriter();

                int firstExitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                "4\nJava Developer\nJava Training\n"
                                                                + startDate + "\n"
                                                                + endDate + "\n"
                                                                + "4\nSpring Boot\nBackend Training\n"
                                                                + startDate + "\n"
                                                                + endDate + "\n"
                                                                + "7\n1\nJava Basics\nIntroduction to Java\n8\n"
                                                                + "0\n"),
                                firstOutput,
                                firstErrors);

                assertEquals(0, firstExitCode);
                assertTrue(firstErrors.toString().isEmpty());

                String firstResult = firstOutput.toString();

                assertEquals(
                                2L,
                                firstResult.lines()
                                                .filter("Bootcamp scheduled successfully."::equals)
                                                .count());

                assertEquals(
                                1L,
                                firstResult.lines()
                                                .filter("Course added successfully."::equals)
                                                .count());

                assertTrue(firstResult.contains("Title:       Java Basics"));
                assertTrue(firstResult.contains("Description: Introduction to Java"));
                assertTrue(firstResult.contains("Duration:    8 hours"));
                assertTrue(firstResult.contains("XP:          80"));
                assertTrue(firstResult.contains("Goodbye!"));

                SqliteBootcampRepository firstRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(
                                                new SqliteConnectionFactory(databasePath)));

                Bootcamp firstBootcamp = firstRepository.findById(1L)
                                .orElseThrow();

                assertEquals(1, firstBootcamp.getContents().size());

                Course initialCourse = assertInstanceOf(
                                Course.class, firstBootcamp.getContents().get(0));

                assertEquals(1L, initialCourse.getId());
                assertEquals("Java Basics", initialCourse.getTitle());
                assertEquals("Introduction to Java", initialCourse.getDescription());
                assertEquals(8, initialCourse.getDurationHours());

                assertTrue(
                                firstRepository.findById(2L).orElseThrow()
                                                .getContents().isEmpty());

                // Second execution: append courses to the existing bootcamps.
                StringWriter secondOutput = new StringWriter();
                StringWriter secondErrors = new StringWriter();

                int secondExitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                """
                                                                7
                                                                1
                                                                Java OOP
                                                                Object-oriented programming
                                                                12
                                                                7
                                                                2
                                                                Spring Basics
                                                                Introduction to Spring
                                                                10
                                                                0
                                                                """),
                                secondOutput,
                                secondErrors);

                assertEquals(0, secondExitCode);
                assertTrue(secondErrors.toString().isEmpty());

                String secondResult = secondOutput.toString();

                assertEquals(
                                2L,
                                secondResult.lines()
                                                .filter("Course added successfully."::equals)
                                                .count());

                assertTrue(secondResult.contains("Title:       Java OOP"));
                assertTrue(secondResult.contains("Duration:    12 hours"));
                assertTrue(secondResult.contains("XP:          120"));

                assertTrue(secondResult.contains("Title:       Spring Basics"));
                assertTrue(secondResult.contains("Duration:    10 hours"));
                assertTrue(secondResult.contains("XP:          100"));

                assertTrue(secondResult.contains("Goodbye!"));

                // Verify the final persisted catalogs.
                SqliteBootcampRepository reopenedRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(
                                                new SqliteConnectionFactory(databasePath)));

                assertEquals(2, reopenedRepository.findAll().size());

                Bootcamp restoredJava = reopenedRepository.findById(1L)
                                .orElseThrow();

                Bootcamp restoredSpring = reopenedRepository.findById(2L)
                                .orElseThrow();

                assertEquals(
                                List.of(1L, 2L),
                                restoredJava.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of(1L),
                                restoredSpring.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Course javaBasics = assertInstanceOf(
                                Course.class, restoredJava.getContents().get(0));

                Course javaOop = assertInstanceOf(
                                Course.class, restoredJava.getContents().get(1));

                Course springBasics = assertInstanceOf(
                                Course.class, restoredSpring.getContents().get(0));

                assertEquals("Java Basics", javaBasics.getTitle());
                assertEquals("Introduction to Java", javaBasics.getDescription());
                assertEquals(8, javaBasics.getDurationHours());
                assertEquals(80, javaBasics.calculateXp());

                assertEquals("Java OOP", javaOop.getTitle());
                assertEquals("Object-oriented programming", javaOop.getDescription());
                assertEquals(12, javaOop.getDurationHours());
                assertEquals(120, javaOop.calculateXp());

                assertEquals("Spring Basics", springBasics.getTitle());
                assertEquals("Introduction to Spring", springBasics.getDescription());
                assertEquals(10, springBasics.getDurationHours());
                assertEquals(100, springBasics.calculateXp());

                assertFalse(restoredJava.isContentsLocked());
                assertFalse(restoredSpring.isContentsLocked());
        }

        @Test
        void shouldRejectInvalidCourseAdditionsWithoutChangingPersistedCatalog() {
                Path databasePath = tempDir.resolve("invalid-course-additions-cli.db");

                LocalDate startDate = LocalDate.of(2027, 1, 10);
                LocalDate endDate = startDate.plusMonths(2);

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                repository.insert(new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate));

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(
                                                """
                                                                7
                                                                999
                                                                7
                                                                1
                                                                Invalid Course
                                                                Invalid duration
                                                                214748365
                                                                7
                                                                1
                                                                Java OOP
                                                                Object-oriented programming
                                                                12
                                                                0
                                                                """),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Bootcamp not found."))
                                                .count());

                assertFalse(result.contains(
                                "Invalid bootcamp ID or course data."));

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Course duration exceeds the maximum supported hours"))
                                                .count());

                assertEquals(
                                1L,
                                result.lines()
                                                .filter("Course added successfully."::equals)
                                                .count());

                assertFalse(result.contains("Invalid option."));

                assertTrue(result.contains("Title:       Java OOP"));
                assertTrue(result.contains("Duration:    12 hours"));
                assertTrue(result.contains("XP:          120"));
                assertTrue(result.contains("Goodbye!"));

                SqliteBootcampRepository reopenedRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(
                                                new SqliteConnectionFactory(databasePath)));

                assertTrue(reopenedRepository.findById(999L).isEmpty());
                assertEquals(1, reopenedRepository.findAll().size());

                Bootcamp restored = reopenedRepository.findById(1L)
                                .orElseThrow();

                assertEquals(1, restored.getContents().size());

                Course persisted = assertInstanceOf(
                                Course.class, restored.getContents().get(0));

                assertEquals(1L, persisted.getId());
                assertEquals("Java OOP", persisted.getTitle());
                assertEquals("Object-oriented programming", persisted.getDescription());
                assertEquals(12, persisted.getDurationHours());
                assertEquals(120, persisted.calculateXp());
        }

        @Test
        void shouldRejectCourseAdditionToPersistedLockedCatalog() {
                Path databasePath = tempDir.resolve("locked-catalog-cli.db");

                LocalDate startDate = LocalDate.of(2027, 1, 10);
                LocalDate endDate = startDate.plusMonths(2);

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate);

                bootcamp.addContent(new Course(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("7\n1\n0\n"),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("Bootcamp catalog is locked."));

                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));
                assertFalse(result.contains("Invalid option."));

                assertFalse(result.contains(
                                "Course added successfully."));

                assertFalse(result.contains(
                                "Cannot add content after enrollment has started"));

                assertTrue(result.contains("Goodbye!"));

                SqliteBootcampRepository reopenedRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(
                                                new SqliteConnectionFactory(databasePath)));

                Bootcamp restored = reopenedRepository.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());

                Course existing = assertInstanceOf(
                                Course.class, restored.getContents().get(0));

                assertEquals(1L, existing.getId());
                assertEquals("Java Basics", existing.getTitle());
                assertEquals("Introduction to Java", existing.getDescription());
                assertEquals(8, existing.getDurationHours());
                assertEquals(80, existing.calculateXp());
        }

        @Test
        void shouldPersistMentorshipsAcrossApplicationRestarts()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "mentorship-registration-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);
                LocalDate endDate = LocalDate.of(2027, 3, 10);

                repository.insert(new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate));

                StringWriter firstOutput = new StringWriter();
                StringWriter firstErrors = new StringWriter();

                int firstExitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("""
                                                8
                                                1
                                                Career Guidance
                                                Career mentoring
                                                2027-02-30
                                                8
                                                1
                                                Career Guidance
                                                Career mentoring
                                                2027-01-09
                                                8
                                                1
                                                Career Guidance
                                                Career mentoring
                                                2027-03-11
                                                8
                                                1
                                                 Career Guidance
                                                 Career mentoring
                                                2027-01-10
                                                0
                                                """),
                                firstOutput,
                                firstErrors);

                String firstResult = firstOutput.toString();

                assertEquals(0, firstExitCode);
                assertTrue(firstErrors.toString().isEmpty());

                assertTrue(firstResult.contains(
                                "Invalid mentorship date."));

                assertEquals(
                                2L,
                                firstResult.lines()
                                                .filter(line -> line.endsWith(
                                                                "Mentorship date must be within the bootcamp period"))
                                                .count());

                assertEquals(
                                1L,
                                firstResult.lines()
                                                .filter("Mentorship added successfully."::equals)
                                                .count());

                assertTrue(firstResult.contains("ID:          1"));
                assertTrue(firstResult.contains("Title:       Career Guidance"));
                assertTrue(firstResult.contains("Description: Career mentoring"));
                assertTrue(firstResult.contains("Date:        2027-01-10"));
                assertTrue(firstResult.contains("XP:          30"));
                assertFalse(firstResult.contains("Invalid option."));
                assertTrue(firstResult.contains("Goodbye!"));

                Bootcamp firstRestored = repository.findById(1L)
                                .orElseThrow();

                assertEquals(1, firstRestored.getContents().size());

                Mentorship first = assertInstanceOf(
                                Mentorship.class,
                                firstRestored.getContents().get(0));

                assertEquals(1L, first.getId());
                assertEquals("Career Guidance", first.getTitle());
                assertEquals("Career mentoring", first.getDescription());
                assertEquals(startDate, first.getDate());
                assertEquals(30, first.calculateXp());

                StringWriter secondOutput = new StringWriter();
                StringWriter secondErrors = new StringWriter();

                int secondExitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("""
                                                7
                                                1
                                                Java Basics
                                                Introduction to Java
                                                8
                                                8
                                                1
                                                Code Review
                                                Review exercises
                                                2027-03-10
                                                0
                                                """),
                                secondOutput,
                                secondErrors);

                String secondResult = secondOutput.toString();

                assertEquals(0, secondExitCode);
                assertTrue(secondErrors.toString().isEmpty());

                assertTrue(secondResult.contains("Course added successfully."));
                assertTrue(secondResult.contains("ID:          2"));
                assertTrue(secondResult.contains("Duration:    8 hours"));
                assertTrue(secondResult.contains("XP:          80"));

                assertTrue(secondResult.contains("Mentorship added successfully."));
                assertTrue(secondResult.contains("ID:          3"));
                assertTrue(secondResult.contains("Title:       Code Review"));
                assertTrue(secondResult.contains("Date:        2027-03-10"));
                assertTrue(secondResult.contains("XP:          30"));

                assertFalse(secondResult.contains("Invalid option."));
                assertTrue(secondResult.contains("Goodbye!"));

                SqliteBootcampRepository reopenedRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(
                                                new SqliteConnectionFactory(databasePath)));

                Bootcamp restored = reopenedRepository.findById(1L)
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
                assertEquals(startDate, restoredFirst.getDate());
                assertEquals(30, restoredFirst.calculateXp());

                assertEquals("Java Basics", restoredCourse.getTitle());
                assertEquals("Introduction to Java", restoredCourse.getDescription());
                assertEquals(8, restoredCourse.getDurationHours());
                assertEquals(80, restoredCourse.calculateXp());

                assertEquals("Code Review", restoredSecond.getTitle());
                assertEquals("Review exercises", restoredSecond.getDescription());
                assertEquals(endDate, restoredSecond.getDate());
                assertEquals(30, restoredSecond.calculateXp());

                assertFalse(restored.isContentsLocked());
        }

        @Test
        void shouldDisplayPersistedMixedCatalogInInsertionOrder()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "mixed-catalog-lookup-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);
                LocalDate endDate = LocalDate.of(2027, 3, 10);

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate);

                bootcamp.addContent(new Mentorship(
                                30L,
                                "Career Guidance",
                                "Career mentoring",
                                endDate));

                bootcamp.addContent(new Course(
                                10L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.addContent(new Mentorship(
                                20L,
                                "Code Review",
                                "Review exercises",
                                startDate));

                repository.insert(bootcamp);

                Bootcamp anotherBootcamp = new Bootcamp(
                                2L,
                                "Spring Developer",
                                "Spring Training",
                                startDate,
                                endDate);

                anotherBootcamp.addContent(new Course(
                                10L,
                                "Spring Basics",
                                "Introduction to Spring",
                                12));

                repository.insert(anotherBootcamp);

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("6\n1\n0\n"),
                                output,
                                errors);

                String result = output.toString()
                                .replace("\r\n", "\n");

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("""
                                Bootcamp found.
                                  ID:          1
                                  Name:        Java Developer
                                  Description: Java Training
                                  Start date:  2027-01-10
                                  End date:    2027-03-10

                                === Content Catalog ===
                                  Status:       Unlocked
                                  Contents:     3
                                  Courses:      1
                                  Mentorships:  2
                                  Available XP: 140

                                Content #1 - Mentorship
                                  ID:          30
                                  Title:       Career Guidance
                                  Description: Career mentoring
                                  Date:        2027-03-10
                                  XP:          30

                                Content #2 - Course
                                  ID:          10
                                  Title:       Java Basics
                                  Description: Introduction to Java
                                  Duration:    8 hours
                                  XP:          80

                                Content #3 - Mentorship
                                  ID:          20
                                  Title:       Code Review
                                  Description: Review exercises
                                  Date:        2027-01-10
                                  XP:          30
                                """));

                assertFalse(result.contains("Spring Developer"));
                assertFalse(result.contains("Spring Basics"));
                assertFalse(result.contains("Content #4"));
                assertFalse(result.contains("No contents found."));
                assertFalse(result.contains("Unable to retrieve bootcamp."));
                assertTrue(result.contains("Goodbye!"));

                Bootcamp restored = repository.findById(1L)
                                .orElseThrow();

                assertEquals(
                                List.of(30L, 10L, 20L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(140L, restored.getTotalAvailableXp());
                assertFalse(restored.isContentsLocked());
        }

        @Test
        void shouldDisplayPersistedEmptyContentCatalog()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "empty-catalog-lookup-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);

                repository.insert(new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusMonths(2)));

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("6\n1\n0\n"),
                                output,
                                errors);

                String result = output.toString()
                                .replace("\r\n", "\n");

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("Bootcamp found."));
                assertTrue(result.contains("Name:        Java Developer"));

                assertTrue(result.contains("""
                                === Content Catalog ===
                                  Status:       Unlocked
                                  Contents:     0
                                  Courses:      0
                                  Mentorships:  0
                                  Available XP: 0

                                No contents found.
                                """));

                assertFalse(result.contains("Content #1"));
                assertFalse(result.contains("Bootcamp not found."));
                assertFalse(result.contains("Unable to retrieve bootcamp."));
                assertTrue(result.contains("Goodbye!"));

                Bootcamp restored = repository.findById(1L)
                                .orElseThrow();

                assertTrue(restored.getContents().isEmpty());
                assertFalse(restored.isContentsLocked());
                assertEquals(0L, restored.getTotalAvailableXp());
        }

        @Test
        void shouldDisplayPersistedLockedContentCatalog()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "locked-catalog-lookup-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusMonths(2));

                bootcamp.addContent(new Course(
                                1L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.addContent(new Mentorship(
                                2L,
                                "Career Guidance",
                                "Career mentoring",
                                startDate));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("6\n1\n0\n"),
                                output,
                                errors);

                String result = output.toString()
                                .replace("\r\n", "\n");

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("Bootcamp found."));

                assertTrue(result.contains("""
                                === Content Catalog ===
                                  Status:       Locked
                                  Contents:     2
                                  Courses:      1
                                  Mentorships:  1
                                  Available XP: 110

                                Content #1 - Course
                                  ID:          1
                                  Title:       Java Basics
                                  Description: Introduction to Java
                                  Duration:    8 hours
                                  XP:          80

                                Content #2 - Mentorship
                                  ID:          2
                                  Title:       Career Guidance
                                  Description: Career mentoring
                                  Date:        2027-01-10
                                  XP:          30
                                """));

                assertFalse(result.contains("Bootcamp catalog is locked."));
                assertFalse(result.contains("Unable to retrieve bootcamp."));
                assertFalse(result.contains("Content #3"));
                assertTrue(result.contains("Goodbye!"));

                Bootcamp restored = repository.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());

                assertEquals(
                                List.of(1L, 2L),
                                restored.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(110L, restored.getTotalAvailableXp());
        }

        @Test
        void shouldDisplayPersistedAvailableXpBeyondIntegerMaxValue()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "large-xp-catalog-lookup-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusMonths(2));

                int maximumDuration = Integer.MAX_VALUE / 10;

                bootcamp.addContent(new Course(
                                1L,
                                "Java Fundamentals",
                                "Java fundamentals training",
                                maximumDuration));

                bootcamp.addContent(new Course(
                                2L,
                                "Advanced Java",
                                "Advanced Java training",
                                maximumDuration));

                repository.insert(bootcamp);

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("6\n1\n0\n"),
                                output,
                                errors);

                String result = output.toString()
                                .replace("\r\n", "\n");

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("Bootcamp found."));

                assertTrue(result.contains("""
                                === Content Catalog ===
                                  Status:       Unlocked
                                  Contents:     2
                                  Courses:      2
                                  Mentorships:  0
                                  Available XP: 4294967280
                                """));

                long maximumXpOccurrences = result.lines()
                                .filter(line -> line.strip().equals(
                                                "XP:          2147483640"))
                                .count();

                assertEquals(2L, maximumXpOccurrences);
                assertFalse(result.contains("Available XP: -16"));
                assertFalse(result.contains("Unable to retrieve bootcamp."));
                assertTrue(result.contains("Goodbye!"));

                Bootcamp restored = repository.findById(1L)
                                .orElseThrow();

                assertEquals(2, restored.getContents().size());

                assertEquals(
                                4_294_967_280L,
                                restored.getTotalAvailableXp());
        }

        @Test
        void shouldRejectMentorshipAdditionToPersistedLockedCatalog()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "locked-mentorship-catalog-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusMonths(2));

                bootcamp.addContent(new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                startDate));

                bootcamp.lockContents();

                repository.insert(bootcamp);

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("8\n1\n0\n"),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("Bootcamp catalog is locked."));
                assertFalse(result.contains("Mentorship title:"));
                assertFalse(result.contains("Mentorship description:"));
                assertFalse(result.contains("Mentorship date (yyyy-MM-dd):"));
                assertFalse(result.contains("Mentorship added successfully."));
                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));

                SqliteBootcampRepository reopenedRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(
                                                new SqliteConnectionFactory(databasePath)));

                Bootcamp restored = reopenedRepository.findById(1L)
                                .orElseThrow();

                assertTrue(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());

                Mentorship existing = assertInstanceOf(
                                Mentorship.class,
                                restored.getContents().get(0));

                assertEquals(1L, existing.getId());
                assertEquals("Career Guidance", existing.getTitle());
                assertEquals("Career mentoring", existing.getDescription());
                assertEquals(startDate, existing.getDate());
                assertEquals(30, existing.calculateXp());
        }

        @Test
        void shouldHandleInvalidPersistedContentCoordinatesThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "invalid-content-coordinates-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);
                LocalDate endDate = LocalDate.of(2027, 3, 10);

                for (long bootcampId : List.of(1L, 2L, 3L, 4L)) {
                        repository.insert(new Bootcamp(
                                        bootcampId,
                                        "Java Developer",
                                        "Java Training",
                                        startDate,
                                        endDate));
                }

                Bootcamp validBootcamp = new Bootcamp(
                                5L,
                                "Spring Developer",
                                "Spring Training",
                                startDate,
                                endDate);

                validBootcamp.addContent(new Course(
                                1L,
                                "Spring Basics",
                                "Introduction to Spring",
                                12));

                repository.insert(validBootcamp);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        assertEquals(
                                        4,
                                        statement.executeUpdate("""
                                                        INSERT INTO contents
                                                            (bootcamp_id, id, position, kind,
                                                             title, description,
                                                             duration_hours, mentorship_date)
                                                        VALUES
                                                            (1, 1.5, 0, 'COURSE',
                                                             'Java Basics', 'Introduction',
                                                             8, NULL),
                                                            (2, 'abc', 0, 'COURSE',
                                                             'Java Basics', 'Introduction',
                                                             8, NULL),
                                                            (3, 1, 0.5, 'COURSE',
                                                             'Java Basics', 'Introduction',
                                                             8, NULL),
                                                            (4, 1, 'abc', 'COURSE',
                                                             'Java Basics', 'Introduction',
                                                             8, NULL)
                                                        """));
                }

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("""
                                                5
                                                6
                                                1
                                                7
                                                1
                                                8
                                                1
                                                6
                                                2
                                                7
                                                2
                                                8
                                                2
                                                6
                                                3
                                                7
                                                3
                                                8
                                                3
                                                6
                                                4
                                                7
                                                4
                                                8
                                                4
                                                6
                                                5
                                                0
                                                """),
                                output,
                                errors);

                String result = output.toString()
                                .replace("\r\n", "\n");

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains(
                                "Unable to retrieve bootcamps."));

                for (String message : List.of(
                                "Unable to retrieve bootcamp.",
                                "Unable to add course to bootcamp.",
                                "Unable to add mentorship to bootcamp.")) {

                        assertEquals(
                                        4L,
                                        result.lines()
                                                        .filter(line -> line.contains(message))
                                                        .count());
                }

                assertFalse(result.contains(
                                "Invalid persisted content ID type"));

                assertFalse(result.contains(
                                "Invalid persisted content position type"));

                assertFalse(result.contains("SQLException"));
                assertFalse(result.contains("IllegalStateException"));

                assertFalse(result.contains("Invalid bootcamp ID or course data."));
                assertFalse(result.contains("Invalid bootcamp ID or mentorship data."));

                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));

                assertFalse(result.contains("Mentorship title:"));
                assertFalse(result.contains("Mentorship description:"));
                assertFalse(result.contains("Mentorship date (yyyy-MM-dd):"));

                assertFalse(result.contains("Course added successfully."));
                assertFalse(result.contains("Mentorship added successfully."));
                assertFalse(result.contains("Java Basics"));
                assertFalse(result.contains("Invalid option."));

                assertTrue(result.contains("Bootcamp found."));
                assertTrue(result.contains("Spring Developer"));

                assertTrue(result.contains("""
                                === Content Catalog ===
                                  Status:       Unlocked
                                  Contents:     1
                                  Courses:      1
                                  Mentorships:  0
                                  Available XP: 120

                                Content #1 - Course
                                  ID:          1
                                  Title:       Spring Basics
                                  Description: Introduction to Spring
                                  Duration:    12 hours
                                  XP:          120
                                """));

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.contains(
                                                                "=== Content Catalog ==="))
                                                .count());

                assertTrue(result.contains("Goodbye!"));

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
                                                WHERE bootcamp_id IN (1, 2, 3, 4)
                                                ORDER BY bootcamp_id, position
                                                """)) {

                        List<String> expectedIds = List.of(
                                        "1.5", "abc", "1", "1");

                        List<String> expectedIdTypes = List.of(
                                        "real", "text", "integer", "integer");

                        List<String> expectedPositions = List.of(
                                        "0", "0", "0.5", "abc");

                        List<String> expectedPositionTypes = List.of(
                                        "integer", "integer", "real", "text");

                        for (int index = 0; index < 4; index++) {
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

                Bootcamp restored = repository.findById(5L)
                                .orElseThrow();

                assertEquals("Spring Developer", restored.getName());
                assertFalse(restored.isContentsLocked());
                assertEquals(1, restored.getContents().size());
                assertEquals(120L, restored.getTotalAvailableXp());

                Course existing = assertInstanceOf(
                                Course.class,
                                restored.getContents().get(0));

                assertEquals(1L, existing.getId());
                assertEquals("Spring Basics", existing.getTitle());
                assertEquals("Introduction to Spring", existing.getDescription());
                assertEquals(12, existing.getDurationHours());
        }

        @Test
        void shouldHandleInvalidPersistedBootcampDataThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "invalid-bootcamp-data-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);
                LocalDate endDate = LocalDate.of(2027, 3, 10);

                for (long bootcampId : List.of(1L, 2L)) {
                        Bootcamp bootcamp = new Bootcamp(
                                        bootcampId,
                                        "Java Developer",
                                        "Java Training",
                                        startDate,
                                        endDate);

                        bootcamp.addContent(new Course(
                                        1L,
                                        "Java Basics",
                                        "Introduction to Java",
                                        8));

                        repository.insert(bootcamp);
                }

                repository.insert(new Bootcamp(
                                3L,
                                "Spring Developer",
                                "Spring Training",
                                startDate,
                                endDate));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        assertEquals(
                                        1,
                                        statement.executeUpdate("""
                                                        UPDATE bootcamps
                                                        SET start_date = '2027-02-30'
                                                        WHERE id = 1
                                                        """));

                        assertEquals(
                                        1,
                                        statement.executeUpdate("""
                                                        UPDATE bootcamps
                                                        SET name = char(9)
                                                        WHERE id = 2
                                                        """));
                }

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("""
                                                5
                                                6
                                                1
                                                7
                                                1
                                                8
                                                1
                                                6
                                                2
                                                7
                                                2
                                                8
                                                2
                                                6
                                                3
                                                0
                                                """),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains(
                                "Unable to retrieve bootcamps."));

                for (String message : List.of(
                                "Unable to retrieve bootcamp.",
                                "Unable to add course to bootcamp.",
                                "Unable to add mentorship to bootcamp.")) {

                        assertEquals(
                                        2L,
                                        result.lines()
                                                        .filter(line -> line.contains(message))
                                                        .count());
                }

                assertFalse(result.contains("Invalid persisted bootcamp data"));
                assertFalse(result.contains("Bootcamp name cannot be blank"));
                assertFalse(result.contains("DateTimeParseException"));
                assertFalse(result.contains("IllegalArgumentException"));
                assertFalse(result.contains("2027-02-30"));

                assertFalse(result.contains("Invalid bootcamp ID or course data."));
                assertFalse(result.contains("Invalid bootcamp ID or mentorship data."));

                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));

                assertFalse(result.contains("Mentorship title:"));
                assertFalse(result.contains("Mentorship description:"));
                assertFalse(result.contains("Mentorship date (yyyy-MM-dd):"));

                assertFalse(result.contains("Course added successfully."));
                assertFalse(result.contains("Mentorship added successfully."));
                assertFalse(result.contains("Java Basics"));
                assertFalse(result.contains("Invalid option."));

                assertTrue(result.contains("Bootcamp found."));
                assertTrue(result.contains("Spring Developer"));
                assertTrue(result.contains("No contents found."));
                assertTrue(result.contains("Goodbye!"));

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.contains(
                                                                "=== Content Catalog ==="))
                                                .count());

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT b.id AS bootcamp_id,
                                                       b.name,
                                                       b.start_date,
                                                       b.end_date,
                                                       b.contents_locked,
                                                       c.id AS content_id,
                                                       c.position,
                                                       c.kind,
                                                       c.title,
                                                       c.description,
                                                       c.duration_hours,
                                                       c.mentorship_date
                                                FROM bootcamps b
                                                JOIN contents c
                                                    ON c.bootcamp_id = b.id
                                                WHERE b.id IN (1, 2)
                                                ORDER BY b.id, c.position
                                                """)) {

                        for (long bootcampId : List.of(1L, 2L)) {
                                assertTrue(results.next());

                                assertEquals(
                                                bootcampId,
                                                results.getLong("bootcamp_id"));

                                assertEquals(
                                                bootcampId == 1L
                                                                ? "Java Developer"
                                                                : "\t",
                                                results.getString("name"));

                                assertEquals(
                                                bootcampId == 1L
                                                                ? "2027-02-30"
                                                                : startDate.toString(),
                                                results.getString("start_date"));

                                assertEquals(
                                                endDate.toString(),
                                                results.getString("end_date"));

                                assertEquals(0, results.getInt("contents_locked"));
                                assertEquals(1L, results.getLong("content_id"));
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
                        }

                        assertFalse(results.next());
                }

                Bootcamp restored = repository.findById(3L)
                                .orElseThrow();

                assertEquals("Spring Developer", restored.getName());
                assertTrue(restored.getContents().isEmpty());
                assertFalse(restored.isContentsLocked());
                assertEquals(0L, restored.getTotalAvailableXp());
        }

        @Test
        void shouldHandlePersistedMentorshipOutsideBootcampPeriodThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "incompatible-mentorship-period-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusMonths(2));

                bootcamp.addContent(new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                startDate));

                repository.insert(bootcamp);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        assertEquals(
                                        1,
                                        statement.executeUpdate("""
                                                        UPDATE contents
                                                        SET mentorship_date = '2027-01-09'
                                                        WHERE bootcamp_id = 1 AND id = 1
                                                        """));
                }

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("""
                                                5
                                                6
                                                1
                                                7
                                                1
                                                8
                                                1
                                                0
                                                """),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains("Unable to retrieve bootcamps."));
                assertTrue(result.contains("Unable to retrieve bootcamp."));
                assertTrue(result.contains("Unable to add course to bootcamp."));
                assertTrue(result.contains("Unable to add mentorship to bootcamp."));

                assertFalse(result.contains("Invalid bootcamp ID or course data."));
                assertFalse(result.contains("Invalid bootcamp ID or mentorship data."));
                assertFalse(result.contains("Invalid persisted content data"));
                assertFalse(result.contains("Mentorship date must be within the bootcamp period"));
                assertFalse(result.contains("2027-01-09"));

                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));

                assertFalse(result.contains("Mentorship title:"));
                assertFalse(result.contains("Mentorship description:"));
                assertFalse(result.contains("Mentorship date (yyyy-MM-dd):"));

                assertFalse(result.contains("Course added successfully."));
                assertFalse(result.contains("Mentorship added successfully."));
                assertFalse(result.contains("Invalid option."));
                assertTrue(result.contains("Goodbye!"));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT id, position, kind, title,
                                                       description, duration_hours,
                                                       mentorship_date
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                ORDER BY position
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(1L, results.getLong("id"));
                        assertEquals(0L, results.getLong("position"));
                        assertEquals("MENTORSHIP", results.getString("kind"));
                        assertEquals("Career Guidance", results.getString("title"));
                        assertEquals("Career mentoring", results.getString("description"));
                        assertEquals("2027-01-09", results.getString("mentorship_date"));

                        results.getInt("duration_hours");
                        assertTrue(results.wasNull());

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldHandleInvalidPersistedMentorshipDateThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "invalid-mentorship-date-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);

                Bootcamp bootcamp = new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusMonths(2));

                bootcamp.addContent(new Mentorship(
                                1L,
                                "Career Guidance",
                                "Career mentoring",
                                LocalDate.of(2027, 1, 20)));

                repository.insert(bootcamp);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        assertEquals(
                                        1,
                                        statement.executeUpdate("""
                                                        UPDATE contents
                                                        SET mentorship_date = '2027-02-30'
                                                        WHERE bootcamp_id = 1
                                                          AND id = 1
                                                        """));
                }

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("""
                                                5
                                                6
                                                1
                                                7
                                                1
                                                0
                                                """),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains(
                                "Unable to retrieve bootcamps."));

                assertTrue(result.contains(
                                "Unable to retrieve bootcamp."));

                assertTrue(result.contains(
                                "Unable to add course to bootcamp."));

                assertFalse(result.contains(
                                "Invalid bootcamp ID or course data."));

                assertFalse(result.contains(
                                "Course added successfully."));

                assertFalse(result.contains(
                                "Invalid persisted mentorship data"));

                assertFalse(result.contains("2027-02-30"));

                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));
                assertFalse(result.contains("Invalid option."));

                assertTrue(result.contains("Goodbye!"));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT id, position, kind, title,
                                                       description, duration_hours,
                                                       mentorship_date
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                ORDER BY position
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(1L, results.getLong("id"));
                        assertEquals(0L, results.getLong("position"));

                        assertEquals(
                                        "MENTORSHIP",
                                        results.getString("kind"));

                        assertEquals(
                                        "Career Guidance",
                                        results.getString("title"));

                        assertEquals(
                                        "Career mentoring",
                                        results.getString("description"));

                        results.getInt("duration_hours");
                        assertTrue(results.wasNull());

                        assertEquals(
                                        "2027-02-30",
                                        results.getString("mentorship_date"));

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldHandleIncompatiblePersistedCourseDataThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve("incompatible-course-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                LocalDate startDate = LocalDate.of(2027, 1, 10);

                repository.insert(new Bootcamp(
                                1L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                startDate.plusMonths(2)));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        assertEquals(
                                        1,
                                        statement.executeUpdate("""
                                                        INSERT INTO contents
                                                            (bootcamp_id, id, position, kind,
                                                             title, description,
                                                             duration_hours, mentorship_date)
                                                        VALUES
                                                            (1, 1, 0, 'COURSE',
                                                             'Java Basics', 'Introduction',
                                                             4294967297, NULL)
                                                        """));
                }

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader("""
                                                5
                                                6
                                                1
                                                7
                                                1
                                                0
                                                """),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());

                assertTrue(result.contains(
                                "Unable to retrieve bootcamps."));

                assertTrue(result.contains(
                                "Unable to retrieve bootcamp."));

                assertTrue(result.contains(
                                "Unable to add course to bootcamp."));

                assertFalse(result.contains(
                                "Invalid bootcamp ID or course data."));

                assertFalse(result.contains(
                                "Course added successfully."));

                assertFalse(result.contains(
                                "Invalid persisted course data"));

                assertTrue(result.contains("Goodbye!"));

                assertFalse(result.contains("Course title:"));
                assertFalse(result.contains("Course description:"));
                assertFalse(result.contains("Duration in hours:"));
                assertFalse(result.contains("Invalid option."));

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT duration_hours
                                                FROM contents
                                                WHERE bootcamp_id = 1
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(
                                        4_294_967_297L,
                                        results.getLong("duration_hours"));

                        assertFalse(results.next());
                }
        }

        @Test
        void shouldPreserveEnrollmentAndLockedCatalogAcrossApplicationRestarts()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "persistent-enrollment-cli.db");

                LocalDate startDate = LocalDate.now().plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                // First execution: register, schedule, add content and enroll.
                String firstResult = runEnrollmentApplication(
                                databasePath,
                                "3\nBeatriz Domingos\nbeatriz@example.com\n"
                                                + "4\nJava Developer\nJava Training\n"
                                                + startDate + "\n"
                                                + endDate + "\n"
                                                + "7\n1\nJava Basics\nIntroduction to Java\n8\n"
                                                + "8\n1\nCareer Guidance\nCareer mentoring\n"
                                                + startDate + "\n"
                                                + "9\n1\n1\n"
                                                + "0\n");

                assertTrue(firstResult.contains(
                                "Developer registered successfully."));

                assertTrue(firstResult.contains(
                                "Bootcamp scheduled successfully."));

                assertTrue(firstResult.contains(
                                "Course added successfully."));

                assertTrue(firstResult.contains(
                                "Mentorship added successfully."));

                assertEquals(
                                1L,
                                firstResult.lines()
                                                .filter(line -> line.endsWith(
                                                                "Enrollment created successfully."))
                                                .count());

                assertTrue(firstResult.contains("Developer: Beatriz Domingos"));
                assertTrue(firstResult.contains("Bootcamp: Java Developer"));

                assertFalse(firstResult.contains("Invalid enrollment request."));
                assertFalse(firstResult.contains("Unable to create enrollment."));

                List<Long> generatedIds = firstResult.lines()
                                .filter(line -> line.startsWith("Enrollment ID: "))
                                .map(line -> Long.parseLong(
                                                line.substring("Enrollment ID: ".length())))
                                .toList();

                assertEquals(1, generatedIds.size());

                long enrollmentId = generatedIds.getFirst();

                assertTrue(enrollmentId > 0);

                assertEnrollmentRowCounts(databasePath, 1L);

                // Second execution: reject duplicate enrollment and catalog changes.
                String secondResult = runEnrollmentApplication(
                                databasePath,
                                """
                                                9
                                                1
                                                1
                                                7
                                                1
                                                8
                                                1
                                                6
                                                1
                                                0
                                                """);

                assertEquals(
                                1L,
                                secondResult.lines()
                                                .filter(line -> line.endsWith(
                                                                "Invalid enrollment request."))
                                                .count());

                assertEquals(
                                2L,
                                secondResult.lines()
                                                .filter(line -> line.endsWith(
                                                                "Bootcamp catalog is locked."))
                                                .count());

                assertFalse(secondResult.contains(
                                "Enrollment created successfully."));

                assertFalse(secondResult.contains("Enrollment ID:"));
                assertFalse(secondResult.contains("Unable to create enrollment."));

                assertFalse(secondResult.contains("Course title:"));
                assertFalse(secondResult.contains("Mentorship title:"));

                assertFalse(secondResult.contains("Course added successfully."));
                assertFalse(secondResult.contains("Mentorship added successfully."));

                assertTrue(secondResult.contains("Bootcamp found."));
                assertTrue(secondResult.contains("Status:       Locked"));
                assertTrue(secondResult.contains("Contents:     2"));
                assertTrue(secondResult.contains("Available XP: 110"));

                // Verify the enrollment and catalog using a new connection factory.
                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(databasePath);

                SqliteEnrollmentDao enrollmentDao = new SqliteEnrollmentDao(reopenedFactory);

                Enrollment restored = enrollmentDao.findById(enrollmentId)
                                .orElseThrow();

                assertEquals(enrollmentId, restored.getId());

                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals("Beatriz Domingos", restored.getDeveloper().getName());
                assertEquals("beatriz@example.com", restored.getDeveloper().getEmail());

                assertEquals(1L, restored.getBootcamp().getId());
                assertEquals("Java Developer", restored.getBootcamp().getName());
                assertEquals(startDate, restored.getBootcamp().getStartDate());
                assertEquals(endDate, restored.getBootcamp().getEndDate());

                SqliteBootcampRepository reopenedRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(reopenedFactory));

                Bootcamp restoredBootcamp = reopenedRepository.findById(1L)
                                .orElseThrow();

                assertTrue(restored.getBootcamp().isContentsLocked());
                assertTrue(restoredBootcamp.isContentsLocked());

                assertEquals(
                                List.of(1L, 2L),
                                restoredBootcamp.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                Course course = assertInstanceOf(
                                Course.class,
                                restoredBootcamp.getContents().get(0));

                Mentorship mentorship = assertInstanceOf(
                                Mentorship.class,
                                restoredBootcamp.getContents().get(1));

                assertEquals("Java Basics", course.getTitle());
                assertEquals("Introduction to Java", course.getDescription());
                assertEquals(8, course.getDurationHours());
                assertEquals(80, course.calculateXp());

                assertEquals("Career Guidance", mentorship.getTitle());
                assertEquals("Career mentoring", mentorship.getDescription());
                assertEquals(startDate, mentorship.getDate());
                assertEquals(30, mentorship.calculateXp());

                assertEquals(110L, restoredBootcamp.getTotalAvailableXp());

                assertEnrollmentRowCounts(databasePath, 1L);
        }

        @Test
        void shouldRejectInvalidEnrollmentsWithoutChangingPersistedCatalogs()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "invalid-enrollments-cli.db");

                LocalDate today = LocalDate.now();

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

                developerDao.insert(new Developer(
                                29L,
                                "Ruth Santos",
                                "ruth@example.com"));

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                Bootcamp availableBootcamp = new Bootcamp(
                                7L,
                                "Java Developer",
                                "Java Training",
                                today.plusDays(30),
                                today.plusDays(90));

                availableBootcamp.addContent(new Course(
                                10L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                Bootcamp emptyBootcamp = new Bootcamp(
                                8L,
                                "Spring Developer",
                                "Spring Training",
                                today.plusDays(30),
                                today.plusDays(90));

                Bootcamp endedBootcamp = new Bootcamp(
                                9L,
                                "Advanced Java",
                                "Advanced Java Training",
                                today.minusDays(90),
                                today.minusDays(30));

                endedBootcamp.addContent(new Course(
                                20L,
                                "Java Advanced",
                                "Advanced Java concepts",
                                12));

                repository.insert(availableBootcamp);
                repository.insert(emptyBootcamp);
                repository.insert(endedBootcamp);

                assertEnrollmentRowCounts(databasePath, 0L);

                String result = runEnrollmentApplication(
                                databasePath,
                                """
                                                9
                                                999
                                                7
                                                9
                                                29
                                                999
                                                9
                                                29
                                                8
                                                9
                                                29
                                                9
                                                0
                                                """);

                assertEquals(
                                4L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Invalid enrollment request."))
                                                .count());

                assertFalse(result.contains("Enrollment created successfully."));
                assertFalse(result.contains("Enrollment ID:"));
                assertFalse(result.contains("Unable to create enrollment."));

                assertFalse(result.contains("Developer not found:"));
                assertFalse(result.contains("Bootcamp not found:"));
                assertFalse(result.contains("SQLException"));
                assertFalse(result.contains("IllegalArgumentException"));

                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(databasePath);

                SqliteBootcampRepository reopenedRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(reopenedFactory));

                assertEquals(3, reopenedRepository.findAll().size());

                Bootcamp restoredAvailable = reopenedRepository.findById(7L)
                                .orElseThrow();

                Bootcamp restoredEmpty = reopenedRepository.findById(8L)
                                .orElseThrow();

                Bootcamp restoredEnded = reopenedRepository.findById(9L)
                                .orElseThrow();

                assertFalse(restoredAvailable.isContentsLocked());
                assertFalse(restoredEmpty.isContentsLocked());
                assertFalse(restoredEnded.isContentsLocked());

                assertEquals(
                                List.of(10L),
                                restoredAvailable.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertTrue(restoredEmpty.getContents().isEmpty());

                assertEquals(
                                List.of(20L),
                                restoredEnded.getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(80L, restoredAvailable.getTotalAvailableXp());
                assertEquals(0L, restoredEmpty.getTotalAvailableXp());
                assertEquals(120L, restoredEnded.getTotalAvailableXp());

                assertTrue(reopenedRepository.findById(999L).isEmpty());

                SqliteDeveloperDao reopenedDeveloperDao = new SqliteDeveloperDao(reopenedFactory);

                Developer restoredDeveloper = reopenedDeveloperDao.findById(29L)
                                .orElseThrow();

                assertEquals("Ruth Santos", restoredDeveloper.getName());
                assertEquals("ruth@example.com", restoredDeveloper.getEmail());

                assertTrue(reopenedDeveloperDao.findById(999L).isEmpty());

                assertEnrollmentRowCounts(databasePath, 0L);
        }

        @Test
        void shouldDisplayPersistedEnrollmentWithPartialProgressThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "persisted-enrollment-lookup-cli.db");

                Enrollment enrollment = createPersistedEnrollmentForLookup(
                                databasePath);

                long enrollmentId = enrollment.getId();

                assertTrue(enrollmentId > 0);

                SqliteConnectionFactory factory = new SqliteConnectionFactory(
                                databasePath);

                SqliteEnrollmentService enrollmentService = new SqliteEnrollmentService(
                                factory,
                                Clock.systemDefaultZone());

                enrollmentService.completeContent(enrollmentId, 10L);

                assertEnrollmentRowCounts(databasePath, 1L, 1L);

                String result = runEnrollmentApplication(
                                databasePath,
                                "10\n" + enrollmentId + "\n0\n");

                String normalizedResult = result.replace("\r\n", "\n");

                assertTrue(normalizedResult.contains("""
                                Enrollment found.
                                Enrollment ID: %d
                                Developer: Ruth Santos
                                Bootcamp: Java Developer
                                Completed contents: 1
                                Pending contents: 2
                                Earned XP: 80
                                Total available XP: 230

                                Completed contents:
                                  10 - Java Basics (80 XP)

                                Pending contents:
                                  20 - Career Guidance (30 XP)
                                  30 - Advanced Java (120 XP)
                                """.formatted(enrollmentId)));

                assertFalse(result.contains("Enrollment not found."));
                assertFalse(result.contains("Invalid enrollment ID."));
                assertFalse(result.contains("Unable to retrieve enrollment."));

                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(
                                databasePath);

                SqliteEnrollmentDao reopenedDao = new SqliteEnrollmentDao(
                                reopenedFactory);

                Enrollment restored = reopenedDao.findById(enrollmentId)
                                .orElseThrow();

                assertEquals(enrollmentId, restored.getId());

                assertEquals(29L, restored.getDeveloper().getId());
                assertEquals("Ruth Santos", restored.getDeveloper().getName());

                assertEquals(7L, restored.getBootcamp().getId());
                assertEquals("Java Developer", restored.getBootcamp().getName());

                assertTrue(restored.getBootcamp().isContentsLocked());

                assertEquals(
                                List.of(10L),
                                restored.getCompletedContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of(20L, 30L),
                                restored.getPendingContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(80L, restored.getEarnedXp());
                assertEquals(230L, restored.getBootcamp().getTotalAvailableXp());

                assertEnrollmentRowCounts(databasePath, 1L, 1L);
        }

        @Test
        void shouldReportMissingPersistedEnrollmentThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "missing-enrollment-lookup-cli.db");

                Enrollment enrollment = createPersistedEnrollmentForLookup(
                                databasePath);

                long enrollmentId = enrollment.getId();
                long missingEnrollmentId = Long.MAX_VALUE;

                assertTrue(enrollmentId > 0);
                assertTrue(enrollmentId != missingEnrollmentId);

                assertEnrollmentRowCounts(databasePath, 1L, 0L);

                String result = runEnrollmentApplication(
                                databasePath,
                                "10\n" + missingEnrollmentId + "\n"
                                                + "10\n" + enrollmentId + "\n"
                                                + "0\n");

                int missingIndex = result.indexOf(
                                "Enrollment not found.");

                int foundIndex = result.indexOf(
                                "Enrollment found.");

                int exitIndex = result.indexOf("Goodbye!");

                assertTrue(missingIndex >= 0);
                assertTrue(foundIndex > missingIndex);
                assertTrue(exitIndex > foundIndex);

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Enrollment not found."))
                                                .count());

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Enrollment found."))
                                                .count());

                assertTrue(result.replace("\r\n", "\n").contains("""
                                Enrollment found.
                                Enrollment ID: %d
                                Developer: Ruth Santos
                                Bootcamp: Java Developer
                                Completed contents: 0
                                Pending contents: 3
                                Earned XP: 0
                                Total available XP: 230
                                """.formatted(enrollmentId)));

                assertFalse(result.contains("Invalid enrollment ID."));
                assertFalse(result.contains("Unable to retrieve enrollment."));

                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(
                                databasePath);

                SqliteEnrollmentDao reopenedDao = new SqliteEnrollmentDao(
                                reopenedFactory);

                assertTrue(reopenedDao.findById(missingEnrollmentId).isEmpty());

                Enrollment restored = reopenedDao.findById(enrollmentId)
                                .orElseThrow();

                assertTrue(restored.getBootcamp().isContentsLocked());
                assertTrue(restored.getCompletedContents().isEmpty());

                assertEquals(
                                List.of(10L, 20L, 30L),
                                restored.getPendingContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(0L, restored.getEarnedXp());
                assertEquals(230L, restored.getBootcamp().getTotalAvailableXp());

                assertEnrollmentRowCounts(databasePath, 1L, 0L);
        }

        @Test
        void shouldHandlePersistedEnrollmentLookupFailureThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "invalid-enrollment-lookup-cli.db");

                Enrollment enrollment = createPersistedEnrollmentForLookup(
                                databasePath);

                long enrollmentId = enrollment.getId();
                long missingEnrollmentId = Long.MAX_VALUE;

                assertTrue(enrollmentId > 0);
                assertTrue(enrollmentId != missingEnrollmentId);

                assertEnrollmentRowCounts(databasePath, 1L, 0L);

                SqliteConnectionFactory factory = new SqliteConnectionFactory(
                                databasePath);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        assertEquals(
                                        1,
                                        statement.executeUpdate("""
                                                        UPDATE bootcamps
                                                        SET start_date = '2027-02-30'
                                                        WHERE id = 7
                                                        """));
                }

                String result = runEnrollmentApplication(
                                databasePath,
                                "10\n" + enrollmentId + "\n"
                                                + "10\n" + missingEnrollmentId + "\n"
                                                + "0\n");

                int failureIndex = result.indexOf(
                                "Unable to retrieve enrollment.");

                int missingIndex = result.indexOf(
                                "Enrollment not found.");

                int exitIndex = result.indexOf("Goodbye!");

                assertTrue(failureIndex >= 0);
                assertTrue(missingIndex > failureIndex);
                assertTrue(exitIndex > missingIndex);

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Unable to retrieve enrollment."))
                                                .count());

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Enrollment not found."))
                                                .count());

                assertFalse(result.contains("Enrollment found."));
                assertFalse(result.contains("Invalid enrollment ID."));

                assertFalse(result.contains("Completed contents:"));
                assertFalse(result.contains("Pending contents:"));
                assertFalse(result.contains("Earned XP:"));
                assertFalse(result.contains("Total available XP:"));

                assertFalse(result.contains("Invalid persisted bootcamp data"));
                assertFalse(result.contains("DateTimeParseException"));
                assertFalse(result.contains("IllegalArgumentException"));
                assertFalse(result.contains("IllegalStateException"));
                assertFalse(result.contains("SQLException"));
                assertFalse(result.contains("2027-02-30"));

                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(
                                databasePath);

                try (Connection connection = reopenedFactory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT e.id AS enrollment_id,
                                                       e.developer_id,
                                                       e.bootcamp_id,
                                                       b.start_date,
                                                       b.contents_locked
                                                FROM enrollments e
                                                JOIN bootcamps b
                                                    ON b.id = e.bootcamp_id
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(
                                        enrollmentId,
                                        results.getLong("enrollment_id"));

                        assertEquals(29L, results.getLong("developer_id"));
                        assertEquals(7L, results.getLong("bootcamp_id"));

                        assertEquals(
                                        "2027-02-30",
                                        results.getString("start_date"));

                        assertEquals(1, results.getInt("contents_locked"));

                        assertFalse(results.next());
                }

                assertEnrollmentRowCounts(databasePath, 1L, 0L);
        }

        @Test
        void shouldDisplayEmptyPersistedEnrollmentListThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "empty-enrollment-listing-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

                developerDao.insert(new Developer(
                                29L,
                                "Ruth Santos",
                                "ruth@example.com"));

                LocalDate startDate = LocalDate.now().plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                Bootcamp bootcamp = new Bootcamp(
                                7L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate);

                bootcamp.addContent(new Course(
                                10L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                repository.insert(bootcamp);

                assertEnrollmentRowCounts(databasePath, 0L, 0L);

                String result = runEnrollmentApplication(
                                databasePath,
                                """
                                                11
                                                0
                                                """);

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "No enrollments found."))
                                                .count());

                int emptyIndex = result.indexOf(
                                "No enrollments found.");

                int exitIndex = result.indexOf("Goodbye!");

                assertTrue(emptyIndex >= 0);
                assertTrue(exitIndex > emptyIndex);

                assertFalse(result.contains("Unable to retrieve enrollments."));
                assertFalse(result.contains("Enrollments:"));
                assertFalse(result.contains("Total enrollments:"));
                assertFalse(result.contains("Ruth Santos"));
                assertFalse(result.contains("Java Developer"));

                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(
                                databasePath);

                SqliteDeveloperDao reopenedDeveloperDao = new SqliteDeveloperDao(
                                reopenedFactory);

                Developer restoredDeveloper = reopenedDeveloperDao.findById(29L)
                                .orElseThrow();

                assertEquals(29L, restoredDeveloper.getId());
                assertEquals("Ruth Santos", restoredDeveloper.getName());
                assertEquals("ruth@example.com", restoredDeveloper.getEmail());

                SqliteBootcampRepository reopenedRepository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(reopenedFactory));

                Bootcamp restoredBootcamp = reopenedRepository.findById(7L)
                                .orElseThrow();

                assertEquals(7L, restoredBootcamp.getId());
                assertEquals("Java Developer", restoredBootcamp.getName());
                assertEquals(startDate, restoredBootcamp.getStartDate());
                assertEquals(endDate, restoredBootcamp.getEndDate());

                assertFalse(restoredBootcamp.isContentsLocked());
                assertEquals(1, restoredBootcamp.getContents().size());
                assertEquals(80L, restoredBootcamp.getTotalAvailableXp());

                Course restoredCourse = assertInstanceOf(
                                Course.class,
                                restoredBootcamp.getContents().getFirst());

                assertEquals(10L, restoredCourse.getId());
                assertEquals("Java Basics", restoredCourse.getTitle());
                assertEquals("Introduction to Java", restoredCourse.getDescription());
                assertEquals(8, restoredCourse.getDurationHours());

                assertEnrollmentRowCounts(databasePath, 0L, 0L);
        }

        @Test
        void shouldListPersistedEnrollmentsInAscendingIdOrderThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "persisted-enrollment-listing-cli.db");

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                LocalDate today = LocalDate.now();

                LocalDate startDate = today.plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                LocalDate historicalStartDate = today.minusDays(90);
                LocalDate historicalEndDate = today.minusDays(30);

                Developer ruth = new Developer(
                                29L,
                                "Ruth Santos",
                                "ruth@example.com");

                Developer beatriz = new Developer(
                                30L,
                                "Beatriz Domingos",
                                "beatriz@example.com");

                Developer yuri = new Developer(
                                31L,
                                "Yuri Serrano",
                                "yuri@example.com");

                SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

                developerDao.insert(ruth);
                developerDao.insert(beatriz);
                developerDao.insert(yuri);

                Bootcamp javaBootcamp = new Bootcamp(
                                7L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate);

                javaBootcamp.addContent(new Course(
                                10L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                javaBootcamp.addContent(new Mentorship(
                                20L,
                                "Career Guidance",
                                "Career mentoring",
                                startDate.plusDays(10)));

                javaBootcamp.addContent(new Course(
                                30L,
                                "Advanced Java",
                                "Advanced Java concepts",
                                12));

                Bootcamp springBootcamp = new Bootcamp(
                                8L,
                                "Spring Developer",
                                "Spring Training",
                                startDate,
                                endDate);

                springBootcamp.addContent(new Course(
                                10L,
                                "Spring Basics",
                                "Introduction to Spring",
                                12));

                springBootcamp.addContent(new Mentorship(
                                20L,
                                "Spring Career Guidance",
                                "Career mentoring",
                                startDate.plusDays(15)));

                Bootcamp historicalBootcamp = new Bootcamp(
                                9L,
                                "Advanced Java",
                                "Advanced Java Training",
                                historicalStartDate,
                                historicalEndDate);

                historicalBootcamp.addContent(new Course(
                                10L,
                                "Java Architecture",
                                "Advanced architecture",
                                214_748_364));

                historicalBootcamp.addContent(new Course(
                                20L,
                                "Java Performance",
                                "Performance optimization",
                                214_748_364));

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                repository.insert(javaBootcamp);
                repository.insert(springBootcamp);
                repository.insert(historicalBootcamp);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                long largeEnrollmentId = (long) Integer.MAX_VALUE + 1L;
                long largeXp = 4_294_967_280L;

                // Insert enrollments in a different order from their IDs.
                dao.insert(new Enrollment(
                                300L, ruth, javaBootcamp));

                dao.insert(new Enrollment(
                                largeEnrollmentId, yuri, historicalBootcamp));

                dao.insert(new Enrollment(
                                100L, beatriz, springBootcamp));

                dao.completeContent(300L, 10L);
                dao.completeContent(largeEnrollmentId, 10L);
                dao.completeContent(largeEnrollmentId, 20L);

                assertEnrollmentRowCounts(databasePath, 3L, 3L);

                String result = runEnrollmentApplication(
                                databasePath,
                                """
                                                11
                                                0
                                                """);

                String normalizedResult = result.replace("\r\n", "\n");

                assertTrue(normalizedResult.contains("""
                                Enrollments:
                                100 - Beatriz Domingos | Spring Developer | Completed: 0/2 | XP: 0/150
                                300 - Ruth Santos | Java Developer | Completed: 1/3 | XP: 80/230
                                2147483648 - Yuri Serrano | Advanced Java | Completed: 2/2 | XP: 4294967280/4294967280

                                Total enrollments: 3
                                """));

                assertEquals(
                                3L,
                                result.lines()
                                                .filter(line -> line.contains(
                                                                " | Completed: "))
                                                .count());

                assertFalse(result.contains("No enrollments found."));
                assertFalse(result.contains("Unable to retrieve enrollments."));

                assertFalse(result.contains("Completed contents:"));
                assertFalse(result.contains("Pending contents:"));

                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(
                                databasePath);

                SqliteEnrollmentDao reopenedDao = new SqliteEnrollmentDao(
                                reopenedFactory);

                List<Enrollment> restoredEnrollments = reopenedDao.findAllById();

                assertEquals(
                                List.of(100L, 300L, largeEnrollmentId),
                                restoredEnrollments.stream()
                                                .map(Enrollment::getId)
                                                .toList());

                Enrollment withoutProgress = restoredEnrollments.get(0);
                Enrollment partialProgress = restoredEnrollments.get(1);
                Enrollment fullProgress = restoredEnrollments.get(2);

                assertEquals(30L, withoutProgress.getDeveloper().getId());
                assertEquals(8L, withoutProgress.getBootcamp().getId());

                assertTrue(withoutProgress.getCompletedContents().isEmpty());

                assertEquals(
                                List.of(10L, 20L),
                                withoutProgress.getPendingContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(0L, withoutProgress.getEarnedXp());
                assertEquals(150L, withoutProgress.getBootcamp().getTotalAvailableXp());

                assertEquals(29L, partialProgress.getDeveloper().getId());
                assertEquals(7L, partialProgress.getBootcamp().getId());

                assertEquals(
                                List.of(10L),
                                partialProgress.getCompletedContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of(20L, 30L),
                                partialProgress.getPendingContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(80L, partialProgress.getEarnedXp());
                assertEquals(230L, partialProgress.getBootcamp().getTotalAvailableXp());

                assertEquals(31L, fullProgress.getDeveloper().getId());
                assertEquals(9L, fullProgress.getBootcamp().getId());

                assertEquals(
                                List.of(10L, 20L),
                                fullProgress.getCompletedContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertTrue(fullProgress.getPendingContents().isEmpty());

                assertEquals(largeXp, fullProgress.getEarnedXp());
                assertEquals(largeXp, fullProgress.getBootcamp().getTotalAvailableXp());

                assertEquals(
                                historicalStartDate,
                                fullProgress.getBootcamp().getStartDate());

                assertEquals(
                                historicalEndDate,
                                fullProgress.getBootcamp().getEndDate());

                assertTrue(fullProgress.getBootcamp()
                                .getEndDate()
                                .isBefore(today));

                assertTrue(restoredEnrollments.stream()
                                .allMatch(enrollment -> enrollment.getBootcamp()
                                                .isContentsLocked()));

                assertEnrollmentRowCounts(databasePath, 3L, 3L);
        }

        @Test
        void shouldHandlePersistedEnrollmentListingFailureThroughCli()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "invalid-enrollment-listing-cli.db");

                Enrollment validEnrollment = createPersistedEnrollmentForLookup(
                                databasePath);

                long validEnrollmentId = validEnrollment.getId();

                SqliteConnectionFactory factory = new SqliteConnectionFactory(
                                databasePath);

                Clock clock = Clock.systemDefaultZone();

                SqliteEnrollmentService enrollmentService = new SqliteEnrollmentService(
                                factory,
                                clock);

                enrollmentService.completeContent(validEnrollmentId, 10L);

                LocalDate startDate = LocalDate.now(clock).plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                Bootcamp secondBootcamp = new Bootcamp(
                                8L,
                                "Spring Developer",
                                "Spring Training",
                                startDate,
                                endDate);

                secondBootcamp.addContent(new Course(
                                10L,
                                "Spring Basics",
                                "Introduction to Spring",
                                12));

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                repository.insert(secondBootcamp);

                long invalidEnrollmentId = Long.MAX_VALUE;

                assertTrue(validEnrollmentId > 0);
                assertTrue(validEnrollmentId < invalidEnrollmentId);

                SqliteEnrollmentDao dao = new SqliteEnrollmentDao(factory);

                dao.insert(new Enrollment(
                                invalidEnrollmentId,
                                validEnrollment.getDeveloper(),
                                secondBootcamp));

                assertEnrollmentRowCounts(databasePath, 2L, 1L);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {

                        assertEquals(
                                        1,
                                        statement.executeUpdate("""
                                                        UPDATE bootcamps
                                                        SET start_date = '2027-02-30'
                                                        WHERE id = 8
                                                        """));
                }

                String result = runEnrollmentApplication(
                                databasePath,
                                "11\n"
                                                + "10\n" + validEnrollmentId + "\n"
                                                + "0\n");

                int failureIndex = result.indexOf(
                                "Unable to retrieve enrollments.");

                int foundIndex = result.indexOf(
                                "Enrollment found.");

                int exitIndex = result.indexOf("Goodbye!");

                assertTrue(failureIndex >= 0);
                assertTrue(foundIndex > failureIndex);
                assertTrue(exitIndex > foundIndex);

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Unable to retrieve enrollments."))
                                                .count());

                assertEquals(
                                1L,
                                result.lines()
                                                .filter(line -> line.endsWith(
                                                                "Enrollment found."))
                                                .count());

                assertTrue(result.replace("\r\n", "\n").contains("""
                                Enrollment found.
                                Enrollment ID: %d
                                Developer: Ruth Santos
                                Bootcamp: Java Developer
                                Completed contents: 1
                                Pending contents: 2
                                Earned XP: 80
                                Total available XP: 230

                                Completed contents:
                                  10 - Java Basics (80 XP)

                                Pending contents:
                                  20 - Career Guidance (30 XP)
                                  30 - Advanced Java (120 XP)
                                """.formatted(validEnrollmentId)));

                assertFalse(result.contains("Enrollments:"));
                assertFalse(result.contains("Total enrollments:"));
                assertFalse(result.contains(" | Completed: "));
                assertFalse(result.contains("No enrollments found."));

                assertFalse(result.contains("Enrollment not found."));
                assertFalse(result.contains("Unable to retrieve enrollment."));
                assertFalse(result.contains("Invalid enrollment ID."));

                assertFalse(result.contains("Spring Developer"));
                assertFalse(result.contains("Spring Basics"));

                assertFalse(result.contains("Invalid persisted bootcamp data"));
                assertFalse(result.contains("DateTimeParseException"));
                assertFalse(result.contains("IllegalArgumentException"));
                assertFalse(result.contains("IllegalStateException"));
                assertFalse(result.contains("SQLException"));
                assertFalse(result.contains("2027-02-30"));

                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(
                                databasePath);

                SqliteEnrollmentDao reopenedDao = new SqliteEnrollmentDao(
                                reopenedFactory);

                Enrollment restored = reopenedDao.findById(validEnrollmentId)
                                .orElseThrow();

                assertEquals(validEnrollmentId, restored.getId());
                assertEquals(29L, restored.getDeveloper().getId());
                assertEquals(7L, restored.getBootcamp().getId());

                assertTrue(restored.getBootcamp().isContentsLocked());

                assertEquals(
                                List.of(10L),
                                restored.getCompletedContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of(20L, 30L),
                                restored.getPendingContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(80L, restored.getEarnedXp());
                assertEquals(230L, restored.getBootcamp().getTotalAvailableXp());

                try (Connection connection = reopenedFactory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT e.id AS enrollment_id,
                                                       e.developer_id,
                                                       e.bootcamp_id,
                                                       b.start_date,
                                                       b.contents_locked
                                                FROM enrollments e
                                                JOIN bootcamps b
                                                    ON b.id = e.bootcamp_id
                                                WHERE e.bootcamp_id = 8
                                                """)) {

                        assertTrue(results.next());

                        assertEquals(
                                        invalidEnrollmentId,
                                        results.getLong("enrollment_id"));

                        assertEquals(29L, results.getLong("developer_id"));
                        assertEquals(8L, results.getLong("bootcamp_id"));

                        assertEquals(
                                        "2027-02-30",
                                        results.getString("start_date"));

                        assertEquals(1, results.getInt("contents_locked"));

                        assertFalse(results.next());
                }

                assertEnrollmentRowCounts(databasePath, 2L, 1L);
        }

        @Test
        void shouldRestoreEnrollmentQueriesAcrossApplicationRestarts()
                        throws Exception {

                Path databasePath = tempDir.resolve(
                                "persistent-enrollment-queries-cli.db");

                Clock clock = Clock.systemDefaultZone();

                LocalDate startDate = LocalDate.now(clock).plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                // First execution: register, schedule, add content and enroll.
                String firstResult = runEnrollmentApplication(
                                databasePath,
                                "3\nBeatriz Domingos\nbeatriz@example.com\n"
                                                + "4\nJava Developer\nJava Training\n"
                                                + startDate + "\n"
                                                + endDate + "\n"
                                                + "7\n1\nJava Basics\nIntroduction to Java\n8\n"
                                                + "8\n1\nCareer Guidance\nCareer mentoring\n"
                                                + startDate + "\n"
                                                + "9\n1\n1\n"
                                                + "0\n");

                assertTrue(firstResult.contains(
                                "Developer registered successfully."));

                assertTrue(firstResult.contains(
                                "Bootcamp scheduled successfully."));

                assertTrue(firstResult.contains(
                                "Course added successfully."));

                assertTrue(firstResult.contains(
                                "Mentorship added successfully."));

                assertEquals(
                                1L,
                                firstResult.lines()
                                                .filter(line -> line.endsWith(
                                                                "Enrollment created successfully."))
                                                .count());

                assertFalse(firstResult.contains("Invalid enrollment request."));
                assertFalse(firstResult.contains("Unable to create enrollment."));

                List<Long> generatedIds = firstResult.lines()
                                .filter(line -> line.startsWith("Enrollment ID: "))
                                .map(line -> Long.parseLong(
                                                line.substring("Enrollment ID: ".length())))
                                .toList();

                assertEquals(1, generatedIds.size());

                long enrollmentId = generatedIds.getFirst();

                assertTrue(enrollmentId > 0);

                assertEnrollmentRowCounts(databasePath, 1L, 0L);

                // Verify the initial progress before completing content through the CLI.
                SqliteConnectionFactory progressFactory = new SqliteConnectionFactory(
                                databasePath);

                SqliteEnrollmentDao initialDao = new SqliteEnrollmentDao(
                                progressFactory);

                Enrollment initialEnrollment = initialDao.findById(enrollmentId)
                                .orElseThrow();

                assertTrue(initialEnrollment.getCompletedContents().isEmpty());

                assertEquals(
                                List.of(1L, 2L),
                                initialEnrollment.getPendingContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(0L, initialEnrollment.getEarnedXp());
                assertEquals(110L, initialEnrollment.getBootcamp().getTotalAvailableXp());

                assertTrue(initialEnrollment.getBootcamp().isContentsLocked());

                String completionResult = runEnrollmentApplication(
                                databasePath,
                                "12\n" + enrollmentId + "\n1\n0\n");
                assertTrue(completionResult.contains("Content completed successfully."));

                assertEnrollmentRowCounts(databasePath, 1L, 1L);

                String queryCommands = "10\n"
                                + enrollmentId + "\n"
                                + "11\n"
                                + "0\n";

                String expectedLookup = """
                                Enrollment found.
                                Enrollment ID: %d
                                Developer: Beatriz Domingos
                                Bootcamp: Java Developer
                                Completed contents: 1
                                Pending contents: 1
                                Earned XP: 80
                                Total available XP: 110

                                Completed contents:
                                  1 - Java Basics (80 XP)

                                Pending contents:
                                  2 - Career Guidance (30 XP)
                                """.formatted(enrollmentId);

                String expectedListing = """
                                Enrollments:
                                %d - Beatriz Domingos | Java Developer | Completed: 1/2 | XP: 80/110

                                Total enrollments: 1
                                """.formatted(enrollmentId);

                String firstQueryResult = runEnrollmentApplication(
                                databasePath,
                                queryCommands);

                assertEnrollmentRowCounts(databasePath, 1L, 1L);

                String secondQueryResult = runEnrollmentApplication(
                                databasePath,
                                queryCommands);

                for (String result : List.of(firstQueryResult, secondQueryResult)) {

                        String normalizedResult = result.replace("\r\n", "\n");

                        assertTrue(normalizedResult.contains(expectedLookup));
                        assertTrue(normalizedResult.contains(expectedListing));

                        int lookupIndex = normalizedResult.indexOf(expectedLookup);
                        int listingIndex = normalizedResult.indexOf(expectedListing);
                        int exitIndex = normalizedResult.indexOf("Goodbye!");

                        assertTrue(lookupIndex >= 0);
                        assertTrue(listingIndex > lookupIndex);
                        assertTrue(exitIndex > listingIndex);

                        assertEquals(
                                        1L,
                                        result.lines()
                                                        .filter(line -> line.endsWith(
                                                                        "Enrollment found."))
                                                        .count());

                        assertEquals(
                                        1L,
                                        result.lines()
                                                        .filter(line -> line.contains(
                                                                        " | Completed: "))
                                                        .count());

                        assertFalse(result.contains("Enrollment not found."));
                        assertFalse(result.contains("No enrollments found."));
                        assertFalse(result.contains("Invalid enrollment ID."));
                        assertFalse(result.contains("Unable to retrieve enrollment."));
                        assertFalse(result.contains("Unable to retrieve enrollments."));
                        assertFalse(result.contains("Enrollment created successfully."));
                }

                // Independently verify the persisted state.
                SqliteConnectionFactory reopenedFactory = new SqliteConnectionFactory(
                                databasePath);

                SqliteEnrollmentDao reopenedDao = new SqliteEnrollmentDao(
                                reopenedFactory);

                Enrollment restored = reopenedDao.findById(enrollmentId)
                                .orElseThrow();

                assertEquals(enrollmentId, restored.getId());

                assertEquals(1L, restored.getDeveloper().getId());
                assertEquals("Beatriz Domingos", restored.getDeveloper().getName());
                assertEquals("beatriz@example.com", restored.getDeveloper().getEmail());

                assertEquals(1L, restored.getBootcamp().getId());
                assertEquals("Java Developer", restored.getBootcamp().getName());
                assertEquals(startDate, restored.getBootcamp().getStartDate());
                assertEquals(endDate, restored.getBootcamp().getEndDate());

                assertTrue(restored.getBootcamp().isContentsLocked());

                assertEquals(
                                List.of(1L, 2L),
                                restored.getBootcamp().getContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of(1L),
                                restored.getCompletedContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(
                                List.of(2L),
                                restored.getPendingContents().stream()
                                                .map(Content::getId)
                                                .toList());

                assertEquals(80L, restored.getEarnedXp());
                assertEquals(110L, restored.getBootcamp().getTotalAvailableXp());

                assertEquals(
                                List.of(enrollmentId),
                                reopenedDao.findAllById().stream()
                                                .map(Enrollment::getId)
                                                .toList());

                assertEnrollmentRowCounts(databasePath, 1L, 1L);
        }

        @Test
        void shouldPreserveEnrollmentProgressAfterRejectedOrFailedCliCompletion()
                        throws Exception {

                Path databasePath = tempDir.resolve("persistent-content-completion-cli.db");
                Enrollment enrollment = createPersistedEnrollmentForLookup(databasePath);
                long enrollmentId = enrollment.getId();
                SqliteConnectionFactory factory = new SqliteConnectionFactory(databasePath);
                SqliteEnrollmentService service = new SqliteEnrollmentService(
                                factory, Clock.systemDefaultZone());
                SqliteEnrollmentDao enrollmentDao = new SqliteEnrollmentDao(factory);
                new SqliteDeveloperDao(factory).insert(new Developer(
                                30L, "Beatriz Domingos", "beatriz@example.com"));
                long otherEnrollmentId = service.enroll(30L, enrollment.getBootcamp().getId()).getId();

                Bootcamp foreignBootcamp = new Bootcamp(
                                8L, "Spring Developer", "Spring Training",
                                enrollment.getBootcamp().getStartDate(),
                                enrollment.getBootcamp().getEndDate());
                foreignBootcamp.addContent(new Course(10L, "Spring Basics", "Spring Training", 15));
                foreignBootcamp.addContent(new Course(40L, "Spring Testing", "Spring Training", 6));
                new SqliteBootcampDao(factory).insert(foreignBootcamp);

                String command = "12\n" + enrollmentId + "\n";
                String mentorshipResult = runEnrollmentApplication(databasePath, command + "20\n0\n");
                assertTrue(mentorshipResult.contains("Content completed successfully."));
                assertEnrollmentRowCounts(databasePath, 2L, 1L);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {
                        statement.executeUpdate("""
                                        CREATE TRIGGER fail_completion_for_test
                                        AFTER INSERT ON completed_contents
                                        BEGIN
                                            SELECT RAISE(FAIL, 'Simulated completion failure');
                                        END
                                        """);
                }

                String rejected = runEnrollmentApplication(databasePath,
                                command + "20\n" // Already completed.
                                                + command + "40\n" // Only in the other bootcamp.
                                                + command + "50\n" // No such content.
                                                + "12\n999\n10\n" // No such enrollment.
                                                + command + "10\n0\n"); // Write fails after insert.
                assertEquals(3L, rejected.lines().filter(line -> line.endsWith(
                                "Enrollment not found or content not in its catalog.")).count());
                assertTrue(rejected.contains("Content is already completed."));
                assertTrue(rejected.contains("Unable to complete content."));
                assertFalse(rejected.contains("Simulated completion failure"));
                assertFalse(rejected.contains("Content completed successfully."));
                assertEnrollmentRowCounts(databasePath, 2L, 1L);

                Enrollment partial = enrollmentDao.findById(enrollmentId).orElseThrow();
                assertEquals(List.of(20L), partial.getCompletedContents().stream()
                                .map(Content::getId).toList());
                assertEquals(List.of(10L, 30L), partial.getPendingContents().stream()
                                .map(Content::getId).toList());
                assertEquals(30L, partial.getEarnedXp());

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement()) {
                        statement.executeUpdate("DROP TRIGGER fail_completion_for_test");
                }

                String completed = runEnrollmentApplication(databasePath,
                                command + "30\n" + command + "10\n0\n");
                assertEquals(2L, completed.lines().filter(line -> line.endsWith(
                                "Content completed successfully.")).count());
                String reopened = runEnrollmentApplication(databasePath,
                                "10\n" + enrollmentId + "\n11\n0\n");
                assertTrue(reopened.contains("Completed contents: 3"));
                assertTrue(reopened.contains("Pending contents: 0"));
                assertTrue(reopened.contains("Earned XP: 230"));
                assertTrue(reopened.contains(enrollmentId
                                + " - Ruth Santos | Java Developer | Completed: 3/3 | XP: 230/230"));
                assertTrue(reopened.contains(otherEnrollmentId
                                + " - Beatriz Domingos | Java Developer | Completed: 0/3 | XP: 0/230"));

                Enrollment restored = enrollmentDao.findById(enrollmentId).orElseThrow();
                assertEquals(List.of(10L, 20L, 30L), restored.getCompletedContents().stream()
                                .map(Content::getId).toList());
                assertTrue(restored.getPendingContents().isEmpty());
                assertEquals(230L, restored.getEarnedXp());
                assertTrue(restored.getBootcamp().isContentsLocked());
                assertEnrollmentRowCounts(databasePath, 2L, 3L);
        }

        private static Enrollment createPersistedEnrollmentForLookup(
                        Path databasePath) throws Exception {

                SqliteConnectionFactory factory = BootcampManagerApplication.initializeDatabase(
                                databasePath);

                Clock clock = Clock.systemDefaultZone();

                LocalDate startDate = LocalDate.now(clock).plusDays(30);
                LocalDate endDate = startDate.plusMonths(2);

                SqliteDeveloperDao developerDao = new SqliteDeveloperDao(factory);

                developerDao.insert(new Developer(
                                29L,
                                "Ruth Santos",
                                "ruth@example.com"));

                SqliteBootcampRepository repository = new SqliteBootcampRepository(
                                new SqliteBootcampDao(factory));

                Bootcamp bootcamp = new Bootcamp(
                                7L,
                                "Java Developer",
                                "Java Training",
                                startDate,
                                endDate);

                bootcamp.addContent(new Course(
                                10L,
                                "Java Basics",
                                "Introduction to Java",
                                8));

                bootcamp.addContent(new Mentorship(
                                20L,
                                "Career Guidance",
                                "Career mentoring",
                                startDate.plusDays(10)));

                bootcamp.addContent(new Course(
                                30L,
                                "Advanced Java",
                                "Advanced Java concepts",
                                12));

                repository.insert(bootcamp);

                SqliteEnrollmentService enrollmentService = new SqliteEnrollmentService(
                                factory,
                                clock);

                return enrollmentService.enroll(29L, 7L);
        }

        private static String runEnrollmentApplication(
                        Path databasePath,
                        String commands) {

                StringWriter output = new StringWriter();
                StringWriter errors = new StringWriter();

                int exitCode = BootcampManagerApplication.start(
                                new String[] { databasePath.toString() },
                                new StringReader(commands),
                                output,
                                errors);

                String result = output.toString();

                assertEquals(0, exitCode);
                assertTrue(errors.toString().isEmpty());
                assertTrue(result.contains("Goodbye!"));
                assertFalse(result.contains("Invalid option."));

                return result;
        }

        private static void assertEnrollmentRowCounts(
                        Path databasePath,
                        long expectedEnrollments) throws Exception {

                assertEnrollmentRowCounts(
                                databasePath,
                                expectedEnrollments,
                                0L);
        }

        private static void assertEnrollmentRowCounts(
                        Path databasePath,
                        long expectedEnrollments,
                        long expectedCompletedContents) throws Exception {

                SqliteConnectionFactory factory = new SqliteConnectionFactory(databasePath);

                try (Connection connection = factory.openConnection();
                                Statement statement = connection.createStatement();
                                ResultSet results = statement.executeQuery("""
                                                SELECT
                                                    (SELECT COUNT(*) FROM enrollments),
                                                    (SELECT COUNT(*) FROM completed_contents)
                                                """)) {

                        assertTrue(results.next());
                        assertEquals(expectedEnrollments, results.getLong(1));
                        assertEquals(expectedCompletedContents, results.getLong(2));
                        assertFalse(results.next());
                }
        }

}
