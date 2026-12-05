package br.com.yuriserrano.bootcampmanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.persistence.SqliteConnectionFactory;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteBootcampDao;
import br.com.yuriserrano.bootcampmanager.persistence.dao.SqliteDeveloperDao;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.repository.SqliteBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;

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
                                bootcampService);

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
                                                SELECT COUNT(*)
                                                FROM flyway_schema_history
                                                WHERE success = 1
                                                """)) {

                        assertTrue(results.next());
                        assertEquals(2, results.getInt(1));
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

}
