package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

class BootcampCliSchedulingTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-11-16T15:00:00Z"),
            ZoneId.of("America/Sao_Paulo"));

    private static final String VALID_INPUT = "4\nJava Developer\nJava Training\n"
            + "2027-01-10\n2027-03-10\n";

    private final InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

    private final BootcampService bootcampService = new BootcampService(FIXED_CLOCK, repository);

    @Test
    void shouldScheduleAndDisplayBootcampWithGeneratedId() {
        String result = runCli(
                "4\n Java Developer \n Java Training \n"
                        + " 2027-01-10 \n 2027-03-10 \n0\n");

        assertTrue(result.contains("4 - Schedule bootcamp"));
        assertTrue(result.contains("Bootcamp scheduled successfully."));
        assertTrue(result.contains("ID:          1"));
        assertTrue(result.contains("Name:        Java Developer"));
        assertTrue(result.contains("Description: Java Training"));
        assertTrue(result.contains("Start date:  2027-01-10"));
        assertTrue(result.contains("End date:    2027-03-10"));
        assertTrue(result.contains("Goodbye!"));

        assertEquals(1, repository.findAll().size());

        Bootcamp persisted = repository.findById(1L).orElseThrow();

        assertEquals("Java Developer", persisted.getName());
        assertEquals("Java Training", persisted.getDescription());
        assertEquals(
                LocalDate.of(2027, 1, 10),
                persisted.getStartDate());
        assertEquals(
                LocalDate.of(2027, 3, 10),
                persisted.getEndDate());
    }

    @Test
    void shouldGenerateIdsForConsecutiveBootcamps() {
        String result = runCli(
                VALID_INPUT
                        + "4\nSpring Boot\nBackend Training\n"
                        + "2027-04-10\n2027-06-10\n0\n");

        assertEquals(
                List.of(1L, 2L),
                repository.findAll().stream()
                        .map(Bootcamp::getId)
                        .toList());

        assertTrue(result.contains("ID:          1"));
        assertTrue(result.contains("ID:          2"));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldRejectBlankNameBeforeRequestingDescription() {
        String result = runCli("4\n   \n0\n");

        assertRejected(result, "Invalid bootcamp name.");
        assertFalse(result.contains("Bootcamp description:"));
    }

    @Test
    void shouldRejectBlankDescriptionBeforeRequestingDates() {
        String result = runCli("4\nJava Developer\n   \n0\n");

        assertRejected(result, "Invalid bootcamp description.");
        assertFalse(result.contains("Start date (yyyy-MM-dd):"));
    }

    @Test
    void shouldRejectInvalidStartDateBeforeRequestingEndDate() {
        String result = runCli(
                "4\nJava Developer\nJava Training\n2027-02-30\n0\n");

        assertRejected(result, "Invalid start date.");
        assertFalse(result.contains("End date (yyyy-MM-dd):"));
    }

    @Test
    void shouldRejectInvalidEndDate() {
        String result = runCli(
                "4\nJava Developer\nJava Training\n"
                        + "2027-01-10\n10/03/2027\n0\n");

        assertRejected(result, "Invalid end date.");
    }

    @Test
    void shouldRejectStartDateWithExpandedYearBeforeRequestingEndDate() {
        String result = runCli(
                "4\nJava Developer\nJava Training\n+10000-01-01\n0\n");

        assertRejected(result, "Invalid start date.");
        assertFalse(result.contains("End date (yyyy-MM-dd):"));
    }

    @Test
    void shouldRejectEndDateWithExpandedYear() {
        String result = runCli(
                "4\nJava Developer\nJava Training\n9999-12-31\n+10000-01-01\n0\n");

        assertRejected(result, "Invalid end date.");
    }

    @Test
    void shouldRejectBootcampStartingInThePast() {
        String result = runCli(
                "4\nJava Developer\nJava Training\n"
                        + "2026-11-15\n2027-01-10\n0\n");

        assertRejected(result, "Invalid bootcamp data.");
    }

    @Test
    void shouldRejectEndDateBeforeStartDate() {
        String result = runCli(
                "4\nJava Developer\nJava Training\n"
                        + "2027-03-10\n2027-01-10\n0\n");

        assertRejected(result, "Invalid bootcamp data.");
    }

    @Test
    void shouldHidePersistenceFailureDetails() {
        BootcampService failingService = new BootcampService(FIXED_CLOCK, repository) {

            @Override
            public Bootcamp scheduleBootcamp(
                    String name,
                    String description,
                    LocalDate startDate,
                    LocalDate endDate) {

                throw new IllegalStateException(
                        "Sensitive database details");
            }
        };

        String result = runCli(
                VALID_INPUT + "0\n",
                failingService);

        assertRejected(result, "Unable to schedule bootcamp.");

        assertFalse(result.contains("Sensitive database details"));
    }

    @Test
    void shouldExitWhenInputEndsDuringNameEntry() {
        assertInputEnds(
                "4\n",
                "Bootcamp name:");
    }

    @Test
    void shouldExitWhenInputEndsDuringDescriptionEntry() {
        assertInputEnds(
                "4\nJava Developer\n",
                "Bootcamp description:");
    }

    @Test
    void shouldExitWhenInputEndsDuringStartDateEntry() {
        assertInputEnds(
                "4\nJava Developer\nJava Training\n",
                "Start date (yyyy-MM-dd):");
    }

    @Test
    void shouldExitWhenInputEndsDuringEndDateEntry() {
        assertInputEnds(
                "4\nJava Developer\nJava Training\n2027-01-10\n",
                "End date (yyyy-MM-dd):");
    }

    private void assertRejected(String result, String message) {
        assertTrue(result.contains(message));
        assertTrue(result.contains("Goodbye!"));
        assertFalse(result.contains("Bootcamp scheduled successfully."));
        assertTrue(repository.findAll().isEmpty());
    }

    private void assertInputEnds(String input, String prompt) {
        String result = runCli(input);

        assertTrue(result.contains(prompt));
        assertFalse(result.contains("Goodbye!"));
        assertFalse(result.contains("Bootcamp scheduled successfully."));
        assertTrue(repository.findAll().isEmpty());
    }

    private String runCli(String input) {
        return runCli(input, bootcampService);
    }

    private String runCli(String input, BootcampService service) {
        StringWriter output = new StringWriter();

        DeveloperLookup lookup = new DeveloperLookup() {

            @Override
            public Optional<Developer> findById(long id) {
                throw new AssertionError("Unexpected developer ID lookup");
            }

            @Override
            public List<Developer> findByName(String name) {
                throw new AssertionError("Unexpected developer name lookup");
            }
        };

        BootcampCli cli = new BootcampCli(
                new StringReader(input),
                output,
                lookup,
                (name, email) -> {
                    throw new AssertionError(
                            "Unexpected developer registration");
                },
                service,
                new UnusedEnrollmentService());

        cli.run();

        return output.toString();
    }
}
