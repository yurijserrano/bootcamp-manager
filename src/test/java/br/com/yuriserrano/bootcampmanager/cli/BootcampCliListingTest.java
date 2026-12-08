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

class BootcampCliListingTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-11-16T15:00:00Z"),
            ZoneId.of("America/Sao_Paulo"));

    private static final LocalDate START_DATE = LocalDate.of(2027, 1, 10);

    private static final LocalDate END_DATE = LocalDate.of(2027, 3, 10);

    private final InMemoryBootcampRepository repository = new InMemoryBootcampRepository();

    private final BootcampService bootcampService = new BootcampService(FIXED_CLOCK, repository);

    @Test
    void shouldReportWhenNoBootcampsExist() {
        String result = runCli(bootcampService);

        assertTrue(result.contains("5 - List bootcamps"));
        assertTrue(result.contains("No bootcamps found."));
        assertFalse(result.contains("Bootcamp #1"));
        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldDisplaySingleBootcamp() {
        bootcampService.scheduleBootcamp(
                "Java Developer",
                "Java Training",
                START_DATE,
                END_DATE);

        String result = runCli(bootcampService);

        assertTrue(result.contains("1 bootcamp found."));
        assertTrue(result.contains("Bootcamp #1"));
        assertTrue(result.contains("ID:          1"));
        assertTrue(result.contains("Name:        Java Developer"));
        assertTrue(result.contains("Description: Java Training"));
        assertTrue(result.contains("Start date:  2027-01-10"));
        assertTrue(result.contains("End date:    2027-03-10"));
        assertTrue(result.contains("Goodbye!"));

        assertEquals(1, repository.findAll().size());
    }

    @Test
    void shouldDisplayBootcampsInAscendingIdOrder() {
        bootcampService.scheduleBootcamp(
                20L,
                "Spring Boot",
                "Backend Training",
                START_DATE,
                END_DATE);

        bootcampService.scheduleBootcamp(
                3L,
                "Java Developer",
                "Java Training",
                START_DATE,
                END_DATE);

        String result = runCli(bootcampService);

        assertTrue(result.contains("2 bootcamps found."));
        assertTrue(result.contains("Bootcamp #1"));
        assertTrue(result.contains("Bootcamp #2"));

        assertTrue(result.contains("ID:          3"));
        assertTrue(result.contains("ID:          20"));

        assertTrue(result.contains("Name:        Java Developer"));
        assertTrue(result.contains("Name:        Spring Boot"));

        assertTrue(
                result.indexOf("ID:          3") < result.indexOf("ID:          20"));

        assertTrue(
                result.indexOf("Name:        Java Developer") < result.indexOf("Name:        Spring Boot"));

        assertTrue(result.contains("Goodbye!"));

        assertEquals(2, repository.findAll().size());
    }

    @Test
    void shouldHidePersistenceFailureDetails() {
        BootcampService failingService = new BootcampService(FIXED_CLOCK, repository) {

            @Override
            public List<Bootcamp> getBootcamps() {
                throw new IllegalStateException(
                        "Sensitive database details");
            }
        };

        String result = runCli(failingService);

        assertTrue(result.contains("Unable to retrieve bootcamps."));
        assertFalse(result.contains("Sensitive database details"));
        assertFalse(result.contains("No bootcamps found."));
        assertTrue(result.contains("Goodbye!"));
    }

    private String runCli(BootcampService service) {
        StringWriter output = new StringWriter();

        DeveloperLookup lookup = new DeveloperLookup() {

            @Override
            public Optional<Developer> findById(long id) {
                throw new AssertionError(
                        "Unexpected developer ID lookup");
            }

            @Override
            public List<Developer> findByName(String name) {
                throw new AssertionError(
                        "Unexpected developer name lookup");
            }
        };

        BootcampCli cli = new BootcampCli(
                new StringReader("5\n0\n"),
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
