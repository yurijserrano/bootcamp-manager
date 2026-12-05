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

import br.com.yuriserrano.bootcampmanager.model.Bootcamp;
import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;

import org.junit.jupiter.api.Test;

class BootcampCliLookupTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-11-16T15:00:00Z"),
            ZoneId.of("America/Sao_Paulo"));

    private static final DeveloperLookup UNUSED_LOOKUP = new DeveloperLookup() {

        @Override
        public Optional<Developer> findById(long id) {
            throw new AssertionError(
                    "Unexpected developer lookup by ID");
        }

        @Override
        public List<Developer> findByName(String name) {
            throw new AssertionError(
                    "Unexpected developer lookup by name");
        }
    };

    private static final DeveloperRegistration UNUSED_REGISTRATION = (name, email) -> {
        throw new AssertionError(
                "Unexpected developer registration");
    };

    private final BootcampService bootcampService = new BootcampService(
            FIXED_CLOCK,
            new InMemoryBootcampRepository());

    @Test
    void shouldDisplayBootcampLookupOption() {
        String result = runCli(
                "0\n",
                unexpectedLookupService());

        assertTrue(result.contains("6 - Find bootcamp by ID"));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldDisplayBootcampWhenFound() {
        LocalDate startDate = LocalDate.of(2026, 12, 1);
        LocalDate endDate = startDate.plusDays(30);

        bootcampService.scheduleBootcamp(
                7L, "Spring Boot", "Backend Training",
                startDate, endDate);

        bootcampService.scheduleBootcamp(
                42L, "Java Developer", "Java Training",
                startDate, endDate);

        String result = runCli(
                "6\n42\n0\n",
                bootcampService);

        assertTrue(result.contains("Bootcamp ID:"));
        assertTrue(result.contains("Bootcamp found."));
        assertTrue(result.contains("ID:          42"));
        assertTrue(result.contains("Name:        Java Developer"));
        assertTrue(result.contains("Description: Java Training"));
        assertTrue(result.contains("Start date:  " + startDate));
        assertTrue(result.contains("End date:    " + endDate));

        assertFalse(result.contains("Name:        Spring Boot"));
        assertFalse(result.contains("Bootcamp not found."));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldAcceptIdWithSurroundingWhitespace() {
        LocalDate startDate = LocalDate.of(2026, 12, 1);

        bootcampService.scheduleBootcamp(
                42L, "Java Developer", "Java Training",
                startDate, startDate.plusDays(30));

        String result = runCli(
                "6\n  42  \n0\n",
                bootcampService);

        assertTrue(result.contains("Bootcamp found."));
        assertTrue(result.contains("ID:          42"));
        assertFalse(result.contains("Invalid bootcamp ID."));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldReportMissingBootcamp() {
        LocalDate startDate = LocalDate.of(2026, 12, 1);

        bootcampService.scheduleBootcamp(
                42L, "Java Developer", "Java Training",
                startDate, startDate.plusDays(30));

        String result = runCli(
                "6\n999\n0\n",
                bootcampService);

        assertTrue(result.contains("Bootcamp not found."));
        assertFalse(result.contains("Bootcamp found."));
        assertFalse(result.contains("Name:        Java Developer"));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldRejectInvalidIdsWithoutCallingService() {
        String result = runCli(
                "6\nabc\n"
                        + "6\n1.5\n"
                        + "6\n0\n"
                        + "6\n-1\n"
                        + "6\n9223372036854775808\n"
                        + "6\n\n"
                        + "6\n   \n"
                        + "0\n",
                unexpectedLookupService());

        long invalidMessages = result.lines()
                .filter(line -> line.contains("Invalid bootcamp ID."))
                .count();

        assertEquals(7L, invalidMessages);
        assertFalse(result.contains("Bootcamp found."));
        assertFalse(result.contains("Bootcamp not found."));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldHandleLookupFailureWithoutExposingDetails() {
        BootcampService failingService = new BootcampService(
                FIXED_CLOCK,
                new InMemoryBootcampRepository()) {

            @Override
            public Optional<Bootcamp> findById(long id) {
                throw new IllegalStateException(
                        "Sensitive database details");
            }
        };

        String result = runCli(
                "6\n42\n0\n",
                failingService);

        assertTrue(result.contains("Unable to retrieve bootcamp."));
        assertFalse(result.contains("Sensitive database details"));
        assertFalse(result.contains("Bootcamp not found."));
        assertFalse(result.contains("Bootcamp found."));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldExitWhenInputEndsDuringBootcampLookup() {
        String result = runCli(
                "6\n",
                unexpectedLookupService());

        assertTrue(result.contains("Bootcamp ID:"));
        assertFalse(result.contains("Goodbye!"));
        assertFalse(result.contains("Invalid bootcamp ID."));
        assertFalse(result.contains("Bootcamp not found."));
        assertFalse(result.contains("Bootcamp found."));

        long menuOccurrences = result.lines()
                .filter(line -> line.contains("=== Bootcamp Manager ==="))
                .count();

        assertEquals(1L, menuOccurrences);
    }

    private static BootcampService unexpectedLookupService() {
        return new BootcampService(
                FIXED_CLOCK,
                new InMemoryBootcampRepository()) {

            @Override
            public Optional<Bootcamp> findById(long id) {
                throw new AssertionError(
                        "Unexpected bootcamp lookup");
            }
        };
    }

    private static String runCli(
            String commands,
            BootcampService service) {

        StringWriter output = new StringWriter();

        BootcampCli cli = new BootcampCli(
                new StringReader(commands),
                output,
                UNUSED_LOOKUP,
                UNUSED_REGISTRATION,
                service);

        cli.run();

        return output.toString();
    }
}
