package br.com.yuriserrano.bootcampmanager.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.function.Function;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import br.com.yuriserrano.bootcampmanager.model.Developer;
import br.com.yuriserrano.bootcampmanager.repository.InMemoryBootcampRepository;
import br.com.yuriserrano.bootcampmanager.service.BootcampService;
import br.com.yuriserrano.bootcampmanager.service.DeveloperLookup;
import br.com.yuriserrano.bootcampmanager.service.DeveloperRegistration;
import br.com.yuriserrano.bootcampmanager.support.UnusedEnrollmentService;

class BootcampCliNameSearchTest {

    private static final DeveloperRegistration UNUSED_REGISTRATION = (name, email) -> {
        throw new AssertionError("Unexpected developer registration");
    };

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-11-16T15:00:00Z"),
            ZoneId.of("America/Sao_Paulo"));

    private final BootcampService bootcampService = new BootcampService(
            FIXED_CLOCK,
            new InMemoryBootcampRepository());

    @Test
    void shouldDisplayMultipleDevelopersInSearchOrder() {
        StringWriter output = new StringWriter();
        AtomicReference<String> requestedName = new AtomicReference<>();

        DeveloperLookup lookup = nameLookup(name -> {
            requestedName.set(name);

            return List.of(
                    new Developer(3L, "Joana Costa", "joana@example.com"),
                    new Developer(1L, "João Silva", "joao@example.com"),
                    new Developer(2L, "José Lima", "jose@example.com"));
        });

        BootcampCli cli = new BootcampCli(
                new StringReader("2\n  JÓ  \n0\n"),
                output,
                lookup,
                UNUSED_REGISTRATION,
                bootcampService,
                new UnusedEnrollmentService());

        cli.run();

        String result = output.toString();

        assertEquals("JÓ", requestedName.get());
        assertTrue(result.contains("3 developers found."));
        assertTrue(result.contains("Developer #1"));
        assertTrue(result.contains("Developer #2"));
        assertTrue(result.contains("Developer #3"));

        assertTrue(result.contains("Name:   Joana Costa"));
        assertTrue(result.contains("Name:   João Silva"));
        assertTrue(result.contains("Name:   José Lima"));

        assertTrue(result.indexOf("Name:   Joana Costa") < result.indexOf("Name:   João Silva"));

        assertTrue(result.indexOf("Name:   João Silva") < result.indexOf("Name:   José Lima"));

        assertTrue(result.contains("Goodbye!"));
    }

    @Test
    void shouldUseSingularMessageForOneDeveloper() {
        StringWriter output = new StringWriter();

        DeveloperLookup lookup = nameLookup(name -> List.of(
                new Developer(1L, "João", "joao@example.com")));

        new BootcampCli(
                new StringReader("2\njo\n0\n"),
                output,
                lookup,
                UNUSED_REGISTRATION,
                bootcampService,
                new UnusedEnrollmentService()).run();

        assertTrue(output.toString().contains("1 developer found."));
        assertTrue(output.toString().contains("ID:     1"));
    }

    @Test
    void shouldReportWhenNoDevelopersMatch() {
        StringWriter output = new StringWriter();

        new BootcampCli(
                new StringReader("2\nxyz\n0\n"),
                output,
                nameLookup(name -> List.of()),
                UNUSED_REGISTRATION,
                bootcampService,
                new UnusedEnrollmentService()).run();

        assertTrue(output.toString().contains("No developers found."));
    }

    @Test
    void shouldRejectBlankNameWithoutCallingLookup() {
        StringWriter output = new StringWriter();
        AtomicInteger calls = new AtomicInteger();

        DeveloperLookup lookup = nameLookup(name -> {
            calls.incrementAndGet();
            return List.of();
        });

        new BootcampCli(
                new StringReader("2\n   \n0\n"),
                output,
                lookup,
                UNUSED_REGISTRATION,
                bootcampService,
                new UnusedEnrollmentService()).run();

        assertEquals(0, calls.get());
        assertTrue(output.toString().contains("Invalid developer name."));
        assertTrue(output.toString().contains("Goodbye!"));
    }

    @Test
    void shouldHideNameLookupFailureDetails() {
        StringWriter output = new StringWriter();

        DeveloperLookup lookup = nameLookup(name -> {
            throw new IllegalStateException("Sensitive database details");
        });

        new BootcampCli(
                new StringReader("2\njo\n0\n"),
                output,
                lookup,
                UNUSED_REGISTRATION,
                bootcampService,
                new UnusedEnrollmentService()).run();

        assertTrue(output.toString().contains(
                "Unable to retrieve developers."));

        assertFalse(output.toString().contains(
                "Sensitive database details"));
    }

    @Test
    void shouldExitWhenInputEndsDuringNameLookup() {
        StringWriter output = new StringWriter();

        new BootcampCli(
                new StringReader("2\n"),
                output,
                nameLookup(name -> {
                    throw new AssertionError("Unexpected name lookup");
                }),
                UNUSED_REGISTRATION,
                bootcampService,
                new UnusedEnrollmentService()).run();

        assertTrue(output.toString().contains("Developer name:"));
        assertFalse(output.toString().contains("Goodbye!"));
    }

    private static DeveloperLookup nameLookup(
            Function<String, List<Developer>> findByName) {

        return new DeveloperLookup() {

            @Override
            public Optional<Developer> findById(long id) {
                throw new AssertionError("Unexpected ID lookup");
            }

            @Override
            public List<Developer> findByName(String name) {
                return findByName.apply(name);
            }
        };
    }
}
